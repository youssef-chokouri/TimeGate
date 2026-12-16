package com.timegate.engine.stats

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.GateType
import com.timegate.engine.model.UsageSession
import com.timegate.engine.openGate
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

// 2026-10-25: at 03:00 CEST the clock goes back to 02:00 CET, so this local day has 25 hours.
private val FALL_BACK_DAY: LocalDate = LocalDate.of(2026, 10, 25)
private val FAR_LATER: Instant = local(NEXT_DAY.plusDays(30), 0)

/** Expected 24 hourly values; every hour not listed is zero. */
private fun hours(vararg entries: Pair<Int, Duration>): List<Duration> =
    List(24) { Duration.ZERO }.toMutableList().also { list -> entries.forEach { (hour, time) -> list[hour] = time } }

class StatsTest {
    @Test
    fun `a session is split at clock hours`() {
        val sessions = listOf(UsageSession(PKG, local(DAY, 10, 30), local(DAY, 11, 15)))
        assertEquals(hours(10 to mins(30), 11 to mins(15)), hourlyUsage(DAY, sessions, PARIS, FAR_LATER))
    }

    @Test
    fun `a session crossing the 07-00 day start counts only its part on each day`() {
        val sessions = listOf(UsageSession(PKG, local(NEXT_DAY, 6, 30), local(NEXT_DAY, 7, 30)))
        assertEquals(hours(6 to mins(30)), hourlyUsage(DAY, sessions, PARIS, FAR_LATER))
        assertEquals(hours(7 to mins(30)), hourlyUsage(NEXT_DAY, sessions, PARIS, FAR_LATER))
    }

    @Test
    fun `sessions on other days are ignored`() {
        val sessions = listOf(UsageSession(PKG, local(NEXT_DAY, 10), local(NEXT_DAY, 11)))
        assertEquals(hours(), hourlyUsage(DAY, sessions, PARIS, FAR_LATER))
    }

    @Test
    fun `a running session counts up to now only`() {
        val sessions = listOf(UsageSession(PKG, local(DAY, 18, 30), null))
        assertEquals(hours(18 to mins(15)), hourlyUsage(DAY, sessions, PARIS, local(DAY, 18, 45)))
    }

    @Test
    fun `a running session that started before 07-00 is clipped to the end of its day`() {
        val sessions = listOf(UsageSession(PKG, local(NEXT_DAY, 6, 30), null))
        assertEquals(hours(6 to mins(30)), hourlyUsage(DAY, sessions, PARIS, local(NEXT_DAY, 7, 10)))
    }

    @Test
    fun `on a 25 hour day both 02 00 hours land in index 2`() {
        // The quota day before the change runs 07:00 to 07:00 and holds the repeated hour.
        val day = FALL_BACK_DAY.minusDays(1)
        val sessions = listOf(UsageSession(PKG, local(day, 7), local(FALL_BACK_DAY, 7)))
        val expected = List(24) { if (it == 2) mins(120) else mins(60) }
        assertEquals(expected, hourlyUsage(day, sessions, PARIS, FAR_LATER))
    }

    @Test
    fun `closed 22 to 07 every day gives the early morning and the late night`() {
        val gates = listOf(closedGate(1, minuteOfDay(22), minuteOfDay(7)))
        assertEquals(
            listOf(DaySegment(GateType.CLOSED, 0, 420), DaySegment(GateType.CLOSED, 1320, 1440)),
            daySegments(gates, DayOfWeek.MONDAY)
        )
    }

    @Test
    fun `an overnight gate on one day spills into the next day only`() {
        val gates = listOf(closedGate(1, minuteOfDay(22), minuteOfDay(7), setOf(DayOfWeek.MONDAY)))
        assertEquals(listOf(DaySegment(GateType.CLOSED, 1320, 1440)), daySegments(gates, DayOfWeek.MONDAY))
        assertEquals(listOf(DaySegment(GateType.CLOSED, 0, 420)), daySegments(gates, DayOfWeek.TUESDAY))
        assertEquals(emptyList(), daySegments(gates, DayOfWeek.SUNDAY))
    }

    @Test
    fun `segments are sorted by start and mix open and closed gates`() {
        val gates = listOf(
            openGate(1, minuteOfDay(19), minuteOfDay(20)),
            closedGate(2, minuteOfDay(22), minuteOfDay(7))
        )
        assertEquals(
            listOf(
                DaySegment(GateType.CLOSED, 0, 420),
                DaySegment(GateType.OPEN, 1140, 1200),
                DaySegment(GateType.CLOSED, 1320, 1440)
            ),
            daySegments(gates, DayOfWeek.MONDAY)
        )
    }

    @Test
    fun `a gate from 00 00 to 24 00 is one full day segment`() {
        assertEquals(
            listOf(DaySegment(GateType.OPEN, 0, 1440)),
            daySegments(listOf(openGate(1, 0, 1440)), DayOfWeek.MONDAY)
        )
    }

    @Test
    fun `a gate that does not start on this day gives no segment`() {
        val gates = listOf(openGate(1, minuteOfDay(19), minuteOfDay(20), setOf(DayOfWeek.TUESDAY)))
        assertEquals(emptyList(), daySegments(gates, DayOfWeek.MONDAY))
    }
}
