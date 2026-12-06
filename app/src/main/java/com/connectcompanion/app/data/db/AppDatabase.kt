package com.connectcompanion.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SessionStateEntity::class, NoteEntity::class, RecordingEntity::class, ContactEntity::class, ActionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionState(): SessionStateDao
    abstract fun notes(): NoteDao
    abstract fun recordings(): RecordingDao
    abstract fun contacts(): ContactDao
    abstract fun actions(): ActionDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "connect.db").build()
    }
}
