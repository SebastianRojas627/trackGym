package com.example.trackgym.di

import android.content.Context
import com.example.trackgym.data.local.AppDatabase
import com.example.trackgym.data.repository.RoomExerciseRepository
import com.example.trackgym.domain.repository.ExerciseRepository

/**
 * Manual composition root. Build Room, DataStore, repositories, and use cases here as features land.
 * ViewModels receive dependencies via factories — never construct persistence inside a ViewModel.
 */
class AppContainer(
    context: Context,
) {
    private val appContext = context.applicationContext

    val applicationContext: Context
        get() = appContext

    val database: AppDatabase =
        AppDatabase.build(appContext).also { db ->
            // Open on launch so schema / migration failures surface at startup.
            db.openHelper.writableDatabase
        }

    val exerciseRepository: ExerciseRepository =
        RoomExerciseRepository(database.exerciseDao())
}
