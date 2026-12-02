package com.formcore.feature.programs

import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay

data class ProgramsUiState(
    val isLoading: Boolean = true,
    val programs: List<ProgramItemAnalysis> = emptyList(),
    val filteredPrograms: List<ProgramItemAnalysis> = emptyList(),
    val selectedProgram: ProgramItemAnalysis? = null,
    val selectedDetailTab: ProgramsDetailTab = ProgramsDetailTab.OVERVIEW,
    val statusFilter: ProgramStatusFilter = ProgramStatusFilter.ALL,
    val typeFilter: ProgramTypeFilter = ProgramTypeFilter.ALL,
    val summary: ProgramsWorkspaceSummary = ProgramsWorkspaceSummary(),
    val statusCounts: Map<ProgramStatusFilter, Int> = emptyMap(),

    // Context & Catalog
    val allCatalogExercises: List<ExerciseLibraryItem> = emptyList(),
    val equipmentList: List<EquipmentItem> = DEFAULT_EQUIPMENT_LIST,
    val userParameters: UserFitnessParameters = EMPTY_USER_FITNESS_PARAMETERS,
    val profile: UserProfile? = null,
    val weeklySchedule: List<WeeklyScheduleDay> = emptyList(),

    // Sheets & Dialogs
    val builderDraft: WeeklyBuilderDraft? = null,
    val generatorDraft: ProgramGeneratorDraft? = null,
    val isGenerating: Boolean = false,
    val isApplyingProgression: Boolean = false,
    val generatorErrorMessage: String? = null,
    val confirmDeleteProgramId: String? = null,
    val confirmDeleteProgramName: String? = null,
    val noticeBanner: String? = null,
    val errorMessage: String? = null,
) {
    val selectedEquipmentCount: Int
        get() = equipmentList.count { it.isEnabledForGeneration() }
}
