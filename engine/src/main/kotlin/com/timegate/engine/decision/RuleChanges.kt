package com.timegate.engine.decision

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GateType
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.time.weeklyMinutes
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.BitSet

private val LOOSENING_TIME: LocalTime = LocalTime.of(7, 0)

val EXTRA_TIME_OPTIONS: List<Duration> = listOf(1L, 5L, 10L).map(Duration::ofMinutes) // the choices on the button

/** Once per app per local day, never in strict mode. */
fun canRequestExtraTime(lastUsedOn: LocalDate?, today: LocalDate, strictMode: Boolean): Boolean =
    !strictMode && (lastUsedOn == null || lastUsedOn < today)

/** True if [new] lets the app be used in any way [old] did not. */
fun isLoosening(old: AppRule, new: AppRule): Boolean = isHigher(old.dailyLimit, new.dailyLimit) ||
    isHigher(old.openGateCap, new.openGateCap) ||
    !new.freeMinutes().isWithin(old.freeMinutes()) ||
    !old.minutes(GateType.CLOSED).isWithin(new.minutes(GateType.CLOSED))

/** True if [new] lets some app be used longer than [old] did. A null group is no group. */
fun isLoosening(old: GroupLimit?, new: GroupLimit?): Boolean = isLoosening(listOfNotNull(old), listOfNotNull(new))

/**
 * True if some app can be used longer under [new] groups than under [old]: an old group is kept only if one new
 * group holds all its apps under a limit no higher than before.
 */
fun isLoosening(old: List<GroupLimit>, new: List<GroupLimit>): Boolean = old.any { before ->
    new.none { after -> after.apps.containsAll(before.apps) && after.limit <= before.limit }
}

/** Strict mode: a loosening made at [changedAt] applies at 07:00 on the next local day. */
fun looseningEffectiveAt(changedAt: Instant, zone: ZoneId): Instant {
    val nextDay = changedAt.atZone(zone).toLocalDate().plusDays(1)
    return ZonedDateTime.of(nextDay, LOOSENING_TIME, zone).toInstant()
}

/** `null` means unlimited. */
private fun isHigher(old: Duration?, new: Duration?): Boolean = old != null && (new == null || new > old)

private fun AppRule.minutes(type: GateType): BitSet =
    gates.filter { it.type == type }.fold(BitSet()) { all, gate -> all.apply { or(gate.weeklyMinutes()) } }

private fun AppRule.freeMinutes(): BitSet = minutes(GateType.OPEN).apply { andNot(minutes(GateType.CLOSED)) }

private fun BitSet.isWithin(other: BitSet): Boolean = (clone() as BitSet).apply { andNot(other) }.isEmpty

/** Whether a focus running at [now] would stop, or stop sooner. A null "until" has no end. */
fun endsFocusEarly(on: Boolean, until: Instant?, newOn: Boolean, newUntil: Instant?, now: Instant): Boolean {
    val running = on && (until == null || until > now)
    val sooner = newUntil != null && (until == null || newUntil < until)
    return running && (!newOn || sooner)
}
