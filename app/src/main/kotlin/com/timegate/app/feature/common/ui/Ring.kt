package com.timegate.app.feature.common.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Tg

private const val FULL_CIRCLE = 360f
private const val TOP = -90f
private const val STROKE_SHARE = 0.09f

/** A progress ring. [progress] null draws only the track; by default 1 or more turns it red. */
@Composable
fun Ring(
    progress: Float?,
    modifier: Modifier = Modifier,
    size: Dp = 108.dp,
    color: Color = if ((progress ?: 0f) >= 1f) Tg.colors.closed else MaterialTheme.colorScheme.primary,
    center: @Composable () -> Unit
) {
    val track = Tg.colors.track
    val shown by animateFloatAsState((progress ?: 0f).coerceIn(0f, 1f), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = this.size.minDimension * STROKE_SHARE
            val stroke = Stroke(width, cap = StrokeCap.Round)
            val arcSize = Size(this.size.width - width, this.size.height - width)
            val topLeft = Offset(width / 2, width / 2)
            fun arc(paint: Color, sweep: Float) =
                drawArc(paint, TOP, sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            arc(track, FULL_CIRCLE)
            if (shown > 0f) arc(color, FULL_CIRCLE * shown)
        }
        center()
    }
}

/** − value + with round buttons; a null action greys its button out. */
@Composable
fun BigStepper(value: String, onMinus: (() -> Unit)?, onPlus: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundIconButton(R.drawable.ic_remove, stringResource(R.string.action_less), onMinus)
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        RoundIconButton(R.drawable.ic_add, stringResource(R.string.action_more), onPlus)
    }
}

/** A 44 dp round button with an icon; a null [onClick] greys it out. */
@Composable
fun RoundIconButton(icon: Int, description: String, onClick: (() -> Unit)?) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.size(44.dp).clip(CircleShape).background(Tg.colors.card2)
    ) {
        Icon(painterResource(icon), description)
    }
}
