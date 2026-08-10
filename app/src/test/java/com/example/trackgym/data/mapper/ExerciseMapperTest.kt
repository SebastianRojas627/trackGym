package com.example.trackgym.data.mapper

import com.example.trackgym.domain.model.Equipment
import com.example.trackgym.domain.model.Exercise
import com.example.trackgym.domain.model.MuscleGroup
import com.example.trackgym.domain.model.TrackingType
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseMapperTest {
    @Test
    fun roundTrip_preservesAllFields() {
        val domain =
            Exercise(
                id = 42L,
                uuid = "b1f0a000-0000-4000-8000-000000000001",
                name = "Barbell Bench Press",
                primaryMuscle = MuscleGroup.CHEST,
                secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.FRONT_DELTS),
                equipment = Equipment.BARBELL,
                trackingType = TrackingType.WEIGHT_AND_REPS,
                isCustom = false,
                isHidden = false,
                note = "Pause at chest",
            )

        val entity = ExerciseMapper.toEntity(domain)
        val restored = ExerciseMapper.toDomain(entity)

        assertEquals(domain, restored)
    }

    @Test
    fun roundTrip_emptySecondaryMusclesAndNullNote() {
        val domain =
            Exercise(
                id = 0L,
                uuid = "b1f0a000-0000-4000-8000-000000000002",
                name = "Plank",
                primaryMuscle = MuscleGroup.ABS,
                secondaryMuscles = emptyList(),
                equipment = Equipment.BODYWEIGHT,
                trackingType = TrackingType.DURATION,
                isCustom = true,
                isHidden = true,
                note = null,
            )

        val restored = ExerciseMapper.toDomain(ExerciseMapper.toEntity(domain))

        assertEquals(domain, restored)
        assertEquals(emptyList<MuscleGroup>(), restored.secondaryMuscles)
    }
}
