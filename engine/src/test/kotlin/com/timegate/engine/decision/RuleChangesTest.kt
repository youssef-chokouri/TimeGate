package com.timegate.engine.decision

import com.timegate.engine.DAY
import com.timegate.engine.NEXT_DAY
import com.timegate.engine.PARIS
import com.timegate.engine.closedGate
import com.timegate.engine.local
import com.timegate.engine.mins
import com.timegate.engine.minuteOfDay
import com.timegate.engine.model.AppRule
import com.timegate.engine.openGate
import com.timegate.engine.rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private data class LooseningCase(val name: String, val old: AppRule, val new: AppRule, val loosening: Boolean)

class RuleChangesTest {
    @Test
    fun `Q37 loosening the limit from 60 to 120 at 14-00 or at 02-00 takes effect at 07-00 next day`() {
        val old = rule(limit = mins(60))
        val new = rule(limit = mins(120))
        assertTrue(isLoosening(old, new))
        assertEquals(local(NEXT_DAY, 7), looseningEffectiveAt(local(DAY, 14), PARIS))
        assertEquals(local(NEXT_DAY, 7), looseningEffectiveAt(local(DAY, 2), PARIS))
    }

    @Test
    fun `isLoosening is true for higher or removed limits, caps, new open minutes, shrunk or removed closed gates`() {
        val evening = openGate(1, minuteOfDay(19), minuteOfDay(20))
        val closed = closedGate(2, minuteOfDay(22), minuteOfDay(23))
        val cases = listOf(
            LooseningCase("higher limit", rule(limit = mins(60)), rule(limit = mins(120)), true),
            LooseningCase("removed limit", rule(limit = mins(60)), rule(limit = null), true),
            LooseningCase("higher cap", rule(cap = mins(30)), rule(cap = mins(60)), true),
            LooseningCase("removed cap", rule(cap = mins(30)), rule(cap = null), true),
            LooseningCase("new open minutes", rule(gates = emptyList()), rule(gates = listOf(evening)), true),
            LooseningCase(
                "open gate extended",
                rule(gates = listOf(evening)),
                rule(gates = listOf(openGate(1, minuteOfDay(19), minuteOfDay(21)))),
                true
            ),
            LooseningCase("removed closed gate", rule(gates = listOf(closed)), rule(gates = emptyList()), true),
            LooseningCase(
                "closed gate shrunk",
                rule(gates = listOf(closed)),
                rule(gates = listOf(closedGate(2, minuteOfDay(22), minuteOfDay(22, 30)))),
                true
            ),
            LooseningCase("identical", rule(limit = mins(60)), rule(limit = mins(60)), false),
            LooseningCase("lower limit", rule(limit = mins(60)), rule(limit = mins(30)), false),
            LooseningCase("limit added", rule(limit = null), rule(limit = mins(60)), false),
            LooseningCase("lower cap", rule(cap = mins(60)), rule(cap = mins(30)), false),
            LooseningCase("cap added", rule(cap = null), rule(cap = mins(30)), false),
            LooseningCase(
                "open gate shrunk",
                rule(gates = listOf(evening)),
                rule(gates = listOf(openGate(1, minuteOfDay(19), minuteOfDay(19, 30)))),
                false
            ),
            LooseningCase("open gate removed", rule(gates = listOf(evening)), rule(gates = emptyList()), false),
            LooseningCase("closed gate added", rule(gates = emptyList()), rule(gates = listOf(closed)), false),
            LooseningCase(
                "closed gate extended",
                rule(gates = listOf(closed)),
                rule(gates = listOf(closedGate(2, minuteOfDay(21), minuteOfDay(23)))),
                false
            )
        )
        for (c in cases) {
            assertEquals(c.loosening, isLoosening(c.old, c.new), c.name)
        }
    }

    @Test
    fun `extra time is offered as 1, 5 or 10 min`() {
        assertEquals(listOf(mins(1), mins(5), mins(10)), EXTRA_TIME_OPTIONS)
    }

    @Test
    fun `canRequestExtraTime allows once per app per day and never in strict mode`() {
        val today = DAY
        assertTrue(canRequestExtraTime(null, today, strictMode = false))
        assertTrue(canRequestExtraTime(today.minusDays(1), today, strictMode = false))
        assertEquals(false, canRequestExtraTime(today, today, strictMode = false))
        assertEquals(false, canRequestExtraTime(null, today, strictMode = true))
        assertEquals(false, canRequestExtraTime(today.minusDays(1), today, strictMode = true))
    }

    @Test
    fun `looseningEffectiveAt moves a late-night edit to 07-00 of the next calendar day, not the same day`() {
        assertEquals(local(NEXT_DAY, 7), looseningEffectiveAt(local(DAY, 23, 59), PARIS))
    }
}
