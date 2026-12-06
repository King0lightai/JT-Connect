package com.connectcompanion.app

import android.app.Application
import com.connectcompanion.app.audio.AudioPlayer
import com.connectcompanion.app.audio.RecordingController
import com.connectcompanion.app.data.BackupManager
import com.connectcompanion.app.data.ConferenceStore
import com.connectcompanion.app.data.SettingsStore
import com.connectcompanion.app.data.UserRepository
import com.connectcompanion.app.data.db.AppDatabase
import com.connectcompanion.app.reminders.Reminders

class AppContainer(app: Application) {
    val db = AppDatabase.build(app)
    val conference = ConferenceStore(app)
    val user = UserRepository(app, db)
    val settings = SettingsStore(app)
    val recorder = RecordingController(app, user)
    val player = AudioPlayer()
    val backup = BackupManager(app, user)
    val reminders = Reminders(app)
}

class ConnectApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.ensureChannel(this)
        Reminders.rescheduleAll(this)
    }
}
