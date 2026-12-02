package com.unscroll.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.unscroll.app.data.AppSettings
import com.unscroll.app.data.AppUsage
import com.unscroll.app.data.Category
import com.unscroll.app.data.DayStats
import com.unscroll.app.data.DaySummary
import com.unscroll.app.data.HistoryStore
import com.unscroll.app.data.ThemeMode
import com.unscroll.app.data.UsageRepository
import com.unscroll.app.data.hasUsageAccess
import com.unscroll.app.data.nextDayStart
import com.unscroll.app.data.startOfDay
import com.unscroll.app.insights.InsightEngine
import com.unscroll.app.insights.Report
import com.unscroll.app.insights.ScorePart
import com.unscroll.app.insights.fmtMin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AppTab(val label: String) {
    OVERVIEW("Overview"),
    INSIGHTS("Insights"),
    APPS("Apps"),
    SETTINGS("Settings"),
}

class ScreenData(
    val stats: DayStats,
    val report: Report?,
    val effectiveSummary: DaySummary?,
    val score: Int?,
    val scoreParts: List<ScorePart>?,
    val trend: List<DaySummary>,
)

private fun shiftDay(dayStart: Long, deltaDays: Int): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = dayStart
    c.add(Calendar.DAY_OF_YEAR, deltaDays)
    return c.timeInMillis
}

