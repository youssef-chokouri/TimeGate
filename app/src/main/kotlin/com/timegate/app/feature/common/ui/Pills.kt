package com.timegate.app.feature.common.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timegate.app.ui.theme.Tg

/** What a color means: primary = limit and time left, open = open or free, closed = closed or blocked. */
enum class Tone { PRIMARY, OPEN, CLOSED, WARN, NEUTRAL }

@Composable
fun Tone.fg(): Color = when (this) {
    Tone.PRIMARY -> Tg.colors.primaryLight
    Tone.OPEN -> Tg.colors.open
    Tone.CLOSED -> Tg.colors.closed
    Tone.WARN -> Tg.colors.warn
    Tone.NEUTRAL -> Tg.colors.muted
}

@Composable
fun Tone.bg(): Color = when (this) {
    Tone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
    Tone.OPEN -> Tg.colors.openBg
    Tone.CLOSED -> Tg.colors.closedBg
    Tone.WARN -> Tg.colors.warnBg
    Tone.NEUTRAL -> Tg.colors.card2
}

@Composable
fun StatusPill(text: String, tone: Tone) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = tone.fg(),
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(tone.bg())
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

private const val CORNER_SHARE = 0.3f
private const val ICON_SHARE = 0.58f

/** A rounded square with an icon, the One UI settings look. */
@Composable
fun IconBadge(icon: Int, tone: Tone, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * CORNER_SHARE))
            .background(tone.bg()),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = tone.fg(),
            modifier = Modifier.size(
                size * ICON_SHARE
            )
        )
    }
}

/** Two to four choices in one rounded bar; the chosen one is filled. */
@Composable
fun SegmentedChoice(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Tg.colors.card2)
            .padding(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val chosen = index == selected
            Text(
                option,
                style = MaterialTheme.typography.labelMedium,
                color = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else Tg.colors.muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .semantics { this.selected = chosen }
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .padding(vertical = 9.dp)
            )
        }
    }
}
