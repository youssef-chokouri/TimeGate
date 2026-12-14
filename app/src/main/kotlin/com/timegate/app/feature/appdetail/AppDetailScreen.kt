package com.timegate.app.feature.appdetail

import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.BarChart
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.Timeline
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.dashboard.statusText
import com.timegate.engine.stats.daySegments
import java.time.Duration

@Composable
fun AppDetailScreen(viewModel: OverviewViewModel, onEdit: (String) -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    val packageName = viewModel.packageName ?: return
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val data = overview ?: return CircularProgressIndicator()
    Page(data.label(packageName)) {
        Today(data, packageName)
        Button(onClick = { onEdit(packageName) }) { Text(stringResource(R.string.action_edit_rules)) }
        Rules(data, packageName)
        Text(stringResource(R.string.chart_week), style = MaterialTheme.typography.titleMedium)
        BarChart(
            values = data.days.map { it.app(packageName)?.usage?.total ?: Duration.ZERO },
            labels = data.days.map { dayText(it.date.dayOfWeek) },
            description = stringResource(R.string.chart_week)
        )
        Text(stringResource(R.string.chart_hours), style = MaterialTheme.typography.titleMedium)
        BarChart(data.hourly(packageName), listOf("00", "06", "12", "18", "24"), stringResource(R.string.chart_hours))
    }
}

@Composable
private fun Today(data: Overview, packageName: String) {
    val today = data.days.last().app(packageName)
    val usage = today?.usage
    Text(durationText(usage?.total?.toMinutes() ?: 0), style = MaterialTheme.typography.displaySmall)
    Text(stringResource(R.string.counted_time, durationText(usage?.counted?.toMinutes() ?: 0)))
    Text(stringResource(R.string.gate_time, durationText(usage?.inOpenGate?.toMinutes() ?: 0)))
    Text(stringResource(R.string.launches, today?.launches ?: 0))
    Text(stringResource(R.string.notifications_count, data.today.notifications[packageName] ?: 0))
}

@Composable
private fun Rules(data: Overview, packageName: String) {
    val stored = data.rules[packageName] ?: return Text(stringResource(R.string.no_rule))
    Text(statusText(data, packageName))
    stored.pendingFrom?.let {
        val date = it.atZone(data.zone).toLocalDate()
        Text(stringResource(R.string.pending_change, dayText(date.dayOfWeek), timeText(it, data.zone)))
    }
    Timeline(
        daySegments(stored.rule.gates, data.days.last().date.dayOfWeek),
        stringResource(R.string.timeline_today)
    )
}
