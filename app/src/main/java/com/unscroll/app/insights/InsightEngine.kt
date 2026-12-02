package com.unscroll.app.insights

import com.unscroll.app.data.Category
import com.unscroll.app.data.DayStats
import com.unscroll.app.data.DaySummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class Insight(val emoji: String, val title: String, val body: String)
data class Tip(val title: String, val action: String, val benefit: String)
data class ScorePart(val label: String, val penalty: Int)

data class Report(
    val score: Int,
    val parts: List<ScorePart>,
    val headline: String,
    val insights: List<Insight>,
    val tips: List<Tip>,
)

fun fmtMin(min: Int): String = when {
    min < 60 -> "${min}m"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h ${min % 60}m"
}

/**
 * Turns one day of usage into a score, plain-language insights and concrete tips.
 * All "real life" conversions use stated, conservative rates so the numbers can be checked:
 *   reading  ~40 pages/hour   walking ~5 km/hour   practice ~20 problems/hour (3 min each)
 *   waking day = 16 hours
 */
object InsightEngine {
    private const val WAKING_MIN = 16 * 60
    private const val PAGES_PER_HOUR = 40
    private const val KM_PER_HOUR = 5.0
    private const val PROBLEMS_PER_HOUR = 20

    fun scoreParts(
        totalMinutes: Int,
        distractingMinutes: Int,
        unlocks: Int,
        lateNightMinutes: Int,
        goal: Int,
    ): List<ScorePart> = listOf(
        ScorePart("Over distraction goal (${fmtMin(goal)})", minOf(40, maxOf(0, distractingMinutes - goal) / 3)),
        ScorePart("Pickups above 50", minOf(20, maxOf(0, unlocks - 50) / 3)),
        ScorePart("Late-night use (11 PM–5 AM)", minOf(20, lateNightMinutes / 3)),
        ScorePart("Total screen time above 4h", minOf(20, maxOf(0, totalMinutes - 240) / 6)),
    )

    fun scoreFromSummary(summary: DaySummary, goal: Int): Int {
        val parts = scoreParts(
            totalMinutes = summary.totalMinutes,
            distractingMinutes = summary.distractingMinutes,
            unlocks = summary.unlocks,
            lateNightMinutes = summary.lateNightMinutes,
            goal = goal,
        )
        return (100 - parts.sumOf { it.penalty }).coerceIn(0, 100)
    }

    fun build(s: DayStats, previous: List<DaySummary>, goal: Int): Report {
        val total = s.totalMinutes
        val distract = s.distractingMinutes
        val social = s.minutesIn(Category.SOCIAL)
        val video = s.minutesIn(Category.VIDEO)
        val games = s.minutesIn(Category.GAMES)
        val late = s.lateNightMinutes
        val dayWord = if (s.isToday) "today" else "that day"

        // ---------- Score (transparent: every penalty is shown in the app) ----------
        val parts = scoreParts(total, distract, s.unlocks, late, goal)
        val score = (100 - parts.sumOf { it.penalty }).coerceIn(0, 100)

        val insights = ArrayList<Insight>()

        // 1. Share of waking life + yearly projection
        if (distract > 0) {
            val pct = (distract * 100.0 / WAKING_MIN).roundToInt()
            val daysPerYear = distract * 365 / 60.0 / 24
            insights += Insight(
                "⏳", "${fmtMin(distract)} on social, video & games",
                "That's $pct% of a 16-hour waking day. At this pace it adds up to " +
                    "${(distract * 365 / 60.0).roundToInt()} hours a year — about " +
                    "${daysPerYear.roundToInt()} full days (24h each)."
            )
            val pages = distract * PAGES_PER_HOUR / 60
            val km = distract * KM_PER_HOUR / 60
            val problems = distract * PROBLEMS_PER_HOUR / 60
            insights += Insight(
                "🔁", "What that time could have been",
                "≈ $pages pages of a book, or a ${"%.1f".format(km)} km walk, or ≈ $problems practice " +
                    "problems at 3 min each."
            )
        }

        // 2. Top app
        s.apps.firstOrNull()?.let { top ->
            val share = if (total > 0) top.minutes * 100 / total else 0
            val perOpen = if (top.opens > 0) top.minutes.toDouble() / top.opens else 0.0
            insights += Insight(
                "📱", "${top.label} led with ${fmtMin(top.minutes)}",
                "$share% of your screen time across ${top.opens} opens" +
                    (if (top.opens > 0) " — about ${"%.1f".format(perOpen)} min each time you opened it." else ".")
            )
        }

        // 3. Pickups
        if (s.unlocks > 0) {
            val awake = if (s.isToday && s.firstUnlock != null) {
                ((System.currentTimeMillis() - s.firstUnlock) / 60_000L).toInt().coerceAtLeast(1)
            } else WAKING_MIN
            val every = awake / s.unlocks
            insights += Insight(
                "🔓", "${s.unlocks} unlocks $dayWord",
                "Roughly one pickup every $every min while awake. Each pickup breaks focus, " +
                    "even when it's \"just a quick check\"."
            )
        }

        // 4. First app of the day
        if (s.firstApp != null && s.firstAppTime != null) {
            val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(s.firstAppTime))
            val note = if (s.firstApp.category.distracting)
                "Starting the day in a feed hands your attention to it before you've set your own plan."
            else "Good start — the first app wasn't a feed."
            insights += Insight("🌅", "First app: ${s.firstApp.label} at $time", note)
        }

