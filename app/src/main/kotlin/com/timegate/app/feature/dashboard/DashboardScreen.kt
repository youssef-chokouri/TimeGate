package com.timegate.app.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.BarChart
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.WEEK
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.engine.decision.Decision
import com.timegate.platform.device.GrantIntents
import com.timegate.platform.device.PermissionStatus
import java.time.Duration

private const val TOP_APPS = 5

@Composable
fun DashboardScreen(viewModel: OverviewViewModel, onApp: (String) -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    var week by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    Page(stringResource(R.string.nav_dashboard)) {
        val data = overview ?: return@Page CircularProgressIndicator()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!week, { week = false }, { Text(stringResource(R.string.today)) })
            FilterChip(week, { week = true }, { Text(stringResource(R.string.week)) })
        }
        if (week) WeekSummary(data) else TodaySummary(data)
        TopApps(data, week, onApp)
    }
}

@Composable
private fun TodaySummary(data: Overview) {
    val total = data.days.last().total
    val limit = data.rules.values.mapNotNull { it.rule.dailyLimit }.fold(Duration.ZERO, Duration::plus)
    val counted = data.days.last().totals
        .filter { data.rules[it.packageName]?.rule?.dailyLimit != null }
        .fold(Duration.ZERO) { sum, app -> sum + app.usage.counted }
    Text(durationText(total.toMinutes()), style = MaterialTheme.typography.displaySmall)
    data.streak?.takeIf { it > 0 }?.let { Text(pluralStringResource(R.plurals.streak_days, it, it)) }
    if (!limit.isZero) {
        CircularProgressIndicator(progress = { counted.toMillis().toFloat() / limit.toMillis() })
        Text(
            stringResource(R.string.of_limits, durationText(counted.toMinutes()), durationText(limit.toMinutes()))
        )
    }
    Text(stringResource(R.string.unlocks, data.today.unlocks))
    Text(stringResource(R.string.blocked_times, data.today.blocks))
    Notifications(data.today.notifications.values.sum())
    BarChart(
        values = data.hourly(),
        labels = listOf("00", "06", "12", "18", "24"),
        description = stringResource(R.string.chart_hours)
    )
}

@Composable
private fun WeekSummary(data: Overview) {
    val totals = data.days.map { it.total }
    val average = totals.fold(Duration.ZERO, Duration::plus).dividedBy(WEEK.toLong())
    Text(
        stringResource(R.string.daily_average, durationText(average.toMinutes())),
        style = MaterialTheme.typography.titleLarge
    )
    BarChart(totals, data.days.map { dayText(it.date.dayOfWeek) }, stringResource(R.string.chart_week))
    Text(stringResource(R.string.unlocks, data.week.unlocks))
    Text(stringResource(R.string.blocked_times, data.week.blocks))
}

@Composable
private fun Notifications(count: Int) {
    val context = LocalContext.current
    if (PermissionStatus.notificationAccess(context)) {
        Text(stringResource(R.string.notifications_count, count))
    } else {
        OutlinedButton(onClick = { GrantIntents.openNotificationAccess(context) }) {
            Text(stringResource(R.string.allow_notification_count))
        }
    }
}

@Composable
private fun TopApps(data: Overview, week: Boolean, onApp: (String) -> Unit) {
    val days = if (week) data.days else data.days.takeLast(1)
    val used = days.flatMap { it.totals }
        .groupBy { it.packageName }
        .mapValues { (_, rows) -> rows.fold(Duration.ZERO) { sum, row -> sum + row.usage.total } }
        .entries.sortedByDescending { it.value }.take(TOP_APPS)
    val max = used.firstOrNull()?.value?.toMillis()?.coerceAtLeast(1) ?: return
    Text(stringResource(R.string.top_apps), style = MaterialTheme.typography.titleMedium)
    used.forEach { (packageName, time) ->
        Row(
            Modifier.fillMaxWidth().clickable { onApp(packageName) }.padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName)
            Column {
                Text(stringResource(R.string.app_time, data.label(packageName), durationText(time.toMinutes())))
                LinearProgressIndicator(
                    progress = { time.toMillis().toFloat() / max },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(statusText(data, packageName), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** "Blocked", "Gate open until 20:00", "Limit 1 h" or nothing. */
@Composable
fun statusText(data: Overview, packageName: String): String {
    val limit = data.rules[packageName]?.rule?.dailyLimit
    return when (val decision = data.decision(packageName)) {
        is Decision.Block -> stringResource(R.string.status_blocked)
        is Decision.Allow -> when {
            decision.inOpenGate ->
                stringResource(R.string.status_gate_open, timeText(decision.validUntil, data.zone))

            limit != null -> stringResource(R.string.status_limit, durationText(limit.toMinutes()))

            data.rules[packageName] != null -> stringResource(R.string.status_has_gates)

            else -> ""
        }

        null -> ""
    }
}
