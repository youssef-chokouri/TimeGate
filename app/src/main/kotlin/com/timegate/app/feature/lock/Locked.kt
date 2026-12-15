package com.timegate.app.feature.lock

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.platform.device.DeviceUnlock

/** Shows [content] only after the PIN, while strict mode is on. */
@Composable
fun Locked(content: @Composable () -> Unit) {
    val viewModel = hiltViewModel<LockViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    // A screen that was opened while unlocked stays open, also when strict mode is switched on on it.
    var unlocked by rememberSaveable { mutableStateOf(!current.strict) }
    if (unlocked) {
        content()
    } else {
        PinPrompt(viewModel, current.settings.deviceUnlock) { unlocked = true }
    }
}

@SuppressLint("NewApi") // guarded by DeviceUnlock.isSupported
@Composable
private fun PinPrompt(viewModel: LockViewModel, deviceUnlock: Boolean, onUnlocked: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val title = stringResource(R.string.pin_title)
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconBadge(R.drawable.ic_lock, Tone.PRIMARY, 64.dp)
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            stringResource(if (wrong) R.string.pin_wrong else R.string.pin_locked_body),
            color = if (wrong) Tg.colors.closed else Tg.colors.muted,
            modifier = Modifier.padding(bottom = 24.dp)
        )
        PinPad(
            value = pin,
            error = wrong,
            onChange = {
                if (!busy) {
                    pin = it
                    wrong = false
                }
            }
        ) {
            if (!busy) {
                busy = true
                viewModel.check(pin) { right ->
                    busy = false
                    if (right) onUnlocked() else wrong = true
                    pin = ""
                }
            }
        }
        if (deviceUnlock && DeviceUnlock.isSupported) {
            TextButton(onClick = { DeviceUnlock.ask(context, title, onUnlocked) }) {
                Text(stringResource(R.string.action_use_screen_lock))
            }
        }
    }
}
