package com.timegate.app.feature.onboarding

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.engine.setup.Importance
import com.timegate.engine.setup.SetupItem
import com.timegate.engine.setup.SetupLevel
import com.timegate.engine.setup.SetupStep
import com.timegate.platform.device.GrantIntents

/** The permission checklist, used both at first start and later as "Setup health". */
@Composable
fun SetupScreen(viewModel: SetupViewModel, onAutostart: () -> Unit, onDone: () -> Unit) {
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
        SetupPage(stringResource(R.string.setup_title)) {
            Text(stringResource(levelText(state.level)))
            state.items.forEach { item -> StepCard(item) { grant(item.step) } }
            Button(onClick = onDone, enabled = state.level != SetupLevel.NONE) {
                Text(stringResource(R.string.action_done))
            }
        }
    }
}

@Composable
private fun StepCard(item: SetupItem, onGrant: () -> Unit) {
    val (title, why) = stepText(item.step)
    val importance = when (item.importance) {
        Importance.REQUIRED -> R.string.importance_required
        Importance.RECOMMENDED -> R.string.importance_recommended
        Importance.OPTIONAL -> R.string.importance_optional
    }
    SetupCard(stringResource(title), stringResource(why)) {
        Text(stringResource(importance))
        if (item.done == true) {
            Text(stringResource(R.string.status_done))
        } else {
            Button(onClick = onGrant) {
                Text(stringResource(if (item.done == null) R.string.action_show_how else R.string.action_allow))
            }
        }
    }
}

/** Shown full screen before sending the user to the accessibility settings (PLAN §9). */
@Composable
private fun AccessibilityDisclosure(onAccept: () -> Unit, onDecline: () -> Unit, onRestricted: () -> Unit) {
    BackHandler(onBack = onDecline)
    SetupPage(stringResource(R.string.disclosure_title)) {
        Text(stringResource(R.string.disclosure_body))
        Button(onClick = onAccept) { Text(stringResource(R.string.action_accept)) }
        OutlinedButton(onClick = onDecline) { Text(stringResource(R.string.action_not_now)) }
        TextButton(onClick = onRestricted) { Text(stringResource(R.string.action_app_info)) }
    }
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
