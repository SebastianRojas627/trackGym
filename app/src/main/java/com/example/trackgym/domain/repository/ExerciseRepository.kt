package com.example.trackgym.domain.repository

import com.example.trackgym.domain.model.Exercise
import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    fun observeAll(): Flow<List<Exercise>>

    suspend fun getById(id: Long): Exercise?

    suspend fun upsert(exercise: Exercise): Long
}
