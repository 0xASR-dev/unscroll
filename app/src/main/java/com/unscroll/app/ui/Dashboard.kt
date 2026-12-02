package com.unscroll.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.work.ExistingWorkPolicy
import com.unscroll.app.data.AppSettings
import com.unscroll.app.data.AppUsage
import com.unscroll.app.data.Category
import com.unscroll.app.data.DayStats
import com.unscroll.app.data.DaySummary
import com.unscroll.app.data.HistoryStore
import com.unscroll.app.data.ThemeMode
import com.unscroll.app.data.UsageRepository
import com.unscroll.app.data.hasUsageAccess
import com.unscroll.app.data.startOfDay
import com.unscroll.app.insights.InsightEngine
import com.unscroll.app.insights.Report
import com.unscroll.app.insights.fmtMin
import com.unscroll.app.work.Notifier
import com.unscroll.app.work.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class ScreenData(
    val stats: DayStats,
    val report: Report,
    val trend: List<DaySummary>,
)

private fun load(ctx: Context, dayOffset: Int, goal: Int): ScreenData {
    val repo = UsageRepository(ctx)
    val history = HistoryStore(ctx)
    history.refreshRecent(repo)
    val dayStart = startOfDay(-dayOffset)
    val stats = repo.dayStats(dayStart)
    val report = InsightEngine.build(stats, history.previousDays(dayStart, 7), goal)
    // Last 14 days ending on the selected day.
    val trend = history.previousDays(dayStart, 13) + stats.toSummary()
    return ScreenData(stats, report, trend)
}

@Composable
fun AppRoot(
    resumeTick: Int,
    startDayOffset: Int,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val ctx = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasUsageAccess(ctx)) }
    LaunchedEffect(resumeTick) { hasAccess = hasUsageAccess(ctx) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        if (!hasAccess) {
            PermissionScreen()
        } else {
            Dashboard(
                resumeTick = resumeTick,
                startDayOffset = startDayOffset,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
        }
    }
}

