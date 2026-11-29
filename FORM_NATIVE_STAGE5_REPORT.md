# FORM Core Native Android — Stage 5: Profile & Athlete Workspace (`:feature:profile`)

## 1. Обзор и выбор модуля этапа
Проведён аудит старой веб-версии (`src/`) и завершённых нативных этапов Stage 0–4 (`Overview`, `Workouts`, `Active Workout Player`, `Anatomy`, `Statistics`, `Programs`).

Единственной неперенесённой основной вкладкой навигации в `FormAppRoot.kt` (заглушка `ProfileRoute`) оставался модуль **Профиль атлета и рабочее пространство настроек (`ProfileTab.tsx`)** вместе с его модальными рабочими экранами (`UserParametersModal.tsx`, `EquipmentModal.tsx`, `SettingsModal.tsx`, `ExerciseProgressModal.tsx`). В рамках **Stage 5** этот модуль полностью перенесён в нативный Android-стек (**Kotlin + Jetpack Compose + MVVM + Hilt + Room + DataStore + Flow**) без изменения исходников веб-версии (`src/`) и без поломки Stage 0–4.

---

## 2. Перенесённая функциональность веб-версии

1. **Профиль атлета (`ProfileScreen` + `EditProfileSheet`):**
   - Карточка биографии (уровень подготовки, имя, основная цель, 4 KPI: возраст, рост, вес с учётом `WeightUnit`, количество завершённых силовых тренировок).
   - Редактирование профиля с валидацией и двусторонней синхронизацией цели/уровня/опыта с `UserFitnessParameters` (`DefaultProfileRepository.updateProfile`).
2. **Параметры тренировок (`UserParametersSheet`):**
   - Выбор главной цели, уровня подготовки, места тренировок (`В зале`, `Дома`, `На улице`), частоты (2–6 дней/нед), длительности сессии (30–90 мин), доступных дней недели (`Пн–Вс`) и приоритетных мышечных групп (`MuscleDefinitions.CANONICAL_ANATOMY_MUSCLES`).
   - Чеклист ограничений по здоровью (`HealthRestrictionPresets.ALL`, учитываемых генератором и `SafetyGuard`) и список исключённых упражнений (добавление/удаление).
3. **Инвентарь и пресеты (`EquipmentSheet`):**
   - Пресеты оборудования из веб-версии (`Только свой вес`, `Домашний минимум`, `Гантели + турник`, `Полный тренажерный зал`, `Свой набор`) с сохранением пользовательских весов инвентаря (`applyEquipmentPreset`, `inferEquipmentPreset`).
   - Настройка диапазонов весов разборных гантелей (`minWeightKg`, `maxWeightKg`, `weightStepKg`) и максимального веса штанги (`maxWeightKg`) для генератора и прогрессии.
4. **Трекеры тела и самочувствия (`BodyMeasurementsSheet` + `WellbeingCheckinSheet`):**
   - Запись и просмотр истории замеров тела (`BodyMeasurement`: вес, талия, грудь, рука, бедро, заметки) с автоматическим обновлением текущего веса в `UserProfile` и валидацией.
   - Запись и история чек-инов самочувствия (`WellbeingCheckin`: сон в часах, усталость 1–5, крепатура 1–5, боль в суставах 1–5), напрямую используемых `AdaptiveLoadEngine` и `SafetyGuard`.
5. **Динамика рабочих весов и детальный график (`LiftProgressionCard` + `ProfileExerciseProgressSheet`):**
   - Выбор базового движения (`Жим` — `Жим штанги лежа`, `Присед` — `Приседания со штангой`, `Тяга` — `Становая тяга`, `Турник` — `Подтягивания`), пересчёт через существующий `StatisticsEngine.getExerciseProgression` (без дублирования расчётов).
   - Поддержка подтягиваний без дополнительного отягощения (график повторений `useRepsChart`) и с отягощением, пересчёт в `кг` / `lbs`.
   - Подробный модальный график на Jetpack Compose `Canvas` (кривые Безье, интерактивный выбор точки касанием, KPI: Рекорд PR / Последний / Δ, карточки выполненных подходов и тоннажа).
