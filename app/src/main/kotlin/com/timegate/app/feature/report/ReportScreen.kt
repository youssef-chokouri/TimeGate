package com.timegate.app.feature.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.BarChart
import com.timegate.app.feature.common.dayLetter
import com.timegate.app.feature.common.dayName
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.shortDateText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.StatTile
import com.timegate.app.feature.common.ui.StatusPill
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.report.AppTime
import com.timegate.engine.report.bestDay
import java.time.DayOfWeek
import kotlin.math.abs

@Composable
fun ReportScreen(viewModel: ReportViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val data = state
    val days = data?.report?.days.orEmpty()
    val range = days.takeIf { it.isNotEmpty() }?.let {
        stringResource(R.string.gate_times, shortDateText(it.first().date), shortDateText(it.last().date))
    }
    TgPage(stringResource(R.string.report_title), range, onBack) {
        if (data == null) {
            item { Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) { CircularProgressIndicator() } }
            return@TgPage
        }
        val report = data.report
        val best = bestDay(days)
        item {
            TgCard {
                Text(
                    durationText(report.total.toMinutes()),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Change(report.total.toMinutes(), report.previousTotal.toMinutes())
                BarChart(
                    days.map { it.time },
                    days.map { dayLetter(it.date.dayOfWeek) },
                    stringResource(R.string.report_title),
                    highlight = best?.let(days::indexOf) ?: days.lastIndex
                )
            }
        }
        item { Tiles(data.blocks, best?.date?.dayOfWeek) }
        if (report.topApps.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.top_apps)) }
            item { TopApps(report.topApps, data.labels) }
        }
    }
}

@Composable
private fun Tiles(blocks: Int, best: DayOfWeek?) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(
            stringResource(R.string.tile_blocked),
            pluralStringResource(R.plurals.blocked_count, blocks, blocks),
            Modifier.weight(1f),
            if (blocks > 0) Tone.CLOSED else Tone.NEUTRAL
        )
        StatTile(
            stringResource(R.string.tile_best_day),
            best?.let(::dayName)
                ?: stringResource(R.string.no_value),
            Modifier.weight(1f),
            if (best != null) Tone.OPEN else Tone.NEUTRAL
        )
    }
}

@Composable
private fun TopApps(apps: List<AppTime>, labels: Map<String, String>) {
    GroupCard {
        apps.forEachIndexed { index, app ->
            if (index > 0) RowDivider()
            ListRow(
                title = labels[app.packageName] ?: app.packageName,
                leading = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${index + 1}", color = Tg.colors.muted, fontWeight = FontWeight.SemiBold)
                        AppIcon(app.packageName, 36.dp)
                    }
                },
                trailing = { Text(durationText(app.time.toMinutes()), color = Tg.colors.muted) }
            )
        }
    }
}

/** A green "less" or red "more" pill against the week before; nothing when there is no week before. */
@Composable
private fun Change(total: Long, previous: Long) {
    if (previous <= 0) return
    val less = total <= previous
    StatusPill(
        stringResource(if (less) R.string.report_less else R.string.report_more, durationText(abs(total - previous))),
        if (less) Tone.OPEN else Tone.CLOSED
    )
}
