package com.timegate.engine.report

import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.dailyTotals
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

private const val WEEK = 7L
private const val TOP_APPS = 3
private val REPORT_TIME: LocalTime = LocalTime.of(9, 0)

data class AppTime(val packageName: String, val time: Duration)

data class DayTime(val date: LocalDate, val time: Duration)

/**
 * [total] is the 7 days before today, [previousTotal] the 7 days before those. [topApps] is from [total].
 * [days] are the 7 days of [total], oldest first.
 */
data class WeekReport(
    val total: Duration,
    val previousTotal: Duration,
    val topApps: List<AppTime>,
    val days: List<DayTime> = emptyList()
)

/**
 * The day with the least time, the earlier one on a tie; null when no day has any time. A zero day is skipped:
 * it may be a day before the app had any data.
 */
fun bestDay(days: List<DayTime>): DayTime? = days
    .filter { !it.time.isZero }
    .minWithOrNull(compareBy<DayTime> { it.time }.thenBy { it.date })

/** The [count] apps with the most time over all [totals] rows, most first, ties by package name. */
fun topApps(totals: List<DailyTotals>, count: Int): List<AppTime> = totals
    .groupBy { it.packageName }
    .map { (packageName, rows) -> AppTime(packageName, rows.sumOfDurations()) }
    .sortedWith(compareByDescending<AppTime> { it.time }.thenBy { it.packageName })
    .take(count)

/** Full local days only, so today is not included. A running session counts up to [now]. Top 3 apps. */
fun weekReport(today: LocalDate, sessions: List<UsageSession>, zone: ZoneId, now: Instant): WeekReport {
    // Without rules all time on screen is in the total.
    fun totals(date: LocalDate) = dailyTotals(date, sessions, emptyList(), zone, now)

    val week = (WEEK downTo 1L).map { today.minusDays(it) }.associateWith(::totals)
    val current = week.values.flatten()
    return WeekReport(
        total = current.sumOfDurations(),
        previousTotal = (WEEK + 1..WEEK * 2).flatMap { totals(today.minusDays(it)) }.sumOfDurations(),
        topApps = topApps(current, TOP_APPS),
        days = week.map { (date, rows) -> DayTime(date, rows.sumOfDurations()) }
    )
}

/** True if a Monday 09:00 (local) has passed since [lastShownAt]; always true when it is null. */
fun weeklyReportDue(lastShownAt: Instant?, now: Instant, zone: ZoneId): Boolean {
    val monday = now.atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun reportTime(date: LocalDate) = date.atTime(REPORT_TIME).atZone(zone).toInstant()
    val latest = reportTime(monday).takeIf { it <= now } ?: reportTime(monday.minusWeeks(1))
    return lastShownAt == null || lastShownAt < latest
}

private fun List<DailyTotals>.sumOfDurations(): Duration = fold(Duration.ZERO) { sum, row -> sum + row.usage.total }
