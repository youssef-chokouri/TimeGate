package com.timegate.engine.mode

import com.timegate.engine.ALL_DAYS
import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.local
import com.timegate.engine.minuteOfDay
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Monday 2026-06-15 is DAY; Tuesday 2026-06-16 is NEXT_DAY.
private val NIGHT = Window(minuteOfDay(23), minuteOfDay(7), ALL_DAYS)
private val BEDTIME = Modes(bedtime = NIGHT)

class ModesTest {
    @Test
    fun `bedtimeActive is true inside the overnight window and false at its half-open end`() {
        val cases = listOf(
            local(DAY, 22, 59) to false,
            local(DAY, 23, 0) to true,
            local(DAY, 23, 30) to true,
            local(NEXT_DAY, 6, 59, 59).plusMillis(999) to true,
            local(NEXT_DAY, 7, 0) to false
        )
        cases.forEach { (now, expected) -> assertEquals(expected, bedtimeActive(BEDTIME, now, PARIS), "at $now") }
    }

    @Test
    fun `bedtimeActive is false without a bedtime window`() {
        assertFalse(bedtimeActive(Modes(), local(DAY, 23, 30), PARIS))
    }

    @Test
    fun `an overnight bedtime on a day mask covers the night of its start day only`() {
        val modes = Modes(bedtime = Window(minuteOfDay(23), minuteOfDay(7), setOf(DayOfWeek.MONDAY)))
        assertTrue(bedtimeActive(modes, local(NEXT_DAY, 0, 30), PARIS)) // Monday night, after midnight
        assertFalse(bedtimeActive(modes, local(DAY, 0, 30), PARIS)) // Sunday night, Sunday not in the mask
        assertFalse(bedtimeActive(modes, local(NEXT_DAY.plusDays(1), 0, 30), PARIS)) // Tuesday night, not in the mask
    }

    @Test
    fun `bedtime blocks a ruled app until the window ends`() {
        assertEquals(
            Decision.Block(BlockReason.BEDTIME, local(NEXT_DAY, 7), null),
            pauseFor(PKG, hasRule = true, BEDTIME, local(DAY, 23, 30), PARIS)
        )
    }

    @Test
    fun `bedtime does not block an app without a rule that is not a focus app`() {
        assertNull(pauseFor(PKG, hasRule = false, BEDTIME, local(DAY, 23, 30), PARIS))
    }

    @Test
    fun `bedtime blocks a focus app that has no rule`() {
        val modes = BEDTIME.copy(focusApps = setOf(PKG))
        assertEquals(
            Decision.Block(BlockReason.BEDTIME, local(NEXT_DAY, 7), null),
            pauseFor(PKG, hasRule = false, modes, local(DAY, 23, 30), PARIS)
        )
    }

    @Test
    fun `bedtime wins over focus and ignores a running break`() {
        val modes = BEDTIME.copy(focusApps = setOf(PKG), focusOn = true, breakUntil = local(DAY, 23, 45))
        assertEquals(
            Decision.Block(BlockReason.BEDTIME, local(NEXT_DAY, 7), null),
            pauseFor(PKG, hasRule = true, modes, local(DAY, 23, 30), PARIS)
        )
    }

