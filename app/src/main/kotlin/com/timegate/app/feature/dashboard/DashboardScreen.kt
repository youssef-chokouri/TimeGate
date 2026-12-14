package com.timegate.app.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.BarChart
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.WEEK
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.Ring
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SegmentedChoice
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.common.ui.fg
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.decision.Decision
import com.timegate.platform.device.GrantIntents
import com.timegate.platform.device.PermissionStatus
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val TOP_APPS = 5
private const val TODAY = 0
private const val THIS_WEEK = 1

@Composable
fun DashboardScreen(viewModel: OverviewViewModel, onApp: (String) -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(TODAY) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val data = overview
    val week = tab == THIS_WEEK
    val subtitle = when {
        data == null -> null
        week -> stringResource(R.string.chart_week)
        else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).format(data.days.last().date)
    }
    TgPage(stringResource(if (week) R.string.this_week else R.string.today), subtitle) {
        item {
            SegmentedChoice(listOf(stringResource(R.string.today), stringResource(R.string.week)), tab) { tab = it }
        }
        if (data == null) {
            item { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() } }
        } else {
            if (week) weekSummary(data) else todaySummary(data)
            topApps(data, week, onApp)
        }
    }
}

private fun LazyListScope.todaySummary(data: Overview) {
    item {
        val limit = data.rules.values.mapNotNull { it.rule.dailyLimit }.fold(Duration.ZERO, Duration::plus)
        val counted = data.days.last().totals
            .filter { data.rules[it.packageName]?.rule?.dailyLimit != null }
            .fold(Duration.ZERO) { sum, app -> sum + app.usage.counted }
        val progress = if (limit.isZero) null else counted.toMillis().toFloat() / limit.toMillis()
        TgCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Ring(progress) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val total = durationText(data.days.last().total.toMinutes())
                        Text(total, style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.screen_time),
                            style = MaterialTheme.typography.bodySmall,
                            color = Tg.colors.muted
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatLine(R.drawable.ic_phone, stringResource(R.string.unlocks, data.today.unlocks))
                    StatLine(R.drawable.ic_block, stringResource(R.string.blocked_times, data.today.blocks))
                    data.streak?.takeIf { it > 0 }?.let {
                        StatLine(R.drawable.ic_fire, pluralStringResource(R.plurals.streak_days, it, it), Tone.WARN)
                    }
                }
            }
            if (!limit.isZero) {
                val used = durationText(counted.toMinutes())
                Text(
                    stringResource(R.string.of_limits, used, durationText(limit.toMinutes())),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tg.colors.muted
                )
            }
        }
    }
    item { Notifications(data.today.notifications.values.sum()) }
    item {
        TgCard {
            Text(stringResource(R.string.chart_hours), style = MaterialTheme.typography.titleMedium)
            BarChart(
                values = data.hourly(),
                labels = listOf("00", "06", "12", "18", "24"),
                description = stringResource(R.string.chart_hours),
                highlight = data.now.atZone(data.zone).hour
            )
        }
    }
}

private fun LazyListScope.weekSummary(data: Overview) {
    item {
        val totals = data.days.map { it.total }
        val average = totals.fold(Duration.ZERO, Duration::plus).dividedBy(WEEK.toLong())
        TgCard {
            Text(
                stringResource(R.string.daily_average),
                style = MaterialTheme.typography.bodySmall,
                color = Tg.colors.muted
            )
            Text(durationText(average.toMinutes()), style = MaterialTheme.typography.headlineMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                StatLine(R.drawable.ic_phone, stringResource(R.string.unlocks, data.week.unlocks))
                StatLine(R.drawable.ic_block, stringResource(R.string.blocked_times, data.week.blocks))
            }
            BarChart(totals, data.days.map { dayText(it.date.dayOfWeek) }, stringResource(R.string.chart_week))
        }
    }
}

@Composable
private fun StatLine(icon: Int, text: String, tone: Tone = Tone.NEUTRAL) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(icon), contentDescription = null, tint = tone.fg(), modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Notifications(count: Int) {
    val context = LocalContext.current
    val badge = @Composable { IconBadge(R.drawable.ic_bell, Tone.PRIMARY) }
    GroupCard {
        if (PermissionStatus.notificationAccess(context)) {
            ListRow(stringResource(R.string.notifications_count, count), leading = badge)
        } else {
            ListRow(
                stringResource(R.string.allow_notification_count),
                leading = badge,
                trailing = { Chevron() },
                onClick = { GrantIntents.openNotificationAccess(context) }
            )
        }
    }
}

@Composable
private fun Chevron() {
    Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Tg.colors.muted)
}

private fun LazyListScope.topApps(data: Overview, week: Boolean, onApp: (String) -> Unit) {
    val days = if (week) data.days else data.days.takeLast(1)
    val used = days.flatMap { it.totals }
        .groupBy { it.packageName }
        .mapValues { (_, rows) -> rows.fold(Duration.ZERO) { sum, row -> sum + row.usage.total } }
        .entries.sortedByDescending { it.value }.take(TOP_APPS)
    val max = used.firstOrNull()?.value?.toMillis()?.coerceAtLeast(1) ?: return
    item { SectionLabel(stringResource(R.string.top_apps)) }
    item {
        GroupCard {
            used.forEachIndexed { index, (packageName, time) ->
                if (index > 0) RowDivider()
                AppUsageRow(data, packageName, time, time.toMillis().toFloat() / max) { onApp(packageName) }
            }
        }
    }
}

@Composable
private fun AppUsageRow(data: Overview, packageName: String, time: Duration, share: Float, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                Text(
                    data.label(packageName),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    durationText(time.toMinutes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tg.colors.muted
                )
            }
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Tg.colors.track)) {
                Box(
                    Modifier.fillMaxWidth(share).height(6.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            val status = statusText(data, packageName)
            if (status.isNotEmpty()) {
                Text(status, style = MaterialTheme.typography.bodySmall, color = statusTone(data, packageName).fg())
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

/** The color that goes with [statusText]: red blocked, green inside an Open Gate, violet a limit. */
fun statusTone(data: Overview, packageName: String): Tone = when (val decision = data.decision(packageName)) {
    is Decision.Block -> Tone.CLOSED
    is Decision.Allow -> when {
        decision.inOpenGate -> Tone.OPEN
        data.rules[packageName]?.rule?.dailyLimit != null -> Tone.PRIMARY
        else -> Tone.NEUTRAL
    }
    null -> Tone.NEUTRAL
}
