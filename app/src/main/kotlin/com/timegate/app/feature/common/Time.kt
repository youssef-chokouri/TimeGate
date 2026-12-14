package com.timegate.app.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.mode.Window
import java.time.DayOfWeek

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 1440

/** Start, end and days of a weekly window. An end of 00:00 means the end of the day. */
@Composable
fun WindowEditor(window: Window, onChange: (Window) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TimeBox(R.string.time_from, window.startMin, Modifier.weight(1f)) { onChange(window.copy(startMin = it)) }
            TimeBox(R.string.time_to, window.endMin, Modifier.weight(1f)) {
                onChange(window.copy(endMin = if (it == 0) MINUTES_PER_DAY else it))
            }
        }
        DayToggles(window.days) { onChange(window.copy(days = it)) }
    }
}

/** Seven round day buttons; filled = on. */
@Composable
fun DayToggles(days: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        DayOfWeek.entries.forEach { day ->
            DayDot(day, day in days) { onChange(if (day in days) days - day else days + day) }
        }
    }
}

@Composable
fun DayDot(day: DayOfWeek, on: Boolean, onClick: () -> Unit) {
    val name = dayText(day)
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (on) MaterialTheme.colorScheme.primary else Tg.colors.card2)
            .semantics {
                selected = on
                contentDescription = name
            }
            .clickable(role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            dayLetter(day),
            style = MaterialTheme.typography.labelMedium,
            color = if (on) MaterialTheme.colorScheme.onPrimary else Tg.colors.muted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeBox(label: Int, minuteOfDay: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(Tg.colors.card2)
            .clickable { open = true }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = Tg.colors.muted)
        Text(clockText(minuteOfDay), style = MaterialTheme.typography.headlineSmall)
    }
    if (!open) return
    val state = rememberTimePickerState(
        initialHour = minuteOfDay % MINUTES_PER_DAY / MINUTES_PER_HOUR,
        initialMinute = minuteOfDay % MINUTES_PER_HOUR,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = { open = false },
        containerColor = Tg.colors.card,
        text = {
            TimePicker(
                state,
                colors = TimePickerDefaults.colors(clockDialColor = Tg.colors.card2)
            )
        },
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
