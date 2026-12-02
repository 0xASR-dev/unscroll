package com.unscroll.app.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.ExistingWorkPolicy
import com.unscroll.app.data.AppSettings
import com.unscroll.app.data.AppUsage
import com.unscroll.app.data.Category
import com.unscroll.app.data.DaySummary
import com.unscroll.app.data.HistoryStore
import com.unscroll.app.data.ThemeMode
import com.unscroll.app.data.UsageRepository
import com.unscroll.app.data.startOfDay
import com.unscroll.app.insights.InsightEngine
import com.unscroll.app.insights.ScorePart
import com.unscroll.app.insights.fmtMin
import com.unscroll.app.work.Notifier
import com.unscroll.app.work.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class InsightsSubTab(val label: String) {
    SUMMARY("Summary"),
    TRENDS("Trends"),
    SCORE("Score"),
}

private enum class AppFilter(val label: String) {
    ALL("All"),
    DISTRACTING("Distracting"),
    OTHER("Other"),
}

private enum class AppSort(val label: String) {
    TIME("Most time"),
    OPENS("Most opens"),
}

@Composable
fun InsightsScreen(
    data: ScreenData,
    goal: Int,
    selectedDayStart: Long,
    todayStart: Long,
    contentPadding: PaddingValues,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenCalendar: () -> Unit,
    onJumpToday: () -> Unit,
) {
    var subTab by rememberSaveable { mutableStateOf(InsightsSubTab.SUMMARY) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateHeader(
                title = "Insights",
                selectedDayStart = selectedDayStart,
                todayStart = todayStart,
                isBrandTitle = false,
                onPrev = onPrevDay,
                onNext = onNextDay,
                onOpenCalendar = onOpenCalendar,
            )
        }

        item {
            SegmentedSelector(
                items = InsightsSubTab.entries,
                selected = subTab,
                labelOf = { it.label },
                onSelect = { subTab = it },
            )
        }

        when (subTab) {
            InsightsSubTab.SUMMARY -> {
                val report = data.report
                if (report != null) {
                    if (report.insights.isNotEmpty()) {
                        item { GroupHeading("What it means") }
                        items(report.insights) { InsightCard(it.emoji, it.title, it.body) }
                    }
                    if (report.tips.isNotEmpty()) {
                        item { GroupHeading("Do this today") }
                        items(report.tips) { TipCard(it.title, it.action, it.benefit) }
                    }
                } else if (data.effectiveSummary != null && data.effectiveSummary.totalMinutes > 0) {
                    item {
                        SavedSummaryBanner(
                            summary = data.effectiveSummary,
                            goal = goal,
                            onJumpToday = onJumpToday,
                        )
                    }
                } else {
                    item { EmptyDayCard(onJumpToday = onJumpToday, onOpenCalendar = onOpenCalendar) }
                }
            }

            InsightsSubTab.TRENDS -> {
                item { ScoreTrendCard(trend = data.trend, goal = goal) }
                item { TrendCard(trend = data.trend, goal = goal) }
            }

            InsightsSubTab.SCORE -> {
                val score = data.score
                val parts = data.scoreParts
                if (score != null && parts != null) {
                    item { ScoreSummaryCard(score = score) }
                    item { ScoreBreakdownCard(parts = parts) }
                } else {
                    item { EmptyDayCard(onJumpToday = onJumpToday, onOpenCalendar = onOpenCalendar) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    data: ScreenData,
    selectedDayStart: Long,
    todayStart: Long,
    contentPadding: PaddingValues,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenCalendar: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectApp: (AppUsage) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf(AppFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(AppSort.TIME) }
    var categoryFilter by rememberSaveable { mutableStateOf<Category?>(null) }

    val apps = data.stats.apps
    val categoriesPresent = remember(apps) {
        apps.map { it.category }.distinct()
    }
    val filteredApps = remember(apps, filter, categoryFilter, sort) {
        val base = apps.filter { app ->
            when {
                categoryFilter != null -> app.category == categoryFilter
                filter == AppFilter.DISTRACTING -> app.category.distracting
                filter == AppFilter.OTHER -> !app.category.distracting
                else -> true
            }
        }
        when (sort) {
            AppSort.TIME -> base.sortedByDescending { it.millis }
            AppSort.OPENS -> base.sortedByDescending { it.opens }
        }
    }

    val maxMillis = (apps.maxOfOrNull { it.millis } ?: 1L).toFloat().coerceAtLeast(1f)
    val totalOpens = apps.sumOf { it.opens }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            DateHeader(
                title = "Apps",
                selectedDayStart = selectedDayStart,
                todayStart = todayStart,
                isBrandTitle = false,
                onPrev = onPrevDay,
                onNext = onNextDay,
                onOpenCalendar = onOpenCalendar,
            )
        }

        if (apps.isEmpty()) {
            if (data.effectiveSummary != null && data.effectiveSummary.totalMinutes > 0) {
                item {
                    Section("Per-app history expired") {
                        Text(
                            "Android only keeps detailed app-by-app event logs for about 7 days. " +
                                "Saved total for this day: ${fmtMin(data.effectiveSummary.totalMinutes)}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onJumpToday,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Go to Today")
                        }
                    }
                }
            } else {
                item { EmptyDayCard(onJumpToday = onJumpToday, onOpenCalendar = onOpenCalendar) }
            }
            return@LazyColumn
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .unscrollCard()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "${apps.size} apps tracked",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "$totalOpens total opens · Tap any app for details",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { sort = if (sort == AppSort.TIME) AppSort.OPENS else AppSort.TIME },
                    modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                ) {
                    Text(sort.label)
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppFilter.entries.forEach { f ->
                    val selected = categoryFilter == null && filter == f
                    FilterChipPill(
                        label = f.label,
                        selected = selected,
                        onClick = {
                            categoryFilter = null
                            filter = f
                        },
                    )
                }
                categoriesPresent.forEach { cat ->
                    val selected = categoryFilter == cat
                    FilterChipPill(
                        label = cat.label,
                        selected = selected,
                        onClick = {
                            categoryFilter = if (selected) null else cat
                        },
                    )
                }
            }
        }

        item {
            Section(
                if (filteredApps.size == apps.size) "All apps (${apps.size})"
                else "Filtered apps (${filteredApps.size})",
            ) {
                if (filteredApps.isEmpty()) {
                    Text(
                        "No apps match this filter for the selected day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    filteredApps.forEachIndexed { index, app ->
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
                }
            }
        }
    }
}

private class AppDetailHistory(
    val labels: List<String>,
    val minutes: List<Int>,
)

@Composable
fun AppDetailScreen(
    packageName: String,
    initialApp: AppUsage?,
    selectedDayStart: Long,
    dayTotalMinutes: Int,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val ctx = LocalContext.current
    val tokens = UnscrollTheme.tokens
    var history by remember { mutableStateOf<AppDetailHistory?>(null) }
    var resolvedApp by remember(packageName, selectedDayStart, initialApp) { mutableStateOf(initialApp) }

    LaunchedEffect(packageName, selectedDayStart) {
        val result = withContext(Dispatchers.Default) {
            val repo = UsageRepository(ctx)
            val historyStore = HistoryStore(ctx)
            val today = startOfDay(0)
            val cal = Calendar.getInstance().apply { timeInMillis = selectedDayStart }
            val dayStarts = ArrayList<Long>(7)
            repeat(7) {
                dayStarts.add(cal.timeInMillis)
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            val ordered = dayStarts.reversed()
            val fmt = SimpleDateFormat("EEE", Locale.getDefault())
            val labels = ordered.map { fmt.format(Date(it)) }
            var foundOnSelected: AppUsage? = null
            val minutes = ordered.map { d ->
                val dayStats = if (d >= today) {
                    repo.dayStats(d)
                } else {
                    historyStore.getDayStats(d) ?: repo.dayStats(d)
                }
                val match = dayStats.apps.find { it.packageName == packageName }
                if (d == selectedDayStart) foundOnSelected = match
                match?.minutes ?: 0
            }
            Pair(foundOnSelected, AppDetailHistory(labels, minutes))
        }
        if (result.first != null) resolvedApp = result.first
        history = result.second
    }

    val app = resolvedApp
    val appColor = if (app != null) categoryColor(app.category, tokens.isDark) else MaterialTheme.colorScheme.primary
    val dateFmt = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BackCircleButton(onClick = onBack)
                    Text(
                        "App Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .tactileInset(shape = CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenCalendar)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        dateFmt.format(Date(selectedDayStart)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (app == null) {
            item {
                Section("Not used on this day") {
                    Text(
                        "This app had less than 30 seconds of recorded foreground time on ${dateFmt.format(Date(selectedDayStart))}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactileRaised(shape = MaterialTheme.shapes.extraLarge, cornerRadius = 24.dp)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(pkg = app.packageName, sizeDp = 52)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                app.category.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = appColor,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (app.category.distracting) {
                                Text(
                                    "Distracting",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                val sharePct = if (dayTotalMinutes > 0) (app.minutes * 100 / dayTotalMinutes) else 0
                val avgMin = if (app.opens > 0) app.minutes.toDouble() / app.opens else 0.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricTile(
                        value = fmtMin(app.minutes),
                        label = "Total time",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        value = "${app.opens}",
                        label = "Opens",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        value = "$sharePct%",
                        label = if (app.opens > 0) "${"%.1f".format(avgMin)}m/open" else "Of day",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            Section("7-day app history") {
                val h = history
                if (h == null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    AppHistoryChart(
                        labels = h.labels,
                        minutes = h.minutes,
                        barColor = appColor,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    goal: Int,
    onGoal: (Int) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    contentPadding: PaddingValues,
) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val scope = rememberCoroutineScope()
    var goalSlider by remember(goal) { mutableFloatStateOf(goal.toFloat()) }
    var hour by remember { mutableFloatStateOf(settings.reminderHour.toFloat()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .padding(top = 4.dp, start = 2.dp)
                    .semantics { heading() },
            )
        }

        item {
            Section("Appearance") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Theme mode",
                        style = MaterialTheme.typography.bodyMedium,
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
                Spacer(Modifier.height(10.dp))
                SegmentedSelector(
                    items = ThemeMode.entries,
                    selected = themeMode,
                    labelOf = { it.label },
                    onSelect = onThemeModeChange,
                )
            }
        }

        item {
            Section("Daily distraction goal") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Social + video + games budget",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ValuePill(fmtMin(goalSlider.toInt()))
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(60, 90, 120, 150, 180).forEach { preset ->
                        val active = goal == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .then(
                                    if (active) {
                                        Modifier.tactileRaised(
                                            shape = RoundedCornerShape(12.dp),
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                            cornerRadius = 12.dp,
                                            elevation = 2.dp,
                                        )
                                    } else {
                                        Modifier.tactileInset(shape = RoundedCornerShape(12.dp))
                                    },
                                )
                                .clickable(role = Role.Button) {
                                    goalSlider = preset.toFloat()
                                    onGoal(preset)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                fmtMin(preset),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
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
            }
        }

        item {
            Section("Morning report") {
                val h = hour.toInt()
                val timeText = "${if (h == 12) 12 else h % 12}:00 ${if (h < 12) "AM" else "PM"}"
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Daily summary notification",
                        style = MaterialTheme.typography.bodyMedium,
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

        item {
            Section("Data & privacy") {
                Text(
                    "Unscroll reads Android's local usage event log (UsageStatsManager) and archives " +
                        "completed days locally in JSON so your full insights and app stats stay available " +
                        "beyond Android's ~7-day window. No server, no account, no internet permission.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun ScoreTrendCard(trend: List<DaySummary>, goal: Int) {
    val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
    Section("Score trend (${trend.size} days)") {
        ScoreTrendChart(
            labels = trend.map { fmt.format(Date(it.dayStart)) },
            scores = trend.map { day ->
                if (day.totalMinutes > 0) InsightEngine.scoreFromSummary(day, goal) else null
            },
        )
    }
}

@Composable
fun ScoreSummaryCard(score: Int) {
    val tokens = UnscrollTheme.tokens
    val color = scoreColor(score, tokens)
    val label = scoreStatusLabel(score)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileRaised(shape = MaterialTheme.shapes.large, cornerRadius = 22.dp)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                "Daily score",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "$score / 100",
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = color,
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.14f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun ScoreBreakdownCard(parts: List<ScorePart>) {
    val tokens = UnscrollTheme.tokens
    val maxPenalties = listOf(40, 20, 20, 20)
    Section("How the score is calculated") {
        Text(
            "Starts at 100, minus:",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            parts.forEachIndexed { idx, part ->
                val maxP = maxPenalties.getOrElse(idx) { 20 }.toFloat()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            part.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (part.penalty == 0) "0 pts" else "−${part.penalty} pts",
                            color = if (part.penalty == 0) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                tokens.danger
                            },
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(tokens.chartTrack),
                    ) {
                        if (part.penalty > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth((part.penalty / maxP).coerceIn(0.04f, 1f))
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(tokens.dangerBar),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SavedSummaryBanner(
    summary: DaySummary,
    goal: Int,
    onJumpToday: () -> Unit,
) {
    Section("Saved summary") {
        Text(
            "Android only keeps detailed app and hourly event logs for about 7 days. " +
                "Showing your saved daily summary: ${fmtMin(summary.totalMinutes)} total screen time, " +
                "${fmtMin(summary.distractingMinutes)} distracting (goal ${fmtMin(goal)}), " +
                "${summary.unlocks} unlocks, ${fmtMin(summary.lateNightMinutes)} late-night.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onJumpToday,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text("Back to Today")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmptyDayCard(
    onJumpToday: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    Section("No usage recorded") {
        Text(
            "Nothing was recorded for this day. Choose another day from the calendar or return to Today.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onOpenCalendar,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Open calendar")
            }
            TextButton(
                onClick = onJumpToday,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text("Go to Today")
            }
        }
    }
}

@Composable
private fun MetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .unscrollCard()
            .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun BackCircleButton(onClick: () -> Unit) {
    val iconColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(48.dp)
            .tactileRaised(
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                cornerRadius = 24.dp,
                elevation = 4.dp,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Back" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(14.dp)) {
            val path = Path().apply {
                moveTo(size.width * 0.68f, size.height * 0.18f)
                lineTo(size.width * 0.30f, size.height * 0.50f)
                lineTo(size.width * 0.68f, size.height * 0.82f)
            }
            drawPath(
                path = path,
                color = iconColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

@Composable
fun <T> SegmentedSelector(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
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
        items.forEach { item ->
            val isSelected = item == selected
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
                    onClick = { onSelect(item) },
                    role = Role.RadioButton,
                )
                .padding(horizontal = 6.dp, vertical = 10.dp)

            Column(
                modifier = baseMod,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    labelOf(item),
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
