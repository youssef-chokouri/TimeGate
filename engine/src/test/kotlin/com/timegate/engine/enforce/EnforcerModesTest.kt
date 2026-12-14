package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.openGate
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

private data class ModeLog(
    val packageName: String,
    val at: Instant,
    val action: EnforcementAction,
    val extra: Duration?
)

// Named differently from the classes in EnforcerTest.kt: top-level classes in one package must not clash.
private class ModeStore(val modeState: Modes, val ruleList: List<AppRule> = emptyList()) : EnforcementStore {
    val stored = mutableListOf<UsageSession>()
    val logged = mutableListOf<ModeLog>()

    override suspend fun rules(): List<AppRule> = ruleList

    override suspend fun modes(): Modes = modeState

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> =
        stored.filter { it.start < to && (it.end == null || it.end > from) }

    override suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration = logged.filter {
        it.packageName == packageName && it.action == EnforcementAction.EXTEND && it.at >= from && it.at < to
    }.fold(Duration.ZERO) { total, entry -> total + (entry.extra ?: Duration.ZERO) }

    override suspend fun lastExtraTimeAt(packageName: String): Instant? =
        logged.filter { it.packageName == packageName && it.action == EnforcementAction.EXTEND }.maxOfOrNull { it.at }

    override suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration?) {
        logged += ModeLog(packageName, at, action, extra)
    }
}

private fun newEnforcer(store: ModeStore, now: Instant) =
    Enforcer(store, refresh = {}, clock = Clock.fixed(now, PARIS), zone = { PARIS })

private fun runSuspend(block: suspend () -> Unit) = runBlocking { block() }

class EnforcerModesTest {
    private val night = Window(minuteOfDay(23), minuteOfDay(7))

    @Test
    fun `a focus app without any rule is blocked in the foreground with FOCUS, no added time, and a break allowed`() =
        runSuspend {
            val store = ModeStore(Modes(focusApps = setOf(PKG), focusOn = true))
            val enforcer = newEnforcer(store, local(DAY, 14))

            assertEquals(
                CheckResult(
                    blocked = listOf(
                        BlockedApp(
                            PKG,
                            Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 0), null),
                            canAddTime = false,
                            canTakeBreak = true
                        )
                    ),
                    warnings = emptyList(),
                    nextCheckAt = local(NEXT_DAY, 0)
                ),
                enforcer.check(PKG, emptySet())
            )
            enforcer.check(PKG, emptySet())
            assertEquals(listOf(ModeLog(PKG, local(DAY, 14), EnforcementAction.BLOCK, null)), store.logged)
        }

    @Test
    fun `in strict mode a focus block cannot be broken`() = runSuspend {
        val store = ModeStore(Modes(strict = true, focusApps = setOf(PKG), focusOn = true))
        val blocked = newEnforcer(store, local(DAY, 14)).check(PKG, emptySet()).blocked.single()
        assertEquals(false, blocked.canTakeBreak)
        assertEquals(BlockReason.FOCUS, blocked.block.reason)
    }

    @Test
    fun `bedtime blocks a ruled app even inside its open gate`() = runSuspend {
        val store = ModeStore(
            Modes(bedtime = night),
            listOf(rule(limit = null, gates = listOf(openGate(2, minuteOfDay(22), minuteOfDay(8)))))
        )
        val blocked = newEnforcer(store, local(DAY, 23, 30)).check(PKG, emptySet()).blocked.single()
        assertEquals(Decision.Block(BlockReason.BEDTIME, local(NEXT_DAY, 7), null), blocked.block)
        assertFalse(blocked.canAddTime)
    }

    @Test
    fun `an allowed ruled app is checked again no later than the next pause change`() = runSuspend {
        val modes = Modes(
            focusApps = setOf(PKG),
            focusWindows = listOf(Window(minuteOfDay(12), minuteOfDay(13)))
        )
        val store = ModeStore(modes, listOf(rule(limit = null, gates = emptyList())))
        val result = newEnforcer(store, local(DAY, 10)).check(PKG, emptySet())

        assertTrue(result.blocked.isEmpty())
        assertEquals(local(DAY, 12), result.nextCheckAt)
    }

    @Test
    fun `Q34 in strict mode extra time is refused and the blocked app cannot add time`() = runSuspend {
        val store = ModeStore(Modes(strict = true), listOf(rule()))
        store.stored += session(local(DAY, 10), local(DAY, 11))
        val enforcer = newEnforcer(store, local(DAY, 11))

        assertFalse(enforcer.check(PKG, emptySet()).blocked.single().canAddTime)
        assertFalse(enforcer.addExtraTime(PKG, mins(5)))
        assertTrue(store.logged.none { it.action == EnforcementAction.EXTEND })
    }
}
