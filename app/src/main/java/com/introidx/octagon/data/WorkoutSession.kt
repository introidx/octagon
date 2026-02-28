package com.introidx.octagon.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_sessions")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val username: String,
    val exerciseType: String,
    val muscleGroup: String,
    val timeMinutes: Int,
    val reps: Int,
    val caloriesBurn: Int,
    val dateEpochMillis: Long
)

