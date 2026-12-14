package com.timegate.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SegmentedChoice
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.report.RETENTION_CHOICES

/** Usage notifications, the weekly report, how long history is kept, and the backup. */
@Composable
internal fun ReportsAndData(viewModel: SettingsViewModel, onReport: () -> Unit, onBackup: () -> Unit) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val chevron = @Composable { Icon(painterResource(R.drawable.ic_chevron), null, tint = Tg.colors.muted) }
    GroupCard {
        SwitchListRow(
            title = stringResource(R.string.ongoing_notification),
            checked = settings.ongoingNotification,
            leading = { IconBadge(R.drawable.ic_bell, Tone.NEUTRAL) }
        ) { on -> viewModel.change { it.copy(ongoingNotification = on) } }
        RowDivider()
        SwitchListRow(
            title = stringResource(R.string.weekly_report),
            checked = settings.weeklyReport,
            leading = { IconBadge(R.drawable.ic_alarm, Tone.NEUTRAL) }
        ) { on -> viewModel.change { it.copy(weeklyReport = on) } }
        RowDivider()
        ListRow(
            title = stringResource(R.string.report_title),
            leading = { IconBadge(R.drawable.ic_chart, Tone.OPEN) },
            trailing = chevron,
            onClick = onReport
        )
        RowDivider()
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(R.drawable.ic_history, Tone.NEUTRAL)
                Text(stringResource(R.string.keep_history), style = MaterialTheme.typography.bodyLarge)
            }
            SegmentedChoice(
                RETENTION_CHOICES.map { pluralStringResource(R.plurals.days, it, it) },
                RETENTION_CHOICES.indexOf(settings.retentionDays)
            ) { index -> viewModel.change { it.copy(retentionDays = RETENTION_CHOICES[index]) } }
        }
        RowDivider()
        ListRow(
            title = stringResource(R.string.backup_title),
            subtitle = stringResource(R.string.backup_row_body),
            leading = { IconBadge(R.drawable.ic_backup, Tone.WARN) },
            trailing = chevron,
            onClick = onBackup
        )
    }
}
