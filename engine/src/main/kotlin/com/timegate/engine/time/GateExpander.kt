package com.timegate.engine.time

import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** One concrete occurrence of a [Gate]. */
data class GateInstance(val gate: Gate, val interval: Interval)

/** Limits, totals and streaks count days from this local time, not from midnight (asked by the user). */
val DAY_START: LocalTime = LocalTime.of(7, 0)

/** The quota day named [date]: from [DAY_START] on [date] to [DAY_START] the next day; 23 h or 25 h on DST. */
fun quotaDay(date: LocalDate, zone: ZoneId) = Interval(
    date.atTime(DAY_START).atZone(zone).toInstant(),
    date.plusDays(1).atTime(DAY_START).atZone(zone).toInstant()
)

/** The quota day [instant] falls in: before [DAY_START] it is still the day before. */
fun quotaDate(instant: Instant, zone: ZoneId): LocalDate {
    val local = instant.atZone(zone)
    return if (local.toLocalTime() < DAY_START) local.toLocalDate().minusDays(1) else local.toLocalDate()
}

/** All non-empty occurrences that overlap [window]. */
fun expandGates(gates: List<Gate>, window: Interval, zone: ZoneId): List<GateInstance> {
    // One day early, for gates that started yesterday and cross midnight.
    val first = window.start.atZone(zone).toLocalDate().minusDays(1)
    val last = window.end.atZone(zone).toLocalDate()
    return generateSequence(first) { it.plusDays(1) }
        .takeWhile { it <= last }
        .flatMap { date ->
            gates.asSequence()
                // start == end is invalid input, not a 24 h gate.
                .filter { date.dayOfWeek in it.days && it.startMin != it.endMin }
                .map { GateInstance(it, occurrence(it, date, zone)) }
        }
        .filterNot { it.interval.intersect(window).isEmpty }
        .toList()
}

/** Time covered by Closed Gates. */
fun List<GateInstance>.closedTime(): List<Interval> = intervalsOf(GateType.CLOSED).union()

/** Time covered by Open Gates and by no Closed Gate. */
fun List<GateInstance>.openTime(): List<Interval> = intervalsOf(GateType.OPEN).subtract(closedTime())

private fun List<GateInstance>.intervalsOf(type: GateType) = filter { it.gate.type == type }.map { it.interval }

private fun occurrence(gate: Gate, date: LocalDate, zone: ZoneId): Interval {
    val endDate = if (gate.endMin <= gate.startMin) date.plusDays(1) else date
    return Interval(instantAt(date, gate.startMin, zone), instantAt(endDate, gate.endMin, zone))
}

/** A time inside a DST gap moves forward; a repeated time takes the earlier offset (java.time rules). */
private fun instantAt(date: LocalDate, minute: Int, zone: ZoneId): Instant = if (minute == MINUTES_PER_DAY) {
    date.plusDays(1).atStartOfDay(zone).toInstant()
} else {
    ZonedDateTime.of(date, LocalTime.of(minute / MINUTES_PER_HOUR, minute % MINUTES_PER_HOUR), zone).toInstant()
}
