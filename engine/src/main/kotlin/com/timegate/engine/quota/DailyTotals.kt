package com.timegate.engine.quota

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.model.UsageSession
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DailyTotals(
    val packageName: String,
    val usage: Usage,
    /** Sessions that started on the day. */
    val launches: Int
)

/** One row per app with time on [date]. Apps without a rule have all their time counted. */
fun dailyTotals(
    date: LocalDate,
    sessions: List<UsageSession>,
    rules: List<AppRule>,
    zone: ZoneId,
    now: Instant
): List<DailyTotals> {
    val day = quotaDay(date, zone)
    val byPackage = rules.associateBy { it.packageName }
    return sessions.groupBy { it.packageName }
        .map { (packageName, own) ->
            val rule = byPackage[packageName] ?: AppRule(packageName)
            DailyTotals(packageName, usageOn(date, own, rule, zone, now), own.count { it.start in day })
        }
        .filter { !it.usage.total.isZero }
        .sortedBy { it.packageName }
}

/**
 * What is left today of the [group] limit, or null if [packageName] is not in it. Each member's counted time
 * uses its own rule, so Open Gate time stays free. Can be negative.
 */
@Suppress("LongParameterList") // plain inputs of one pure calculation
fun sharedLeft(
    packageName: String,
    group: GroupLimit?,
    rules: Collection<AppRule>,
    sessions: List<UsageSession>,
    now: Instant,
    zone: ZoneId
): Duration? = group?.takeIf { packageName in it.apps }?.let {
    it.limit - groupCounted(quotaDate(now, zone), it, rules, sessions, zone, now)
}

/** The members' counted time on [date], added up. */
@Suppress("LongParameterList") // plain inputs of one pure calculation
internal fun groupCounted(
    date: LocalDate,
    group: GroupLimit,
    rules: Collection<AppRule>,
    sessions: List<UsageSession>,
    zone: ZoneId,
    now: Instant
): Duration {
    val byPackage = rules.associateBy { it.packageName }
    return group.apps.fold(Duration.ZERO) { sum, app ->
        sum + usageOn(date, sessions, byPackage[app] ?: AppRule(app), zone, now).counted
    }
}
