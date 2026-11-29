# FORM Core — Stage 3: Analytics + History Report

## 1. Статус этапа
Реализован модуль `:feature:statistics`, доменный движок `StatisticsEngine`, реактивный репозиторий `StatisticsRepository`, графики и экраны **Аналитики** и **Истории** на Kotlin + Jetpack Compose с интеграцией в навигацию приложения.

> **Важно по проверке сборки:** в текущем контейнере отсутствуют JDK (`java`/`javac`) и Android SDK, поэтому локальный запуск `./gradlew` невозможен. Выполнена полная статическая проверка модулей, Hilt-связей, DAO-контрактов, моделей, импортов и тестов; фактическая компиляция и прогон unit-тестов должны быть выполнены в GitHub Actions (`.github/workflows/android-native.yml`).

---

## 2. Созданные и изменённые файлы

### Новые файлы
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/StatisticsEngine.kt` — расчёт силовой статистики, мультиспорт-нагрузки, сравнений периодов (`7 дн.`, `30 дн.`, `90 дн.`, `Всё время`, неделя к прошлой неделе, месяц к прошлому месяцу), 8-недельной и 6-месячной динамики, прогрессии по упражнениям (рабочий вес, оценка 1ПМ по Эпли, повторения, объём), личных рекордов (PR), агрегации мышечных категорий и фильтрации/сортировки истории.
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/StatisticsRepository.kt` — `StatisticsRepository` и `DefaultStatisticsRepository` на базе Room `Flow` (`WorkoutSessionDao`, `SportSessionDao`, `UserProfileDao`, `ExerciseCatalogDao`, `WorkoutProgramDao`, `ProfileDetailsDao`) с удалением завершённых тренировок и применением/отклонением адаптивных рекомендаций через `AdaptiveLoadEngine`.
- `android-native/feature/statistics/build.gradle.kts` — Gradle-конфигурация feature-модуля `:feature:statistics`.
- `android-native/feature/statistics/consumer-rules.pro` — правила ProGuard/R8 для модуля.
- `android-native/feature/statistics/src/main/kotlin/com/formcore/feature/statistics/StatisticsUiState.kt` — UI-состояние экранов аналитики, прогрессии, истории и модальных карточек.
- `android-native/feature/statistics/src/main/kotlin/com/formcore/feature/statistics/StatisticsViewModel.kt` — `@HiltViewModel` с реактивным объединением Room-потоков и настроек анимаций, детерминируемыми `nowProvider` / `nowMsProvider`, управлением фильтрами, прогрессией упражнений, удалением и адаптивными действиями.
- `android-native/feature/statistics/src/main/kotlin/com/formcore/feature/statistics/StatisticsCharts.kt` — нативные Compose-графики в стиле FORM Core (`WeeklyFrequencyBarChart`, `MonthlyVolumeBarChart`, `WellbeingMiniBarChart`, интерактивный `ExerciseProgressionLineChart` на `Canvas` с кубическими кривыми Безье и касанием для выбора точки).
- `android-native/feature/statistics/src/main/kotlin/com/formcore/feature/statistics/StatisticsScreen.kt` — экран `StatisticsScreen` с вкладками **«Аналитика»** и **«История»**, bottom sheet выбора упражнения, детальными карточками силовой и спортивной сессий, и диалогом подтверждения удаления.
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/StatisticsEngineTest.kt` — unit-тесты доменной логики.
- `android-native/feature/statistics/src/test/kotlin/com/formcore/feature/statistics/StatisticsViewModelTest.kt` — unit-тесты ViewModel.

### Изменённые файлы
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/di/DataModule.kt` — добавлен `@Binds` для `StatisticsRepository -> DefaultStatisticsRepository`.
- `android-native/settings.gradle.kts` — подключён модуль `:feature:statistics`.
- `android-native/app/build.gradle.kts` — добавлена зависимость `implementation(project(":feature:statistics"))`.
- `android-native/app/src/main/kotlin/com/formcore/app/navigation/FormDestinations.kt` — добавлен маршрут `StatisticsRoute` и 5-я вкладка навигации **«Статистика»** (иконка `Icons.Rounded.ShowChart`; вкладке «Анатомия» назначена `Icons.Rounded.AccessibilityNew`).
- `android-native/app/src/main/kotlin/com/formcore/app/ui/FormAppRoot.kt` — подключён `composable<StatisticsRoute> { StatisticsScreen() }` в `NavHost`.
- `android-native/core/designsystem/src/main/kotlin/com/formcore/core/designsystem/FormComponents.kt` — адаптированы отступы и кегль подписей в `FormBottomNavigationBar` при `tabs.size >= 5`, чтобы 5 вкладок помещались без обрезки текста.

Веб-приложение в `src/` не изменялось.

---

## 3. Реализованная функциональность

