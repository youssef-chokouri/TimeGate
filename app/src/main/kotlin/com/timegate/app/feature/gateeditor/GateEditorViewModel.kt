package com.timegate.app.feature.gateeditor

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.app.feature.common.PACKAGE_ARG
import com.timegate.data.RuleRepository
import com.timegate.data.SettingsStore
import com.timegate.engine.model.AppRule
import com.timegate.engine.model.Gate
import com.timegate.engine.model.GateType
import com.timegate.engine.validate.GateIssue
import com.timegate.engine.validate.validate
import com.timegate.platform.schedule.OpeningAlarm
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val EVENING_START = 19 * 60
private const val EVENING_END = 20 * 60
private const val NIGHT_START = 22 * 60
private const val NIGHT_END = 7 * 60

/** [done] is set after saving; [appliesAt] then tells when a delayed change takes effect. */
data class GateEditorUiState(
    val label: String = "",
    val rule: AppRule? = null,
    val existing: Boolean = false,
    val issues: List<GateIssue> = emptyList(),
    val done: Boolean = false,
    val appliesAt: Instant? = null
) {
    val canSave: Boolean get() = rule != null && issues.none { it.isError }
}

@HiltViewModel
class GateEditorViewModel @Inject constructor(
    private val rules: RuleRepository,
    private val settings: SettingsStore,
    private val catalog: AppCatalog,
    private val clock: Clock,
    @param:ApplicationContext private val context: Context,
    handle: SavedStateHandle
) : ViewModel() {
    private val packageName: String = checkNotNull(handle[PACKAGE_ARG])
    private val mutableState = MutableStateFlow(GateEditorUiState())
    val state: StateFlow<GateEditorUiState> = mutableState.asStateFlow()

    /** The day the dial shows first. */
    val today: DayOfWeek = LocalDate.now(clock.withZone(ZoneId.systemDefault())).dayOfWeek

    init {
        viewModelScope.launch {
            val stored = rules.rule(packageName)
            val rule = stored?.rule ?: AppRule(packageName)
            mutableState.value = GateEditorUiState(
                label = catalog.apps()[packageName] ?: stored?.label ?: packageName,
                rule = rule,
                existing = stored != null,
                issues = validate(rule)
            )
        }
    }

    fun change(edit: (AppRule) -> AppRule) {
        mutableState.update { state ->
            val rule = state.rule?.let(edit) ?: return@update state
            state.copy(rule = rule, issues = validate(rule))
        }
    }

    /** A new gate starts with a common example, so it only needs adjusting. */
    fun addGate(type: GateType) = change { rule ->
        val id = (rule.gates.maxOfOrNull { it.id } ?: 0) + 1
        val gate = if (type == GateType.OPEN) {
            Gate(id, type, EVENING_START, EVENING_END)
        } else {
            Gate(id, type, NIGHT_START, NIGHT_END)
        }
        rule.copy(gates = rule.gates + gate)
    }

    fun save() = commit { strict ->
        val rule = state.value.rule ?: return@commit null
        rules.save(state.value.label, rule, strict, clock.instant(), ZoneId.systemDefault())
    }

    fun remove() = commit { strict ->
        rules.remove(packageName, strict, clock.instant(), ZoneId.systemDefault())
    }

    private fun commit(write: suspend (strict: Boolean) -> Instant?) {
        viewModelScope.launch {
            val appliesAt = write(settings.settings.first().strictAt(clock.instant()))
            OpeningAlarm.schedule(context)
            mutableState.update { it.copy(done = true, appliesAt = appliesAt) }
        }
    }
}
