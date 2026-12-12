package com.formcore.core.domain

import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class StatisticsSnapshot(
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val userProfile: UserProfile? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val programs: List<WorkoutProgram> = emptyList(),
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
)

interface StatisticsRepository {
    fun observeStatisticsData(): Flow<StatisticsSnapshot>
    suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession>
    suspend fun saveSportSession(session: SportSession): Result<SportSession>
    suspend fun deleteStrengthSession(sessionId: String)
    suspend fun deleteSportSession(sessionId: String)
    suspend fun acceptAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<List<String>>
    suspend fun dismissAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<Unit>
}
