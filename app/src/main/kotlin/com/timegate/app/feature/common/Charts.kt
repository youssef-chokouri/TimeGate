package com.timegate.app.feature.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Space
import com.timegate.app.ui.theme.Tg
import com.timegate.engine.model.GateType
import com.timegate.engine.stats.DaySegment
import com.timegate.engine.time.MINUTES_PER_HOUR
import java.time.Duration

private const val BAR_SHARE = 0.62f

// A few seconds of use must not draw a full bar.
private val MIN_SCALE_MS = Duration.ofMinutes(30).toMillis()
private const val DIM_ALPHA = 0.4f
private const val MINUTES_PER_DAY = 1440f
private const val HOURS_PER_DAY = 24
private const val LABEL_STEP_HOURS = 6

/**
 * One rounded bar per value, scaled to the largest. The [highlight] bar (now: this hour or today) is full
 * color, the others are dimmed. [labels] are spread under the chart,
 * or centered under each bar when there is one per bar. Tapping a bar shows its value; [average] draws a
 * thin line at the mean.
 */
@Composable
fun BarChart(
    values: List<Duration>,
    labels: List<String>,
    description: String,
    highlight: Int = values.lastIndex,
    average: Duration? = null
) {
    var tapped by remember(values.size) { mutableStateOf<Int?>(null) }
    val line = Tg.colors.muted
    val color = MaterialTheme.colorScheme.primary
    val track = Tg.colors.track
    val max = (values.maxOfOrNull { it.toMillis() } ?: 0).coerceAtLeast(MIN_SCALE_MS)
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        // Kept in place when empty, so the chart does not jump on a tap.
        val shown = tapped?.let { index ->
            val value = durationText(values[index].toMinutes())
            val label =
                labels.getOrNull(index)?.takeIf { labels.size == values.size } ?: clockText(index * MINUTES_PER_HOUR)
            stringResource(R.string.chart_value, label, value)
        }
        Text(shown.orEmpty(), style = MaterialTheme.typography.labelMedium, color = Tg.colors.muted)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(110.dp)
                .semantics { contentDescription = description }
                .pointerInput(values.size) {
                    detectTapGestures { at ->
                        val index = (at.x / size.width * values.size).toInt().coerceIn(0, values.lastIndex)
                        tapped = index.takeIf { it != tapped }
                    }
                }
        ) {
            val slot = size.width / values.size
            val width = slot * BAR_SHARE
            val radius = CornerRadius(width / 2, width / 2)
            values.forEachIndexed { index, value ->
                val left = slot * index + (slot - width) / 2
                drawRoundRect(track, Offset(left, 0f), Size(width, size.height), radius)
                val height = (size.height * value.toMillis() / max).coerceAtLeast(if (value.isZero) 0f else width)
                val paint = if (index == (tapped ?: highlight)) color else color.copy(alpha = DIM_ALPHA)
                drawRoundRect(paint, Offset(left, size.height - height), Size(width, height), radius)
            }
            if (average != null && !average.isZero) {
                val y = size.height - size.height * average.toMillis() / max
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
        }
        val perBar = labels.size == values.size
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach {
                Text(
                    it,
                    if (perBar) Modifier.weight(1f) else Modifier,
                    style = MaterialTheme.typography.labelSmall,
                    color = Tg.colors.muted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** A day from 00:00 to 24:00: green Open Gates, red Closed Gates on top (they win). */
@Composable
fun Timeline(segments: List<DaySegment>, description: String) {
    val track = Tg.colors.track
    val open = Tg.colors.open
    val closed = Tg.colors.closed
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .semantics { contentDescription = description }
        ) {
            drawRect(track)
            segments.sortedBy { it.type == GateType.CLOSED }.forEach { segment ->
                val from = size.width * segment.startMin / MINUTES_PER_DAY
                val to = size.width * segment.endMin / MINUTES_PER_DAY
                val paint = if (segment.type == GateType.OPEN) open else closed
                drawRect(paint, Offset(from, 0f), Size(to - from, size.height))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (hour in 0..HOURS_PER_DAY step LABEL_STEP_HOURS) {
                Text(
                    clockText(hour * MINUTES_PER_HOUR),
                    style = MaterialTheme.typography.labelSmall,
                    color = Tg.colors.muted
                )
            }
        }
    }
}
