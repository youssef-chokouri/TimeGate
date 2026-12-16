package com.timegate.app.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.data.FocusRepository
import com.timegate.data.FocusSchedule
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.decision.endsFocusEarly
import com.timegate.engine.mode.Modes
import com.timegate.engine.mode.Window
import com.timegate.engine.mode.scheduledFocusEnd
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Times are stored values; the screen compares them with [FocusViewModel.now] each second. */
data class FocusUiState(
    val focusOn: Boolean = false,
    val focusFrom: Instant? = null,
    val focusUntil: Instant? = null,
    val breakUntil: Instant? = null,
    val bedtime: Window? = null,
    val schedules: List<FocusSchedule> = emptyList(),
    val selected: Set<String> = emptySet(),
    /** Strict mode refuses a break: it would loosen focus. */
    val strict: Boolean = false,
    /** Package name to label, sorted by label. */
    val apps: List<Pair<String, String>> = emptyList()
)

private suspend fun SettingsStore.isStrict(now: Instant): Boolean = settings.first().strictAt(now)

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
            FocusUiState(
                focusOn = current.focusOn,
                focusFrom = current.focusFrom,
                focusUntil = current.focusUntil,
                breakUntil = current.breakUntil,
                bedtime = current.bedtime,
                schedules = schedules,
                selected = selected,
                strict = current.strictAt(clock.instant()),
                apps = apps
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, FocusUiState())

    fun now(): Instant = clock.instant()

    /** End of the focus schedule running at [now], or null. */
    fun scheduledUntil(now: Instant): Instant? =
        scheduledFocusEnd(Modes(focusWindows = state.value.schedules.map { it.window }), now, ZoneId.systemDefault())

    /** On by hand until midnight, or off. Either way a timed focus and a break end. */
    fun setOn(on: Boolean) = write {
        val zone = ZoneId.systemDefault()
        val midnight = clock.instant().atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant()
        change { it.copy(focusOn = on, focusFrom = null, focusUntil = midnight.takeIf { on }, breakUntil = null) }
    }

    fun startFor(minutes: Long) = write {
        val now = clock.instant()
        val until = now + Duration.ofMinutes(minutes)
        change { it.copy(focusOn = true, focusFrom = now, focusUntil = until, breakUntil = null) }
    }

    fun takeBreak(minutes: Long) = write {
        val until = clock.instant() + Duration.ofMinutes(minutes)
        settings.update { it.copy(breakUntil = until) }
    }

    fun add(window: Window) = write { focus.add(window) }

    fun delete(id: Long) = write { if (!settings.isStrict(clock.instant())) focus.delete(id) }

    fun toggle(packageName: String) = write {
        val selected = state.value.selected
        if (packageName !in selected) {
            focus.setApps(selected + packageName)
        } else if (!settings.isStrict(clock.instant())) {
            focus.setApps(selected - packageName)
        }
    }

    /** In strict mode a running focus cannot be ended or shortened. */
    private suspend fun change(edit: (Settings) -> Settings) {
        val now = clock.instant()
        settings.update { old ->
            val new = edit(old)
            val loosens = old.strictAt(now) &&
                endsFocusEarly(old.focusOn, old.focusUntil, new.focusOn, new.focusUntil, now)
            if (loosens) old else new
        }
    }

    private fun write(change: suspend () -> Unit) {
        viewModelScope.launch { change() }
    }
}
