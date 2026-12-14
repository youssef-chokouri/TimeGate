package com.timegate.engine.stats

import com.timegate.engine.model.GateType
import kotlin.test.Test
import kotlin.test.assertEquals

class DialArcsTest {
    @Test
    fun `closed 22 to 24 and 0 to 7 become two arcs from the top`() {
        val arcs = dialArcs(
            listOf(DaySegment(GateType.CLOSED, 0, 420), DaySegment(GateType.CLOSED, 1320, 1440))
        )
        assertEquals(
            listOf(DialArc(GateType.CLOSED, 0f, 105f), DialArc(GateType.CLOSED, 330f, 30f)),
            arcs
        )
    }

    @Test
    fun `open 19 to 20 is a quarter degree per minute`() {
        assertEquals(
            listOf(DialArc(GateType.OPEN, 285f, 15f)),
            dialArcs(listOf(DaySegment(GateType.OPEN, 1140, 1200)))
        )
    }

    @Test
    fun `closed arcs come after open arcs so they are drawn on top`() {
        val arcs = dialArcs(listOf(DaySegment(GateType.CLOSED, 0, 60), DaySegment(GateType.OPEN, 60, 120)))
        assertEquals(listOf(GateType.OPEN, GateType.CLOSED), arcs.map { it.type })
    }

    @Test
    fun `no segments no arcs`() {
        assertEquals(emptyList(), dialArcs(emptyList()))
    }
}
