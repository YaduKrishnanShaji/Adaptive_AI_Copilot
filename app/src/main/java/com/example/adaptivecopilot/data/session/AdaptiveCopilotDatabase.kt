package com.example.adaptivecopilot.data.session

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [DriveSession::class], version = 3, exportSchema = false)
abstract class AdaptiveCopilotDatabase : RoomDatabase() {
    abstract fun driveSessionDao(): DriveSessionDao

    companion object {
        @Volatile
        private var INSTANCE: AdaptiveCopilotDatabase? = null

        fun getInstance(context: Context): AdaptiveCopilotDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdaptiveCopilotDatabase::class.java,
                    "adaptive_copilot_db"
                )
                .fallbackToDestructiveMigration() // For development - in production, add proper migration
                .build().also { INSTANCE = it }
            }
        }
    }
}

