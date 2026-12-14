package com.timegate.app.feature.bedtime

import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
import com.timegate.app.feature.common.SwitchRow
import com.timegate.app.feature.common.WindowEditor
import com.timegate.engine.mode.Window
import com.timegate.platform.device.Bedtime
import com.timegate.platform.device.GrantIntents

private const val NIGHT_START = 23 * 60
private const val NIGHT_END = 7 * 60

@Composable
fun BedtimeScreen(viewModel: BedtimeViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val dnd = Bedtime.canUseDnd(context)
    val grayscale = Bedtime.canUseGrayscale(context)
    Page(stringResource(R.string.bedtime_title)) {
        Text(stringResource(R.string.bedtime_body))
        SwitchRow(stringResource(R.string.bedtime_on), state.bedtime != null) { on ->
            viewModel.change { it.copy(bedtime = if (on) Window(NIGHT_START, NIGHT_END) else null) }
        }
        state.bedtime?.let { window ->
            WindowEditor(window) { edited -> viewModel.change { it.copy(bedtime = edited) } }
        }
        SwitchRow(stringResource(R.string.bedtime_dnd), state.bedtimeDnd, dnd) { on ->
            viewModel.change { it.copy(bedtimeDnd = on) }
        }
        if (!dnd) {
            OutlinedButton(onClick = { GrantIntents.openDndAccess(context) }) {
                Text(stringResource(R.string.action_allow_dnd))
            }
        }
        SwitchRow(stringResource(R.string.bedtime_grayscale), state.bedtimeGrayscale, grayscale) { on ->
            viewModel.change { it.copy(bedtimeGrayscale = on) }
        }
        if (!grayscale) Text(stringResource(R.string.grayscale_help, context.packageName))
    }
}
