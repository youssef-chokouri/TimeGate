package com.timegate.engine.quota

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.time.Interval
import com.timegate.engine.time.closedTime
import com.timegate.engine.time.expandGates
import com.timegate.engine.time.intersect
import com.timegate.engine.time.openTime
import com.timegate.engine.time.quotaDay
import com.timegate.engine.time.total
import com.timegate.engine.time.union
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** [counted] uses the daily limit; open and closed gate time never does. */
data class Usage(val counted: Duration, val inOpenGate: Duration, val inClosedGate: Duration) {
    val total: Duration get() = counted + inOpenGate + inClosedGate
}

/** Usage of `rule.packageName` on [date]; other packages in [sessions] are ignored. */
fun usageOn(date: LocalDate, sessions: List<UsageSession>, rule: AppRule, zone: ZoneId, now: Instant): Usage {
    val day = quotaDay(date, zone)
    val gates = expandGates(rule.gates, day, zone)
    val used = usageIntervals(sessions, rule.packageName, day, now)
    val inOpen = used.intersect(gates.openTime()).total()
    val inClosed = used.intersect(gates.closedTime()).total()
    return Usage(used.total() - inOpen - inClosed, inOpen, inClosed)
}

/** The app's time inside [clip] up to [now]. Overlapping rows are counted once. */
internal fun usageIntervals(
    sessions: List<UsageSession>,
    packageName: String,
    clip: Interval,
    now: Instant
): List<Interval> = sessions
    .filter { it.packageName == packageName }
    .map { Interval(it.start, minOf(it.end ?: now, now)).intersect(clip) }
    .union()
