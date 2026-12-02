package com.unscroll.app.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DaySummary(
    val dayStart: Long,
    val totalMinutes: Int,
    val distractingMinutes: Int,
    val unlocks: Int,
    val lateNightMinutes: Int,
)

/**
 * Android only keeps the raw usage-event log for about a week, so completed
 * days are saved here as small summaries to build longer trends.
 */
class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun key(dayStart: Long) = fmt.format(Date(dayStart))

    fun save(s: DaySummary) {
        prefs.edit().putString(
            key(s.dayStart),
            "${s.totalMinutes}|${s.distractingMinutes}|${s.unlocks}|${s.lateNightMinutes}"
        ).apply()
    }

    fun get(dayStart: Long): DaySummary? {
        val raw = prefs.getString(key(dayStart), null) ?: return null
        val p = raw.split("|").mapNotNull { it.toIntOrNull() }
        if (p.size < 4) return null
        return DaySummary(dayStart, p[0], p[1], p[2], p[3])
    }

    /** Returns recorded summaries keyed by dayStart for every day in [dayStarts]. */
    fun getForDays(dayStarts: List<Long>): Map<Long, DaySummary> {
        val out = HashMap<Long, DaySummary>()
        for (d in dayStarts) {
            get(d)?.let { out[d] = it }
        }
        return out
    }

    /** Recomputes the last [days] completed days from the event log and saves them. */
    fun refreshRecent(repo: UsageRepository, days: Int = 7) {
        for (i in 1..days) {
            val start = startOfDay(-i)
            val s = repo.dayStats(start)
            // An empty day older than the OS retention window shouldn't overwrite a saved one.
            if (s.totalMinutes > 0 || get(start) == null) save(s.toSummary())
        }
    }

    /** Summaries for the [count] days ending the day before [beforeDayStart], oldest first. */
    fun previousDays(beforeDayStart: Long, count: Int): List<DaySummary> {
        val out = ArrayList<DaySummary>()
        var start = beforeDayStart
        repeat(count) {
            start = previousDayStart(start)
            get(start)?.let { out.add(it) }
        }
        return out.reversed()
    }

    private fun previousDayStart(dayStart: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = dayStart
        c.add(java.util.Calendar.DAY_OF_YEAR, -1)
        return c.timeInMillis
    }
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Daily budget for social + video + games, in minutes. */
    var goalMinutes: Int
        get() = prefs.getInt("goal", 120)
        set(v) = prefs.edit().putInt("goal", v).apply()

    var reminderHour: Int
        get() = prefs.getInt("hour", 8)
        set(v) = prefs.edit().putInt("hour", v).apply()

    var lastNotifiedDay: Long
        get() = prefs.getLong("lastNotified", 0L)
        set(v) = prefs.edit().putLong("lastNotified", v).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(prefs.getString("themeMode", null))
        set(v) = prefs.edit().putString("themeMode", v.key).apply()
}
