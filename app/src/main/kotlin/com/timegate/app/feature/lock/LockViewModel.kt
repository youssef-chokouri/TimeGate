package com.timegate.app.feature.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.decision.looseningEffectiveAt
import com.timegate.engine.security.hashPin
import com.timegate.engine.security.verifyPin
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TRIES = 5
private const val PAUSE_MS = 30_000L

data class LockUiState(val settings: Settings, val strict: Boolean)

/** Strict mode and the PIN, for the lock screen and the settings screen. */
@HiltViewModel
class LockViewModel @Inject constructor(private val settings: SettingsStore, private val clock: Clock) :
    ViewModel() {
    /** Null until read, so a locked screen is never shown unlocked for a moment. */
    val state: StateFlow<LockUiState?> = settings.settings
        .map { LockUiState(it, it.strictAt(clock.instant())) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var wrong = 0

    /** After [TRIES] wrong PINs the next answer takes half a minute. */
    fun check(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            if (wrong >= TRIES) delay(PAUSE_MS)
            val stored = state.value?.settings?.pinHash.orEmpty()
            val right = withContext(Dispatchers.Default) { verifyPin(pin, stored) }
            wrong = if (right) 0 else wrong + 1
            onResult(right)
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val hash = withContext(Dispatchers.Default) { hashPin(pin) }
            settings.update { it.copy(pinHash = hash) }
        }
    }

    /** Switching strict mode off takes effect at 07:00 the next day, like any loosening. */
    fun setStrict(on: Boolean) {
        viewModelScope.launch {
            val offAt = looseningEffectiveAt(clock.instant(), ZoneId.systemDefault())
            settings.update {
                if (on) {
                    // Days stay in this zone while the zone is set by hand.
                    it.copy(strictOn = true, strictOffAt = null, homeZone = ZoneId.systemDefault().id)
                } else {
                    it.copy(strictOffAt = offAt)
                }
            }
        }
    }

    fun setDeviceUnlock(on: Boolean) {
        viewModelScope.launch { settings.update { it.copy(deviceUnlock = on) } }
    }
}
