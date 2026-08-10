package com.example.trackgym.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.trackgym.domain.model.Equipment
import com.example.trackgym.domain.model.MuscleGroup
import com.example.trackgym.domain.model.TrackingType

@Entity(
    tableName = "exercises",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["name"], unique = true),
    ],
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val uuid: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE)
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup>,
    val equipment: Equipment,
    val trackingType: TrackingType,
    val isCustom: Boolean,
    val isHidden: Boolean,
    val note: String?,
)
