# FORM Core Native Android — Stage 6: Edit Completed Sessions + Native Android Notifications

## 1. Обзор и цели этапа
В рамках **Stage 6** выполнена прямая миграция двух критичных модулей старой веб-версии (`src/`) в нативную архитектуру **Kotlin + Jetpack Compose + MVVM + Hilt + Room + DataStore + WorkManager**:
1. **Module A — Редактирование завершённых тренировок (`EditSessionModal.tsx`):** ретроспективное редактирование завершённых силовых сессий (`WorkoutSessionStatus.COMPLETED`) из Истории статистики и из Обзора календарного дня, а также редактирование спортивных активностей (`SportSession`) из Истории статистики.
2. **Module B — Нативные уведомления Android:** полноценный локальный планировщик напоминаний на базе `WorkManager` + `NotificationChannel` с поддержкой системного разрешения `POST_NOTIFICATIONS` (Android 13+, без `SCHEDULE_EXACT_ALARM`).

Исходный код веб-версии (`src/`) не изменялся; сценарии Stage 0–5 и Anatomy сохранены полностью.

---

## 2. Module A — Edit Completed Sessions (`EditSessionModal`)

### Доменная логика (`:core:domain`)
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/EditWorkoutSessionEngine.kt` *(создан)*:
  - Строгое ограничение редактирования: принимаются только сессии со статусом `WorkoutSessionStatus.COMPLETED` (`IN_PROGRESS` и прочие статусы отклоняются доменной проверкой).
  - Полная поддержка полей `EditSessionModal`: название тренировки (`name`), дата (`date`), заметки (`notes`), длительность (`durationMinutes`), самочувствие (`wellbeingRating` 1–5), список упражнений (`ExerciseLog` с добавлением из каталога/своей базы, заменой, изменением порядка и удалением).
  - Редактирование подходов (`ExerciseSet`: вес в единицах отображения с конвертацией `KG`/`LBS`, повторы, отметка выполнения, заметка подхода `note`, добавление/удаление подходов).
  - Автоматический пересчёт `completedSets`, `totalSets`, `totalVolumeKg` (с учётом bodyweight/доп. веса через `CoreMath` / вес профиля) и флагов `isPR` / `WorkoutSession.hasPR`.

### Репозитории (`:core:data`)
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/StatisticsRepository.kt` *(обновлён)*:
  - Добавлены `updateCompletedStrengthSession(...)` (проверка `status == COMPLETED`, пересчёт и обновление Room `WorkoutSessionDao`, синхронизация напоминаний через `ReminderCoordinator`) и `saveSportSession(...)` (создание/обновление спортивной сессии и синхронизация напоминаний).
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/OverviewRepository.kt` *(обновлён)*:
  - Добавлен `updateCompletedStrengthSession(...)` с аналогичной строгой проверкой `WorkoutSessionStatus.COMPLETED` для редактирования прямо из Обзора.

### Общий UI (`:core:designsystem`)
- `android-native/core/designsystem/src/main/kotlin/com/formcore/core/designsystem/EditWorkoutSessionModalSheet.kt` *(создан)*:
  - Нативный Jetpack Compose bottom sheet с паритетом по всем полям веб-версии `EditSessionModal.tsx`, пикером упражнений из каталога, управлением подходами и лайв-сводкой объёма/длительности.
- `android-native/core/designsystem/src/main/kotlin/com/formcore/core/designsystem/SharedSportSessionSheet.kt` *(создан)*:
  - Единый переиспользуемый sheet для добавления и редактирования `SportSession` из Overview и Statistics без дублирования UI-кода.

### Интеграция в `:feature:statistics` и `:feature:overview`
- `android-native/feature/statistics/src/main/kotlin/com/formcore/feature/statistics/StatisticsUiState.kt`, `StatisticsViewModel.kt`, `StatisticsScreen.kt` *(обновлены)*:
  - Добавлены действия редактирования завершённых силовых сессий и спортивных сессий из списка истории с автоматическим обновлением всех метрик, графиков, статистики мышц и PR.
- `android-native/feature/overview/src/main/kotlin/com/formcore/feature/overview/OverviewUiState.kt`, `OverviewViewModel.kt`, `DayDetailsSheet.kt`, `OverviewScreen.kt`, `SportIcons.kt`, `SportSessionSheet.kt` *(обновлены)*:
  - Кнопка редактирования на карточках завершённых силовых тренировок внутри `DayDetailsSheet`, делегирование `SportSessionSheet` на общий `SharedSportSessionSheetContent`.

---

## 3. Module B — Native Android Notifications

### Доменный калькулятор расписания (`:core:domain`)
- `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ReminderScheduleCalculator.kt` *(создан)*:
  - Чистая логика расчёта следующего напоминания (`computeNextReminder`) и проверки актуальности уведомления на дату (`evaluateDueReminderForDate`).
  - Учитываются исключительно существующие настройки `AppSettings`: `notificationsEnabled`, `workoutReminders`, `scheduledActivityReminders`, `reminderTime` (`"HH:mm"`).
  - Не создаются лишние/незапрошенные типы уведомлений; игнорируются дни, где запланированная тренировка/активность уже завершена или отменена (`IN_PROGRESS`/`SKIPPED`/`SportType.REST`).

### Координатор и мост к Room/DataStore (`:core:data`)
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/ReminderCoordinator.kt` *(обновлён)*:
  - Интерфейс `ReminderCoordinator` (`syncScheduledReminders`, `cancelAllReminders`), `NoOpReminderCoordinator` для unit-тестов и `ReminderScheduleInputProvider` / `DefaultReminderScheduleInputProvider` (чтение DataStore-настроек и снимков расписания/сессий без раскрытия Room DAO в `:app`).
