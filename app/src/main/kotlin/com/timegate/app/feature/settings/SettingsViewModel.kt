package com.timegate.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.data.BackupRepository
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.security.decrypt
import com.timegate.engine.security.encrypt
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BackupResult { SAVED, RESTORED, FAILED }

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsStore,
    private val backup: BackupRepository,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    val state: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val mutableResult = MutableStateFlow<BackupResult?>(null)
    val result: StateFlow<BackupResult?> = mutableResult.asStateFlow()

    /** Saves, then updates the widget and ongoing notification at once. */
    fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch {
            settings.update(edit)
            OpeningAlarm.schedule(context)
        }
    }

    fun export(target: Uri, passphrase: String) = transfer(BackupResult.SAVED) {
        val text = backup.export()
        val data = withContext(Dispatchers.Default) { encrypt(text, passphrase) }
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openOutputStream(target, "wt") ?: throw IOException()
            stream.use { it.write(data) }
        }
        true
    }

    fun restore(source: Uri, passphrase: String) = transfer(BackupResult.RESTORED) {
        val data = withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(source) ?: throw IOException()
            stream.use { it.readBytes() }
        }
        val text = withContext(Dispatchers.Default) { decrypt(data, passphrase) }
        val restored = text != null && backup.import(text)
        if (restored) OpeningAlarm.schedule(context)
        restored
    }

    private fun transfer(success: BackupResult, work: suspend () -> Boolean) {
        mutableResult.value = null
        viewModelScope.launch {
            mutableResult.value = try {
                if (work()) success else BackupResult.FAILED
            } catch (ignored: IOException) {
                BackupResult.FAILED
            }
        }
    }
}
