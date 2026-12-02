package com.unscroll.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.unscroll.app.MainActivity
import com.unscroll.app.R
import com.unscroll.app.data.AppSettings
import com.unscroll.app.data.HistoryStore
import com.unscroll.app.data.UsageRepository
import com.unscroll.app.data.hasUsageAccess
import com.unscroll.app.data.startOfDay
import com.unscroll.app.insights.InsightEngine
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val CHANNEL_ID = "morning_report"
private const val WORK_NAME = "morning_report"

object Notifier {
    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL_ID, "Morning report", NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = "Yesterday's screen time, its impact and what to change today"
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    /** Builds yesterday's report and posts it. Returns false if it couldn't be shown. */
    fun sendYesterdayReport(ctx: Context): Boolean {
        if (!hasUsageAccess(ctx)) return false
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false

        val repo = UsageRepository(ctx)
        val history = HistoryStore(ctx)
        history.refreshRecent(repo)
        val yStart = startOfDay(-1)
        val stats = repo.dayStats(yStart)
        val settings = AppSettings(ctx)
        val report = InsightEngine.build(stats, history.previousDays(yStart, 7), settings.goalMinutes)

        val impact = report.insights.firstOrNull()?.let { "${it.title}. ${it.body}" } ?: ""
        val tip = report.tips.firstOrNull()?.let { "Today: ${it.title} — ${it.action}\nWhy: ${it.benefit}" } ?: ""
        val body = listOf(report.headline, impact, tip).filter { it.isNotBlank() }.joinToString("\n\n")

        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).putExtra("dayOffset", 1),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Yesterday: score ${report.score}/100")
            .setContentText(report.headline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(ctx).notify(1, n)
            settings.lastNotifiedDay = yStart
            true
        } catch (e: SecurityException) {
            false
        }
    }
}

class DailyReportWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        try {
            // Don't send twice for the same day (e.g. if the user changed the time after it fired).
            if (AppSettings(ctx).lastNotifiedDay != startOfDay(-1)) Notifier.sendYesterdayReport(ctx)
        } finally {
            // Chain the next morning's run after this one finishes.
            ReminderScheduler.schedule(ctx, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
        return Result.success()
    }
}

object ReminderScheduler {
    /**
     * Schedules one run at the next reminder time. A self-rescheduling one-time job keeps the
     * time accurate (periodic jobs drift).
     */
    fun schedule(ctx: Context, policy: ExistingWorkPolicy) {
        val hour = AppSettings(ctx).reminderHour
        val now = Calendar.getInstance()
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        val req = OneTimeWorkRequestBuilder<DailyReportWorker>()
            .setInitialDelay(next.timeInMillis - now.timeInMillis, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(WORK_NAME, policy, req)
    }
}
