package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ContactEntity::class, MessageEntity::class, NoteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TuniDatabase : RoomDatabase() {
    abstract fun tuniDao(): TuniDao

    companion object {
        @Volatile
        private var INSTANCE: TuniDatabase? = null

        fun getInstance(context: Context): TuniDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TuniDatabase::class.java,
                    "tuni_companion.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
