# FORM Core Native Android — Stage 4: Program Engine (`:feature:programs`)

## 1. Обзор этапа
Реализован полноценный модуль **`:feature:programs`** на Kotlin + Jetpack Compose с архитектурой MVVM + Hilt + Room + DataStore + Flow для управления тренировочными программами, периодизацией, прогрессией рабочих весов, адаптивной генерацией программ и контролем выполнения плана (adherence & missed workouts).

Существующие этапы Stage 0–3 (`Overview`, `Workouts`, `Active Workout Player`, `Anatomy`, `Statistics`) и веб-приложение (`src/`) не нарушены.

---

## 2. Реализованная функциональность

1. **CRUD и статусы программ (`ACTIVE`, `PAUSED`, `COMPLETED`, `ARCHIVED`):**
   - Создание новых программ через интерактивный конструктор, редактирование существующих, дублирование (`duplicateProgramWithPlan` с генерацией новых ID дней и сбросом волны на 1-ю неделю) и удаление с подтверждением (сохраняя историю завершённых тренировок).
2. **Конструктор недельных планов (`ProgramBuilderSheet`):**
   - Управление днями недели (добавление, переименование, удаление дней) и привязка к слотам расписания `Пн–Вс` с опциональной синхронизацией в `WeeklySchedule`.
   - Каталог упражнений (`UnifiedExerciseCatalog`) с поиском, фильтром по группам мышц, автоматическим подбором стартового веса (`StartingWeightRecommender`), проверкой `SafetyGuard` и степперами для подходов, повторов, отдыха (с) и рабочего/доп. веса.
3. **Типы программ (`ProgramType`):**
   - **Сила** (`STRENGTH`), **Гипертрофия** (`HYPERTROPHY`), **Выносливость** (`ENDURANCE`), **ОФП** (`GPP`) с автоматической адаптацией диапазонов повторов, числа подходов и интервалов отдыха (`ProgramPeriodizationEngine.adaptDaysToProgramType`).
4. **Периодизация тренировочной нагрузки (`ProgramPeriodizationEngine`):**
   - Модели: `NONE`, `LINEAR`, `UNDULATING`, `BLOCK`.
   - Мезоциклы длиной 3–12 недель с настраиваемой периодичностью разгрузочных недель (`deloadEveryWeeks`), расчётом фаз (`ACCUMULATION`, `INTENSIFICATION`, `REALIZATION`, `DELOAD`), множителями объёма/интенсивности, целевым RIR и визуальной волной на экране.
   - Применение выбранной недели цикла к плану с квантованием весов по шагу реального инвентаря.
5. **Планирование прогрессии рабочих весов (`ProgramProgressionEngine`):**
   - Стратегии: `DOUBLE_PROGRESSION`, `LINEAR_WEIGHT`, `WAVE_PERCENT`, `BODYWEIGHT_REP_PR`.
   - Построение рекомендаций по каждому упражнению на основе завершённых `WorkoutSession` (рабочие подходы без разминочных, средний повтор и RIR), шага доступного инвентаря (`EquipmentItem`), `StartingWeightRecommender` (при отсутствии логов) и блокировки повышения веса через `SafetyGuard.evaluateWeightIncreaseSafetyFromData` при боли/усталости/перерыве.
6. **Умный генератор программ (`AdaptiveGeneratorSheet` + `DefaultProgramsRepository.generateAdaptiveProgram`):**
   - Учитывает инвентарь пользователя (`EquipmentItem`), опыт (`level`, `trainingExperienceMonths`), историю тренировок (`WorkoutSession`, `SportSession`), акценты по мышцам, ограничения здоровья (`SafetyGuard`) и выбранные параметры периодизации и прогрессии, опираясь на существующий `LocalProgramGenerator`.
7. **Поддержка собственного веса и дополнительного отягощения:**
   - Строгое разделение чисто bodyweight-упражнений (`isBodyweightOnly` — прогрессия через повторы/подходы при `targetWeight = 0.0`) и bodyweight + дополнительный вес (подтягивания/брусья с весом на поясе, расчёт эффективной нагрузки через `CoreMath.calculateSetLoad`).
8. **Отслеживание выполнения и пропусков (`ProgramAdherenceEngine`):**
   - Подсчёт запланированных слотов, выполненных в срок и внеплановых тренировок, пропусков (`MISSED`), процента соблюдения (`adherencePercent`), текущей и максимальной серии (`currentStreakWorkouts`, `bestStreakWorkouts`), а также live-статистики (`ProgramStatsCalculator.computeLiveStats`).
   - Карточка пропущенных тренировок с кнопкой **«Наверстать»**, запускающей нужный тренировочный день напрямую в Active Workout Player (`WorkoutsExternalRequest.StartPlannedWorkout`).