6. **Общая статистика активности:**
   - Расчёт реального тоннажа (тонны), регулярности (`CalendarCalculator.calculateYearStats`), средней длительности и серии дней без пропуска с игнорированием незавершённых (`IN_PROGRESS` / `SKIPPED`) и `SportType.REST`.
7. **Настройки приложения и живое применение темы (`SettingsSheet` + `FormTheme` + `MainActivity`):**
   - Поиск по разделам настроек.
   - Тема (`DARK`, `LIGHT`, `SYSTEM`), размер шрифта (`COMPACT`, `NORMAL`, `LARGE`), акцентный цвет (`EMERALD`, `MINT`, `AMBER`), уменьшение движения (`reducedMotion`), единица веса (`KG` / `LBS`), таймер отдыха (45/60/90/120 с), автопереход подхода, вибрация, настройки уведомлений и времени напоминаний.
   - Применение темы, системных баров, акцента и `LocalDensity` fontScale в реальном времени через `MainViewModel` -> `MainActivity` -> `FormTheme`.
   - Диагностика локального хранилища Room v2 (счётчики записей) и **полный сброс всех данных** (`RoomDatabaseResetGateway.clearAllTables()` + `ProfilePreferencesGateway.resetAllPreferences()`) с диалогом подтверждения.

---

## 3. Архитектура, хранение и изменённые файлы

### `:core:domain`
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ProfileEngine.kt` *(создан)* — пресеты оборудования (`EquipmentPreset`), `ProfileLiftKey`, агрегация `computeLifetimeStats` (поверх `StatisticsEngine` и `CalendarCalculator`), `computeLiftProgression`, KPI прогресса, форматирование весов `KG`/`LBS`, поиск по настройкам.
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/ProfileEngineTest.kt` *(создан)* — unit-тесты доменной логики профиля.

### `:core:database`, `:core:datastore`, `:core:data`
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/mapper/EntityMappers.kt` *(обновлён)* — добавлены мапперы `BodyMeasurementEntity.toDomain()` и `BodyMeasurement.toEntity()`.
- `android-native/core/database/src/main/kotlin/com/formcore/core/database/DatabaseResetGateway.kt` *(создан)* и `DatabaseModule.kt` *(обновлён)* — безопасный шлюз очистки таблиц Room без изменения существующих DAO-интерфейсов Stage 0–4.
- `android-native/core/datastore/src/main/kotlin/com/formcore/core/datastore/FormPreferencesDataStore.kt` *(обновлён)* — добавлен `ProfilePreferencesGateway` (`settingsFlow`, `updateSettings`, `resetAllPreferences()`).
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/ProfileRepository.kt` *(создан)* — `ProfileWorkspaceSnapshot`, `StorageHealthSummary`, `ProfileRepository`, `DefaultProfileRepository`.
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/di/DataModule.kt` *(обновлён)* — Hilt `@Binds` для `ProfileRepository` и `ProfilePreferencesGateway`.
- `android-native/core/data/src/test/kotlin/com/formcore/core/data/DefaultProfileRepositoryTest.kt` *(создан)* — unit-тесты синхронизации профиля/параметров, инвентаря, валидации замеров/чек-инов и полного сброса.

### `:core:designsystem` и `:app`
- `android-native/core/designsystem/src/main/kotlin/com/formcore/core/designsystem/FormColors.kt` *(обновлён)* — добавлены `FormThemeAccent` (`EMERALD`, `MINT`, `AMBER`) и `formColorPalette(darkTheme, accent)` с поддержкой тёмной и светлой тем.
- `android-native/core/designsystem/src/main/kotlin/com/formcore/core/designsystem/FormTheme.kt` *(обновлён)* — динамическая смена светлой/тёмной палитры, акцента и `LocalDensity` fontScale при полной обратной совместимости параметров по умолчанию.
- `android-native/app/src/main/kotlin/com/formcore/app/MainViewModel.kt` и `MainActivity.kt` *(обновлёны)* — реактивное применение `AppSettings` на корневой `FormTheme` и системные панели edge-to-edge.
- `android-native/app/src/main/kotlin/com/formcore/app/ui/FormAppRoot.kt` *(обновлён)* — замена заглушки на `ProfileScreen()` в `ProfileRoute`.
- `android-native/settings.gradle.kts` и `android-native/app/build.gradle.kts` *(обновлёны)* — подключение `:feature:profile`.

### `:feature:profile`
- `android-native/feature/profile/build.gradle.kts`, `consumer-rules.pro` *(созданы)*
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileUiState.kt` *(создан)*
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileUseCases.kt` *(создан)*
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileViewModel.kt` *(создан)*
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileScreen.kt` *(создан)*
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileSheets.kt` *(создан)*
- `android-native/feature/profile/src/test/kotlin/com/formcore/feature/profile/ProfileViewModelTest.kt` *(создан)*

