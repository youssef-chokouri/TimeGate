package com.timegate.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.SwitchRow
import com.timegate.engine.report.RETENTION_CHOICES
import com.timegate.engine.security.isValidPassphrase

private const val FILE_NAME = "timegate-backup.bin"
private const val ANY_TYPE = "application/octet-stream"

/** Notifications about usage, and how long history is kept. */
@Composable
internal fun HistorySection(viewModel: SettingsViewModel, onReport: () -> Unit) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    SwitchRow(stringResource(R.string.ongoing_notification), settings.ongoingNotification) { on ->
        viewModel.change { it.copy(ongoingNotification = on) }
    }
    SwitchRow(stringResource(R.string.weekly_report), settings.weeklyReport) { on ->
        viewModel.change { it.copy(weeklyReport = on) }
    }
    OutlinedButton(onClick = onReport) { Text(stringResource(R.string.report_title)) }
    Text(stringResource(R.string.keep_history))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RETENTION_CHOICES.forEach { days ->
            OutlinedButton(
                onClick = { viewModel.change { it.copy(retentionDays = days) } },
                enabled = settings.retentionDays != days
            ) { Text(pluralStringResource(R.plurals.days, days, days)) }
        }
    }
}

/** Encrypted backup to a file the user picks. Restoring is off in strict mode: it could loosen rules. */
// shortcut: deprecated PasswordVisualTransformation, move to SecureTextField when the state-based API is stable.
@Suppress("DEPRECATION")
@Composable
internal fun BackupSection(viewModel: SettingsViewModel, strict: Boolean) {
    var passphrase by remember { mutableStateOf("") }
    val result by viewModel.result.collectAsStateWithLifecycle()
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ANY_TYPE)) { uri ->
        if (uri != null) viewModel.export(uri, passphrase)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restore(uri, passphrase)
    }
    Text(stringResource(R.string.backup_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.backup_body))
    OutlinedTextField(
        value = passphrase,
        onValueChange = { passphrase = it },
        label = { Text(stringResource(R.string.passphrase_label)) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation()
    )
    val ready = isValidPassphrase(passphrase)
    OutlinedButton(onClick = { save.launch(FILE_NAME) }, enabled = ready) {
        Text(stringResource(R.string.action_export))
    }
    OutlinedButton(onClick = { open.launch(arrayOf(ANY_TYPE)) }, enabled = ready && !strict) {
        Text(stringResource(R.string.action_restore))
    }
    result?.let {
        val message = when (it) {
            BackupResult.SAVED -> R.string.backup_saved
            BackupResult.RESTORED -> R.string.backup_restored
            BackupResult.FAILED -> R.string.backup_failed
        }
        Text(stringResource(message))
    }
}
