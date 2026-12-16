package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OPEN_EVENING
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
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
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

private const val HOME_PKG = "com.test.launcher"

private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = PARIS
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = now
}

private data class Logged(val packageName: String, val at: Instant, val action: EnforcementAction, val extra: Duration?)

private class FakeStore(var ruleList: List<AppRule>) : EnforcementStore {
    val calls = mutableListOf<String>()
    val stored = mutableListOf<UsageSession>()
    val logged = mutableListOf<Logged>()

    override suspend fun rules(): List<AppRule> = ruleList

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> {
        calls += "sessions"
        return stored.filter { it.start < to && (it.end == null || it.end > from) }
    }

    override suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration = logged.filter {
        it.packageName == packageName && it.action == EnforcementAction.EXTEND && it.at >= from && it.at < to
    }.fold(Duration.ZERO) { total, entry -> total + (entry.extra ?: Duration.ZERO) }

    override suspend fun lastExtraTimeAt(packageName: String): Instant? =
        logged.filter { it.packageName == packageName && it.action == EnforcementAction.EXTEND }.maxOfOrNull { it.at }

    override suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration?) {
        logged += Logged(packageName, at, action, extra)
    }
}

private fun newEnforcer(store: FakeStore, clock: MutableClock) =
    Enforcer(store, refresh = { store.calls += "refresh" }, clock = clock, zone = { PARIS })

private fun blocking(block: suspend () -> Unit) {
    runBlocking { block() }
}

class EnforcerTest {
    private val closedEvening = closedGate(2, minuteOfDay(21), minuteOfDay(23))

