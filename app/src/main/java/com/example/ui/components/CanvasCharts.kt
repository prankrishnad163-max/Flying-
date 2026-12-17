package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.DailyCategorySplit
import com.example.ui.theme.CoralRose
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.SoftIndigo
import com.example.ui.theme.WarmAmber

data class TagSlice(
    val name: String,
    val minutes: Int,
    val color: Color
)

data class TrendPoint(
    val label: String,
    val minutes: Int
)

@Composable
fun DailyGoalRing(
    progress: Float,
    focusedText: String,
    goalText: String,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val trackColor = ObsidianSurfaceHighest
    val accent = if (clamped >= 1f) SageEmerald else WarmAmber

    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(132.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 12.dp.toPx()
            if (size.width <= strokeWidth || size.height <= strokeWidth) return@Canvas
            val inset = strokeWidth / 2f
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = focusedText,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "of $goalText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StackedCategoryBarChart(
    items: List<DailyCategorySplit>,
    modifier: Modifier = Modifier
) {
    val maxTotal = (items.maxOfOrNull { it.productiveMinutes + it.distractingMinutes + it.othersMinutes } ?: 60)
        .coerceAtLeast(30)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            if (items.isEmpty() || size.width <= 1f || size.height <= 12.dp.toPx()) return@Canvas
            val slotW = size.width / items.size
            val barW = (slotW * 0.48f).coerceAtMost(32.dp.toPx())
            val maxH = size.height - 12.dp.toPx()

            items.forEachIndexed { idx, item ->
                val x = idx * slotW + (slotW - barW) / 2f
                val pH = (item.productiveMinutes.toFloat() / maxTotal) * maxH
                val dH = (item.distractingMinutes.toFloat() / maxTotal) * maxH
                val oH = (item.othersMinutes.toFloat() / maxTotal) * maxH

                var currentY = size.height
                if (oH > 0f) {
                    currentY -= oH
                    drawRoundRect(
                        color = SoftIndigo,
                        topLeft = Offset(x, currentY),
                        size = Size(barW, oH),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
                if (dH > 0f) {
                    currentY -= dH
                    drawRoundRect(
                        color = CoralRose,
                        topLeft = Offset(x, currentY),
                        size = Size(barW, dH),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
                if (pH > 0f) {
                    currentY -= pH
                    drawRoundRect(
                        color = SageEmerald,
                        topLeft = Offset(x, currentY),
                        size = Size(barW, pH),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            items.forEach {
                Text(
                    text = it.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FocusTrendChart(
    points: List<TrendPoint>,
    modifier: Modifier = Modifier
) {
    val maxVal = (points.maxOfOrNull { it.minutes } ?: 60).coerceAtLeast(30)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            if (points.isEmpty() || size.width <= 1f || size.height <= 28.dp.toPx()) return@Canvas
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
            val path = Path()
            val coords = points.mapIndexed { i, p ->
                val x = if (points.size == 1) size.width / 2f else i * stepX
                val y = size.height - 14.dp.toPx() - (p.minutes.toFloat() / maxVal) * (size.height - 28.dp.toPx())
                Offset(x, y)
            }
            coords.forEachIndexed { i, pt ->
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(
                path = path,
                color = WarmAmber,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            if (coords.size <= 10) {
                coords.forEach { pt ->
                    drawCircle(WarmAmber, radius = 4.5.dp.toPx(), center = pt)
                }
            }
        }
        if (points.size <= 10) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.forEach {
                    Text(
                        text = it.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(points.firstOrNull()?.label ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("30-Day Focus Trend", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(points.lastOrNull()?.label ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun TagDistributionDonut(
    slices: List<TagSlice>,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.minutes }.coerceAtLeast(1)
    androidx.compose.foundation.layout.Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(136.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 20.dp.toPx()
            if (size.width <= stroke || size.height <= stroke) return@Canvas
            val inset = stroke / 2f
            if (slices.isEmpty() || slices.sumOf { it.minutes } == 0) {
                drawArc(
                    color = ObsidianSurfaceHighest,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(width = stroke)
                )
            } else {
                var startAngle = -90f
                slices.forEach { slice ->
                    val sweep = (slice.minutes.toFloat() / total) * 360f
                    if (sweep > 0f) {
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
            Text(
                text = "${slices.sumOf { it.minutes }}m",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Focused",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
