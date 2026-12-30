package com.thangkieu.purrlight.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.thangkieu.purrlight.MainActivity
import com.thangkieu.purrlight.R
import com.thangkieu.purrlight.data.Repository
import com.thangkieu.purrlight.data.plural
import com.thangkieu.purrlight.widgets.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * The daily reminder, set on the phone itself (the same way as Purrdo's reminders), so it comes
 * on time with no internet. One alarm a day at the set hour: it makes the new set, refreshes the
 * widgets and, when the reminder is on, shows a notification.
 */
object Reminders {
    const val CHANNEL_ID = "daily"
    const val ACTION_FIRE = "com.thangkieu.purrlight.DAILY"
    private const val NOTIFICATION_ID = 1
    private const val REQUEST = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Daily highlights", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "When your daily highlights are ready"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** The next time the hour comes round, in epoch millis. */
    fun nextAt(hour: Int, now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): Long {
        var at = now.toLocalDate().atTime(hour, 0)
        if (!at.isAfter(now)) at = at.plusDays(1)
        return at.atZone(zone).toInstant().toEpochMilli()
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST,
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Whether Android lets the alarm run at the exact minute. From Android 14 it's off until you allow it. */
    fun canBeExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun schedule(context: Context, hour: Int) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context)
        am.cancel(pi)
        val at = nextAt(hour)
        if (canBeExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            // Without the exact alarm permission Android may run it a little late.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    suspend fun scheduleFromSettings(context: Context) {
        schedule(context, Repository.get(context).settingsStore.current().hour)
    }

    fun dismiss(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    /** Shows "Your highlights are ready" with the first one. Tapping it opens that highlight to rate. */
    suspend fun showIfAny(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val repo = Repository.get(context)
        val setDay = repo.ensureSet()
        val set = repo.dao.todaysSetNow()
        val left = set.filter { (it.ratedDay ?: Long.MIN_VALUE) < setDay }
        val first = left.firstOrNull() ?: return
        val book = repo.dao.book(first.bookId)
        val open = PendingIntent.getActivity(
            context,
            REQUEST,
            Intent(context, MainActivity::class.java)
                .setAction(MainActivity.ACTION_OPEN_HIGHLIGHT)
                .putExtra(MainActivity.EXTRA_HIGHLIGHT_ID, first.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when {
            left.size < set.size -> "Mrrp? ${left.size} ${plural(left.size, "highlight")} still waiting"
            set.size == 1 -> "Mrrp! Your highlight for today is ready"
            else -> "Mrrp! Your ${set.size} highlights are ready"
        }
        val quote = "“${first.text}”"
        val from = book?.title ?: ""
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(quote)
            .setSubText("Tap to read and rate")
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (from.isNotEmpty()) "$quote\n$from" else quote))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = Repository.get(context)
                repo.ensureSet()
                if (repo.settingsStore.current().reminder) Reminders.showIfAny(context)
                Widgets.refresh(context)
            } finally {
                Reminders.scheduleFromSettings(context)
                pending.finish()
            }
        }
    }
}

/** Alarms are wiped when the phone restarts or the clock changes, so set them again. Also runs when you allow exact times. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                Reminders.scheduleFromSettings(context)
                Repository.get(context).ensureSet()
                Widgets.refresh(context)
            } finally {
                pending.finish()
            }
        }
    }
}
