# FORM Core Native Android — Отчёт о финализации Stage 8 (`FORM_FINALIZATION_REPORT.md`)

**Дата:** 2026-12-01  
**Платформа и стек:** Android Native (`android-native/`), Kotlin 2.1.0, Jetpack Compose (BOM `2025.02.00`), Hilt 2.54, Room 2.6.1, WorkManager 2.10.0, AGP 8.7.3, Gradle 8.10.2, JDK 17, Android SDK 35 (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`).  
**Статус:** **Сборка всех 13 модулей, Debug/Release APK, Android Lint и 100% unit-тестов успешно завершены (`BUILD SUCCESSFUL`).** Старая веб-архитектура на данном этапе не удалялась.

---

## 1. Фактические результаты сборки, тестов и статического анализа

### 1.1 Полная проверка Gradle
Выполнена итоговая команда из `android-native/`:
```bash
./gradlew test :app:assembleDebug :app:assembleRelease :app:lintDebug --no-daemon --console=plain
```
- **Код возврата:** `0` (`BUILD SUCCESSFUL in 3m 40s`, `1014 actionable tasks`).
- Все 13 Gradle-модулей (`:app`, `:core:model`, `:core:domain`, `:core:database`, `:core:datastore`, `:core:data`, `:core:designsystem`, `:feature:overview`, `:feature:workouts`, `:feature:anatomy`, `:feature:statistics`, `:feature:programs`, `:feature:profile`) успешно скомпилировались в Debug и Release вариантах.

### 1.2 Собранные артефакты APK
| Артефакт | Путь | Размер | Примечание |
| :--- | :--- | ---: | :--- |
| **Debug APK** | `android-native/app/build/outputs/apk/debug/app-debug.apk` | `22 965 478` байт (~21.90 МиБ) | Готов к установке и запуску |
| **Release APK (unsigned)** | `android-native/app/build/outputs/apk/release/app-release-unsigned.apk` | `4 222 909` байт (~4.03 МиБ) | Собран с `isMinifyEnabled = true` и `isShrinkResources = true` (R8) |

### 1.3 Unit-тесты (по фактическим XML-отчётам JUnit)
Всего выполнено **140 уникальных unit-тестов** (**190** прогонов с учётом вариантов Debug и Release) — **0 ошибок, 0 падений, 0 пропущенных тестов**:

| Модуль | Вариант | Всего тестов | Ошибки / Падения | Пропущено |
| :--- | :--- | :---: | :---: | :---: |
| `:core:domain` | JVM (`test`) | 90 | 0 | 0 |
| `:core:data` | Debug & Release (`testDebugUnitTest` / `testReleaseUnitTest`) | 12 | 0 | 0 |
| `:feature:workouts` | Debug & Release | 14 | 0 | 0 |
| `:feature:overview` | Debug & Release | 7 | 0 | 0 |
| `:feature:anatomy` | Debug & Release | 6 | 0 | 0 |
| `:feature:statistics` | Debug & Release | 5 | 0 | 0 |
| `:feature:profile` | Debug & Release | 4 | 0 | 0 |
| `:feature:programs` | Debug & Release | 2 | 0 | 0 |
| **Итого (уникальных кейсов)** | **JVM + Android Debug** | **140** | **0** | **0** |

### 1.4 Android Lint
- Задачи `:app:lintDebug` и `:app:lintVitalRelease` завершились успешно (`EXIT_CODE=0`).
- По XML-отчёту `android-native/app/build/reports/lint-results-debug.xml`: **`0` Fatal**, **`0` Error**, **`47` Warning** (некритичные предупреждения).

---

## 2. Критические проблемы, найденные и исправленные в Stage 8

В ходе проверки после создания `FORM_NATIVE_STAGE8_AUDIT.md` были выявлены и устранены реальные ошибки компиляции, выполнения тестов и конфигурации Gradle (ранее отражённые в аудите неточно):

1. **Зависание `:feature:workouts:testDebugUnitTest` (бесконечный тикер таймера):**
   - **Причина:** `WorkoutsViewModel` запускает корутинный тикер `while (isActive) { delay(500L) ... }` при активной/непоставленной на паузу тренировке или таймере отдыха. Тесты в `WorkoutsViewModelTest`, оставлявшие активный draft или rest-таймер, вызывали бесконечное продвижение виртуального времени на завершающем `advanceUntilIdle()` в `runTest`.
   - **Исправление:** В `android-native/feature/workouts/src/test/kotlin/com/formcore/feature/workouts/WorkoutsViewModelTest.kt` добавлена отмена `viewModelScope` в конце каждого тестового сценария (production-код тикера не изменён).

2. **Ошибки компиляции Kotlin в `:feature:workouts`:**
   - `WorkoutsScreen.kt`: вызов `remember(...)` внутри не-`@Composable` области `LazyColumn` перенесён внутрь `item { ... }`.
   - `ActiveWorkoutPlayerScreen.kt` и `WorkoutsViewModel.kt`: устранены ошибки cross-module smart cast над публичными nullable-свойствами (`pr.weightKg`, `safetyContext.generalPainLevel`) через локальные `val`.

3. **Ошибки компиляции Kotlin и тестов в `:feature:statistics`:**
   - `StatisticsScreen.kt`: добавлен обязательный параметр `sortTimestampMs` в `HistoryEntryItem.Sport(...)` и устранены 3 ошибки cross-module smart cast (`volumeDiffPercent`, `bestWeightKg`, `estimated1RMKg`).
   - `StatisticsViewModelTest.kt`: заменён несуществующий enum `AdaptiveRecommendationCategory.FATIGUE_WARNING` на валидный `AdaptiveRecommendationCategory.CONSECUTIVE_LOW_WELLBEING`.

4. **Согласованность валидации редактирования сессий и тесты `:feature:overview`:**
   - `OverviewViewModel.kt` (`onOpenEditStrengthSession`) и `StatisticsViewModel.kt` (`onOpenEditStrengthSession`): при попытке открыть редактирование незавершённой сессии (`status != COMPLETED`) ошибка теперь записывается как в `statusMessage`, так и в `editStrengthError` / `sessionEditError`.
   - `OverviewViewModelTest.kt`: добавлена вторая завершённая тренировка в тест `dismissing adaptive recommendation suppresses active banner`, чтобы выполнялось условие доменного движка `MIN_TOTAL_SESSIONS_FOR_ANALYSIS = 2`.

5. **Ошибка конфигурации Compose BOM в `:core:designsystem` при запуске `:app:lintDebug`:**
   - **Причина:** `:core:designsystem/build.gradle.kts` экспортировал зависимости Compose (`material3`, `material-icons-extended`) через `api(...)`, но объявлял `platform(libs.androidx.compose.bom)` как `implementation(...)`, из-за чего конфигурация `:app:debugAndroidTestCompileClasspath` падала с `Could not find androidx.compose.material3:material3:`.
   - **Исправление:** В `android-native/core/designsystem/build.gradle.kts` `implementation(platform(libs.androidx.compose.bom))` заменено на `api(platform(libs.androidx.compose.bom))`. После этого `:app:lintDebug` прошёл успешно.

---

## 3. Проверка готовности приложения к запуску и runtime-интеграции

Проверены ключевые точки инициализации, навигации и хранения данных:
- **Точка входа и DI:** `AndroidManifest.xml` корректно регистрирует `.FormApplication` (`@HiltAndroidApp`), `.MainActivity` (`@AndroidEntryPoint`, `MAIN`/`LAUNCHER`) и разрешение `POST_NOTIFICATIONS`.
- **Инициализация приложения:** `FormApplication.onCreate()` создаёт каналы уведомлений (`FormNotificationChannels.ensureCreated`) и асинхронно синхронизирует расписание в `WorkManager` (`WorkManagerReminderCoordinator`).
- **База данных Room:** `FormDatabase` (`version = 2`, 14 сущностей, `exportSchema = true`) подключается в `DatabaseModule` с явной миграцией `MIGRATION_1_2` для `custom_exercises` и `favorite_exercises` (исключает падение при обновлении с версии схемы 1 на 2).
- **Навигация и аргументы:** `FormAppRoot` связывает все маршруты (`OverviewRoute`, `WorkoutsRoute`, `ProgramsRoute(programId)`, `AnatomyRoute`, `StatisticsRoute`, `ProfileRoute`); `ProgramsViewModel` считывает `programId` через `SavedStateHandle`.
- **Release R8 / ProGuard:** `:app:assembleRelease` успешно прошёл минификацию R8 и сжатие ресурсов с правилами `proguard-rules.pro` (сохранение `@kotlinx.serialization.Serializable`).

---

## 4. Оставшиеся блокеры и ограничения

1. **Отсутствие runtime-проверки на устройстве / эмуляторе в текущей среде:** В Linux-контейнере сборки отсутствует Android-эмулятор или физическое устройство, поэтому ручной smoke-тест запуска APK и UI instrumentation-тесты (`connectedDebugAndroidTest`) необходимо выполнить на устройстве/эмуляторе или в CI перед публикацией.
2. **Подписание Release APK:** Собранный `app-release-unsigned.apk` не имеет release `signingConfig` (keystore) — для публикации в Google Play или прямой установки release-сборки требуется настроить подпись релиза.
3. **Некритичные предупреждения (не блокируют сборку и запуск):**
   - Предупреждения компилятора об устаревших иконках Material (`Icons.Rounded.ShowChart`, `DirectionsRun`, `DirectionsBike`, `Undo`, `VolumeUp`, `VolumeOff`, `TrendingUp`) и 1 предупреждение `Condition is always 'true'` в `WorkoutsScreen.kt`.
   - `AndroidManifest.xml` не задаёт отдельный адаптивный `android:icon` (используется системная иконка по умолчанию, при необходимости перед релизом можно добавить `mipmap-*` ресурсы).
   - Устаревший workflow `.github/workflows/build-apk.yml` (Capacitor) всё ещё присутствует параллельно с `.github/workflows/android-native.yml`.

---

## 5. План безопасного удаления старой веб-архитектуры (следующий этап)

На текущем этапе **ничего не удалено**. Когда будет принято решение полностью вывести веб-версию и Capacitor из репозитория, рекомендуется выполнить удаление в следующем порядке:

1. **Проверить сохранность нативного CI:** Убедиться, что основным workflow остаётся `.github/workflows/android-native.yml` (он работает исключительно в `working-directory: android-native` и не зависит от `package.json`, `node_modules` или `src/`).
2. **Удалить устаревший Capacitor CI workflow:**
   - `.github/workflows/build-apk.yml`
3. **Удалить веб-исходники, сборщик, Capacitor и Node-конфигурацию в корне репозитория:**
   - Каталоги: `src/`, `public/`, `scripts/`, `node_modules/` (если есть локально), а также `dist/` (если создан).
   - Файлы: `index.html`, `package.json`, `bun.lock`, `tsconfig.json`, `vite.config.ts`, `capacitor.config.ts`, `server.ts`, `.env.example`, `metadata.json` (если не используется платформенным хостингом).
4. **Очистить `.gitignore` и документацию:**
   - Убрать Node-специфичные записи (`node_modules/`, `dist/`, `coverage/`) при желании и оставить стандартные игноры Android/Gradle (`android-native/.gitignore` / `.gradle/`, `build/`, `local.properties`).
   - Проверить актуальность `README` / корневых отчётов.
5. **Финальная контрольная проверка после удаления:**
   - Выполнить из `android-native/`:
     ```bash
     ./gradlew test :app:assembleDebug :app:assembleRelease :app:lintDebug --no-daemon --console=plain
     ```
   - Убедиться, что сборка, тесты и GitHub Actions `Android Native CI` проходят без участия веб-зависимостей.
