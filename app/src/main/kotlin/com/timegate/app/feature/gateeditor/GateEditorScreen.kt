package com.timegate.app.feature.gateeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.SwitchRow
import com.timegate.app.feature.common.Timeline
import com.timegate.app.feature.common.WindowEditor
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.engine.mode.Window
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.stats.daySegments
import com.timegate.engine.validate.GateIssue
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId

private const val LIMIT_STEP = 5L
private const val LONG_STEP = 30L
private const val DEFAULT_LIMIT = 60L
private const val DEFAULT_CAP = 30L
private val WARN_CHOICES = listOf(1L, 5L, 10L, 15L)

@Composable
fun GateEditorScreen(viewModel: GateEditorViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Page(stringResource(R.string.editor_title, state.label)) {
        if (state.done) {
            Saved(state, onClose)
            return@Page
        }
        val rule = state.rule ?: return@Page
        Limit(rule, viewModel::change)
        Gates(rule, viewModel)
        Options(rule, viewModel::change)
        state.issues.forEach { issue ->
            val color = if (issue.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
            Text(stringResource(issueText(issue)), color = color)
        }
        Button(onClick = viewModel::save, enabled = state.canSave) { Text(stringResource(R.string.action_save)) }
        if (state.existing) {
            TextButton(onClick = viewModel::remove) { Text(stringResource(R.string.action_remove_rule)) }
        }
    }
}

@Composable
private fun Saved(state: GateEditorUiState, onClose: () -> Unit) {
    val appliesAt = state.appliesAt
    if (appliesAt == null) {
        Text(stringResource(R.string.saved))
    } else {
        val zone = ZoneId.systemDefault()
        val day = dayText(appliesAt.atZone(zone).dayOfWeek)
        Text(stringResource(R.string.pending_change, day, timeText(appliesAt, zone)))
    }
    Button(onClick = onClose) { Text(stringResource(R.string.action_done)) }
}

@Composable
private fun Limit(rule: AppRule, change: ((AppRule) -> AppRule) -> Unit) {
    SwitchRow(stringResource(R.string.daily_limit), rule.dailyLimit != null) { on ->
        change { it.copy(dailyLimit = if (on) Duration.ofMinutes(DEFAULT_LIMIT) else null) }
    }
    rule.dailyLimit?.let { limit -> Stepper(limit) { value -> change { it.copy(dailyLimit = value) } } }
}

/** Changes a duration in steps of 5 or 30 minutes, never below 5. */
@Composable
private fun Stepper(value: Duration, onChange: (Duration) -> Unit) {
    fun add(minutes: Long) = onChange(Duration.ofMinutes((value.toMinutes() + minutes).coerceAtLeast(LIMIT_STEP)))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { add(-LONG_STEP) }) { Text(stringResource(R.string.step_down, LONG_STEP)) }
        TextButton(onClick = { add(-LIMIT_STEP) }) { Text(stringResource(R.string.step_down, LIMIT_STEP)) }
        Text(durationText(value.toMinutes()), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { add(LIMIT_STEP) }) { Text(stringResource(R.string.step_up, LIMIT_STEP)) }
        TextButton(onClick = { add(LONG_STEP) }) { Text(stringResource(R.string.step_up, LONG_STEP)) }
    }
}

@Composable
private fun Gates(rule: AppRule, viewModel: GateEditorViewModel) {
    DayOfWeek.entries.takeIf { rule.gates.isNotEmpty() }?.forEach { day ->
        Text(dayText(day), style = MaterialTheme.typography.labelMedium)
        Timeline(daySegments(rule.gates, day), dayText(day))
    }
    rule.gates.forEach { gate -> GateRow(gate, viewModel::change) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { viewModel.addGate(GateType.OPEN) }) {
            Text(stringResource(R.string.action_add_open))
        }
        OutlinedButton(onClick = { viewModel.addGate(GateType.CLOSED) }) {
            Text(stringResource(R.string.action_add_closed))
        }
    }
}

@Composable
private fun GateRow(gate: Gate, change: ((AppRule) -> AppRule) -> Unit) {
    val title = if (gate.type == GateType.OPEN) R.string.intro_open_title else R.string.intro_closed_title
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
    WindowEditor(Window(gate.startMin, gate.endMin, gate.days)) { window ->
        val edited = gate.copy(startMin = window.startMin, endMin = window.endMin, days = window.days)
        change { rule -> rule.copy(gates = rule.gates.map { if (it.id == gate.id) edited else it }) }
    }
    TextButton(onClick = { change { rule -> rule.copy(gates = rule.gates - gate) } }) {
        Text(stringResource(R.string.action_delete_gate))
    }
}

@Composable
private fun Options(rule: AppRule, change: ((AppRule) -> AppRule) -> Unit) {
    SwitchRow(stringResource(R.string.open_cap), rule.openGateCap != null) { on ->
        change { it.copy(openGateCap = if (on) Duration.ofMinutes(DEFAULT_CAP) else null) }
    }
    rule.openGateCap?.let { cap -> Stepper(cap) { value -> change { it.copy(openGateCap = value) } } }
    SwitchRow(stringResource(R.string.allow_extra_time), rule.extraTimeEnabled) { on ->
        change { it.copy(extraTimeEnabled = on) }
    }
    Text(stringResource(R.string.warn_before))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WARN_CHOICES.forEach { minutes ->
            val value = Duration.ofMinutes(minutes)
            OutlinedButton(
                onClick = { change { it.copy(warnBefore = value) } },
                enabled = rule.warnBefore != value
            ) { Text(durationText(minutes)) }
        }
    }
}

private fun issueText(issue: GateIssue): Int = when (issue) {
    is GateIssue.InvalidTimes -> R.string.issue_times
    is GateIssue.NoDays -> R.string.issue_days
    is GateIssue.SameTypeOverlap -> R.string.issue_overlap
    is GateIssue.ClosedOverridesOpen -> R.string.issue_closed_wins
    is GateIssue.CapHasNoEffect -> R.string.issue_cap
}
