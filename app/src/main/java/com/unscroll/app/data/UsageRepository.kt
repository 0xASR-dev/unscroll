package com.unscroll.app.data

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import java.util.Calendar

const val MINUTE_MS = 60_000L
const val HOUR_MS = 60 * MINUTE_MS

enum class Category(val label: String, val distracting: Boolean, val color: Long) {
    SOCIAL("Social", true, 0xFFE1306C),
    VIDEO("Video", true, 0xFFFF5A5A),
    GAMES("Games", true, 0xFFB46CFF),
    COMMUNICATION("Chat", false, 0xFF25D366),
    AUDIO("Music", false, 0xFF1DB954),
    NEWS("News", false, 0xFFFFB020),
    PRODUCTIVITY("Productive", false, 0xFF4DA3FF),
    OTHER("Other", false, 0xFF8A8F98),
}

data class AppUsage(
    val packageName: String,
    val label: String,
    val category: Category,
    val millis: Long,
    val opens: Int,
) {
    val minutes: Int get() = (millis / MINUTE_MS).toInt()
}

class DayStats(
    val dayStart: Long,
    val isToday: Boolean,
    val apps: List<AppUsage>,      // sorted by time, descending
    val hourly: LongArray,         // 24 buckets, millis of foreground use per hour
    val unlocks: Int,
    val firstUnlock: Long?,
    val firstApp: AppUsage?,
    val firstAppTime: Long?,
) {
    val totalMillis: Long = apps.sumOf { it.millis }
    val totalMinutes: Int get() = (totalMillis / MINUTE_MS).toInt()
    val distractingMinutes: Int get() = (apps.filter { it.category.distracting }.sumOf { it.millis } / MINUTE_MS).toInt()
    fun minutesIn(c: Category): Int = (apps.filter { it.category == c }.sumOf { it.millis } / MINUTE_MS).toInt()

    /** Use between 11 PM and 5 AM of this calendar day. */
    val lateNightMinutes: Int
        get() = ((hourly.slice(0..4).sum() + hourly[23]) / MINUTE_MS).toInt()

    fun toSummary() = DaySummary(dayStart, totalMinutes, distractingMinutes, unlocks, lateNightMinutes)
}

fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.unsafeCheckOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
    )
    return if (mode == AppOpsManager.MODE_DEFAULT) {
        context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        mode == AppOpsManager.MODE_ALLOWED
    }
}

/** Local midnight, [offsetDays] from today (0 = today, -1 = yesterday). */
fun startOfDay(offsetDays: Int): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    c.add(Calendar.DAY_OF_YEAR, offsetDays)
    return c.timeInMillis
}

fun nextDayStart(dayStart: Long): Long {
    val c = Calendar.getInstance()
    c.timeInMillis = dayStart
    c.add(Calendar.DAY_OF_YEAR, 1)
    return c.timeInMillis
}

/**
 * Reads the system usage-event log (UsageStatsManager) and rebuilds what
 * Digital Wellbeing shows: per-app foreground time, app opens, unlocks and an
 * hour-by-hour timeline. Everything is computed on the phone; nothing is uploaded.
 */
class UsageRepository(private val context: Context) {
    private val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val pm = context.packageManager
    private val infoCache = HashMap<String, Pair<String, Category>?>()

    private val ignored: Set<String> by lazy {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
        (launchers + context.packageName + "com.android.systemui").toSet()
    }

    fun dayStats(dayStart: Long): DayStats {
        val now = System.currentTimeMillis()
        val end = minOf(nextDayStart(dayStart), now)
        val isToday = now < nextDayStart(dayStart)

        val perApp = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        val hourly = LongArray(24)
        var unlocks = 0
        var firstUnlock: Long? = null
        var firstAppPkg: String? = null
        var firstAppTime: Long? = null

        // Track active activity classes per package so rapid intra-app transitions or
        // delayed ACTIVITY_STOPPED events from a previous screen do not close the app early.
        val activeClasses = HashMap<String, HashSet<String>>()
        val pkgStart = HashMap<String, Long>()
        var lastPkg: String? = null
        var lastEnd = 0L

        fun closePkg(pkg: String, at: Long) {
            val startTs = pkgStart.remove(pkg) ?: return
            activeClasses.remove(pkg)
            val s = maxOf(startTs, dayStart)
            val e = minOf(at, end)
            if (e > s && pkg !in ignored && appInfo(pkg) != null) {
                perApp[pkg] = (perApp[pkg] ?: 0L) + (e - s)
                addHourly(hourly, dayStart, s, e)
            }
            if (pkg !in ignored) {
                lastPkg = pkg
                lastEnd = at
            }
        }

        fun closeAll(at: Long) {
            if (pkgStart.isEmpty()) return
            for (pkg in pkgStart.keys.toList()) closePkg(pkg, at)
        }

        if (end > dayStart) {
            // Start 12h early so an app already open across midnight is counted from 00:00.
            val events = usm.queryEvents(dayStart - 12 * HOUR_MS, end)
            val ev = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                val ts = ev.timeStamp
                val pkg = ev.packageName ?: continue
                val cls = ev.className ?: ""
                when (ev.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (cls == DREAM_ACTIVITY) continue
                        val set = activeClasses.getOrPut(pkg) { HashSet() }
                        if (set.isEmpty()) {
                            val continuation = pkg == lastPkg && ts - lastEnd < 5_000
                            pkgStart[pkg] = ts
                            if (!continuation && ts >= dayStart && pkg !in ignored && appInfo(pkg) != null) {
                                opens[pkg] = (opens[pkg] ?: 0) + 1
                                if (firstAppPkg == null) {
                                    firstAppPkg = pkg
                                    firstAppTime = ts
                                }
                            }
                        }
                        set.add(cls)
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED -> {
                        val set = activeClasses[pkg] ?: continue
                        if (set.remove(cls) && set.isEmpty()) closePkg(pkg, ts)
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> closeAll(ts)
                    UsageEvents.Event.KEYGUARD_HIDDEN -> if (ts >= dayStart) {
                        unlocks++
                        if (firstUnlock == null) firstUnlock = ts
                    }
                }
            }
            closeAll(end)
        }

        val apps = perApp.mapNotNull { (pkg, ms) ->
            val info = appInfo(pkg) ?: return@mapNotNull null
            if (ms < 30_000) return@mapNotNull null // ignore < 30 s blips
            AppUsage(pkg, info.first, info.second, ms, opens[pkg] ?: 0)
        }.sortedByDescending { it.millis }

        val firstApp = firstAppPkg?.let { p -> apps.find { it.packageName == p } }
        return DayStats(dayStart, isToday, apps, hourly, unlocks, firstUnlock, firstApp, firstAppTime)
    }

