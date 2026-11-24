# ANDROID_NATIVE_BUILD_AUDIT.md

Отчёт по аудиту и настройке независимой инфраструктуры сборки нативного Android-приложения FORM Core из директории `android-native/`.

---

## 1. Созданные и изменённые файлы

### Созданы новые файлы:
1. `android-native/gradlew` — POSIX-скрипт Gradle Wrapper (`8.10.2`), права `0755` (`-rwxr-xr-x`), переводы строк `LF`.
2. `android-native/gradlew.bat` — Windows batch-скрипт Gradle Wrapper (`8.10.2`), права `0644`, переводы строк `CRLF`.
3. `android-native/gradle/wrapper/gradle-wrapper.jar` — оригинальный JAR-загрузчик Gradle Wrapper (`43 583` байт), извлечённый из официального дистрибутива `gradle-8.10.2-bin.zip` (`gradle-wrapper-main-8.10.2.jar`) и сверенный по SHA-256 с тегом `v8.10.2` репозитория `gradle/gradle`.
4. `.github/workflows/android-native.yml` — отдельный GitHub Actions workflow для проверки Gradle-проекта, прогона unit-тестов, сборки Debug APK и публикации артефакта.
5. `ANDROID_NATIVE_BUILD_AUDIT.md` — настоящий отчёт аудита.

### Существующие файлы, которые проверены и оставлены без изменений:
- `android-native/gradle/wrapper/gradle-wrapper.properties` — уже корректно настроен на `gradle-8.10.2-bin.zip`.
- `android-native/gradle/libs.versions.toml`, `android-native/settings.gradle.kts`, `android-native/build.gradle.kts`, `android-native/gradle.properties` и все модульные `build.gradle.kts` — не изменялись, т.к. критических ошибок конфигурации не выявлено.
- `.github/workflows/build-apk.yml` — существующий Capacitor/React workflow не изменялся.
- Весь существующий React/Vite проект (`src/`, `package.json`, `index.html`, и т.д.) — не изменялся.

---

## 2. Матрица версий и аудит совместимости `android-native/`

Проверка `android-native/gradle/libs.versions.toml`, `android-native/gradle/wrapper/gradle-wrapper.properties` и всех модульных Gradle-скриптов:

| Компонент | Версия в проекте | Статус совместимости |
|---|---|---|
| Gradle Wrapper | `8.10.2` | Совместим с AGP `8.7.3` (минимум `8.9`) |
| Android Gradle Plugin (`agp`) | `8.7.3` | Совместим с Gradle `8.10.2` и JDK `17` / `21` |
| Kotlin (`kotlin`) | `2.1.0` | Актуальная ветка; плагины `kotlin-android`, `kotlin-jvm`, `kotlin-compose`, `kotlin-serialization` синхронизированы на `2.1.0` |
| KSP (`ksp`) | `2.1.0-1.0.29` | Точное соответствие релизу Kotlin `2.1.0` |
| Java / JVM target | `17` | `JavaVersion.VERSION_17` и `jvmTarget = "17"` во всех Android-модулях; `jvmToolchain(17)` в `:core:model` и `:core:domain`. Поддерживается в CI на JDK `17` (также совместимо с запуском Gradle на JDK `21`) |
| `compileSdk` / `targetSdk` / `minSdk` | `35` / `35` / `26` | Консистентно во всех Android-модулях (`:app`, `:core:*`, `:feature:*`) |
| Compose BOM | `2025.02.00` | Используется с `kotlin-compose` `2.1.0` в `:app`, `:core:designsystem`, `:feature:overview`, `:feature:workouts` |
| Hilt (`hilt`) | `2.54` | Подключён через KSP (`ksp(libs.hilt.compiler)`) в `:app`, `:core:database`, `:core:datastore`, `:core:data`, `:feature:overview`, `:feature:workouts` |
| Room (`room`) | `2.6.1` | Подключён через KSP (`ksp(libs.room.compiler)`) в `:core:database`, `arg("room.schemaLocation", "$projectDir/schemas")` |
| `kotlinx-serialization-json` | `1.8.0` | Плагин `kotlin-serialization` подключён в `:app`, `:core:model`, `:core:database` |
| `kotlinx-coroutines` | `1.9.0` | Используется в `:core:domain`, `:core:datastore`, `:core:data` |
| `junit` | `4.13.2` | Используется в 7 unit-тест классах модуля `:core:domain` |