private fun load(
    ctx: Context,
    dayStart: Long,
    todayStart: Long,
    goal: Int,
): ScreenData {
    val history = HistoryStore(ctx)
    val stats = if (dayStart >= todayStart) {
        UsageRepository(ctx).dayStats(dayStart)
    } else {
        history.getDayStats(dayStart) ?: UsageRepository(ctx).dayStats(dayStart).also { live ->
            if (live.totalMinutes > 0) history.saveDayStats(live)
        }
    }
    val saved = history.get(dayStart)
    val hasLive = stats.totalMinutes > 0
    val effectiveSummary = when {
        hasLive -> stats.toSummary()
        saved != null && saved.totalMinutes > 0 -> saved
        else -> null
    }
    val previous = history.previousDays(dayStart, 7)
    val report = if (hasLive) InsightEngine.build(stats, previous, goal) else null
    val scoreParts = when {
        report != null -> report.parts
        effectiveSummary != null -> InsightEngine.scoreParts(
            effectiveSummary.totalMinutes,
            effectiveSummary.distractingMinutes,
            effectiveSummary.unlocks,
            effectiveSummary.lateNightMinutes,
            goal,
        )
        else -> null
    }
    val score = when {
        report != null -> report.score
        scoreParts != null -> (100 - scoreParts.sumOf { it.penalty }).coerceIn(0, 100)
        else -> null
    }
    // Last 14 days ending on the selected day.
    val trend = history.previousDays(dayStart, 13) + (effectiveSummary ?: stats.toSummary())
    return ScreenData(
        stats = stats,
        report = report,
        effectiveSummary = effectiveSummary,
        score = score,
        scoreParts = scoreParts,
        trend = trend,
    )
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
            DashboardShell(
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
private fun DashboardShell(
    resumeTick: Int,
    startDayOffset: Int,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val historyStore = remember { HistoryStore(ctx) }
    var todayStart by remember { mutableLongStateOf(startOfDay(0)) }
    var selectedDayStart by rememberSaveable { mutableLongStateOf(startOfDay(-startDayOffset)) }
    var activeTab by rememberSaveable { mutableStateOf(AppTab.OVERVIEW) }
    var selectedAppPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var goal by remember { mutableIntStateOf(settings.goalMinutes) }
    var syncTick by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<ScreenData?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(resumeTick) {
        todayStart = startOfDay(0)
        if (selectedDayStart > todayStart) selectedDayStart = todayStart
        withContext(Dispatchers.Default) {
            historyStore.refreshRecent(UsageRepository(ctx))
        }
        syncTick++
    }
    LaunchedEffect(selectedDayStart, resumeTick, syncTick, goal) {
        data = withContext(Dispatchers.Default) { load(ctx, selectedDayStart, todayStart, goal) }
    }

    BackHandler(enabled = selectedAppPkg != null || activeTab != AppTab.OVERVIEW) {
        if (selectedAppPkg != null) {
            selectedAppPkg = null
        } else {
            activeTab = AppTab.OVERVIEW
        }
    }

    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val safeTop = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val safeHorizontal = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).asPaddingValues()
    val layoutDir = LocalLayoutDirection.current

    val onPrevDay = {
        selectedDayStart = shiftDay(selectedDayStart, -1)
    }
    val onNextDay = {
        val next = nextDayStart(selectedDayStart)
        if (next <= todayStart) selectedDayStart = next
    }
    val onJumpToday = {
        selectedDayStart = todayStart
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (selectedAppPkg == null) {
                UnscrollBottomBar(
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                )
            }
        },
    ) { innerPadding ->
        val screenPadding = PaddingValues(
            start = 16.dp + safeHorizontal.calculateLeftPadding(layoutDir),
            end = 16.dp + safeHorizontal.calculateRightPadding(layoutDir),
            top = safeTop + 12.dp,
            bottom = innerPadding.calculateBottomPadding() + 18.dp,
        )

        Box(Modifier.fillMaxSize()) {
            val detailPkg = selectedAppPkg
            if (detailPkg != null) {
                val initialApp = d.stats.apps.find { it.packageName == detailPkg }
                val dayTotal = d.effectiveSummary?.totalMinutes ?: d.stats.totalMinutes
                AppDetailScreen(
                    packageName = detailPkg,
                    initialApp = initialApp,
                    selectedDayStart = selectedDayStart,
                    dayTotalMinutes = dayTotal,
                    contentPadding = screenPadding,
                    onBack = { selectedAppPkg = null },
                    onOpenCalendar = { showCalendar = true },
                )
            } else {
                when (activeTab) {
                    AppTab.OVERVIEW -> OverviewScreen(
                        data = d,
                        goal = goal,
                        selectedDayStart = selectedDayStart,
                        todayStart = todayStart,
                        contentPadding = screenPadding,
                        onPrevDay = onPrevDay,
                        onNextDay = onNextDay,
                        onOpenCalendar = { showCalendar = true },
                        onJumpToday = onJumpToday,
                        onOpenInsights = { activeTab = AppTab.INSIGHTS },
                        onOpenApps = { activeTab = AppTab.APPS },
                        onSelectApp = { selectedAppPkg = it.packageName },
                    )
                    AppTab.INSIGHTS -> InsightsScreen(
                        data = d,
                        goal = goal,
                        selectedDayStart = selectedDayStart,
                        todayStart = todayStart,
                        contentPadding = screenPadding,
                        onPrevDay = onPrevDay,
                        onNextDay = onNextDay,
                        onOpenCalendar = { showCalendar = true },
                        onJumpToday = onJumpToday,
                    )
                    AppTab.APPS -> AppsScreen(
                        data = d,
                        selectedDayStart = selectedDayStart,
                        todayStart = todayStart,
                        contentPadding = screenPadding,
                        onPrevDay = onPrevDay,
                        onNextDay = onNextDay,
                        onOpenCalendar = { showCalendar = true },
                        onJumpToday = onJumpToday,
                        onSelectApp = { selectedAppPkg = it.packageName },
                    )
                    AppTab.SETTINGS -> SettingsScreen(
                        goal = goal,
                        onGoal = { goal = it; settings.goalMinutes = it },
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        contentPadding = screenPadding,
                    )
                }
            }

            // Opaque status-bar backdrop + soft fade keeps clock/icons crisp while scrolling.
            val bg = MaterialTheme.colorScheme.background
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(safeTop)
                        .background(bg),
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(Brush.verticalGradient(listOf(bg, Color.Transparent))),
                )
            }
        }
    }

    if (showCalendar) {
        MonthCalendarDialog(
            selectedDayStart = selectedDayStart,
            todayStart = todayStart,
            goalMinutes = goal,
            historyStore = historyStore,
            onSelectDay = { day ->
                selectedDayStart = day
                showCalendar = false
            },
            onDismiss = { showCalendar = false },
        )
    }
}

