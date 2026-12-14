package com.timegate.engine.stats

import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import com.timegate.engine.time.MINUTES_PER_DAY
import com.timegate.engine.time.quotaDay
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val HOURS = 24

/**
 * Time on screen per local clock hour of [date], 24 entries. A running session counts up to [now].
 * On a 25-hour day the repeated hour holds both hours.
 */
fun hourlyUsage(date: LocalDate, sessions: List<UsageSession>, zone: ZoneId, now: Instant): List<Duration> {
    val day = quotaDay(date, zone)
    val hours = MutableList(HOURS) { Duration.ZERO }
    sessions.forEach { session ->
        var from = maxOf(session.start, day.start)
        val end = minOf(session.end ?: now, day.end)
        while (from < end) {
            val local = from.atZone(zone)
            val to = minOf(local.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant(), end)
            hours[local.hour] = hours[local.hour] + Duration.between(from, to)
            from = to
        }
    }
    return hours
}

/** A piece of a gate inside one day, in minutes from 00:00. [endMin] is at most 1440. */
data class DaySegment(val type: GateType, val startMin: Int, val endMin: Int)

/**
 * What to draw on the 24 h bar for [day]: gates starting that day, cut at midnight, plus the part of the
 * previous day's overnight gates that runs into it. Sorted by start.
 */
fun daySegments(gates: List<Gate>, day: DayOfWeek): List<DaySegment> = gates
    .filter { it.startMin != it.endMin }
    .flatMap { gate ->
        val overnight = gate.endMin < gate.startMin
        val end = if (overnight) MINUTES_PER_DAY else gate.endMin
        listOfNotNull(
            DaySegment(gate.type, gate.startMin, end).takeIf { day in gate.days },
            DaySegment(gate.type, 0, gate.endMin)
                .takeIf { overnight && gate.endMin > 0 && day.minus(1) in gate.days }
        )
    }
    .sortedBy { it.startMin }
