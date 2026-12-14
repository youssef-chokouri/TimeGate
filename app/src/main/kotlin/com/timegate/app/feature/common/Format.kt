package com.timegate.app.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.timegate.app.R
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

private const val MINUTES_PER_HOUR = 60

@Composable
fun durationText(minutes: Long): String = when {
    minutes < MINUTES_PER_HOUR -> stringResource(R.string.minutes, minutes)
    minutes % MINUTES_PER_HOUR == 0L -> stringResource(R.string.hours, minutes / MINUTES_PER_HOUR)
    else -> stringResource(R.string.hours_minutes, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
}

/** Minutes from 00:00 as 24 h clock; 1440 is shown as 24:00. */
fun clockText(minuteOfDay: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / MINUTES_PER_HOUR, minuteOfDay % MINUTES_PER_HOUR)

fun timeText(instant: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone).format(instant)

fun dayText(day: DayOfWeek): String = day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

fun dayLetter(day: DayOfWeek): String = day.getDisplayName(TextStyle.NARROW, Locale.getDefault())

fun dayName(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, Locale.getDefault())

/** "8 Dec" style. */
fun shortDateText(date: LocalDate): String = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(date)

/** "Every day", or the short day names in week order. */
@Composable
fun daysText(days: Set<DayOfWeek>): String = if (days.size == DayOfWeek.entries.size) {
    stringResource(R.string.every_day)
} else {
    DayOfWeek.entries.filter { it in days }.joinToString(", ") { dayText(it) }
}
