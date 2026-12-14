package com.timegate.app.feature.onboarding

import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.timegate.app.R
import com.timegate.engine.setup.Oem
import com.timegate.platform.device.GrantIntents

/** How to stop this phone maker from killing TimeGate in the background. */
@Composable
fun AutostartScreen(oem: Oem, onBack: () -> Unit) {
    val context = LocalContext.current
    val steps = when (oem) {
        Oem.XIAOMI -> R.string.oem_xiaomi
        Oem.SAMSUNG -> R.string.oem_samsung
        Oem.HUAWEI -> R.string.oem_huawei
        Oem.OPPO -> R.string.oem_oppo
        Oem.VIVO, Oem.ONEPLUS -> R.string.oem_vivo_oneplus
        Oem.OTHER -> R.string.oem_other
    }
    SetupPage(stringResource(R.string.step_autostart_title)) {
        Text(stringResource(steps))
        Button(onClick = { GrantIntents.openAutostart(context, oem) }) {
            Text(stringResource(R.string.action_open_settings))
        }
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
    }
}
