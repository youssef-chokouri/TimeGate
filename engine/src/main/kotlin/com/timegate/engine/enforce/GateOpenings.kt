package com.timegate.engine.enforce

import com.timegate.engine.model.AppRule
import com.timegate.engine.time.Interval
import com.timegate.engine.time.expandGates
import com.timegate.engine.time.openTime
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private val LOOK_BACK = Duration.ofDays(2)
private val LOOK_AHEAD = Duration.ofDays(8)

data class GateOpening(val packageName: String, val at: Instant, val until: Instant)

/**
 * The openings that happen next after [now] (several if they start at the same instant), looking
 * one week ahead. Time also covered by a Closed Gate is not open.
 */
fun nextOpenings(rules: List<AppRule>, now: Instant, zone: ZoneId): List<GateOpening> {
    val window = Interval(now - LOOK_BACK, now + LOOK_AHEAD)
    val upcoming = rules.mapNotNull { rule ->
        expandGates(rule.gates, window, zone).openTime()
            .firstOrNull { it.start > now }
            ?.let { GateOpening(rule.packageName, it.start, it.end) }
    }
    val first = upcoming.minOfOrNull { it.at } ?: return emptyList()
    return upcoming.filter { it.at == first }.sortedBy { it.packageName }
}
