package com.timegate.engine.enforce

import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.rule
import com.timegate.engine.session
import com.timegate.engine.utc
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

private val TOKYO: ZoneId = ZoneId.of("Asia/Tokyo")

private class HomeZoneStore(
    private val modeState: Modes,
    private val ruleList: List<AppRule> = emptyList(),
    private val sessionList: List<UsageSession> = emptyList(),
    private val lastExtra: Instant? = null
) : EnforcementStore {
    override suspend fun rules(): List<AppRule> = ruleList

    override suspend fun modes(): Modes = modeState

    override suspend fun sessions(from: Instant, to: Instant): List<UsageSession> =
        sessionList.filter { it.start < to && (it.end == null || it.end > from) }

    override suspend fun extraTime(packageName: String, from: Instant, to: Instant): Duration = Duration.ZERO

    override suspend fun lastExtraTimeAt(packageName: String): Instant? = lastExtra

    override suspend fun log(packageName: String, at: Instant, action: EnforcementAction, extra: Duration?) = Unit
}

/** The device zone is [deviceZone]; the store decides whether a home zone is set. */
private fun check(store: EnforcementStore, now: Instant, deviceZone: ZoneId): CheckResult = runBlocking {
    Enforcer(store, refresh = {}, clock = Clock.fixed(now, ZoneOffset.UTC), zone = { deviceZone })
        .check(PKG, emptySet())
}

class EnforcerHomeZoneTest {
    @Test
    fun `the home zone decides the quota day when it is set, the device zone does not`() {
        // Monday 01:00 in Paris (still the quota day of 14 June), Monday 08:00 in Tokyo (quota day of 15 June).
        val now = utc("2026-06-14T23:00:00Z")
        // 90 min inside the Paris day of 14 June, but only 30 min inside the Tokyo day of 15 June.
        val sessions = listOf(session(utc("2026-06-14T21:00:00Z"), utc("2026-06-14T22:30:00Z")))
        val rules = listOf(rule(limit = mins(60), gates = emptyList()))

        val withHome = HomeZoneStore(Modes(homeZone = PARIS), rules, sessions)
        assertEquals(BlockReason.QUOTA_REACHED, check(withHome, now, TOKYO).blocked.single().block.reason)

        val withoutHome = HomeZoneStore(Modes(), rules, sessions)
        assertTrue(check(withoutHome, now, TOKYO).blocked.isEmpty())
    }

    @Test
    fun `the home zone decides which closed gate is active`() {
        // Monday 19:30 in Paris (inside the 19-20 closed gate), Tuesday 02:30 in Tokyo (outside it).
        val now = utc("2026-06-15T17:30:00Z")
        val rules = listOf(rule(limit = null, gates = listOf(closedGate(2, minuteOfDay(19), minuteOfDay(20)))))

        val parisBlocked = check(HomeZoneStore(Modes(homeZone = PARIS), rules), now, TOKYO).blocked.single()
        assertEquals(BlockReason.CLOSED_GATE, parisBlocked.block.reason)
        assertTrue(check(HomeZoneStore(Modes(), rules), now, TOKYO).blocked.isEmpty())
    }

    @Test
    fun `the home zone decides when bedtime is on`() {
        // Monday 06:30 in Paris (inside 23:00-07:00), Monday 13:30 in Tokyo (outside it).
        val now = utc("2026-06-15T04:30:00Z")
        val bedtime = Window(minuteOfDay(23), minuteOfDay(7))
        val rules = listOf(rule(limit = null, gates = emptyList()))

        val blocked = check(HomeZoneStore(Modes(homeZone = PARIS, bedtime = bedtime), rules), now, TOKYO)
        assertEquals(BlockReason.BEDTIME, blocked.blocked.single().block.reason)
        assertTrue(check(HomeZoneStore(Modes(bedtime = bedtime), rules), now, TOKYO).blocked.isEmpty())
    }

    @Test
    fun `the home zone decides the once-a-day extra time`() {
        // Days start at 07:00. Extra time at 21:00Z: Paris 23:00 (day of 14 June), Tokyo 06:00 (still 14 June).
        // Now 23:00Z: Paris 01:00 (still 14 June), Tokyo 08:00 (day of 15 June).
        val now = utc("2026-06-14T23:00:00Z")
        val lastExtra = utc("2026-06-14T21:00:00Z")
        // 120 min in the Paris day and 60 min in the Tokyo day, both above the 30 min limit.
        val sessions = listOf(session(utc("2026-06-14T21:00:00Z"), utc("2026-06-14T23:00:00Z")))
        val rules = listOf(rule(limit = mins(30), gates = emptyList()))

        val withHome = HomeZoneStore(Modes(homeZone = PARIS), rules, sessions, lastExtra)
        assertEquals(false, check(withHome, now, TOKYO).blocked.single().canAddTime)

        val withoutHome = HomeZoneStore(Modes(), rules, sessions, lastExtra)
        assertEquals(true, check(withoutHome, now, TOKYO).blocked.single().canAddTime)
    }
}
