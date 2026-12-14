package com.timegate.engine.model

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant

enum class GateType { OPEN, CLOSED }

/**
 * A recurring time window in local minutes of day. `endMin <= startMin` crosses midnight,
 * `endMin == 1440` is the end of the day. [days] are the days on which the gate starts.
 */
data class Gate(
    val id: Long,
    val type: GateType,
    val startMin: Int,
    val endMin: Int,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet()
)

val DEFAULT_WARN_BEFORE: Duration = Duration.ofMinutes(5)

data class AppRule(
    val packageName: String,
    val dailyLimit: Duration? = null,
    val openGateCap: Duration? = null,
    val warnBefore: Duration = DEFAULT_WARN_BEFORE,
    val gates: List<Gate> = emptyList(),
    val extraTimeEnabled: Boolean = true
)

/** One visible-on-screen stretch of an app. `end == null` means still running. */
data class UsageSession(val packageName: String, val start: Instant, val end: Instant?)

/** Bit 0 = Monday. */
fun Set<DayOfWeek>.toMask(): Int = fold(0) { mask, day -> mask or (1 shl day.ordinal) }

fun daysFromMask(mask: Int): Set<DayOfWeek> = DayOfWeek.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()

/** A daily limit that [apps] use up together. */
data class GroupLimit(val apps: Set<String>, val limit: Duration)
