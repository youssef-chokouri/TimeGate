package com.timegate.app.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.engine.setup.Oem
import com.timegate.platform.device.GrantIntents

/** "1. " at the start of a step line; the number is drawn as a badge instead. */
private val STEP_NUMBER = Regex("""^\d+\.\s*""")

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
    SetupPage(
        title = stringResource(R.string.step_autostart_title),
        page = null,
        bottom = {
            WideButton(stringResource(R.string.action_open_settings)) { GrantIntents.openAutostart(context, oem) }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_back))
            }
        }
    ) {
        TgCard {
            stringResource(steps).lines().filter { it.isNotBlank() }.forEachIndexed { index, line ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StepNumber(index + 1)
                    Text(line.replace(STEP_NUMBER, ""), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
