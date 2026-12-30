package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChartSlice
import com.example.data.DailyMetric
import com.example.ui.theme.LocalNenowaColors
import com.example.ui.theme.NenowaAmber
import com.example.ui.theme.NenowaEmerald
import com.example.ui.theme.NenowaPinkHighlight
import com.example.ui.theme.NenowaRose
import com.example.ui.theme.NenowaSky
import com.example.ui.theme.NenowaViolet

val NEON_CHART_PALETTE = listOf(
    NenowaPinkHighlight,
    NenowaSky,
    NenowaEmerald,
    NenowaViolet,
    NenowaAmber,
    NenowaRose
)

@Composable
fun NeonBarChartCard(
    title: String,
    subtitle: String,
    metrics: List<DailyMetric>,
    barBrush: Brush = Brush.verticalGradient(listOf(NenowaPinkHighlight, NenowaViolet)),
    showEngagement: Boolean = true,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val maxVal = metrics.maxOfOrNull { if (showEngagement) it.engagementCount else it.postsCount.toLong() }?.coerceAtLeast(1L) ?: 1L
    val total = metrics.sumOf { if (showEngagement) it.engagementCount else it.postsCount.toLong() }

    NenowaCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = extras.text, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = extras.dim)
                }
                Text(
                    text = "$total",
                    style = MaterialTheme.typography.headlineSmall,
                    color = NenowaPinkHighlight,
                    fontWeight = FontWeight.Bold
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            ) {
                val count = metrics.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.48f).coerceAtMost(36.dp.toPx())
                val baselineY = size.height

                // Subtle horizontal grid lines
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = size.height * (1f - frac)
                    drawLine(
                        color = extras.line.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                metrics.forEachIndexed { i, m ->
                    val raw = if (showEngagement) m.engagementCount else m.postsCount.toLong()
                    val frac = (raw.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val barHeight = if (raw > 0L) (size.height * frac).coerceAtLeast(8.dp.toPx()) else 4.dp.toPx()
                    val left = i * slotWidth + (slotWidth - barWidth) / 2f
                    if (raw > 0L) {
                        drawRoundRect(
                            brush = barBrush,
                            topLeft = Offset(left, baselineY - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    } else {
                        drawRoundRect(
                            color = extras.line.copy(alpha = 0.55f),
                            topLeft = Offset(left, baselineY - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                metrics.forEach { m ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        val v = if (showEngagement) m.engagementCount else m.postsCount.toLong()
                        Text(
                            text = if (v > 0L) "$v" else "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (v > 0L) extras.text else extras.dim
                        )
                        Text(
                            text = m.dayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.dim,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NeonDonutBreakdownCard(
    title: String,
    subtitle: String,
    slices: List<ChartSlice>,
    palette: List<Color> = NEON_CHART_PALETTE,
    modifier: Modifier = Modifier
) {
    val extras = LocalNenowaColors.current
    val total = slices.sumOf { it.count }.coerceAtLeast(0)

    NenowaCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = extras.text, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = extras.dim)
            }
            if (slices.isEmpty() || total == 0) {
                Text(
                    text = "No data yet — publish activity to populate this chart.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.dim,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(116.dp)
                    ) {
                        Canvas(modifier = Modifier.size(116.dp)) {
                            val strokeW = 16.dp.toPx()
                            val inset = strokeW / 2f
                            val arcSize = Size(size.width - strokeW, size.height - strokeW)
                            var startAngle = -90f
                            slices.forEachIndexed { idx, slice ->
                                val sweep = (slice.count.toFloat() / total.toFloat()) * 360f
                                drawArc(
                                    color = palette[idx % palette.size],
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$total",
                                style = MaterialTheme.typography.titleLarge,
                                color = extras.text,
                                fontWeight = FontWeight.Bold
                            )
                            Text("total", style = MaterialTheme.typography.labelSmall, color = extras.dim)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slices.take(5).forEachIndexed { idx, slice ->
                            val pct = ((slice.count.toFloat() / total.toFloat()) * 100f).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(palette[idx % palette.size])
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = slice.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${slice.count} ($pct%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.dim,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
