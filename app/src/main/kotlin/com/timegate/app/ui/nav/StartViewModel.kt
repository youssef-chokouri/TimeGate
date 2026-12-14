package com.timegate.app.ui.nav

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.data.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class StartViewModel @Inject constructor(settings: SettingsStore) : ViewModel() {
    /** Null until read from disk. */
    val onboardingDone: StateFlow<Boolean?> =
        settings.onboardingDone.stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
