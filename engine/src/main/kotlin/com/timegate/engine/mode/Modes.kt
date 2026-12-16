package com.timegate.engine.mode

import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.time.Interval
import com.timegate.engine.time.MINUTES_PER_DAY
import com.timegate.engine.time.expandGates
import com.timegate.engine.time.quotaDay
import com.timegate.engine.time.union
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

private val LOOK_BACK = Duration.ofDays(2)
private val LOOK_AHEAD = Duration.ofDays(8)

/** A weekly time window. Same rules as a gate: [endMin] <= [startMin] crosses midnight, [days] is the start day. */
data class Window(val startMin: Int, val endMin: Int, val days: Set<DayOfWeek> = DayOfWeek.entries.toSet())

/**
 * What blocks apps besides their own rules. Focus mode pauses [focusApps] while it is on by hand
 * ([focusOn]) or inside a [focusWindows] entry, unless a break runs until [breakUntil]. Focus on by hand ends at
 * [focusUntil] when it is set.
 * Bedtime pauses every app that has a rule, plus [focusApps].
 */
data class Modes(
    val strict: Boolean = false,
    val focusApps: Set<String> = emptySet(),
    val focusOn: Boolean = false,
    val focusUntil: Instant? = null,
    val focusWindows: List<Window> = emptyList(),
    val breakUntil: Instant? = null,
    val bedtime: Window? = null,
    /** Set in strict mode with automatic time zone off: the zone that decides days and gates. */
    val homeZone: ZoneId? = null,
    /** Shared daily limits; an app is in at most one group. */
    val groups: List<GroupLimit> = emptyList(),
    /** Apps that show a countdown before they open. */
    val pauseApps: Set<String> = emptySet(),
    /** Instead of a full block, a used-up limit or closed gate keeps these on their messages pages. */
    val messagesOnly: Set<String> = emptySet()
)

/** The group [packageName] belongs to, if any. */
fun Modes.groupOf(packageName: String): GroupLimit? = groups.firstOrNull { packageName in it.apps }

/** Clock length of [window]; an end at or before the start is on the next day. DST is not looked at. */
fun windowLength(window: Window): Duration {
    val end = if (window.endMin <= window.startMin) window.endMin + MINUTES_PER_DAY else window.endMin
    return Duration.ofMinutes((end - window.startMin).toLong())
}

fun bedtimeActive(modes: Modes, now: Instant, zone: ZoneId): Boolean =
    listOfNotNull(modes.bedtime).intervals(now, zone).any { now in it }

/**
 * The bedtime or focus block for this app, or null. Bedtime wins over focus. `until` is the end of the
 * window; for focus switched on by hand it is [Modes.focusUntil], or the end of the local day when that is null.
 * `nextOpen` is null.
 */
fun pauseFor(packageName: String, hasRule: Boolean, modes: Modes, now: Instant, zone: ZoneId): Decision.Block? {
    val inFocusList = packageName in modes.focusApps
    val night = listOfNotNull(modes.bedtime).intervals(now, zone).firstOrNull { now in it }
    return if (night != null && (hasRule || inFocusList)) {
        Decision.Block(BlockReason.BEDTIME, night.end, null)
    } else {
        focusEnd(modes, now, zone).takeIf { inFocusList }?.let { Decision.Block(BlockReason.FOCUS, it, null) }
    }
}

/** The end of the focus window running at [now], or null. Breaks are not looked at. */
fun scheduledFocusEnd(modes: Modes, now: Instant, zone: ZoneId): Instant? =
    modes.focusWindows.intervals(now, zone).firstOrNull { now in it }?.end

private fun focusEnd(modes: Modes, now: Instant, zone: ZoneId): Instant? {
    if (modes.breakUntil != null && now < modes.breakUntil) return null
    val manual = modes.focusOn && (modes.focusUntil == null || now < modes.focusUntil)
    // Focus with an end time runs to that time, even past midnight. Without one it ends with the local day.
    val manualEnd = modes.focusUntil ?: quotaDay(now.atZone(zone).toLocalDate(), zone).end
    return scheduledFocusEnd(modes, now, zone) ?: manualEnd.takeIf { manual }
}

/** The next moment focus or bedtime may start or stop: a window edge, the end of a break or of timed focus. */
fun nextPauseChange(modes: Modes, now: Instant, zone: ZoneId): Instant? {
    val windows = listOfNotNull(modes.bedtime).intervals(now, zone) + modes.focusWindows.intervals(now, zone)
    val edges = windows.flatMap { listOf(it.start, it.end) } + listOfNotNull(modes.breakUntil, modes.focusUntil)
    return edges.filter { it > now }.minOrNull()
}

private fun List<Window>.intervals(now: Instant, zone: ZoneId): List<Interval> {
    val gates = mapIndexed { index, window ->
        Gate(index.toLong(), GateType.CLOSED, window.startMin, window.endMin, window.days)
    }
    return expandGates(gates, Interval(now - LOOK_BACK, now + LOOK_AHEAD), zone).map { it.interval }.union()
}