---

## 4. Unit-тесты и статус проверки сборкой

Добавлены 3 набора unit-тестов:
1. `ProfileEngineTest` (`:core:domain`): пресеты инвентаря с сохранением кастомных весов, расчёт статистики жизни с фильтрацией `IN_PROGRESS`/`SKIPPED`/`REST`, переключение графика подтягиваний (свой вес vs доп. вес), расчёт KPI, конвертация `KG`/`LBS` и фильтрация поиска настроек.
2. `DefaultProfileRepositoryTest` (`:core:data`): двусторонняя синхронизация `UserProfile` и `UserFitnessParameters`, пресеты инвентаря, валидация замеров тела, клампинг значений чек-ина самочувствия и вызов очистки Room + DataStore при `resetAllData()`.
3. `ProfileViewModelTest` (`:feature:profile`): переключение базовых движений, автопереключение `REPS` для подтягиваний без отягощения, сохранение профиля/замеров/настроек/пресетов и полный цикл подтверждения сброса данных.

**Статус локальной проверки:**
- Выполнен ручной статический аудит импортов, сигнатур DAO/DI/Compose API и отсутствия неиспользуемых заглушек в `android-native/`. Исходный код `src/` не изменялся.
- Локальные `./gradlew test`, `:app:assembleDebug` и `./gradlew lint` **не запускались в контейнере**, так как в среде отсутствуют JDK и Android SDK. Сборку и тесты необходимо прогнать через GitHub Actions (`.github/workflows/android-native.yml`) или локально с Android SDK / JDK 17:
```bash
cd android-native
./gradlew test --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

---

## 5. Что ещё остаётся от старой веб-версии (для Stage 6)
Общая миграция пока **не объявлена завершённой**, так как из старой веб-версии и системной интеграции остаются:
1. **`EditSessionModal.tsx`** — ретроспективное редактирование уже завершённых силовых тренировок (веса, повторы, добавление/удаление подходов и заметок) из Истории/Обзора с пересчётом объёма и PR.
2. **Системное планирование уведомлений Android (`WorkManager` / `NotificationManager`)** — настройки `notificationsEnabled`, `workoutReminders`, `scheduledActivityReminders` и `reminderTime` уже сохраняются в DataStore и отображаются в UI настроек, но требуют подключения Android-планировщика уведомлений и разрешения `POST_NOTIFICATIONS` на уровне ОС.
3. **Полировка UX активной тренировки/завершения и резервное копирование** — звуковой сигнал окончания таймера отдыха (опционально к вибрации) и экспорт/импорт пользовательских данных JSON (аналог web `localStorage` бэкапа, при необходимости).
