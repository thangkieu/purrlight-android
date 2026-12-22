package com.thangkieu.purrlight

import android.app.Application
import com.thangkieu.purrlight.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PurrlightApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
        // Make sure the daily alarm is set, even right after installing.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { Reminders.scheduleFromSettings(this@PurrlightApp) } }
    }
}
