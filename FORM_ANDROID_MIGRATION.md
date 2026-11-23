# FORM Core — Спецификация и план полной миграции на Native Android (Kotlin + Jetpack Compose)

> **Статус документа:** Исследование и проектирование (фаза аудита).  
> **Инвариант:** Исходный код Web/Capacitor-приложения (`src/`, `server.ts`, `capacitor.config.ts`) на данном этапе **не изменялся**, **не удалялся** и **не переписывался**.

---

## Содержание

1. [Полный технический аудит текущего проекта](#1-полный-технический-аудит-текущего-проекта)
2. [Текущая архитектура](#2-текущая-архитектура)
3. [Карта функциональности и таблица переноса](#3-карта-функциональности-и-таблица-переноса)
4. [Инвентаризация данных и схемы хранения](#4-инвентаризация-данных-и-схемы-хранения)
5. [Описание бизнес-логики и расчётных формул](#5-описание-бизнес-логики-и-расчётных-формул)
6. [Целевая Android-архитектура](#6-целевая-android-архитектура)
7. [Предварительная схема Room Database и DataStore](#7-предварительная-схема-room-database-и-datastore)
8. [План миграции данных (`LegacyDataImporter`)](#8-план-миграции-данных-legacydataimporter)
9. [План переноса интерфейса, навигации, дизайн-системы и анимаций](#9-план-переноса-интерфейса-навигации-дизайн-системы-и-анимаций)
10. [План тестирования](#10-план-тестирования)
11. [Риски и технический долг](#11-риски-и-технический-долг)
12. [Пошаговый план реализации (Этапы 0–8)](#12-пошаговый-план-реализации-этапы-08)

---

## 1. Полный технический аудит текущего проекта

### 1.1. Технологический стек и среда исполнения
- **Frontend:** React `19.0.1`, TypeScript `~5.8`/`7.0.2` (в `package.json` указана `"typescript": "^7.0.2"`), сборщик **Vite `8.3.0`** + `@vitejs/plugin-react 6.1.1`.
- **Стилизация и анимации:** Tailwind CSS `^4.3.3` (`@tailwindcss/vite`), иконки `lucide-react ^0.546.0`, анимации `motion ^12.23.24` (плюс скрытый транзитивный импорт `framer-motion` в `src/components/WorkoutCompletionScreen.tsx`).
- **Backend / Dev-сервер:** `server.ts` на `express ^4.21.2` + `tsx ^4.21.0`, `dotenv ^17.2.3`, `@google/genai ^2.4.0`. В режиме разработки монтирует `vite.middlewares`, в production раздаёт `dist/`, предоставляет POST `/api/generate-program`.
- **Android Wrapper:** `@capacitor/cli ^8.6.0`, `capacitor.config.ts` (`appId: "com.formcore.app"`, `appName: "form"`, `webDir: "dist"`, `backgroundColor: "#080D0E"`). Скрипт `scripts/configure-android-fullscreen.mjs` патчит нативный Android-проект (Java `MainActivity`, `styles.xml` v28/v29/v30, `activity_main.xml`, скрытие системных баров `WindowInsetsControllerCompat` + `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS`).
- **Тестовая среда:** `node:test`, `node:assert/strict`, `tsx`, `jsdom ^31.0.1` для UI/DOM-проверок.

### 1.2. Полная структура репозитория

| Директория / Файл | Назначение | Ключевые модули и символы |
|---|---|---|
| `/` (корень) | Конфигурация сборки, Capacitor, backend | `package.json`, `vite.config.ts`, `tsconfig.json`, `capacitor.config.ts`, `server.ts`, `index.html`, `metadata.json`, `.env.example`, `scripts/configure-android-fullscreen.mjs` |
| `src/` | Точка входа, стили, контекст | `main.tsx`, `App.tsx`, `index.css`, `styles/designSystem.ts`, `utils/animations.ts`, `utils/useElasticScroll.ts`, `context/AnimationContext.tsx` |
| `src/types/` | Базовые доменные модели и справочники | `workout.ts` (все TS-интерфейсы, `EXERCISE_CATALOG` [60 шт.], `MUSCLE_DEFINITIONS`, `SPORT_DEFINITIONS`, `EQUIPMENT_DEFAULT_LIST`, `UserFitnessParameters`, `AppSettings`) |
| `src/services/` | Хранение, миграции, генератор, Safety Gateway | `migrations.ts` (`CURRENT_SCHEMA_VERSION = 11`), `storage.ts` (`StorageService`, 19+ ключей), `programGenerator.ts`, `safetyContext.ts` |
| `src/training-core/` | Изолированное чистое ядро расчётов (Pure TS) | `config.ts`, `coreMath.ts`, `muscles.ts`, `calendar.ts`, `catalog.ts`, `dateUtils.ts`, `workoutDuration.ts`, `safetyGuard.ts`, `startingWeight.ts`, `adaptiveLoad.ts` |
| `src/training-core/__tests__/` и `tests/` | Автотесты ядра и UI-интеграций | `suite.ts` (98 unit-тестов), `integrationChecks.ts` (gateway, recovery, generator, autosave, PR, calendar), `tests/adaptiveLoad.test.ts` (12 тестов `node:test`), `workoutDuration.test.ts` (7 тестов) |
| `src/data/` | Расширенные каталоги упражнений и программ | `exerciseTypes.ts`, `fullExerciseCatalog.ts`, `exercisesPart1..7.ts` (суммарно 181 упражнение), `exerciseCatalog.ts` (`COMPREHENSIVE_EXERCISE_CATALOG`, 56 шт.), `directionsCatalog.ts` (8 силовых/ОФП + 7 мобилити/йога программ) |
| `src/components/` | Экраны, вкладки и модальные окна (24 файла) | `OverviewTab`, `WorkoutsTab`, `AnatomyTab`, `ProfileTab`, `BottomNavigation`, `ActiveWorkoutModal`, `WorkoutCompletionScreen`, `ProgramGeneratorModal`, `ProgramEditorModal`, `ExerciseLibraryView`, `ExerciseProgressModal`, `WeeklyScheduleModal`, `SportSessionModal`, `DayDetailsModal`, `WorkoutAnalyticsView`, `AnnualHeatmapCalendar`, `EquipmentModal`, `UserParametersModal`, `SettingsModal`, `AdaptiveLoadBanner`, `RecoveryBlockingScreen`, плюс дубли/неиспользуемые `ActiveExerciseCard`, `EditSessionModal`, `MonthCalendar`, `ElasticScroll`, `FormSelect` |
| `src/components/common/` | Унифицированные UI-примитивы | `Modal.tsx` (`Modal`, `ConfirmModal`, `PromptModal`), `FormSelect.tsx`, `MotionPrimitives.tsx` (`AnimatedNumber`, `MotionSwitch`, `MotionBar`), `ElasticScrollContainer.tsx` |
| `src/dev/regionProbe/` | Внутренний инструмент разметки масок атласа | `RegionProbePage.tsx` (открывается по `?probe=regions`), `generateMasks.ts`, `imageProcessor.ts` |
| `public/assets/aistudio/` | Ассеты атласа мышц + медиафайлы аудита | `form_core_atlas_mask.png`, `form_core_atlas_mapping.json` (1266×1243, 118 регионов, 102 назначены), `file_00000000520882109999d06d603d470c_f56b1378.png`, скриншоты/видео ревью |
| `app/applet/` | Разовые служебные скрипты генерации/выравнивания атласа | `generate_shorts_atlas.js/.cjs`, `test_align.ts/.js` |

### 1.3. Внешние зависимости и API
1. **Google Gemini API (`@google/genai`)**: вызывается исключительно на Node.js сервере в `server.ts` (`POST /api/generate-program`, модель `gemini-3.8-flash`, ключ `GEMINI_API_KEY` из `.env`). Клиент (`programGenerator.ts`) отправляет туда профиль, инвентарь и компактный срез каталога; при таймауте (`12000 ms`), ошибке сети или отсутствии ответа используется локальный алгоритмический фолбэк `generateLocalProgram`.
2. **Google Fonts (`Plus Jakarta Sans`)**: подключается в `index.html` по HTTPS. На Native Android шрифт должен быть встроен локально в `res/font/`.
3. **Браузерные Web API**:
   - `window.localStorage` (синхронное key-value хранилище на 5–10 МБ с кастомной контрольной суммой и карантином).
   - `Web Audio API` (`AudioContext` — генерация синусоидального тона 659.25 Гц E5 при окончании таймера отдыха).
   - `Vibration API` (`navigator.vibrate(...)`).
   - `HTML5 Canvas 2D` (`AnatomyTab.tsx` — композитинг растрового атласа, пиксельный hit-test по R+G каналам ID-маски).

---

## 2. Текущая архитектура

### 2.1. Слой представления (UI & Navigation)
- Навигация реализована без URL-роутера (кроме query-параметра `?probe=regions` в `App.tsx`, который переключает в `RegionProbePage`).
- В `App.tsx` верхнеуровневое дерево строго защищено **Startup Integrity Gate**:
  1. При инициализации вызывается `StorageService.initialize()` → `StorageService.getRecoveryState()`.
  2. Если `recoveryState.status === 'pending' || 'corrupted'`, рендерится **только** `RecoveryBlockingScreen`, блокирующий доступ к `MainAppContent` и любую запись до восстановления/подтверждённого сброса.
  3. Иначе монтируется `MainAppContent`, управляющий 4 вкладками через `activeTab: 'overview' | 'workouts' | 'anatomy' | 'profile'` и нижним доком `BottomNavigation`.
- Переходы между вкладками реализованы в `App.tsx` через `AnimatePresence mode="wait"` (используется `tabTransitionVariants`). Модальные окна открываются через локальные флаги состояния внутри `App.tsx` и дочерних вкладок.

### 2.2. Управление состоянием и реактивность
- Глобальный state-manager (Redux/Zustand) отсутствует. Источник истины — **синглтон `StorageService`** поверх `localStorage`.
- Реализована простая pub/sub подписка (`StorageService.subscribe(listener)`), через которую `App.tsx` и модальные экраны синхронизируют данные при изменениях (инкремент `refreshTick`).
- Для настроек анимаций введён `AnimationContext` (`src/context/AnimationContext.tsx`), который отслеживает `prefers-reduced-motion`, настройку пользователя `settings.reducedMotion` и ставит HTML-класс `.reduce-motion`.

### 2.3. Слой бизнес-логики (`src/training-core/` + `src/services/`)
- Взаимодействие UI → Данные инкапсулировано в `StorageService` (`src/services/storage.ts`), `programGenerator.ts` и `safetyContext.ts`:
  - `src/services/safetyContext.ts` служит **шлюзом (Safety Gateway)** для `startingWeight.ts`, `safetyGuard.ts` и `adaptiveLoad.ts`, собирая контекст (`profile`, `equipment`, `workoutSessions`, `sportSessions`, `wellbeingRecords`, `programs`, `customExercises`). Архитектурное правило: UI и `programGenerator.ts` не должны вызывать `safetyGuard`/`startingWeight` напрямую в обход `safetyContext.ts` (это проверяется AST/regex-тестами `findGatewayViolationsInSource` в `integrationChecks.ts`).
  - `src/training-core/*` не зависит от React, DOM и `localStorage` — все функции чистые, принимают явный контекст и время `now`.

### 2.4. Слой персистентности и защиты целостности (`src/services/migrations.ts`)
- Поскольку `localStorage` не транзакционен и подвержен обрывам/квоте/повреждению, в `migrations.ts` реализован сложный механизм:
  - Обёртка целостности `{ v: 1, checksum: "v1:<len>:<h1_fnv1a>:<h2_djb2>", data: T }`.
  - Карантин повреждённых ключей: сырой повреждённый JSON сохраняется в `form_corrupted_raw_<key>`, а имя ключа добавляется в `form_corrupted_locks_v1`, блокируя перезапись этого раздела.
  - Безопасные записи (`safeSetItem` с read-back верификацией) и транзакционные многоключевые снимки (`form_rollback_snapshot_v1`, `form_rollback_snapshot_staging_v1`, `form_pending_rollback_v1`).
  - Автоматический бэкап `form_backup_pre_v11` перед миграцией схемы на `v11`.

---

## 3. Карта функциональности и таблица переноса

### 3.1. Реестр пользовательских сценариев
1. **Онбординг / Быстрый старт и Стартовый экран (`OverviewTab`):** календарная тепловая карта за 12 месяцев, метрики текущей недели/стрика, быстрые действия запуска тренировки/спорта/программы, **Adaptive Load Banner**, редактирование/просмотр дня (`DayDetailsModal`, `WeeklyScheduleModal`).
2. **Программы и Библиотека (`WorkoutsTab`):** переключение активной программы, создание с нуля / редактирование дней и упражнений (`ProgramEditorModal`), генерация ИИ/алгоритмическая (`ProgramGeneratorModal`), преднастроенные направления силы/ОФП и мобилити/йоги (`directionsCatalog`), переключение активного дня, быстрая тренировка вне программы, библиотека на 181+ упражнений + создание/редактирование/удаление кастомных упражнений (`ExerciseLibraryView`), графики прогресса 1RM/тоннажа (`ExerciseProgressModal`), сводная аналитика (`WorkoutAnalyticsView`).
3. **Активная силовая тренировка (`ActiveWorkoutModal`):** фоноустойчивый секундомер (timestamp-based с паузой), автосохранение черновика (`form_active_workout_draft`) каждые 300 мс и при уходе со страницы (`pagehide`/`beforeunload`), восстановление незавершённой тренировки, подбор стартового веса (`startingWeight`), отметка подходов, ввод веса/повторов, Safety Guard предупреждения/замены/проверка самочувствия, визуализация мышц текущего упражнения (`visualize`), таймер отдыха со звуком/вибрацией, экран завершения (`WorkoutCompletionScreen`) с оценкой самочувствия 1–5 и детекцией новых PR.
4. **Дополнительный спорт и ОФП (`SportSessionModal`):** логирование бокса, бега, плавания, велосипеда, ММА, игровых/других видов спорта с длительностью и субъективной тяжестью (RPE 1–10), расчёт `loadUnits` и нагрузки на мышечные группы.
5. **Анатомия мышц (`AnatomyTab`):** интерактивный растровый атлас (спереди + сзади), фильтрация периодов (`Сессия`, `7 дней`, `30 дней`), тепловая окраска по % загрузки, tap-to-inspect с выносками и карточкой мышцы (восстановление, рекомендации, история, тоннаж), боковая шторка всех мышц (свайп влево / кнопка), симметрия нагрузки, кнопка сброса тепловой карты.
6. **Профиль, Параметры и Настройки (`ProfileTab`, `UserParametersModal`, `EquipmentModal`, `SettingsModal`):** имя/рост/вес/возраст/пол, фитнес-цель/уровень/локация/дни/предпочитаемые мышцы/ограничения здоровья/чёрный список упражнений, инвентарь с пресетами и шагом/максимумом гантелей и штанги, личные рекорды (PR), настройки UI/единиц/таймера/вибрации/уведомлений/диагностики и полного сброса, экран аварийного восстановления (`RecoveryBlockingScreen`).

### 3.2. Таблица переноса функциональности

| Существующая реализация | Целевая реализация | Что переносим | Риски | Тестирование |
|---|---|---|---|---|
| `App.tsx` (Startup Gate + 4 вкладки + `BottomNavigation`) | `MainActivity` + `AppRootComposable` + Compose `NavigationBar` (`NavHost`) | 4-вкладочную структуру, блокирующий экран при ошибке БД/импорта, edge-to-edge fullscreen | Несовпадение системных отступов (`WindowInsets`) с плавающим bottom bar | Compose UI тесты переключения вкладок, тест блокировки при corrupt DB |
| `OverviewTab.tsx` + `AnnualHeatmapCalendar.tsx` + `DayDetailsModal.tsx` | `OverviewScreen` + `OverviewViewModel` + Lazy/Canvas тепловая карта | 12-месячный календарь (Completed/Planned/Rest/Future), выбор дня, детали силовых/спорт-сессий, отметка «Отдых» | Производительность рендера 365 ячеек в Compose (лучше `Canvas` или оптимизированный `LazyRow` с кэшем цветов) | Unit-тесты `CalendarCalculator`, UI-тест отображения статусов дней |
| `AdaptiveLoadBanner.tsx` + `adaptiveLoad.ts` | Компонент `AdaptiveLoadCard` + `EvaluateAdaptiveLoadUseCase` | 4 категории рекомендаций, факты, превью снижения веса `-10%`/`-15%`, кнопки Принять/Отклонить с подавлением дублей | Случайная перезапись весов без подтверждения; отличие форматов подписей дат | Порт всех 12 сценариев из `adaptiveLoad.test.ts` на JUnit5 |
| `WorkoutsTab.tsx` + `ProgramGeneratorModal.tsx` (`server.ts` + `programGenerator.ts`) | `WorkoutsScreen` + `ProgramGeneratorSheet` + Retrofit/Ktor (опционально) + `LocalProgramGenerator` | Локальный генератор (полностью), редактирование/переключение/активация программ, 15 готовых направлений (`directionsCatalog`) | Ключ `GEMINI_API_KEY` нельзя хранить в APK; в офлайне нужен надёжный fallback | Unit-тесты локального генератора на совместимость с оборудованием и ограничениями |
| `ProgramEditorModal.tsx` + `WeeklyScheduleModal.tsx` | `ProgramEditorScreen` + `WeeklyScheduleSheet` | Редактор дней/упражнений (переупорядочивание, сеты, повторы, отдых, дублирование дня), расписание на неделю | Потеря фокуса/состояния при вводе в `LazyColumn` на Android | Compose UI тесты добавления/удаления/перемещения упражнений |
| `ExerciseLibraryView.tsx` + `exercisesPart1..7.ts` + `ExerciseProgressModal.tsx` | `ExerciseLibraryScreen` + `CustomExerciseDialog` + `ExerciseProgressSheet` (Room `exercises` table) | Полный каталог (181+ упражнений), фильтрация по мышце/инвентарю/сложности/поиску, CRUD кастомных упражнений, график 1RM | Дублирование в 3 TS-файлах (`EXERCISE_CATALOG` vs `COMPREHENSIVE_EXERCISE_CATALOG` vs `COMPREHENSIVE_FULL_CATALOG`) | DAO тесты поиска/фильтрации, тесты CRUD кастомных упражнений, тест расчёта Epley 1RM |
| `ActiveWorkoutModal.tsx` + `workoutDuration.ts` + `WorkoutCompletionScreen.tsx` | `ActiveWorkoutScreen` (`ForegroundService` для таймера опционально) + `WorkoutCompletionScreen` | Секундомер по `elapsedRealtime`/`currentTimeMillis`, паузы, автосейв черновика в Room, круговой прогресс-вес, таймер отдыха (SoundPool/ToneGenerator + Vibrator), оценка самочувствия 1–5, PR детекция | Убийство процесса ОС при свёрнутой тренировке (решается сохранением timestamp старта/паузы в Room/DataStore) | Unit-тесты `WorkoutDurationCalculator`, интеграционные тесты автосейва и финализации |
| `SafetyGuard` (`safetyGuard.ts`) + `StartingWeight` (`startingWeight.ts`) + `safetyContext.ts` | `SafetyGuardEngine` + `StartingWeightResolver` (`:domain` модуль) | 5-уровневый приоритет стартового веса, trial-лесенка, вето по боли/ограничениям/возрасту <18, подтверждение свежести самочувствия | Расхождение округлений шага (`step = 2.5`) и приоритета источников истории | Полный порт всех 98 тестов из `suite.ts` в JUnit5 |
| `SportSessionModal.tsx` | `SportSessionBottomSheet` + `LogSportSessionUseCase` | 6 видов спорта (`SPORT_DEFINITIONS`), RPE 1–10, расчёт `loadUnits` и мышечных коэффициентов, сохранение в историю | Отсутствие отметки статуса дня в `deriveRealActivityMap` для спорта (требует решения) | Unit-тесты расчёта нагрузки спорта и валидации полей |
| `AnatomyTab.tsx` + `form_core_atlas_mask.png` + `form_core_atlas_mapping.json` | `AnatomyScreen` (`Android Bitmap` + Compose `Canvas` + `pointerInput`) | Масштабируемая/кликабельная карта спереди+сзади, цветовая кодировка %, шторка всех мышц, карточка детализации и сброс | **Высокий риск:** OOM/лаги при перерисовке `1266x1243` Bitmap; dev-кнопка отладки и захардкоженная симметрия 49.2%/50.8% | Бенчмарк рендера на бюджетном Android, тест точности hit-test по маске ID |
| `ProfileTab.tsx` + `UserParametersModal.tsx` + `EquipmentModal.tsx` + `SettingsModal.tsx` | `ProfileScreen` + `ProfileEditSheet` + `ParametersScreen` + `EquipmentScreen` + `SettingsScreen` | Редактирование антропометрии, целей/ограничений, инвентаря (пресеты + шаг веса), PR-витрина, настройки темы/уведомлений (`WorkManager`)/сброса | В веб-версии `theme: 'light'` и `accentColor` в `AppSettings` фактически почти не меняют UI, уведомления не планируются | Тесты DataStore/Room настроек, проверка WorkManager напоминаний |
| `WorkoutAnalyticsView.tsx` + `MonthCalendar.tsx` + `EditSessionModal.tsx` + `ActiveExerciseCard.tsx` | `AnalyticsScreen` (внутри Workouts); **неиспользуемые компоненты не переносить без решения** | Аналитика за период (тоннаж, длительность, частота, распределение мышц); `EditSessionModal` можно вернуть как фичу редактирования прошлой сессии | `EditSessionModal`, `MonthCalendar`, `ActiveExerciseCard` сейчас не смонтированы в UI-дереве | Тесты агрегации статистики по периодам `7d`/`30d`/`90d`/`all` |

---

## 4. Инвентаризация данных и схемы хранения

### 4.1. Полный реестр ключей `localStorage`

**Текущая версия схемы:** `CURRENT_SCHEMA_VERSION = 11` (`src/services/migrations.ts:11`).  
Все основные ключи из `STORAGE_KEYS` (`src/services/storage.ts:55–75`) оборачиваются в конверт `StorageEnvelope<T>`:
```ts
{
  v: 1, // ENVELOPE_VERSION
  checksum: "v1:<length>:<fnv1aHex>:<djb2Hex>",
  data: T
}
```

#### Основные доменные ключи (`STORAGE_KEYS`)

| Ключ `localStorage` | Константа `STORAGE_KEYS` | Тип данных (`src/types/workout.ts`) | Описание и особенности нормализации |
|---|---|---|---|
| `form_user_profile` | `PROFILE` | `UserProfile` | Имя, возраст, пол, рост, вес (кг), аватарка (опционально) |
| `form_equipment_list` | `EQUIPMENT` | `EquipmentItem[]` | 11 категорий инвентаря (`selected`, `minWeightKg`, `maxWeightKg`, `weightStepKg`) |
| `form_user_parameters` | `PARAMETERS` | `UserFitnessParameters` | Цель, уровень, локация, дней/неделю, длительность, доступные дни, `preferredMuscles`, `excludedExercises`, `healthRestrictions` |
| `form_workout_programs` | `PROGRAMS` | `WorkoutProgram[]` | Массив программ с `days[]` и `exercises[]` |
| `form_active_program_id` | `ACTIVE_PROGRAM_ID` | `string \| null` | ID активной программы (или `null`) |
| `form_workout_sessions` | `SESSIONS` | `WorkoutSession[]` | Выполненные силовые тренировки (`exercises`, `sets`, `bodyWeightKgAtWorkout`, `postWorkoutWellbeing`, `start/endTimestamp`, `durationSeconds`, PR-ы не внутри, но пересчитываются) |
| `form_sport_sessions` | `SPORT_SESSIONS` | `SportSession[]` | Кардио/единоборства/ОФП (`sportType`, `durationMinutes`, `rpe`, `loadUnits`, `musclesWorked`) |
| `form_wellbeing_records` | `WELLBEING` | `WellbeingRecord[]` | Чек-ины самочувствия до/в процессе тренировки (`energy`, `sleep`, `soreness`, `painAreas[]`, `generalPainLevel`, `context`, `date`) |
| `form_personal_records` | `RECORDS` | `PersonalRecord[]` | Рекорды по упражнениям (`weightKg`, `reps`, `estimated1RM`, `date`, `exerciseName`, `exerciseId?`) |
| `form_calendar_status` | `CALENDAR_STATUS` | `Record<string, 'completed' \| 'planned' \| 'rest'>` | Ручные пометки дней (главным образом `'rest'`; `'planned'`/`'completed'` также могут присутствовать исторически) |
| `form_custom_exercises` | `CUSTOM_EXERCISES` | `FullExerciseItem[]` | Пользовательские упражнения (`isCustom: true`) |
| `form_app_settings` | `SETTINGS` | `AppSettings` | Тема, размер текста, акцент, `reducedMotion`, `weightUnit`, `defaultRestSeconds`, `autoAdvanceSet`, `vibrateOnTimerEnd`, `notificationsEnabled`, `reminderTime` |
| `form_anatomy_reset_time` | `ANATOMY_RESET_TIME` | `number` (epoch ms) | Timestamp сброса тепловой карты (фильтрует сессии для `AnatomyTab`) |
| `form_active_day_idx` | `ACTIVE_DAY_IDX` | `number` | Индекс текущего дня активной программы (`0..N-1`) |
| `form_active_workout_draft` | `ACTIVE_WORKOUT_DRAFT` | `ActiveWorkoutDraft` | Черновик незавершённой тренировки (`exercises`, `startTimestamp`, `accumulatedPausedMs`, `pausedAtTimestamp`, `wellbeingConfirmed`, `sessionPainArea`) |
| `form_adaptive_dismissed` | `ADAPTIVE_DISMISSED` | `AdaptiveDismissedEntry[]` | Отклонённые рекомендации с `signature` и `category` |
| `form_adaptive_accepted` | `ADAPTIVE_ACCEPTED` | `AdaptiveAcceptedEntry[]` | Принятые рекомендации (`appliedDiffsCount`, `category`, `signature`) |
| `form_backup_meta` | `BACKUP_META` | `BackupMeta` | Метаданные резервных копий / операций |
| `form_last_write_error` | `LAST_WRITE_ERROR` | `string \| null` | Текст последней ошибки записи `safeSetItem` |

#### Служебные ключи целостности, миграций и отладки (`src/services/migrations.ts`, `AnatomyTab.tsx`)
- `form_schema_version_v1` — номер версии схемы (`11`).
- `form_backup_pre_v11` — автоматический снимок всех ключей до запуска миграции до `v11`.
- `form_corrupted_locks_v1` — JSON-список заблокированных (повреждённых) ключей.
- `form_corrupted_raw_<key>` — сырое повреждённое содержимое конкретного ключа для аварийного экспорта.
- `form_pending_rollback_v1`, `form_rollback_snapshot_v1`, `form_rollback_snapshot_staging_v1` — маркер и снимки атомарного отката транзакций.
- `form_storage_lease_v1` — межвкладочный/процессный lease lock (`ownerId`, `expiresAt`).
- `form_reduced_motion` — отдельный флаг доступности из `AnimationContext.tsx`.
- `form_anatomy_custom_mapping` — ключ кастомного маппинга атласа (записывается в Debug-режиме `AnatomyTab.tsx:2861`, но удаляется при монтировании в `AnatomyTab.tsx:480` для принудительного использования встроенного `form_core_atlas_mapping.json`).

### 4.2. Исторические миграции (до v11)
В `src/services/migrations.ts` реализована ступенчатая миграция (`migrateKeyToLatest` / `runAllMigrations` с `v0` до `v11`):
- Нормализация enum-полей `goal`, `level`, `location`, маппинг старых названий мышц (`rearDelts` → `rear_delts`, `lowerBack` → `lowerback` и т.п.).
- Очистка `weightKg: null` вместо `0` для силовых упражнений без подобранного веса; принудительный `weightKg = 0` для `bodyweight_only` упражнений.
- Нормализация дат в `YYYY-MM-DD` локального часового пояса (`dateUtils.ts`), защита от отрицательных `durationMinutes` / `durationSeconds`.
- Восстановление отсутствующих полей `WorkoutSession`, `ProgramDay`, `ProgramExercise`.
- Каждая запись перед сохранением прогоняется через санитизатор, а при падении валидации структуры помечается повреждённой (карантин), чтобы не затереть пользовательские данные дефолтами.

### 4.3. Граф связей сущностей
- `WorkoutProgram (1) ──< ProgramDay (N) ──< ProgramExercise (M)`
- `WorkoutSession (1) ──< WorkoutExercise (N) ──< ExerciseSet (K)` (+ опциональные `programId`, `dayId`, `bodyWeightKgAtWorkout`)
- `PersonalRecord` логически связан с `Exercise` (через `exerciseId` или нормализованное имя) и `WorkoutSession` (через `sessionId` / `date`).
- `WellbeingRecord` может быть общим (до тренировки) или привязанным к дате/контексту.
- `AdaptiveRecommendation` (вычисляемая сущность в рантайме) опирается на `WorkoutSession` + `SportSession` + `WellbeingRecord` + `AdaptiveDismissedEntry` + `AdaptiveAcceptedEntry`, а при нажатии «Принять» модифицирует `targetWeight` / `sets` в активной `WorkoutProgram`.

---

## 5. Описание бизнес-логики и расчётных формул

### 5.1. Математическое ядро (`src/training-core/coreMath.ts`, `config.ts`)
1. **Эквивалент собственного веса (`getBodyweightEquivalentKg`):**
   $$\text{BW}_{\text{eq}} = \text{round}(\text{bodyWeightKg} \times 0.5)$$
   где `bodyWeightKg` берётся из `session.bodyWeightKgAtWorkout`, если он задан, иначе из профиля (или дефолта `75` кг через `resolveSessionBodyWeightKg`).
2. **Определение упражнения только с собственным весом (`isBodyweightOnlyExercise` в `catalog.ts`):**
   - Определяется **строго по категории оборудования**, а не по подстроке в названии: `requiredEquipment === 'bodyweight' || requiredEquipment === 'jump_rope'`.
   - Комбинированные упражнения (`isBodyweight === true`, но `requiredEquipment` — `'pullup_bar'`, `'dip_bars'`, `'gym_machines'`, например подтягивания с отягощением, брусья, гиперэкстензия) **допускают ввод `weightKg` как дополнительного отягощения**.
3. **Тоннаж подхода (`getSetEffectiveVolumeKg`):**
   - Если `set.completed !== true` или `reps <= 0` → `0`.
   - Если `isBodyweightOnlyExercise(ex)` → $\text{BW}_{\text{eq}} \times \text{reps}$.
   - Если `ex.isBodyweight` (комбинированное) → $(\text{BW}_{\text{eq}} + \max(0, \text{weightKg} ?? 0)) \times \text{reps}$.
   - Иначе (внешнее отягощение) → $\max(0, \text{weightKg} ?? 0) \times \text{reps}$.
4. **Оценка разового максимума (1RM, формула Эпли):**
   - В `coreMath.ts` / `storage.ts`: при `reps === 1` → `weight`; при `reps > 1` → $\text{round}(W \times (1 + \text{reps} / 30))$. (Для bodyweight-only упражнений силовые 1RM по весу не считаются или отображают повторы).

### 5.2. Мышечная нагрузка и восстановление (`muscles.ts`, `storage.ts`, `AnatomyTab.tsx`)
- **Канонических групп мышц:** `27` ключей (`CANONICAL_MUSCLE_KEYS`), объединяемых в категории `upper` / `core` / `lower`. Legacy-ключ `rearDelts` нормализуется к `rear_delts`.
- **Окна расчёта:** `'session'` (сегодня / последняя), `'7d'` (7 дней), `'30d'` (30 дней) — учитываются только записи после `form_anatomy_reset_time`.
- **Коэффициенты участия мышц (обнаружено расхождение!):**
  - В `config.ts` (`TRAINING_CORE_CONFIG.muscleLoad.secondaryWeight`) заявлено `0.5`.
  - В `storage.ts` (`getMuscleStats` / `getDetailedMuscleDiagnostics`) для **силовых тренировок** вторичные мышцы учитываются с весом **`0.45`**, а для **спортивных сессий** — с весом **`0.5`**.
- **Спортивная нагрузка (`SPORT_DEFINITIONS` в `types/workout.ts`):**
  - Виды спорта: `boxing` (`loadMultiplier = 1.65`), `running` (`1.35`), `swimming` (`1.45`), `cycling` (`1.30`), `martial_arts` (`1.70`), `other` (`1.20`).
  - Расчёт единиц нагрузки (`calcSportLoadUnits` / `adaptiveLoad.ts`):
    $$\text{loadUnits} = \text{round}(\text{durationMinutes} \times \text{effectiveRpe} \times (\text{loadMultiplier} / 2.0))$$

### 5.3. Подбор стартового веса (`src/training-core/startingWeight.ts`)
Строгая 5-уровневая иерархия приоритетов с округлением к шагу инвентаря (`roundToAvailableIncrement`):
- **Уровень 0a (`bodyweight_only`):** всегда `0` кг (`reason = 'bodyweight'`).
- **Уровень 0b (`explicit_program`):** сохранённый `targetWeight > 0` в программе — используется только если проходит `SafetyGuard` (нет боли/ограничений/резкого скачка).
- **Уровень 1 (`exact_history`):** последний выполненный сет того же упражнения из `workoutSessions` (поиск по `exerciseId`, затем по нормализованному названию). При паузе > 14 дней применяется коэффициент возврата `0.85` (при возрасте ≥ 45 лет или подростках < 18 лет учитываются консервативные кэпы).
- **Уровень 2 (`similar_exercise`):** подбор похожего упражнения по паттерну движения (`push_horizontal`, `push_vertical`, `pull_horizontal`, `pull_vertical`, `squat`, `hinge`, `isolation_arm`, etc.), мультипликатору переноса между типом снаряда (штанга ↔ гантели ↔ тренажёр), пересчёту под целевые повторы через Эпли и пробной лесенке `buildTrialRampWeights` (`65% → 85% → 100%`).
- **Уровень 3 (`profile_estimate`):** расчёт на основе пола, веса тела, уровня подготовки (`levelFactor`), цели (`goalFactor`) и диапазона повторений (`repScale`), ограниченный `78%` от каталожного референса (или `55%` в консервативном режиме). **Важно:** несиловой спорт (бокс, бег и т.п.) никогда не повышает стартовый силовой вес, а при свежей тяжёлой нагрузке снижает оценку на `-10%`.
- **Уровень 4 (`needs_selection`):** если данных недостаточно или сработал safety-блок → возвращается `null`, UI показывает `«Подберите вес»`.

### 5.4. Система безопасности (`src/training-core/safetyGuard.ts`)
- Жёсткое **вето** на упражнение, если:
  - имя/ID в `excludedExercises`;
  - оно конфликтует с `healthRestrictions` (например, «Без осевой нагрузки на позвоночник» блокирует приседы/становые со штангой и жимы стоя);
  - у пользователя зафиксирована общая суставная боль $\ge 3$ или локальная боль в целевой мышце $\ge 3$.
- **Свежесть самочувствия:** если последнему чек-ину `> 3` дней (`requiresWellbeingUpdate = true`), перед опасными/тяжёлыми движениями и на старте тренировки `ActiveWorkoutModal` требует подтвердить отсутствие боли (`confirmWellbeingPainArea`).
- **Защита от резкого скачка веса:** прирост `>= 35%` относительно исторической базы требует явного подтверждения, но полностью блокируется при боли, перерыве > 14 дней, падении повторов или несовершеннолетнем возрасте (`< 18`: `allowFailureSets = false`, `-15%` кап).

### 5.5. Адаптивная нагрузка (`src/training-core/adaptiveLoad.ts`)
- Посттренировочная оценка: `1..5` (`POST_WORKOUT_WELLBEING_LABELS`: от «Очень плохо» до «Отлично») либо `'skipped'` (исключается из средних оценок, но физический тоннаж/нагрузка сессии продолжают учитываться).
- Единицы нормализованной нагрузки AU агрегируются за `7d`, `14d`, `28d baseline`, `30d`, считаются `consecutiveActiveDays` и серия низких оценок (`<= 2`).
- Формирует максимум 1 приоритетную рекомендацию из 4 категорий:
  1. `pain_or_severe_fatigue` (критичная, медицинский дисклеймер, предложение `-15%` рабочего веса);
  2. `multi_sport_overload` (высокая суммарная AU от зала + бокса/бега + дефицит дней отдыха, `-10%` или `-15%`);
  3. `consecutive_low_wellbeing` (2+ низкие оценки подряд на фоне нагрузки, `-10%`);
  4. `non_training_fatigue` (плохое самочувствие при низкой нагрузке — советует проверить сон/стресс, **не обвиняя** интенсивность тренировок).
- **Главный инвариант:** система **никогда** автоматически не повышает рабочие веса от оценок `4–5` и не применяет снижение без нажатия «Принять рекомендацию». Отклонённая рекомендация помечается сигнатурой (`signature`) и не появляется повторно, пока не появятся существенно новые триггеры.

### 5.6. Генерация программ (`src/services/programGenerator.ts` + `server.ts`)
- Приоритетный путь: `POST /api/generate-program` → Gemini `gemini-3.8-flash` с жёстким JSON-контрактом (`responseSchema`) и отфильтрованным по доступному оборудованию каталогом.
- Пост-валидация на клиенте (`programGenerator.ts`): проверка каждого упражнения через `SafetyGateway`, фильтр по инвентарю, заполнение `exerciseId`, рест-таймеров и безопасного стартового веса.
- Детерминированный фолбэк `generateLocalProgram`: формирует сплиты на 2–6 дней (Full Body / Upper-Lower / PPL) по цели, уровню, локации и ограничениям без участия сети.

### 5.7. Таймер активной тренировки (`src/training-core/workoutDuration.ts`)
- Длительность не зависит от тиков JS `setInterval` и переживает сворачивание приложения:
  $$\text{elapsedMs} = \max\Big(0,\; (\text{pausedAtTimestamp} ?? \text{now}) - \text{startTimestamp} - \text{accumulatedPausedMs}\Big)$$
- При завершении во время паузы `finalizeWorkoutTiming` автоматически учитывает последний интервал паузы в `accumulatedPausedMs` и фиксирует `endTimestamp` и `durationSeconds`.

### 5.8. Аналитика и личные рекорды (`storage.ts`, `calendar.ts`)
- **PR (`getPersonalRecord` vs `recalculatePersonalRecordsForAllSessions`):** здесь выявлена несогласованность (см. раздел 11): `getPersonalRecord` и история упражнения допускают поиск по подстроке (`length >= 6`), а группировка всех PR и полный пересчёт используют строго нормализованное точное имя.
- **Календарь (`deriveRealActivityMap` в `calendar.ts`):** помечает день зелёным статусом `'completed'` **только** при наличии завершённой `WorkoutSession`, игнорируя `SportSession` (несмотря на то, что `saveSportSession` вручную пишет `setDayStatus(date, 'completed')` в `CALENDAR_STATUS`).

---

## 6. Целевая Android-архитектура

### 6.1. Оценка и обоснование архитектуры
Предлагается модульная **Clean Architecture + MVVM + UDF (Unidirectional Data Flow)** с одиночной Activity (`Single Activity`) и Jetpack Compose:
- Почему это оптимально для FORM Core:
  1. **Офлайн-приоритет и скорость:** 99% логики (журнал, веса, Safety Guard, адаптивная нагрузка, анатомия, генератор фолбэк) должны работать локально без задержек WebView и сериализации JSON.
  2. **Чистая переносимость ядра (`:core:domain`):** весь каталог алгоритмов из `src/training-core/` не зависит от Android SDK и переносится в чистые Kotlin-классы, тестируемые мгновенно на JVM (`JUnit 5`).
  3. **Надёжность персистентности:** SQLite + **Room** (ACID-транзакции, внешние ключи, индексы) полностью устраняют проблемы квоты `localStorage`, необходимость ручных FNV-1a/DJB2 чексумм, карантинных блокировок и маркерных откатов.
  4. **Фоновая работа:** **WorkManager** для локальных напоминаний о тренировках (вместо неработающих заглушек настроек в вебе) и при необходимости `ForegroundService` / `Chronometer` нотификации для активной тренировки и таймера отдыха.

### 6.2. Стек целевого проекта
- **Язык:** Kotlin 2.1+
- **UI:** Jetpack Compose (Material 3 + полностью кастомная дизайн-система FORM Core Dark), Navigation Compose (Type-Safe `@Serializable` routes).
- **DI:** Hilt (Dagger Hilt + `hilt-navigation-compose` + `hilt-work`).
- **БД и Настройки:** Room (`2.7+`, KSP) + Proto/Preferences DataStore.
- **Асинхронность:** Kotlin Coroutines & `StateFlow` / `SharedFlow`.
- **Сеть (опционально для ИИ-генерации):** Ktor Client / Retrofit + `kotlinx.serialization`.
- **Уведомления / Фон:** `WorkManager`, NotificationCompat, `AudioManager` / `ToneGenerator`, `VibrationEffect` (`VibratorManager`).
- **Тесты:** JUnit 5, `kotlinx-coroutines-test`, Turbine, Room in-memory testing, Compose UI Test (`createComposeRule`).

### 6.3. Структура Gradle-модулей и пакетов

```text
app/                                # Точка входа (FormApplication, MainActivity, NavGraph, DI root)
core/
  model/                            # Чистые Kotlin data classes & enums (UserProfile, WorkoutSession, etc.)
  domain/                           # Чистая бизнес-логика без Android SDK (порт src/training-core/*):
                                    #   BodyweightMath, StartingWeightResolver, SafetyGuardEngine,
                                    #   AdaptiveLoadEngine, MuscleLoadCalculator, WorkoutDurationCalculator,
                                    #   CalendarCalculator, LocalProgramGenerator, OneRepMaxCalculator
  database/                         # Room Database, Entities, Relations, DAOs, TypeConverters, LegacyDataImporter
  datastore/                        # Preferences DataStore (AppSettings, activeDayIdx, anatomyResetTime, draft/onboarding)
  data/                             # Repository интерфейсы и их реализации (WorkoutRepository, ProgramRepository,
                                    #   CatalogRepository, AnalyticsRepository, SafetyGatewayImpl)
  network/                          # Опциональный клиент к удалённому прокси /api/generate-program
  designsystem/                     # Токены цветов, типографики, шейпов, общие FormModal, FormButton, FormSelect, Motion
feature/
  overview/                         # OverviewScreen, OverviewViewModel, AnnualHeatmapCanvas, DayDetailsSheet, AdaptiveBanner
  workouts/                         # WorkoutsScreen, ProgramGeneratorSheet, ProgramEditorScreen, WeeklyScheduleSheet,
                                    #   ExerciseLibraryScreen, ExerciseProgressSheet, AnalyticsScreen
  activeworkout/                    # ActiveWorkoutScreen, ActiveWorkoutViewModel, RestTimerController,
                                    #   WorkoutCompletionScreen, WeightEditorDialog
  anatomy/                          # AnatomyScreen, AnatomyViewModel, AnatomyAtlasCanvas (Bitmap+Mask), MuscleDetailSheet
  sport/                            # SportSessionSheet, SportSessionViewModel
  profile/                          # ProfileScreen, UserParametersScreen, EquipmentScreen, SettingsScreen,
                                    #   MigrationRecoveryScreen
```

---

## 7. Предварительная схема Room Database и DataStore

### 7.1. Разделение хранения: Room vs DataStore
- **Room Database (`form_core.db`, version = 1)** — все реляционные, коллекционные и транзакционные данные (профиль, инвентарь, параметры, каталог упражнений, программы, дни, упражнения, сеты, сессии, спорт, самочувствие, рекорды, пометки календаря, принятые/отклонённые рекомендации, активный черновик).
- **Preferences DataStore (`form_settings.preferences_pb`)** — лёгкие скалярные флаги и настройки: `AppSettings`, `activeProgramId`, `activeDayIndex`, `anatomyResetTimestampMs`, `legacyMigrationStatus` (`NOT_STARTED | IN_PROGRESS | COMPLETED | FAILED`).

### 7.2. Сущности Room (Entities), связи, индексы и конвертеры

#### TypeConverters (`Converters.kt`)
- `List<String>` ↔ JSON string (`kotlinx.serialization`)
- `List<MuscleGroup>` ↔ JSON string
- `LocalDate` ↔ ISO-8601 string (`"YYYY-MM-DD"`)

#### Основные таблицы

1. **`user_profile`** (`id = 1` singleton row)
   - `id: Int` (PK), `name: String`, `age: Int`, `gender: String`, `heightCm: Int`, `weightKg: Double`, `avatarUri: String?`
2. **`user_fitness_parameters`** (`id = 1` singleton row)
   - `id: Int` (PK), `goal: String`, `level: String`, `location: String`, `daysPerWeek: Int`, `durationMinutes: Int`, `availableDays: List<String>`, `preferredMuscles: List<String>`, `excludedExercises: List<String>`, `healthRestrictions: List<String>`
3. **`equipment_items`**
   - `id: String` (PK — `'bodyweight'`, `'barbell'`, etc.), `name: String`, `categoryName: String`, `selected: Boolean`, `minWeightKg: Double?`, `maxWeightKg: Double?`, `weightStepKg: Double?`, `sortOrder: Int`
4. **`exercises_catalog`** (встроенный каталог 181+ шт. предзаполняется/синхронизируется при старте + `isCustom = true`)
   - `id: String` (PK), `name: String`, `nameEn: String`, `categoryKey: String`, `categoryNameRu: String`, `subCategory: String?`, `primaryMuscle: String`, `secondaryMuscles: List<String>`, `isBodyweight: Boolean`, `requiredEquipment: String`, `equipmentNameRu: String`, `location: String`, `movementType: String`, `difficulty: String`, `homeFriendly: Boolean`, `defaultSets: Int`, `defaultReps: Int`, `defaultWeight: Double`, `defaultRestSeconds: Int`, `technique: String`, `alternatives: List<String>`, `isCustom: Boolean`
   - *Индексы:* `index(primaryMuscle)`, `index(requiredEquipment)`, `index(isCustom)`
5. **`workout_programs`**
   - `id: String` (PK), `name: String`, `description: String`, `createdAtIso: String`, `source: String` (`"ai" | "local" | "custom" | "direction"`)
6. **`program_days`**
   - `id: String` (PK), `programId: String` (FK → `workout_programs.id` `ON DELETE CASCADE`), `dayOrder: Int`, `dayName: String`, `focus: String`
   - *Индекс:* `(programId, dayOrder)`
7. **`program_exercises`**
   - `id: String` (PK), `dayId: String` (FK → `program_days.id` `ON DELETE CASCADE`), `exerciseOrder: Int`, `exerciseId: String?`, `name: String`, `targetMuscle: String`, `secondaryMuscles: List<String>`, `sets: Int`, `targetReps: Int`, `targetWeightKg: Double?`, `restSeconds: Int`, `isBodyweight: Boolean`, `requiredEquipment: String?`, `notes: String?`
   - *Индекс:* `(dayId, exerciseOrder)`
8. **`workout_sessions`**
   - `id: String` (PK), `programId: String?`, `dayId: String?`, `name: String`, `date: String` (`YYYY-MM-DD`), `durationMinutes: Int`, `durationSeconds: Int`, `startTimestamp: Long?`, `endTimestamp: Long?`, `accumulatedPausedMs: Long`, `totalVolumeKg: Double`, `completedSets: Int`, `totalReps: Int`, `bodyWeightKgAtWorkout: Double?`, `notes: String?`, `status: String` (`"completed"`), `wellbeingRating: Int?` (`1..5`), `wellbeingSkipped: Boolean`, `wellbeingRatedAt: Long?`
   - *Индексы:* `index(date)`, `index(startTimestamp)`
9. **`workout_session_exercises`**
   - `id: String` (PK), `sessionId: String` (FK → `workout_sessions.id` `ON DELETE CASCADE`), `exerciseOrder: Int`, `exerciseId: String?`, `name: String`, `targetMuscle: String`, `secondaryMuscles: List<String>`, `isBodyweight: Boolean`, `requiredEquipment: String?`, `restSeconds: Int`
   - *Индекс:* `(sessionId, exerciseOrder)`, `index(exerciseId)`
10. **`exercise_sets`**
    - `id: Long` (PK autoGenerate), `sessionExerciseId: String` (FK → `workout_session_exercises.id` `ON DELETE CASCADE`), `setNumber: Int`, `weightKg: Double?`, `reps: Int`, `completed: Boolean`, `note: String?`
    - *Индекс:* `(sessionExerciseId, setNumber)`
11. **`sport_sessions`**
    - `id: String` (PK), `sportType: String`, `customName: String?`, `date: String`, `durationMinutes: Int`, `rpe: Int`, `loadMultiplier: Double`, `loadUnits: Int`, `musclesWorked: List<String>`, `notes: String?`, `createdAt: Long`
    - *Индекс:* `index(date)`
12. **`wellbeing_records`**
    - `id: String` (PK), `date: String`, `timestamp: Long`, `energy: Int`, `sleepQuality: Int`, `muscleSoreness: Int`, `generalPainLevel: Int`, `painAreas: List<String>`, `context: String`, `notes: String?`
    - *Индекс:* `index(timestamp)`
13. **`personal_records`**
    - `normalizedName: String` (PK), `exerciseId: String?`, `exerciseName: String`, `weightKg: Double`, `reps: Int`, `estimated1RM: Double`, `date: String`, `sessionId: String?`
14. **`calendar_day_statuses`**
    - `date: String` (PK, `YYYY-MM-DD`), `status: String` (`'rest' | 'planned' | 'completed'`), `updatedAt: Long`
15. **`adaptive_history`**
    - `id: Long` (PK autoGenerate), `actionType: String` (`'dismissed' | 'accepted'`), `signature: String`, `category: String`, `timestamp: Long`, `appliedDiffsCount: Int?`
    - *Индекс:* `unique(actionType, signature)`
16. **`active_workout_draft`** (`id = 1` singleton row)
    - `id: Int` (PK), `programId: String?`, `dayId: String?`, `name: String`, `exercisesJson: String`, `startTimestamp: Long`, `accumulatedPausedMs: Long`, `pausedAtTimestamp: Long?`, `wellbeingConfirmed: Boolean`, `sessionPainArea: String?`, `updatedAt: Long`

### 7.3. Ключевые DAO-методы
- `WorkoutSessionDao`: `@Transaction fun getSessionsWithExercisesAndSets(fromDate: String?): Flow<List<SessionWithDetails>>`, `@Transaction fun saveFullSession(...)`, `getLastCompletedExerciseHistory(exerciseId, normalizedName)`.
- `ProgramDao`: `@Transaction fun replaceAllPrograms(...)`, `getProgramWithDaysAndExercises(programId): Flow<ProgramWithDetails?>`.
- `ExerciseCatalogDao`: FTS/LIKE поиск по имени/подкатегории, фильтрация по `primaryMuscle`, `requiredEquipment`, `location`.
- `PersonalRecordDao`: `upsertRecordIfHigher(record)`, `getAllRecords(): Flow<List<PersonalRecordEntity>>`.
- `AdaptiveHistoryDao`: `isSignatureDismissed(sig)`, `getRecentAccepted()`.

---

## 8. План миграции данных (`LegacyDataImporter`)

При переходе существующих пользователей со старого Capacitor-приложения (Android WebView `localStorage`) на нативное Compose-приложение необходимо гарантировать **нулевую потерю данных**.

### 8.1. Откуда читать legacy-данные на Android
Capacitor WebView хранит `localStorage` в LevelDB-файлах внутри внутренней директории приложения:
`/data/data/com.formcore.app/app_webview/Default/Local Storage/leveldb/` (либо через одноразовый JS-bridge в WebView при первом запуске нативного апдейта — рекомендуемый безопасный способ: скрытый `WebView` с тем же origin `http://localhost` / `capacitor://localhost` считывает `localStorage` ключи через `@JavascriptInterface`, не требуя парсинга бинарного LevelDB, **либо** импорт версионированного JSON-бэкапа).

### 8.2. Архитектура `LegacyDataImporter`

1. **Чтение и проверка версии / конверта:**
   - Считывается ключ `form_schema_version_v1` (допустимы `v0..v11`; неизвестные будущие версии `> 11` блокируются с информативным сообщением).
   - Для каждого из 19 ключей `STORAGE_KEYS` проверяется формат: если это `StorageEnvelope`, выполняется валидация `checksum` тем же алгоритмом (`v1:<len>:<fnv1a>:<djb2>`).
   - Если какой-либо ключ повреждён или в WebView существовал `form_pending_rollback_v1` — импорт не затирает исходные данные, а открывает нативный аналог `RecoveryBlockingScreen`.
2. **Нормализация legacy-записей (порт правил `migrations.ts`):**
   - `rearDelts` → `rear_delts`, `lowerBack` → `lowerback`.
   - `bodyweight_only` упражнения принудительно получают `weightKg = 0.0` (или игнорируется ошибочный `weightKg`).
   - Внешние упражнения с `weightKg == 0` или отсутствующим весом получают `weightKg = null` («Подберите вес»).
   - Обязательные поля с битыми/null значениями дополняются безопасными дефолтами (`durationMinutes >= 0`, валидные даты `YYYY-MM-DD`).
3. **Сохранение ID и связей:**
   - Все оригинальные строковые `program.id`, `day.id`, `session.id`, `exercise.id`, `exercise.exerciseId`, `sport.id`, `wellbeing.id` переносятся **без перегенерации**, чтобы сохранить ссылки между `WorkoutSession`, `WorkoutProgram` и `PersonalRecord`.
4. **Дедупликация:**
   - При повторном импорте/повторной попытке используется `OnConflictStrategy.IGNORE` / `REPLACE` по детерминированным PK (`id`), а для `personal_records` побеждает запись с большим `estimated1RM` (или более новой датой при равенстве).
   - Для `adaptive_history` уникальность гарантирована индексом `(actionType, signature)`.
5. **Транзакционность и откат при ошибке:**
   - Весь импорт выполняется внутри единого блока `database.withTransaction { ... }`.
   - Любое исключение (constraint failure, parsing exception) автоматически откатывает всю SQLite-транзакцию без частичной записи.
6. **Сохранение исходного `localStorage`:**
   - **Инвариант безопасности:** нативный импортер работает в режиме **Read-Only** по отношению к WebView `localStorage`. Удалять ключи WebView строго запрещено до подтверждённого прохождения пост-импортной проверки (а лучше оставить как архивный fallback на N версий).
7. **Post-Import Verification (проверка целостности):**
   - Сверка количества записей до и после: `importedPrograms == sourcePrograms`, `importedSessions == sourceSessions`, `importedSportSessions == sourceSports`, `importedCustomExercises == sourceCustomExercises`.
   - Проверка `activeProgramId` (существует ли в `workout_programs`), суммарного тоннажа по сессиям, наличия хотя бы 11 элементов инвентаря.
   - Только после успешной верификации в DataStore записывается `legacyMigrationStatus = COMPLETED`.

---

## 9. План переноса интерфейса, навигации, дизайн-системы и анимаций

### 9.1. Карта экранов и модалок (полная перепись компонентов)

#### Корневые вкладки (`BottomNavigation`)
1. **Обзор (`OverviewTab`)** → `OverviewScreen`: шапка с заголовком и быстрыми кнопками («Логировать спорт», «Начать тренировку», «Календарь/Расписание»), `AdaptiveLoadBanner`, карточки метрик (стрик, тренировки недели, фокус дня), `AnnualHeatmapCalendar` (12-мес тепловая карта).
2. **Тренировки (`WorkoutsTab`)** → `WorkoutsScreen`: подвкладки `Программы` / `Библиотека` / `Аналитика`, карточка активной программы и выбора тренировочного дня, кнопка «Старт», список готовых направлений (`directionsCatalog`), кнопки «Создать программу» / «Генератор», встроенные `ExerciseLibraryView` (поиск, фильтры, CRUD кастомных упражнений) и `WorkoutAnalyticsView`.
3. **Анатомия (`AnatomyTab`)** → `AnatomyScreen`: выбор периода (`Сессия`, `7 дней`, `30 дней`), кнопка «Сброс», двусторонний атлас (спереди + сзади) с оверлеем нагрузки, блок симметрии и топ-2 загруженных мышц, боковая/нижняя шторка списка всех 27 мышц с поиском. *(Dev-кнопка «Отладка» вырезается в release-сборке).*
4. **Профиль (`ProfileTab`)** → `ProfileScreen`: карточка пользователя и антропометрии (кнопка редактирования), быстрый доступ к «Мои параметры», «Мой инвентарь», «Личные рекорды (PR)», кнопка «Настройки».

#### Модальные окна и Bottom Sheets (14 шт.)
1. `ActiveWorkoutModal` (полноэкранный модальный режим с оверлеем поверх BottomNav) — включает внутренние диалоги: *Выход/Свернуть с сохранением черновика*, *Быстрый ввод веса/повторов*, *Visualise мышц упражнения*, *Подбор/добавление упражнения из каталога*, *Подтверждение самочувствия/боли Safety Guard*, *Итог перед завершением*.
2. `WorkoutCompletionScreen` (полноэкранный итог) — статистика сессии, новые PR, выбор самочувствия `1..5` или «Пропустить».
3. `ProgramGeneratorModal` — параметры генерации (цель, уровень, дни, длительность, инвентарь, фокус, сплит), загрузка, предпросмотр сгенерированной программы и сохранение.
4. `ProgramEditorModal` — редактирование названия/описания, дней, дублирование дня, добавление/удаление/перемещение упражнений, настройка сетов/повторов/веса/отдыха.
5. `WeeklyScheduleModal` — назначение тренировок или дней отдыха по дням недели.
6. `DayDetailsModal` — детали выбранной в календаре даты (силовые сессии, спорт-сессии, статус дня, пометка «Отдых»).
7. `SportSessionModal` — выбор вида спорта (6 шт.), длительности, RPE 1–10, предпросмотр AU нагрузки и мышц.
8. `ExerciseProgressModal` — график прогресса веса и Epley 1RM + история по сессиям.
9. `EquipmentModal` — 4 быстрых пресета + 11 карточек инвентаря с настройкой min/max/step для разборных гантелей и max для штанги.
10. `UserParametersModal` — анкета параметров, доступные дни недели, предпочитаемые мышцы, пресеты ограничений здоровья и чёрный список упражнений.
11. `SettingsModal` — поиск по настройкам, секции Внешний вид, Тренировки, Уведомления, Диагностика и Полный сброс с подтверждением (`ConfirmModal`).
12. `ProfileEditDialog` (встроен в `ProfileTab.tsx`) — редактирование имени, возраста, пола, роста, веса.
13. `AnatomyMuscleSheet` + `AnatomyResetConfirmDialog` (встроен в `AnatomyTab.tsx`) — карточка мышцы с рекомендацией и детализацией + диалог подтверждения сброса.
14. `RecoveryBlockingScreen` — блокирующий экран восстановления/аварийного дампа при повреждении хранилища.

### 9.2. Граф навигации (Navigation Compose)
- **BottomBar Tabs:** `Route.Overview`, `Route.Workouts`, `Route.Anatomy`, `Route.Profile`.
- **Full-Screen Destinations (без BottomBar):** `Route.ActiveWorkout(dayId?, quickMode?)`, `Route.WorkoutCompletion(sessionId)`, `Route.ProgramEditor(programId?)`, `Route.ExerciseLibrary(selectionMode)`, `Route.RecoveryBlocking`.
- **ModalBottomSheets / Dialogs:** `ProgramGeneratorSheet`, `SportSessionSheet`, `DayDetailsSheet`, `WeeklyScheduleSheet`, `EquipmentSheet`, `UserParametersSheet`, `SettingsSheet`, `ExerciseProgressSheet`, `MuscleDetailSheet`, `ConfirmDialog`.

### 9.3. Токены FORM Core Design System (`src/styles/designSystem.ts`, `src/index.css`)
Точный перенос в `FormTheme.kt` (`FormColors`, `FormShapes`, `FormTypography`):
- `BgPrimary = Color(0xFF080D0E)` (`--bg-primary`)
- `BgSecondary = Color(0xFF0D1316)` (`--bg-secondary`)
- `CardSurface = Color(0xFF11181B)` (`--card-surface`)
- `CardElevated = Color(0xFF161F23)` (`--card-elevated`)
- `BorderDefault = Color(0xFF1E282B)` (`--border-default`)
- `TextPrimary = Color(0xFFE8E9E7)` (`--text-primary`)
- `TextSecondary = Color(0xFFB6BFC1)` (`--text-secondary`)
- `TextMuted = Color(0xFF869194)` (`--text-muted`)
- `AccentMint = Color(0xFF58C995)` (`--accent-mint`)
- `AccentMintSoft = Color(0xFF68D7A4)` (`--accent-mint-soft`)
- `AccentDanger = Color(0xFFE04848)` / `Color(0xFFE05353)`
- **Скругления:** диалоги/крупные карточки `24.dp`–`32.dp`, элементы списка/инпуты `12.dp`–`16.dp`, чипы `RoundedCornerShape(50)`.
- **Шрифт:** `Plus Jakarta Sans` (Regular 400, Medium 500, SemiBold 600, Bold 700, ExtraBold 800, Black 900) + `fontFeatureSettings = "tnum"` (`tabular-nums`) на всех цифрах, таймерах и весах.

### 9.4. Перенос анимаций (`src/utils/animations.ts`, `AnimationContext`)
- `IOS_EASE` `[0.22, 1, 0.36, 1]` → `CubicBezierEasing(0.22f, 1f, 0.36f, 1f)` (200–280 ms).
- `IOS_SPRING_PILL` (stiffness 420, damping 32) → `spring(dampingRatio = 0.78f, stiffness = 420f)` для индикатора вкладок и `MotionSwitch`.
- `IOS_SPRING_SNAPPY` (stiffness 460, damping 30) → для поп-анимации галочек подходов и кнопок (`scale(0.96f)` на нажатии).
- `AnimatedNumber` → `animateIntAsState` / `animateFloatAsState`.
- `MotionBar` → `animateFloatAsState` с `graphicsLayer { scaleX = ... }`.
- **Reduced Motion:** учитывать системный `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` **плюс** пользовательский тумблер `reducedMotion` из DataStore, при активном флаге переключать анимации в `snap()`.

---

## 10. План тестирования

### 10.1. Миграция существующих автотестов в Android/JVM
1. **`src/training-core/__tests__/suite.ts` (98 тест-кейсов)** → `TrainingCoreSuiteTest.kt` (JUnit 5). Полное покрытие `coreMath`, `muscles`, `catalog`, `startingWeight`, `safetyGuard`, `calendar`.
2. **`src/training-core/tests/adaptiveLoad.test.ts` (12 сценариев)** → `AdaptiveLoadEngineTest.kt` (JUnit 5). Покрытие оценок `1..5`, `'skipped'`, расчёта AU, 4 категорий баннеров, запрета авто-увеличения веса, подавления по сигнатуре.
3. **`src/training-core/workoutDuration.test.ts` (7 сценариев)** → `WorkoutDurationCalculatorTest.kt` (JUnit 5). Паузы 3+ циклов, завершение на паузе, скачки системного времени, форматирование.
4. **Gateway Architecture Guard (`integrationChecks.ts`)** → ArchUnit или Kotlin-тест статического анализа, гарантирующий, что UI/ViewModel не вызывают `SafetyGuardEngine` / `StartingWeightResolver` в обход `SafetyGateway`.

### 10.2. Новые нативные тесты
- **Room Database & DAO тесты (`androidTest` на In-Memory Room):**
  - Вставка/чтение полных графов `Program -> Day -> Exercise` и `Session -> Exercise -> Set`.
  - Каскадное удаление (`ON DELETE CASCADE`).
  - Индексы и быстродействие запросов истории за 365 дней.
  - Тесты будущих Room-миграций (`MigrationTestHelper`).
- **Тесты `LegacyDataImporter`:**
  - Успешный импорт валидного JSON v11 с сохранением всех ID и связей.
  - Импорт старых схем (v0–v10) с проверкой нормализации `rearDelts → rear_delts`, `weightKg = null`, дат.
  - Повторный идемпотентный импорт без дублей.
  - Атомарный откат при битом JSON (искусственное прерывание в середине транзакции).
  - Контроль целостности (`Post-Import Verification`) и перевод на `RecoveryBlockingScreen` при несовпадении.
- **Compose UI тесты (`createComposeRule`):**
  - Навигация по 4 вкладкам, проверка блокировки при `RecoveryState`.
  - Полный проход активной тренировки: старт → отметка сета → изменение веса/повторов → пауза → завершение → выбор оценки самочувствия → отображение в календаре.
  - Safety Guard подтверждение боли на активной тренировке.
- **Проверка на реальных Android-устройствах / конфигурациях:**
  - **Min/Target SDK:** minSdk 26 (Android 8.0), targetSdk 35 (Android 15).
  - **Экран и вырезы:** экраны от `320dp` до планшетов, edge-to-edge, клавиатура (`imePadding()`), вырез камеры (`displayCutout`).
  - **Жизненный цикл:** поворот экрана, убийство процесса системой во время активной тренировки (проверка восстановления черновика и таймера), тёмная системная тема, отключённые системные анимации, запрет разрешений на уведомления (Android 13+ `POST_NOTIFICATIONS`).

---

## 11. Риски и технический долг

Выявлено в ходе аудита текущего репозитория и должно быть учтено при переносе:

1. **Противоречие коэффициентов вторичных мышц:** `src/training-core/config.ts` декларирует `secondaryWeight = 0.5`, однако `src/services/storage.ts` в `getMuscleStats` / `getDetailedMuscleDiagnostics` фактически применяет **`0.45`** для силовых упражнений и **`0.5`** для спорта. Нужно утвердить единую константу.
2. **Несогласованность сопоставления Личных Рекордов (PR):** `getPersonalRecord()` и `getExerciseDetailedHistory()` допускают совпадение по подстроке (`length >= 6`), тогда как `getAllPersonalRecords()` и `recalculatePersonalRecordsForAllSessions()` группируют строго по точному нормализованному имени. При переходе на Room нужен единый ключ (`exerciseId` + точное нормализованное имя).
3. **Разрыв статуса спорта и календаря:** `saveSportSession()` в `storage.ts` помечает день в `CALENDAR_STATUS` как `'completed'`, а `deriveRealActivityMap()` в `calendar.ts` (и использующий её `AnnualHeatmapCalendar.tsx`) строит статус `'completed'` **только** по `workoutSessions`, из-за чего дни со спортом без силовой могут не подсвечиваться как завершённые.
4. **Тройное дублирование каталогов упражнений:** в проекте одновременно лежат `EXERCISE_CATALOG` (`src/types/workout.ts`, 60 шт.), `COMPREHENSIVE_EXERCISE_CATALOG` (`src/data/exerciseCatalog.ts`, 56 шт.) и `COMPREHENSIVE_FULL_CATALOG` (`src/data/exercisesPart1..7.ts`, 181 шт.). В Android источником истины должен остаться единый каталог (на базе 181+ упражнений).
5. **Мёртвый / дублирующийся и dev-код в production-ветке:**
   - Не смонтированные в текущем UI компоненты: `EditSessionModal.tsx`, `MonthCalendar.tsx`, `ActiveExerciseCard.tsx` (заменён инлайн-рендером внутри `ActiveWorkoutModal.tsx`).
   - Дублирующиеся обёртки: `components/FormSelect.tsx` и `components/common/FormSelect.tsx`; `components/ElasticScroll.tsx`, `components/common/ElasticScrollContainer.tsx` и `utils/useElasticScroll.ts`.
   - `App.tsx` подключает `RegionProbePage` (`?probe=regions`), а `AnatomyTab.tsx` содержит кнопку `🐞 Отладка`, `runChainTest`, `BENCHMARK_ASSIGNMENTS`, удаляет `form_anatomy_custom_mapping` при запуске, и имеет устаревший комментарий про атлас `1408x768` при реальном размере JSON/PNG **`1266x1243`**.
   - **Скрытая захардкоженная симметрия мышц:** в `AnatomyTab.tsx:1398–1407` лево/право всегда считаются как `49.2%` и `50.8%` от общего тоннажа (заглушка, а не реальный расчёт левой/правой стороны).
   - **Неуправляемая зависимость:** `WorkoutCompletionScreen.tsx:2` импортирует `framer-motion` напрямую, хотя пакет не прописан в `package.json` (работает только за счёт транзитивного пакета внутри `node_modules`).
   - `exportBackupJson` / `importBackupJson` всё ещё присутствуют в `storage.ts`, хотя пользовательский экспорт/импорт удалён из `SettingsModal.tsx` (экстренный дамп остался лишь в `RecoveryBlockingScreen.tsx`).
6. **Настройки-пустышки:** поля `AppSettings.theme` (`light`/`system`), `accentColor`, `textSize`, `weightUnit: 'lbs'` и `notificationsEnabled` UI даёт выбрать, но в ряде экранов тема, lbs-конвертация и реальное планирование системных уведомлений не реализованы полностью.
7. **Серверная зависимость Gemini API:** `POST /api/generate-program` требует `GEMINI_API_KEY` на бэкенде. В нативном Android-клиенте нельзя вшивать API-ключ в APK; ИИ-генерация возможна только при наличии развёрнутого backend proxy, иначе работает локальный `LocalProgramGenerator`.
8. **Производительность растрового атласа:** перерисовка `1266x1243` PNG маски через попиксельный цикл на CPU при каждом тапе или смене периода способна вызывать просадку кадров или `OutOfMemoryError` на слабых Android-устройствах — требуется кэширование раскрашенных регионов (либо преднарезанные векторные `Path` / `ImageBitmap` кэш в `Dispatchers.Default`).

---

## 12. Пошаговый план реализации (Этапы 0–8)

### Этап 0. Утверждение решений и подготовка инфраструктуры
- **Задачи:** зафиксировать ответы по спорным продуктовым вопросам (см. технический долг выше), инициализировать многомодульный Android-проект (AGP 8.7+, Kotlin 2.1, Gradle Version Catalog `libs.versions.toml`), настроить `FormTheme` и шрифты `Plus Jakarta Sans`.
- **Зависимости:** нет.
- **Результат:** собираемый пустой каркас с единым `FormTheme`, CI/локальными проверками (`./gradlew testDebugUnitTest lint`).
- **Критерий приёмки (DoD):** пустой `MainActivity` стартует edge-to-edge с фоном `#080D0E`, подключены Compose Preview и JUnit 5.
- **Потенциальные ошибки:** конфликты версий Kotlin/KSP/Compose Compiler.

### Этап 1. Модуль моделей и чистого доменного ядра (`:core:model`, `:core:domain`)
- **Задачи:** портировать все типы из `workout.ts` и `exerciseTypes.ts`; перенести `coreMath`, `muscles`, `catalog`, `dateUtils`, `workoutDuration`, `calendar`, `startingWeight`, `safetyGuard`, `adaptiveLoad`, `LocalProgramGenerator`.
- **Зависимости:** Этап 0.
- **Результат:** чистое Kotlin-ядро, не зависящее от Android Framework.
- **DoD:** портированы и на 100% проходят все **117+ автотестов** (98 из `suite.ts` + 12 из `adaptiveLoad.test.ts` + 7 из `workoutDuration.test.ts`).
- **Потенциальные ошибки:** расхождения банковского/математического округления `Math.round` между JS (положительные дробные `.5` вверх) и `kotlin.math.roundToInt`.

### Этап 2. База данных Room, DataStore и Репозитории (`:core:database`, `:core:datastore`, `:core:data`)
- **Задачи:** реализовать 16 Entities, `Converters`, DAOs, предзаполнение каталога на 181+ упражнений (JSON/asset pre-populate при `onCreate`), DataStore настроек, `SafetyGatewayImpl` и все репозитории с `Flow`.
- **Зависимости:** Этап 1.
- **Результат:** полнофункциональный локальный слой данных с транзакциями.
- **DoD:** проходят In-Memory Room тесты, DAO-тесты и Gateway Architecture Guard тест.
- **Потенциальные ошибки:** N+1 запросы при выборке сессий (решается `@Transaction @Relation`), блокировка главного потока при первичной загрузке каталога.

### Этап 3. `LegacyDataImporter` и Экран аварийного восстановления
- **Задачи:** реализовать мост чтения legacy `localStorage` (через одноразовый hidden WebView или JSON-адаптер), валидацию чексумм, нормализацию v0–v11, транзакционный импорт, пост-проверку и Compose `RecoveryBlockingScreen`.
- **Зависимости:** Этап 2.
- **Результат:** безопасный апгрейд поверх существующего Capacitor-приложения без потери данных.
- **DoD:** проходят unit/instrumentation тесты на валидных дампах v11, legacy v0–v10, битых файлах, откат транзакции, повторный запуск.
- **Потенциальные ошибки:** смена Origin в WebView при смене Capacitor → Native (необходимо проверить способ доступа к файлам `app_webview` или добавить bridge-экспортер в финальный web-релиз перед нативным обновлением).

### Этап 4. Обзорный экран, Календарь, Adaptive Load и Профиль/Настройки
- **Задачи:** `BottomNavigation`, `OverviewScreen`, Canvas 12-месячный `AnnualHeatmapCalendar`, `DayDetailsSheet`, `AdaptiveLoadBanner`, `ProfileScreen`, `UserParametersScreen`, `EquipmentScreen`, `SettingsScreen` + `WorkManager` для уведомлений.
- **Зависимости:** Этапы 2, 3.
- **Результат:** полностью рабочие вкладки Обзор и Профиль со всеми модальными настройками и адаптивными баннерами.
- **DoD:** Compose UI тесты экранов Профиля и Обзора пройдены; баннер корректно принимает/отклоняет рекомендации.
- **Потенциальные ошибки:** тормоза при скролле `AnnualHeatmapCalendar` (рисовать через нативный Compose `Canvas`), разрешение `POST_NOTIFICATIONS` на Android 13+.

### Этап 5. Программы, Библиотека упражнений, Спорт и Аналитика
- **Задачи:** `WorkoutsScreen`, `ProgramEditorScreen`, `WeeklyScheduleSheet`, `ProgramGeneratorSheet` (локальный + опциональный сетевой вызов прокси), `ExerciseLibraryScreen` (с кастомными упражнениями), `ExerciseProgressSheet`, `AnalyticsScreen`, `SportSessionSheet`.
- **Зависимости:** Этап 2.
- **Результат:** полноценное управление программами, каталогом, спортивными активностями и аналитикой.
- **DoD:** создание/редактирование/активация программ, CRUD кастомных упражнений, логирование бокса/бега с обновлением AU нагрузки.
- **Потенциальные ошибки:** некорректное обновление `targetWeight` или порядка `exerciseOrder` при drag/перемещении в `LazyColumn`.

### Этап 6. Активная тренировка и экран завершения
- **Задачи:** `ActiveWorkoutScreen`, круговой индикатор веса, +/- регуляторы, вертикальные чекбоксы подходов, интеграция `SafetyGuard` (вето, свежесть самочувствия, подтверждение скачка веса), автосохранение черновика в Room при каждом действии, таймер тренировки + таймер отдыха (`ToneGenerator`/`SoundPool` + `VibrationEffect` + опциональный ForegroundService), `WorkoutCompletionScreen` с оценкой `1..5` и PR-бейджами.
- **Зависимости:** Этапы 2, 5.
- **Результат:** ключевой тренировочный цикл работает нативно без лагов и не сбрасывается при сворачивании/убийстве приложения.
- **DoD:** E2E Compose UI тест полного прохода тренировки с паузами, восстановлением черновика и проверкой пересчитанных PR/статистики.
- **Потенциальные ошибки:** задержки звука/вибрации в Doze mode; смещение клавиатуры IME поверх полей ввода.

### Этап 7. Интерактивный анатомический атлас (`AnatomyScreen`)
- **Задачи:** загрузка `form_core_atlas_mask.png` и `form_core_atlas_mapping.json`, вынесение композитинга/раскраски цветов в корутину (`Dispatchers.Default`) с кэшем `ImageBitmap`, точный pixel hit-test по R+G ID в `pointerInput`, выноска callout, bottom sheet детализации мышцы и drawer всех 27 мышц. *(Опционально: рассмотреть конвертацию растровых регионов в SVG/VectorDrawable Path).*
- **Зависимости:** Этап 2.
- **Результат:** плавный (60/120 FPS) интерактивный атлас без OOM.
- **DoD:** тапы по передней и задней проекции точно открывают нужную мышцу на разных плотностях экрана (`mdpi..xxxhdpi`).
- **Потенциальные ошибки:** несоответствие координат касания при `ContentScale.Fit` (требуется точная матрица обратного преобразования координат в 1266×1243).

### Этап 8. Стабилизация, регрессионное тестирование и подготовка к релизу
- **Задачи:** полный прогон всех JUnit/Room/UI тестов, профилирование памяти/рендера (`Macrobenchmark` / Android Studio Profiler), проверка `BackupAgent` / `allowBackup` (исключение дублирующих конфликтов с `LegacyDataImporter`), проверка всех языков/форматов чисел (запятая vs точка на русской клавиатуре при вводе веса), R8/ProGuard правила для `@Serializable`/Room.
- **Зависимости:** Этапы 3–7.
- **Результат:** Release-ready Android-сборка (AAB/APK), сопоставимая по всем возможностям с веб-версией и превосходящая её по скорости и стабильности.
- **DoD:** 0 критических/высоких багов, прохождение чек-листа устройств Android 8–15, верифицированная миграция тестового профиля со старого APK.
- **Потенциальные ошибки:** обфускация R8 без `@Keep` на JSON-DTO для `LegacyDataImporter` и сетевого API.
