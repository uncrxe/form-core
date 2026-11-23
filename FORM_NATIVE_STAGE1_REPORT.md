# FORM Core Native Android — Отчёт по Этапу 1: Workouts

**Статус:** Реализация модуля `:feature:workouts`, доменного тренировочного ядра (`:core:domain`), схемы Room v2 (`:core:database`), репозитория (`:core:data`) и навигации (`:app`) завершена.
**Состояние веб-проекта:** Исходные файлы React/Vite (`/src/**`, `/package.json`, `/index.html`, `/server.ts`) не изменялись.

---

## 1. Обзор перенесённой функциональности

Этап 1 переносит тренировочный модуль и движок тренировочных программ оригинального **FORM Core** с React + TypeScript на нативный стек **Kotlin + Jetpack Compose + Room + DataStore + Hilt + MVVM**:

1. **Единый каталог упражнений (`UnifiedExerciseCatalog`)**:
   - 181 детальное встроенное упражнение (`ExerciseCatalogPart1To3` — 94 поз., `ExerciseCatalogPart4To7` — 87 поз.) + 30 legacy-упражнений (`ExerciseCatalogLegacy`), дедуплицированных по ID и нормализованному имени.
   - Пользовательские упражнения (`CustomExerciseEntity`) и избранные упражнения (`FavoriteExerciseEntity`) с сохранением в Room.
   - Поиск и фильтрация по 13 категориям (`ExerciseCategoryKey`), подкатегориям, оборудованию (`EQUIPMENT_OPTIONS_CONFIG`, включая `"ez_bar"`), локации (`ALL` / `HOME` / `GYM`), сложности и избранному.
   - CRUD-модал для создания/редактирования/удаления собственных упражнений (`CustomExerciseCreatorSheet`).

2. **Каталог готовых направлений (`DirectionsCatalog`)**:
   - 2 направления (`DIRECTIONS_CONFIG`): **«ПРОГРАММЫ»** (8 программ, акцент `#58C995`) и **«КОРРЕКЦИЯ И МОБИЛЬНОСТЬ»** (7 комплексов, акцент `#5EA2EF`).
   - Просмотр дней и упражнений каждого шаблона, активация с необязательной синхронизацией с недельным расписанием (`Пн..Вс`).

3. **Алгоритмический генератор программ (`LocalProgramGenerator`)**:
   - Детерминированный локальный подбор упражнений без имитации AI: учитывает доступный инвентарь (`isEquipmentAvailable`), локацию (`GYM` / `HOME` / `OUTDOOR`), сплиты 2–5 дней в неделю, длительность сессии, уровень, приоритетные мышцы и ограничения **Safety Guard**.
   - Явно отклоняет генерацию при пустом наборе инвентаря или отсутствии безопасных упражнений и отображает понятное объяснение в UI.
   - Автоматически проставляет стартовые веса через `StartingWeightRecommender`.

4. **Safety Guard и расчёт стартовых весов (`SafetyGuard` & `StartingWeightRecommender`)**:
   - **Safety Guard**:
     - Консервативный режим для пользователей младше 18 лет (без отказных подходов).
     - Фильтрация исключённых упражнений и ограничений здоровья (`HealthRestrictionPresets`: осевая нагрузка, колени, плечи, глубокие наклоны/прогибы, прыжки с сохранением исключений `"без прыжка"` и `"на наклонной скамье"`).
     - Контроль давности чек-инов боли (`> 2 дн.` -> `WellbeingFreshnessStatus.STALE`) с 3-кнопочным диалогом подтверждения перед стартом (`«Боль прошла»`, `«Боль сохраняется»`, `«Отмена»`).
     - Блокировка аномальных скачков веса (`> 35%`) и резкого повышения после перерыва (`> 14 дн.`).
   - **StartingWeightRecommender** (строгие приоритеты `0 → 0b → 1 → 2 → 3 → 4`):
     - `0`: строго bodyweight (`0 кг` / «Собственный вес»).
     - `0b`: ручной `targetWeight` пользователя из редактора (если безопасен по Safety Guard).
     - `1`: достоверная история именно этого упражнения (`EXACT_HISTORY`).
     - `2`: биомеханический перенос с похожего упражнения с блокировкой недопустимых кросс-модальных переносов (например, жим ногами в тренажёре -> приседания со штангой) и пробной ступенчатой рампой (`SIMILAR_EXERCISE`).
     - `3`: консервативный расчёт по профилю/стажу с изоляцией несиловых видов спорта (`BOXING`, `RUNNING` и др. не завышают стартовые веса, `PROFILE_ESTIMATE`).
     - `4`: честный fallback `NEEDS_SELECTION` («Подберите вес») без выдумывания чисел.

