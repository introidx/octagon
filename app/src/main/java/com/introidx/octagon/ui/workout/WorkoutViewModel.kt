package com.introidx.octagon.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.introidx.octagon.data.WorkoutRepository
import com.introidx.octagon.data.WorkoutSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WorkoutViewModel(private val repository: WorkoutRepository) : ViewModel() {
    val sessions: StateFlow<List<WorkoutSession>> = repository
        .getSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val todaySessions: StateFlow<List<WorkoutSession>> = sessions
        .map { all ->
            val today: LocalDate = LocalDate.now()
            val zone: ZoneId = ZoneId.systemDefault()
            all.filter { session ->
                val sessionDay: LocalDate = Instant.ofEpochMilli(session.dateEpochMillis)
                    .atZone(zone)
                    .toLocalDate()
                sessionDay == today
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun seedDemoIfEmpty() {
        viewModelScope.launch {
            if (!repository.hasSessions()) {
                val now = System.currentTimeMillis()

                repository.addSession(
                    WorkoutSession(
                        username = "demo_user",
                        exerciseType = "Push Ups",
                        muscleGroup = "Chest",
                        timeMinutes = 10,
                        reps = 30,
                        caloriesBurn = 120,
                        dateEpochMillis = now
                    )
                )

                repository.addSession(
                    WorkoutSession(
                        username = "demo_user",
                        exerciseType = "Squat",
                        muscleGroup = "Legs",
                        timeMinutes = 12,
                        reps = 20,
                        caloriesBurn = 140,
                        dateEpochMillis = now
                    )
                )
            }
        }
    }

    fun addSession(session: WorkoutSession) {
        viewModelScope.launch {
            repository.addSession(session)
        }
    }

    companion object {
        fun provideFactory(repository: WorkoutRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(WorkoutViewModel::class.java))
                    return WorkoutViewModel(repository) as T
                }
            }
    }
}
