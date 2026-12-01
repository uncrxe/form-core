# FORM Core — Отчёт по UX/UI-аудиту и исправлению веб-превью

**Дата:** 2026-12-01  
**Область:** Веб-превью (`src/`) на `http://localhost:3000` (viewport `390×844`).  
**Ограничения соблюдены:** Каталог `android-native/` не изменялся (`git diff --name-only 0009649 -- android-native/` пуст), веб-файлы не удалялись, бизнес-логика (`src/training-core/`, `src/services/`) не менялась.

---

## 1. Производительность анимаций

### Выявленные причины лагов
1. **Тяжёлые эффекты размытия (`backdrop-blur-*`) поверх сложных скроллируемых/SVG-экранов:** `Modal`, `FormSelect`, `BottomNavigation`, `ProgramEditorModal`, `ExerciseLibraryView`, `ActiveWorkoutModal`, `ActiveExerciseCard`, `ExerciseProgressModal`, `WorkoutCompletionScreen` и `AnatomyTab` использовали `backdrop-blur-md`/`backdrop-blur-xl`/`backdrop-blur-sm`, вызывая дорогие многопроходные GPU-рендеры при открытии и прокрутке на Android.
2. **Анимации, вызывающие пересчёт layout:**
   - `expandCollapseVariants` (`src/utils/animations.ts`) анимировал `height: 0 -> 'auto'`.
   - `ProgramEditorModal` использовал `layout` на карточках тренировочных дней.
   - В `App.tsx` верхнеуровневые вкладки были обёрнуты в `<AnimatePresence mode="wait">`, блокируя монтирование следующей вкладки до завершения exit-анимации предыдущей.
   - `IOS_SPRING_SHEET` имел длинный затухающий хвост, создавая ощущение затянутого появления модалок.
3. **Накладные расходы на события прокрутки и списки:**
   - `ElasticScroll` держал активный non-passive `touchmove` (`passive: false`) и `will-change: transform` в состоянии покоя.
   - В `ExerciseLibraryView` функция оценки Safety Guard пересчитывалась для ~180–200 упражнений при каждом вводе в поиск или раскрытии карточки, а сами карточки имели тяжёлые тени.
4. **Неполный учёт `reducedMotion` и отсутствие закрытия по `Escape`:** часть модалок и `ElasticScroll` не реагировали на флаг `isMotionReduced`, а `<Modal>` не закрывался клавишей `Escape`.

### Внесённые исправления
- **`src/utils/animations.ts`:** `expandCollapseVariants` переведён исключительно на композитные свойства (`opacity` + `y`), `IOS_SPRING_SHEET` заменён на короткий `tween` (`0.19s`, `IOS_EASE`), сокращены тайминги модалок, тостов и переключения вкладок.
- **`src/components/ElasticScroll.tsx`:** `touchmove` переведён в `{ passive: true }`, удалён постоянный `will-change-transform` в покое, добавлен немедленный сброс и пропуск слушателей при активном `isMotionReduced`.
- **Удалён `backdrop-blur-*` и заменены тяжёлые `transition-all` на `transition-colors`:** `Modal.tsx`, `FormSelect.tsx`, `BottomNavigation.tsx`, `designSystem.ts`, `ProgramEditorModal.tsx`, `ActiveWorkoutModal.tsx`, `ActiveExerciseCard.tsx`, `ExerciseProgressModal.tsx`, `WorkoutCompletionScreen.tsx`, `AnatomyTab.tsx`, `ProfileTab.tsx`.
- **`src/App.tsx`:** убран блокирующий `<AnimatePresence mode="wait">` на переключении главных вкладок.
- **`src/components/ExerciseLibraryView.tsx`:** расчёт `safetyById` вынесен в `useMemo` по `[selectionMode, allExercises, catalogVersion]`, добавлен `content-visibility: auto` для карточек списка.
- **`src/context/AnimationContext.tsx` + `SettingsModal.tsx`:** переключатель «Уменьшение движения» синхронизирован с классом `html.reduce-motion` и `MotionConfig`.

---

## 2. Единый дизайн FORM Core

### Выявленные визуальные несоответствия
- **Редактирование профиля (`ProfileTab.tsx`):** зелёный градиент `#10201A -> #0A1310`, усечённый заголовок верхним регистром, ярко-белая круглая кнопка `X`, разная высота кнопок в футере (`Отмена` и `h-14` `СОХРАНИТЬ`); в `ProfileTab` присутствовал сырой эмодзи `🎯`.
- **Настройки (`SettingsModal.tsx`):** смешение палитр (`#141416`, `#222226` из Tailwind zinc поверх `#10201A`), разноцветные иконки (синий, янтарный, фиолетовый, жёлтый, оранжевый), усечённый селект `Килограмм...`, а на узком `390px` экране — усечённые подписи строк.
- **Мои параметры (`UserParametersModal.tsx`) и Мой инвентарь (`EquipmentModal.tsx`):** инородные поверхности `#171D1F`/`#252D2F`/`#315D4B`, нативные `<input type="checkbox">` в списке ограничений и несогласованные отступы.
- **Общие примитивы (`Modal.tsx`, `FormSelect.tsx`, `MotionPrimitives.tsx`, `designSystem.ts`):** разнобой скруглений, рамок и высоты кнопок.

