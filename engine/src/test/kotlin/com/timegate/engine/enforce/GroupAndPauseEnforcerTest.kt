package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.mode.Modes
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

private class FixedClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = PARIS
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now
}

private class GroupStore(
    private val modeState: Modes,
    private val ruleList: List<AppRule>,
    val stored: MutableList<UsageSession> = mutableListOf()
) : EnforcementStore {
    override suspend fun rules(): List<AppRule> = ruleList

    override suspend fun modes(): Modes = modeState

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> =
        stored.filter { it.start < to && (it.end == null || it.end > from) }

    override suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration = Duration.ZERO

    override suspend fun lastExtraTimeAt(packageName: String): Instant? = null

    override suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration?) = Unit
}

private fun enforcer(store: GroupStore, clock: FixedClock) =
    Enforcer(store, refresh = {}, clock = clock, zone = { PARIS })

private fun runSuspend(block: suspend () -> Unit) = runBlocking { block() }

class GroupAndPauseEnforcerTest {
    private val group = Modes(groups = listOf(GroupLimit(setOf(PKG, OTHER_PKG), mins(60))))

    @Test
    fun `C3 with two groups, a used-up group blocks its own members only`() = runSuspend {
        val third = "com.test.third"
        val modes = Modes(
            groups = listOf(GroupLimit(setOf(PKG, OTHER_PKG), mins(60)), GroupLimit(setOf(third), mins(60)))
        )
        val others = mutableListOf(session(local(DAY, 10), local(DAY, 11), OTHER_PKG))
        val store = GroupStore(modes, emptyList(), others)
        val clock = FixedClock(local(DAY, 11))

        assertEquals(
            BlockReason.GROUP_LIMIT_REACHED,
            enforcer(store, clock).check(PKG, emptySet()).blocked.single().block.reason
        )
        assertTrue(enforcer(store, clock).check(third, emptySet()).blocked.isEmpty())
    }

    @Test
    fun `C3 a group member without a rule is blocked when the others used up the group time`() = runSuspend {
        val others = mutableListOf(session(local(DAY, 10), local(DAY, 11), OTHER_PKG))
        val store = GroupStore(group, listOf(rule()), others)
        val blocked = enforcer(store, FixedClock(local(DAY, 11))).check(OTHER_PKG, emptySet()).blocked.single()

        assertEquals(OTHER_PKG, blocked.packageName)
        assertEquals(BlockReason.GROUP_LIMIT_REACHED, blocked.block.reason)
        assertFalse(blocked.canAddTime)
    }

    @Test
    fun `C3 a member with a rule is blocked by the group time of the others, not added time`() = runSuspend {
        val others = mutableListOf(session(local(DAY, 10), local(DAY, 11), OTHER_PKG))
        val store = GroupStore(group, listOf(rule()), others)
        val blocked = enforcer(store, FixedClock(local(DAY, 11))).check(PKG, emptySet()).blocked.single()

        assertEquals(BlockReason.GROUP_LIMIT_REACHED, blocked.block.reason)
        assertFalse(blocked.canAddTime)
    }

    @Test
    fun `C3 a member is not blocked while the group still has time left`() = runSuspend {
        val others = mutableListOf(session(local(DAY, 10), local(DAY, 10, 30), OTHER_PKG))
        val store = GroupStore(group, listOf(rule()), others)
        assertTrue(enforcer(store, FixedClock(local(DAY, 10, 30))).check(PKG, emptySet()).blocked.isEmpty())
    }

    @Test
    fun `C5 the app on screen with pause apps shows its countdown, with no rule needed`() = runSuspend {
        val store = GroupStore(Modes(pauseApps = setOf(PKG)), emptyList())
        assertEquals(PKG, enforcer(store, FixedClock(local(DAY, 10))).check(PKG, emptySet()).pause)
    }

    @Test
    fun `C5 an app that is not in pause apps has no countdown`() = runSuspend {
        val store = GroupStore(Modes(), listOf(rule()))
        assertNull(enforcer(store, FixedClock(local(DAY, 10))).check(PKG, emptySet()).pause)
    }

    @Test
    fun `C5 a blocked app has no countdown`() = runSuspend {
        val closed = closedGate(2, minuteOfDay(21), minuteOfDay(23))
        val store = GroupStore(Modes(pauseApps = setOf(PKG)), listOf(rule(gates = listOf(closed))))
        val result = enforcer(store, FixedClock(local(DAY, 21, 30))).check(PKG, emptySet())

        assertEquals(BlockReason.CLOSED_GATE, result.blocked.single().block.reason)
        assertNull(result.pause)
    }

    @Test
    fun `C5 an app only running in split screen has no countdown`() = runSuspend {
        val running = mutableListOf(session(local(DAY, 9, 50), null, PKG))
        val store = GroupStore(Modes(pauseApps = setOf(PKG)), emptyList(), running)
        assertNull(enforcer(store, FixedClock(local(DAY, 10))).check(OTHER_PKG, emptySet()).pause)
    }

    @Test
    fun `C5 a home package in front has no countdown`() = runSuspend {
        val store = GroupStore(Modes(pauseApps = setOf(PKG)), emptyList())
        assertNull(enforcer(store, FixedClock(local(DAY, 10))).check(PKG, setOf(PKG)).pause)
    }

    @Test
    fun `C5 passPause clears the countdown until the app was left longer than the grace`() = runSuspend {
        val clock = FixedClock(local(DAY, 10))
        val earlier = mutableListOf(session(local(DAY, 9, 59), null))
        val store = GroupStore(Modes(pauseApps = setOf(PKG)), emptyList(), earlier)
        val checker = enforcer(store, clock)
        assertEquals(PKG, checker.check(PKG, emptySet()).pause)

        checker.passPause(PKG)
        clock.now = local(DAY, 10, 0, 30)
        assertNull(checker.check(PKG, emptySet()).pause)

        store.stored.clear()
        store.stored += session(local(DAY, 9, 59), local(DAY, 10, 0, 40))
        store.stored += session(local(DAY, 10, 2), null)
        clock.now = local(DAY, 10, 2)
        assertEquals(PKG, checker.check(PKG, emptySet()).pause)
    }
}
