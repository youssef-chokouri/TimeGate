package com.timegate.app.feature.group

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.UsageLoader
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.decision.isLoosening
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class GroupViewModel @Inject constructor(
    private val settings: SettingsStore,
    catalog: AppCatalog,
    private val clock: Clock,
    private val loader: UsageLoader,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    val state: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    /** Package name and label, by label. */
    val apps: List<Pair<String, String>> = catalog.apps().toList().sortedBy { it.second.lowercase() }

    private val usage = MutableStateFlow<Overview?>(null)

    /** Today's use, for the time shown next to each group. Null until [refresh] loaded it. */
    val overview: StateFlow<Overview?> = usage.asStateFlow()

    fun refresh() {
        viewModelScope.launch { usage.value = loader.load() }
    }

    /** In strict mode a change that loosens something is not possible. */
    fun allowed(old: Settings, new: Settings): Boolean = !old.strictAt(clock.instant()) ||
        !isLoosening(old.groupLimits(), new.groupLimits()) &&
        new.pauseApps.containsAll(old.pauseApps) &&
        // On keeps chats usable after a limit: the owner allows that in strict mode. Off would open the feed.
        (new.instaMessagesOnly || !old.instaMessagesOnly)
    // YouTube's "count only Shorts" may change either way: the owner allows it in strict mode.

    fun change(edit: (Settings) -> Settings) {
        viewModelScope.launch {
            settings.update { old -> edit(old).takeIf { allowed(old, it) } ?: old }
            OpeningAlarm.schedule(context)
        }
    }
}

/** Today's time of [apps] that counts toward limits (Open Gate time is free). */
fun Overview.countedToday(apps: Set<String>): Duration =
    apps.fold(Duration.ZERO) { sum, app -> sum + (days.last().app(app)?.usage?.counted ?: Duration.ZERO) }
