package com.timegate.app.feature.bedtime

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class BedtimeViewModel @Inject constructor(
    private val settings: SettingsStore,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    val state: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** Saves, then applies Do Not Disturb and grayscale at once and moves the alarm. */
    fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch {
            settings.update(edit)
            OpeningAlarm.schedule(context)
        }
    }
}
