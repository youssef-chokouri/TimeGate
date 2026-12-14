package com.timegate.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.security.isValidPassphrase

private const val FILE_NAME = "timegate-backup.bin"
private const val ANY_TYPE = "application/octet-stream"

/** Encrypted backup to a file the user picks. Restoring is off in strict mode: it could loosen rules. */
// shortcut: deprecated PasswordVisualTransformation, move to SecureTextField when the state-based API is stable.
@Suppress("DEPRECATION")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupSheet(viewModel: SettingsViewModel, strict: Boolean, onDismiss: () -> Unit) {
    var passphrase by remember { mutableStateOf("") }
    val result by viewModel.result.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ANY_TYPE)) { uri ->
        if (uri != null) viewModel.export(uri, passphrase)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restore(uri, passphrase)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tg.colors.card) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.backup_body), color = Tg.colors.muted)
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text(stringResource(R.string.passphrase_label)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            val ready = isValidPassphrase(passphrase)
            Button(onClick = { save.launch(FILE_NAME) }, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_export))
            }
            OutlinedButton(
                onClick = { open.launch(arrayOf(ANY_TYPE)) },
                enabled = ready && !strict,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.action_restore)) }
            result?.let {
                val (message, color) = when (it) {
                    BackupResult.SAVED -> R.string.backup_saved to Tg.colors.open
                    BackupResult.RESTORED -> R.string.backup_restored to Tg.colors.open
                    BackupResult.FAILED -> R.string.backup_failed to Tg.colors.closed
                }
                Text(stringResource(message), color = color)
            }
        }
    }
}
