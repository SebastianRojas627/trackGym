package com.example.trackgym.data.local.converter

import androidx.room.TypeConverter
import com.example.trackgym.domain.model.Equipment
import com.example.trackgym.domain.model.MuscleGroup
import com.example.trackgym.domain.model.TrackingType

class TrackGymTypeConverters {
    @TypeConverter
    fun fromMuscleGroup(value: MuscleGroup): String = value.name

    @TypeConverter
    fun toMuscleGroup(value: String): MuscleGroup = MuscleGroup.valueOf(value)

    @TypeConverter
    fun fromEquipment(value: Equipment): String = value.name

    @TypeConverter
    fun toEquipment(value: String): Equipment = Equipment.valueOf(value)

    @TypeConverter
    fun fromTrackingType(value: TrackingType): String = value.name

    @TypeConverter
    fun toTrackingType(value: String): TrackingType = TrackingType.valueOf(value)

    @TypeConverter
    fun fromMuscleGroupList(value: List<MuscleGroup>): String = value.joinToString(separator = ",") { it.name }

    @TypeConverter
    fun toMuscleGroupList(value: String): List<MuscleGroup> {
        if (value.isBlank()) return emptyList()
        return value.split(',').map { MuscleGroup.valueOf(it) }
    }
}
