package com.timegate.app.feature.group

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.UsageLoader
import com.timegate.data.AppGroup
import com.timegate.data.Settings
import com.timegate.data.SettingsStore
import com.timegate.engine.decision.isLoosening
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val GROUP_ARG = "group"

/** "new" in the route opens an empty group. */
const val NEW_GROUP = "new"

/** One group being edited. Nothing is stored until [save]. */
@HiltViewModel
class GroupEditViewModel @Inject constructor(
    private val settings: SettingsStore,
    catalog: AppCatalog,
    private val loader: UsageLoader,
    private val clock: Clock,
    @param:ApplicationContext private val context: Context,
    handle: SavedStateHandle
) : ViewModel() {
    /** Position in the list; null for a new group. */
    val index: Int? = handle.get<String>(GROUP_ARG)?.toIntOrNull()

    /** Package name and label, by label. */
    val apps: List<Pair<String, String>> = catalog.apps().toList().sortedBy { it.second.lowercase() }

    val saved: StateFlow<Settings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val editing = MutableStateFlow<AppGroup?>(null)

    /** The group as edited so far; null while loading. */
    val draft: StateFlow<AppGroup?> = editing.asStateFlow()

    private val usage = MutableStateFlow<Overview?>(null)
    val overview: StateFlow<Overview?> = usage.asStateFlow()

    init {
        viewModelScope.launch {
            val stored = settings.settings.first()
            editing.value = index?.let { stored.groups.getOrNull(it) } ?: AppGroup("", emptySet())
            usage.value = loader.load()
        }
    }

    fun edit(change: (AppGroup) -> AppGroup) = editing.update { it?.let(change) }

    /** Needs at least one app; in strict mode it must not make any group looser. */
    fun canSave(old: Settings, group: AppGroup): Boolean =
        group.apps.isNotEmpty() && allowed(old, withGroup(old, group))

    fun canDelete(old: Settings): Boolean = index != null && allowed(old, withoutGroup(old))

    fun save(onDone: () -> Unit) = store(onDone) { old -> editing.value?.let { withGroup(old, it) } }

    fun delete(onDone: () -> Unit) = store(onDone) { old -> withoutGroup(old) }

    /** The group of another app's group the picker shows next to an app, or null. */
    fun otherGroup(old: Settings, packageName: String): Pair<Int, AppGroup>? =
        old.groups.withIndex().firstOrNull { (i, group) -> i != index && packageName in group.apps }
            ?.let { it.index to it.value }

    private fun store(onDone: () -> Unit, change: (Settings) -> Settings?) {
        viewModelScope.launch {
            settings.update { old -> change(old)?.takeIf { allowed(old, it) } ?: old }
            OpeningAlarm.schedule(context)
            onDone()
        }
    }

    private fun allowed(old: Settings, new: Settings): Boolean =
        !old.strictAt(clock.instant()) || !isLoosening(old.groupLimits(), new.groupLimits())

    // One group per app: an app picked here leaves any other group.
    private fun withGroup(old: Settings, group: AppGroup): Settings {
        val others = old.groups.mapIndexed { i, other ->
            if (i ==
                index
            ) {
                group
            } else {
                other.copy(apps = other.apps - group.apps)
            }
        }
        return old.copy(groups = if (index == null) others + group else others)
    }

    private fun withoutGroup(old: Settings): Settings =
        old.copy(groups = old.groups.filterIndexed { i, _ -> i != index })
}