@Composable
private fun PermissionScreen() {
    val ctx = LocalContext.current
    val tokens = UnscrollTheme.tokens
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = safePadding.calculateTopPadding() + 24.dp,
                bottom = safePadding.calculateBottomPadding() + 24.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileRaised(shape = MaterialTheme.shapes.extraLarge, cornerRadius = 26.dp)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrandMark(accent = tokens.brandAccent)
                Column {
                    Text(
                        "Unscroll",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.brandAccent,
                    )
                    Text(
                        "Calm, private screen-time insights",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                "To show your daily insights, Unscroll needs Usage access — the same data Digital " +
                    "Wellbeing uses (which apps you opened and for how long).",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tactileInset(shape = RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    "Everything is calculated on this phone. Nothing is uploaded anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Grant usage access", style = MaterialTheme.typography.labelLarge)
            }
            Text(
                "In the list, tap Unscroll → turn on \"Permit usage access\", then come back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Dashboard(
    resumeTick: Int,
    startDayOffset: Int,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    var dayOffset by remember { mutableIntStateOf(startDayOffset) }
    var goal by remember { mutableIntStateOf(settings.goalMinutes) }
    var data by remember { mutableStateOf<ScreenData?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(dayOffset, resumeTick, goal) {
        data = withContext(Dispatchers.Default) { load(ctx, dayOffset, goal) }
    }

    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val safeTop = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val safeBottom = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val safeHorizontal = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val layoutDir = LocalLayoutDirection.current

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp + safeHorizontal.calculateLeftPadding(layoutDir),
                end = 16.dp + safeHorizontal.calculateRightPadding(layoutDir),
                top = safeTop + 12.dp,
                bottom = safeBottom + 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Header(
                    stats = d.stats,
                    dayOffset = dayOffset,
                    onPrev = { if (dayOffset < 6) dayOffset++ },
                    onNext = { if (dayOffset > 0) dayOffset-- },
                )
            }
            item { HeroCard(d, goal) }
            if (d.stats.totalMinutes == 0) {
                item {
                    Section("No usage yet") {
                        Text(
                            "Nothing recorded for this day yet. Use your phone a bit and check back.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                item { CategoryCard(d.stats) }
                item {
                    Section("Your day, hour by hour") {
                        HourlyChart(d.stats.hourly.map { it / 60_000f })
                    }
                }
                item {
                    GroupHeading("What it means")
                }
                items(d.report.insights) { InsightCard(it.emoji, it.title, it.body) }
                item {
                    GroupHeading("Do this today")
                }
                items(d.report.tips) { TipCard(it.title, it.action, it.benefit) }
                item { TopApps(d.stats.apps.take(12)) }
            }
            item { TrendCard(d.trend, goal) }
            item { ScoreBreakdown(d.report) }
            item {
                SettingsCard(
                    goal = goal,
                    onGoal = { goal = it; settings.goalMinutes = it },
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }
            item {
                Text(
                    "Data comes from Android's usage log and never leaves this phone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                )
            }
        }

        // Keep status bar clock/icons legible while content scrolls edge-to-edge underneath.
        val bg = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .fillMaxWidth()
                .height(safeTop + 10.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(bg.copy(alpha = 0.96f), bg.copy(alpha = 0.78f), Color.Transparent),
                    ),
                ),
        )
    }
}

@Composable
private fun GroupHeading(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(top = 6.dp, start = 4.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(
    stats: DayStats,
    dayOffset: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    val label = when (dayOffset) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(stats.dayStart))
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "Unscroll",
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.brandAccent,
            modifier = Modifier.padding(top = 6.dp, start = 2.dp),
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DayStepButton(
                direction = -1,
                enabled = dayOffset < 6,
                contentDescription = "Previous day",
                onClick = onPrev,
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .tactileInset(
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DayStepButton(
                direction = 1,
                enabled = dayOffset > 0,
                contentDescription = "Next day",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun DayStepButton(
    direction: Int,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val iconColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .tactileRaised(
                shape = CircleShape,
                containerColor = if (enabled) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                cornerRadius = 24.dp,
                elevation = if (enabled) 4.dp else 0.dp,
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(14.dp)) {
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
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun BrandMark(accent: Color, sizeDp: Int = 34) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .tactileInset(shape = RoundedCornerShape((sizeDp / 3).dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size((sizeDp * 0.62f).dp)) {
            val stroke = (sizeDp * 0.085f).dp.toPx()
            drawArc(
                color = accent,
                startAngle = -60f,
                sweepAngle = 290f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            val cx = size.width / 2f
            drawLine(
                color = accent,
                start = Offset(cx, size.height * 0.30f),
                end = Offset(cx, size.height * 0.68f),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val arrow = Path().apply {
                moveTo(cx - size.width * 0.15f, size.height * 0.54f)
                lineTo(cx, size.height * 0.70f)
                lineTo(cx + size.width * 0.15f, size.height * 0.54f)
            }
            drawPath(
                path = arrow,
                color = accent,
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .unscrollCard()
            .padding(16.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun HeroCard(d: ScreenData, goal: Int) {
    val tokens = UnscrollTheme.tokens
    val s = d.stats
    val score = d.report.score
    val ringColor = scoreColor(score, tokens)
    val statusLabel = scoreStatusLabel(score)
    val overGoal = s.distractingMinutes > goal
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .tactileRaised(shape = MaterialTheme.shapes.extraLarge, cornerRadius = 26.dp)
            .padding(18.dp),
    ) {
        val stackVertically = maxWidth < 305.dp || fontScale > 1.35f

        val ringBlock: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "Daily score $score out of 100, $statusLabel"
                },
            ) {
                // Soft neumorphic 3-layer dial: raised outer bezel -> recessed ring track -> raised center disc
                Box(
                    modifier = Modifier
                        .tactileRaised(
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            cornerRadius = 70.dp,
                            elevation = 6.dp,
                        )
                        .padding(6.dp)
                        .tactileInset(
                            shape = CircleShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Ring(score / 100f, ringColor, 114.dp, 11.dp) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .tactileRaised(
                                    shape = CircleShape,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    cornerRadius = 41.dp,
                                    elevation = 4.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "$score",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ringColor,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Text(
                                    "score",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    statusLabel,
                    color = ringColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        val statsBlock: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Screen time", fmtMin(s.totalMinutes), MaterialTheme.colorScheme.onSurface)
                Stat(
                    label = "Distracting / goal",
                    value = "${fmtMin(s.distractingMinutes)} / ${fmtMin(goal)}",
                    color = if (overGoal) tokens.danger else tokens.positive,
                    statusNote = if (overGoal) {
                        "Over by ${fmtMin(s.distractingMinutes - goal)}"
                    } else {
                        "Within goal"
                    },
                )
                Stat("Unlocks", "${s.unlocks}", MaterialTheme.colorScheme.onSurface)
            }
        }

        if (stackVertically) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ringBlock()
                Box(Modifier.fillMaxWidth()) { statsBlock() }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ringBlock()
                Spacer(Modifier.width(18.dp))
                Box(Modifier.weight(1f)) { statsBlock() }
            }
        }
    }
}

@Composable
private fun Stat(
    label: String,
    value: String,
    color: Color,
    statusNote: String? = null,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            value,
            color = color,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
        )
        if (statusNote != null) {
            Text(
                statusNote,
                color = color,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun CategoryCard(s: DayStats) {
    val tokens = UnscrollTheme.tokens
    val cats = Category.entries
        .map { it to s.minutesIn(it) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
    val total = cats.sumOf { it.second }.coerceAtLeast(1)

    Section("Where your time went") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .tactileInset(shape = RoundedCornerShape(7.dp))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        ) {
            cats.forEach { (c, m) ->
                Box(
                    Modifier
                        .weight(m.toFloat() / total)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(categoryColor(c, tokens.isDark)),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { (c, m) ->
                val catColor = categoryColor(c, tokens.isDark)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(catColor),
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            c.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (c.distracting) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Distracting",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        fmtMin(m),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "  ${m * 100 / total}%",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightCard(emoji: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .unscrollCard()
            .padding(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .tactileInset(shape = RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun TipCard(title: String, action: String, benefit: String) {
    val tokens = UnscrollTheme.tokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .unscrollCard(
                containerColor = tokens.tipContainer,
                borderColor = tokens.tipBorder,
            )
            .padding(15.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(tokens.positive),
                contentAlignment = Alignment.Center,
            ) {
                val checkColor = MaterialTheme.colorScheme.onPrimary
                Canvas(Modifier.size(11.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.52f)
                        lineTo(size.width * 0.42f, size.height * 0.78f)
                        lineTo(size.width * 0.84f, size.height * 0.24f)
                    }
                    drawPath(
                        path = path,
                        color = checkColor,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.positive,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            action,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.onTipContainer,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "How it helps: $benefit",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.tipBenefit,
        )
    }
}

@Composable
private fun TopApps(apps: List<AppUsage>) {
    val tokens = UnscrollTheme.tokens
    val max = (apps.firstOrNull()?.millis ?: 1L).toFloat().coerceAtLeast(1f)
    Section("Top apps") {
        apps.forEachIndexed { index, a ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(a.packageName)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            a.label,
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            fmtMin(a.minutes),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(tokens.chartTrack),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((a.millis / max).coerceIn(0.03f, 1f))
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(categoryColor(a.category, tokens.isDark)),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${a.category.label} · ${a.opens} opens",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val ctx = LocalContext.current
    val bmp: ImageBitmap? = remember(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (bmp != null) {
        Image(
            bmp,
            contentDescription = null,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

@Composable
private fun TrendCard(trend: List<DaySummary>, goal: Int) {
    if (trend.size < 2) return
    val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
    Section("Last ${trend.size} days") {
        TrendChart(
            labels = trend.map { fmt.format(Date(it.dayStart)) },
            total = trend.map { it.totalMinutes },
            distracting = trend.map { it.distractingMinutes },
            goal = goal,
        )
        Spacer(Modifier.height(10.dp))
        val daysOnGoal = trend.count { it.totalMinutes > 0 && it.distractingMinutes <= goal }
        val withData = trend.count { it.totalMinutes > 0 }
        Text(
            "Within goal on $daysOnGoal of $withData days with activity.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ScoreBreakdown(r: Report) {
    val tokens = UnscrollTheme.tokens
    Section("How the score is calculated") {
        Text(
            "Starts at 100, minus:",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            r.parts.forEach {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        it.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (it.penalty == 0) "0 pts" else "−${it.penalty} pts",
                        color = if (it.penalty == 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            tokens.danger
                        },
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCard(
    goal: Int,
    onGoal: (Int) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val scope = rememberCoroutineScope()
    var goalSlider by remember(goal) { mutableFloatStateOf(goal.toFloat()) }
    var hour by remember { mutableFloatStateOf(settings.reminderHour.toFloat()) }

    Section("Settings") {
        // Appearance control
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Appearance",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    when (themeMode) {
                        ThemeMode.SYSTEM -> "Follows device"
                        ThemeMode.LIGHT -> "Always light"
                        ThemeMode.DARK -> "Always dark"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppearanceSelector(
                selected = themeMode,
                onSelect = onThemeModeChange,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 14.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        // Daily distraction goal
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Daily goal (social + video + games)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            ValuePill(fmtMin(goalSlider.toInt()))
        }
        Slider(
            value = goalSlider,
            onValueChange = { goalSlider = it },
            onValueChangeFinished = { onGoal((goalSlider / 15).toInt() * 15) },
            valueRange = 30f..300f,
            steps = 17,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("30m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("5h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(12.dp))

        // Morning report schedule
        val h = hour.toInt()
        val timeText = "${if (h == 12) 12 else h % 12}:00 ${if (h < 12) "AM" else "PM"}"
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Morning report",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            ValuePill(timeText)
        }
        Slider(
            value = hour,
            onValueChange = { hour = it },
            onValueChangeFinished = {
                settings.reminderHour = hour.toInt()
                ReminderScheduler.schedule(ctx, ExistingWorkPolicy.REPLACE)
            },
            valueRange = 5f..12f,
            steps = 6,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("5 AM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("12 PM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) { Notifier.sendYesterdayReport(ctx) }
                        if (!ok) Toast.makeText(ctx, "Allow notifications for Unscroll first", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Test morning report")
            }
            OutlinedButton(
                onClick = {
                    ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Battery settings")
            }
        }

        Text(
            "On Xiaomi/Realme/Oppo/Vivo phones, allow Autostart and set battery to \"No restrictions\" " +
                "for Unscroll, or the morning report may be delayed.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun AppearanceSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileInset(shape = RoundedCornerShape(16.dp))
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeMode.entries.forEach { mode ->
            val isSelected = mode == selected
            val itemShape = RoundedCornerShape(12.dp)
            val baseMod = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .then(
                    if (isSelected) {
                        Modifier.tactileRaised(
                            shape = itemShape,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.takeIf { !tokens.isDark }
                                ?: MaterialTheme.colorScheme.surfaceContainerHigh,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            cornerRadius = 12.dp,
                            elevation = 3.dp,
                        )
                    } else {
                        Modifier.clip(itemShape)
                    },
                )
                .selectable(
                    selected = isSelected,
                    onClick = { onSelect(mode) },
                    role = Role.RadioButton,
                )
                .padding(horizontal = 6.dp, vertical = 10.dp)

            Column(
                modifier = baseMod,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                if (isSelected) {
                    Spacer(Modifier.height(3.dp))
                    Box(
                        Modifier
                            .width(18.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun ValuePill(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}