- `android-native/core/data/src/main/kotlin/com/formcore/core/data/ProfileRepository.kt`, `WorkoutsRepository.kt`, `OverviewRepository.kt`, `StatisticsRepository.kt`, `di/DataModule.kt` *(обновлены)*:
  - Вызов `reminderCoordinator.syncScheduledReminders()` / `cancelAllReminders()` при изменении настроек уведомлений, завершении/редактировании тренировок, сохранении расписания и полном сбросе данных.

### Android WorkManager, каналы и манифест (`:app`)
- `android-native/gradle/libs.versions.toml` и `android-native/app/build.gradle.kts` *(обновлены)* — подключён `androidx-work-runtime-ktx` (`2.10.0`).
- `android-native/app/src/main/AndroidManifest.xml` *(обновлён)* — добавлено только `<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />` (без `SCHEDULE_EXACT_ALARM`).
- `android-native/app/src/main/res/drawable/ic_form_notification.xml` *(создан)* — монохромная 24dp векторная иконка для `NotificationCompat`.
- `android-native/app/src/main/kotlin/com/formcore/app/notifications/FormNotificationChannels.kt` *(создан)* — создание 2 каналов (`Силовые тренировки`, `Спорт и расписание`).
- `android-native/app/src/main/kotlin/com/formcore/app/notifications/WorkManagerReminderCoordinator.kt` *(создан)* — `@Singleton`-реализация `ReminderCoordinator` с `ExistingWorkPolicy.REPLACE`.
- `android-native/app/src/main/kotlin/com/formcore/app/notifications/WorkoutReminderWorker.kt` *(создан)* — `CoroutineWorker` (Hilt `@EntryPoint`), проверяет системное состояние уведомлений + `POST_NOTIFICATIONS`, отправляет локальное уведомление с переходом в `MainActivity` и перепланирует следующий триггер (включая защиту от повторного срабатывания при досрочном пробуждении WorkManager).
- `android-native/app/src/main/kotlin/com/formcore/app/notifications/NotificationsModule.kt` *(создан)* и `FormApplication.kt` *(обновлён)* — Hilt-биндинг и инициализация каналов + синхронизация напоминаний при старте приложения.

### Настройки уведомлений и разрешение API 33+ (`:feature:profile`)
- `android-native/feature/profile/build.gradle.kts` *(обновлён)* — добавлены `androidx.core.ktx` и `androidx.activity.compose`.
- `android-native/feature/profile/src/main/kotlin/com/formcore/feature/profile/ProfileSheets.kt` *(обновлён)*:
  - В `SettingsSheet` добавлен runtime-запрос `POST_NOTIFICATIONS` на Android 13+, обновление состояния разрешений на `ON_RESUME`, информационная карточка с переходом в `Settings.ACTION_APP_NOTIFICATION_SETTINGS` при отказе, подпереключатели `workoutReminders` / `scheduledActivityReminders`, быстрые пресеты времени (`09:00`, `13:00`, `18:00`, `20:00`) и диалог выбора произвольного времени `"ЧЧ:ММ"`.

---

## 4. Unit-тесты и статус проверки
Добавлены и обновлены unit-тесты:
1. `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/EditWorkoutSessionEngineTest.kt` *(создан)* — проверка запрета редактирования `IN_PROGRESS`, пересчёта тоннажа, PR, добавления/удаления подходов и упражнений.
2. `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/ReminderScheduleCalculatorTest.kt` *(создан)* — вычисление следующего напоминания по расписанию/спорту, отмена при выключенных настройках, пропуск уже выполненных сессий.
3. `android-native/feature/statistics/src/test/kotlin/com/formcore/feature/statistics/StatisticsViewModelTest.kt` *(обновлён)* — тесты сохранения отредактированной силовой и спортивной сессий.
4. `android-native/feature/overview/src/test/kotlin/com/formcore/feature/overview/OverviewViewModelTest.kt` *(обновлён)* — тест редактирования завершённой тренировки из Обзора.
5. `android-native/feature/profile/src/test/kotlin/com/formcore/feature/profile/ProfileViewModelTest.kt` *(обновлён)* — тесты подпереключателей уведомлений и кастомного `reminderTime`.

**Статус проверки:**
- Выполнен статический аудит по всему `android-native/` (проверка сигнатур репозиториев, test fakes, DI-биндингов Hilt, импортов, ресурсов и манифеста). Исходный код веб-версии `src/` не изменялся.
- Локальная компиляция Gradle и запуск unit-тестов (`./gradlew test`, `./gradlew :app:assembleDebug`) **не выполнялись**, так как в контейнере отсутствуют JDK и Android SDK. Для сборки и прогона тестов необходимо выполнить команды локально с Android SDK / JDK 17 или через CI:
```bash
cd android-native
./gradlew test --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```