    @Test
    fun `refresh runs before sessions are read`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), local(DAY, 10, 5))
        newEnforcer(store, MutableClock(local(DAY, 10, 30))).check(PKG, emptySet())
        assertEquals("refresh", store.calls.first())
        assertTrue("sessions" in store.calls)
    }

    @Test
    fun `foreground in home packages gives an empty result even when the app would be blocked`() = blocking {
        val store = FakeStore(listOf(rule(limit = null, gates = listOf(closedEvening))))
        val result = newEnforcer(store, MutableClock(local(DAY, 21, 30))).check(PKG, setOf(PKG))
        assertEquals(CheckResult(emptyList(), emptyList(), null), result)
        assertEquals(emptyList(), store.logged)
    }

    @Test
    fun `a home foreground still blocks an app with a running session that is over its limit`() = blocking {
        val store = FakeStore(listOf(rule().copy(packageName = OTHER_PKG)))
        store.stored += session(local(DAY, 9), null, OTHER_PKG)
        val result = newEnforcer(store, MutableClock(local(DAY, 10))).check(HOME_PKG, setOf(HOME_PKG))
        assertEquals(
            CheckResult(
                blocked = listOf(
                    BlockedApp(
                        OTHER_PKG,
                        Decision.Block(BlockReason.QUOTA_REACHED, local(DAY, 19), local(DAY, 19)),
                        canAddTime = true
                    )
                ),
                warnings = emptyList(),
                nextCheckAt = local(DAY, 19)
            ),
            result
        )
        assertEquals(listOf(Logged(OTHER_PKG, local(DAY, 10), EnforcementAction.BLOCK, null)), store.logged)
    }

    @Test
    fun `a home foreground still sets nextCheckAt for an app with a running session under its limit`() = blocking {
        val store = FakeStore(listOf(rule().copy(packageName = OTHER_PKG)))
        store.stored += session(local(DAY, 10), null, OTHER_PKG)
        val result = newEnforcer(store, MutableClock(local(DAY, 10))).check(HOME_PKG, setOf(HOME_PKG))
        assertEquals(CheckResult(emptyList(), emptyList(), local(DAY, 10, 55)), result)
    }

    @Test
    fun `Q17 closed gate blocks the foreground app until the gate ends even with quota left`() = blocking {
        val store = FakeStore(listOf(rule(gates = listOf(closedEvening, OPEN_EVENING))))
        val result = newEnforcer(store, MutableClock(local(DAY, 21, 30))).check(PKG, emptySet())
        assertEquals(
            CheckResult(
                blocked = listOf(
                    BlockedApp(
                        PKG,
                        Decision.Block(BlockReason.CLOSED_GATE, local(DAY, 23), local(NEXT_DAY, 19)),
                        canAddTime = false
                    )
                ),
                warnings = emptyList(),
                nextCheckAt = local(DAY, 23)
            ),
            result
        )
    }

    @Test
    fun `Q8 quota exhausted before the gate blocks until the gate opens and logs BLOCK`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 14), local(DAY, 15))
        val result = newEnforcer(store, MutableClock(local(DAY, 15))).check(PKG, emptySet())
        assertEquals(
            CheckResult(
                blocked = listOf(
                    BlockedApp(
                        PKG,
                        Decision.Block(BlockReason.QUOTA_REACHED, local(DAY, 19), local(DAY, 19)),
                        canAddTime = true
                    )
                ),
                warnings = emptyList(),
                nextCheckAt = local(DAY, 19)
            ),
            result
        )
        assertEquals(listOf(Logged(PKG, local(DAY, 15), EnforcementAction.BLOCK, null)), store.logged)
    }

    @Test
    fun `Q7 quota exhausted when the open gate closes blocks until the next 07-00 day start`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), local(DAY, 11))
        store.stored += session(local(DAY, 19, 5), local(DAY, 20))
        val result = newEnforcer(store, MutableClock(local(DAY, 20))).check(PKG, emptySet())
        assertEquals(
            CheckResult(
                blocked = listOf(
                    BlockedApp(
                        PKG,
                        Decision.Block(BlockReason.QUOTA_REACHED, local(NEXT_DAY, 7), local(NEXT_DAY, 19)),
                        canAddTime = true
                    )
                ),
                warnings = emptyList(),
                nextCheckAt = local(NEXT_DAY, 7)
            ),
            result
        )
    }

    @Test
    fun `Q32 warns at once when the remaining quota is already inside the warning window`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), local(DAY, 10, 55))
        val result = newEnforcer(store, MutableClock(local(DAY, 10, 55))).check(PKG, emptySet())
        assertEquals(
            CheckResult(emptyList(), listOf(Warning(PKG, local(DAY, 11), inOpenGate = false)), local(DAY, 11)),
            result
        )
        assertEquals(listOf(Logged(PKG, local(DAY, 10, 55), EnforcementAction.WARN, null)), store.logged)
    }

    @Test
    fun `Q32 a warning is given once per deadline and again for a new deadline`() = blocking {
        // Running session from 10:00: counted = now - 10:00, deadline = 10:00 + limit (60 min, then 65 after extra).
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), null)
        val clock = MutableClock(local(DAY, 10, 55))
        val enforcer = newEnforcer(store, clock)

        // Counted 55 min, deadline 11:00, warnAt 10:55: warn now.
        assertEquals(
            listOf(Warning(PKG, local(DAY, 11), inOpenGate = false)),
            enforcer.check(PKG, emptySet()).warnings
        )
        // Same deadline: no repeat.
        assertEquals(emptyList(), enforcer.check(PKG, emptySet()).warnings)

        // Extra 5 min: deadline becomes 11:05, warnAt 11:00.
        assertTrue(enforcer.addExtraTime(PKG, mins(5)))
        clock.now = local(DAY, 10, 56)
        val later = enforcer.check(PKG, emptySet())
        assertEquals(emptyList(), later.warnings)
        assertEquals(local(DAY, 11), later.nextCheckAt)

        // At 11:01 the warning for the new deadline 11:05 fires.
        clock.now = local(DAY, 11, 1)
        assertEquals(
            listOf(Warning(PKG, local(DAY, 11, 5), inOpenGate = false)),
            enforcer.check(PKG, emptySet()).warnings
        )
    }

    @Test
    fun `a BLOCK is logged once while blocked and again after the app was allowed in between`() = blocking {
        val store = FakeStore(listOf(rule(limit = null, gates = listOf(OPEN_EVENING, closedEvening))))
        val clock = MutableClock(local(DAY, 21, 30))
        val enforcer = newEnforcer(store, clock)

        enforcer.check(PKG, emptySet())
        clock.now = local(DAY, 21, 31)
        enforcer.check(PKG, emptySet())
        clock.now = local(DAY, 20, 30)
        assertEquals(emptyList(), enforcer.check(PKG, emptySet()).blocked)
        clock.now = local(DAY, 21, 32)
        enforcer.check(PKG, emptySet())

        assertEquals(
            listOf(
                Logged(PKG, local(DAY, 21, 30), EnforcementAction.BLOCK, null),
                Logged(PKG, local(DAY, 21, 32), EnforcementAction.BLOCK, null)
            ),
            store.logged
        )
    }

    @Test
    fun `nextCheckAt is the warning time while the warning is still ahead`() = blocking {
        val store = FakeStore(listOf(rule()))
        val result = newEnforcer(store, MutableClock(local(DAY, 10))).check(PKG, emptySet())
        assertEquals(CheckResult(emptyList(), emptyList(), local(DAY, 10, 55)), result)
    }

    @Test
    fun `nextCheckAt falls back to validUntil when no warning is coming`() = blocking {
        val store = FakeStore(listOf(rule(limit = null, gates = emptyList())))
        val result = newEnforcer(store, MutableClock(local(DAY, 10))).check(PKG, emptySet())
        assertEquals(CheckResult(emptyList(), emptyList(), local(NEXT_DAY, 7)), result)
    }

    @Test
    fun `apps running in split screen are checked, and nextCheckAt is the earliest over all visible apps`() = blocking {
        val other = rule(limit = mins(60)).copy(packageName = OTHER_PKG)
        val store = FakeStore(listOf(rule(limit = null, gates = listOf(closedEvening, OPEN_EVENING)), other))
        store.stored += session(local(DAY, 21), null, OTHER_PKG)
        val result = newEnforcer(store, MutableClock(local(DAY, 21, 30))).check(PKG, emptySet())
        assertEquals(
            CheckResult(
                blocked = listOf(
                    BlockedApp(
                        PKG,
                        Decision.Block(BlockReason.CLOSED_GATE, local(DAY, 23), local(NEXT_DAY, 19)),
                        canAddTime = false
                    )
                ),
                warnings = emptyList(),
                nextCheckAt = local(DAY, 21, 55)
            ),
            result
        )
    }

    @Test
    fun `apps with only ended sessions and no foreground are not checked`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), local(DAY, 10, 30))
        val result = newEnforcer(store, MutableClock(local(DAY, 10, 40))).check(null, emptySet())
        assertEquals(CheckResult(emptyList(), emptyList(), null), result)
    }

    @Test
    fun `apps without a rule are ignored, so the result is empty`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), null, "com.unruled")
        val result = newEnforcer(store, MutableClock(local(DAY, 10, 40))).check("com.unruled", emptySet())
        assertEquals(CheckResult(emptyList(), emptyList(), null), result)
    }

    @Test
    fun `Q34 extra time gives the granted minutes of use, then blocks again, and canAddTime turns off`() = blocking {
        val store = FakeStore(listOf(rule()))
        store.stored += session(local(DAY, 10), null)
        val clock = MutableClock(local(DAY, 11))
        val enforcer = newEnforcer(store, clock)

        assertTrue(enforcer.check(PKG, emptySet()).blocked.single().canAddTime)
        assertTrue(enforcer.addExtraTime(PKG, mins(5)))
        assertEquals(
            CheckResult(emptyList(), listOf(Warning(PKG, local(DAY, 11, 5), inOpenGate = false)), local(DAY, 11, 5)),
            enforcer.check(PKG, emptySet())
        )

        clock.now = local(DAY, 11, 5)
        assertEquals(
            listOf(
                BlockedApp(
                    PKG,
                    Decision.Block(BlockReason.QUOTA_REACHED, local(DAY, 19), local(DAY, 19)),
                    canAddTime = false
                )
            ),
            enforcer.check(PKG, emptySet()).blocked
        )
        assertEquals(listOf(mins(5)), store.logged.filter { it.action == EnforcementAction.EXTEND }.map { it.extra })
    }

    @Test
    fun `Q34 extra time can be requested once per quota day and the day changes at 07-00`() = blocking {
        val store = FakeStore(listOf(rule()))
        val clock = MutableClock(local(NEXT_DAY, 6, 50))
        val enforcer = newEnforcer(store, clock)

        assertTrue(enforcer.addExtraTime(PKG, mins(1)))
        clock.now = local(NEXT_DAY, 6, 59)
        assertFalse(enforcer.addExtraTime(PKG, mins(10)))
        assertEquals(1, store.logged.count { it.action == EnforcementAction.EXTEND })

        clock.now = local(NEXT_DAY, 7, 1)
        assertTrue(enforcer.addExtraTime(PKG, mins(10)))
    }

    @Test
    fun `Q34 extra time accepts only the 1, 5 and 10 minute choices`() = blocking {
        listOf(mins(1), mins(5), mins(10)).forEach { amount ->
            val enforcer = newEnforcer(FakeStore(listOf(rule())), MutableClock(local(DAY, 11)))
            assertTrue(enforcer.addExtraTime(PKG, amount), "amount $amount")
        }
        listOf(Duration.ZERO, Duration.ofSeconds(90), mins(2), mins(15), mins(-5)).forEach { amount ->
            val store = FakeStore(listOf(rule()))
            assertFalse(newEnforcer(store, MutableClock(local(DAY, 11))).addExtraTime(PKG, amount), "amount $amount")
            assertEquals(emptyList(), store.logged, "amount $amount")
        }
    }

    @Test
    fun `Q34 extra time is refused for an app with extra time disabled or without a rule`() = blocking {
        val disabled = FakeStore(listOf(rule().copy(extraTimeEnabled = false)))
        disabled.stored += session(local(DAY, 10), null)
        val disabledEnforcer = newEnforcer(disabled, MutableClock(local(DAY, 11)))
        assertEquals(false, disabledEnforcer.check(PKG, emptySet()).blocked.single().canAddTime)
        assertFalse(disabledEnforcer.addExtraTime(PKG, mins(5)))

        val store = FakeStore(listOf(rule()))
        assertFalse(newEnforcer(store, MutableClock(local(DAY, 11))).addExtraTime(OTHER_PKG, mins(5)))
        assertEquals(emptyList(), store.logged)
    }
}