@Composable
private fun OverviewScreen(
    data: ScreenData,
    goal: Int,
    selectedDayStart: Long,
    todayStart: Long,
    contentPadding: PaddingValues,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenCalendar: () -> Unit,
    onJumpToday: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenApps: () -> Unit,
    onSelectApp: (AppUsage) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateHeader(
                title = "Unscroll",
                selectedDayStart = selectedDayStart,
                todayStart = todayStart,
                isBrandTitle = true,
                onPrev = onPrevDay,
                onNext = onNextDay,
                onOpenCalendar = onOpenCalendar,
            )
        }

        val summary = data.effectiveSummary
        val score = data.score
        if (summary != null && score != null) {
            item { HeroCard(summary = summary, score = score, goal = goal) }
        }

        if (data.stats.totalMinutes > 0) {
            item { CategoryCard(data.stats) }
            item {
                Section("Your day, hour by hour") {
                    HourlyChart(data.stats.hourly.map { it / 60_000f })
                }
            }
            data.report?.let { report ->
                item {
                    HighlightsPreviewCard(
                        report = report,
                        onOpenInsights = onOpenInsights,
                    )
                }
            }
            if (data.stats.apps.isNotEmpty()) {
                item {
                    TopAppsPreviewCard(
                        apps = data.stats.apps,
                        onSelectApp = onSelectApp,
                        onOpenApps = onOpenApps,
                    )
                }
            }
        } else if (summary != null && summary.totalMinutes > 0) {
            item {
                SavedSummaryBanner(
                    summary = summary,
                    goal = goal,
                    onJumpToday = onJumpToday,
                )
            }
            item { TrendCard(data.trend, goal) }
        } else {
            item {
                EmptyDayCard(
                    onJumpToday = onJumpToday,
                    onOpenCalendar = onOpenCalendar,
                )
            }
        }
    }
}

