package com.timegate.engine.validate

import com.timegate.engine.DAY
import com.timegate.engine.PARIS
import com.timegate.engine.closedGate
import com.timegate.engine.decision.Decision
import com.timegate.engine.decision.evaluate
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.openGate
import com.timegate.engine.quota.usageOn
import com.timegate.engine.rule
import com.timegate.engine.session
import com.timegate.engine.time.expandGates
import com.timegate.engine.time.quotaDay
import java.time.DayOfWeek
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GateValidatorTest {
    @Test
    fun `Q19 two same-type overlapping open gates are rejected by the validator and unioned by the engine`() {
        val overlapping = rule(
            gates = listOf(
                openGate(1, minuteOfDay(18), minuteOfDay(19, 30)),
                openGate(2, minuteOfDay(19), minuteOfDay(20))
            )
        )
        val overlap = validate(overlapping).filterIsInstance<GateIssue.SameTypeOverlap>().single()
        assertEquals(setOf(1L, 2L), setOf(overlap.firstId, overlap.secondId))
        assertTrue(overlap.isError)

        val u = usageOn(DAY, listOf(session(local(DAY, 18), local(DAY, 20))), overlapping, PARIS, local(DAY, 21))
        assertEquals(mins(120), u.inOpenGate)
        assertEquals(Duration.ZERO, u.counted)

        val d = assertIs<Decision.Allow>(evaluate(overlapping, emptyList(), local(DAY, 19, 30), PARIS))
        assertEquals(local(DAY, 20), d.validUntil)
    }

    @Test
    fun `Q36 zero-length gate 10-00 to 10-00 is rejected and has no occurrence`() {
        val zero = rule(gates = listOf(openGate(7, minuteOfDay(10), minuteOfDay(10))))
        assertTrue(GateIssue.InvalidTimes(7) in validate(zero))
        assertTrue(expandGates(zero.gates, quotaDay(DAY, PARIS), PARIS).isEmpty())
    }

    @Test
    fun `minutes outside 0-1440 and start equal to end are invalid while 00-00 to 24-00 is valid`() {
        for ((start, end) in listOf(-1 to 60, 60 to 1441, 600 to 600)) {
            val issues = validate(rule(gates = listOf(openGate(1, start, end))))
            assertTrue(GateIssue.InvalidTimes(1) in issues, "start $start end $end")
        }
        for ((start, end) in listOf(0 to 1440, 0 to 60, 1380 to 60)) {
            val issues = validate(rule(gates = listOf(openGate(1, start, end))))
            assertFalse(issues.any { it is GateIssue.InvalidTimes }, "start $start end $end")
        }
    }

    @Test
    fun `a gate with no days is rejected`() {
        val issues = validate(rule(gates = listOf(openGate(1, 600, 700, days = emptySet()))))
        assertTrue(GateIssue.NoDays(1) in issues)
    }

    @Test
    fun `overlap across the Sunday to Monday wrap is detected`() {
        val r = rule(
            gates = listOf(
                closedGate(1, minuteOfDay(23), minuteOfDay(1), setOf(DayOfWeek.SUNDAY)),
                closedGate(2, 0, 30, setOf(DayOfWeek.MONDAY))
            )
        )
        assertTrue(validate(r).any { it is GateIssue.SameTypeOverlap })
    }

    @Test
    fun `overlap from a midnight-crossing gate onto the next day is detected`() {
        val r = rule(
            gates = listOf(
                openGate(1, minuteOfDay(23), minuteOfDay(1), setOf(DayOfWeek.MONDAY)),
                openGate(2, minuteOfDay(0, 30), minuteOfDay(2), setOf(DayOfWeek.TUESDAY))
            )
        )
        assertTrue(validate(r).any { it is GateIssue.SameTypeOverlap })
    }

    @Test
    fun `touching gates and gates on different days do not overlap`() {
        val touching = rule(gates = listOf(openGate(1, 600, 660), openGate(2, 660, 720)))
        assertFalse(validate(touching).any { it is GateIssue.SameTypeOverlap })

        val otherDays = rule(
            gates = listOf(
                openGate(1, 600, 660, setOf(DayOfWeek.MONDAY)),
                openGate(2, 600, 660, setOf(DayOfWeek.TUESDAY))
            )
        )
        assertFalse(validate(otherDays).any { it is GateIssue.SameTypeOverlap })
    }

    @Test
    fun `open overlapping closed is a warning, not an error`() {
        val r = rule(
            gates = listOf(
                openGate(1, minuteOfDay(19), minuteOfDay(21)),
                closedGate(2, minuteOfDay(20), minuteOfDay(22))
            )
        )
        val issue = validate(r).filterIsInstance<GateIssue.ClosedOverridesOpen>().single()
        assertEquals(1L, issue.openId)
        assertEquals(2L, issue.closedId)
        assertFalse(issue.isError)
    }

    @Test
    fun `cap at least as long as the gate is a warning, a shorter cap is fine`() {
        val equal = validate(rule(cap = mins(60)))
        assertTrue(GateIssue.CapHasNoEffect(1) in equal)
        assertFalse(GateIssue.CapHasNoEffect(1).isError)
        assertFalse(validate(rule(cap = mins(45))).any { it is GateIssue.CapHasNoEffect })
    }
}
