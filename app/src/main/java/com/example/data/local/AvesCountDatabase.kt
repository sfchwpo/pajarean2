package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CaptureEntity::class,
        SpeciesGroupEntity::class,
        DetectionBoxEntity::class,
        RecentSpeciesEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AvesCountDatabase : RoomDatabase() {
    abstract fun birdSurveyDao(): BirdSurveyDao

    companion object {
        const val DATABASE_NAME = "avescount_surveys.db"

        @Volatile
        private var instance: AvesCountDatabase? = null

        fun getInstance(context: Context): AvesCountDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AvesCountDatabase::class.java,
                    DATABASE_NAME
                )
                    .build()
                    .also { instance = it }
            }
        }

        fun createInMemory(context: Context): AvesCountDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                AvesCountDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