### Структура Gradle-модулей (`settings.gradle.kts`)
Объявлено и присутствует на диске 9 модулей, циклических зависимостей не обнаружено:
- `:app` (Android Application) -> зависит от `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`, `:feature:overview`, `:feature:workouts`
- `:core:model` (Kotlin JVM + Serialization)
- `:core:domain` (Kotlin JVM -> `api(:core:model)`, 7 unit-тест файлов в `src/test/kotlin`)
- `:core:database` (Android Library, Room + Hilt + KSP -> `:core:model`)
- `:core:datastore` (Android Library, DataStore + Hilt + KSP -> `:core:model`)
- `:core:data` (Android Library, Hilt + KSP -> `api(:core:model)`, `:core:domain`, `:core:database`, `:core:datastore`)
- `:core:designsystem` (Android Library, Compose + Material3 + Material Icons Extended через `api(...)`)
- `:feature:overview` (Android Library, Compose + Hilt + KSP -> `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`)
- `:feature:workouts` (Android Library, Compose + Hilt + KSP -> `:core:model`, `:core:domain`, `:core:data`, `:core:designsystem`)

### Контрольные точки статического аудита конфигурации
- **Манифест и ресурсы (`:app`)**: `AndroidManifest.xml` ссылается на `.FormApplication`, `.MainActivity`, `@string/app_name`, `@xml/data_extraction_rules`, `@xml/backup_rules`, `@style/Theme.FormCore`. Все указанные XML-файлы и цвета (`@color/form_canvas_bg`) присутствуют. `Theme.FormCore` наследуется от `android:Theme.Material.NoActionBar` (корректно, т.к. `appcompat` не подключён).
- **Плагины и импорты**: Все модули, использующие `@Serializable` (`:app`, `:core:model`, `:core:database`), `@Composable` (`:app`, `:core:designsystem`, `:feature:overview`, `:feature:workouts`), Hilt/Room через KSP, имеют соответствующие плагины в `build.gradle.kts`.
- **Репозитории**: В `settings.gradle.kts` используется `RepositoriesMode.FAIL_ON_PROJECT_REPOS` с `google()`, `mavenCentral()`, а `pluginManagement` включает `google()`, `mavenCentral()`, `gradlePluginPortal()`. `mavenLocal()` не используется.
- **KSP Room schemas**: В `:core:database` задан `arg("room.schemaLocation", "$projectDir/schemas")` при `exportSchema = true` в `FormDatabase`. Каталог `android-native/core/database/schemas/` в исходниках отсутствует и будет автоматически создан Room KSP при компиляции.

---

## 3. Детали Gradle Wrapper (`8.10.2`)

Проверка целостности добавленных файлов в `android-native/`:

- `gradle/wrapper/gradle-wrapper.properties`:
  - `distributionUrl=https\://services.gradle.org/distributions/gradle-8.10.2-bin.zip`
  - `validateDistributionUrl=true`
  - SHA-256: `23b7b98fa7f086c7310fb49d39084bdb472003a03f3b8508b43098f381d53114`
- `gradle/wrapper/gradle-wrapper.jar`:
  - Извлечён из проверенного дистрибутива `gradle-8.10.2-bin.zip` (SHA-256 дистрибутива: `31c55713e40233a8303827ceb42ca48a47267a0ad4bab9177123121e71524c26`)
  - Проверен архив (`unzip -tq`: `No errors detected in compressed data`)
  - SHA-256: `2db75c40782f5e8ba1fc278a5574bab070adccb2d21ca5a6e5ed840888448046`
- `gradlew`:
  - Права: `-rwxr-xr-x` (`0755`)
  - Синтаксис POSIX `sh`: проверен (`sh -n android-native/gradlew` завершился с кодом `0`)
  - SHA-256: `9cbbb4d68ff7fb5211c4d58f598ac9d8664c05fdcd1e5f59b7f2c3ac1ee00af0`
- `gradlew.bat`:
  - Права: `-rw-r--r--` (`0644`), формат DOS batch (`CRLF`)
  - SHA-256: `0f3ed8f03b50934cb8c48b15a470d5c20a30a5385825e48b55bcc8ea3d8f8e18`

---

## 4. Конфигурация CI/CD (`.github/workflows/android-native.yml`)

