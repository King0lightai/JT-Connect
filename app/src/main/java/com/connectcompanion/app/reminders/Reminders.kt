package com.connectcompanion.app.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.connectcompanion.app.ConnectApp
import com.connectcompanion.app.MainActivity
import com.connectcompanion.app.R
import com.connectcompanion.app.data.Conference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * "Starts in 10 minutes" notifications for starred sessions. Uses inexact alarms (no special
 * permission); they land within a minute or two, which is fine for walking to a room.
 */
class Reminders(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    /** Re-plans every reminder from the current picks. Cheap; call after any star change. */
    fun schedule(conf: Conference, starred: Set<String>, enabled: Boolean, minutesBefore: Int) {
        val now = System.currentTimeMillis()
        conf.sessions.forEachIndexed { index, s ->
            val pi = pending(s.id, index, s.title, s.location, create = enabled && s.id in starred) ?: return@forEachIndexed
            val at = s.startAt.atZone(conf.timezone).toInstant().toEpochMilli() - minutesBefore * 60_000L
            if (enabled && s.id in starred && at > now) {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                alarms.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun pending(id: String, code: Int, title: String, location: String?, create: Boolean): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction("com.connectcompanion.app.REMIND.$id")
            .putExtra("id", id).putExtra("title", title).putExtra("location", location)
        val flags = PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, code, intent, flags)
    }

    companion object {
        const val CHANNEL = "session_reminders"

        fun ensureChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "Session reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "A heads-up before sessions you starred"
                }
            )
        }

        /** Re-plans from stored state (after reboot or app start). */
        fun rescheduleAll(context: Context) {
            val container = (context.applicationContext as ConnectApp).container
            CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
                val conf = container.conference.conference.value
                val settings = container.settings.settings.first()
                val starred = container.user.sessionStatesNow(conf.id).filter { it.starred }.map { it.sessionId }.toSet()
                container.reminders.schedule(conf, starred, settings.reminders, settings.reminderMinutes)
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id") ?: return
        Reminders.ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, id.hashCode(),
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_SESSION, id)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val location = intent.getStringExtra("location")
        val n = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_event)
            .setContentTitle(intent.getStringExtra("title"))
            .setContentText(if (location.isNullOrBlank()) "Starting soon" else "Starting soon · $location")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id.hashCode(), n) } // no-op without permission
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Reminders.rescheduleAll(context)
    }
}
