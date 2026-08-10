package com.example.trackgym.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.trackgym.data.local.converter.TrackGymTypeConverters
import com.example.trackgym.data.local.dao.ExerciseDao
import com.example.trackgym.data.local.entity.ExerciseEntity

/**
 * App Room database. Schema export is enabled; every version bump needs a [Migration]
 * in [AppDatabaseMigrations] and a matching migration test.
 *
 * Do not call `fallbackToDestructiveMigration()` in release — silent data loss.
 */
@Database(
    entities = [ExerciseEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(TrackGymTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao

    companion object {
        const val NAME = "trackgym.db"

        fun build(context: Context): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, NAME)
            .apply {
                AppDatabaseMigrations.ALL.forEach { addMigrations(it) }
            }
            .build()
    }
}
