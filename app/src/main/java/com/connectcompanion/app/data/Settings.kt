package com.connectcompanion.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

data class AppSettings(
    val reminders: Boolean = true,
    val reminderMinutes: Int = 10,
    val myName: String = "",
)

class SettingsStore(private val context: Context) {
    private val reminders = booleanPreferencesKey("reminders")
    private val minutes = intPreferencesKey("reminder_minutes")

    val settings: Flow<AppSettings> = context.dataStore.data.map {
        AppSettings(reminders = it[reminders] ?: true, reminderMinutes = it[minutes] ?: 10)
    }

    suspend fun setReminders(on: Boolean) = context.dataStore.edit { it[reminders] = on }
    suspend fun setReminderMinutes(m: Int) = context.dataStore.edit { it[minutes] = m }
}