    /** Label + category, or null for packages that are not user-facing apps. */
    private fun appInfo(pkg: String): Pair<String, Category>? = infoCache.getOrPut(pkg) {
        if (pm.getLaunchIntentForPackage(pkg) == null) return@getOrPut null
        try {
            val ai = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(ai).toString() to categorize(pkg, ai)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun categorize(pkg: String, ai: ApplicationInfo): Category {
        KNOWN_APPS[pkg]?.let { return it }
        return when (ai.category) {
            ApplicationInfo.CATEGORY_SOCIAL -> Category.SOCIAL
            ApplicationInfo.CATEGORY_VIDEO -> Category.VIDEO
            ApplicationInfo.CATEGORY_GAME -> Category.GAMES
            ApplicationInfo.CATEGORY_AUDIO -> Category.AUDIO
            ApplicationInfo.CATEGORY_NEWS -> Category.NEWS
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> Category.PRODUCTIVITY
            else -> Category.OTHER
        }
    }

    private fun addHourly(h: LongArray, dayStart: Long, s: Long, e: Long) {
        var t = s
        while (t < e) {
            val idx = ((t - dayStart) / HOUR_MS).toInt().coerceIn(0, 23)
            val segEnd = minOf(e, dayStart + (idx + 1) * HOUR_MS)
            if (segEnd <= t) { // 25-hour DST day: put the overflow into the last hour
                h[23] += e - t
                return
            }
            h[idx] += segEnd - t
            t = segEnd
        }
    }

    companion object {
        private const val DREAM_ACTIVITY = "android.service.dreams.DreamActivity"

        /** Apps whose Play Store category is missing or too broad. */
        val KNOWN_APPS: Map<String, Category> = mapOf(
            "com.instagram.android" to Category.SOCIAL,
            "com.instafel.android" to Category.SOCIAL,
            "com.instagram.barcelona" to Category.SOCIAL, // Threads
            "com.facebook.katana" to Category.SOCIAL,
            "com.facebook.lite" to Category.SOCIAL,
            "com.twitter.android" to Category.SOCIAL,     // X
            "com.snapchat.android" to Category.SOCIAL,
            "com.reddit.frontpage" to Category.SOCIAL,
            "com.linkedin.android" to Category.SOCIAL,
            "com.pinterest" to Category.SOCIAL,
            "in.mohalla.sharechat" to Category.SOCIAL,
            "in.mohalla.video" to Category.SOCIAL,        // Moj
            "com.eterno.shortvideos" to Category.SOCIAL,  // Josh
            "com.zhiliaoapp.musically" to Category.SOCIAL,
            "com.google.android.youtube" to Category.VIDEO,
            "app.revanced.android.youtube" to Category.VIDEO,
            "app.morphe.android.youtube" to Category.VIDEO,
            "com.netflix.mediaclient" to Category.VIDEO,
            "in.startv.hotstar" to Category.VIDEO,
            "com.jio.media.ondemand" to Category.VIDEO,
            "com.amazon.avod.thirdpartyclient" to Category.VIDEO,
            "com.mxtech.videoplayer.ad" to Category.VIDEO,
            "tv.twitch.android.app" to Category.VIDEO,
            "com.whatsapp" to Category.COMMUNICATION,
            "com.whatsapp.w4b" to Category.COMMUNICATION,
            "org.telegram.messenger" to Category.COMMUNICATION,
            "com.facebook.orca" to Category.COMMUNICATION,
            "com.discord" to Category.COMMUNICATION,
            "com.google.android.apps.messaging" to Category.COMMUNICATION,
            "com.google.android.gm" to Category.COMMUNICATION,
            "com.spotify.music" to Category.AUDIO,
            "com.google.android.apps.youtube.music" to Category.AUDIO,
            "app.morphe.android.apps.youtube.music" to Category.AUDIO,
            "com.jio.media.jiobeats" to Category.AUDIO,
            "com.anthropic.claude" to Category.PRODUCTIVITY,
            "com.google.android.apps.docs" to Category.PRODUCTIVITY,
            "com.notion.id" to Category.PRODUCTIVITY,
            "notion.id" to Category.PRODUCTIVITY,
            "com.google.android.calendar" to Category.PRODUCTIVITY,
        )
    }
}
