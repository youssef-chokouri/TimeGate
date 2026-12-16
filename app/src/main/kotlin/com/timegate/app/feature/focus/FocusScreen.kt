package com.timegate.app.feature.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.Ring
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay

private const val TICK_MS = 1000L
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3600

@Composable
fun FocusScreen(viewModel: FocusViewModel, onBedtime: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(viewModel.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = viewModel.now()
            delay(TICK_MS)
        }
    }
    var adding by remember { mutableStateOf(false) }
    val manual = state.focusOn && state.focusUntil?.let { now < it } != false
    val scheduled = viewModel.scheduledUntil(now)
    TgPage(stringResource(R.string.nav_focus), subtitle = stringResource(R.string.focus_subtitle), spacing = 12.dp) {
        item { Hero(state, now, manual, scheduled, { viewModel.setOn(true) }) { viewModel.setOn(false) } }
        if (!state.strict &&
            (manual || scheduled != null)
        ) {
            item { Breaks(state.breakUntil?.takeIf { it > now }, viewModel::takeBreak) }
        }
        if (!manual) {
            item { SectionLabel(stringResource(R.string.quick_start)) }
            item { QuickTiles(viewModel::startFor) }
        }
        if (state.strict) {
            item { Text(stringResource(R.string.focus_strict), color = Tg.colors.muted) }
        }
        item { SectionLabel(stringResource(R.string.schedules)) }
        item { Schedules(state.schedules, viewModel::delete) { adding = true } }
        item { BedtimeRow(state.bedtime, onBedtime) }
        item { SectionLabel(stringResource(R.string.focus_apps)) }
        item { FocusApps(state, viewModel::toggle) }
    }
    if (adding) {
        AddScheduleSheet({ adding = false }) {
            viewModel.add(it)
            adding = false
        }
    }
}

/** Off: a start button. On: a ring that empties as timed focus runs out (full when it has no end time). */
@Composable
private fun Hero(
    state: FocusUiState,
    now: Instant,
    manual: Boolean,
    scheduled: Instant?,
    onStart: () -> Unit,
    onEnd: () -> Unit
) {
    TgCard(padding = 20.dp) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (manual || scheduled != null) {
                val until = if (manual) state.focusUntil else scheduled
                val from = state.focusFrom
                val progress = if (manual && until != null && from != null) {
                    Duration.between(now, until).toMillis().toFloat() / Duration.between(from, until).toMillis()
                } else {
                    1f
                }
                Ring(progress, size = 210.dp, color = MaterialTheme.colorScheme.primary) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.focus_on_label), color = Tg.colors.muted)
                        Text(
                            until?.let { countdown(Duration.between(now, it)) }
                                ?: stringResource(R.string.focus_on_short),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(untilText(manual, until), color = Tg.colors.muted)
                    }
                }
                if (manual && !state.strict) {
                    Button(
                        onClick = onEnd,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(Tg.colors.card2, Tg.colors.closed)
                    ) { Text(stringResource(R.string.focus_end)) }
                }
            } else {
                IconBadge(R.drawable.ic_moon, Tone.PRIMARY, 64.dp)
                Text(stringResource(R.string.focus_off_title), style = MaterialTheme.typography.titleLarge)
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.focus_start))
                }
            }
        }
    }
}

@Composable
private fun untilText(manual: Boolean, until: Instant?): String = when {
    until == null -> stringResource(R.string.focus_until_midnight)
    manual -> stringResource(R.string.focus_until, timeText(until, ZoneId.systemDefault()))
    else -> stringResource(R.string.focus_scheduled_until, timeText(until, ZoneId.systemDefault()))
}

/** "mm:ss", or "h:mm:ss" from one hour up. */
private fun countdown(left: Duration): String {
    val seconds = left.seconds.coerceAtLeast(0)
    val minutes = seconds % SECONDS_PER_HOUR / SECONDS_PER_MINUTE
    return if (seconds >= SECONDS_PER_HOUR) {
        String.format(Locale.ROOT, "%d:%02d:%02d", seconds / SECONDS_PER_HOUR, minutes, seconds % SECONDS_PER_MINUTE)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds % SECONDS_PER_MINUTE)
    }
}
