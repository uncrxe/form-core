# FORM Core (Native Android)

Нативное Android-приложение **FORM Core** (`com.formcore.app`) для персонального трекинга силовых и спортивных тренировок, планирования программ, анализа мышечной нагрузки и статистики прогресса.

> **Стратегия разработки:** Основной целевой платформой является нативное приложение на **Kotlin + Jetpack Compose** в каталоге `android-native/`. Веб-версия (`src/`, `server.ts`, Vite) временно сохранена в корне репозитория исключительно как среда визуального проектирования UI и интерактивного Preview.

## Технологический стек

- **Язык и UI:** Kotlin `2.1.0`, Jetpack Compose (Compose BOM `2025.02.00`), Material 3
- **Архитектура:** Multi-module Clean Architecture + MVVM + UDF + Kotlin Coroutines / Flow
- **DI:** Hilt `2.54` (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`)
- **Хранение данных:** Room `2.6.1` (`FormDatabase` v2 с `MIGRATION_1_2`) + Jetpack DataStore `1.1.2`
- **Фоновые задачи и уведомления:** WorkManager `2.10.0` + `NotificationChannel` (`POST_NOTIFICATIONS` для Android 13+)
- **Сборка:** Gradle `8.10.2`, Android Gradle Plugin `8.7.3`, JDK 17, `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`

## Структура модулей (`android-native/`)

| Модуль | Назначение |
| :--- | :--- |
| `:app` | Точка входа (`FormApplication`, `MainActivity`), корневая навигация (`FormAppRoot`), каналы уведомлений и `WorkoutReminderWorker` |
| `:core:model` | Общие модели данных, enum-типы, состояния тренировок, программ, расписания и настроек |
| `:core:domain` | Чистая доменная бизнес-логика (движок активной тренировки, редактирование завершённых сессий, периодизация и генерация программ, `SafetyGuard`, адаптивная нагрузка, статистика, календарь, расчёт напоминаний) |
| `:core:database` | Room БД (`FormDatabase`), DAO, сущности и мапперы |
| `:core:datastore` | Хранение пользовательских настроек в Jetpack DataStore |
| `:core:data` | Репозитории, координатор напоминаний и связующий слой данных |
| `:core:designsystem` | Единая дизайн-система (`FormTheme`, палитра, компоненты карточек, диалогов и редакторов сессий) |
| `:feature:overview` | Обзор дня, календарь, быстрый запуск, редактирование сессий и адаптивные рекомендации |
| `:feature:workouts` | Конструктор и запуск программ, каталог упражнений, активный плеер тренировки, звуковой таймер отдыха |
| `:feature:anatomy` | Интерактивный анатомический атлас мышц и анализ нагрузки |
| `:feature:statistics` | Аналитика, PR, история тренировок/спорта, редактирование завершённых сессий |
| `:feature:programs` | Движок периодизации, прогрессии весов, генератор и детальный план программ |
| `:feature:profile` | Профиль, антропометрия, инвентарь, расписание, настройки уведомлений и сброс данных |

## Сборка и проверка

Требования: **JDK 17** и **Android SDK 35** (`ANDROID_HOME`).

Из каталога `android-native/`:

```bash
# Запустить все unit-тесты (JVM + Debug + Release)
./gradlew test --no-daemon

# Проверить Android Lint
./gradlew :app:lintDebug --no-daemon

# Собрать Debug и Release APK
./gradlew :app:assembleDebug :app:assembleRelease --no-daemon
```

Готовые артефакты сборки:
- `android-native/app/build/outputs/apk/debug/app-debug.apk`
- `android-native/app/build/outputs/apk/release/app-release-unsigned.apk`

## CI / GitHub Actions

Автоматическая сборка, прогон unit-тестов, Android Lint и загрузка артефакта `form-core-native-debug-apk` настроены в `.github/workflows/android-native.yml`.
