package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.openGate
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

private class MessagesOnlyStore(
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

private fun fixedEnforcer(store: MessagesOnlyStore, now: Instant) =
    Enforcer(store, refresh = {}, clock = Clock.fixed(now, PARIS), zone = { PARIS })

private fun runSuspend(block: suspend () -> Unit) = runBlocking { block() }

private class Scenario(
    val name: String,
    val modes: Modes,
    val rules: List<AppRule>,
    val stored: List<UsageSession>,
    val now: Instant,
    val reason: BlockReason
)

private val closedEvening = closedGate(2, minuteOfDay(21), minuteOfDay(23))

class EnforcerMessagesOnlyTest {
    private val locked = Modes(messagesOnly = setOf(PKG))

    private val blockingScenarios = listOf(
        Scenario(
            name = "closed gate",
            modes = locked,
            rules = listOf(
                rule(limit = null, gates = listOf(closedEvening, openGate(1, minuteOfDay(19), minuteOfDay(20))))
            ),
            stored = emptyList(),
            now = local(DAY, 21, 30),
            reason = BlockReason.CLOSED_GATE
        ),
        Scenario(
            name = "gate cap reached",
            modes = locked,
            rules = listOf(rule(cap = mins(45))),
            stored = listOf(session(local(DAY, 19), local(DAY, 19, 45))),
            now = local(DAY, 19, 45),
            reason = BlockReason.GATE_CAP_REACHED
        ),
        Scenario(
            name = "quota reached",
            modes = locked,
            rules = listOf(rule()),
            stored = listOf(session(local(DAY, 14), local(DAY, 15))),
            now = local(DAY, 15),
            reason = BlockReason.QUOTA_REACHED
        ),
        Scenario(
            name = "group limit reached",
            modes = Modes(
                messagesOnly = setOf(PKG),
                groups = listOf(GroupLimit(setOf(PKG, OTHER_PKG), mins(60)))
            ),
            rules = listOf(rule()),
            stored = listOf(session(local(DAY, 10), local(DAY, 11), OTHER_PKG)),
            now = local(DAY, 11),
            reason = BlockReason.GROUP_LIMIT_REACHED
        )
    )

    @Test
    fun `a messages-only app with a closed gate, cap, quota or group block is locked, not blocked`() = runSuspend {
        for (scenario in blockingScenarios) {
            val baseline = fixedEnforcer(
                MessagesOnlyStore(scenario.modes, scenario.rules, scenario.stored.toMutableList()),
                scenario.now
            ).check(PKG, emptySet())
            val blockedApp = baseline.blocked.single()
            assertEquals(scenario.reason, blockedApp.block.reason, scenario.name)

            val result = fixedEnforcer(
                MessagesOnlyStore(scenario.modes, scenario.rules, scenario.stored.toMutableList()),
                scenario.now
            ).check(PKG, emptySet(), canLimitScreens = true)

            assertTrue(result.blocked.isEmpty(), scenario.name)
            assertEquals(setOf(PKG), result.messagesLocked, scenario.name)
            assertTrue(result.warnings.isEmpty(), scenario.name)
            // The next check still happens when the block ends.
            assertEquals(baseline.nextCheckAt, result.nextCheckAt, scenario.name)
            assertEquals(blockedApp.block.until, result.nextCheckAt, scenario.name)
        }
    }

    @Test
    fun `a messages-only app with a closed gate is locked to messages with the exact gate end`() = runSuspend {
        val store = MessagesOnlyStore(
            locked,
            listOf(rule(limit = null, gates = listOf(closedEvening, openGate(1, minuteOfDay(19), minuteOfDay(20)))))
        )
        val result = fixedEnforcer(store, local(DAY, 21, 30)).check(PKG, emptySet(), canLimitScreens = true)

        assertEquals(
            CheckResult(
                blocked = emptyList(),
                warnings = emptyList(),
                nextCheckAt = local(DAY, 23),
                messagesLocked = setOf(PKG)
            ),
            result
        )
    }

    @Test
    fun `a messages-only app is blocked as usual when the screen cannot be limited`() = runSuspend {
        for (scenario in blockingScenarios) {
            val result = fixedEnforcer(
                MessagesOnlyStore(scenario.modes, scenario.rules, scenario.stored.toMutableList()),
                scenario.now
            ).check(PKG, emptySet(), canLimitScreens = false)

            assertEquals(scenario.reason, result.blocked.single().block.reason, scenario.name)
            assertTrue(result.messagesLocked.isEmpty(), scenario.name)
        }
    }

    @Test
    fun `focus blocks a messages-only app even when the screen can be limited`() = runSuspend {
        val store = MessagesOnlyStore(
            Modes(messagesOnly = setOf(PKG), focusApps = setOf(PKG), focusOn = true),
            listOf(rule())
        )
        val result = fixedEnforcer(store, local(DAY, 14)).check(PKG, emptySet(), canLimitScreens = true)

        assertEquals(BlockReason.FOCUS, result.blocked.single().block.reason)
        assertTrue(result.messagesLocked.isEmpty())
    }

    @Test
    fun `bedtime blocks a messages-only app even when the screen can be limited`() = runSuspend {
        val night = Window(minuteOfDay(23), minuteOfDay(7))
        val store = MessagesOnlyStore(
            Modes(messagesOnly = setOf(PKG), bedtime = night),
            listOf(rule(limit = null, gates = listOf(openGate(2, minuteOfDay(22), minuteOfDay(8)))))
        )
        val result = fixedEnforcer(store, local(DAY, 23, 30)).check(PKG, emptySet(), canLimitScreens = true)

        assertEquals(
            Decision.Block(BlockReason.BEDTIME, local(NEXT_DAY, 7), null),
            result.blocked.single().block
        )
        assertTrue(result.messagesLocked.isEmpty())
    }

    @Test
    fun `an app that is not in messagesOnly is blocked as usual when the screen can be limited`() = runSuspend {
        val store = MessagesOnlyStore(Modes(), listOf(rule()), mutableListOf(session(local(DAY, 14), local(DAY, 15))))
        val result = fixedEnforcer(store, local(DAY, 15)).check(PKG, emptySet(), canLimitScreens = true)

        assertEquals(BlockReason.QUOTA_REACHED, result.blocked.single().block.reason)
        assertTrue(result.messagesLocked.isEmpty())
    }
}
