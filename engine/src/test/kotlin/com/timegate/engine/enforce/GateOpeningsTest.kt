package com.timegate.engine.enforce

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.OPEN_EVENING
import com.timegate.engine.OTHER_PKG
import com.timegate.engine.PARIS
import com.timegate.engine.PKG
import com.timegate.engine.closedGate
import com.timegate.engine.local
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.openGate
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals

private fun ruleWith(pkg: String, vararg gates: Gate) = AppRule(pkg, gates = gates.toList())

class GateOpeningsTest {
    @Test
    fun `no rules gives no openings`() {
        assertEquals(emptyList<GateOpening>(), nextOpenings(emptyList(), local(DAY, 10), PARIS))
    }

    @Test
    fun `rules with only closed gates give no openings`() {
        val rules = listOf(ruleWith(PKG, closedGate(1, minuteOfDay(21), minuteOfDay(23))))
        assertEquals(emptyList<GateOpening>(), nextOpenings(rules, local(DAY, 10), PARIS))
    }

    @Test
    fun `the next opening starts at the gate start and ends at the gate end`() {
        val rules = listOf(ruleWith(PKG, OPEN_EVENING))
        assertEquals(
            listOf(GateOpening(PKG, local(DAY, 19), local(DAY, 20))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `a gate that is already open now is not an opening, the next one is`() {
        val rules = listOf(ruleWith(PKG, OPEN_EVENING))
        assertEquals(
            listOf(GateOpening(PKG, local(NEXT_DAY, 19), local(NEXT_DAY, 20))),
            nextOpenings(rules, local(DAY, 19, 30), PARIS)
        )
    }

    @Test
    fun `a closed gate inside an open gate hides its time, so the opening starts when it ends`() {
        val rules = listOf(
            ruleWith(
                PKG,
                openGate(1, minuteOfDay(19), minuteOfDay(22)),
                closedGate(2, minuteOfDay(19), minuteOfDay(21))
            )
        )
        assertEquals(
            listOf(GateOpening(PKG, local(DAY, 21), local(DAY, 22))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `a closed gate that starts inside an open gate ends the opening where it starts`() {
        val rules = listOf(
            ruleWith(
                PKG,
                openGate(1, minuteOfDay(19), minuteOfDay(22)),
                closedGate(2, minuteOfDay(20), minuteOfDay(21))
            )
        )
        assertEquals(
            listOf(GateOpening(PKG, local(DAY, 19), local(DAY, 20))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `an overnight open gate starts at its start time and lasts until the next day`() {
        val rules = listOf(ruleWith(PKG, openGate(1, minuteOfDay(23), minuteOfDay(1))))
        assertEquals(
            listOf(GateOpening(PKG, local(DAY, 23), local(NEXT_DAY, 1))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `a full-day open gate on one weekday starts at midnight and ends at the next midnight`() {
        val rules = listOf(ruleWith(PKG, openGate(1, 0, 1440, setOf(DayOfWeek.MONDAY))))
        assertEquals(
            listOf(GateOpening(PKG, local(DAY.plusDays(7), 0), local(DAY.plusDays(8), 0))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `a gate that is open all the time gives no openings`() {
        val rules = listOf(ruleWith(PKG, openGate(1, 0, 1440)))
        assertEquals(emptyList<GateOpening>(), nextOpenings(rules, local(DAY, 10), PARIS))
    }

    @Test
    fun `apps opening at the same instant are returned sorted by package name`() {
        val rules = listOf(
            ruleWith(OTHER_PKG, OPEN_EVENING),
            ruleWith(PKG, openGate(1, minuteOfDay(19), minuteOfDay(21)))
        )
        assertEquals(
            listOf(
                GateOpening(PKG, local(DAY, 19), local(DAY, 21)),
                GateOpening(OTHER_PKG, local(DAY, 19), local(DAY, 20))
            ),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }

    @Test
    fun `only the earliest opening instant is returned`() {
        val rules = listOf(
            ruleWith(PKG, OPEN_EVENING),
            ruleWith(OTHER_PKG, openGate(2, minuteOfDay(12), minuteOfDay(13)))
        )
        assertEquals(
            listOf(GateOpening(OTHER_PKG, local(DAY, 12), local(DAY, 13))),
            nextOpenings(rules, local(DAY, 10), PARIS)
        )
    }
}
