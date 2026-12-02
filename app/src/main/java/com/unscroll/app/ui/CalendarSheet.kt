package com.unscroll.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.unscroll.app.data.HistoryStore
import com.unscroll.app.data.startOfDay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class MonthCell(
    val dayOfMonth: Int,
    val dayStart: Long,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthCalendarDialog(
    selectedDayStart: Long,
    todayStart: Long,
    goalMinutes: Int,
    historyStore: HistoryStore,
    onSelectDay: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    val initialCal = remember(selectedDayStart) {
        Calendar.getInstance().apply { timeInMillis = selectedDayStart }
    }
    val todayCal = remember(todayStart) {
        Calendar.getInstance().apply { timeInMillis = todayStart }
    }

    var displayYear by remember(selectedDayStart) { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by remember(selectedDayStart) { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val todayYear = todayCal.get(Calendar.YEAR)
    val todayMonth = todayCal.get(Calendar.MONTH)
    val canGoNext = displayYear < todayYear || (displayYear == todayYear && displayMonth < todayMonth)

    val monthMeta = remember(displayYear, displayMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDayOfWeek = cal.firstDayOfWeek
        val leadingEmpty = (cal.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = (1..daysInMonth).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            MonthCell(dayOfMonth = day, dayStart = cal.timeInMillis)
        }
        val title = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(cells.first().dayStart))

        val dayFmt = SimpleDateFormat("EEEEE", Locale.getDefault())
        val weekdayLabels = (0..6).map { offset ->
            val wCal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_WEEK, ((firstDayOfWeek - 1 + offset) % 7) + 1)
            }
            dayFmt.format(wCal.time)
        }
        Triple(title, leadingEmpty, Pair(cells, weekdayLabels))
    }

    val monthTitle = monthMeta.first
    val leadingEmpty = monthMeta.second
    val cells = monthMeta.third.first
    val weekdayLabels = monthMeta.third.second

    val summaries = remember(displayYear, displayMonth) {
        historyStore.getForDays(cells.map { it.dayStart })
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileRaised(
                    shape = MaterialTheme.shapes.extraLarge,
                    containerColor = MaterialTheme.colorScheme.surface,
                    cornerRadius = 26.dp,
                    elevation = 10.dp,
                )
                .padding(18.dp),
        ) {
            // Month navigation header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MonthStepButton(
                    direction = -1,
                    enabled = true,
                    contentDescription = "Previous month",
                    onClick = {
                        if (displayMonth == 0) {
                            displayMonth = 11
                            displayYear -= 1
                        } else {
                            displayMonth -= 1
                        }
                    },
                )
                Text(
                    monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MonthStepButton(
                    direction = 1,
                    enabled = canGoNext,
                    contentDescription = "Next month",
                    onClick = {
                        if (displayMonth == 11) {
                            displayMonth = 0
                            displayYear += 1
                        } else {
                            displayMonth += 1
                        }
                    },
                )
            }

            Spacer(Modifier.height(12.dp))

            // Weekday header
            Row(Modifier.fillMaxWidth()) {
                weekdayLabels.forEach { label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Calendar grid
            val totalSlots = leadingEmpty + cells.size
            val rows = (totalSlots + 6) / 7
            val dateDescFmt = remember { SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()) }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        for (c in 0..6) {
                            val idx = r * 7 + c - leadingEmpty
                            if (idx !in cells.indices) {
                                Spacer(Modifier.weight(1f).height(44.dp))
                            } else {
                                val cell = cells[idx]
                                val isFuture = cell.dayStart > todayStart
                                val isSelected = cell.dayStart == selectedDayStart
                                val isToday = cell.dayStart == todayStart
                                val summary = summaries[cell.dayStart]
                                val hasData = summary != null && summary.totalMinutes > 0
                                val withinGoal = hasData && summary!!.distractingMinutes <= goalMinutes

                                val statusText = when {
                                    isFuture -> "future date"
                                    hasData && withinGoal -> "within goal"
                                    hasData -> "over goal"
                                    else -> "no saved summary"
                                }
                                val cellDesc = "${dateDescFmt.format(Date(cell.dayStart))}, $statusText"

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(
                                            when {
                                                isSelected -> Modifier.background(MaterialTheme.colorScheme.primary)
                                                isToday -> Modifier.border(
                                                    1.5.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(12.dp),
                                                )
                                                else -> Modifier
                                            },
                                        )
                                        .clickable(
                                            enabled = !isFuture,
                                            role = Role.Button,
                                            onClick = { onSelectDay(cell.dayStart) },
                                        )
                                        .semantics { contentDescription = cellDesc },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "${cell.dayOfMonth}",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isFuture -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                                                isToday -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        if (hasData && !isFuture) {
                                            Box(
                                                Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                                            withinGoal -> tokens.positive
                                                            else -> tokens.danger
                                                        },
                                                    ),
                                            )
                                        } else {
                                            Spacer(Modifier.height(5.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Legend
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(tokens.positive))
                    Spacer(Modifier.width(5.dp))
                    Text("Within goal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(tokens.danger))
                    Spacer(Modifier.width(5.dp))
                    Text("Over goal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Quick jump actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSelectDay(startOfDay(0)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    ) {
                        Text("Today")
                    }
                    OutlinedButton(
                        onClick = { onSelectDay(startOfDay(-1)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                    ) {
                        Text("Yesterday")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun MonthStepButton(
    direction: Int,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val iconColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .tactileInset(shape = CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(13.dp)) {
            val path = Path()
            if (direction < 0) {
                path.moveTo(size.width * 0.68f, size.height * 0.18f)
                path.lineTo(size.width * 0.30f, size.height * 0.50f)
                path.lineTo(size.width * 0.68f, size.height * 0.82f)
            } else {
                path.moveTo(size.width * 0.32f, size.height * 0.18f)
                path.lineTo(size.width * 0.70f, size.height * 0.50f)
                path.lineTo(size.width * 0.32f, size.height * 0.82f)
            }
            drawPath(
                path = path,
                color = iconColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
