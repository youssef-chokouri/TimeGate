package com.timegate.app.feature.apps

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.OverviewViewModel
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.EmptyState
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.Loading
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.StatusPill
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.feature.common.ui.cardSlice
import com.timegate.app.feature.dashboard.statusText
import com.timegate.app.feature.dashboard.statusTone
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.decision.Decision
import com.timegate.engine.stats.isNearLimit
import java.time.Duration

private const val ALL = 0
private const val LIMITED = 1
private const val BLOCKED = 2
private val GAP = 8.dp

@Composable
fun AppsScreen(viewModel: OverviewViewModel, onApp: (String) -> Unit, onGroup: () -> Unit) {
    val overview by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(ALL) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val data = overview
    val subtitle = data?.rules?.size?.let { pluralStringResource(R.plurals.apps_with_rules, it, it) }
    TgPage(stringResource(R.string.nav_apps), subtitle, spacing = 0.dp) {
        item { Search(query) { query = it } }
        item { Filters(filter) { filter = it } }
        item {
            GroupEntry(onGroup)
            Spacer(Modifier.height(GAP))
        }
        if (data == null) {
            item { Loading() }
            return@TgPage
        }
        val apps = shown(data, query, filter)
        if (apps.isEmpty()) {
            item {
                EmptyState(
                    R.drawable.ic_search,
                    stringResource(R.string.apps_empty_title),
                    stringResource(if (filter == BLOCKED) R.string.apps_empty_blocked else R.string.apps_empty_body)
                )
            }
        }
        itemsIndexed(apps, key = { _, packageName -> packageName }) { index, packageName ->
            Column(Modifier.cardSlice(index, apps.size)) {
                if (index > 0) RowDivider()
                AppRow(data, packageName) { onApp(packageName) }
            }
        }
    }
}

private fun shown(data: Overview, query: String, filter: Int): List<String> {
    val today = data.days.last()
    return (data.labels.keys + data.rules.keys)
        .filter { data.label(it).contains(query, ignoreCase = true) }
        .filter { packageName ->
            when (filter) {
                LIMITED -> data.rules[packageName] != null || data.group?.apps?.contains(packageName) == true
                BLOCKED -> data.decision(packageName) is Decision.Block
                else -> true
            }
        }
        .sortedWith(
            compareByDescending<String> { today.app(it)?.usage?.total ?: Duration.ZERO }
                .thenBy { data.label(it).lowercase() }
        )
}

@Composable
private fun Search(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Tg.colors.card,
            unfocusedContainerColor = Tg.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            unfocusedLeadingIconColor = Tg.colors.muted,
            focusedLeadingIconColor = Tg.colors.muted
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Filters(filter: Int, onChange: (Int) -> Unit) {
    val labels = listOf(R.string.filter_all, R.string.filter_limited, R.string.filter_blocked)
    Row(Modifier.padding(vertical = GAP), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = filter == index,
                onClick = { onChange(index) },
                label = { Text(stringResource(label)) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Tg.colors.card,
                    labelColor = Tg.colors.muted,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

@Composable
private fun GroupEntry(onGroup: () -> Unit) {
    TgCard(onClick = onGroup, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(R.drawable.ic_group, Tone.PRIMARY)
            Text(
                stringResource(R.string.group_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = Tg.colors.muted)
        }
    }
}

@Composable
private fun AppRow(data: Overview, packageName: String, onClick: () -> Unit) {
    val usage = data.days.last().app(packageName)?.usage
    val minutes = usage?.total?.toMinutes() ?: 0
    // The red pill already says "Blocked".
    val status = statusText(data, packageName).takeIf { statusTone(data, packageName) != Tone.CLOSED }.orEmpty()
    val subtitle = if (status.isEmpty()) durationText(minutes) else "${durationText(minutes)} · $status"
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName)
        Column(Modifier.weight(1f)) {
            Text(
                data.label(packageName),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Tg.colors.muted, maxLines = 2)
        }
        Pill(data, packageName, usage?.counted)
    }
}

/** Green "Free now" in an Open Gate, red "Blocked", teal time left under a limit (orange when close), else nothing. */
@Composable
private fun Pill(data: Overview, packageName: String, counted: Duration?) {
    val limit = data.rules[packageName]?.rule?.dailyLimit
    when (statusTone(data, packageName)) {
        Tone.OPEN -> StatusPill(stringResource(R.string.pill_free), Tone.OPEN)
        Tone.CLOSED -> StatusPill(stringResource(R.string.pill_blocked), Tone.CLOSED)
        Tone.PRIMARY -> if (limit != null) {
            val left = (limit - (counted ?: Duration.ZERO)).coerceAtLeast(Duration.ZERO)
            val near = isNearLimit(counted ?: Duration.ZERO, limit)
            StatusPill(
                stringResource(R.string.pill_left, durationText(left.toMinutes())),
                if (near) Tone.WARN else Tone.PRIMARY
            )
        }
        else -> Unit
    }
}
