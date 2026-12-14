package com.timegate.app.feature.report

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.durationText

@Composable
fun ReportScreen(viewModel: ReportViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Page(stringResource(R.string.report_title)) {
        val data = state ?: return@Page CircularProgressIndicator()
        val total = data.report.total.toMinutes()
        val previous = data.report.previousTotal.toMinutes()
        Text(durationText(total), style = MaterialTheme.typography.displaySmall)
        Text(stringResource(R.string.report_previous, durationText(previous)))
        if (previous > 0) {
            val change = if (total <= previous) R.string.report_less else R.string.report_more
            Text(stringResource(change, durationText(kotlin.math.abs(total - previous))))
        }
        Text(stringResource(R.string.blocked_times, data.blocks))
        if (data.report.topApps.isNotEmpty()) {
            Text(stringResource(R.string.top_apps), style = MaterialTheme.typography.titleMedium)
        }
        data.report.topApps.forEach { app ->
            val label = data.labels[app.packageName] ?: app.packageName
            Text(stringResource(R.string.app_time, label, durationText(app.time.toMinutes())))
        }
    }
}