### Внесённые исправления
- **Единая палитра FORM Core во всех примитивах и экранах:** фон `#080D0E`, модальные/карточные поверхности `#11181B`, внутренние карточки и поля `#161F23`/`#0D1417`, границы `#1E282B`/`#243136`, мятный акцент `#58C995` и активные подложки `#142921`, текст `#E8E9E7` / `#869194`.
- **`src/styles/designSystem.ts`:** обновлены токены `DS`, `DS_CARD`, `DS_BUTTON` (`h-11 rounded-2xl`), `DS_CHIP`, `DS_INPUT`, `DS_MODAL`.
- **`src/components/common/Modal.tsx`, `FormSelect.tsx`, `MotionPrimitives.tsx`:** унифицированы заголовки (без обрезки), единая кнопка закрытия и закрытие по `Escape` (включая `ConfirmModal` и `PromptModal`), единый стиль селектов и переключателей `MotionSwitch`.
- **`src/components/ProfileTab.tsx`:** эмодзи `🎯` заменён на иконку `<Target />`, экран редактирования атлета приведён к общему графитовому стилю с симметричным футером (`grid-cols-2`, `h-11`).
- **`src/components/UserParametersModal.tsx` и `EquipmentModal.tsx`:** заменены нативные `<input type="checkbox">` на единые доступные мятные чекбоксы (`role="checkbox"`), унифицированы пресеты, подполя и футеры.
- **`src/components/SettingsModal.tsx`:** убраны zinc-поверхности и разноцветные иконки; строки с `<FormSelect>` адаптированы под `390px` (`flex-col sm:flex-row`), полностью устранив обрезку как заголовков, так и значений селектов (включая `Килограммы (кг)`).

---

## 3. Исправление прокрутки выбора упражнений

### Выявленные причины
1. **`ProgramEditorModal.tsx`:** оборачивал `<ExerciseLibraryView selectionMode={true} />` в контейнер `max-h-[85vh] flex flex-col overflow-hidden`, в то время как сам `ExerciseLibraryView` рендерил плоский вертикальный поток без `flex-1 min-h-0 overflow-y-auto`, из-за чего список обрезался по `overflow-hidden` и не мог прокручиваться.
2. **`ActiveWorkoutModal.tsx` и `EditSessionModal.tsx`:** использовали ручные `fixed inset-0` оверлеи внутри `motion.div` с `transform`, а прокрутка висела на внешнем контейнере модалки, из-за чего прокручивалась вся модалка целиком вместе с шапкой.
3. **Вложенные модалки и блокировка фона:** закрытие дочернего окна выбора упражнений в модалках со старым `body.style.overflow` могло сбрасывать блокировку прокрутки фона при открытом родительском окне.

### Внесённые исправления
- **`src/components/common/Modal.tsx`:** реализован счётчик ссылок блокировки скролла (`acquireBodyScrollLock()`) и добавлен проп `disableBodyScroll`, передающий единственное владение вертикальным скроллом внутреннему списку выбора.
- **`src/components/ExerciseLibraryView.tsx`:** в режиме `selectionMode={true}` корневой контейнер переведён на `flex-1 min-h-0 flex flex-col overflow-hidden`:
  - верхняя панель (заголовок `Упражнения`, поиск, горизонтальные чипы с `touch-pan-x overscroll-x-contain`, счётчик) зафиксирована (`shrink-0`);
  - список карточек вынесен в выделенный scroll-контейнер `flex-1 min-h-0 overflow-y-auto overscroll-y-contain touch-pan-y` с `WebkitOverflowScrolling: 'touch'`;
  - нижняя кнопка `Закрыть` закреплена в футере (`shrink-0`).
- **`ProgramEditorModal.tsx`, `ActiveWorkoutModal.tsx`, `EditSessionModal.tsx`:** пикер упражнений переведён на общий портальный `<Modal zIndex="z-[120]" maxHeight="h-[86dvh] max-h-[86dvh]" className="h-[86dvh]" showCloseButton={false} disableBodyScroll={true} />`.

---

## 4. Результаты проверок

- **Сборка (`npm run build` / `compile_applet`):** успешно без ошибок.
- **Проверка типов (`tsc --noEmit` / `lint_applet`):** успешно без ошибок.
- **Автотесты ядра (`npx tsx src/training-core/__tests__/runTests.ts`):** пройдено **131/131** тестов (включая интеграционные проверки `ExerciseLibraryView`, Safety Guard, `WorkoutsTab`, `ActiveWorkoutModal`).
- **Мобильная проверка в браузере (`http://localhost:3000`, `390×844`):**
  - Проверены экраны «Профиль», «Редактирование профиля», «Мои параметры», «Мой инвентарь», «Настройки» — визуальное единство, отсутствие обрезанных подписей и селектов, корректное закрытие по `Escape`, корректное переключение класса `html.reduce-motion` тумблером «Уменьшение движения».
  - Проверен выбор упражнений в `ProgramEditorModal` и `ActiveWorkoutModal`: список имеет `scrollHeight = 32522px` при `clientHeight = 397px`, свободно прокручивается (`scrollTop: 0 -> 1200`), верхняя шапка (`y = 122.08px`) и нижняя кнопка `Закрыть` (`y = 725.91px`) остаются неподвижными, фон (`ElasticScroll`) остаётся на `scrollTop = 0`, а при закрытии пикера родительская блокировка скролла сохраняется (`body.style.overflow === 'hidden'`) до закрытия родительской модалки.
  - В консоли браузера отсутствуют ошибки приложения (фиксировалась только ожидаемая ошибка WebSocket HMR при `DISABLE_HMR=true`).
