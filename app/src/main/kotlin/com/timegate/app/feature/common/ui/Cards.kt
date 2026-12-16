package com.timegate.app.feature.common.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timegate.app.ui.theme.CardCorner
import com.timegate.app.ui.theme.Tg

/** A rounded card. With [onClick] the whole card is one tap target. */
@Composable
fun TgCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickable = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Tg.colors.card)
            .border(Hairline, Tg.colors.border, MaterialTheme.shapes.medium)
            .then(clickable)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

/** A card that holds [ListRow]s; put [RowDivider] between them. */
@Composable
fun GroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(Tg.colors.card)
            .border(Hairline, Tg.colors.border, MaterialTheme.shapes.medium)
            .padding(vertical = 4.dp),
        content = content
    )
}

/**
 * One row of a group card inside a LazyColumn, where each row is its own item: the first row gets the top
 * corners, the last row the bottom ones. Put this before the row's click and padding.
 */
@Composable
fun Modifier.cardSlice(index: Int, count: Int): Modifier {
    val radius = CardCorner
    val shape = RoundedCornerShape(
        topStart = if (index == 0) radius else 0.dp,
        topEnd = if (index == 0) radius else 0.dp,
        bottomStart = if (index == count - 1) radius else 0.dp,
        bottomEnd = if (index == count - 1) radius else 0.dp
    )
    val border = Tg.colors.border
    // The outline runs past the cut edges of middle slices, so the rows join into one outlined card.
    return fillMaxWidth().clip(shape).background(Tg.colors.card).drawBehind {
        val line = Hairline.toPx()
        val corner = radius.toPx()
        val top = if (index == 0) line / 2 else -corner * 2
        val bottom = if (index == count - 1) size.height - line / 2 else size.height + corner * 2
        drawRoundRect(
            border,
            Offset(line / 2, top),
            Size(size.width - line, bottom - top),
            CornerRadius(corner),
            style = Stroke(line)
        )
    }
}

/** Width of card outlines. */
val Hairline = 1.dp

@Composable
fun RowDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = Tg.colors.divider)
}

/** A small number tile: label above, value below. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, tone: Tone? = null) {
    TgCard(modifier, padding = 14.dp) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Tg.colors.muted)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            color = tone?.fg() ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
