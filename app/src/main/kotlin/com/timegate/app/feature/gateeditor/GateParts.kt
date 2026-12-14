package com.timegate.app.feature.gateeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.RoundIconButton
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.common.ui.bg
import com.timegate.app.feature.common.ui.fg
import com.timegate.engine.validate.GateIssue
import java.time.Duration

private const val LIMIT_STEP = 5L
private const val LONG_STEP = 30L

/** −30 − value + +30: steps of 5 or 30 minutes, never below 5. */
@Composable
internal fun Stepper(value: Duration, onChange: (Duration) -> Unit) {
    fun add(minutes: Long) = onChange(Duration.ofMinutes((value.toMinutes() + minutes).coerceAtLeast(LIMIT_STEP)))
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = { add(-LONG_STEP) }) { Text(stringResource(R.string.step_down, LONG_STEP)) }
        RoundIconButton(R.drawable.ic_remove, stringResource(R.string.action_less)) { add(-LIMIT_STEP) }
        Text(
            durationText(value.toMinutes()),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        RoundIconButton(R.drawable.ic_add, stringResource(R.string.action_more)) { add(LIMIT_STEP) }
        TextButton(onClick = { add(LONG_STEP) }) { Text(stringResource(R.string.step_up, LONG_STEP)) }
    }
}

@Composable
internal fun Issue(issue: GateIssue) {
    val tone = if (issue.isError) Tone.CLOSED else Tone.WARN
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(tone.bg()).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = tone.fg())
        Text(stringResource(issueText(issue)), style = MaterialTheme.typography.bodyMedium, color = tone.fg())
    }
}

private fun issueText(issue: GateIssue): Int = when (issue) {
    is GateIssue.InvalidTimes -> R.string.issue_times
    is GateIssue.NoDays -> R.string.issue_days
    is GateIssue.SameTypeOverlap -> R.string.issue_overlap
    is GateIssue.ClosedOverridesOpen -> R.string.issue_closed_wins
    is GateIssue.CapHasNoEffect -> R.string.issue_cap
}
