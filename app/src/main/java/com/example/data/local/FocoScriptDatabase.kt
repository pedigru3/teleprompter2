package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TeleprompterScriptEntity::class, RecordedVideoEntity::class],
    version = 1,
    exportSchema = false
)
abstract class FocoScriptDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile
        private var INSTANCE: FocoScriptDatabase? = null

        fun getInstance(context: Context): FocoScriptDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FocoScriptDatabase::class.java,
                    "focoscript_studio.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
