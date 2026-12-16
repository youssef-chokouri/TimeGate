package com.timegate.app.feature.group

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SwitchListRow
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.common.ui.cardSlice
import com.timegate.app.ui.theme.Tg
import com.timegate.data.AppGroup
import com.timegate.data.Settings

/** The named groups (each opens its own page) and which apps make you wait before they open. */
@Composable
fun GroupScreen(viewModel: GroupViewModel, onBack: () -> Unit, onGroup: (Int?) -> Unit) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val apps = viewModel.apps
    TgPage(stringResource(R.string.group_title), stringResource(R.string.group_help), onBack, spacing = 0.dp) {
        item { SectionLabel(stringResource(R.string.groups_section)) }
        item { Groups(settings.groups, overview, onGroup) }
        item { SectionLabel(stringResource(R.string.pause_section)) }
        itemsIndexed(apps, key = { _, app -> app.first }) { index, (packageName, label) ->
            Column(Modifier.cardSlice(index, apps.size)) {
                if (index > 0) RowDivider()
                PauseRow(viewModel, settings, packageName, label)
            }
        }
    }
}

@Composable
private fun Groups(groups: List<AppGroup>, overview: Overview?, onGroup: (Int?) -> Unit) {
    GroupCard {
        groups.forEachIndexed { index, group ->
            ListRow(
                groupName(group, index),
                groupLine(group, overview),
                leading = { IconBadge(R.drawable.ic_group, Tone.PRIMARY) },
                trailing = { Chevron() },
                onClick = { onGroup(index) }
            )
            RowDivider()
        }
        ListRow(
            stringResource(R.string.group_new),
            leading = { IconBadge(R.drawable.ic_add, Tone.NEUTRAL) },
            onClick = { onGroup(null) }
        )
    }
}

/** The name, or "Group 2" for a group saved without one. */
@Composable
internal fun groupName(group: AppGroup, index: Int): String =
    group.name.ifBlank { stringResource(R.string.group_unnamed, index + 1) }

/** "3 apps · 1 h 20 min of 2 h", or "3 apps · 40 min today" without a limit. */
@Composable
private fun groupLine(group: AppGroup, overview: Overview?): String {
    val count = pluralStringResource(R.plurals.group_apps, group.apps.size, group.apps.size)
    val used = overview?.countedToday(group.apps) ?: return count
    val time = group.limit?.let {
        stringResource(R.string.group_used_of, durationText(used.toMinutes()), durationText(it.toMinutes()))
    } ?: stringResource(R.string.group_used_today, durationText(used.toMinutes()))
    return "$count · $time"
}

@Composable
internal fun Chevron() {
    Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Tg.colors.muted)
}

@Composable
private fun PauseRow(viewModel: GroupViewModel, settings: Settings, packageName: String, label: String) {
    val paused = packageName in settings.pauseApps
    val edit = { old: Settings ->
        old.copy(
            pauseApps = if (paused) {
                old.pauseApps - packageName
            } else {
                old.pauseApps +
                    packageName
            }
        )
    }
    SwitchListRow(
        label,
        paused,
        leading = { AppIcon(packageName, 36.dp) },
        enabled = viewModel.allowed(settings, edit(settings))
    ) { viewModel.change(edit) }
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tg.colors.muted)
}
