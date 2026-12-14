package com.timegate.app.feature.settings

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.SwitchRow
import com.timegate.app.feature.common.dayText
import com.timegate.app.feature.common.timeText
import com.timegate.app.feature.lock.LockViewModel
import com.timegate.app.feature.lock.PinField
import com.timegate.engine.security.isValidPin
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
    var pin by remember { mutableStateOf("") }
    Page(stringResource(R.string.nav_settings)) {
        val current = state ?: return@Page
        val settings = current.settings
        val strictOn = current.strict && settings.strictOffAt == null
        SwitchRow(stringResource(R.string.strict_mode), strictOn, settings.pinHash != null, viewModel::setStrict)
        Text(stringResource(R.string.strict_body))
        settings.strictOffAt?.takeIf { current.strict }?.let {
            val zone = ZoneId.systemDefault()
            val day = dayText(it.atZone(zone).dayOfWeek)
            Text(stringResource(R.string.strict_off_at, day, timeText(it, zone)))
        }
        PinField(pin) { pin = it }
        Button(
            onClick = {
                viewModel.setPin(pin)
                pin = ""
            },
            enabled = isValidPin(pin)
        ) {
            Text(
                stringResource(
                    if (settings.pinHash ==
                        null
                    ) {
                        R.string.action_set_pin
                    } else {
                        R.string.action_change_pin
                    }
                )
            )
        }
        if (DeviceUnlock.isSupported) {
            SwitchRow(
                stringResource(R.string.device_unlock),
                settings.deviceUnlock,
                onChange = viewModel::setDeviceUnlock
            )
        }
        HistorySection(data, onReport)
        BackupSection(data, current.strict)
        OutlinedButton(onClick = onSetupHealth) { Text(stringResource(R.string.action_setup_health)) }
    }
}
