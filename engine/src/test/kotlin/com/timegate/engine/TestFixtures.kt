package com.timegate.engine

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

// Shared builders for the :engine tests. Every instant is fixed; nothing here reads the system clock.

const val PKG = "com.test.app"
const val OTHER_PKG = "com.test.other"

val PARIS: ZoneId = ZoneId.of("Europe/Paris")
val NEW_YORK: ZoneId = ZoneId.of("America/New_York")

/** Monday 2026-06-15: summer, so no DST change inside the day. */
val DAY: LocalDate = LocalDate.of(2026, 6, 15)
val NEXT_DAY: LocalDate = DAY.plusDays(1)

val ALL_DAYS: Set<DayOfWeek> = DayOfWeek.entries.toSet()

fun local(date: LocalDate, hour: Int, minute: Int = 0, second: Int = 0, zone: ZoneId = PARIS): Instant =
    ZonedDateTime.of(date.atTime(hour, minute, second), zone).toInstant()

/** Local midnight to local midnight, for tests about the clock day rather than the quota day. */
fun calendarDay(date: LocalDate, zone: ZoneId = PARIS) = com.timegate.engine.time.Interval(
    date.atStartOfDay(zone).toInstant(),
    date.plusDays(1).atStartOfDay(zone).toInstant()
)

fun utc(text: String): Instant = Instant.parse(text)

fun mins(n: Long): Duration = Duration.ofMinutes(n)

/** Minutes of local day as used by [Gate]: 19:00 is 1140, 24:00 is 1440. */
fun minuteOfDay(hour: Int, minute: Int = 0): Int = hour * 60 + minute

fun gate(id: Long, type: GateType, startMin: Int, endMin: Int, days: Set<DayOfWeek> = ALL_DAYS): Gate =
    Gate(id, type, startMin, endMin, days)

fun openGate(id: Long, startMin: Int, endMin: Int, days: Set<DayOfWeek> = ALL_DAYS): Gate =
    gate(id, GateType.OPEN, startMin, endMin, days)

fun closedGate(id: Long, startMin: Int, endMin: Int, days: Set<DayOfWeek> = ALL_DAYS): Gate =
    gate(id, GateType.CLOSED, startMin, endMin, days)

/** Open 19:00-20:00 every day: the gate used by most Q-cases. */
val OPEN_EVENING: Gate = openGate(1, minuteOfDay(19), minuteOfDay(20))

/** Default rule from the PLAN table header: limit 60 min, Open 19-20 daily, 5 min warning. */
fun rule(
    limit: Duration? = mins(60),
    cap: Duration? = null,
    gates: List<Gate> = listOf(OPEN_EVENING),
    warnBefore: Duration = mins(5)
): AppRule = AppRule(PKG, limit, cap, warnBefore, gates)

fun session(start: Instant, end: Instant? = null, pkg: String = PKG): UsageSession = UsageSession(pkg, start, end)
