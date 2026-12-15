package com.timegate.engine.report

import com.timegate.engine.DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.Usage
import com.timegate.engine.session
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportTest {
    private fun totals(packageName: String, minutes: Long) =
        DailyTotals(packageName, Usage(mins(minutes), Duration.ZERO, Duration.ZERO), launches = 0)

    private fun week(now: Instant, vararg sessions: UsageSession) = weekReport(DAY, sessions.toList(), PARIS, now)

    private data class DueCase(val lastShownAt: Instant, val now: Instant, val due: Boolean)

    private val mar23: LocalDate = LocalDate.of(2026, 3, 23)
    private val mar30: LocalDate = LocalDate.of(2026, 3, 30)
    private val oct19: LocalDate = LocalDate.of(2026, 10, 19)
    private val oct26: LocalDate = LocalDate.of(2026, 10, 26)

    @Test
    fun `topApps adds up each package over all rows, most first, ties by name, at most count`() {
        val rows = listOf(
            totals("b.app", 30),
            totals("a.app", 10),
            totals("c.app", 50),
            totals("a.app", 25),
            totals("d.app", 30)
        )
        val all = listOf(
            AppTime("c.app", mins(50)),
            AppTime("a.app", mins(35)),
            AppTime("b.app", mins(30)),
            AppTime("d.app", mins(30))
        )
        assertEquals(all.take(3), topApps(rows, 3))
        assertEquals(all, topApps(rows, 10))
        assertEquals(emptyList(), topApps(rows, 0))
        assertEquals(emptyList(), topApps(emptyList(), 3))
    }

    @Test
    fun `week total covers the 7 full days before today and previous total the 7 days before those`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(1), 10), local(DAY.minusDays(1), 11, 30)), // this week: 90 min
            session(local(DAY.minusDays(10), 10), local(DAY.minusDays(10), 11)), // previous week: 60 min
            session(local(DAY, 9), local(DAY, 10), OTHER_PKG), // today: not counted
            session(local(DAY.minusDays(15), 10), local(DAY.minusDays(15), 12)) // too old: not counted
        )
        assertEquals(WeekReport(mins(90), mins(60), listOf(AppTime(PKG, mins(90)))), report.copy(days = emptyList()))
    }

    @Test
    fun `days are the 7 full days before today, oldest first, each with its total`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(1), 10), local(DAY.minusDays(1), 11, 30)), // 90 min
            session(local(DAY.minusDays(7), 10), local(DAY.minusDays(7), 10, 20)), // 20 min
            session(local(DAY, 9), local(DAY, 10)) // today: not counted
        )
        val minutes = mapOf(1L to 90L, 7L to 20L)
        val expected = (7L downTo 1L).map { DayTime(DAY.minusDays(it), mins(minutes[it] ?: 0)) }
        assertEquals(expected, report.days)
    }

    @Test
    fun `bestDay is the day with the least time, the earlier one on a tie`() {
        val day = { daysAgo: Long, minutes: Long -> DayTime(DAY.minusDays(daysAgo), mins(minutes)) }
        assertEquals(day(5, 10), bestDay(listOf(day(7, 30), day(6, 20), day(5, 10), day(4, 10), day(3, 40))))
    }

    @Test
    fun `bestDay skips a zero day, which may be a day before the app was installed`() {
        val day = { daysAgo: Long, minutes: Long -> DayTime(DAY.minusDays(daysAgo), mins(minutes)) }
        assertEquals(day(5, 10), bestDay(listOf(day(7, 0), day(6, 20), day(5, 10), day(4, 40))))
    }

    @Test
    fun `bestDay is null when every day is zero or there are no days`() {
        assertNull(bestDay(listOf(DayTime(DAY, Duration.ZERO), DayTime(DAY.plusDays(1), Duration.ZERO))))
        assertNull(bestDay(emptyList()))
    }

    @Test
    fun `a session that runs into today is clipped at the start of today`() {
        val report = week(
            local(DAY, 0, 30),
            session(local(DAY.minusDays(1), 23), local(DAY, 1)) // 23:00 to 00:00 counts
        )
        assertEquals(mins(60), report.total)
    }

    @Test
    fun `a session that crosses the start of the week is split between the two weeks`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(8), 23), local(DAY.minusDays(7), 1))
        )
        assertEquals(mins(60), report.total)
        assertEquals(mins(60), report.previousTotal)
    }

    @Test
    fun `a running session counts up to now, clipped at the start of today`() {
        val report = week(
            local(DAY, 0, 30),
            session(local(DAY.minusDays(1), 22), null)
        )
        assertEquals(mins(120), report.total)
        assertEquals(listOf(AppTime(PKG, mins(120))), report.topApps)
    }

    @Test
    fun `sessions that only touch the range edges add nothing to that range`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(8), 22), local(DAY.minusDays(7), 0)), // ends exactly at week start
            session(local(DAY, 0), local(DAY, 1)) // starts exactly at today
        )
        assertEquals(Duration.ZERO, report.total)
        assertEquals(mins(120), report.previousTotal)
    }

    @Test
    fun `durations are exact to the millisecond`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(1), 10, 0, 0).plusMillis(250), local(DAY.minusDays(1), 10, 0, 1))
        )
        assertEquals(Duration.ofMillis(750), report.total)
    }

    @Test
    fun `top apps are the top 3 of this week only, ignoring the previous week`() {
        val report = week(
            local(DAY, 12),
            session(local(DAY.minusDays(1), 8), local(DAY.minusDays(1), 8, 10), "a1.app"),
            session(local(DAY.minusDays(2), 8), local(DAY.minusDays(2), 9), "a2.app"),
            session(local(DAY.minusDays(3), 8), local(DAY.minusDays(3), 8, 30), "a3.app"),
            session(local(DAY.minusDays(4), 8), local(DAY.minusDays(4), 8, 45), "a4.app"),
            session(local(DAY.minusDays(5), 8), local(DAY.minusDays(5), 8, 5), "a5.app"),
            session(local(DAY.minusDays(10), 8), local(DAY.minusDays(10), 18), "old.app")
        )
        assertEquals(
            listOf(AppTime("a2.app", mins(60)), AppTime("a4.app", mins(45)), AppTime("a3.app", mins(30))),
            report.topApps
        )
    }

    @Test
    fun `no sessions give zero totals and no top apps`() {
        assertEquals(
            WeekReport(Duration.ZERO, Duration.ZERO, emptyList()),
            week(local(DAY, 12)).copy(days = emptyList())
        )
    }

    @Test
    fun `weeklyReportDue is true when no report was ever shown`() {
        assertTrue(weeklyReportDue(null, local(DAY, 8), PARIS))
    }

    @Test
    fun `weeklyReportDue is true once a Monday 09 00 local has passed since the last report`() {
        val monday = DAY
        val lastMonday = DAY.minusDays(7)
        val cases = listOf(
            // The most recent Monday 09:00 is last Monday 09:00 until today's 09:00 arrives.
            DueCase(local(lastMonday, 9), local(monday, 8, 59, 59).plusMillis(999), false),
            DueCase(local(lastMonday, 9).minusMillis(1), local(monday, 8, 59, 59).plusMillis(999), true),
            DueCase(local(lastMonday, 9), local(monday, 9), true),
            DueCase(local(monday, 9), local(monday, 9), false),
            DueCase(local(monday, 9), local(monday, 12), false),
            DueCase(local(monday, 8), local(monday, 9), true),
            DueCase(local(lastMonday, 9, 30), local(monday, 8, 59, 59).plusMillis(999), false),
            // Shown on Sunday night: the next report is due on Monday 09:00.
            DueCase(local(DAY.minusDays(1), 23), local(monday, 8), false),
            DueCase(local(lastMonday, 9), local(DAY.minusDays(1), 23, 59, 59), false),
            // Spring DST change (2026-03-29) happens the week before: 09:00 local is 09:00 Paris time.
            DueCase(local(mar23, 9), local(mar30, 9), true),
            DueCase(local(mar30, 9).minusMillis(1), local(mar30, 9), true),
            DueCase(local(mar23, 9), local(mar30, 8, 59, 59).plusMillis(999), false),
            // Autumn DST change (2026-10-25) happens the week before.
            DueCase(local(oct19, 9), local(oct26, 9), true),
            DueCase(local(oct26, 9).minusMillis(1), local(oct26, 9), true),
            DueCase(local(oct19, 9), local(oct26, 8, 59, 59).plusMillis(999), false)
        )
        cases.forEach {
            assertEquals(
                it.due,
                weeklyReportDue(it.lastShownAt, it.now, PARIS),
                "lastShownAt=${it.lastShownAt} now=${it.now}"
            )
        }
    }
}
