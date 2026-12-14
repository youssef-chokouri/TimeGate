package com.timegate.app.feature.onboarding

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.StatusPill
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.setup.Importance
import com.timegate.engine.setup.SetupItem
import com.timegate.engine.setup.SetupLevel
import com.timegate.engine.setup.SetupStep
import com.timegate.platform.device.GrantIntents

/** The permission checklist, used both at first start and later as "Setup health". */
@Composable
fun SetupScreen(viewModel: SetupViewModel, firstRun: Boolean, onAutostart: () -> Unit, onDone: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDisclosure by rememberSaveable { mutableStateOf(false) }
    val askNotifications =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            // Refused for good: the dialog no longer appears, so send the user to settings.
            if (!granted) GrantIntents.open(context, SetupStep.NOTIFICATIONS)
            viewModel.refresh()
        }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    @SuppressLint("InlinedApi") // the notification step is only listed on Android 13+
    fun grant(step: SetupStep) {
        when (step) {
            SetupStep.ACCESSIBILITY -> showDisclosure = true
            SetupStep.NOTIFICATIONS -> askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            SetupStep.AUTOSTART -> onAutostart()
            else -> GrantIntents.open(context, step)
        }
    }

    if (showDisclosure) {
        AccessibilityDisclosure(
            onAccept = {
                showDisclosure = false
                GrantIntents.open(context, SetupStep.ACCESSIBILITY)
            },
            onDecline = { showDisclosure = false },
            onRestricted = { GrantIntents.openAppDetails(context) }
        )
    } else {
        SetupPage(
            title = stringResource(R.string.setup_title),
            page = if (firstRun) 2 else null,
            bottom = {
                WideButton(stringResource(R.string.action_done), state.level != SetupLevel.NONE, onDone)
            }
        ) {
            Progress(state.items.count { it.done == true }, state.items.size, stringResource(levelText(state.level)))
            GroupCard {
                state.items.forEachIndexed { index, item ->
                    if (index > 0) RowDivider()
                    StepRow(item) { grant(item.step) }
                }
            }
        }
    }
}

@Composable
private fun Progress(done: Int, total: Int, level: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.setup_progress, done, total), color = Tg.colors.muted)
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            trackColor = Tg.colors.track,
            drawStopIndicator = {}
        )
        Text(level, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StepRow(item: SetupItem, onGrant: () -> Unit) {
    val (title, why) = stepText(item.step)
    val importance = when (item.importance) {
        Importance.REQUIRED -> R.string.importance_required
        Importance.RECOMMENDED -> R.string.importance_recommended
        Importance.OPTIONAL -> R.string.importance_optional
    }
    val done = item.done == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(stepIcon(item.step), if (done) Tone.OPEN else Tone.NEUTRAL)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (!done) {
                Text(stringResource(why), style = MaterialTheme.typography.bodySmall, color = Tg.colors.muted)
                Text(
                    stringResource(importance),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.importance == Importance.REQUIRED) Tg.colors.closed else Tg.colors.muted
                )
            }
        }
        if (done) {
            StatusPill(stringResource(R.string.status_done), Tone.OPEN)
        } else {
            FilledTonalButton(onClick = onGrant, contentPadding = PaddingValues(horizontal = 14.dp)) {
                Text(stringResource(if (item.done == null) R.string.action_show_how else R.string.action_allow))
            }
        }
    }
}

/** Shown full screen before sending the user to the accessibility settings (PLAN §9). */
@Composable
private fun AccessibilityDisclosure(onAccept: () -> Unit, onDecline: () -> Unit, onRestricted: () -> Unit) {
    BackHandler(onBack = onDecline)
    SetupPage(
        title = null,
        page = null,
        bottom = {
            WideButton(stringResource(R.string.action_accept), onClick = onAccept)
            OutlinedButton(onClick = onDecline, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.action_not_now))
            }
            TextButton(onClick = onRestricted) { Text(stringResource(R.string.action_app_info)) }
        }
    ) {
        IconBadge(R.drawable.ic_shield, Tone.PRIMARY, 64.dp)
        Text(
            stringResource(R.string.disclosure_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold
        )
        TgCard { Text(stringResource(R.string.disclosure_body), style = MaterialTheme.typography.bodyLarge) }
    }
}

private fun stepIcon(step: SetupStep) = when (step) {
    SetupStep.USAGE_ACCESS -> R.drawable.ic_chart
    SetupStep.ACCESSIBILITY -> R.drawable.ic_accessibility
    SetupStep.NOTIFICATIONS -> R.drawable.ic_bell
    SetupStep.OVERLAY -> R.drawable.ic_layers
    SetupStep.EXACT_ALARM -> R.drawable.ic_alarm
    SetupStep.BATTERY -> R.drawable.ic_battery
    SetupStep.AUTOSTART -> R.drawable.ic_power
}

private fun levelText(level: SetupLevel) = when (level) {
    SetupLevel.NONE -> R.string.level_none
    SetupLevel.STATS_ONLY -> R.string.level_stats_only
    SetupLevel.FALLBACK -> R.string.level_fallback
    SetupLevel.FULL -> R.string.level_full
}

private fun stepText(step: SetupStep): Pair<Int, Int> = when (step) {
    SetupStep.USAGE_ACCESS -> R.string.step_usage_title to R.string.step_usage_why
    SetupStep.ACCESSIBILITY -> R.string.step_accessibility_title to R.string.step_accessibility_why
    SetupStep.NOTIFICATIONS -> R.string.step_notifications_title to R.string.step_notifications_why
    SetupStep.OVERLAY -> R.string.step_overlay_title to R.string.step_overlay_why
    SetupStep.EXACT_ALARM -> R.string.step_alarm_title to R.string.step_alarm_why
    SetupStep.BATTERY -> R.string.step_battery_title to R.string.step_battery_why
    SetupStep.AUTOSTART -> R.string.step_autostart_title to R.string.step_autostart_why
}
