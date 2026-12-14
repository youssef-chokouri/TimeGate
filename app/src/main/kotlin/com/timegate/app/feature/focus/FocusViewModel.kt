package com.timegate.app.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.data.FocusRepository
import com.timegate.data.FocusSchedule
import com.timegate.data.SettingsStore
import com.timegate.engine.mode.Window
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FocusUiState(
    val focusOn: Boolean = false,
    val breakUntil: Instant? = null,
    val schedules: List<FocusSchedule> = emptyList(),
    val selected: Set<String> = emptySet(),
    /** Package name to label, sorted by label. */
    val apps: List<Pair<String, String>> = emptyList()
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focus: FocusRepository,
    private val settings: SettingsStore,
    private val clock: Clock,
    catalog: AppCatalog
) : ViewModel() {
    private val apps = catalog.apps().toList().sortedBy { it.second.lowercase() }

    val state: StateFlow<FocusUiState> =
        combine(settings.settings, focus.schedules(), focus.apps()) { current, schedules, selected ->
            val breakUntil = current.breakUntil?.takeIf { it > clock.instant() }
            FocusUiState(current.focusOn, breakUntil, schedules, selected, apps)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusUiState())

    fun setOn(on: Boolean) = write { settings.update { it.copy(focusOn = on, breakUntil = null) } }

    fun takeBreak(minutes: Long) = write {
        val until = clock.instant() + Duration.ofMinutes(minutes)
        settings.update { it.copy(breakUntil = until) }
    }

    fun add(window: Window) = write { focus.add(window) }

    fun delete(id: Long) = write { focus.delete(id) }

    fun toggle(packageName: String) = write {
        val selected = state.value.selected
        focus.setApps(if (packageName in selected) selected - packageName else selected + packageName)
    }

    private fun write(change: suspend () -> Unit) {
        viewModelScope.launch { change() }
    }
}
