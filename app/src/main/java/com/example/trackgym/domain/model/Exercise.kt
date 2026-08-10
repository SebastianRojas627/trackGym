package com.example.trackgym.domain.model

data class Exercise(
    val id: Long = 0L,
    val uuid: String,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup>,
    val equipment: Equipment,
    val trackingType: TrackingType,
    val isCustom: Boolean,
    val isHidden: Boolean,
    val note: String?,
)
