package com.commera.mobile.ui.features.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.commera.mobile.core.metrics.MetricSummary
import com.commera.mobile.ui.theme.CommeraSpacing
import com.commera.mobile.ui.theme.CommeraThemeTokens
import kotlin.math.roundToInt

/**
 * Smooth Catmull-Rom line/area chart in Commera orange with dashed prior-period comparison line,
 * horizontal dashed gridlines, touch scrubbing, and evenly spaced bottom axis labels.
 */
@Composable
fun SalesMetricChart(
    metric: MetricSummary,
    axisLabels: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = CommeraThemeTokens.colors
    var selectedIndex by remember(metric.kind, metric.series) { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CommeraSpacing.sm),
    ) {
        val count = metric.series.size
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .semantics { contentDescription = "${metric.label} trend chart" }
                .pointerInput(count) {
                    if (count < 2) return@pointerInput
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        selectedIndex = (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
                    }
                }
                .pointerInput(count) {
                    if (count < 2) return@pointerInput
                    detectDragGestures(
                        onDragEnd = { selectedIndex = null },
                        onDragCancel = { selectedIndex = null },
                    ) { change, _ ->
                        val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        selectedIndex = (ratio * (count - 1)).roundToInt().coerceIn(0, count - 1)
                    }
                },
        ) {
            val w = size.width
            val h = size.height
            val gridDash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            for (step in 0..3) {
                val y = h * (step / 3f) * 0.92f + h * 0.04f
                drawLine(
                    color = colors.line,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = gridDash,
                )
            }

            if (count < 2) return@Canvas

            fun toPoint(index: Int, value: Double): Offset {
                val x = (index.toFloat() / (count - 1).toFloat()) * w
                val clampedY = (value.coerceIn(0.0, 105.0) / 105.0).toFloat()
                val y = h - clampedY * h
                return Offset(x, y)
            }

            val priorPoints = metric.series.indices.map { i ->
                toPoint(i, metric.priorSeries.getOrElse(i) { 0.0 })
            }
            val currentPoints = metric.series.indices.map { i ->
                toPoint(i, metric.series[i])
            }

            val priorPath = buildSmoothPath(priorPoints)
            drawPath(
                path = priorPath,
                color = colors.sub.copy(alpha = 0.45f),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())),
                ),
            )

            val currentLinePath = buildSmoothPath(currentPoints)
            val areaPath = Path().apply {
                addPath(currentLinePath)
                lineTo(currentPoints.last().x, h)
                lineTo(currentPoints.first().x, h)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.brand.copy(alpha = 0.24f), colors.brand.copy(alpha = 0.01f)),
                    startY = 0f,
                    endY = h,
                ),
            )

            drawPath(
                path = currentLinePath,
                color = colors.brand,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )

            val activeIdx = (selectedIndex ?: currentPoints.lastIndex).coerceIn(0, currentPoints.lastIndex)
            val dotCenter = currentPoints[activeIdx]
            drawCircle(color = colors.brand.copy(alpha = 0.20f), radius = 10.dp.toPx(), center = dotCenter)
            drawCircle(color = colors.paper, radius = 6.dp.toPx(), center = dotCenter)
            drawCircle(color = colors.brand, radius = 3.75.dp.toPx(), center = dotCenter)
        }

        if (axisLabels.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                axisLabels.forEach { label ->
                    Text(
                        text = label,
                        color = colors.sub,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

private fun buildSmoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 2) {
        path.lineTo(points[1].x, points[1].y)
        return path
    }
    for (i in 0 until points.lastIndex) {
        val p0 = points[maxOf(0, i - 1)]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[minOf(points.lastIndex, i + 2)]

        val c1 = Offset(
            x = p1.x + (p2.x - p0.x) / 6f,
            y = p1.y + (p2.y - p0.y) / 6f,
        )
        val c2 = Offset(
            x = p2.x - (p3.x - p1.x) / 6f,
            y = p2.y - (p3.y - p1.y) / 6f,
        )
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}
