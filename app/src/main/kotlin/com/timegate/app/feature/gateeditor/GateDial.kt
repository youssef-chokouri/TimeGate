package com.timegate.app.feature.gateeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.model.GateType
import com.timegate.engine.stats.DialArc

private const val TOP = -90f
private const val FULL = 360f
private const val STROKE_SHARE = 0.11f
private val LABEL_INSET = 30.dp

/** A 24 hour clock: 00 at the top, green Open Gates and red Closed Gates as arcs, [center] in the middle. */
@Composable
fun GateDial(arcs: List<DialArc>, description: String, center: @Composable BoxScope.() -> Unit) {
    val track = Tg.colors.track
    val open = Tg.colors.open
    val closed = Tg.colors.closed
    Box(Modifier.size(250.dp).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = size.minDimension * STROKE_SHARE
            val arcSize = Size(size.width - width, size.height - width)
            val topLeft = Offset(width / 2, width / 2)
            drawArc(track, 0f, FULL, false, topLeft, arcSize, style = Stroke(width))
            arcs.forEach { arc ->
                val color = if (arc.type == GateType.OPEN) open else closed
                drawArc(
                    color,
                    TOP + arc.startDeg,
                    arc.sweepDeg,
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(width, cap = StrokeCap.Butt)
                )
            }
        }
        Hour("00", Alignment.TopCenter)
        Hour("06", Alignment.CenterEnd)
        Hour("12", Alignment.BottomCenter)
        Hour("18", Alignment.CenterStart)
        Box(Modifier.padding(LABEL_INSET * 2), contentAlignment = Alignment.Center, content = center)
    }
}

@Composable
private fun BoxScope.Hour(text: String, alignment: Alignment) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Tg.colors.muted,
        modifier = Modifier.align(alignment).padding(LABEL_INSET)
    )
}