5. **Жизненный цикл программ, редактор и параметры**:
   - Фильтрация по статусам (`ACTIVE`, `PAUSED`, `COMPLETED`, `ARCHIVED`), живая статистика (`ProgramStatsCalculator.computeLiveStats`), дублирование, смена цели, синхронизация с недельным расписанием, удаление с подтверждением.
   - Полноценный редактор программы (`ProgramEditorSheet`) + каталог выбора упражнений (`ExercisePickerSheet`) с мгновенным отображением решений `SafetyGuard` и стартовых весов.
   - Быстрые модальные окна настройки инвентаря (`EquipmentSheet` с мин/макс/шагом и сбросом по умолчанию) и параметров атлета (`UserParametersSheet`).
   - Предпросмотр тренировки перед запуском (`WorkoutLaunchPreviewSheet`) и сохранение черновика активной сессии (`WorkoutSession` в Room + ID черновика в DataStore) для подключения к Плееру тренировки на Этапе 2.

---

## 2. Изменённые и добавленные файлы

### `:core:model`
- `android-native/core/model/src/main/kotlin/com/formcore/core/model/ExerciseCatalogModels.kt` — модели библиотеки упражнений (`ExerciseLibraryItem`, `ExerciseCategoryKey`, `ExerciseLocation`, `EquipmentFilterOption`, `EQUIPMENT_OPTIONS_CONFIG`, `DEFAULT_EQUIPMENT_LIST`, `EMPTY_USER_FITNESS_PARAMETERS`, `DirectionMeta`).

### `:core:domain`
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/TrainingEngineConfig.kt` — доменные константы (`Progression`, `Safety`, `Epley`, `WeeklyVolumeGuidelines`).
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/CoreMath.kt` — округление шагов весов, формула Эпли, консервативный возрастной режим.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/MuscleNormalizer.kt` — нормализация русских/английских алиасов и локализованные названия 30 мышечных зон.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ExerciseCatalogPart1To3.kt` — первые 94 упражнения (Грудь, Спина, Плечи, Бицепс, Трицепс, Предплечья).
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ExerciseCatalogPart4To7.kt` — следующие 87 упражнений (Пресс, Ноги, Ягодицы, Икры, Трапеции, Функциональные).
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ExerciseCatalogLegacy.kt` — 30 legacy-записей для обратной совместимости резолвинга ID/имён.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/UnifiedExerciseCatalog.kt` — объединённый каталог, резолвинг (`EXACT_ID`, `UNIQUE_NAME`, `DISAMBIGUATED`, `AMBIGUOUS_NAME`, `NOT_FOUND`) и проверка `isBodyweightOnlyExercise`.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/DirectionsCatalog.kt` — `DIRECTIONS_CONFIG`, `STRENGTH_PROGRAMS` (8), `MOBILITY_PROGRAMS` (7).
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/SafetyGuard.kt` — полная логика проверки упражнений, весов, свежести чек-инов боли и предзапускной валидации тренировки.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/StartingWeightRecommender.kt` — каскад расчёта стартовых весов и пробной рампы.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/LocalProgramGenerator.kt` — скоринг, валидация кандидатов и генератор 2–5 дневных программ.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ProgramStatsCalculator.kt` — живой расчёт статистики по завершённым сессиям и распределение дней в `WeeklyScheduleDay`.

