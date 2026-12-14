package com.timegate.engine.quota

import com.timegate.engine.model.AppRule
import com.timegate.engine.model.UsageSession
import com.timegate.engine.time.quotaDay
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
