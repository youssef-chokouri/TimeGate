package com.timegate.app.feature.common

import com.timegate.data.RuleRepository
import com.timegate.data.Stats
import com.timegate.data.StatsRepository
import com.timegate.data.StoredRule
import com.timegate.engine.decision.Decision
import com.timegate.engine.decision.evaluate
import com.timegate.engine.enforce.EnforcementStore
import com.timegate.engine.ingest.IngestUsage
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.groupOf
import com.timegate.engine.mode.pauseFor
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.GroupLimit
import com.timegate.engine.quota.DailyTotals
import com.timegate.engine.quota.dailyTotals
import com.timegate.engine.quota.sharedLeft
import com.timegate.engine.stats.STREAK_WINDOW_DAYS
import com.timegate.engine.stats.hourlyUsage
import com.timegate.engine.stats.streak
import com.timegate.engine.time.DAY_START
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

const val WEEK = 7

private const val HOURS_PER_DAY = 24
private const val LABEL_STEP = 6

/** Labels under the [Overview.hourly] chart: 07, 13, 19, 01, 07. */
val HOUR_LABELS: List<String> =
    (0..HOURS_PER_DAY step LABEL_STEP).map { ((DAY_START.hour + it) % HOURS_PER_DAY).toString().padStart(2, '0') }

data class Day(val date: LocalDate, val totals: List<DailyTotals>) {
    val total: Duration get() = totals.fold(Duration.ZERO) { sum, app -> sum + app.usage.total }

    fun app(packageName: String): DailyTotals? = totals.firstOrNull { it.packageName == packageName }
}

/** Everything the dashboard, apps and detail screens show. */
data class Overview(
    val now: Instant,
    val zone: ZoneId,
    /** The last [WEEK] days, oldest first; the last one is today. */
    val days: List<Day>,
    val today: Stats,
    val week: Stats,
    val rules: Map<String, StoredRule>,
    val labels: Map<String, String>,
    /** Labels of apps with no launcher icon that were used; not shown in the apps list. */
    val otherLabels: Map<String, String>,
    /** Shared daily limits; an app is in at most one. */
    val groups: List<GroupLimit>,
    /** Focus and bedtime, which block on top of each app's own rule. */
    val modes: Modes,
    /** Good days in a row; null without any limit. */
    val streak: Int?
) {
    fun label(packageName: String): String =
        labels[packageName] ?: otherLabels[packageName] ?: rules[packageName]?.label ?: packageName

    /** One app's use per hour today, from the 07:00 day start, or everything when [packageName] is null. */
    fun hourly(packageName: String? = null): List<Duration> {
        val sessions = today.sessions.filter { packageName == null || it.packageName == packageName }
        val byClockHour = hourlyUsage(days.last().date, sessions, zone, now)
        return byClockHour.drop(DAY_START.hour) + byClockHour.take(DAY_START.hour)
    }

    /** The bar of [hourly] for the current hour. */
    val hourBar: Int get() = (now.atZone(zone).hour - DAY_START.hour + HOURS_PER_DAY) % HOURS_PER_DAY

    /** What bedtime, focus, the rule and the group limit say right now; null for apps with none of them. */
    fun decision(packageName: String): Decision? {
        pauseFor(packageName, packageName in rules, modes, now, zone)?.let { return it }
        val group = modes.groupOf(packageName)
        val rule = rules[packageName]?.rule ?: AppRule(packageName).takeIf { group != null }
        val left = sharedLeft(packageName, group, rules.values.map { it.rule }, week.sessions, now, zone)
        return rule?.let { evaluate(it, week.sessions, now, zone, sharedLeft = left) }
    }
}

class UsageLoader @Inject constructor(
    private val ingest: IngestUsage,
    private val stats: StatsRepository,
    private val rules: RuleRepository,
    private val catalog: AppCatalog,
    private val enforcement: EnforcementStore,
    private val clock: Clock
) {
    suspend fun load(): Overview = withContext(Dispatchers.Default) {
        rules.applyDue(clock.instant())
        ingest()
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val today = quotaDate(now, zone)
        val dates = (WEEK - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val todayRange = quotaDay(today, zone)
        val week = stats.stats(quotaDay(dates.first(), zone).start, todayRange.end)
        val stored = rules.rules().first().associateBy { it.rule.packageName }
        val active = stored.values.map { it.rule }
        val modes = enforcement.modes()
        val launchable = catalog.apps()
        val history = stats.stats(quotaDay(today.minusDays(STREAK_WINDOW_DAYS), zone).start, todayRange.end)
        Overview(
            now = now,
            zone = zone,
            days = dates.map { Day(it, dailyTotals(it, week.sessions, active, zone, now)) },
            today = stats.stats(todayRange.start, todayRange.end),
            week = week,
            rules = stored,
            labels = launchable,
            otherLabels = catalog.labelsFor(week.sessions.map { it.packageName }.toSet() - launchable.keys),
            groups = modes.groups,
            modes = modes,
            streak = streak(today, history.sessions, active, modes.groups, zone, now)
        )
    }
}
