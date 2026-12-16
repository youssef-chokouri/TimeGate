package com.timegate.engine.quota

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.openGate
import com.timegate.engine.rule
import com.timegate.engine.session
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class DailyTotalsTest {
    @Test
    fun `one row per package with usage on the day and none for an unused package`() {
        val sessions = listOf(
            session(local(DAY, 10), local(DAY, 10, 30)),
            session(local(NEXT_DAY, 10), local(NEXT_DAY, 10, 30), OTHER_PKG)
        )
        val rows = dailyTotals(DAY, sessions, emptyList(), PARIS, local(NEXT_DAY, 12))
        assertEquals(listOf(DailyTotals(PKG, Usage(mins(30), Duration.ZERO, Duration.ZERO), launches = 1)), rows)
    }

    @Test
    fun `a package without a rule has all its time counted`() {
        val sessions = listOf(session(local(DAY, 19), local(DAY, 20)))
        val rows = dailyTotals(DAY, sessions, emptyList(), PARIS, local(DAY, 21))
        assertEquals(listOf(DailyTotals(PKG, Usage(mins(60), Duration.ZERO, Duration.ZERO), launches = 1)), rows)
    }

    @Test
    fun `a package with a rule gets the same usage as usageOn`() {
        val gated: AppRule = rule(gates = listOf(openGate(1, minuteOfDay(19), minuteOfDay(20))))
        val sessions = listOf(session(local(DAY, 18, 30), local(DAY, 20, 30)))
        val now = local(DAY, 21)
        val expected = usageOn(DAY, sessions, gated, PARIS, now)
        val rows = dailyTotals(DAY, sessions, listOf(gated), PARIS, now)
        assertEquals(listOf(DailyTotals(PKG, expected, launches = 1)), rows)
        assertEquals(Usage(mins(60), mins(60), Duration.ZERO), expected)
    }

    @Test
    fun `launches count only sessions that start inside the quota day`() {
        val sessions = listOf(
            session(local(NEXT_DAY, 6, 30), local(NEXT_DAY, 7, 30)),
            session(local(NEXT_DAY, 10), local(NEXT_DAY, 10, 10))
        )
        val now = local(NEXT_DAY, 12)
        assertEquals(
            listOf(DailyTotals(PKG, Usage(mins(30), Duration.ZERO, Duration.ZERO), launches = 1)),
            dailyTotals(DAY, sessions, emptyList(), PARIS, now)
        )
        assertEquals(
            listOf(DailyTotals(PKG, Usage(mins(40), Duration.ZERO, Duration.ZERO), launches = 1)),
            dailyTotals(NEXT_DAY, sessions, emptyList(), PARIS, now)
        )
    }

    @Test
    fun `a still running session is counted up to now`() {
        val sessions = listOf(session(local(DAY, 18, 30), null))
        val rows = dailyTotals(DAY, sessions, emptyList(), PARIS, local(DAY, 18, 45))
        assertEquals(listOf(DailyTotals(PKG, Usage(mins(15), Duration.ZERO, Duration.ZERO), launches = 1)), rows)
    }

    @Test
    fun `rows are sorted by package name`() {
        val sessions = listOf(
            session(local(DAY, 10), local(DAY, 10, 5), OTHER_PKG),
            session(local(DAY, 11), local(DAY, 11, 5), PKG)
        )
        val rows = dailyTotals(DAY, sessions, emptyList(), PARIS, local(DAY, 12))
        assertEquals(listOf(PKG, OTHER_PKG), rows.map { it.packageName })
    }
}
