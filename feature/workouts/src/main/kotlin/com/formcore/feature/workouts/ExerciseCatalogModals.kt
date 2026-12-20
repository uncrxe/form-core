package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.MuscleGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomExerciseCreatorSheet(
    editingItem: ExerciseLibraryItem?,
    onDismiss: () -> Unit,
    onSave: (ExerciseLibraryItem) -> Unit,
) {
    var name by remember(editingItem) { mutableStateOf(editingItem?.name ?: "") }
    var nameEn by remember(editingItem) { mutableStateOf(editingItem?.nameEn ?: "") }
    var selectedCategory by remember(editingItem) {
        mutableStateOf(editingItem?.categoryKey ?: ExerciseCategoryKey.CHEST)
    }
    var primaryMuscle by remember(editingItem) {
        mutableStateOf(editingItem?.primaryMuscle ?: MuscleGroup.CHEST)
    }
    var selectedEquipment by remember(editingItem) {
        mutableStateOf(editingItem?.requiredEquipment ?: EquipmentCategory.DUMBBELLS_ADJUSTABLE)
    }
    var selectedLocation by remember(editingItem) {
        mutableStateOf(editingItem?.location ?: ExerciseLocation.BOTH)
    }
    var difficulty by remember(editingItem) {
        mutableStateOf(editingItem?.difficulty ?: "Средний")
    }
    var isBodyweight by remember(editingItem) { mutableStateOf(editingItem?.isBodyweight ?: false) }
    var homeFriendly by remember(editingItem) { mutableStateOf(editingItem?.homeFriendly ?: true) }
    var setsText by remember(editingItem) { mutableStateOf((editingItem?.defaultSets ?: 3).toString()) }
    var repsText by remember(editingItem) { mutableStateOf((editingItem?.defaultReps ?: 10).toString()) }
    var restText by remember(editingItem) { mutableStateOf((editingItem?.defaultRestSeconds ?: 90).toString()) }
    var technique by remember(editingItem) { mutableStateOf(editingItem?.technique ?: "") }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = if (editingItem == null) "Новое упражнение" else "Редактировать упражнение",
                subtitle = "Добавится в единый каталог и будет доступно в конструкторе",
                leadingIcon = if (editingItem == null) Icons.Rounded.FitnessCenter else Icons.Rounded.Edit,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val trimmedName = name.trim()
                    if (trimmedName.isEmpty()) return@FormPrimaryMintButton
                    val saved = ExerciseLibraryItem(
                        id = editingItem?.id ?: "custom_${System.currentTimeMillis()}",
                        name = trimmedName,
                        nameEn = nameEn.trim(),
                        categoryKey = selectedCategory,
                        categoryNameRu = selectedCategory.nameRu,
                        primaryMuscle = primaryMuscle,
                        isBodyweight = isBodyweight,
                        requiredEquipment = if (isBodyweight) EquipmentCategory.BODYWEIGHT else selectedEquipment,
                        equipmentNameRu = if (isBodyweight) "Собственный вес" else selectedEquipment.rawKey,
                        location = selectedLocation,
                        difficulty = difficulty,
                        homeFriendly = homeFriendly,
                        defaultSets = setsText.toIntOrNull()?.coerceIn(1, 12) ?: 3,
                        defaultReps = repsText.toIntOrNull()?.coerceIn(1, 100) ?: 10,
                        defaultRestSeconds = restText.toIntOrNull()?.coerceIn(15, 300) ?: 90,
                        technique = technique.trim(),
                        isCustom = true,
                    )
                    onSave(saved)
                },
            ) {
                Text(
                    text = if (name.isBlank()) "Введите название" else "Сохранить в каталог",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .miuixOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = FormTokens.sheetBodyPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
        ) {
            FormSheetTextField(
                value = name,
                onValueChange = { name = it },
                label = "Название (RU) *",
                placeholder = "Например: Жим Свенда с диском",
            )
            FormSheetTextField(
                value = nameEn,
                onValueChange = { nameEn = it },
                label = "Название (EN, необязательно)",
                placeholder = "Svend Press",
            )

            FormSection(title = "Категория и целевая мышца") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ExerciseCategoryKey.entries.forEach { cat ->
                        EmeraldSelectChip(
                            label = cat.nameRu,
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                primaryMuscle = cat.primaryMuscle
                            },
                        )
                    }
                }
            }

            FormSection(title = "Оборудование") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        EquipmentCategory.BODYWEIGHT to "Собственный вес",
                        EquipmentCategory.DUMBBELLS_ADJUSTABLE to "Гантели",
                        EquipmentCategory.BARBELL to "Штанга",
                        EquipmentCategory.PULLUP_BAR to "Турник",
                        EquipmentCategory.DIP_BARS to "Брусья",
                        EquipmentCategory.RESISTANCE_BANDS to "Резинки",
                        EquipmentCategory.KETTLEBELLS to "Гиря",
                        EquipmentCategory.GYM_MACHINES to "Тренажёры",
                        EquipmentCategory.CROSSOVER to "Кроссовер",
                    ).forEach { (cat, label) ->
                        EmeraldSelectChip(
                            label = label,
                            selected = selectedEquipment == cat,
                            onClick = {
                                selectedEquipment = cat
                                if (cat == EquipmentCategory.BODYWEIGHT) isBodyweight = true
                            },
                        )
                    }
                }
            }

            FormSection(title = "Локация и сложность") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ExerciseLocation.BOTH to "Зал и дом",
                        ExerciseLocation.GYM to "В зале",
                        ExerciseLocation.HOME to "Дома",
                    ).forEach { (loc, label) ->
                        EmeraldSelectChip(
                            label = label,
                            selected = selectedLocation == loc,
                            onClick = { selectedLocation = loc },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WORKOUT_LEVEL_PRESETS.map { if (it == "Новичок") "Начинающий" else it }.forEach { diff ->
                        EmeraldSelectChip(
                            label = diff,
                            selected = difficulty == diff,
                            onClick = { difficulty = diff },
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FormSheetTextField(
                    value = setsText,
                    onValueChange = { setsText = it.filter(Char::isDigit) },
                    label = "Подходы",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    value = repsText,
                    onValueChange = { repsText = it.filter(Char::isDigit) },
                    label = "Повторы",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    value = restText,
                    onValueChange = { restText = it.filter(Char::isDigit) },
                    label = "Отдых (сек)",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
            }

            EmeraldSwitchRow(
                title = "Без отягощения (собственный вес)",
                checked = isBodyweight,
                onCheckedChange = { isBodyweight = it },
            )
            EmeraldSwitchRow(
                title = "Подходит для дома",
                checked = homeFriendly,
                onCheckedChange = { homeFriendly = it },
            )

            FormSheetTextField(
                value = technique,
                onValueChange = { technique = it },
                label = "Техника выполнения",
                singleLine = false,
                maxLines = 4,
            )
        }
    }
}

@Composable
internal fun ExercisePickerSheet(
    allExercises: List<ExerciseLibraryItem>,
    evaluateCandidate: (ExerciseLibraryItem, Double?) -> ExerciseSafetyBannerInfo,
    onSelectExercise: (ExerciseLibraryItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var search by remember { mutableStateOf("") }
    var selectedCategoryRaw by remember { mutableStateOf("all") }

    val filtered = remember(allExercises, search, selectedCategoryRaw) {
        val q = search.trim().lowercase()
        allExercises.filter { item ->
            val catMatch = selectedCategoryRaw == "all" || item.categoryKey?.rawKey == selectedCategoryRaw
            val queryMatch = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.nameEn.lowercase().contains(q) ||
                item.categoryNameRu.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Добавить упражнение",
                subtitle = "С проверкой Safety Guard и подбором веса",
                leadingIcon = Icons.Rounded.Search,
                onDismiss = onDismiss,
            )
        },
        footer = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = FormTokens.sheetBodyPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FormSheetTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Поиск упражнения: жим, тяга, приседания...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    null
                },
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "pick_all") {
                    EmeraldSelectChip(
                        label = "Все",
                        selected = selectedCategoryRaw == "all",
                        onClick = { selectedCategoryRaw = "all" },
                    )
                }
                items(ExerciseCategoryKey.entries, key = { it.rawKey }) { cat ->
                    EmeraldSelectChip(
                        label = cat.nameRu,
                        selected = selectedCategoryRaw == cat.rawKey,
                        onClick = { selectedCategoryRaw = cat.rawKey },
                    )
                }
            }

            if (filtered.isEmpty()) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Измените поисковый запрос или категорию.",
                    icon = Icons.Rounded.Search,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filtered,
                        key = { it.id },
                        contentType = { "picker_exercise" },
                    ) { item ->
                        val eval = remember(item.id) { evaluateCandidate(item, null) }
                        val blocked = !eval.decision.allowed
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .pressScale(enabled = !blocked, targetScale = 0.98f)
                                .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                                .clickable(enabled = !blocked) { onSelectExercise(item) },
                            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                            color = if (blocked) colors.inspectorSkippedBg else colors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (blocked) colors.danger.copy(alpha = 0.45f) else colors.borderSubtle,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.name,
                                        color = if (blocked) colors.textSecondary else colors.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!blocked) {
                                        Text(
                                            text = "Добавить",
                                            color = colors.mintPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = colors.danger,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${MuscleNormalizer.displayNameRu(item.primaryMuscle.rawKey)} · ${eval.startingWeight.displayLabel}",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                )
                                if (blocked && eval.decision.vetoReasons.isNotEmpty()) {
                                    Text(
                                        text = eval.decision.vetoReasons.first(),
                                        color = colors.danger,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    )
                                } else if (eval.decision.advisories.isNotEmpty()) {
                                    Text(
                                        text = eval.decision.advisories.first(),
                                        color = colors.warning,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
