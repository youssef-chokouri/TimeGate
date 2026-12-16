package com.timegate.engine

import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.enforce.GateOpening
import com.timegate.engine.enforce.nextOpenings
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.mode.nextPauseChange
import com.timegate.engine.mode.pauseFor
import com.timegate.engine.model.AppRule
import com.timegate.engine.report.retentionCutoffs
import java.time.Duration
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

// Europe/Paris 2026: spring change on 29 March (02:00-03:00 does not exist),
// autumn change on 25 October (02:00-03:00 happens twice).
private val SPRING: LocalDate = LocalDate.of(2026, 3, 29)
private val FALL: LocalDate = LocalDate.of(2026, 10, 25)
private val NIGHT = Window(minuteOfDay(23), minuteOfDay(7))
private val EVENING_FOCUS = Window(minuteOfDay(22), minuteOfDay(6))
private val GATE_0230 = openGate(1, minuteOfDay(2, 30), minuteOfDay(3, 30))

class DstRegressionTest {
    @Test
    fun `bedtime over the spring night ends at 07-00 local and keeps blocking through the skipped hour`() {
        val modes = Modes(bedtime = NIGHT)
        val expected = Decision.Block(BlockReason.BEDTIME, local(SPRING, 7), null)
        listOf(local(SPRING.minusDays(1), 23, 30), local(SPRING, 1, 30), local(SPRING, 3, 30)).forEach { now ->
            assertEquals(expected, pauseFor(PKG, hasRule = true, modes, now, PARIS), "at $now")
        }
    }

    @Test
    fun `bedtime over the autumn night ends at 07-00 local, also in both passes of the repeated hour`() {
        val modes = Modes(bedtime = NIGHT)
        val expected = Decision.Block(BlockReason.BEDTIME, local(FALL, 7), null)
        val firstPass = local(FALL, 2, 30)
        listOf(local(FALL.minusDays(1), 23, 30), firstPass, firstPass.plus(Duration.ofHours(1))).forEach { now ->
            assertEquals(expected, pauseFor(PKG, hasRule = true, modes, now, PARIS), "at $now")
        }
    }

    @Test
    fun `nextPauseChange of bedtime is the 07-00 end across both nights`() {
        val modes = Modes(bedtime = NIGHT)
        assertEquals(local(SPRING.minusDays(1), 23), nextPauseChange(modes, local(SPRING.minusDays(1), 14), PARIS))
        assertEquals(local(SPRING, 7), nextPauseChange(modes, local(SPRING, 1, 30), PARIS))
        assertEquals(local(SPRING, 7), nextPauseChange(modes, local(SPRING, 3, 30), PARIS))
        assertEquals(local(FALL.minusDays(1), 23), nextPauseChange(modes, local(FALL.minusDays(1), 14), PARIS))
        assertEquals(local(FALL, 7), nextPauseChange(modes, local(FALL, 2, 30), PARIS))
    }

    @Test
    fun `focus window over the spring night pauses until 06-00 local`() {
        val modes = Modes(focusApps = setOf(PKG), focusWindows = listOf(EVENING_FOCUS))
        val expected = Decision.Block(BlockReason.FOCUS, local(SPRING, 6), null)
        assertEquals(expected, pauseFor(PKG, false, modes, local(SPRING.minusDays(1), 23), PARIS))
        assertEquals(expected, pauseFor(PKG, false, modes, local(SPRING, 1, 30), PARIS))
        assertEquals(expected, pauseFor(PKG, false, modes, local(SPRING, 3, 30), PARIS))
        assertEquals(local(SPRING.minusDays(1), 22), nextPauseChange(modes, local(SPRING.minusDays(1), 21), PARIS))
        assertEquals(local(SPRING, 6), nextPauseChange(modes, local(SPRING, 1, 30), PARIS))
    }

    @Test
    fun `focus window over the autumn night pauses until 06-00 local, from both passes of the repeated hour`() {
        val modes = Modes(focusApps = setOf(PKG), focusWindows = listOf(EVENING_FOCUS))
        val expected = Decision.Block(BlockReason.FOCUS, local(FALL, 6), null)
        val firstPass = local(FALL, 2, 30)
        assertEquals(expected, pauseFor(PKG, false, modes, firstPass, PARIS))
        assertEquals(expected, pauseFor(PKG, false, modes, firstPass.plus(Duration.ofHours(1)), PARIS))
        assertEquals(local(FALL, 6), nextPauseChange(modes, firstPass, PARIS))
    }

    @Test
    fun `retention cutoff is the 07-00 start of the quota day, also when that day has a DST change`() {
        // 12 April minus 14 days is 29 March (spring change); 8 November minus 14 days is 25 October (autumn change).
        assertEquals(
            local(SPRING, 7),
            retentionCutoffs(14, local(LocalDate.of(2026, 4, 12), 10), PARIS).eventsBefore
        )
        assertEquals(
            local(FALL, 7),
            retentionCutoffs(14, local(LocalDate.of(2026, 11, 8), 10), PARIS).eventsBefore
        )
    }

    @Test
    fun `an open gate starting at 02-30 skips the spring gap day and opens the day after`() {
        val rules = listOf(AppRule(PKG, gates = listOf(GATE_0230)))
        assertEquals(
            listOf(GateOpening(PKG, local(SPRING.plusDays(1), 2, 30), local(SPRING.plusDays(1), 3, 30))),
            nextOpenings(rules, local(SPRING.minusDays(1), 12), PARIS)
        )
    }

    @Test
    fun `an open gate starting at 02-30 on the autumn day opens once at the first 02-30 and lasts two real hours`() {
        val rules = listOf(AppRule(PKG, gates = listOf(GATE_0230)))
        assertEquals(
            listOf(GateOpening(PKG, local(FALL, 2, 30), local(FALL, 3, 30))),
            nextOpenings(rules, local(FALL.minusDays(1), 12), PARIS)
        )
    }
}
