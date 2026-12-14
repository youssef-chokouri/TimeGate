package com.timegate.app.feature.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.BigStepper
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.cardSlice
import com.timegate.app.ui.theme.Tg
import com.timegate.data.Settings
import java.time.Duration

private val STEP = Duration.ofMinutes(15)

/** One daily limit shared by the chosen apps, and which apps make you wait before they open. */
@Composable
fun GroupScreen(viewModel: GroupViewModel, onBack: () -> Unit) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val apps = viewModel.apps
    TgPage(stringResource(R.string.group_title), stringResource(R.string.group_help), onBack, spacing = 0.dp) {
        item {
            Limit(viewModel, settings)
            Spacer(Modifier.height(8.dp))
            SectionLabel(stringResource(R.string.nav_apps))
        }
        itemsIndexed(apps, key = { _, app -> app.first }) { index, (packageName, label) ->
            Column(Modifier.cardSlice(index, apps.size)) {
                if (index > 0) RowDivider()
                AppRow(viewModel, settings, packageName, label)
            }
        }
    }
}

@Composable
private fun Limit(viewModel: GroupViewModel, settings: Settings) {
    val limit = settings.groupLimit ?: Duration.ZERO
    fun step(value: Duration): (() -> Unit)? {
        val edit = { old: Settings -> old.copy(groupLimit = value.takeIf { it > Duration.ZERO }) }
        return if (!value.isNegative && viewModel.allowed(settings, edit(settings))) {
            { viewModel.change(edit) }
        } else {
            null
        }
    }
    TgCard(Modifier.padding(top = 8.dp)) {
        Text(
            stringResource(R.string.group_shared_title),
            color = Tg.colors.muted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        val text = if (limit.isZero) stringResource(R.string.tile_no_limit) else durationText(limit.toMinutes())
        BigStepper(text, step(limit.minus(STEP)), step(limit.plus(STEP)))
        val count = settings.groupApps.size
        if (count > 0) {
            Text(
                pluralStringResource(R.plurals.group_share, count, count),
                color = Tg.colors.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun AppRow(viewModel: GroupViewModel, settings: Settings, packageName: String, label: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName, 36.dp)
        Text(label, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyLarge)
        Chip(viewModel, settings, R.string.chip_group, packageName in settings.groupApps) {
            it.copy(groupApps = it.groupApps.toggle(packageName))
        }
        Chip(viewModel, settings, R.string.chip_pause, packageName in settings.pauseApps) {
            it.copy(pauseApps = it.pauseApps.toggle(packageName))
        }
    }
}

@Composable
private fun Chip(
    viewModel: GroupViewModel,
    settings: Settings,
    label: Int,
    selected: Boolean,
    edit: (Settings) -> Settings
) {
    FilterChip(
        selected = selected,
        onClick = { viewModel.change(edit) },
        label = { Text(stringResource(label)) },
        enabled = viewModel.allowed(settings, edit(settings)),
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    )
}

private fun Set<String>.toggle(value: String): Set<String> = if (value in this) this - value else this + value
