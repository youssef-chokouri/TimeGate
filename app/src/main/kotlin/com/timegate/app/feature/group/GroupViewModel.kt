package com.timegate.app.feature.group

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.decision.isLoosening
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class GroupViewModel @Inject constructor(
    private val settings: SettingsStore,
    catalog: AppCatalog,
    private val clock: Clock,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    val state: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** Package name and label, by label. */
    val apps: List<Pair<String, String>> = catalog.apps().toList().sortedBy { it.second.lowercase() }

    /** In strict mode a change that loosens something is not possible. */
    fun allowed(old: Settings, new: Settings): Boolean = !old.strictAt(clock.instant()) ||
        !isLoosening(old.group(), new.group()) &&
        new.pauseApps.containsAll(old.pauseApps) &&
        // Off loosens the feed, on loosens a used-up limit: neither is allowed.
        new.instaMessagesOnly == old.instaMessagesOnly

    fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch {
            settings.update { old -> edit(old).takeIf { allowed(old, it) } ?: old }
            OpeningAlarm.schedule(context)
        }
    }
}