        // 5. Late night
        if (late >= 5) {
            insights += Insight(
                "🌙", "${fmtMin(late)} on your phone between 11 PM and 5 AM",
                "Screen use close to bedtime is linked to falling asleep later and lighter sleep."
            )
        }

        // 6. Trend vs previous days
        val prevWithData = previous.filter { it.totalMinutes > 0 }
        if (prevWithData.size >= 2 && total > 0) {
            val avg = prevWithData.map { it.totalMinutes }.average()
            val diff = ((total - avg) / avg * 100).roundToInt()
            val dir = if (diff >= 0) "more" else "less"
            insights += Insight(
                if (diff > 0) "📈" else "📉", "${abs(diff)}% $dir than your ${prevWithData.size}-day average",
                "Average was ${fmtMin(avg.roundToInt())}/day; this day was ${fmtMin(total)}."
            )
        }

        // ---------- Tips: ranked by how much time each problem costs ----------
        val ranked = ArrayList<Pair<Int, Tip>>()
        val topSocial = s.apps.firstOrNull { it.category == Category.SOCIAL }?.label ?: "social apps"
        val topVideo = s.apps.firstOrNull { it.category == Category.VIDEO }?.label ?: "video apps"

        if (social >= 45) {
            val save = social / 3
            ranked += social to Tip(
                "Shrink $topSocial",
                "Move it off your home screen into a folder, log out on weekdays, and set a " +
                    "${maxOf(15, (social * 2 / 3) / 5 * 5)}-min app timer in Digital Wellbeing.",
                "Cutting social by a third gives back ${fmtMin(save)} a day ≈ ${fmtMin(save * 30)} a month."
            )
        }
        if (video >= 60) {
            val save = video / 2
            ranked += video to Tip(
                "Watch on purpose in $topVideo",
                "Turn off autoplay, skip the Shorts/Reels feed, and decide what to watch before you open the app.",
                "Halving it frees ${fmtMin(save)} a day — enough for a workout or a solid study block."
            )
        }
        if (games >= 60) {
            ranked += games to Tip(
                "Cap gaming sessions",
                "Play only after your main task is done, with a fixed end time (set an alarm).",
                "Keeps games as a reward instead of a default — saves up to ${fmtMin(games / 2)} a day."
            )
        }
        if (s.unlocks >= 70) {
            ranked += (s.unlocks / 2) to Tip(
                "Fewer pings, fewer pickups",
                "Turn off notifications for everything except calls and messages from people. Check other apps at 3 set times.",
                "Halving pickups means ~${s.unlocks / 2} fewer interruptions and longer stretches of real focus."
            )
        }
        if (late >= 15) {
            ranked += (late * 2) to Tip(
                "Protect your sleep",
                "Turn on Bedtime mode 30 min before sleep and charge the phone away from your bed.",
                "The ${fmtMin(late)} you reclaim goes straight back to sleep, which helps mood, memory and focus next day."
            )
        }
        if (s.firstApp?.category?.distracting == true) {
            ranked += 20 to Tip(
                "Phone-free first 30 minutes",
                "Use a real alarm clock or put the phone across the room; open a feed only after your first task.",
                "You start the day on your own plan rather than someone else's feed."
            )
        }
        val tips = ranked.sortedByDescending { it.first }.map { it.second }.take(3).ifEmpty {
            listOf(
                Tip(
                    "Keep it up",
                    if (distract <= goal) "You stayed within your ${fmtMin(goal)} goal. Try lowering it by 15 min next week."
                    else "Pick one app to limit tomorrow and set a timer for it.",
                    "Small, steady cuts stick better than a big detox."
                )
            )
        }

        val headline = "${fmtMin(total)} screen time · ${fmtMin(distract)} distracting (goal ${fmtMin(goal)}) · " +
            "${s.unlocks} unlocks · score $score"

        return Report(score, parts, headline, insights, tips)
    }
}
