package com.connectcompanion.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionStateDao {
    @Query("SELECT * FROM session_state WHERE conferenceId = :conf")
    fun observe(conf: String): Flow<List<SessionStateEntity>>

    @Query("SELECT * FROM session_state WHERE conferenceId = :conf")
    suspend fun all(conf: String): List<SessionStateEntity>

    @Query("SELECT * FROM session_state WHERE conferenceId = :conf AND sessionId = :id")
    suspend fun get(conf: String, id: String): SessionStateEntity?

    @Query("SELECT * FROM session_state") suspend fun allEverywhere(): List<SessionStateEntity>
    @Upsert suspend fun upsert(s: SessionStateEntity)
    @Upsert suspend fun upsertAll(s: List<SessionStateEntity>)
    @Query("DELETE FROM session_state") suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE conferenceId = :conf ORDER BY updatedAt DESC")
    fun observe(conf: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): NoteEntity?

    @Query("SELECT * FROM notes") suspend fun everything(): List<NoteEntity>
    @Upsert suspend fun upsert(n: NoteEntity)
    @Upsert suspend fun upsertAll(n: List<NoteEntity>)
    @Query("DELETE FROM notes WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM notes") suspend fun clear()
}

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings WHERE conferenceId = :conf ORDER BY createdAt DESC")
    fun observe(conf: String): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE noteId = :noteId ORDER BY createdAt")
    fun forNote(noteId: String): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE id = :id") suspend fun get(id: String): RecordingEntity?
    @Query("SELECT * FROM recordings WHERE noteId = :noteId") suspend fun forNoteNow(noteId: String): List<RecordingEntity>
    @Query("SELECT * FROM recordings") suspend fun everything(): List<RecordingEntity>
    @Upsert suspend fun upsert(r: RecordingEntity)
    @Upsert suspend fun upsertAll(r: List<RecordingEntity>)
    @Delete suspend fun delete(r: RecordingEntity)
    @Query("DELETE FROM recordings") suspend fun clear()
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts WHERE conferenceId = :conf ORDER BY createdAt DESC")
    fun observe(conf: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE id = :id") suspend fun get(id: String): ContactEntity?
    @Query("SELECT * FROM contacts") suspend fun everything(): List<ContactEntity>
    @Upsert suspend fun upsert(c: ContactEntity)
    @Upsert suspend fun upsertAll(c: List<ContactEntity>)
    @Query("DELETE FROM contacts WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM contacts") suspend fun clear()
}

@Dao
interface ActionDao {
    @Query("SELECT * FROM actions WHERE conferenceId = :conf ORDER BY done, createdAt DESC")
    fun observe(conf: String): Flow<List<ActionEntity>>

    @Query("SELECT * FROM actions") suspend fun everything(): List<ActionEntity>
    @Upsert suspend fun upsert(a: ActionEntity)
    @Upsert suspend fun upsertAll(a: List<ActionEntity>)
    @Query("DELETE FROM actions WHERE id = :id") suspend fun delete(id: String)
    @Query("DELETE FROM actions") suspend fun clear()
}