### `:core:database`, `:core:datastore`, `:core:data`
- `android-native/core/datastore/src/main/kotlin/com/formcore/core/datastore/FormPreferencesDataStore.kt` — реактивный `activeDraftJsonFlow`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/FormTypeConverters.kt` — конвертеры для `MuscleGroup`, `ExerciseCategoryKey?`, `ExerciseLocation`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/entity/Entities.kt` — добавлены `CustomExerciseEntity` и `FavoriteExerciseEntity`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/dao/Daos.kt` — добавлен `ExerciseCatalogDao` и методы снапшотов/очистки в `WorkoutProgramDao` и `ProfileDetailsDao`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/mapper/EntityMappers.kt` — мапперы для оборудования, фитнес-параметров, чек-инов и custom-упражнений.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/FormDatabase.kt` — обновлена до `version = 2`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/di/DatabaseModule.kt` — неразрушающая миграция `MIGRATION_1_2` (`custom_exercises`, `favorite_exercises`).
- `android-native/core/data/build.gradle.kts` — подключён `kotlinx.serialization.json`.
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/WorkoutsRepository.kt` — `WorkoutsRepository` и `DefaultWorkoutsRepository`.
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/di/DataModule.kt` — Hilt-биндинг `WorkoutsRepository`.

### `:feature:workouts` & `:app`
- `android-native/feature/workouts/build.gradle.kts` & `consumer-rules.pro`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsUiState.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsViewModel.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsUiComponents.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/ExerciseCatalogContent.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/DirectionsCatalogSheet.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/ProgramGeneratorSheet.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/ProgramEditorSheet.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/EquipmentAndParamsSheets.kt`
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsScreen.kt`
- `android-native/settings.gradle.kts`, `android-native/app/build.gradle.kts`, `android-native/app/src/main/kotlin/com/formcore/app/ui/FormAppRoot.kt` — подключение `:feature:workouts` к `WorkoutsRoute`.

### Модульные тесты (`:core:domain`)
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/MuscleNormalizerTest.kt`
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/UnifiedExerciseCatalogTest.kt`
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/DirectionsCatalogTest.kt`
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/SafetyGuardTest.kt`
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/StartingWeightRecommenderTest.kt`
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/LocalProgramGeneratorTest.kt`

---

## 3. Результаты статической проверки и ограничения среды

### Что проверено статически
- Все **61 Kotlin-файл** в `/android-native/` прошли автоматическую проверку соответствия `package` путям директорий, баланса фигурных/круглых скобок и отсутствия битых импортов `com.formcore.*`.
- Подтверждён точный объём каталогов: `94` (`Part1..3`) + `87` (`Part4..7`) = **181** основное упражнение + `30` legacy-записей и `15` программ в `DirectionsCatalog` (`8` силовых + `7` мобильность/коррекция).
- Схема Room `CustomExerciseEntity` (22 столбца) и `FavoriteExerciseEntity` (2 столбца) вручную сопоставлена по типам (`TEXT`, `INTEGER`, `REAL`), nullability и `PRIMARY KEY` с SQL-запросами `MIGRATION_1_2` в `DatabaseModule.kt`.
- Все модальные окна (`ModalBottomSheet` / `AlertDialog`) используют единую тёмно-изумрудную палитру `FormTheme.colors` (`emeraldCanvas`, `emeraldInset`, `emeraldAccent`, `emeraldBorder`, `emeraldTextPrimary`), а прокручиваемые списки на главном экране имеют нижний отступ `112.dp` для корректного обхода плавающей панели навигации.

### Ограничения среды контейнера
- В текущем Linux-контейнере **отсутствуют JDK (`java`/`javac`), `kotlinc`, `gradle` и `./gradlew`** (`which java javac gradle kotlinc` -> не найдены).
- В связи с этим **Gradle-компиляция APK/библиотек, KSP-генерация Room/Hilt, прогон JUnit4-тестов (`./gradlew test`) и инструментальный запуск на Android-эмуляторе/устройстве в рамках этого контейнера не выполнялись** и должны быть запущены на машине/CI с Android SDK и JDK 17.

---

## 4. Следующие шаги (Этап 2)

1. Запустить `./gradlew :core:domain:test :app:assembleDebug` в среде с JDK 17 + Android SDK для подтверждения сборки и прохождения всех JUnit-тестов (включая `CalendarCalculatorTest` и 6 новых сьютов Этапа 1).
2. Перейти к **Этапу 2: Active Workout Player**: подключить сохранённый черновик сессии (`activeDraft` из `WorkoutsRepository.startProgramWorkoutDraft`) к экрану активной тренировки с живым таймером, таймером отдыха, вводом подходов/RIR, записью рекордов (PR) и пост-тренировочной оценкой самочувствия.
