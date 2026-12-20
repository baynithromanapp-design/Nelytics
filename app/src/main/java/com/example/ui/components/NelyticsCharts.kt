package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TimeSeriesPoint
import com.example.ui.theme.CyanTelemetry
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NelyticsEmerald
import com.example.ui.theme.NelyticsEmeraldBright
import com.example.ui.theme.NelyticsGold
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.VioletSeries

@Composable
fun SmoothAreaChart(
    points: List<TimeSeriesPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = NelyticsEmeraldBright,
    emptyLabel: String = "Awaiting live data",
) {
    val peakPt = points.maxByOrNull { it.value }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121218))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp)),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 22.dp)) {
            val w = size.width
            val h = size.height
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 8f), 0f)
            // Subtle vertical + horizontal matrix grid (reference-inspired)
            for (i in 0..4) {
                val y = h * (i / 4f)
                drawLine(
                    color = ObsidianBorder.copy(alpha = 0.55f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i < 4) dashEffect else null,
                )
            }
            for (j in 0..5) {
                val x = w * (j / 5f)
                drawLine(
                    color = ObsidianBorder.copy(alpha = 0.25f),
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (points.size >= 2) {
                val maxVal = points.maxOf { it.value }.coerceAtLeast(1.0)
                val minVal = points.minOf { it.value }.coerceAtMost(0.0)
                val span = (maxVal - minVal).coerceAtLeast(1.0)
                val coords = points.mapIndexed { idx, pt ->
                    val x = w * (idx.toFloat() / (points.size - 1).toFloat())
                    val norm = ((pt.value - minVal) / span).toFloat()
                    val y = h - (norm * h * 0.88f) - (h * 0.04f)
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, h)
                    lineTo(coords.first().x, h)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.34f), lineColor.copy(alpha = 0.01f)),
                    ),
                )
                // Soft ambient glow stroke behind crisp core line
                drawPath(
                    path = linePath,
                    color = lineColor.copy(alpha = 0.28f),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                val last = coords.last()
                drawLine(
                    color = lineColor.copy(alpha = 0.4f),
                    start = Offset(last.x, last.y),
                    end = Offset(last.x, h),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect,
                )
                drawCircle(lineColor.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = last)
                drawCircle(lineColor, radius = 4.5.dp.toPx(), center = last)
                drawCircle(Color.White, radius = 2.dp.toPx(), center = last)
            }
        }

        // Floating peak/latest value pill (inspired by reference mockup)
        if (points.size >= 2 && peakPt != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(lineColor)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = if (peakPt.value % 1.0 == 0.0) {
                        "Latest ${MetricFormat.compactCount(points.last().value.toLong())}"
                    } else {
                        String.format(java.util.Locale.US, "Latest %.2f", points.last().value)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = OnEmerald,
                )
            }
        }

        if (points.size < 2) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianElevated.copy(alpha = 0.92f))
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = emptyLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(points.first().label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Text(points[points.size / 2].label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
                Text(points.last().label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }
        }
    }
}

@Composable
fun PillBarChart(
    points: List<TimeSeriesPoint>,
    modifier: Modifier = Modifier,
    primaryColor: Color = NelyticsEmeraldBright,
    secondaryColor: Color = CyanTelemetry,
    emptyLabel: String = "No connected series yet",
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(166.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF121218))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp)),
    ) {
        if (points.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(emptyLabel, style = MaterialTheme.typography.labelSmall, color = InkMuted)
            }
        } else {
            val maxVal = points.maxOf { maxOf(it.value, it.secondaryValue ?: 0.0) }.coerceAtLeast(1.0)
            Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    val slotW = size.width / points.size
                    val barW = (slotW * 0.42f).coerceAtMost(22.dp.toPx())
                    points.forEachIndexed { idx, pt ->
                        val center = slotW * idx + slotW / 2f
                        // Background pill track
                        drawRoundRect(
                            color = ObsidianElevated.copy(alpha = 0.7f),
                            topLeft = Offset(center - barW / 2f, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                        val h1 = ((pt.value / maxVal).toFloat() * size.height).coerceAtLeast(6.dp.toPx())
                        val topY = size.height - h1
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(primaryColor, primaryColor.copy(alpha = 0.55f)),
                                startY = topY,
                                endY = size.height,
                            ),
                            topLeft = Offset(center - barW / 2f, topY),
                            size = Size(barW, h1),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        )
                        val sec = pt.secondaryValue
                        if (sec != null && sec > 0) {
                            val h2 = ((sec / maxVal).toFloat() * size.height).coerceAtLeast(4.dp.toPx())
                            drawRoundRect(
                                color = secondaryColor.copy(alpha = 0.85f),
                                topLeft = Offset(center + barW * 0.1f, size.height - h2),
                                size = Size(barW * 0.4f, h2),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }
                    }
                }
                val labels = if (points.size <= 6) {
                    points.map { it.label }
                } else {
                    val last = points.lastIndex
                    (0..4).map { step -> points[(step * last) / 4].label }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    labels.forEach { lbl ->
                        Text(
                            lbl,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = InkSecondary,
                        )
                    }
                }
            }
        }
    }
}

data class DonutSegment(
    val label: String,
    val value: Double,
    val color: Color,
)

@Composable
fun SegmentedDonutChart(
    segments: List<DonutSegment>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val palette = listOf(NelyticsEmeraldBright, CyanTelemetry, NelyticsGold, VioletSeries, Color(0xFFFF7849))
    val total = segments.sumOf { it.value }.coerceAtLeast(0.0001)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val strokeW = 16.dp.toPx()
                if (segments.isEmpty()) {
                    drawArc(
                        color = ObsidianElevated,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                } else {
                    var start = -90f
                    segments.forEachIndexed { idx, seg ->
                        val sweep = ((seg.value / total) * 360.0).toFloat().coerceAtLeast(6f)
                        val color = if (seg.color == Color.Unspecified) palette[idx % palette.size] else seg.color
                        drawArc(
                            color = color.copy(alpha = 0.2f),
                            startAngle = start,
                            sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                            useCenter = false,
                            style = Stroke(width = strokeW + 6.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = color,
                            startAngle = start,
                            sweepAngle = (sweep - 4f).coerceAtLeast(2f),
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round),
                        )
                        start += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = InkPrimary,
                )
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = InkSecondary,
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.take(5).forEachIndexed { idx, seg ->
                val pct = (seg.value / total) * 100.0
                val dot = if (seg.color == Color.Unspecified) palette[idx % palette.size] else seg.color
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(dot))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = seg.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkPrimary,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = String.format(java.util.Locale.US, "%.0f%%", pct),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = dot,
                    )
                }
            }
        }
    }
}

@Composable
fun ProgressMeterRow(
    label: String,
    valueText: String,
    fraction: Float?,
    barColor: Color = CyanTelemetry,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = if (fraction == null) InkMuted else barColor)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(ObsidianElevated),
        ) {
            if (fraction != null && fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.7f), barColor)),
                        ),
                )
            }
        }
    }
}
