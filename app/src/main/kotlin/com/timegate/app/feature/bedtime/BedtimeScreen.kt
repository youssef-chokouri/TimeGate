package com.timegate.app.feature.bedtime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.WindowEditor
import com.timegate.app.feature.common.clockText
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.mode.Window
import com.timegate.engine.mode.windowLength
import com.timegate.platform.device.Bedtime
import com.timegate.platform.device.GrantIntents

private const val NIGHT_START = 23 * 60
private const val NIGHT_END = 7 * 60
private const val GLOW_X = 0.75f
private const val GLOW_Y = 0.3f
private const val GLOW_RADIUS = 0.7f

@Composable
fun BedtimeScreen(viewModel: BedtimeViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dnd = Bedtime.canUseDnd(context)
    val grayscale = Bedtime.canUseGrayscale(context)
    var help by remember { mutableStateOf(false) }
    TgPage(stringResource(R.string.bedtime_title), subtitle = stringResource(R.string.bedtime_body), onBack = onBack) {
        item {
            NightCard(state.bedtime) { on ->
                viewModel.change { it.copy(bedtime = if (on) Window(NIGHT_START, NIGHT_END) else null) }
            }
        }
        state.bedtime?.let { window ->
            item { TgCard { WindowEditor(window) { edited -> viewModel.change { it.copy(bedtime = edited) } } } }
        }
        item { SectionLabel(stringResource(R.string.while_you_sleep)) }
        item {
            GroupCard {
                if (dnd) {
                    SwitchListRow(
                        title = stringResource(R.string.bedtime_dnd),
                        checked = state.bedtimeDnd,
                        leading = { IconBadge(R.drawable.ic_dnd, Tone.NEUTRAL) }
                    ) { on -> viewModel.change { it.copy(bedtimeDnd = on) } }
                } else {
                    SetupRow(R.drawable.ic_dnd, R.string.bedtime_dnd, R.string.action_allow_dnd) {
                        GrantIntents.openDndAccess(context)
                    }
                }
                RowDivider()
                if (grayscale) {
                    SwitchListRow(
                        title = stringResource(R.string.bedtime_grayscale),
                        checked = state.bedtimeGrayscale,
                        leading = { IconBadge(R.drawable.ic_contrast, Tone.NEUTRAL) }
                    ) { on -> viewModel.change { it.copy(bedtimeGrayscale = on) } }
                } else {
                    SetupRow(R.drawable.ic_contrast, R.string.bedtime_grayscale, R.string.needs_setup) { help = true }
                }
            }
        }
    }
    if (help) {
        AlertDialog(
            onDismissRequest = { help = false },
            confirmButton = { TextButton(onClick = { help = false }) { Text(stringResource(R.string.action_done)) } },
            title = { Text(stringResource(R.string.bedtime_grayscale)) },
            text = { Text(stringResource(R.string.grayscale_help, context.packageName)) },
            containerColor = Tg.colors.card
        )
    }
}

/** Night-sky card: start time, end time and hours of rest, and the main switch. */
@Composable
private fun NightCard(bedtime: Window?, onSwitch: (Boolean) -> Unit) {
    val glow = MaterialTheme.colorScheme.primaryContainer
    val card = Tg.colors.card
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 150.dp)
            .clip(MaterialTheme.shapes.medium)
            .drawBehind {
                val center = Offset(size.width * GLOW_X, size.height * GLOW_Y)
                drawRect(Brush.radialGradient(listOf(glow, card), center, size.width * GLOW_RADIUS))
            }
            .padding(20.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_moon),
            null,
            tint = Tg.colors.primaryLight,
            modifier = Modifier.align(Alignment.TopEnd).size(40.dp)
        )
        Column {
            Text(stringResource(R.string.bedtime_title), color = Tg.colors.muted)
            Text(
                bedtime?.let { clockText(it.startMin) } ?: stringResource(R.string.focus_off),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold
            )
            if (bedtime != null) {
                val rest = durationText(windowLength(bedtime).toMinutes())
                Text(stringResource(R.string.bedtime_rest, clockText(bedtime.endMin), rest), color = Tg.colors.muted)
            }
        }
        Switch(bedtime != null, onSwitch, Modifier.align(Alignment.BottomEnd))
    }
}

@Composable
private fun SetupRow(icon: Int, title: Int, subtitle: Int, onClick: () -> Unit) {
    ListRow(
        title = stringResource(title),
        subtitle = stringResource(subtitle),
        leading = { IconBadge(icon, Tone.NEUTRAL) },
        trailing = { Icon(painterResource(R.drawable.ic_chevron), null, tint = Tg.colors.muted) },
        onClick = onClick
    )
}