    @Test
    fun `focus switched on by hand pauses a focus app until the next local midnight`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true)
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 0), null),
            pauseFor(PKG, hasRule = false, modes, local(DAY, 14), PARIS)
        )
    }

    @Test
    fun `timed focus blocks until focusUntil`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true, focusUntil = local(DAY, 14, 25))
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(DAY, 14, 25), null),
            pauseFor(PKG, hasRule = false, modes, local(DAY, 14), PARIS)
        )
    }

    @Test
    fun `timed focus is over at focusUntil`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true, focusUntil = local(DAY, 14, 25))
        assertNull(pauseFor(PKG, hasRule = false, modes, local(DAY, 14, 25), PARIS))
    }

    @Test
    fun `timed focus that crosses midnight blocks until focusUntil, and again after midnight`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true, focusUntil = local(NEXT_DAY, 1))
        val expected = Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 1), null)
        assertEquals(expected, pauseFor(PKG, hasRule = false, modes, local(DAY, 23), PARIS))
        assertEquals(expected, pauseFor(PKG, hasRule = false, modes, local(NEXT_DAY, 0, 30), PARIS))
    }

    @Test
    fun `next pause change includes focusUntil`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true, focusUntil = local(DAY, 14, 25))
        assertEquals(local(DAY, 14, 25), nextPauseChange(modes, local(DAY, 14), PARIS))
    }

    @Test
    fun `scheduledFocusEnd is the end of the running focus window, null outside one`() {
        val modes = Modes(focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12))))
        assertEquals(local(DAY, 12), scheduledFocusEnd(modes, local(DAY, 10), PARIS))
        assertNull(scheduledFocusEnd(modes, local(DAY, 12), PARIS))
    }

    @Test
    fun `windowLength counts across midnight, and an equal start and end is a whole day`() {
        val hours = { h: Long -> java.time.Duration.ofHours(h) }
        assertEquals(hours(8), windowLength(Window(1380, 420)))
        assertEquals(hours(8), windowLength(Window(540, 1020)))
        assertEquals(hours(6), windowLength(Window(1080, 1440)))
        assertEquals(hours(24), windowLength(Window(600, 600)))
    }

    @Test
    fun `focus does not pause an app outside the focus apps`() {
        val modes = Modes(focusApps = setOf(OTHER_PKG), focusOn = true)
        assertNull(pauseFor(PKG, hasRule = false, modes, local(DAY, 14), PARIS))
    }

    @Test
    fun `a running break switches focus off, and focus applies again at the break end`() {
        val modes = Modes(focusApps = setOf(PKG), focusOn = true, breakUntil = local(DAY, 14, 20))
        assertNull(pauseFor(PKG, hasRule = false, modes, local(DAY, 14), PARIS))
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 0), null),
            pauseFor(PKG, hasRule = false, modes, local(DAY, 14, 20), PARIS)
        )
    }

    @Test
    fun `focus window pauses until the end of the covering stretch of touching or overlapping windows`() {
        val windows = listOf(
            Window(minuteOfDay(9), minuteOfDay(10)),
            Window(minuteOfDay(10), minuteOfDay(11)), // touches the one before
            Window(minuteOfDay(10, 30), minuteOfDay(12)), // overlaps the one before
            Window(minuteOfDay(13), minuteOfDay(14)) // separate stretch
        )
        val modes = Modes(focusApps = setOf(PKG), focusWindows = windows)
        val expected = Decision.Block(BlockReason.FOCUS, local(DAY, 12), null)
        assertEquals(expected, pauseFor(PKG, false, modes, local(DAY, 9, 30), PARIS))
        assertEquals(expected, pauseFor(PKG, false, modes, local(DAY, 11, 45), PARIS))
        assertNull(pauseFor(PKG, false, modes, local(DAY, 12), PARIS))
    }

    @Test
    fun `focus window end wins over the end of the day when focus is also on by hand`() {
        val modes = Modes(
            focusApps = setOf(PKG),
            focusOn = true,
            focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12)))
        )
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(DAY, 12), null),
            pauseFor(PKG, false, modes, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `overnight focus window runs until its end on the next day`() {
        val modes = Modes(focusApps = setOf(PKG), focusWindows = listOf(Window(minuteOfDay(22), minuteOfDay(6))))
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 6), null),
            pauseFor(PKG, false, modes, local(DAY, 23), PARIS)
        )
    }

    @Test
    fun `focus window applies only on its days`() {
        val modes = Modes(
            focusApps = setOf(PKG),
            focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12), setOf(DayOfWeek.TUESDAY)))
        )
        assertNull(pauseFor(PKG, false, modes, local(DAY, 10), PARIS))
        assertEquals(
            Decision.Block(BlockReason.FOCUS, local(NEXT_DAY, 12), null),
            pauseFor(PKG, false, modes, local(NEXT_DAY, 10), PARIS)
        )
    }

    @Test
    fun `nextPauseChange is null with no modes`() {
        assertNull(nextPauseChange(Modes(), local(DAY, 14), PARIS))
    }

    @Test
    fun `nextPauseChange is the bedtime start, then its end once inside the window`() {
        assertEquals(local(DAY, 23), nextPauseChange(BEDTIME, local(DAY, 14), PARIS))
        assertEquals(local(NEXT_DAY, 7), nextPauseChange(BEDTIME, local(DAY, 23, 30), PARIS))
    }

    @Test
    fun `nextPauseChange is strictly after now for focus windows`() {
        val modes = Modes(focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12))))
        assertEquals(local(DAY, 9), nextPauseChange(modes, local(DAY, 8), PARIS))
        assertEquals(local(DAY, 12), nextPauseChange(modes, local(DAY, 9), PARIS))
        assertEquals(local(NEXT_DAY, 9), nextPauseChange(modes, local(DAY, 12), PARIS))
    }

    @Test
    fun `nextPauseChange is the end of a break that is still running`() {
        val modes = Modes(breakUntil = local(DAY, 14, 20))
        assertEquals(local(DAY, 14, 20), nextPauseChange(modes, local(DAY, 14), PARIS))
        assertNull(nextPauseChange(modes, local(DAY, 14, 20), PARIS))
    }

    @Test
    fun `nextPauseChange takes the earliest of window edges and the break end`() {
        val modes = BEDTIME.copy(
            focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12))),
            breakUntil = local(DAY, 14, 20)
        )
        assertEquals(local(DAY, 9), nextPauseChange(modes, local(DAY, 8), PARIS))
        assertEquals(local(DAY, 14, 20), nextPauseChange(modes, local(DAY, 13), PARIS))
    }

    @Test
    fun `manual focus has no scheduled edge, so nextPauseChange is null`() {
        assertNull(nextPauseChange(Modes(focusApps = setOf(PKG), focusOn = true), local(DAY, 14), PARIS))
    }

    @Test
    fun `nextPauseChange of a focus window on another day is that day's start`() {
        val modes = Modes(focusWindows = listOf(Window(minuteOfDay(9), minuteOfDay(12), setOf(DayOfWeek.TUESDAY))))
        assertEquals(local(NEXT_DAY, 9), nextPauseChange(modes, local(DAY, 8), PARIS))
    }
}