### Analytics (`Аналитика`)
- **Периоды:** `7 дней`, `30 дней`, `90 дней`, `Всё время`.
- **Ключевые силовые показатели:** количество завершённых тренировок, выполненных подходов, повторений, общий силовой тоннаж (`кг`/`т`), суммарная и средняя длительность, частота (`тр./нед`), заработанные PR.
- **Сравнение периодов:** сопоставление текущего окна (`7d`/`30d`/`90d`) с предыдущим аналогичным окном, а также карточки «Эта неделя vs прошлая» и «Этот месяц vs прошлый».
- **Разделение силовой и спортивной нагрузки:** мультиспорт (`SportSession`) рассчитывается в условных единицах (`у.е.`) и активных минутах с разбивкой по видам спорта и **никогда не суммируется** с силовым тоннажем (`kg`).
- **Чистота данных:** сессии со статусом `IN_PROGRESS` и `SKIPPED` (а также незавершённые спортивные сессии и `SportType.REST`) полностью исключаются из метрик, графиков, PR и истории.
- **Вес тела + отягощение:** расчёт объёма опирается на `CoreMath.calculateSetLoad`, `MuscleLoadEngine.resolveSessionBodyWeightKg` и `UnifiedExerciseCatalog.isBodyweightOnlyExercise`.
- **Динамика:** столбчатый график за 8 недель (частота и тоннаж с выбором недели), столбчатый график за 6 месяцев и интерактивный линейный график прогресса по выбранному упражнению (рабочий вес, оценка 1ПМ Эпли, повторения, объём; автоскрытие весовых метрик для чисто bodyweight-упражнений) с детализацией подходов выбранной сессии.
- **Личные рекорды (PR):** сводный список PR с расчётным 1ПМ, датой и переходом на график прогрессии упражнения.
- **Статистика по мышцам:** переиспользование `MuscleLoadEngine.calculateMuscleStats` с распределением по 6 крупным мышечным категориям, статусом восстановления и раскрываемой детализацией отдельных мышц.
- **Адаптивная нагрузка:** переиспользование `AdaptiveLoadEngine.analyzeAdaptiveLoad`, отображение среднего самочувствия, мини-графика оценок после тренировок, истории решений и активной рекомендации с кнопками «Принять» / «Отклонить».

### History (`История`)
- Объединённая лента завершённых силовых (`WorkoutSession`) и спортивных (`SportSession`) тренировок из Room.
- Поиск по названию тренировки, программе, упражнениям и заметкам спорта.
- Фильтрация по периоду (`7 дней`/`30 дней`/`90 дней`/`Всё время`), типу активности (`Все`/`Силовые`/`Спорт`), конкретному виду спорта (`SportType`) и сортировке (`Сначала новые`, `Сначала старые`, `По объёму`, `По длительности`).
- Карточки сессий с датой, длительностью, объёмом/подходами/повторениями (или нагрузкой `у.е.` и интенсивностью для спорта), бейджами PR, самочувствия и RPE.
- Детальный `ModalBottomSheet` силовой тренировки (вес тела, RPE, самочувствие, PR, заметки и полный разбор упражнений/подходов с весами, повторениями, RIR и переходом к графику прогресса) и детальный `ModalBottomSheet` спортивной сессии.
- Удаление записей через диалог подтверждения (с защитой от удаления `IN_PROGRESS` черновиков на уровне репозитория) и информативные empty states с быстрым сбросом фильтров.

---

## 4. Unit-тесты
- `StatisticsEngineTest`:
  - пустая история без падений и нулевые агрегаты;
  - исключение `IN_PROGRESS` / `SKIPPED` силовых и `PLANNED` / `REST` спортивных сессий из метрик и ленты истории;
  - расчёт bodyweight-эквивалента + дополнительного отягощения (`bodyWeightKgAtWorkout` + `weightKg`);
  - строгая изоляция спортивной нагрузки (`у.е.`) от силового тоннажа (`кг`);
  - корректность фильтрации по периодам `7d`, `30d`, `90d`, `all` и сравнения периодов;
  - расчёт PR, оценка 1ПМ по Эпли, обработка чисто bodyweight-упражнений и хронологическая прогрессия;
  - фильтрация истории по типу активности, виду спорта, поисковому запросу и сортировка.
- `StatisticsViewModelTest`:
  - реактивная загрузка из fake Room/Repository и переключение периодов;
  - автоматическое переключение метрики прогресса на `REPS` для bodyweight-only упражнений;
  - фильтрация истории, инспекция сессии, подтверждение удаления и синхронное обновление состояния;
  - принятие адаптивной рекомендации и запись в историю решений.

---

## 5. Известные ограничения / обнаруженные дефекты вне Stage 3
- **Предсуществующий дефект в `OverviewViewModel.kt` (строки 83–90):** вызов конструктора `AdaptiveLoadAnalysisInput(...)` передаёт устаревшие имена параметров (`workoutSessions`, `sportSessions`, `wellbeingCheckins`, `history`) вместо фактических (`workouts`, `sports`, `checkins`, `recommendationHistory`). В Stage 3 не затрагивался, чтобы не модифицировать код Stage 0–2 без отдельной задачи; в `StatisticsViewModel.kt` используются точные имена параметров `AdaptiveLoadAnalysisInput`.

---

## 6. Команды для проверки в CI
Из директории `android-native/` (соответствуют `.github/workflows/android-native.yml`):
```bash
./gradlew --version --no-daemon
./gradlew projects --no-daemon --stacktrace
./gradlew test --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```
