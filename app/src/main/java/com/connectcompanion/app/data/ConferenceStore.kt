package com.connectcompanion.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** The active conference pack: an imported one in app storage, else the one built into the APK. */
class ConferenceStore(private val context: Context) {
    private val imported = File(context.filesDir, "conference.json")

    private val _conference = MutableStateFlow(load())
    val conference: StateFlow<Conference> = _conference.asStateFlow()

    val isImported: Boolean get() = imported.exists()

    private fun builtIn(): Conference =
        ConferenceParser.parse(context.assets.open("conference.json").bufferedReader().use { it.readText() })

    private fun load(): Conference =
        if (imported.exists()) runCatching { ConferenceParser.parse(imported.readText()) }.getOrElse { builtIn() } else builtIn()

    /** Validates and activates a pack. Throws with a readable message when it's not a valid pack. */
    suspend fun import(json: String): Conference = withContext(Dispatchers.IO) {
        val conf = ConferenceParser.parse(json)
        imported.writeText(json)
        _conference.value = conf
        conf
    }

    suspend fun resetToBuiltIn(): Conference = withContext(Dispatchers.IO) {
        imported.delete()
        builtIn().also { _conference.value = it }
    }
}
