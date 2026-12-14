package com.timegate.app.feature.onboarding

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.data.SettingsStore
import com.timegate.engine.setup.Oem
import com.timegate.engine.setup.SetupItem
import com.timegate.engine.setup.SetupLevel
import com.timegate.engine.setup.oemOf
import com.timegate.engine.setup.setupChecklist
import com.timegate.engine.setup.setupLevel
import com.timegate.platform.device.PermissionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SetupUiState(val items: List<SetupItem> = emptyList(), val level: SetupLevel = SetupLevel.NONE)

@HiltViewModel
class SetupViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsStore
) : ViewModel() {
    val oem: Oem = oemOf(Build.MANUFACTURER)

    private val mutableState = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = mutableState.asStateFlow()

    /** Call every time the screen comes back: the user grants things in system settings. */
    fun refresh() {
        val granted = PermissionStatus.granted(context)
        mutableState.value = SetupUiState(setupChecklist(Build.VERSION.SDK_INT, oem, granted), setupLevel(granted))
    }

    fun finish(onSaved: () -> Unit) {
        viewModelScope.launch {
            settings.setOnboardingDone()
            onSaved()
        }
    }
}
