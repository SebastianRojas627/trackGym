package com.example.trackgym.data.repository

import com.example.trackgym.data.local.dao.ExerciseDao
import com.example.trackgym.data.mapper.ExerciseMapper
import com.example.trackgym.domain.model.Exercise
import com.example.trackgym.domain.repository.ExerciseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomExerciseRepository(
    private val exerciseDao: ExerciseDao,
) : ExerciseRepository {
    override fun observeAll(): Flow<List<Exercise>> = exerciseDao.observeAll().map { entities ->
        entities.map(ExerciseMapper::toDomain)
    }

    override suspend fun getById(id: Long): Exercise? = withContext(Dispatchers.IO) {
        exerciseDao.getById(id)?.let(ExerciseMapper::toDomain)
    }

    override suspend fun upsert(exercise: Exercise): Long = withContext(Dispatchers.IO) {
        exerciseDao.upsert(ExerciseMapper.toEntity(exercise))
    }
}
