package com.timegate.app.feature.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.engine.mode.Window
import java.time.DayOfWeek

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 1440

/** Start, end and days of a weekly window. An end of 00:00 means the end of the day. */
@Composable
fun WindowEditor(window: Window, onChange: (Window) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TimeButton(R.string.from_time, window.startMin) { onChange(window.copy(startMin = it)) }
        TimeButton(R.string.to_time, window.endMin) {
            onChange(window.copy(endMin = if (it == 0) MINUTES_PER_DAY else it))
        }
    }
    DayChips(window.days) { onChange(window.copy(days = it)) }
}

@Composable
private fun DayChips(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DayOfWeek.entries.forEach { day ->
            FilterChip(
                selected = day in days,
                onClick = { onChange(if (day in days) days - day else days + day) },
                label = { Text(dayText(day)) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(label: Int, minuteOfDay: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) { Text(stringResource(label, clockText(minuteOfDay))) }
    if (!open) return
    val state = rememberTimePickerState(
        initialHour = minuteOfDay % MINUTES_PER_DAY / MINUTES_PER_HOUR,
        initialMinute = minuteOfDay % MINUTES_PER_HOUR,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = { open = false },
        text = { TimeInput(state) },
        confirmButton = {
            TextButton(
                onClick = {
                    open = false
                    onPick(state.hour * MINUTES_PER_HOUR + state.minute)
                }
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
