package com.timegate.app.feature.focus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.SwitchRow
import com.timegate.app.feature.common.WindowEditor
import com.timegate.app.feature.common.clockText
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.engine.mode.Window
import java.time.ZoneId

private const val WORK_START = 9 * 60
private const val WORK_END = 17 * 60
private val BREAKS = listOf(5L, 15L, 30L)

@Composable
fun FocusScreen(viewModel: FocusViewModel, onBedtime: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Page(stringResource(R.string.nav_focus)) {
        OutlinedButton(onClick = onBedtime) { Text(stringResource(R.string.bedtime_title)) }
        SwitchRow(stringResource(R.string.focus_now), state.focusOn, onChange = viewModel::setOn)
        Breaks(state, viewModel::takeBreak)
        Schedules(state, viewModel)
        Text(stringResource(R.string.focus_apps), style = MaterialTheme.typography.titleMedium)
        state.apps.forEach { (packageName, label) ->
            Row(
                Modifier.fillMaxWidth().clickable { viewModel.toggle(packageName) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(packageName in state.selected, { viewModel.toggle(packageName) })
                Text(label)
            }
        }
    }
}

@Composable
private fun Breaks(state: FocusUiState, takeBreak: (Long) -> Unit) {
    state.breakUntil?.let { Text(stringResource(R.string.break_until, timeText(it, ZoneId.systemDefault()))) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BREAKS.forEach { minutes ->
            OutlinedButton(onClick = { takeBreak(minutes) }) {
                Text(stringResource(R.string.break_for, durationText(minutes)))
            }
        }
    }
}

@Composable
private fun Schedules(state: FocusUiState, viewModel: FocusViewModel) {
    var draft by remember { mutableStateOf(Window(WORK_START, WORK_END)) }
    Text(stringResource(R.string.schedules), style = MaterialTheme.typography.titleMedium)
    state.schedules.forEach { schedule ->
        val window = schedule.window
        val days = window.days.sorted().map { dayText(it) }.joinToString()
        Text(stringResource(R.string.window_summary, clockText(window.startMin), clockText(window.endMin), days))
        TextButton(onClick = { viewModel.delete(schedule.id) }) { Text(stringResource(R.string.action_delete)) }
    }
    WindowEditor(draft) { draft = it }
    Button(
        onClick = { viewModel.add(draft) },
        enabled = draft.days.isNotEmpty() && draft.startMin != draft.endMin
    ) { Text(stringResource(R.string.action_add_schedule)) }
}
