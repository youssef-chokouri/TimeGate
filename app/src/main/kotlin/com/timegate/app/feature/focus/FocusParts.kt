package com.timegate.app.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.WindowEditor
import com.timegate.app.feature.common.clockText
import com.timegate.app.feature.common.daysText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.ConfirmDialog
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.data.FocusSchedule
import com.timegate.engine.mode.Window
import java.time.Instant
import java.time.ZoneId

private const val WORK_START = 9 * 60
private const val WORK_END = 17 * 60
private const val QUICK_SHORT = 25L
private const val QUICK_LONG = 60L
private val BREAKS = listOf(5L, 15L, 30L)

@Composable
internal fun Breaks(breakUntil: Instant?, takeBreak: (Long) -> Unit) {
    TgCard {
        val title = breakUntil?.let { stringResource(R.string.break_until, timeText(it, ZoneId.systemDefault())) }
            ?: stringResource(R.string.take_break)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BREAKS.forEach { minutes ->
                FilledTonalButton(onClick = { takeBreak(minutes) }, modifier = Modifier.weight(1f)) {
                    Text(durationText(minutes))
                }
            }
        }
    }
}

@Composable
internal fun QuickTiles(startFor: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(QUICK_SHORT, QUICK_LONG).forEach { minutes ->
            TgCard(Modifier.weight(1f), onClick = { startFor(minutes) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadge(R.drawable.ic_timer, Tone.PRIMARY)
                    Text(
                        durationText(minutes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun Schedules(schedules: List<FocusSchedule>, onDelete: (Long) -> Unit, onAdd: () -> Unit) {
    var deleting by remember { mutableStateOf<Long?>(null) }
    deleting?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.confirm_schedule_title),
            body = stringResource(R.string.confirm_schedule_body),
            confirm = stringResource(R.string.action_delete),
            onConfirm = { onDelete(id) },
            onDismiss = { deleting = null }
        )
    }
    GroupCard {
        schedules.forEach { schedule ->
            val window = schedule.window
            ListRow(
                title = stringResource(R.string.gate_times, clockText(window.startMin), clockText(window.endMin)),
                subtitle = daysText(window.days),
                leading = { IconBadge(R.drawable.ic_timer, Tone.PRIMARY) },
                trailing = {
                    IconButton(onClick = { deleting = schedule.id }) {
                        Icon(
                            painterResource(R.drawable.ic_delete),
                            stringResource(R.string.action_delete),
                            tint = Tg.colors.muted
                        )
                    }
                }
            )
            RowDivider()
        }
        ListRow(
            title = stringResource(R.string.action_add_schedule),
            leading = { IconBadge(R.drawable.ic_add, Tone.PRIMARY) },
            onClick = onAdd
        )
    }
}

@Composable
internal fun BedtimeRow(bedtime: Window?, onClick: () -> Unit) {
    GroupCard {
        ListRow(
            title = stringResource(R.string.bedtime_title),
            subtitle = bedtime?.let {
                stringResource(R.string.gate_times, clockText(it.startMin), clockText(it.endMin))
            } ?: stringResource(R.string.focus_off),
            leading = { IconBadge(R.drawable.ic_moon, Tone.PRIMARY) },
            trailing = { Icon(painterResource(R.drawable.ic_chevron), null, tint = Tg.colors.muted) },
            onClick = onClick
        )
    }
}

// shortcut: every installed app is one Column in one card; fine for a few hundred apps, make the rows
// LazyColumn items if the page gets slow.
@Composable
internal fun FocusApps(state: FocusUiState, toggle: (String) -> Unit) {
    GroupCard {
        state.apps.forEachIndexed { index, (packageName, label) ->
            if (index > 0) RowDivider()
            ListRow(
                title = label,
                leading = { AppIcon(packageName, 36.dp) },
                trailing = { Checkbox(packageName in state.selected, onCheckedChange = null) },
                onClick = { toggle(packageName) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddScheduleSheet(onDismiss: () -> Unit, onAdd: (Window) -> Unit) {
    var draft by remember { mutableStateOf(Window(WORK_START, WORK_END)) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tg.colors.card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.focus_new_schedule), style = MaterialTheme.typography.titleLarge)
            WindowEditor(draft) { draft = it }
            Button(
                onClick = { onAdd(draft) },
                enabled = draft.days.isNotEmpty() && draft.startMin != draft.endMin,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.action_add_schedule)) }
        }
    }
}