---

## 3. Архитектура и изменённые файлы

### `:core:model`
- `android-native/core/model/src/main/kotlin/com/formcore/core/model/ProgramEngineModels.kt` *(создан)* — модели `ProgramType`, `PeriodizationType`, `ProgressionStrategy`, `MesocyclePhase`, `PeriodizationConfig`, `ProgressionConfig`, `ProgramEnginePlan`.

### `:core:domain`
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ProgramPeriodizationEngine.kt` *(создан)* — расчёт мезоциклов, дефолтные параметры под тип программы, адаптация повторений/отдыха, применение недели к дням, квантование по оборудованию.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ProgramProgressionEngine.kt` *(создан)* — анализ последних завершённых логов, 4 стратегии прогрессии, проверка `SafetyGuard`, поддержка bodyweight / weighted bodyweight.
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ProgramAdherenceEngine.kt` *(создан)* — таймлайн слотов расписания, пропуски, серии, статистика выполнения.
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/ProgramEngineTest.kt` *(создан)* — unit-тесты доменной логики Stage 4.

### `:core:datastore` и `:core:data`
- `android-native/core/datastore/src/main/kotlin/com/formcore/core/datastore/FormPreferencesDataStore.kt` *(обновлён)* — добавлен `ProgramPlansPreferencesGateway` (хранение `Map<String, ProgramEnginePlan>` в DataStore Preferences JSON без ломки Room schema v2).
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/ProgramsRepository.kt` *(создан)* — интерфейс `ProgramsRepository` и `DefaultProgramsRepository` поверх Room DAO (`WorkoutProgramDao`, `WorkoutSessionDao`, `SportSessionDao`, `WeeklyScheduleDao`, `ActivityDayDao`, `UserProfileDao`, `ProfileDetailsDao`, `ExerciseCatalogDao`) и DataStore.
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/di/DataModule.kt` *(обновлён)* — Hilt `@Binds` для `ProgramsRepository` и `ProgramPlansPreferencesGateway`.

### `:feature:programs`
- `android-native/feature/programs/build.gradle.kts`, `consumer-rules.pro` *(созданы)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramsModels.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramsUseCases.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramsUiState.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramsViewModel.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramsScreen.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/ProgramBuilderSheet.kt` *(создан)*
- `android-native/feature/programs/src/main/kotlin/com/formcore/feature/programs/AdaptiveGeneratorSheet.kt` *(создан)*
- `android-native/feature/programs/src/test/kotlin/com/formcore/feature/programs/ProgramsViewModelTest.kt` *(создан)*

### Навигация и интеграция (`:app` и `:feature:workouts`)
- `android-native/settings.gradle.kts` *(обновлён)* — подключён модуль `:feature:programs`.
- `android-native/app/build.gradle.kts` *(обновлён)* — зависимость `:feature:programs`.
- `android-native/app/src/main/kotlin/com/formcore/app/navigation/FormDestinations.kt` *(обновлён)* — добавлен маршрут `ProgramsRoute(val programId: String? = null)`.
- `android-native/app/src/main/kotlin/com/formcore/app/ui/FormAppRoot.kt` *(обновлён)* — маршрут `ProgramsRoute`, запуск тренировочного дня или пропущенного слота в `WorkoutsRoute`.
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsScreen.kt` *(обновлён)* — точка входа в «Движок программ и периодизация» на подвкладке программ.

---

## 4. Unit-тесты и статус проверки сборкой

Добавлены unit-тесты:
1. `ProgramEngineTest` (`:core:domain`):
   - расчёт блочной периодизации и разгрузочных недель;
   - адаптация под тип программы и сохранение `targetWeight == 0.0` для чистого собственного веса;
   - двойная прогрессия со штангой, повторами для отжиманий (`isBodyweightOnly`) и дополнительным весом на турнике;
   - блокировка повышения веса `SafetyGuard` при боли в целевой мышце;
   - расчёт соблюдения плана, пропущенных дат, серий и объёма в `ProgramAdherenceEngine`;
   - генерация с фильтрацией инвентаря и опытом.
2. `ProgramsViewModelTest` (`:feature:programs`):
   - полный сценарий создания через конструктор, редактирования, копирования и удаления программы;
   - сценарий адаптивной генерации и применения недели мезоцикла с прогрессией.

**Статус локального запуска:** В контейнере разработки отсутствуют JDK и Android SDK, поэтому Gradle-сборка, lint и запуск unit-тестов **не выполнялись локально**. Необходим прогон в CI (GitHub Actions workflow `.github/workflows/android-native.yml`):

```bash
cd android-native
./gradlew --version --no-daemon
./gradlew projects --no-daemon --stacktrace
./gradlew test --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
./gradlew lint --no-daemon
```
