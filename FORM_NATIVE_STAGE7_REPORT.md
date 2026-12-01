# FORM Core Native Android — Stage 7: Final Web-to-Native Migration & Parity Completion

## 1. Обзор этапа
**Stage 7** завершает полную миграцию полезного прикладного функционала старой веб-версии (`src/`) в нативное Android-приложение (`android-native/`) поверх архитектуры Stage 0–6 (**Kotlin + Jetpack Compose + MVVM + Hilt + Room + DataStore + Flow**).

Выполнен сравнительный аудит оставшихся сценариев `src/` (включая активный плеер тренировки и пост-тренировочную навигацию) относительно Stage 0–6, в результате которого перенесены:
1. **Звуковой сигнал окончания таймера отдыха + управление звуком (mute/unmute).**
2. **Диалог «Анатомический фокус» во время активной тренировки.**
3. **Редактирование заметок к каждому отдельному подходу (`ExerciseSet.note`) в активном плеере.**
4. **Прямой переход «К истории тренировок» из экрана завершения тренировки (`WorkoutCompletionDialog` -> `StatisticsScreen` на вкладке `HISTORY`).**

Исходный код веб-версии (`src/`) остался без изменений.

---

## 2. Реализованная функциональность

### 2.1 Звуковой сигнал таймера отдыха (`RestTimerAudioPlayer`)
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/RestTimerAudioPlayer.kt` *(создан)*:
  - Реализован на базе системного `ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)` без внешних медиафайлов и с безопасным перехватом `RuntimeException` на устройствах без аудио-HAL.
  - Жизненный цикл контролируется через `rememberRestTimerAudioPlayer()` + `DisposableEffect` с освобождением ресурсов.
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsScreen.kt` *(обновлён)*:
  - При получении `ActiveWorkoutEffect.RestTimerFinished`, помимо тактильной вибрации (`vibrateOnTimerEnd`), воспроизводится звуковой сигнал, если звук не отключён (`restTimerSoundEnabled`, по умолчанию `true`).
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/ActiveWorkoutPlayerScreen.kt` *(обновлён)*:
  - В шапку активного плеера и в карточку активного таймера отдыха добавлены иконки быстрого переключения звука (`VolumeUp` / `VolumeOff`).

### 2.2 Анатомический фокус и заметки к подходам (`ActiveWorkoutPlayerScreen`)
- **Анатомический фокус упражнения:**
  - В шапку активного упражнения в `ActiveWorkoutPlayerScreen.kt` добавлен чип «Мышцы», открывающий модальный диалог «Анатомический фокус».
  - Диалог отображает задействованные целевые и вспомогательные группы мышц текущего упражнения с описаниями из `MuscleDefinitions.ALL`.
- **Заметки к подходам (`ExerciseSet.note`):**
  - `android-native/core/domain/src/main/kotlin/com/formcore/core/domain/ActiveWorkoutEngine.kt` *(обновлён)* — добавлена чистая операция `updateSetNote(session, exerciseIndex, setIndex, note)`.
  - `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsViewModel.kt` *(обновлён)* — добавлен метод `onSetNoteChanged(exerciseIndex, setIndex, note)` с персистенцией в черновике активной сессии и Room.
  - `ActiveWorkoutPlayerScreen.kt` *(обновлён)* — внутри `ActiveSetRowCard` добавлено раскрывающееся компактное поле «Заметка к подходу» с индикацией заполненности.

### 2.3 Переход «К истории тренировок» из завершения тренировки
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/ActiveWorkoutPlayerScreen.kt` *(обновлён)* — в `WorkoutCompletionDialog` добавлена кнопка «К истории тренировок» (`onGoToHistory`).
- `android-native/feature/workouts/src/main/kotlin/com/formcore/feature/workouts/WorkoutsScreen.kt` *(обновлён)* — при нажатии «К истории тренировок» сначала закрывается `completedSummarySession`, затем вызывается навигационный коллбэк `onGoToHistory`.
- `android-native/app/src/main/kotlin/com/formcore/app/ui/FormAppRoot.kt` *(обновлён)* — состояние `pendingStatisticsSubTab` маршрутизирует пользователя с `WorkoutsRoute` на `StatisticsRoute` сразу с открытой вкладкой `StatisticsSubTab.HISTORY` (совместно с `StatisticsScreen(requestedSubTab, onConsumeRequestedSubTab)`).

---

## 3. Unit-тесты и статус проверки
- `android-native/core/domain/src/test/kotlin/com/formcore/core/domain/ActiveWorkoutEngineTest.kt` *(обновлён)* — добавлен тест обновления `ExerciseSet.note` через `ActiveWorkoutEngine.updateSetNote` с проверкой сохранения в целевом подходе и неизменности остальных подходов.

**Статус локальной проверки:**
- Проведён статический анализ вызовов, DI-зависимостей, импортов Compose/ViewModel/Domain и навигационных контрактов во всех модулях `android-native/`. Исходники веб-приложения `src/` не изменялись.
- Локальная сборка Gradle и запуск unit-тестов (`./gradlew test`, `./gradlew :app:assembleDebug`) **не выполнялись**, так как в текущем окружении отсутствуют JDK и Android SDK. Итоговую компиляцию и прогон тестов следует выполнить локально или в CI (`.github/workflows/android-native.yml`):
```bash
cd android-native
./gradlew test --no-daemon --stacktrace
./gradlew :app:assembleDebug --no-daemon --stacktrace
```

---

## 4. Итог миграции Web -> Native Android (Stages 0–7)
Нативный клиент **FORM Core (`android-native/`)** функционально покрывает все ключевые пользовательские сценарии старой веб-версии:
- **Обзор и календарь (`:feature:overview`)**: план дня, быстрый старт, спорт-активности, редактирование завершённых тренировок.
- **Тренировки и активный плеер (`:feature:workouts`)**: программы, библиотека упражнений, черновик и восстановление сессии, адаптивный автоподбор веса, `SafetyGuard`, таймер отдыха со звуком/вибрацией, заметки подходов, анатомический фокус, пост-тренировочный чек-ин и переход к истории.
- **Анатомия (`:feature:anatomy`)**: интерактивная карта тела, фокус на мышцах и рекомендации.
- **Статистика и история (`:feature:statistics`)**: KPI, графики прогресса, PR, мышечная статистика, фильтрация, редактирование завершённых силовых и спортивных сессий.
- **Движок программ (`:feature:programs`)**: конструктор, периодизация, прогрессия, генератор с учётом инвентаря и ограничений.
- **Профиль и настройки (`:feature:profile`)**: параметры атлета, инвентарь, замеры тела, самочувствие, тема/акценты/шрифт, диагностика и сброс Room/DataStore, настройка уведомлений.
- **Системные уведомления (`:app`)**: `WorkManager` + `NotificationChannel` + `POST_NOTIFICATIONS`.
