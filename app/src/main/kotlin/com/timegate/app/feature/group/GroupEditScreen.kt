package com.timegate.app.feature.group

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.timegate.app.R
import com.timegate.app.feature.apps.Search
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.BigStepper
import com.timegate.app.feature.common.ui.ConfirmDialog
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.Loading
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.cardSlice
import com.timegate.app.ui.theme.Tg
import com.timegate.data.AppGroup
import com.timegate.data.Settings
import java.time.Duration

private val STEP = Duration.ofMinutes(15)

/** One group: its name, its shared daily limit, today's time and which apps are in it. */
@Composable
fun GroupEditScreen(viewModel: GroupEditViewModel, onBack: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val settings by viewModel.saved.collectAsStateWithLifecycle()
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val group = draft
    val title = when {
        group == null || viewModel.index == null && group.name.isBlank() -> stringResource(R.string.group_new)
        else -> groupName(group, viewModel.index ?: settings.groups.size)
    }
    TgPage(
        title,
        onBack = onBack,
        actions = {
            TextButton(
                onClick = { viewModel.save(onBack) },
                enabled = group != null && viewModel.canSave(settings, group)
            ) { Text(stringResource(R.string.action_save)) }
        }
    ) {
        if (group == null) {
            item { Loading() }
            return@TgPage
        }
        item { NameField(group.name) { name -> viewModel.edit { it.copy(name = name) } } }
        item { Summary(group, overview) { limit -> viewModel.edit { it.copy(limit = limit) } } }
        if (!viewModel.canSave(settings, group) && group.apps.isNotEmpty()) {
            item { Hint(stringResource(R.string.group_strict)) }
        }
        members(viewModel.apps.filter { it.first in group.apps }, overview)
        picker(viewModel, settings, group, query) { query = it }
        if (viewModel.index != null) {
            item {
                TextButton(
                    onClick = { deleting = true },
                    enabled = viewModel.canDelete(settings),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.group_delete), color = Tg.colors.closed) }
            }
        }
    }
    if (deleting) {
        ConfirmDialog(
            title = stringResource(R.string.group_delete_title, title),
            body = stringResource(R.string.group_delete_body),
            confirm = stringResource(R.string.action_delete),
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { deleting = false }
        )
    }
}

private fun LazyListScope.members(members: List<Pair<String, String>>, overview: Overview?) {
    if (members.isEmpty()) return
    item { SectionLabel(stringResource(R.string.group_members, members.size)) }
    itemsIndexed(members, key = { _, app -> "in-" + app.first }) { index, (packageName, label) ->
        Column(Modifier.cardSlice(index, members.size)) {
            if (index > 0) RowDivider()
            ListRow(
                label,
                leading = { AppIcon(packageName, 36.dp) },
                trailing = { Text(todayText(overview, packageName), style = MaterialTheme.typography.titleSmall) }
            )
        }
    }
}

private fun LazyListScope.picker(
    viewModel: GroupEditViewModel,
    settings: Settings,
    group: AppGroup,
    query: String,
    onQuery: (String) -> Unit
) {
    item { SectionLabel(stringResource(R.string.group_choose)) }
    item { Search(query, onQuery) }
    val shown = viewModel.apps.filter { query.isBlank() || it.second.contains(query.trim(), ignoreCase = true) }
    itemsIndexed(shown, key = { _, app -> "all-" + app.first }) { index, (packageName, label) ->
        Column(Modifier.cardSlice(index, shown.size)) {
            if (index > 0) RowDivider()
            PickRow(viewModel, settings, group, packageName, label)
        }
    }
}

@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = { onChange(it.take(MAX_NAME)) },
        label = { Text(stringResource(R.string.group_name)) },
        placeholder = { Text(stringResource(R.string.group_name_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Today's counted time of the group, and the shared limit with its stepper. */
@Composable
private fun Summary(group: AppGroup, overview: Overview?, onLimit: (Duration?) -> Unit) {
    val limit = group.limit ?: Duration.ZERO
    TgCard {
        Text(stringResource(R.string.group_today), style = MaterialTheme.typography.bodyMedium, color = Tg.colors.muted)
        val used = overview?.countedToday(group.apps)
        Text(
            used?.let { durationText(it.toMinutes()) } ?: "–",
            style = MaterialTheme.typography.displaySmall
        )
        Text(
            group.limit?.let { stringResource(R.string.group_of_limit, durationText(it.toMinutes())) }
                ?: stringResource(R.string.group_no_limit),
            style = MaterialTheme.typography.bodySmall,
            color = Tg.colors.muted
        )
        RowDivider()
        Text(
            stringResource(R.string.group_shared_title),
            color = Tg.colors.muted,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        val text = if (limit.isZero) stringResource(R.string.tile_no_limit) else durationText(limit.toMinutes())
        val lower = limit.minus(STEP)
        BigStepper(
            text,
            onMinus = { onLimit(lower.takeIf { it > Duration.ZERO }) }.takeIf { !lower.isNegative },
            onPlus = { onLimit(limit.plus(STEP)) }
        )
    }
}

@Composable
private fun PickRow(
    viewModel: GroupEditViewModel,
    settings: Settings,
    group: AppGroup,
    packageName: String,
    label: String
) {
    val picked = packageName in group.apps
    val other = viewModel.otherGroup(settings, packageName)
    val toggle = { viewModel.edit { it.copy(apps = if (picked) it.apps - packageName else it.apps + packageName) } }
    ListRow(
        label,
        other?.let { (index, inGroup) -> stringResource(R.string.group_in_other, groupName(inGroup, index)) },
        leading = { AppIcon(packageName, 36.dp) },
        trailing = { Checkbox(checked = picked, onCheckedChange = { toggle() }) },
        onClick = toggle
    )
}

@Composable
private fun todayText(overview: Overview?, packageName: String): String =
    overview?.days?.last()?.app(packageName)?.usage?.counted?.let { durationText(it.toMinutes()) } ?: "–"

private const val MAX_NAME = 40
