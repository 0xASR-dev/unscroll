package com.unscroll.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
 * days are archived locally:
 *  - Compact summary index in SharedPreferences (fast RAM lookup for calendar dots & 14-day trends)
 *  - Full per-day JSON snapshots in filesDir/history/yyyy-MM-dd.json (write-once per completed day)
 */
private const val SCHEMA_VERSION = 2

class HistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)
    private val historyDir = File(context.filesDir, "history")
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun key(dayStart: Long) = fmt.format(Date(dayStart))

    private fun jsonFile(dayStart: Long): File = File(historyDir, "${key(dayStart)}.json")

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

    /** Returns archived full [DayStats] from JSON for a completed day, or null if not cached. */
    fun getDayStats(dayStart: Long): DayStats? {
        val file = jsonFile(dayStart)
        if (!file.isFile) return null
        return try {
            decodeDayStats(file.readText())
        } catch (_: Exception) {
            null
        }
    }

    /** Writes full [DayStats] as compact per-day JSON and updates the summary index. */
    fun saveDayStats(stats: DayStats) {
        save(stats.toSummary())
        if (stats.isToday) return
        try {
            if (!historyDir.exists()) historyDir.mkdirs()
            val target = jsonFile(stats.dayStart)
            val tmp = File(historyDir, "${target.name}.tmp")
            tmp.writeText(encodeDayStats(stats))
            if (!tmp.renameTo(target)) {
                target.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
            // Keep summary intact even if JSON snapshot write fails.
        }
    }

    /** Returns recorded summaries keyed by dayStart for every day in [dayStarts]. */
    fun getForDays(dayStarts: List<Long>): Map<Long, DaySummary> {
        val out = HashMap<Long, DaySummary>()
        for (d in dayStarts) {
            get(d)?.let { out[d] = it }
        }
        return out
    }

    /**
     * Archives completed days from Android's event log into local JSON + summary index.
     * Already-archived days with non-empty data are skipped so UsageStatsManager is not
     * re-queried on every open (saves battery and CPU).
     */
    fun refreshRecent(repo: UsageRepository, days: Int = 10) {
        for (i in 1..days) {
            val start = startOfDay(-i)
            val file = jsonFile(start)
            val isFresh = if (file.isFile) {
                try {
                    val root = JSONObject(file.readText())
                    root.optInt("v", 1) >= SCHEMA_VERSION && get(start)?.let { it.totalMinutes > 0 } == true
                } catch (_: Exception) {
                    false
                }
            } else false
            if (isFresh) continue

            val s = repo.dayStats(start)
            if (s.totalMinutes > 0) {
                saveDayStats(s)
            } else if (get(start) == null) {
                // Save empty placeholder in summary index only when no prior data exists.
                save(s.toSummary())
            }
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

    private fun encodeDayStats(s: DayStats): String {
        val root = JSONObject().apply {
            put("v", SCHEMA_VERSION)
            put("dayStart", s.dayStart)
            put("unlocks", s.unlocks)
            s.firstUnlock?.let { put("firstUnlock", it) }
            s.firstApp?.let { put("firstAppPkg", it.packageName) }
            s.firstAppTime?.let { put("firstAppTime", it) }
            put("hourly", JSONArray().apply { s.hourly.forEach { put(it) } })
            put("apps", JSONArray().apply {
                s.apps.forEach { app ->
                    put(JSONObject().apply {
                        put("pkg", app.packageName)
                        put("label", app.label)
                        put("cat", app.category.name)
                        put("ms", app.millis)
                        put("opens", app.opens)
                    })
                }
            })
        }
        return root.toString()
    }

    private fun decodeDayStats(raw: String): DayStats? {
        val root = JSONObject(raw)
        val dayStart = root.optLong("dayStart", -1L)
        if (dayStart <= 0L) return null

        val hourly = LongArray(24)
        val hourlyArr = root.optJSONArray("hourly")
        if (hourlyArr != null) {
            for (i in 0 until minOf(24, hourlyArr.length())) {
                hourly[i] = hourlyArr.optLong(i, 0L)
            }
        }

        val appsArr = root.optJSONArray("apps")
        val apps = ArrayList<AppUsage>(appsArr?.length() ?: 0)
        if (appsArr != null) {
            for (i in 0 until appsArr.length()) {
                val obj = appsArr.optJSONObject(i) ?: continue
                val pkg = obj.optString("pkg", "")
                val label = obj.optString("label", "")
                if (pkg.isEmpty() || label.isEmpty()) continue
                val catName = obj.optString("cat", Category.OTHER.name)
                val cat = Category.entries.firstOrNull { it.name == catName } ?: Category.OTHER
                val ms = obj.optLong("ms", 0L)
                val opens = obj.optInt("opens", 0)
                apps.add(AppUsage(pkg, label, cat, ms, opens))
            }
        }
        apps.sortByDescending { it.millis }

        val firstUnlock = if (root.has("firstUnlock")) root.optLong("firstUnlock") else null
        val firstAppPkg = if (root.has("firstAppPkg")) root.optString("firstAppPkg") else null
        val firstAppTime = if (root.has("firstAppTime")) root.optLong("firstAppTime") else null
        val firstApp = firstAppPkg?.let { p -> apps.find { it.packageName == p } }

        return DayStats(
            dayStart = dayStart,
            isToday = false,
            apps = apps,
            hourly = hourly,
            unlocks = root.optInt("unlocks", 0),
            firstUnlock = firstUnlock,
            firstApp = firstApp,
            firstAppTime = firstAppTime,
        )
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
