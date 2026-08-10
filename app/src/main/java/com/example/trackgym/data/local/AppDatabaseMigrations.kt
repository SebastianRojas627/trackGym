package com.example.trackgym.data.local

import androidx.room.migration.Migration

/**
 * Additive Room migrations for [AppDatabase].
 *
 * Later slices append `MIGRATION_n_n+1` here and cover each with a migration test.
 * Never enable `fallbackToDestructiveMigration()` in release builds — a failed migration
 * is total data loss for this offline-only app.
 */
object AppDatabaseMigrations {
    val ALL: Array<Migration> = emptyArray()
}
