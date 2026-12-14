package com.timegate.engine.time

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.PARIS
import com.timegate.engine.local
import com.timegate.engine.minuteOfDay
import com.timegate.engine.openGate
import com.timegate.engine.quota.usageOn
import com.timegate.engine.rule
import com.timegate.engine.session
import com.timegate.engine.utc
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GateExpanderTest {
    private val springDay = LocalDate.of(2026, 3, 29)
    private val fallDay = LocalDate.of(2026, 10, 25)

    @Test
    fun `Q20 DST spring gap 02-00 to 03-00 has zero length, is skipped that day, and returns the next day`() {
        val gap = listOf(openGate(1, minuteOfDay(2), minuteOfDay(3)))
        assertTrue(expandGates(gap, quotaDay(springDay, PARIS), PARIS).isEmpty())

        val nextDay = expandGates(gap, quotaDay(springDay.plusDays(1), PARIS), PARIS).single().interval
        assertEquals(Interval(utc("2026-03-30T00:00:00Z"), utc("2026-03-30T01:00:00Z")), nextDay)
    }

    @Test
    fun `Q21 DST spring gate 01-30 to 03-30 lasts one real hour`() {
        val gate = listOf(openGate(1, minuteOfDay(1, 30), minuteOfDay(3, 30)))
        val instance = expandGates(gate, quotaDay(springDay, PARIS), PARIS).single().interval
        assertEquals(Interval(utc("2026-03-29T00:30:00Z"), utc("2026-03-29T01:30:00Z")), instance)
        assertEquals(Duration.ofHours(1), instance.duration)

        val r = rule(gates = gate)
        val s = listOf(session(utc("2026-03-29T00:30:00Z"), utc("2026-03-29T01:30:00Z")))
        val u = usageOn(springDay, s, r, PARIS, utc("2026-03-29T12:00:00Z"))
        assertEquals(Duration.ofHours(1), u.inOpenGate)
        assertEquals(Duration.ZERO, u.counted)
    }

    @Test
    fun `Q22 DST fall-back gate 02-00 to 03-00 starts at the first 02-00 and lasts two real hours`() {
        val gate = listOf(openGate(1, minuteOfDay(2), minuteOfDay(3)))
        val instance = expandGates(gate, quotaDay(fallDay, PARIS), PARIS).single().interval
        assertEquals(Interval(utc("2026-10-25T00:00:00Z"), utc("2026-10-25T02:00:00Z")), instance)
        assertEquals(Duration.ofHours(2), instance.duration)
        assertEquals(Duration.ofHours(25), quotaDay(fallDay, PARIS).duration)
    }

    @Test
    fun `quota day runs from local midnight to the next local midnight`() {
        assertEquals(Interval(local(DAY, 0), local(NEXT_DAY, 0)), quotaDay(DAY, PARIS))
    }

    @Test
    fun `occurrences are not clipped to the window and an overnight gate from the day before still overlaps`() {
        val overnight = listOf(openGate(1, minuteOfDay(22), minuteOfDay(2)))
        val instances = expandGates(overnight, quotaDay(DAY, PARIS), PARIS).map { it.interval }
        assertEquals(
            listOf(
                Interval(local(DAY.minusDays(1), 22), local(DAY, 2)),
                Interval(local(DAY, 22), local(NEXT_DAY, 2))
            ),
            instances
        )
    }

    @Test
    fun `expandGates ignores gates whose mask does not match and keeps the gate id`() {
        val mondayOnly = listOf(openGate(9, minuteOfDay(10), minuteOfDay(11), setOf(java.time.DayOfWeek.MONDAY)))
        val tuesday = DAY.plusDays(1)
        assertTrue(expandGates(mondayOnly, quotaDay(tuesday, PARIS), PARIS).isEmpty())
        assertEquals(9L, expandGates(mondayOnly, quotaDay(DAY, PARIS), PARIS).single().gate.id)
    }
}