@Composable
private fun UnscrollBottomBar(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
) {
    val navPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = navPadding + 6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val isSelected = tab == activeTab
                val itemColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .then(
                            if (isSelected) {
                                Modifier
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                                        RoundedCornerShape(16.dp),
                                    )
                            } else {
                                Modifier
                            },
                        )
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectTab(tab) },
                        )
                        .semantics { selected = isSelected }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    NavTabIcon(tab = tab, tint = itemColor)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = itemColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavTabIcon(tab: AppTab, tint: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        when (tab) {
            AppTab.OVERVIEW -> {
                val r = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                val cell = size.width * 0.36f
                val gap = size.width - cell * 2f
                drawRoundRect(tint, Offset.Zero, Size(cell, cell), r, style = Stroke(stroke))
                drawRoundRect(tint, Offset(cell + gap, 0f), Size(cell, cell), r, style = Stroke(stroke))
                drawRoundRect(tint, Offset(0f, cell + gap), Size(cell, cell), r, style = Stroke(stroke))
                drawRoundRect(tint, Offset(cell + gap, cell + gap), Size(cell, cell), r, style = Stroke(stroke))
            }
            AppTab.INSIGHTS -> {
                val p = Path().apply {
                    moveTo(size.width * 0.08f, size.height * 0.72f)
                    lineTo(size.width * 0.36f, size.height * 0.44f)
                    lineTo(size.width * 0.60f, size.height * 0.60f)
                    lineTo(size.width * 0.92f, size.height * 0.24f)
                }
                drawPath(p, tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(tint, radius = 2.dp.toPx(), center = Offset(size.width * 0.92f, size.height * 0.24f))
            }
            AppTab.APPS -> {
                val h = size.height * 0.16f
                val r = CornerRadius(h / 2f, h / 2f)
                drawRoundRect(tint, Offset(0f, size.height * 0.14f), Size(size.width * 0.92f, h), r)
                drawRoundRect(tint, Offset(0f, size.height * 0.44f), Size(size.width * 0.68f, h), r)
                drawRoundRect(tint, Offset(0f, size.height * 0.74f), Size(size.width * 0.46f, h), r)
            }
            AppTab.SETTINGS -> {
                val y1 = size.height * 0.30f
                val y2 = size.height * 0.70f
                drawLine(tint, Offset(0f, y1), Offset(size.width, y1), stroke, cap = StrokeCap.Round)
                drawCircle(tint, 3.dp.toPx(), Offset(size.width * 0.34f, y1))
                drawLine(tint, Offset(0f, y2), Offset(size.width, y2), stroke, cap = StrokeCap.Round)
                drawCircle(tint, 3.dp.toPx(), Offset(size.width * 0.68f, y2))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DateHeader(
    title: String,
    selectedDayStart: Long,
    todayStart: Long,
    isBrandTitle: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    val yesterdayStart = remember(todayStart) { shiftDay(todayStart, -1) }
    val label = when (selectedDayStart) {
        todayStart -> "Today"
        yesterdayStart -> "Yesterday"
        else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(selectedDayStart))
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = if (isBrandTitle) tokens.brandAccent else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(top = 6.dp, start = 2.dp)
                .semantics { heading() },
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DayStepButton(
                direction = -1,
                enabled = true,
                contentDescription = "Previous day",
                onClick = onPrev,
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .tactileInset(
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    )
                    .clickable(role = Role.Button, onClick = onOpenCalendar)
                    .semantics { contentDescription = "Selected date $label. Tap to open calendar" }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CalendarSmallIcon(tint = MaterialTheme.colorScheme.primary)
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
                enabled = selectedDayStart < todayStart,
                contentDescription = "Next day",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun CalendarSmallIcon(tint: Color) {
    Canvas(Modifier.size(14.dp)) {
        val stroke = 1.5.dp.toPx()
        val top = size.height * 0.18f
        drawRoundRect(
            color = tint,
            topLeft = Offset(0f, top),
            size = Size(size.width, size.height - top),
            cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
            style = Stroke(stroke),
        )
        drawLine(tint, Offset(0f, size.height * 0.45f), Offset(size.width, size.height * 0.45f), stroke)
        drawLine(tint, Offset(size.width * 0.30f, 0f), Offset(size.width * 0.30f, top + 1.dp.toPx()), stroke, StrokeCap.Round)
        drawLine(tint, Offset(size.width * 0.70f, 0f), Offset(size.width * 0.70f, top + 1.dp.toPx()), stroke, StrokeCap.Round)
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
fun GroupHeading(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(top = 4.dp, start = 4.dp)
            .semantics { heading() },
    )
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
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
private fun HeroCard(summary: DaySummary, score: Int, goal: Int) {
    val tokens = UnscrollTheme.tokens
    val ringColor = scoreColor(score, tokens)
    val statusLabel = scoreStatusLabel(score)
    val overGoal = summary.distractingMinutes > goal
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
                Stat("Screen time", fmtMin(summary.totalMinutes), MaterialTheme.colorScheme.onSurface)
                Stat(
                    label = "Distracting / goal",
                    value = "${fmtMin(summary.distractingMinutes)} / ${fmtMin(goal)}",
                    color = if (overGoal) tokens.danger else tokens.positive,
                    statusNote = if (overGoal) {
                        "Over by ${fmtMin(summary.distractingMinutes - goal)}"
                    } else {
                        "Within goal"
                    },
                )
                Stat("Unlocks", "${summary.unlocks}", MaterialTheme.colorScheme.onSurface)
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
private fun HighlightsPreviewCard(
    report: Report,
    onOpenInsights: () -> Unit,
) {
    val topInsight = report.insights.firstOrNull()
    val topTip = report.tips.firstOrNull()
    if (topInsight == null && topTip == null) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, start = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Highlights",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            TextButton(
                onClick = onOpenInsights,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("All insights & trends")
            }
        }
        if (topInsight != null) {
            InsightCard(topInsight.emoji, topInsight.title, topInsight.body)
        }
        if (topTip != null) {
            TipCard(topTip.title, topTip.action, topTip.benefit)
        }
    }
}

@Composable
private fun TopAppsPreviewCard(
    apps: List<AppUsage>,
    onSelectApp: (AppUsage) -> Unit,
    onOpenApps: () -> Unit,
) {
    val preview = apps.take(4)
    val maxMillis = (apps.firstOrNull()?.millis ?: 1L).toFloat().coerceAtLeast(1f)
    Section("Top apps") {
        preview.forEachIndexed { index, app ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                )
            }
            AppUsageRow(
                app = app,
                maxMillis = maxMillis,
                onClick = { onSelectApp(app) },
            )
        }
        if (apps.size > preview.size) {
            Spacer(Modifier.height(10.dp))
            TextButton(
                onClick = onOpenApps,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
            ) {
                Text("See all ${apps.size} apps")
            }
        }
    }
}

@Composable
fun InsightCard(emoji: String, title: String, body: String) {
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
fun TipCard(title: String, action: String, benefit: String) {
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
fun AppUsageRow(
    app: AppUsage,
    maxMillis: Float,
    onClick: () -> Unit,
) {
    val tokens = UnscrollTheme.tokens
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(pkg = app.packageName, sizeDp = 38)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.label,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    fmtMin(app.minutes),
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
                        .fillMaxWidth((app.millis / maxMillis).coerceIn(0.03f, 1f))
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(categoryColor(app.category, tokens.isDark)),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "${app.category.label} · ${app.opens} opens",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
fun AppIcon(pkg: String, sizeDp: Int = 38) {
    val ctx = LocalContext.current
    val bmp: ImageBitmap? = remember(pkg) {
        try {
            ctx.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (bmp != null) {
        Image(
            bmp,
            contentDescription = null,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape((sizeDp * 0.26f).dp)),
        )
    } else {
        Box(
            Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape((sizeDp * 0.26f).dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
    }
}

@Composable
fun TrendCard(trend: List<DaySummary>, goal: Int) {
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
fun ValuePill(text: String) {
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
