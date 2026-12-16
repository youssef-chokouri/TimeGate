package com.timegate.engine.report

import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

val RETENTION_CHOICES = listOf(30, 90, 365)

const val DEFAULT_RETENTION_DAYS = 90

private const val MIN_DAILY_DAYS = 365

/** Sessions and events that ended before [eventsBefore] go; daily totals dated before [dailyBefore] go. */
data class Cutoffs(val eventsBefore: Instant, val dailyBefore: LocalDate)

/**
 * [days] full days before today are kept: events from the start of the day `today - days`.
 * Daily totals are tiny and are kept for at least 365 days.
 */
fun retentionCutoffs(days: Int, now: Instant, zone: ZoneId): Cutoffs {
    val today = quotaDate(now, zone)
    return Cutoffs(
        eventsBefore = quotaDay(today.minusDays(days.toLong()), zone).start,
        dailyBefore = today.minusDays(maxOf(days, MIN_DAILY_DAYS).toLong())
    )
}