Создан независимый workflow `Android Native CI`:
- **Триггеры**: `push` в `main`, `pull_request` в `main`, `workflow_dispatch`.
- **Рабочая директория**: `defaults.run.working-directory: android-native`.
- **Среда выполнения**: `ubuntu-latest`.
- **Шаги**:
  1. `actions/checkout@v4`
  2. `actions/setup-java@v4` (`distribution: temurin`, `java-version: 17`)
  3. `android-actions/setup-android@v3` + принятие лицензий Android SDK (`sdkmanager --licenses`)
  4. `gradle/actions/setup-gradle@v4` (включая кэширование `~/.gradle`)
  5. `chmod +x gradlew`
  6. `./gradlew --version --no-daemon` и `./gradlew projects --no-daemon --stacktrace`
  7. `./gradlew test --no-daemon --stacktrace`
  8. `./gradlew :app:assembleDebug --no-daemon --stacktrace`
  9. Проверка существования `app/build/outputs/apk/debug/app-debug.apk`
  10. `actions/upload-artifact@v4` для публикации Debug APK (`name: form-core-native-debug-apk`, `path: android-native/app/build/outputs/apk/debug/app-debug.apk`)
  11. `actions/upload-artifact@v4` (`if: failure()`) для отчётов тестов (`android-native/**/build/reports/tests/`)
- Capacitor, Node.js, Vite и сборка React-проекта в workflow не используются.

---

## 5. Результаты проверок и ограничения среды

### Фактически выполненные проверки в текущей среде:
1. **Проверка синтаксиса `gradlew`**: `sh -n android-native/gradlew` — **успешно (exit 0)**.
2. **Проверка целостности `gradle-wrapper.jar`**: `unzip -tq android-native/gradle/wrapper/gradle-wrapper.jar` — **успешно (exit 0)**, совпадение SHA-256 с официальным `gradle-8.10.2-bin.zip`.
3. **Проверка workflow YAML**: `.github/workflows/android-native.yml` проверен на валидность UTF-8 и отсутствие табуляции (`79` строк, `pyyaml` в контейнере не установлен).
4. **Статический аудит модулей, зависимостей, манифеста, ресурсов и импортов Kotlin**: несоответствий версий и отсутствующих плагинов/ресурсов не обнаружено.
5. **Попытка запуска Wrapper (`cd android-native && ./gradlew projects`)**:
   - Wrapper скрипт запустился корректно и вывел ожидаемую ошибку среды:
     `ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.`

### Невыполнимые в текущей контейнерной среде проверки:
В текущем Linux-контейнере отсутствуют:
- JDK / JRE (`java`, `javac` не обнаружены в `/usr/lib/jvm`, `/opt` и `PATH`),
- Android SDK (`sdkmanager` отсутствует),
- локальный `gradle`,
- метаданные `.git` (`git status` -> `not a git repository`).

По этой причине следующие шаги **не могли быть физически выполнены в данном контейнере** и подлежат обязательному прогону на GitHub Actions runner (`ubuntu-latest`) либо локально при наличии JDK 17 + Android SDK:
- `./gradlew projects` (полная конфигурация/синхронизация Gradle-графа и загрузка зависимостей)
- `./gradlew test` (выполнение 7 тест-классов из `:core:domain` и Android unit-тестов)
- `./gradlew :app:assembleDebug` (фактическая компиляция Kotlin/KSP/Hilt/Room и упаковка Debug APK)

### Путь к Debug APK
При успешном выполнении `./gradlew :app:assembleDebug` из `android-native/` итоговый APK формируется по пути:
- `android-native/app/build/outputs/apk/debug/app-debug.apk`
- Артефакт в GitHub Actions: `form-core-native-debug-apk`

---

## 6. Выявленные проблемы и статус

1. **[Устранено]** В `android-native/` отсутствовали `gradlew`, `gradlew.bat` и `gradle/wrapper/gradle-wrapper.jar` (присутствовал только `gradle-wrapper.properties`). Добавлен полный официальный Gradle Wrapper `8.10.2`.
2. **[Устранено]** Отсутствовал отдельный CI/CD workflow для нативной Android-сборки. Создан `.github/workflows/android-native.yml`.
3. **[Ограничение среды]** Локальная среда контейнера не содержит JDK и Android SDK, поэтому фактические `Gradle sync`, `./gradlew test` и `./gradlew :app:assembleDebug` не запускались и не подтверждены локальной сборкой до прогона в GitHub Actions.
