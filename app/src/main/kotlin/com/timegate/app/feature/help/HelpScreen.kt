package com.timegate.app.feature.help

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import com.timegate.app.R
import com.timegate.app.feature.common.ui.IconBadge
import com.timegate.app.feature.common.ui.SectionLabel
import com.timegate.app.feature.common.ui.SegmentedChoice
import com.timegate.app.feature.common.ui.TgCard
import com.timegate.app.feature.common.ui.TgPage
import com.timegate.app.feature.common.ui.Tone
import com.timegate.app.ui.theme.Space
import com.timegate.app.ui.theme.Tg

/** One feature: its icon, its name and a short explanation with an example, in English and Arabic. */
private class Topic(
    val icon: Int,
    val title: Int,
    val body: Int,
    val titleAr: Int,
    val bodyAr: Int,
    val tone: Tone = Tone.PRIMARY
)

private val TOPICS = listOf(
    Topic(
        R.drawable.ic_hourglass,
        R.string.help_limit_title,
        R.string.help_limit_body,
        R.string.help_limit_title_ar,
        R.string.help_limit_body_ar
    ),
    Topic(
        R.drawable.ic_lock_open,
        R.string.help_open_title,
        R.string.help_open_body,
        R.string.help_open_title_ar,
        R.string.help_open_body_ar,
        Tone.OPEN
    ),
    Topic(
        R.drawable.ic_lock,
        R.string.help_closed_title,
        R.string.help_closed_body,
        R.string.help_closed_title_ar,
        R.string.help_closed_body_ar,
        Tone.CLOSED
    ),
    Topic(
        R.drawable.ic_add,
        R.string.help_extra_title,
        R.string.help_extra_body,
        R.string.help_extra_title_ar,
        R.string.help_extra_body_ar
    ),
    Topic(
        R.drawable.ic_group,
        R.string.help_group_title,
        R.string.help_group_body,
        R.string.help_group_title_ar,
        R.string.help_group_body_ar
    ),
    Topic(
        R.drawable.ic_timer,
        R.string.help_pause_title,
        R.string.help_pause_body,
        R.string.help_pause_title_ar,
        R.string.help_pause_body_ar
    ),
    Topic(
        R.drawable.ic_moon,
        R.string.help_focus_title,
        R.string.help_focus_body,
        R.string.help_focus_title_ar,
        R.string.help_focus_body_ar
    ),
    Topic(
        R.drawable.ic_shield,
        R.string.help_strict_title,
        R.string.help_strict_body,
        R.string.help_strict_title_ar,
        R.string.help_strict_body_ar,
        Tone.WARN
    ),
    Topic(
        R.drawable.ic_layers,
        R.string.help_instagram_title,
        R.string.help_instagram_body,
        R.string.help_instagram_title_ar,
        R.string.help_instagram_body_ar
    ),
    Topic(
        R.drawable.ic_layers,
        R.string.help_youtube_title,
        R.string.help_youtube_body,
        R.string.help_youtube_title_ar,
        R.string.help_youtube_body_ar
    ),
    Topic(
        R.drawable.ic_backup,
        R.string.help_backup_title,
        R.string.help_backup_body,
        R.string.help_backup_title_ar,
        R.string.help_backup_body_ar
    ),
    Topic(
        R.drawable.ic_home,
        R.string.help_widget_title,
        R.string.help_widget_body,
        R.string.help_widget_title_ar,
        R.string.help_widget_body_ar
    )
)

/** What each feature does, with an example, in English or Arabic. Tap a card to open it. */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    var arabic by rememberSaveable { mutableStateOf(false) }
    val text = @Composable { english: Int, other: Int -> stringResource(if (arabic) other else english) }
    TgPage(stringResource(R.string.help_title), onBack = onBack) {
        item {
            SegmentedChoice(
                listOf(stringResource(R.string.help_lang_en), stringResource(R.string.help_lang_ar)),
                if (arabic) 1 else 0
            ) { arabic = it == 1 }
        }
        item { Readable(arabic) { Hint(text(R.string.help_subtitle, R.string.help_subtitle_ar)) } }
        TOPICS.forEach { topic -> item { Readable(arabic) { TopicCard(topic, arabic) } } }
        item { Readable(arabic) { SectionLabel(text(R.string.help_order_title, R.string.help_order_title_ar)) } }
        item {
            Readable(arabic) {
                TgCard {
                    Text(
                        text(R.string.help_order_body, R.string.help_order_body_ar),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

/** Arabic reads right to left; the rest of the app stays left to right. */
@Composable
private fun Readable(arabic: Boolean, content: @Composable () -> Unit) {
    val direction = if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides direction, content = content)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tg.colors.muted)
}

@Composable
private fun TopicCard(topic: Topic, arabic: Boolean) {
    var open by rememberSaveable(topic.title) { mutableStateOf(false) }
    val state = stringResource(if (open) R.string.help_open_state else R.string.help_closed_state)
    TgCard(
        Modifier
            .animateContentSize()
            .semantics {
                role = Role.Button
                stateDescription = state
            },
        onClick = { open = !open }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(topic.icon, topic.tone)
            Spacer(Modifier.width(Space.m))
            Text(
                stringResource(if (arabic) topic.titleAr else topic.title),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            Icon(
                painterResource(R.drawable.ic_chevron),
                null,
                tint = Tg.colors.muted,
                modifier = Modifier.rotate(if (open) OPEN_TURN else CLOSED_TURN)
            )
        }
        if (open) {
            Text(
                stringResource(if (arabic) topic.bodyAr else topic.body),
                style = MaterialTheme.typography.bodyMedium,
                color = Tg.colors.muted
            )
        }
    }
}

private const val OPEN_TURN = 270f
private const val CLOSED_TURN = 90f
