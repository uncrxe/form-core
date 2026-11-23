package com.formcore.core.database.di

import android.content.Context
import androidx.room.Room
import com.formcore.core.database.FormDatabase
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideFormDatabase(@ApplicationContext context: Context): FormDatabase =
        Room.databaseBuilder(
            context,
            FormDatabase::class.java,
            "form_core.db",
        ).build()

    @Provides
    fun provideUserProfileDao(db: FormDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideWorkoutProgramDao(db: FormDatabase): WorkoutProgramDao = db.workoutProgramDao()

    @Provides
    fun provideWorkoutSessionDao(db: FormDatabase): WorkoutSessionDao = db.workoutSessionDao()

    @Provides
    fun provideSportSessionDao(db: FormDatabase): SportSessionDao = db.sportSessionDao()

    @Provides
    fun provideWeeklyScheduleDao(db: FormDatabase): WeeklyScheduleDao = db.weeklyScheduleDao()

    @Provides
    fun provideActivityDayDao(db: FormDatabase): ActivityDayDao = db.activityDayDao()

    @Provides
    fun provideProfileDetailsDao(db: FormDatabase): ProfileDetailsDao = db.profileDetailsDao()
}
