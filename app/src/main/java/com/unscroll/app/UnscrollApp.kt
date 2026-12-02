package com.unscroll.app

import android.app.Application
import androidx.work.ExistingWorkPolicy
import com.unscroll.app.work.Notifier
import com.unscroll.app.work.ReminderScheduler

class UnscrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifier.createChannel(this)
        // KEEP: don't reset an already-scheduled morning report every time the app opens.
        ReminderScheduler.schedule(this, ExistingWorkPolicy.KEEP)
    }
}
