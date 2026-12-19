package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.EQUIPMENT_OPTIONS_CONFIG
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation

@Composable
internal fun ExerciseCatalogContent(
    state: WorkoutsUiState,
    onSearchChanged: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectSubCategory: (String) -> Unit,
    onSelectEquipment: (String) -> Unit,
    onSelectLocation: (CatalogLocationFilter) -> Unit,
    onSelectDifficulty: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleAdvancedFilters: () -> Unit,
    onResetFilters: () -> Unit,
    onToggleExpandExercise: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenCreateCustom: () -> Unit,
    onEditCustomExercise: (ExerciseLibraryItem) -> Unit,
    onDeleteCustomExercise: (String) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val filter = state.catalogFilter

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "catalog_controls", contentType = "catalog_controls") {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = filter.searchQuery,
                    onValueChange = onSearchChanged,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "Поиск по названию, мышце или технике...",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                        )
                    },
                    trailingIcon = if (filter.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Очистить поиск",
                                    tint = colors.textSecondary,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.mintPrimary,
                        unfocusedBorderColor = colors.borderElevated,
                        focusedContainerColor = colors.surfaceCard,
                        unfocusedContainerColor = colors.surfaceCard,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.mintPrimary,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EmeraldSelectChip(
                            label = "Фильтры",
                            selected = filter.showAdvancedFilters ||
                                filter.selectedEquipmentKey != "all" ||
                                filter.selectedLocation != CatalogLocationFilter.ALL ||
                                filter.selectedDifficulty != "all",
                            onClick = onToggleAdvancedFilters,
                            accentColor = colors.mintPrimary,
                            inModalSheet = false,
                        )
                        EmeraldSelectChip(
                            label = "Избранное",
                            selected = filter.onlyFavorites,
                            onClick = onToggleFavoritesOnly,
                            accentColor = colors.warning,
                            inModalSheet = false,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .pressScale(targetScale = 0.95f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenCreateCustom),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.mintPrimary,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.canvasBg,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Своё",
                                color = colors.canvasBg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Category chips
                LazyRow(
                    modifier = Modifier.preventParentHorizontalSwipe(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "cat_all") {
                        EmeraldSelectChip(
                            label = "Все (${state.allCatalogExercises.size})",
                            selected = filter.selectedCategoryRaw == "all",
                            onClick = { onSelectCategory("all") },
                            accentColor = colors.mintPrimary,
                            inModalSheet = false,
                        )
                    }
                    items(ExerciseCategoryKey.entries, key = { it.rawKey }) { cat ->
                        EmeraldSelectChip(
                            label = cat.nameRu,
                            selected = filter.selectedCategoryRaw == cat.rawKey,
                            onClick = { onSelectCategory(cat.rawKey) },
                            accentColor = colors.mintPrimary,
                            inModalSheet = false,
                        )
                    }
                }

                // Subcategory chips
                if (state.availableSubCategories.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.preventParentHorizontalSwipe(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "sub_all") {
                            EmeraldSelectChip(
                                label = "Все подгруппы",
                                selected = filter.selectedSubCategory == "all",
                                onClick = { onSelectSubCategory("all") },
                                accentColor = colors.mintSoft,
                                inModalSheet = false,
                            )
                        }
                        items(state.availableSubCategories, key = { it }) { sub ->
                            EmeraldSelectChip(
                                label = sub,
                                selected = filter.selectedSubCategory == sub,
                                onClick = { onSelectSubCategory(sub) },
                                accentColor = colors.mintSoft,
                                inModalSheet = false,
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = filter.showAdvancedFilters,
                    enter = when {
                        animationMode.isOff -> EnterTransition.None
                        !animationMode.allowsFullMotion -> fadeIn(FormMotion.SpringStandard)
                        else -> fadeIn(FormMotion.SpringStandard) + expandVertically(FormMotion.SpringStandardIntSize)
                    },
                    exit = when {
                        animationMode.isOff -> ExitTransition.None
                        !animationMode.allowsFullMotion -> fadeOut(FormMotion.SpringStandard)
                        else -> fadeOut(FormMotion.SpringStandard) + shrinkVertically(FormMotion.SpringStandardIntSize)
                    },
                ) {
                    CatalogAdvancedFiltersPanel(
                        filter = filter,
                        onSelectEquipment = onSelectEquipment,
                        onSelectLocation = onSelectLocation,
                        onSelectDifficulty = onSelectDifficulty,
                        onResetFilters = onResetFilters,
                    )
                }

                Text(
                    text = "Показано упражнений: ${state.filteredCatalogExercises.size}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        if (state.filteredCatalogExercises.isEmpty()) {
            item(key = "catalog_empty", contentType = "catalog_empty") {
                FormSurfaceCard(
                    contentPadding = 20.dp,
                ) {
                    Text(
                        text = "Ничего не найдено",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Измените поисковый запрос или сбросьте фильтры каталога.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    EmeraldSelectChip(
                        label = "Сбросить фильтры",
                        selected = false,
                        onClick = onResetFilters,
                        accentColor = colors.mintPrimary,
                        inModalSheet = false,
                    )
                }
            }
        } else {
            itemsIndexed(
                items = state.filteredCatalogExercises,
                key = { _, it -> it.id },
                contentType = { _, _ -> "catalog_exercise" },
            ) { _, item ->
                val isFavorite = item.id in state.favoriteExerciseIds
                val isExpanded = item.id == state.expandedExerciseId
                CatalogExerciseCard(
                    item = item,
                    isFavorite = isFavorite,
                    isExpanded = isExpanded,
                    onToggleExpand = { onToggleExpandExercise(item.id) },
                    onToggleFavorite = { onToggleFavorite(item.id) },
                    onEditCustom = { onEditCustomExercise(item) },
                    onDeleteCustom = { onDeleteCustomExercise(item.id) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = FormMotion.SpringStandard,
                        placementSpec = FormMotion.SpringStandardIntOffset,
                        fadeOutSpec = FormMotion.SpringStandard,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogAdvancedFiltersPanel(
    filter: CatalogFilterState,
    onSelectEquipment: (String) -> Unit,
    onSelectLocation: (CatalogLocationFilter) -> Unit,
    onSelectDifficulty: (String) -> Unit,
    onResetFilters: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 14.dp, shape = RoundedCornerShape(18.dp)) {
        Text(
            text = "ОБОРУДОВАНИЕ",
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            EQUIPMENT_OPTIONS_CONFIG.forEach { eq ->
                EmeraldSelectChip(
                    label = eq.labelRu,
                    selected = filter.selectedEquipmentKey == eq.key,
                    onClick = { onSelectEquipment(eq.key) },
                    accentColor = colors.mintPrimary,
                    inModalSheet = false,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "ЛОКАЦИЯ",
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CatalogLocationFilter.entries.forEach { loc ->
                EmeraldSelectChip(
                    label = loc.labelRu,
                    selected = filter.selectedLocation == loc,
                    onClick = { onSelectLocation(loc) },
                    accentColor = colors.mintPrimary,
                    inModalSheet = false,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "УРОВЕНЬ СЛОЖНОСТИ",
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("all" to "Любая", "Начинающий" to "Начинающий", "Средний" to "Средний", "Продвинутый" to "Продвинутый")
                .forEach { (key, label) ->
                    EmeraldSelectChip(
                        label = label,
                        selected = filter.selectedDifficulty == key,
                        onClick = { onSelectDifficulty(key) },
                        accentColor = colors.mintPrimary,
                        inModalSheet = false,
                    )
                }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .pressScale(targetScale = 0.96f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onResetFilters),
            shape = RoundedCornerShape(10.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderElevated),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Сбросить фильтры",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogExerciseCard(
    item: ExerciseLibraryItem,
    isFavorite: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditCustom: () -> Unit,
    onDeleteCustom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .pressScale(targetScale = 0.985f)
            .clickable(onClick = onToggleExpand),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.name,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (item.nameEn.isNotBlank()) {
                    Text(
                        text = item.nameEn,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Избранное",
                        tint = if (isFavorite) colors.warning else colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusBadgePill(
                label = MuscleNormalizer.displayNameRu(item.primaryMuscle.rawKey),
                accentColor = colors.mintPrimary,
            )
            val eqLabel = item.equipmentNameRu.ifBlank {
                if (item.isBodyweight) "Собственный вес" else item.requiredEquipment.rawKey
            }
            StatusBadgePill(
                label = eqLabel,
                accentColor = colors.textBodyAlt,
                backgroundColor = colors.surfaceElevated,
            )
            StatusBadgePill(
                label = "${item.defaultSets}×${item.defaultReps} · ${item.difficulty}",
                accentColor = colors.textSecondary,
                backgroundColor = colors.surfaceElevated,
            )
            if (item.homeFriendly || item.location == ExerciseLocation.HOME) {
                StatusBadgePill(
                    label = "Дома",
                    accentColor = colors.mintSoft,
                )
            }
            if (item.isCustom) {
                StatusBadgePill(
                    label = "Своё",
                    accentColor = colors.mintPrimary,
                )
            }
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = when {
                animationMode.isOff -> EnterTransition.None
                !animationMode.allowsFullMotion -> fadeIn(FormMotion.SpringStandard)
                else -> fadeIn(FormMotion.SpringStandard) + expandVertically(FormMotion.SpringStandardIntSize)
            },
            exit = when {
                animationMode.isOff -> ExitTransition.None
                !animationMode.allowsFullMotion -> fadeOut(FormMotion.SpringStandard)
                else -> fadeOut(FormMotion.SpringStandard) + shrinkVertically(FormMotion.SpringStandardIntSize)
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.technique.isNotBlank()) {
                    Text(
                        text = item.technique,
                        color = colors.textBodyAlt,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                if (item.secondaryMuscles.isNotEmpty()) {
                    val secText = item.secondaryMuscles.joinToString(", ") {
                        MuscleNormalizer.displayNameRu(it)
                    }
                    Text(
                        text = "Дополнительные мышцы: $secText",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                if (item.alternatives.isNotEmpty()) {
                    Text(
                        text = "Альтернативы: ${item.alternatives.joinToString(", ")}",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
                Text(
                    text = buildString {
                        append("Отдых: ${item.defaultRestSeconds} сек")
                        if (item.defaultWeight > 0.0) {
                            append(" · Базовый ориентир: ${item.defaultWeight.toInt()} кг")
                        }
                    },
                    color = colors.mintSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                if (item.isCustom) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(targetScale = 0.96f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onEditCustom),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderElevated),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Изменить",
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(targetScale = 0.96f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onDeleteCustom),
                            shape = RoundedCornerShape(12.dp),
                            color = colors.inspectorSkippedBg,
                            border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = colors.danger,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Удалить",
                                    color = colors.danger,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

