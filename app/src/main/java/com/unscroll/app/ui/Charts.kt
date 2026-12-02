package com.unscroll.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.unscroll.app.insights.fmtMin
import kotlin.math.roundToInt

/** Fitness-style progress ring with a subtle tactile track. */
@Composable
fun Ring(
    progress: Float,
    color: Color,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "ringProgress",
    )

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val tl = Offset(sw / 2f, sw / 2f)

            drawArc(
                color = tokens.chartTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = tl,
                size = arcSize,
                style = Stroke(width = sw),
            )
            // Subtle inner rim for tactile depth on light and dark surfaces.
            drawArc(
                color = tokens.insetShadow,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(tl.x + sw * 0.25f, tl.y + sw * 0.25f),
                size = Size(arcSize.width - sw * 0.5f, arcSize.height - sw * 0.5f),
                style = Stroke(width = 1.dp.toPx()),
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = tl,
                    size = arcSize,
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** 24 bars, one per hour of the day, with shaded late-night bands. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HourlyChart(hourlyMinutes: List<Float>, modifier: Modifier = Modifier) {
    val tokens = UnscrollTheme.tokens
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val peakMinutes = (hourlyMinutes.maxOrNull() ?: 0f).roundToInt()
    val maxScale = (hourlyMinutes.maxOrNull() ?: 0f).coerceAtLeast(10f)
    val lateNightTotal = hourlyMinutes.filterIndexed { i, _ -> i <= 4 || i == 23 }.sum().roundToInt()
    val chartSummary = "Hourly usage chart. Peak ${peakMinutes} minutes in an hour. " +
        "Late-night usage between 11 PM and 5 AM: ${lateNightTotal} minutes."

    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = chartSummary },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "11p–5a shaded",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
            )
            if (peakMinutes > 0) {
                Text(
                    "Peak ${fmtMin(peakMinutes)}/hr",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(116.dp),
        ) {
            val slot = size.width / 24f
            val barW = (slot * 0.58f).coerceAtLeast(3f)
            val corner = (barW / 2f).coerceAtMost(5.dp.toPx())

            // Late-night zones: 12a-5a (0..4) and 11p-12a (23)
            drawRoundRect(
                color = tokens.lateNightTint,
                topLeft = Offset.Zero,
                size = Size(slot * 5f, size.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
            drawRoundRect(
                color = tokens.lateNightTint,
                topLeft = Offset(slot * 23f, 0f),
                size = Size(slot, size.height),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )

            // Horizontal midpoint guide + baseline
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            drawLine(
                color = tokens.chartGuide,
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dash,
            )
            drawLine(
                color = tokens.chartGuide,
                start = Offset(0f, size.height - 1.dp.toPx()),
                end = Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )

            hourlyMinutes.forEachIndexed { i, m ->
                val x = i * slot + (slot - barW) / 2f
                val isNight = i <= 4 || i == 23
                if (m <= 0f) {
                    val minH = 2.5.dp.toPx()
                    drawRoundRect(
                        color = tokens.chartTrack,
                        topLeft = Offset(x, size.height - minH),
                        size = Size(barW, minH),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                } else {
                    val h = (size.height * (m / maxScale)).coerceAtLeast(4.dp.toPx())
                    val barColor = if (isNight) tokens.dangerBar else tokens.positiveBar
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12a", "6a", "12p", "6p", "12a").forEach {
                Text(
                    it,
                    color = mutedColor,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LegendItem(color = tokens.positiveBar, label = "Daytime")
            LegendItem(
                color = tokens.dangerBar,
                label = "Late night (11p–5a)",
                tintedBand = tokens.lateNightTint,
            )
        }
    }
}

/** Daily bars of total vs distracting minutes with a dashed goal line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendChart(
    labels: List<String>,
    total: List<Int>,
    distracting: List<Int>,
    goal: Int,
    modifier: Modifier = Modifier,
) {
    val tokens = UnscrollTheme.tokens
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val max = maxOf(total.maxOrNull() ?: 0, goal, 60).toFloat() * 1.12f

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Goal line: ${fmtMin(goal)}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.warning,
                fontWeight = FontWeight.SemiBold,
            )
            val peakTotal = total.maxOrNull() ?: 0
            if (peakTotal > 0) {
                Text(
                    "Max ${fmtMin(peakTotal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(136.dp),
        ) {
            val n = total.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.56f).coerceIn(4.dp.toPx(), 20.dp.toPx())
            val corner = (barW / 2.5f).coerceAtMost(5.dp.toPx())

            drawLine(
                color = tokens.chartGuide,
                start = Offset(0f, size.height - 1.dp.toPx()),
                end = Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
            )

            total.forEachIndexed { i, t ->
                val x = i * slot + (slot - barW) / 2f
                val d = distracting.getOrElse(i) { 0 }
                val ht = size.height * (t / max)
                val hd = size.height * (d / max)
                if (t > 0) {
                    drawRoundRect(
                        color = tokens.chartNeutralBar,
                        topLeft = Offset(x, size.height - ht),
                        size = Size(barW, ht.coerceAtLeast(3.dp.toPx())),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
                if (d > 0) {
                    val overGoal = d > goal
                    val barColor = if (overGoal) tokens.dangerBar else tokens.positiveBar
                    val drawH = hd.coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - drawH),
                        size = Size(barW, drawH),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                    if (overGoal) {
                        // Crisp outline cap helps distinguish over-goal bars beyond hue alone.
                        drawRoundRect(
                            color = tokens.danger,
                            topLeft = Offset(x, size.height - drawH),
                            size = Size(barW, drawH),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }

            val gy = size.height - size.height * (goal / max)
            drawLine(
                color = tokens.warningLine,
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it,
                    color = mutedColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LegendItem(color = tokens.chartNeutralBar, label = "Total")
            LegendItem(color = tokens.positiveBar, label = "Within goal")
            LegendItem(color = tokens.dangerBar, label = "Over goal", outlineColor = tokens.danger)
            DashedLegendItem(color = tokens.warningLine, label = "Goal")
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    tintedBand: Color? = null,
    outlineColor: Color? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(tintedBand ?: color)
                .then(
                    if (outlineColor != null) Modifier.border(1.dp, outlineColor, RoundedCornerShape(3.dp))
                    else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (tintedBand != null) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DashedLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 14.dp, height = 8.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.5.dp.toPx())),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Line chart of daily score (0-100) across days with recorded activity. */
@Composable
fun ScoreTrendChart(
    labels: List<String>,
    scores: List<Int?>,
    modifier: Modifier = Modifier,
) {
    val tokens = UnscrollTheme.tokens
    val surfaceColor = MaterialTheme.colorScheme.surface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val validPairs = scores.mapIndexedNotNull { idx, sc -> sc?.let { idx to it } }

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "0–100 score",
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
            )
            validPairs.lastOrNull()?.let { (_, latest) ->
                Text(
                    "Selected: $latest",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scoreColor(latest, tokens),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.height(132.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("100", "50", "0").forEach { tick ->
                    Text(
                        tick,
                        style = MaterialTheme.typography.labelSmall,
                        color = mutedColor,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Canvas(
                Modifier
                    .weight(1f)
                    .height(132.dp),
            ) {
                val n = scores.size.coerceAtLeast(1)
                val padX = 8.dp.toPx()
                val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                val stepX = if (n > 1) usableW / (n - 1) else 0f
                val padY = 8.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

                val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = padY + usableH * frac
                    drawLine(
                        color = tokens.chartGuide,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (frac == 1f) null else dash,
                    )
                }

                if (validPairs.size >= 2) {
                    val linePath = Path()
                    val fillPath = Path()
                    validPairs.forEachIndexed { idx, (dayIdx, sc) ->
                        val x = padX + dayIdx * stepX
                        val y = padY + usableH * (1f - sc.coerceIn(0, 100) / 100f)
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, padY + usableH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        if (idx == validPairs.lastIndex) {
                            fillPath.lineTo(x, padY + usableH)
                            fillPath.close()
                        }
                    }
                    drawPath(
                        path = fillPath,
                        color = tokens.positiveBar.copy(alpha = 0.14f),
                    )
                    drawPath(
                        path = linePath,
                        color = tokens.positiveBar,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }

                validPairs.forEachIndexed { idx, (dayIdx, sc) ->
                    val x = padX + dayIdx * stepX
                    val y = padY + usableH * (1f - sc.coerceIn(0, 100) / 100f)
                    val ptColor = scoreColor(sc, tokens)
                    val isLast = idx == validPairs.lastIndex
                    val outerR = if (isLast) 6.dp.toPx() else 4.2.dp.toPx()
                    drawCircle(color = surfaceColor, radius = outerR + 1.5.dp.toPx(), center = Offset(x, y))
                    drawCircle(color = ptColor, radius = outerR, center = Offset(x, y))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(28.dp))
            labels.forEach {
                Text(
                    it,
                    color = mutedColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 7-day per-app daily usage bars inside soft recessed tracks. */
@Composable
fun AppHistoryChart(
    labels: List<String>,
    minutes: List<Int>,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = UnscrollTheme.tokens
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val peak = minutes.maxOrNull() ?: 0
    val maxScale = maxOf(peak, 15).toFloat()

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Daily foreground time", style = MaterialTheme.typography.labelSmall, color = mutedColor)
            if (peak > 0) {
                Text("Peak ${fmtMin(peak)}", style = MaterialTheme.typography.labelSmall, color = mutedColor)
            }
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(112.dp),
        ) {
            val n = minutes.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = (slot * 0.44f).coerceIn(8.dp.toPx(), 22.dp.toPx())
            val corner = barW / 2f

            minutes.forEachIndexed { i, m ->
                val x = i * slot + (slot - barW) / 2f
                drawRoundRect(
                    color = tokens.chartTrack,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(corner, corner),
                )
                if (m > 0) {
                    val h = (size.height * (m / maxScale)).coerceAtLeast(barW)
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it,
                    color = mutedColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
