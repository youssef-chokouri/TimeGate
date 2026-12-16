package com.timegate.app.feature.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timegate.app.feature.common.AppCatalog
import com.timegate.data.StatsRepository
import com.timegate.engine.report.WeekReport
import com.timegate.engine.report.weekReport
import com.timegate.engine.time.quotaDate
import com.timegate.engine.time.quotaDay
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DAYS = 7L

/** [blocks] counts block screens in the last 7 days: the times a limit or gate held. */
data class ReportUiState(val report: WeekReport, val blocks: Int, val labels: Map<String, String>)

@HiltViewModel
class ReportViewModel @Inject constructor(
    private val stats: StatsRepository,
    private val catalog: AppCatalog,
    private val clock: Clock
) : ViewModel() {
    private val mutableState = MutableStateFlow<ReportUiState?>(null)
    val state: StateFlow<ReportUiState?> = mutableState.asStateFlow()

    init {
        viewModelScope.launch { mutableState.value = withContext(Dispatchers.Default) { load() } }
    }

    private suspend fun load(): ReportUiState {
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val today = quotaDate(now, zone)
        val weekStart = quotaDay(today.minusDays(DAYS), zone).start
        val sessions = stats.stats(quotaDay(today.minusDays(DAYS * 2), zone).start, now).sessions
        val blocks = stats.stats(weekStart, quotaDay(today, zone).start).blocks
        return ReportUiState(weekReport(today, sessions, zone, now), blocks, catalog.apps())
    }
}
