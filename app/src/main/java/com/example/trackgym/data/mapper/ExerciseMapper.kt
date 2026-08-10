package com.example.trackgym.data.mapper

import com.example.trackgym.data.local.entity.ExerciseEntity
import com.example.trackgym.domain.model.Exercise

object ExerciseMapper {
    fun toDomain(entity: ExerciseEntity): Exercise = Exercise(
        id = entity.id,
        uuid = entity.uuid,
        name = entity.name,
        primaryMuscle = entity.primaryMuscle,
        secondaryMuscles = entity.secondaryMuscles,
        equipment = entity.equipment,
        trackingType = entity.trackingType,
        isCustom = entity.isCustom,
        isHidden = entity.isHidden,
        note = entity.note,
    )

    fun toEntity(domain: Exercise): ExerciseEntity = ExerciseEntity(
        id = domain.id,
        uuid = domain.uuid,
        name = domain.name,
        primaryMuscle = domain.primaryMuscle,
        secondaryMuscles = domain.secondaryMuscles,
        equipment = domain.equipment,
        trackingType = domain.trackingType,
        isCustom = domain.isCustom,
        isHidden = domain.isHidden,
        note = domain.note,
    )
}
