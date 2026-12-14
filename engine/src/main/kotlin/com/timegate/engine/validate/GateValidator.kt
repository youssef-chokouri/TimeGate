package com.timegate.engine.validate

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.time.MINUTES_PER_DAY
import com.timegate.engine.time.lengthMinutes
import com.timegate.engine.time.weeklyMinutes
import java.time.Duration

sealed interface GateIssue {
    /** Errors block saving; the rest are warnings. */
    val isError: Boolean get() = true

    /** `start == end` or minutes outside 0..1440. */
    data class InvalidTimes(val gateId: Long) : GateIssue

    data class NoDays(val gateId: Long) : GateIssue

    data class SameTypeOverlap(val firstId: Long, val secondId: Long) : GateIssue

    data class ClosedOverridesOpen(val openId: Long, val closedId: Long) : GateIssue {
        override val isError: Boolean get() = false
    }

    /** The Open Gate cap is at least as long as the gate, so it has no effect. */
    data class CapHasNoEffect(val gateId: Long) : GateIssue {
        override val isError: Boolean get() = false
    }
}

fun validate(rule: AppRule): List<GateIssue> {
    val invalid = rule.gates.flatMap(::fieldIssues)
    val valid = rule.gates.filter { fieldIssues(it).isEmpty() }
    val overlaps = valid.flatMapIndexed { index, first ->
        valid.drop(index + 1).mapNotNull { second -> overlap(first, second) }
    }
    val uselessCaps = rule.openGateCap?.let { cap ->
        valid.filter { it.type == GateType.OPEN && Duration.ofMinutes(it.lengthMinutes.toLong()) <= cap }
            .map { GateIssue.CapHasNoEffect(it.id) }
    }.orEmpty()
    return invalid + overlaps + uselessCaps
}

private fun fieldIssues(gate: Gate): List<GateIssue> {
    val timesOk = gate.startMin in 0 until MINUTES_PER_DAY &&
        gate.endMin in 0..MINUTES_PER_DAY &&
        gate.startMin != gate.endMin
    return listOfNotNull(
        GateIssue.InvalidTimes(gate.id).takeUnless { timesOk },
        GateIssue.NoDays(gate.id).takeIf { gate.days.isEmpty() }
    )
}

private fun overlap(first: Gate, second: Gate): GateIssue? {
    if (!first.weeklyMinutes().intersects(second.weeklyMinutes())) return null
    return if (first.type == second.type) {
        GateIssue.SameTypeOverlap(first.id, second.id)
    } else {
        val (open, closed) = if (first.type == GateType.OPEN) first to second else second to first
        GateIssue.ClosedOverridesOpen(open.id, closed.id)
    }
}
