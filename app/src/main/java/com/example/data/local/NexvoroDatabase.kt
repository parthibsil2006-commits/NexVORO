package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        VideoProjectEntity::class,
        TimelineClipEntity::class,
        DetectedMomentEntity::class,
        ExportRecordEntity::class,
        CustomMemeAssetEntity::class,
        SavedDocumentEntity::class,
        ScheduledPublishEntity::class,
        NexvoroChatSessionEntity::class,
        NexvoroChatLogEntity::class,
        NexvoroMemoryEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class NexvoroDatabase : RoomDatabase() {
    abstract fun nexvoroDao(): NexvoroDao

    companion object {
        @Volatile
        private var INSTANCE: NexvoroDatabase? = null

        fun getInstance(context: Context): NexvoroDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexvoroDatabase::class.java,
                    "nexvoro_ai_studio.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
