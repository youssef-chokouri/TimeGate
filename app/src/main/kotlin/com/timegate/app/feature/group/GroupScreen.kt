package com.timegate.app.feature.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.durationText
import com.timegate.data.Settings
import java.time.Duration

private val STEP = Duration.ofMinutes(15)

/** One daily limit shared by the chosen apps, and which apps make you wait before they open. */
@Composable
fun GroupScreen(viewModel: GroupViewModel) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.group_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.group_help))
        Limit(viewModel, settings)
        LazyColumn {
            items(viewModel.apps, key = { it.first }) { (packageName, label) ->
                AppRow(viewModel, settings, packageName, label)
            }
        }
    }
}

@Composable
private fun Limit(viewModel: GroupViewModel, settings: Settings) {
    val limit = settings.groupLimit ?: Duration.ZERO
    val text = if (limit.isZero) {
        stringResource(R.string.group_no_limit)
    } else {
        stringResource(R.string.group_limit, durationText(limit.toMinutes()))
    }
    Text(text, style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(R.string.group_less to limit.minus(STEP), R.string.group_more to limit.plus(STEP))
            .forEach { (label, value) ->
                val edit = { old: Settings -> old.copy(groupLimit = value.takeIf { it > Duration.ZERO }) }
                OutlinedButton(
                    onClick = { viewModel.change(edit) },
                    enabled = !value.isNegative && viewModel.allowed(settings, edit(settings))
                ) { Text(stringResource(label)) }
            }
    }
}

@Composable
private fun AppRow(viewModel: GroupViewModel, settings: Settings, packageName: String, label: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName)
        Text(label, Modifier.weight(1f))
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
        enabled = viewModel.allowed(settings, edit(settings))
    )
}

private fun Set<String>.toggle(value: String): Set<String> = if (value in this) this - value else this + value
