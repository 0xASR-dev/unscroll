package com.unscroll.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Fitness-style progress ring. */
@Composable
fun Ring(progress: Float, color: Color, size: Dp, stroke: Dp, content: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val tl = Offset(sw / 2, sw / 2)
            drawArc(CardHi, 0f, 360f, false, tl, arcSize, style = Stroke(sw))
            drawArc(
                color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** 24 bars, one per hour of the day. */
@Composable
fun HourlyChart(hourlyMinutes: List<Float>, modifier: Modifier = Modifier) {
    val max = (hourlyMinutes.maxOrNull() ?: 0f).coerceAtLeast(10f)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val slot = size.width / 24f
            val barW = slot * 0.62f
            hourlyMinutes.forEachIndexed { i, m ->
                val h = size.height * (m / max)
                val night = i <= 4 || i == 23
                drawRoundRect(
                    color = if (night && m > 0f) Coral else Mint,
                    topLeft = Offset(i * slot + (slot - barW) / 2, size.height - h),
                    size = Size(barW, h.coerceAtLeast(2f)),
                    cornerRadius = CornerRadius(4f, 4f),
                    alpha = if (m > 0f) 1f else 0.25f,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12a", "6a", "12p", "6p", "12a").forEach {
                Text(it, color = Muted, fontSize = 11.sp)
            }
        }
    }
}

/** Daily bars of total vs distracting minutes with a dashed goal line. */
@Composable
fun TrendChart(
    labels: List<String>,
    total: List<Int>,
    distracting: List<Int>,
    goal: Int,
    modifier: Modifier = Modifier,
) {
    val max = maxOf(total.maxOrNull() ?: 0, goal, 60).toFloat() * 1.1f
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            val n = total.size.coerceAtLeast(1)
            val slot = size.width / n
            val barW = slot * 0.55f
            total.forEachIndexed { i, t ->
                val x = i * slot + (slot - barW) / 2
                val ht = size.height * t / max
                val hd = size.height * distracting[i] / max
                drawRoundRect(CardHi, Offset(x, size.height - ht), Size(barW, ht), CornerRadius(5f, 5f))
                drawRoundRect(
                    if (distracting[i] > goal) Coral else Mint,
                    Offset(x, size.height - hd), Size(barW, hd), CornerRadius(5f, 5f)
                )
            }
            val gy = size.height - size.height * goal / max
            drawLine(
                Amber, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach {
                Text(
                    it, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}
