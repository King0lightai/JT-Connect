package com.connectcompanion.app.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.connectcompanion.app.ConnectApp
import com.connectcompanion.app.MainActivity
import com.connectcompanion.app.R
import com.connectcompanion.app.ui.duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps a recording alive in the background and puts pause/stop controls in the notification. */
class RecordingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val controller get() = (application as ConnectApp).container.recorder

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Voice recording", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while a voice note is recording"
                setShowBadge(false)
            }
        )
        scope.launch {
            // Rebuild only when pause state or title changes; the chronometer ticks on its own.
            controller.state.map { (it as? RecState.Active)?.let { a -> a.paused to a.title } }.distinctUntilChanged().collect {
                val s = controller.state.value as? RecState.Active ?: return@collect
                nm.notify(NOTIFICATION_ID, build(s))
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> controller.togglePause()
            ACTION_STOP -> controller.stop()
        }
        val state = controller.state.value as? RecState.Active
        if (state == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, build(state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
        return START_NOT_STICKY
    }

    private fun build(s: RecState.Active): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(action: String, code: Int) = PendingIntent.getService(
            this, code, Intent(this, RecordingService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mic)
            .setContentTitle(if (s.paused) "Paused · ${s.elapsedMs.duration()}" else "Recording")
            .setContentText(s.title)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setUsesChronometer(!s.paused)
            .setWhen(System.currentTimeMillis() - s.elapsedMs)
            .setShowWhen(!s.paused)
            .addAction(0, if (s.paused) "Resume" else "Pause", action(ACTION_TOGGLE, 1))
            .addAction(0, "Stop & save", action(ACTION_STOP, 2))
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "recording"
        private const val NOTIFICATION_ID = 42
        const val ACTION_TOGGLE = "com.connectcompanion.app.recording.TOGGLE"
        const val ACTION_STOP = "com.connectcompanion.app.recording.STOP"
    }
}
