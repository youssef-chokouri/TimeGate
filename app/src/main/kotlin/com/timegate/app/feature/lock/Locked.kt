package com.timegate.app.feature.lock

import android.annotation.SuppressLint
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.Page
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
    val context = LocalContext.current
    val title = stringResource(R.string.pin_title)
    Page(title) {
        PinField(pin) {
            pin = it
            wrong = false
        }
        if (wrong) Text(stringResource(R.string.pin_wrong))
        Button(onClick = { viewModel.check(pin) { right -> if (right) onUnlocked() else wrong = true } }) {
            Text(stringResource(R.string.action_unlock))
        }
        if (deviceUnlock && DeviceUnlock.isSupported) {
            OutlinedButton(onClick = { DeviceUnlock.ask(context, title, onUnlocked) }) {
                Text(stringResource(R.string.action_use_screen_lock))
            }
        }
    }
}

// shortcut: deprecated PasswordVisualTransformation, move to SecureTextField when the state-based API is stable.
@Suppress("DEPRECATION")
@Composable
fun PinField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.pin_label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    )
}
