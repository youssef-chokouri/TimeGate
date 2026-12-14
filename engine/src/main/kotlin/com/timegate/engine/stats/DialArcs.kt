package com.timegate.engine.stats

import com.timegate.engine.model.GateType

private const val DEGREES_PER_MINUTE = 0.25f

/** A piece of the 24 h dial: 0° is 00:00 at the top, clockwise. */
data class DialArc(val type: GateType, val startDeg: Float, val sweepDeg: Float)

/** The dial arcs for one day's [segments]; Closed Gates last, so they are drawn on top (they win). */
fun dialArcs(segments: List<DaySegment>): List<DialArc> = segments
    .sortedBy { it.type == GateType.CLOSED }
    .map { DialArc(it.type, it.startMin * DEGREES_PER_MINUTE, (it.endMin - it.startMin) * DEGREES_PER_MINUTE) }
