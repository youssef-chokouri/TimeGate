package com.timegate.app.feature.gateeditor

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.DayDot
import com.timegate.app.feature.common.clockText
import com.timegate.app.feature.common.dayName
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.daysText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.ConfirmDialog
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SegmentedChoice
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.common.ui.bg
import com.timegate.app.feature.common.ui.fg
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.stats.daySegments
import com.timegate.engine.stats.dialArcs
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId

private const val DEFAULT_LIMIT = 60L
private const val DEFAULT_CAP = 30L
private val WARN_CHOICES = listOf(1L, 5L, 10L, 15L)

@Composable
fun GateEditorScreen(viewModel: GateEditorViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var removing by rememberSaveable { mutableStateOf(false) }
    TgPage(
        stringResource(R.string.editor_title, state.label),
        onBack = onClose,
        actions = {
            if (!state.done) {
                TextButton(onClick = viewModel::save, enabled = state.canSave) {
                    Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    ) {
        if (state.done) {
            item { Saved(state, onClose) }
            return@TgPage
        }
        val rule = state.rule ?: return@TgPage
        item { Dial(rule, viewModel.today) }
        gates(rule, viewModel) { editing = it }
        options(rule, viewModel::change)
        state.issues.forEach { issue -> item { Issue(issue) } }
        if (state.existing) {
            item {
                TextButton(
                    onClick = { removing = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = Tg.colors.closed),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.action_remove_rule)) }
            }
        }
    }
    if (removing) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_remove_title, state.label),
            body = stringResource(R.string.confirm_remove_body),
            confirm = stringResource(R.string.action_remove),
            onConfirm = viewModel::remove,
            onDismiss = { removing = false }
        )
    }
    val gate = state.rule?.gates?.firstOrNull { it.id == editing }
    if (gate != null) GateSheet(gate, viewModel::change) { editing = null }
}

@Composable
private fun Saved(state: GateEditorUiState, onClose: () -> Unit) {
    TgCard(padding = 24.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(R.drawable.ic_check, Tone.OPEN, size = 64.dp)
            val appliesAt = state.appliesAt
            val text = if (appliesAt == null) {
                stringResource(R.string.saved)
            } else {
                val zone = ZoneId.systemDefault()
                val day = dayText(appliesAt.atZone(zone).dayOfWeek)
                stringResource(R.string.pending_change, day, timeText(appliesAt, zone))
            }
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 16.dp)
            )
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_done)) }
        }
    }
}

/** The 24 h dial for one day (today first), with the daily limit in the middle. */
@Composable
private fun Dial(rule: AppRule, today: DayOfWeek) {
    var day by rememberSaveable { mutableStateOf(today) }
    val limit = rule.dailyLimit
    val limitText = if (limit == null) stringResource(R.string.tile_no_limit) else durationText(limit.toMinutes())
    val segments = daySegments(rule.gates, day)
    val gates = segments.map {
        val kind = if (it.type == GateType.OPEN) R.string.intro_open_title else R.string.intro_closed_title
        "${stringResource(kind)} ${stringResource(R.string.gate_times, clockText(it.startMin), clockText(it.endMin))}"
    }
    val description = stringResource(
        R.string.dial_description,
        dayName(day),
        gates.joinToString().ifEmpty { stringResource(R.string.dial_no_gates) }
    )
    TgCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            GateDial(dialArcs(segments), description) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.daily_limit),
                        style = MaterialTheme.typography.bodySmall,
                        color = Tg.colors.muted
                    )
                    Text(
                        limitText,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Legend()
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DayOfWeek.entries.forEach { DayDot(it, it == day) { day = it } }
        }
    }
}

@Composable
private fun Legend() {
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val kinds = listOf(R.string.intro_open_title to Tone.OPEN, R.string.intro_closed_title to Tone.CLOSED)
        kinds.forEach { (label, tone) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(tone.fg()))
                Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = Tg.colors.muted)
            }
        }
    }
}

private fun LazyListScope.gates(rule: AppRule, viewModel: GateEditorViewModel, onEdit: (Long) -> Unit) {
    item { SectionLabel(stringResource(R.string.gates)) }
    if (rule.gates.isNotEmpty()) {
        item {
            GroupCard {
                rule.gates.forEachIndexed { index, gate ->
                    if (index > 0) RowDivider()
                    GateRow(gate) { onEdit(gate.id) }
                }
            }
        }
    }
    item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val half = Modifier.weight(1f)
            AddButton(R.string.action_add_open, Tone.OPEN, half) { viewModel.addGate(GateType.OPEN) }
            AddButton(R.string.action_add_closed, Tone.CLOSED, half) { viewModel.addGate(GateType.CLOSED) }
        }
    }
}

@Composable
private fun GateRow(gate: Gate, onClick: () -> Unit) {
    val tone = if (gate.type == GateType.OPEN) Tone.OPEN else Tone.CLOSED
    val kind = stringResource(if (gate.type == GateType.OPEN) R.string.gate_open_note else R.string.intro_closed_title)
    ListRow(
        title = stringResource(R.string.gate_times, clockText(gate.startMin), clockText(gate.endMin)),
        subtitle = "$kind · ${daysText(gate.days)}",
        leading = { Box(Modifier.size(width = 6.dp, height = 36.dp).clip(CircleShape).background(tone.fg())) },
        trailing = { Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Tg.colors.muted) },
        onClick = onClick
    )
}

@Composable
private fun AddButton(label: Int, tone: Tone, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = tone.bg(), contentColor = tone.fg())
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(18.dp))
        Text(stringResource(label), modifier = Modifier.padding(start = 6.dp), maxLines = 1)
    }
}

private fun LazyListScope.options(rule: AppRule, change: ((AppRule) -> AppRule) -> Unit) {
    item { SectionLabel(stringResource(R.string.options)) }
    item {
        GroupCard {
            SwitchListRow(stringResource(R.string.daily_limit), rule.dailyLimit != null) { on ->
                change { it.copy(dailyLimit = if (on) Duration.ofMinutes(DEFAULT_LIMIT) else null) }
            }
            rule.dailyLimit?.let { limit -> Stepper(limit) { value -> change { it.copy(dailyLimit = value) } } }
            RowDivider()
            SwitchListRow(stringResource(R.string.open_cap), rule.openGateCap != null) { on ->
                change { it.copy(openGateCap = if (on) Duration.ofMinutes(DEFAULT_CAP) else null) }
            }
            rule.openGateCap?.let { cap -> Stepper(cap) { value -> change { it.copy(openGateCap = value) } } }
            RowDivider()
            SwitchListRow(stringResource(R.string.allow_extra_time), rule.extraTimeEnabled) { on ->
                change { it.copy(extraTimeEnabled = on) }
            }
            RowDivider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.warn_before), style = MaterialTheme.typography.bodyLarge)
                SegmentedChoice(
                    WARN_CHOICES.map { durationText(it) },
                    WARN_CHOICES.indexOf(rule.warnBefore.toMinutes())
                ) { index -> change { it.copy(warnBefore = Duration.ofMinutes(WARN_CHOICES[index])) } }
            }
        }
    }
}
