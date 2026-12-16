package com.timegate.engine.stats

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.quota.groupCounted
import com.timegate.engine.quota.usageOn
import com.timegate.engine.time.quotaDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** How far back the sessions for [streak] are loaded. */
const val STREAK_WINDOW_DAYS = 90L

/**
 * Good days in a row before [today]: every app stayed under its daily limit and every group under its own.
 * Reaching a limit breaks the streak. Days before the first session do not count. Null if there is no limit.
 */
@Suppress("LongParameterList") // plain inputs of one pure calculation
fun streak(
    today: LocalDate,
    sessions: List<UsageSession>,
    rules: List<AppRule>,
    groups: List<GroupLimit>,
    zone: ZoneId,
    now: Instant
): Int? {
    if (groups.isEmpty() && rules.none { it.dailyLimit != null }) return null
    // No sessions: no day is on or after "tomorrow", so the streak is 0.
    val first = sessions.minOfOrNull { it.start }?.let { quotaDate(it, zone) } ?: today.plusDays(1)
    val byPackage = sessions.groupBy { it.packageName }

    fun good(day: LocalDate): Boolean {
        val underOwn = rules.all { rule ->
            val own = byPackage[rule.packageName].orEmpty()
            rule.dailyLimit == null || usageOn(day, own, rule, zone, now).counted < rule.dailyLimit
        }
        return underOwn &&
            groups.all { groupCounted(day, it, rules, sessions, zone, now) < it.limit }
    }
    return generateSequence(today.minusDays(1)) { it.minusDays(1) }
        .takeWhile { it >= first && good(it) }
        .count()
}
