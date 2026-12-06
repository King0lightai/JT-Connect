package com.connectcompanion.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Your picks for a session. Keyed by conference + session id so an updated pack keeps them. */
@Entity(tableName = "session_state", primaryKeys = ["conferenceId", "sessionId"])
data class SessionStateEntity(
    val conferenceId: String,
    val sessionId: String,
    val starred: Boolean = false,
    val attended: Boolean = false,
    val rating: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "notes", indices = [Index("conferenceId"), Index("sessionId")])
data class NoteEntity(
    @PrimaryKey val id: String,
    val conferenceId: String,
    val sessionId: String?,
    val title: String,
    val body: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "recordings", indices = [Index("noteId"), Index("sessionId")])
data class RecordingEntity(
    @PrimaryKey val id: String,
    val conferenceId: String,
    val noteId: String?,
    val sessionId: String?,
    val fileName: String,
    val title: String,
    val durationMs: Long,
    val createdAt: Long,
)

@Entity(tableName = "contacts", indices = [Index("conferenceId")])
data class ContactEntity(
    @PrimaryKey val id: String,
    val conferenceId: String,
    val name: String,
    val company: String = "",
    val role: String = "",
    val phone: String = "",
    val email: String = "",
    val website: String = "",
    val notes: String = "",
    val followUp: Boolean = false,
    val sessionId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** A takeaway to do back at the office. */
@Entity(tableName = "actions", indices = [Index("conferenceId")])
data class ActionEntity(
    @PrimaryKey val id: String,
    val conferenceId: String,
    val text: String,
    val done: Boolean = false,
    val sessionId: String? = null,
    val noteId: String? = null,
    val createdAt: Long,
)
