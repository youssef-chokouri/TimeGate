package com.timegate.app.feature.appdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.BarChart
import com.timegate.app.feature.common.HOUR_LABELS
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.Timeline
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.Loading
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.StatTile
import com.timegate.app.feature.common.ui.StatusPill
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.dashboard.statusText
import com.timegate.app.feature.dashboard.statusTone
import com.timegate.app.feature.group.GroupViewModel
import com.timegate.app.ui.theme.Space
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.enforce.INSTAGRAM
import com.timegate.engine.enforce.YOUTUBE
import com.timegate.engine.stats.daySegments
import java.time.Duration

@Composable
fun AppDetailScreen(viewModel: OverviewViewModel, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    val packageName = viewModel.packageName ?: return
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val data = overview
    TgPage(data?.label(packageName).orEmpty(), onBack = onBack) {
        if (data == null) {
            item { Loading() }
            return@TgPage
        }
        item { Header(data, packageName) }
        item { Tiles(data, packageName) }
        if (packageName == INSTAGRAM) item { MessagesOnly(hiltViewModel()) }
        if (packageName == YOUTUBE) item { ShortsOnly(hiltViewModel()) }
        details(data, packageName)
        item {
            TgCard {
                Text(stringResource(R.string.chart_week), style = MaterialTheme.typography.titleMedium)
                BarChart(
                    values = data.days.map { it.app(packageName)?.usage?.total ?: Duration.ZERO },
                    labels = data.days.map { dayText(it.date.dayOfWeek) },
                    description = stringResource(R.string.chart_week),
                    average = data.days.fold(Duration.ZERO) { sum, day ->
                        sum + (day.app(packageName)?.usage?.total ?: Duration.ZERO)
                    }.dividedBy(data.days.size.toLong())
                )
            }
        }
        item { Gates(data, packageName) }
        item {
            TgCard {
                Text(stringResource(R.string.chart_hours), style = MaterialTheme.typography.titleMedium)
                BarChart(
                    data.hourly(packageName),
                    HOUR_LABELS,
                    stringResource(R.string.chart_hours),
                    highlight = data.hourBar
                )
            }
        }
        item {
            Button(onClick = { onEdit(packageName) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.action_edit_rules))
            }
        }
    }
}

@Composable
private fun MessagesOnly(viewModel: GroupViewModel) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val wanted = settings.copy(instaMessagesOnly = !settings.instaMessagesOnly)
    GroupCard {
        SwitchListRow(
            stringResource(R.string.messages_only),
            checked = settings.instaMessagesOnly,
            subtitle = stringResource(R.string.messages_only_help),
            enabled = viewModel.allowed(settings, wanted)
        ) { on -> viewModel.change { it.copy(instaMessagesOnly = on) } }
    }
}

@Composable
private fun ShortsOnly(viewModel: GroupViewModel) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val wanted = settings.copy(ytShortsOnly = !settings.ytShortsOnly)
    GroupCard {
        SwitchListRow(
            stringResource(R.string.shorts_only),
            checked = settings.ytShortsOnly,
            subtitle = stringResource(R.string.shorts_only_help),
            enabled = viewModel.allowed(settings, wanted)
        ) { on -> viewModel.change { it.copy(ytShortsOnly = on) } }
    }
}

@Composable
private fun Header(data: Overview, packageName: String) {
    Row(
        Modifier.padding(horizontal = Space.xs, vertical = Space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.l)
    ) {
        AppIcon(packageName, size = 56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            val status = statusText(data, packageName)
            if (status.isEmpty()) {
                Text(stringResource(R.string.no_rule), color = Tg.colors.muted)
            } else {
                StatusPill(status, statusTone(data, packageName))
            }
            data.rules[packageName]?.pendingFrom?.let {
                val date = it.atZone(data.zone).toLocalDate()
                Text(
                    stringResource(R.string.pending_change, dayText(date.dayOfWeek), timeText(it, data.zone)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Tg.colors.warn
                )
            }
        }
    }
}

@Composable
private fun Tiles(data: Overview, packageName: String) {
    val usage = data.days.last().app(packageName)?.usage
    val limit = data.rules[packageName]?.rule?.dailyLimit
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile(stringResource(R.string.today), durationText(usage?.total?.toMinutes() ?: 0), Modifier.weight(1f))
        if (limit == null) {
            StatTile(stringResource(R.string.tile_left), stringResource(R.string.tile_no_limit), Modifier.weight(1f))
        } else {
            val left = (limit - (usage?.counted ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO)
            val tone = if (left.isZero) Tone.CLOSED else Tone.PRIMARY
            StatTile(stringResource(R.string.tile_left), durationText(left.toMinutes()), Modifier.weight(1f), tone)
        }
    }
}

private fun LazyListScope.details(data: Overview, packageName: String) {
    item { SectionLabel(stringResource(R.string.details)) }
    item {
        val today = data.days.last().app(packageName)
        val usage = today?.usage
        GroupCard {
            ValueRow(R.string.detail_counted, durationText(usage?.counted?.toMinutes() ?: 0))
            RowDivider()
            ValueRow(R.string.detail_gate, durationText(usage?.inOpenGate?.toMinutes() ?: 0))
            RowDivider()
            ValueRow(R.string.detail_opened, "${today?.launches ?: 0}")
            RowDivider()
            ValueRow(R.string.detail_notifications, "${data.today.notifications[packageName] ?: 0}")
        }
    }
}

/** A label on the left and its value on the right, so a column of values is easy to scan. */
@Composable
private fun ValueRow(label: Int, value: String) {
    ListRow(
        stringResource(label),
        trailing = { Text(value, style = MaterialTheme.typography.titleMedium) }
    )
}

@Composable
private fun Gates(data: Overview, packageName: String) {
    val stored = data.rules[packageName] ?: return
    TgCard {
        Text(stringResource(R.string.timeline_today), style = MaterialTheme.typography.titleMedium)
        Timeline(
            daySegments(stored.rule.gates, data.days.last().date.dayOfWeek),
            stringResource(R.string.timeline_today)
        )
    }
}
