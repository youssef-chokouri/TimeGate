package com.timegate.app.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.lock.LockUiState
import com.timegate.app.feature.lock.LockViewModel
import com.timegate.app.feature.lock.PinField
import com.timegate.app.feature.onboarding.SetupViewModel
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.security.isValidPin
import com.timegate.engine.setup.SetupLevel
import com.timegate.platform.device.DeviceUnlock
import java.time.ZoneId

@Composable
fun SettingsScreen(
    onSetupHealth: () -> Unit,
    onReport: () -> Unit,
    viewModel: LockViewModel = hiltViewModel(),
    data: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pinSheet by remember { mutableStateOf(false) }
    var backupSheet by remember { mutableStateOf(false) }
    val current = state
    TgPage(stringResource(R.string.nav_settings)) {
        item { HealthCard(onSetupHealth) }
        if (current == null) return@TgPage
        item { SectionLabel(stringResource(R.string.protection)) }
        item { Protection(current, viewModel) { pinSheet = true } }
        item { SectionLabel(stringResource(R.string.reports_data)) }
        item { ReportsAndData(data, onReport) { backupSheet = true } }
    }
    if (pinSheet && current != null) {
        PinEntrySheet(current.settings.pinHash != null, { pinSheet = false }) {
            viewModel.setPin(it)
            pinSheet = false
        }
    }
    if (backupSheet) BackupSheet(data, current?.strict == true) { backupSheet = false }
}

/** Green when blocking works at full strength, amber otherwise; opens Setup health. */
@Composable
private fun HealthCard(onClick: () -> Unit) {
    val setup = hiltViewModel<SetupViewModel>()
    val state by setup.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(setup) {
        setup.refresh()
        onPauseOrDispose {}
    }
    val known = state.items.filter { it.done != null }
    val done = known.count { it.done == true }
    val ok = state.level == SetupLevel.FULL
    val glow = if (ok) MaterialTheme.colorScheme.primaryContainer else Tg.colors.warnBg
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Brush.linearGradient(listOf(glow, Tg.colors.card)))
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(if (ok) R.drawable.ic_shield else R.drawable.ic_warning, if (ok) Tone.PRIMARY else Tone.WARN, 44.dp)
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(if (ok) R.string.health_ok else R.string.health_bad),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (ok) {
                    pluralStringResource(R.plurals.health_ok_body, done, done)
                } else {
                    stringResource(R.string.health_bad_body, done, known.size)
                },
                style = MaterialTheme.typography.bodySmall,
                color = Tg.colors.muted
            )
        }
        Icon(painterResource(R.drawable.ic_chevron), null, tint = Tg.colors.muted)
    }
}

@Composable
private fun Protection(current: LockUiState, viewModel: LockViewModel, onPin: () -> Unit) {
    val settings = current.settings
    val hasPin = settings.pinHash != null
    val offAt = settings.strictOffAt?.takeIf { current.strict }?.let {
        val zone = ZoneId.systemDefault()
        stringResource(R.string.strict_off_at, dayText(it.atZone(zone).dayOfWeek), timeText(it, zone))
    }
    GroupCard {
        SwitchListRow(
            title = stringResource(R.string.strict_mode),
            checked = current.strict && settings.strictOffAt == null,
            subtitle = offAt ?: stringResource(if (hasPin) R.string.strict_body else R.string.strict_needs_pin),
            leading = { IconBadge(R.drawable.ic_lock, Tone.CLOSED) },
            enabled = hasPin,
            onChange = viewModel::setStrict
        )
        RowDivider()
        ListRow(
            title = stringResource(R.string.pin_row),
            subtitle = stringResource(if (hasPin) R.string.pin_set_body else R.string.pin_not_set),
            leading = { IconBadge(R.drawable.ic_key, Tone.PRIMARY) },
            trailing = { Icon(painterResource(R.drawable.ic_chevron), null, tint = Tg.colors.muted) },
            onClick = onPin
        )
        if (DeviceUnlock.isSupported) {
            RowDivider()
            SwitchListRow(
                title = stringResource(R.string.device_unlock),
                checked = settings.deviceUnlock,
                leading = { IconBadge(R.drawable.ic_lock_open, Tone.NEUTRAL) },
                onChange = viewModel::setDeviceUnlock
            )
        }
    }
}

// shortcut: text field until the PIN pad lands (redesign Task 15).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinEntrySheet(change: Boolean, onDismiss: () -> Unit, onPin: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tg.colors.card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val label = if (change) R.string.action_change_pin else R.string.action_set_pin
            Text(stringResource(label), style = MaterialTheme.typography.titleLarge)
            PinField(pin) { pin = it }
            Button(onClick = { onPin(pin) }, enabled = isValidPin(pin), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(label))
            }
        }
    }
}
