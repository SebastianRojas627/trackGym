package com.example.trackgym.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.trackgym.data.local.entity.ExerciseEntity
import com.example.trackgym.domain.model.Equipment
import com.example.trackgym.domain.model.MuscleGroup
import com.example.trackgym.domain.model.TrackingType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class ExerciseDaoTest {
    private lateinit var database: AppDatabase

    @Before
    fun createDb() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database =
            Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        database.close()
    }

    @Test
    fun upsertAndQuery_roundTripsExercise() = runBlocking {
        val entity =
            ExerciseEntity(
                uuid = "b1f0a000-0000-4000-8000-000000000010",
                name = "Barbell Squat",
                primaryMuscle = MuscleGroup.QUADS,
                secondaryMuscles = listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS),
                equipment = Equipment.BARBELL,
                trackingType = TrackingType.WEIGHT_AND_REPS,
                isCustom = false,
                isHidden = false,
                note = null,
            )

        val id = database.exerciseDao().upsert(entity)
        val loaded = database.exerciseDao().getById(id)

        assertNotNull(loaded)
        assertEquals(entity.uuid, loaded!!.uuid)
        assertEquals(entity.name, loaded.name)
        assertEquals(entity.primaryMuscle, loaded.primaryMuscle)
        assertEquals(entity.secondaryMuscles, loaded.secondaryMuscles)
        assertEquals(entity.equipment, loaded.equipment)
        assertEquals(entity.trackingType, loaded.trackingType)

        val all = database.exerciseDao().observeAll().first()
        assertEquals(1, all.size)
        assertEquals(entity.name, all.first().name)
    }
}
