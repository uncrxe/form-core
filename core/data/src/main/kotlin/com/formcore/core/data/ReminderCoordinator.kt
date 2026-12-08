package com.formcore.core.data

import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.datastore.ProfilePreferencesGateway
import com.formcore.core.model.AppSettings
import com.formcore.core.model.SportSession
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class ReminderScheduleInput(
    val settings: AppSettings,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
)

interface ReminderScheduleInputProvider {
    suspend fun readScheduleInput(): ReminderScheduleInput
}

@Singleton
class DefaultReminderScheduleInputProvider @Inject constructor(
    private val preferencesGateway: ProfilePreferencesGateway,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
) : ReminderScheduleInputProvider {
    override suspend fun readScheduleInput(): ReminderScheduleInput {
        val settings = preferencesGateway.settingsFlow.first()
        val weeklySchedule = weeklyScheduleDao.observeWeeklySchedule()
            .firstOrNull()
            .orEmpty()
            .map { it.toDomain() }
        val workoutSessions = workoutSessionDao.getCompletedSessionsSnapshot()
            .map { it.toDomain() }
        val sportSessions = sportSessionDao.observeAllSportSessions()
            .firstOrNull()
            .orEmpty()
            .map { it.toDomain() }
        return ReminderScheduleInput(
            settings = settings,
            weeklySchedule = weeklySchedule,
            workoutSessions = workoutSessions,
            sportSessions = sportSessions,
        )
    }
}

interface ReminderCoordinator {
    suspend fun syncScheduledReminders()
    suspend fun cancelAllReminders()
}

object NoOpReminderCoordinator : ReminderCoordinator {
    override suspend fun syncScheduledReminders() = Unit
    override suspend fun cancelAllReminders() = Unit
}
