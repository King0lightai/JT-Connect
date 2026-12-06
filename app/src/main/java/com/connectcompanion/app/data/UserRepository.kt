package com.connectcompanion.app.data

import android.content.Context
import com.connectcompanion.app.data.db.ActionEntity
import com.connectcompanion.app.data.db.AppDatabase
import com.connectcompanion.app.data.db.ContactEntity
import com.connectcompanion.app.data.db.NoteEntity
import com.connectcompanion.app.data.db.RecordingEntity
import com.connectcompanion.app.data.db.SessionStateEntity
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.util.UUID

/** Everything the attendee writes. All of it lives in the app's private storage on the phone. */
class UserRepository(private val context: Context, val db: AppDatabase) {
    val audioDir: File get() = File(context.filesDir, "audio").apply { mkdirs() }

    fun newId(): String = UUID.randomUUID().toString()

    // ---- Session picks ----
    fun sessionStates(conf: String): Flow<List<SessionStateEntity>> = db.sessionState().observe(conf)
    suspend fun sessionStatesNow(conf: String) = db.sessionState().all(conf)

    suspend fun updateSession(conf: String, id: String, change: (SessionStateEntity) -> SessionStateEntity) {
        val current = db.sessionState().get(conf, id) ?: SessionStateEntity(conf, id)
        db.sessionState().upsert(change(current).copy(updatedAt = System.currentTimeMillis()))
    }

    // ---- Notes ----
    fun notes(conf: String): Flow<List<NoteEntity>> = db.notes().observe(conf)
    suspend fun note(id: String) = db.notes().get(id)
    suspend fun saveNote(n: NoteEntity) = db.notes().upsert(n.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteNote(id: String) {
        db.recordings().forNoteNow(id).forEach { deleteRecording(it) }
        db.notes().delete(id)
    }

    // ---- Voice ----
    fun recordings(conf: String): Flow<List<RecordingEntity>> = db.recordings().observe(conf)
    fun recordingsForNote(noteId: String): Flow<List<RecordingEntity>> = db.recordings().forNote(noteId)
    fun recordingFile(r: RecordingEntity) = File(audioDir, r.fileName)
    fun newRecordingFile(id: String) = File(audioDir, "$id.m4a")
    suspend fun saveRecording(r: RecordingEntity) = db.recordings().upsert(r)

    suspend fun deleteRecording(r: RecordingEntity) {
        recordingFile(r).delete()
        db.recordings().delete(r)
    }

    // ---- People ----
    fun contacts(conf: String): Flow<List<ContactEntity>> = db.contacts().observe(conf)
    suspend fun contact(id: String) = db.contacts().get(id)
    suspend fun saveContact(c: ContactEntity) = db.contacts().upsert(c.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteContact(id: String) = db.contacts().delete(id)

    // ---- Action items ----
    fun actions(conf: String): Flow<List<ActionEntity>> = db.actions().observe(conf)
    suspend fun saveAction(a: ActionEntity) = db.actions().upsert(a)
    suspend fun deleteAction(id: String) = db.actions().delete(id)
}
