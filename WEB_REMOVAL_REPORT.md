# FORM Core — Отчёт об удалении устаревшей веб-архитектуры (`WEB_REMOVAL_REPORT.md`)

**Дата:** 2026-12-01  
**Итоговый статус:** Старая веб-архитектура (React / TypeScript / Vite / Express / Capacitor / Node.js) полностью удалена; репозиторий приведён к чистому нативному Android-проекту (`android-native/`).

---

## 1. Фиксация состояния Git до изменений

- В экспортированном контейнере каталог `.git` изначально отсутствовал, поэтому перед удалением любых файлов был инициализирован локальный Git-репозиторий (`git init -b main`) и создан отдельный базовый коммит исходного состояния:
  - **Commit:** `e93007b` — `chore: snapshot pre-web-removal state`
- Это позволяет при необходимости в любой момент сравнить изменения (`git diff`) или восстановить домиграционную веб-версию из истории Git.

---

## 2. Аудит зависимостей старой веб-архитектуры

Перед удалением выполнена проверка всех Gradle-скриптов, Kotlin-исходников, манифестов и ресурсов в `android-native/`:
- Нативный проект полностью автономен: все ассеты анатомического атласа (`atlas_mapping.json`, `atlas_mask.png`, `atlas_master.png`) уже перенесены в `android-native/feature/anatomy/src/main/assets/atlas/`.
- Ни один из 13 Gradle-модулей (`:app`, `:core:*`, `:feature:*`) не ссылается на `package.json`, `node_modules/`, `src/`, `public/`, `server.ts`, `capacitor.config.ts` или внешние веб-артефакты.

---

## 3. Перечень удалённых компонентов

### 3.1 Веб-код, сервер и ресурсы (`src/`, `server.ts`, `public/`)
- `src/` — весь фронтенд на React/TypeScript (`App.tsx`, `main.tsx`, `index.css`, `components/`, `context/`, `data/`, `dev/`, `services/`, `styles/`, `training-core/`, `types/`, `utils/`)
- `server.ts` — Express + Vite middleware + серверная прослойка `@google/genai`
- `index.html` — HTML-точка входа Vite SPA
- `public/` — старые веб-ассеты, тестовые скриншоты, видеозаписи и промежуточные маски в `public/assets/aistudio/`

### 3.2 Инструментарий Node.js, Vite, TypeScript, Capacitor и служебные скрипты
- `package.json`, `bun.lock`, `node_modules/`
- `tsconfig.json`, `vite.config.ts`, `capacitor.config.ts`, `.env.example`
- `scripts/` (`scripts/configure-android-fullscreen.mjs` — патчер Android-проекта Capacitor)
- `app/` (`app/applet/generate_shorts_atlas.cjs`, `generate_shorts_atlas.js`, `test_align.js`, `test_align.ts` — вспомогательные Node/Canvas скрипты для веб-атласа)

### 3.3 Устаревший CI и домиграционная документация веб-версии
- `.github/workflows/build-apk.yml` — устаревший workflow сборки APK через Node 22 + Vite + `@capacitor/android`
- `FORM_ANDROID_MIGRATION.md` — домиграционная спецификация веб-приложения и план переноса
- `FORM_ANDROID_INDEPENDENT_AUDIT.md` — аудит исходников React/TypeScript/Capacitor до начала миграции
- `FORM_ANDROID_FINAL_REVIEW.md` — сравнительный анализ домиграционных отчётов по веб-версии

---

## 4. Сохранённые и обновлённые компоненты

### 4.1 Нативное Android-приложение (полностью сохранено без функциональных изменений)
- Весь каталог `android-native/` (13 модулей):
  - `:app` (`FormApplication`, `MainActivity`, `MainViewModel`, `FormAppRoot`, `FormDestinations`, `FormNotificationChannels`, `WorkManagerReminderCoordinator`, `WorkoutReminderWorker`)
  - `:core:model`, `:core:domain`, `:core:database` (`FormDatabase` v2 + `MIGRATION_1_2`), `:core:datastore`, `:core:data`, `:core:designsystem`
  - `:feature:overview`, `:feature:workouts`, `:feature:anatomy`, `:feature:statistics`, `:feature:programs`, `:feature:profile`
  - Gradle Wrapper `8.10.2` (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`), `gradle/libs.versions.toml`, все ресурсы и тесты.
- Отчёты нативной миграции Stage 0–8 (`ANDROID_NATIVE_BUILD_AUDIT.md`, `FORM_NATIVE_STAGE0..8_*.md`, `FORM_FINALIZATION_REPORT.md`).
- Системный дескриптор среды исполнения `metadata.json` (не является веб-зависимостью).

### 4.2 Приведение корня репозитория, README и CI к нативной архитектуре
- **`.gitignore`** — обновлён для нативного Android/Gradle-репозитория (`.gradle/`, `build/`, `local.properties`, `*.apk`, `*.aab`, `.idea/`, `*.iml`, `.cxx/`).
- **`README.md`** — создан нативный README с описанием стека, всех 13 модулей `android-native/`, команд сборки/тестирования/lint и CI.
- **`.github/workflows/android-native.yml`** — остался единственным CI workflow; дополнен проверками `:app:lintDebug` и `:app:assembleRelease` в дополнение к `./gradlew test` и `:app:assembleDebug` (с публикацией артефакта `form-core-native-debug-apk`).

---

## 5. Проверки после удаления веб-версии

### 5.1 Проверка отсутствия оставшихся веб-зависимостей
- Поиск по репозиторию (`capacitor|vite|react-dom|tailwindcss|lucide-react|express|bun.lock|package.json|build-apk|configure-android-fullscreen|index.html|server.ts`) подтвердил **0 оставшихся веб-файлов и зависимостей**.

### 5.2 Gradle-сборка, Lint и Unit-тесты
Выполнена команда из `android-native/`:
```bash
./gradlew test :app:assembleDebug :app:assembleRelease :app:lintDebug --no-daemon --console=plain
```
- **Результат:** `EXIT_CODE=0` (`BUILD SUCCESSFUL in 3m 28s`, `1014 actionable tasks`).
- **Debug APK:** `android-native/app/build/outputs/apk/debug/app-debug.apk` (`22 965 478` байт).
- **Release APK (unsigned):** `android-native/app/build/outputs/apk/release/app-release-unsigned.apk` (`4 222 909` байт).
- **Android Lint (`:app:lintDebug`):** `0` Fatal, `0` Error, `47` Warnings.
- **Unit-тесты (JUnit XML):** **140 уникальных тестов** (**190** прогонов с учётом вариантов Debug и Release) — **0 ошибок, 0 падений, 0 пропущено**:
  - `:core:domain` (JVM): `90` тестов
  - `:core:data` (Debug & Release): `12` тестов
  - `:feature:workouts` (Debug & Release): `14` тестов
  - `:feature:overview` (Debug & Release): `7` тестов
  - `:feature:anatomy` (Debug & Release): `6` тестов
  - `:feature:statistics` (Debug & Release): `5` тестов
  - `:feature:profile` (Debug & Release): `4` тестов
  - `:feature:programs` (Debug & Release): `2` теста
- Регрессий после удаления веб-архитектуры не выявлено.
