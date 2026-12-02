package com.unscroll.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
fun AppRoot(resumeTick: Int, startDayOffset: Int) {
    val ctx = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasUsageAccess(ctx)) }
    LaunchedEffect(resumeTick) { hasAccess = hasUsageAccess(ctx) }

    if (!hasAccess) PermissionScreen() else Dashboard(resumeTick, startDayOffset)
}

@Composable
private fun PermissionScreen() {
    val ctx = LocalContext.current
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Unscroll", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Mint)
        Spacer(Modifier.height(12.dp))
        Text(
            "To show your daily insights, Unscroll needs Usage access — the same data Digital " +
                "Wellbeing uses (which apps you opened and for how long).",
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Everything is calculated on this phone. Nothing is uploaded anywhere.",
            color = Muted, fontSize = 14.sp,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Grant usage access", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        Text("In the list, tap Unscroll → turn on \"Permit usage access\", then come back.", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Dashboard(resumeTick: Int, startDayOffset: Int) {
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(d.stats, dayOffset, onPrev = { if (dayOffset < 6) dayOffset++ }, onNext = { if (dayOffset > 0) dayOffset-- }) }
        item { HeroCard(d, goal) }
        if (d.stats.totalMinutes == 0) {
            item { Section("No usage yet") { Text("Nothing recorded for this day yet. Use your phone a bit and check back.", color = Muted) } }
        } else {
            item { CategoryCard(d.stats) }
            item { Section("Your day, hour by hour") { HourlyChart(d.stats.hourly.map { it / 60_000f }) } }
            item { Text("What it means", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp)) }
            items(d.report.insights) { InsightCard(it.emoji, it.title, it.body) }
            item { Text("Do this today", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp)) }
            items(d.report.tips) { TipCard(it.title, it.action, it.benefit) }
            item { TopApps(d.stats.apps.take(12)) }
        }
        item { TrendCard(d.trend, goal) }
        item { ScoreBreakdown(d.report) }
        item {
            SettingsCard(
                goal = goal,
                onGoal = { goal = it; settings.goalMinutes = it },
            )
        }
        item {
            Text(
                "Data comes from Android's usage log and never leaves this phone.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Header(stats: DayStats, dayOffset: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val label = when (dayOffset) {
        0 -> "Today"
        1 -> "Yesterday"
        else -> SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(stats.dayStart))
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Unscroll", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Mint, modifier = Modifier.weight(1f))
        TextButton(onClick = onPrev, enabled = dayOffset < 6) { Text("‹", fontSize = 22.sp) }
        Text(label, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = onNext, enabled = dayOffset > 0) { Text("›", fontSize = 22.sp) }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp)
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun HeroCard(d: ScreenData, goal: Int) {
    val s = d.stats
    val score = d.report.score
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Card).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ring(score / 100f, scoreColor(score), 120.dp, 12.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$score", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = scoreColor(score))
                Text("score", color = Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Screen time", fmtMin(s.totalMinutes), Color.White)
            Stat(
                "Distracting / goal",
                "${fmtMin(s.distractingMinutes)} / ${fmtMin(goal)}",
                if (s.distractingMinutes > goal) Coral else Mint,
            )
            Stat("Unlocks", "${s.unlocks}", Color.White)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color) {
    Column {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CategoryCard(s: DayStats) {
    val cats = Category.entries.map { it to s.minutesIn(it) }.filter { it.second > 0 }.sortedByDescending { it.second }
    val total = cats.sumOf { it.second }.coerceAtLeast(1)
    Section("Where your time went") {
        Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))) {
            cats.forEach { (c, m) ->
                Box(Modifier.weight(m.toFloat() / total).height(14.dp).background(Color(c.color)))
            }
        }
        Spacer(Modifier.height(12.dp))
        cats.forEach { (c, m) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(c.color)))
                Spacer(Modifier.width(8.dp))
                Text(c.label + if (c.distracting) "  •  distracting" else "", modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text(fmtMin(m), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("  ${m * 100 / total}%", color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun InsightCard(emoji: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).padding(14.dp)) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(body, color = Color(0xFFC9CDD3), fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun TipCard(title: String, action: String, benefit: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF13261B)).padding(14.dp)
    ) {
        Text("✅  $title", fontWeight = FontWeight.SemiBold, color = Mint)
        Spacer(Modifier.height(6.dp))
        Text(action, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("How it helps: $benefit", fontSize = 13.sp, color = Color(0xFFA8E6BA), lineHeight = 18.sp)
    }
}

@Composable
private fun TopApps(apps: List<AppUsage>) {
    val max = (apps.firstOrNull()?.millis ?: 1L).toFloat()
    Section("Top apps") {
        apps.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(a.packageName)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(a.label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(fmtMin(a.minutes), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(CardHi)) {
                        Box(
                            Modifier.fillMaxWidth(a.millis / max).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(Color(a.category.color))
                        )
                    }
                    Text("${a.category.label} · ${a.opens} opens", color = Muted, fontSize = 12.sp)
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
    if (bmp != null) Image(bmp, contentDescription = null, modifier = Modifier.size(36.dp))
    else Box(Modifier.size(36.dp).clip(CircleShape).background(CardHi))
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
        Spacer(Modifier.height(8.dp))
        val daysOnGoal = trend.count { it.totalMinutes > 0 && it.distractingMinutes <= goal }
        val withData = trend.count { it.totalMinutes > 0 }
        Text(
            "Grey = total, colored = distracting, dashed line = goal. Within goal on $daysOnGoal of $withData days.",
            color = Muted, fontSize = 12.sp,
        )
    }
}

@Composable
private fun ScoreBreakdown(r: Report) {
    Section("How the score is calculated") {
        Text("Starts at 100, minus:", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        r.parts.forEach {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(it.label, modifier = Modifier.weight(1f), fontSize = 14.sp)
                Text(if (it.penalty == 0) "0" else "−${it.penalty}", color = if (it.penalty == 0) Muted else Coral, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsCard(goal: Int, onGoal: (Int) -> Unit) {
    val ctx = LocalContext.current
    val settings = remember { AppSettings(ctx) }
    val scope = rememberCoroutineScope()
    var goalSlider by remember(goal) { mutableFloatStateOf(goal.toFloat()) }
    var hour by remember { mutableFloatStateOf(settings.reminderHour.toFloat()) }

    Section("Settings") {
        Text("Daily goal for social + video + games: ${fmtMin(goalSlider.toInt())}", fontSize = 14.sp)
        Slider(
            value = goalSlider, onValueChange = { goalSlider = it },
            onValueChangeFinished = { onGoal((goalSlider / 15).toInt() * 15) },
            valueRange = 30f..300f, steps = 17,
        )
        val h = hour.toInt()
        Text("Morning report at ${if (h == 12) 12 else h % 12}:00 ${if (h < 12) "AM" else "PM"}", fontSize = 14.sp)
        Slider(
            value = hour, onValueChange = { hour = it },
            onValueChangeFinished = {
                settings.reminderHour = hour.toInt()
                ReminderScheduler.schedule(ctx, ExistingWorkPolicy.REPLACE)
            },
            valueRange = 5f..12f, steps = 6,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                scope.launch {
                    val ok = withContext(Dispatchers.Default) { Notifier.sendYesterdayReport(ctx) }
                    if (!ok) Toast.makeText(ctx, "Allow notifications for Unscroll first", Toast.LENGTH_LONG).show()
                }
            }) { Text("Test report") }
            OutlinedButton(onClick = {
                ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }) { Text("Battery settings") }
        }
        Text(
            "On Xiaomi/Realme/Oppo/Vivo phones, allow Autostart and set battery to \"No restrictions\" " +
                "for Unscroll, or the morning report may be delayed.",
            color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
        )
    }
}
