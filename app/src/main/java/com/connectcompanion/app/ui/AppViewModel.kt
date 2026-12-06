package com.connectcompanion.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.connectcompanion.app.ConnectApp
import com.connectcompanion.app.data.AppSettings
import com.connectcompanion.app.data.Conference
import com.connectcompanion.app.data.db.ActionEntity
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.data.db.NoteEntity
import com.connectcompanion.app.data.db.RecordingEntity
import com.connectcompanion.app.data.db.SessionStateEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** One shared view of the active conference and everything the attendee has written for it. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    val container = (app as ConnectApp).container
    private val user = container.user

    val conference: StateFlow<Conference> = container.conference.conference
    private val confId get() = conference.value.id

    private fun <T> perConference(default: T, source: (String) -> kotlinx.coroutines.flow.Flow<T>): StateFlow<T> =
        conference.flatMapLatest { source(it.id) }.stateIn(viewModelScope, SharingStarted.Eagerly, default)

    val states: StateFlow<Map<String, SessionStateEntity>> =
        perConference(emptyMap()) { id -> user.sessionStates(id).map { l -> l.associateBy { it.sessionId } } }
    val notes: StateFlow<List<NoteEntity>> = perConference(emptyList()) { user.notes(it) }
    val recordings: StateFlow<List<RecordingEntity>> = perConference(emptyList()) { user.recordings(it) }
    val contacts: StateFlow<List<ContactEntity>> = perConference(emptyList()) { user.contacts(it) }
    val actions: StateFlow<List<ActionEntity>> = perConference(emptyList()) { user.actions(it) }
    val settings: StateFlow<AppSettings> = container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        // Keep reminders in step with stars and settings.
        viewModelScope.launch {
            combine(conference, states, settings) { c, s, set -> Triple(c, s, set) }.collect { (c, s, set) ->
                container.reminders.schedule(c, s.values.filter { it.starred }.map { it.sessionId }.toSet(), set.reminders, set.reminderMinutes)
            }
        }
    }

    /** Wall-clock time at the conference, so "now" is right even before you change time zones. */
    fun nowAtConference(): LocalDateTime = LocalDateTime.now(conference.value.timezone)

    fun toggleStar(sessionId: String) = viewModelScope.launch { user.updateSession(confId, sessionId) { it.copy(starred = !it.starred) } }
    fun setAttended(sessionId: String, attended: Boolean) =
        viewModelScope.launch { user.updateSession(confId, sessionId) { it.copy(attended = attended) } }
    fun setRating(sessionId: String, rating: Int) = viewModelScope.launch { user.updateSession(confId, sessionId) { it.copy(rating = rating) } }

    fun addAction(text: String, sessionId: String? = null, noteId: String? = null) = viewModelScope.launch {
        if (text.isNotBlank()) user.saveAction(ActionEntity(user.newId(), confId, text.trim(), false, sessionId, noteId, System.currentTimeMillis()))
    }
    fun toggleAction(a: ActionEntity) = viewModelScope.launch { user.saveAction(a.copy(done = !a.done)) }
    fun deleteAction(id: String) = viewModelScope.launch { user.deleteAction(id) }

    fun deleteRecording(r: RecordingEntity) = viewModelScope.launch {
        if (container.player.state.value.id == r.id) container.player.stop()
        user.deleteRecording(r)
    }

    fun setReminders(on: Boolean) = viewModelScope.launch { container.settings.setReminders(on) }
    fun setReminderMinutes(m: Int) = viewModelScope.launch { container.settings.setReminderMinutes(m) }

    suspend fun noteNow(id: String) = user.note(id)
    suspend fun contactNow(id: String) = user.contact(id)
    suspend fun saveNote(n: NoteEntity) = user.saveNote(n)
    suspend fun deleteNote(id: String) = user.deleteNote(id)
    suspend fun saveContact(c: ContactEntity) = user.saveContact(c)
    suspend fun deleteContact(id: String) = user.deleteContact(id)
    fun newId() = user.newId()
    suspend fun settingsNow() = settings.first()
}
