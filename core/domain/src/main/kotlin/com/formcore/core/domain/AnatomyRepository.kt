package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

data class AnatomySnapshot(
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val userProfile: UserProfile? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val anatomyResetTimeMs: Long? = null,
)

interface AnatomyRepository {
    fun observeAnatomyData(): Flow<AnatomySnapshot>
    suspend fun resetMuscleStats(nowMs: Long = System.currentTimeMillis())
    suspend fun clearAnatomyReset()
}
