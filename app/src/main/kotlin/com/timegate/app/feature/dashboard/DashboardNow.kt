package com.timegate.app.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.timegate.app.R
import com.timegate.app.feature.common.AppIcon
import com.timegate.app.feature.common.Overview
import com.timegate.app.feature.common.durationText
import com.timegate.app.feature.common.ui.GroupCard
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.ListRow
import com.timegate.app.feature.common.ui.Ring
import com.timegate.app.feature.common.ui.RowDivider
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.StatusPill
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Space
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.decision.BlockReason
import com.timegate.engine.decision.Decision
import com.timegate.engine.mode.bedtimeActive
import com.timegate.engine.stats.isNearLimit
import java.time.Duration

/** Today's total first; next to it the time still left in the daily limits, when there are any. */
@Composable
internal fun Hero(data: Overview) {
    val limit = data.rules.values.mapNotNull { it.rule.dailyLimit }.fold(Duration.ZERO, Duration::plus)
    val counted = data.days.last().totals
        .filter { data.rules[it.packageName]?.rule?.dailyLimit != null }
        .fold(Duration.ZERO) { sum, app -> sum + app.usage.counted }
    TgCard(padding = Space.l + Space.xs) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.screen_time),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tg.colors.muted
                )
                Text(durationText(data.days.last().total.toMinutes()), style = MaterialTheme.typography.displaySmall)
            }
            if (!limit.isZero) {
                Ring(counted.toMillis().toFloat() / limit.toMillis()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val left = (limit - counted).coerceAtLeast(Duration.ZERO)
                        Text(durationText(left.toMinutes()), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.left_today),
                            style = MaterialTheme.typography.bodySmall,
                            color = Tg.colors.muted
                        )
                    }
                }
            }
        }
        Text(
            if (limit.isZero) {
                stringResource(R.string.unlimited_body)
            } else {
                stringResource(R.string.of_limits, durationText(counted.toMinutes()), durationText(limit.toMinutes()))
            },
            style = MaterialTheme.typography.bodySmall,
            color = Tg.colors.muted
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            StatLine(R.drawable.ic_phone, stringResource(R.string.unlocks, data.today.unlocks))
            StatLine(R.drawable.ic_block, stringResource(R.string.blocked_times, data.today.blocks))
        }
        data.streak?.takeIf { it > 0 }?.let {
            StatLine(R.drawable.ic_fire, pluralStringResource(R.plurals.streak_days, it, it), Tg.colors.accent)
        }
    }
}

/** Focus, bedtime and how many apps are blocked at this moment. */
@Composable
internal fun RightNow(data: Overview) {
    val blocked = (data.labels.keys + data.rules.keys).mapNotNull { data.decision(it) as? Decision.Block }
    val focus = blocked.any { it.reason == BlockReason.FOCUS }
    val bedtime = bedtimeActive(data.modes, data.now, data.zone)
    SectionLabel(stringResource(R.string.status_title))
    GroupCard {
        if (bedtime) {
            ListRow(stringResource(R.string.status_bedtime), leading = { IconBadge(R.drawable.ic_moon, Tone.PRIMARY) })
            RowDivider()
        }
        if (focus) {
            ListRow(stringResource(R.string.status_focus), leading = { IconBadge(R.drawable.ic_timer, Tone.PRIMARY) })
            RowDivider()
        }
        if (blocked.isEmpty()) {
            ListRow(stringResource(R.string.status_clear), leading = { IconBadge(R.drawable.ic_check, Tone.OPEN) })
        } else {
            ListRow(
                pluralStringResource(R.plurals.blocked_apps, blocked.size, blocked.size),
                leading = { IconBadge(R.drawable.ic_lock, Tone.CLOSED) }
            )
        }
    }
}

internal fun LazyListScope.nearLimit(data: Overview, onApp: (String) -> Unit) {
    val near = data.days.last().totals.mapNotNull { app ->
        val limit = data.rules[app.packageName]?.rule?.dailyLimit ?: return@mapNotNull null
        (app.packageName to limit - app.usage.counted).takeIf { isNearLimit(app.usage.counted, limit) }
    }.sortedBy { it.second }
    if (near.isEmpty()) return
    item { SectionLabel(stringResource(R.string.near_limit)) }
    item {
        GroupCard {
            near.forEachIndexed { index, (packageName, left) ->
                if (index > 0) RowDivider()
                ListRow(
                    data.label(packageName),
                    leading = { AppIcon(packageName) },
                    trailing = {
                        StatusPill(stringResource(R.string.pill_left, durationText(left.toMinutes())), Tone.WARN)
                    },
                    onClick = { onApp(packageName) }
                )
            }
        }
    }
}
