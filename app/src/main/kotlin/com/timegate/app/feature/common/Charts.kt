package com.timegate.app.feature.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.timegate.engine.model.GateType
import com.timegate.engine.stats.DaySegment
import com.timegate.engine.time.MINUTES_PER_HOUR
import java.time.Duration

private const val BAR_SHARE = 0.7f
private const val MINUTES_PER_DAY = 1440f
private const val HOURS_PER_DAY = 24
private const val LABEL_STEP_HOURS = 6
private val OpenColor = Color(0xFF2E7D32)
private val ClosedColor = Color(0xFFC62828)

/** One bar per value, scaled to the largest. [labels] are spread under the chart. */
@Composable
fun BarChart(values: List<Duration>, labels: List<String>, description: String) {
    val color = MaterialTheme.colorScheme.primary
    val max = values.maxOfOrNull { it.toMillis() }?.coerceAtLeast(1) ?: 1
    Column {
        Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = description }) {
            val slot = size.width / values.size
            values.forEachIndexed { index, value ->
                val height = size.height * value.toMillis() / max
                drawRect(
                    color = color,
                    topLeft = Offset(slot * index + slot * (1 - BAR_SHARE) / 2, size.height - height),
                    size = Size(slot * BAR_SHARE, height)
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, style = MaterialTheme.typography.labelSmall) }
        }
    }
}

/** A day from 00:00 to 24:00: green Open Gates, red Closed Gates on top (they win). */
@Composable
fun Timeline(segments: List<DaySegment>, description: String) {
    val background = MaterialTheme.colorScheme.surfaceVariant
    Column {
        Canvas(Modifier.fillMaxWidth().height(24.dp).semantics { contentDescription = description }) {
            drawRect(background)
            segments.sortedBy { it.type == GateType.CLOSED }.forEach { segment ->
                val from = size.width * segment.startMin / MINUTES_PER_DAY
                val to = size.width * segment.endMin / MINUTES_PER_DAY
                val color = if (segment.type == GateType.OPEN) OpenColor else ClosedColor
                drawRect(color, Offset(from, 0f), Size(to - from, size.height))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (hour in 0..HOURS_PER_DAY step LABEL_STEP_HOURS) {
                Text(clockText(hour * MINUTES_PER_HOUR), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
