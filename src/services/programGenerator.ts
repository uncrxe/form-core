import {
  WorkoutProgram,
  ProgramWorkoutDay,
  ProgramExerciseTemplate,
  MuscleGroup,
  SportType,
} from '../types/workout';
import { StorageService } from './storage';
import { checkAddExerciseSafety, getCurrentSafetyContext } from './safetyContext';
import { FullExerciseItem } from '../data/exerciseTypes';
import { formatLocalIsoDate } from '../training-core/dateUtils';
import {
  ExerciseSafetyCandidate,
  ExerciseSafetyDecision,
  evaluateExerciseSafety,
  SafetyUserContext,
} from '../training-core/safetyGuard';
import {
  UnifiedExerciseEntry,
  getUnifiedCatalog,
  isBodyweightOnlyExercise,
  loadFullExerciseCatalog,
  resolveExerciseInUnifiedCatalog,
} from '../training-core/catalog';
import {
  CANONICAL_MUSCLE_KEYS,
  normalizeMuscleKeyPure,
  normalizeMuscleListPure,
} from '../training-core/muscles';
import {
  recommendStartingWeight,
  StartingWeightSnapshot,
} from '../training-core/startingWeight';

export interface GeneratorParams {
  goal: string;
  daysPerWeek: number;
  duration: number;
  experience: string;
  preferredDays: string[];
  location?: string;
  notes?: string;
  age?: number;
  excludedExercises?: string[];
  healthRestrictions?: string[];
  trainingExperienceMonths?: number;
  priorSports?: SportType[];
}

export interface ProposedProgramExercise {
  exerciseId?: string | null;
  name?: string | null;
  targetMuscle?: string | null;
  sets?: unknown;
  reps?: unknown;
  restSeconds?: unknown;
}

export interface UnifiedValidationContext {
  params: GeneratorParams;
  customExercises: FullExerciseItem[];
  availableEquipmentSet: ReadonlySet<string>;
  safetyContextOverride?: SafetyUserContext;
  usedExerciseIds?: ReadonlySet<string>;
  usedExerciseNames?: ReadonlySet<string>;
  programUseCounts?: ReadonlyMap<string, number>;
}

export type ExerciseValidationRejectionReason =
  | 'missing_identifier'
  | 'not_in_catalog'
  | 'id_name_mismatch'
  | 'invalid_catalog_fields'
  | 'duplicate_in_day'
  | 'equipment_unavailable'
  | 'safety_guard_veto'
  | 'invalid_output_fields';

export interface ExerciseValidationResult {
  valid: boolean;
  exercise: ProgramExerciseTemplate | null;
  catalogEntry: UnifiedExerciseEntry | null;
  reason?: ExerciseValidationRejectionReason;
}

export type TrainingEnvironment = 'gym' | 'home' | 'outdoor';
export type ExperienceTier = 'beginner' | 'intermediate' | 'advanced';
export type GoalFocus = 'strength' | 'hypertrophy' | 'endurance' | 'general';

function normalizeNameForSet(name: string): string {
  return name.trim().toLowerCase().replace(/ё/g, 'е');
}

function buildAvailableEquipmentSet(equipmentIds: readonly string[]): Set<string> {
  const result = new Set<string>();
  for (const raw of equipmentIds) {
    if (typeof raw !== 'string') continue;
    const clean = raw.trim().toLowerCase();
    if (clean) {
      result.add(clean);
    }
  }
  return result;
}

export function isEquipmentAvailable(
  requiredEquipment: unknown,
  availableEquipmentSet: ReadonlySet<string>
): boolean {
  if (typeof requiredEquipment !== 'string' || availableEquipmentSet.size === 0) {
    return false;
  }
  const clean = requiredEquipment.trim().toLowerCase();
  if (!clean) {
    return false;
  }

  switch (clean) {
    case 'bodyweight':
      return availableEquipmentSet.has('bodyweight');
    case 'barbell':
      return availableEquipmentSet.has('barbell');
    case 'dumbbells_adjustable':
    case 'dumbbells_fixed':
      return (
        availableEquipmentSet.has('dumbbells_adjustable') ||
        availableEquipmentSet.has('dumbbells_fixed')
      );
    case 'pullup_bar':
      return availableEquipmentSet.has('pullup_bar');
    case 'dip_bars':
      return availableEquipmentSet.has('dip_bars');
    case 'bench':
      return availableEquipmentSet.has('bench');
    case 'gym_machines':
      return availableEquipmentSet.has('gym_machines');
    case 'crossover':
      return (
        availableEquipmentSet.has('crossover') ||
        availableEquipmentSet.has('gym_machines')
      );
    case 'kettlebells':
      return availableEquipmentSet.has('kettlebells');
    case 'resistance_bands':
      return availableEquipmentSet.has('resistance_bands');
    case 'jump_rope':
      return availableEquipmentSet.has('jump_rope');
    case 'other':
      return availableEquipmentSet.has('other');
    default:
      return false;
  }
}

export function parseExperienceTier(experience: string | undefined): ExperienceTier {
  const norm = typeof experience === 'string' ? experience.trim().toLowerCase() : '';
  if (norm.includes('нович') || norm.includes('начина')) {
    return 'beginner';
  }
  if (
    norm.includes('опыт') ||
    norm.includes('продвин') ||
    norm.includes('сложн') ||
    norm.includes('3+')
  ) {
    return 'advanced';
  }
  return 'intermediate';
}

export function parseGoalFocus(goal: string | undefined): GoalFocus {
  const norm = typeof goal === 'string' ? goal.trim().toLowerCase() : '';
  if (norm.includes('сил')) {
    return 'strength';
  }
  if (norm.includes('мышц') || norm.includes('масс') || norm.includes('гипертроф')) {
    return 'hypertrophy';
  }
  if (norm.includes('вынослив') || norm.includes('рельеф') || norm.includes('похуд')) {
    return 'endurance';
  }
  return 'general';
}

export function hasWeightedGymEquipment(availableEquipmentSet: ReadonlySet<string>): boolean {
  return (
    availableEquipmentSet.has('gym_machines') ||
    availableEquipmentSet.has('crossover') ||
    availableEquipmentSet.has('barbell') ||
    availableEquipmentSet.has('dumbbells_adjustable') ||
    availableEquipmentSet.has('dumbbells_fixed')
  );
}

export function resolveTrainingEnvironment(
  location: string | undefined,
  availableEquipmentSet: ReadonlySet<string>
): TrainingEnvironment {
  const norm = typeof location === 'string' ? location.trim().toLowerCase() : '';
  if (norm.includes('зал') || norm === 'gym') {
    return 'gym';
  }
  if (norm.includes('улиц') || norm === 'outdoor') {
    return 'outdoor';
  }
  if (norm.includes('дом') || norm === 'home') {
    return 'home';
  }

  // Если локация не задана явно (значение по умолчанию ''), определяем по наличию зального оборудования
  const hasGymMachines =
    availableEquipmentSet.has('gym_machines') || availableEquipmentSet.has('crossover');
  const hasBarbellSetup =
    availableEquipmentSet.has('barbell') &&
    (availableEquipmentSet.has('bench') ||
      availableEquipmentSet.has('dumbbells_adjustable') ||
      availableEquipmentSet.has('dumbbells_fixed') ||
      availableEquipmentSet.size === 1);

  if (hasGymMachines || hasBarbellSetup) {
    return 'gym';
  }
  return 'home';
}

const CORE_MUSCLE_GROUPS = new Set<MuscleGroup>(['abs', 'obliques', 'lowerback']);

function isPushupOrCalisthenicFloorPattern(entry: UnifiedExerciseEntry): boolean {
  const id = entry.id.toLowerCase();
  const name = entry.name.toLowerCase();
  return (
    id.startsWith('pushups_') ||
    id === 'bodyweight_squats' ||
    id === 'glute_bridge_bodyweight' ||
    id === 'standing_calf_raise_bodyweight' ||
    id === 'single_leg_calf_raise' ||
    id === 'air_punches_speed' ||
    id === 'shadow_boxing_round' ||
    name.includes('отжимания от пола') ||
    name.includes('приседания с собственным весом')
  );
}

export function isSimpleBodyweightExercise(entry: UnifiedExerciseEntry): boolean {
  if (entry.requiredEquipment === 'bodyweight') {
    return true;
  }
  if (
    entry.isBodyweight &&
    entry.requiredEquipment !== 'pullup_bar' &&
    entry.requiredEquipment !== 'gym_machines' &&
    entry.requiredEquipment !== 'dip_bars'
  ) {
    return true;
  }
  return isPushupOrCalisthenicFloorPattern(entry) && entry.requiredEquipment !== 'dip_bars';
}

function isCompoundStrengthType(entry: UnifiedExerciseEntry): boolean {
  const t = (entry.type || '').toLowerCase();
  return t.includes('силов') || t.includes('базов');
}

function isIsolationType(entry: UnifiedExerciseEntry): boolean {
  const t = (entry.type || '').toLowerCase();
  return t.includes('изол');
}

function isFunctionalCardioType(entry: UnifiedExerciseEntry): boolean {
  const t = (entry.type || '').toLowerCase();
  return t.includes('функц');
}

function scoreDifficultyMatch(entryDifficulty: string | undefined, tier: ExperienceTier): number {
  const diff = (entryDifficulty || '').trim().toLowerCase();
  const isBeg = diff.includes('начин') || diff.includes('нович');
  const isAdv = diff.includes('слож') || diff.includes('опыт') || diff.includes('продв');

  if (tier === 'beginner') {
    if (isBeg) return 22;
    if (isAdv) return -28;
    return 6;
  }
  if (tier === 'advanced') {
    if (isAdv) return 18;
    if (isBeg) return -6;
    return 12;
  }
  // intermediate
  if (isAdv) return 6;
  if (isBeg) return 4;
  return 14;
}

export interface CandidateScoringOptions {
  slotIndexForMuscle?: number;
  preferWeightedOnly?: boolean;
  isFallbackLevel?: boolean;
}

function hasSimilarMovementPatternInDay(
  entry: UnifiedExerciseEntry,
  usedExerciseNames?: ReadonlySet<string>
): boolean {
  if (!usedExerciseNames || usedExerciseNames.size === 0) return false;
  const nameNorm = normalizeNameForSet(entry.name);
  const patternStems = [
    'болгарск',
    'румынск',
    'ягодичный мост',
    'армейский жим',
    'жим штанги',
    'жим гантелей',
    'французский жим',
    'подъем ног в висе',
    'подъем коленей в висе',
  ];
  for (const stem of patternStems) {
    if (nameNorm.includes(stem)) {
      for (const used of usedExerciseNames) {
        if (used.includes(stem)) {
          return true;
        }
      }
    }
  }
  return false;
}

/**
 * Оценивает кандидата из каталога с учётом:
 * - условий тренировок (зал vs дом vs улица),
 * - доступного оборудования (штанга/гантели/тренажёры vs домашний инвентарь/свой вес),
 * - цели (сила, гипертрофия, выносливость, ОФП),
 * - уровня подготовки (новичок, средний, опытный),
 * - структуры тренировки (первый/основной слот мышцы vs дополнительный/вариативность между днями).
 */
export function scoreProgramExerciseCandidate(
  entry: UnifiedExerciseEntry,
  requestedMuscle: MuscleGroup,
  ctx: UnifiedValidationContext,
  options?: CandidateScoringOptions
): number {
  const environment = resolveTrainingEnvironment(ctx.params.location, ctx.availableEquipmentSet);
  const tier = parseExperienceTier(ctx.params.experience);
  const goalFocus = parseGoalFocus(ctx.params.goal);
  const hasGymWeights = hasWeightedGymEquipment(ctx.availableEquipmentSet);
  const slotIdxForMuscle = options?.slotIndexForMuscle ?? 0;
  const isPrimaryMuscleSlot = slotIdxForMuscle === 0;
  const isCoreSlot = CORE_MUSCLE_GROUPS.has(requestedMuscle);
  const eq = entry.requiredEquipment;

  let score = 0;

  // 1. Точность попадания в целевую мышечную группу
  if (!options?.isFallbackLevel) {
    if (entry.primaryMuscle === requestedMuscle) {
      score += 24;
    } else {
      // Подгруппа семейства (например chest_upper при запросе chest, front_delts/side_delts при shoulders)
      score += isPrimaryMuscleSlot ? 8 : 18;
    }
  }

  // 2. Оборудование и среда (тренажёрный зал vs дом/улица)
  if (environment === 'gym') {
    const isMajorCompoundMuscle =
      requestedMuscle === 'chest' ||
      requestedMuscle === 'lats' ||
      requestedMuscle === 'quads' ||
      requestedMuscle === 'hamstrings' ||
      requestedMuscle === 'glutes';

    if (eq === 'barbell') {
      if (goalFocus === 'strength') {
        score += tier === 'beginner' ? 115 : 148;
      } else if (goalFocus === 'hypertrophy') {
        score += tier === 'beginner' ? 105 : isMajorCompoundMuscle ? 139 : 126;
      } else if (goalFocus === 'endurance') {
        score += 102;
      } else {
        score += tier === 'beginner' ? 102 : 126;
      }
    } else if (eq === 'dumbbells_adjustable' || eq === 'dumbbells_fixed') {
      if (isPushupOrCalisthenicFloorPattern(entry) || entry.isBodyweight) {
        // Отжимания с упором на гантели / с доп. весом не должны вытеснять жимы штанги/гантелей/в тренажёре
        score += isPrimaryMuscleSlot && hasGymWeights ? -30 : 25;
      } else if (goalFocus === 'strength') {
        score += 122;
      } else if (goalFocus === 'hypertrophy') {
        score += isMajorCompoundMuscle ? 128 : 132;
      } else {
        score += 118;
      }
    } else if (eq === 'gym_machines' || eq === 'crossover') {
      // Включая гиперэкстензию в тренажёре для поясницы
      if (goalFocus === 'strength') {
        score += tier === 'beginner' ? 124 : 112;
      } else if (goalFocus === 'hypertrophy') {
        score += tier === 'beginner' ? 130 : 124;
      } else {
        score += tier === 'beginner' ? 128 : 118;
      }
    } else if (eq === 'kettlebells') {
      score += 95;
    } else if (eq === 'bench') {
      score += entry.isBodyweight ? 35 : 92;
    } else if (eq === 'pullup_bar') {
      if (isCoreSlot) {
        score += tier === 'beginner' ? 85 : 108;
      } else {
        // В зале турник полезен (особенно как доп. упражнение или для среднего/опытного уровня), но новичку и на силу чаще лучше тяга блока/штанги
        if (tier === 'beginner') {
          score += 55;
        } else if (isPrimaryMuscleSlot) {
          score += goalFocus === 'strength' ? 92 : 102;
        } else {
          score += 112;
        }
      }
    } else if (eq === 'dip_bars') {
      score += isPrimaryMuscleSlot ? 75 : 95;
    } else if (eq === 'resistance_bands') {
      score += isPrimaryMuscleSlot ? 35 : 55;
    } else if (eq === 'jump_rope') {
      score += goalFocus === 'endurance' ? 60 : 20;
    } else if (eq === 'bodyweight') {
      if (isCoreSlot) {
        // Для пресса/кора упражнения с собственным весом (скручивания, планка) органично допустимы и в зале
        score += isPrimaryMuscleSlot ? 65 : 85;
      } else if (hasGymWeights) {
        // Простые домашние упражнения не должны заменять штангу/гантели/тренажёры в основном слоте зала,
        // но остаются доступными без запрета, если всё остальное заблокировано или как доп. опция
        score += isPrimaryMuscleSlot ? -120 : -45;
      } else {
        score += 40;
      }
    }

    if (options?.preferWeightedOnly && isSimpleBodyweightExercise(entry) && !isCoreSlot) {
      score -= 150;
    }
  } else {
    // Дом или улица: работаем строго с доступным домашним инвентарём и собственным весом
    if (eq === 'dumbbells_adjustable' || eq === 'dumbbells_fixed') {
      if (isPushupOrCalisthenicFloorPattern(entry) || entry.isBodyweight) {
        score += 55;
      } else {
        score += goalFocus === 'strength' || goalFocus === 'hypertrophy' ? 115 : 90;
      }
    } else if (eq === 'barbell') {
      score += goalFocus === 'strength' || goalFocus === 'hypertrophy' ? 118 : 92;
    } else if (eq === 'kettlebells') {
      score += 95;
    } else if (eq === 'pullup_bar') {
      score += tier === 'beginner' ? 70 : 102;
    } else if (eq === 'dip_bars') {
      score += tier === 'beginner' ? 65 : 92;
    } else if (eq === 'resistance_bands') {
      score += tier === 'beginner' ? 88 : 80;
    } else if (eq === 'bench') {
      score += 78;
    } else if (eq === 'gym_machines' || eq === 'crossover') {
      // Если пользователь дома, но в инвентаре случайно отмечен тренажёр, не ставим его выше homeFriendly-снарядов
      score += entry.homeFriendly ? 80 : 40;
    } else if (eq === 'bodyweight') {
      if (goalFocus === 'endurance' || goalFocus === 'general') {
        score += 78;
      } else if (tier === 'beginner') {
        score += 72;
      } else {
        score += 58;
      }
    } else if (eq === 'jump_rope') {
      score += goalFocus === 'endurance' ? 85 : 30;
    }

    if (entry.homeFriendly) {
      score += 12;
    }
  }

  // 3. Базовый / силовой характер упражнения vs изоляция vs кардио-функционал
  if (isPrimaryMuscleSlot) {
    if (isCompoundStrengthType(entry)) {
      score += goalFocus === 'strength' ? 32 : 22;
    } else if (isIsolationType(entry)) {
      // Для мелких мышечных групп (бицепс, трицепс, задние дельты, икры) изоляция абсолютно естественна
      const smallMuscles = new Set<MuscleGroup>([
        'biceps',
        'triceps',
        'rear_delts',
        'rearDelts',
        'calves',
        'abs',
        'forearms',
      ]);
      score += smallMuscles.has(requestedMuscle) ? 10 : -14;
    } else if (isFunctionalCardioType(entry)) {
      score += isCoreSlot ? -8 : -18;
    } else {
      // 'С собственным весом'
      score += eq === 'bodyweight' ? 12 : isCoreSlot ? 10 : 0;
    }
  } else {
    // Второй/дополнительный слот той же мышцы в этот день:
    // Для спины (lats) и ног (quads) вторая тяга/базовое движение ценнее пуловера; для груди/плеч поощряем изоляцию/другой угол
    if (requestedMuscle === 'lats' || requestedMuscle === 'quads') {
      if (isCompoundStrengthType(entry)) {
        score += 14;
      }
    } else if (isIsolationType(entry) || entry.primaryMuscle !== requestedMuscle) {
      score += 18;
    }
  }

  // 4. Соответствие уровню подготовки
  score += scoreDifficultyMatch(entry.difficulty, tier);

  // 5. Тонкая коррекция под цель и паттерны (без хардкодных запретов)
  if (
    isPrimaryMuscleSlot &&
    requestedMuscle === 'chest' &&
    entry.id === 'barbell_bench_press_close_grip'
  ) {
    score -= 18; // Для основного жима груди плоский жим предпочтительнее узкого хвата (узкий хорош для трицепса)
  }
  if (
    isPrimaryMuscleSlot &&
    requestedMuscle === 'quads' &&
    entry.id === 'barbell_back_squats' &&
    tier !== 'beginner'
  ) {
    score += 18; // Классические приседания со штангой выше специализированных пауз-приседаний
  }
  if (
    requestedMuscle === 'calves' &&
    (entry.id === 'standing_calf_raise_bodyweight' ||
      entry.id === 'standing_machine_calf_raise' ||
      entry.id === 'standing_calf_raise_dumbbells')
  ) {
    score += 18; // Целевые подъёмы на носки выше бега/прыжков на месте для слота икр
  }
  if (entry.id === 'pushups_classic') {
    score += 24; // Предпочитаем канонический ключ классических отжиманий при равных домашних условиях
  }
  if (entry.id === 'bodyweight_squats') {
    score += 18; // Базовые приседания с собственным весом выше боковых выпадов для основного слота ног дома
  }

  // 6. Не дублируем один и тот же двигательный паттерн в рамках одного дня (например болгарские приседания дважды)
  if (hasSimilarMovementPatternInDay(entry, ctx.usedExerciseNames)) {
    score -= 60;
  }

  // 7. Вариативность между днями одной программы
  if (ctx.programUseCounts) {
    const usedCount = ctx.programUseCounts.get(entry.id) || 0;
    if (usedCount > 0) {
      score -= usedCount * 35;
    }
  }

  return score;
}

function sortCandidatesByScore(
  candidates: readonly UnifiedExerciseEntry[],
  requestedMuscle: MuscleGroup,
  ctx: UnifiedValidationContext,
  options?: CandidateScoringOptions
): UnifiedExerciseEntry[] {
  return candidates
    .map((entry, idx) => ({
      entry,
      idx,
      score: scoreProgramExerciseCandidate(entry, requestedMuscle, ctx, options),
    }))
    .sort((a, b) => {
      if (b.score !== a.score) return b.score - a.score;
      return a.idx - b.idx;
    })
    .map((item) => item.entry);
}

function resolveEffectiveGeneratorParams(params: GeneratorParams): GeneratorParams {
  const userParams = StorageService.getUserParameters();
  const rawParamLocation = typeof params.location === 'string' ? params.location.trim() : '';
  const rawUserLocation = typeof userParams.location === 'string' ? userParams.location.trim() : '';
  const resolvedLocation = rawParamLocation || rawUserLocation;

  const rawParamExperience =
    typeof params.experience === 'string' ? params.experience.trim() : '';
  const rawUserExperience =
    typeof userParams.level === 'string' ? userParams.level.trim() : '';
  const resolvedExperience = rawParamExperience || rawUserExperience || 'Средний';

  const resolvedGoal =
    typeof params.goal === 'string' && params.goal.trim() !== ''
      ? params.goal.trim()
      : 'Общая физическая подготовка';

  return {
    ...params,
    goal: resolvedGoal,
    location: resolvedLocation,
    experience: resolvedExperience,
  };
}

function hasSafetyOverrides(params: GeneratorParams): boolean {
  return (
    params.age !== undefined ||
    params.excludedExercises !== undefined ||
    params.healthRestrictions !== undefined
  );
}

function buildGeneratorSafetyContext(params: GeneratorParams): SafetyUserContext {
  const liveCtx = getCurrentSafetyContext();
  return {
    age: params.age !== undefined ? params.age : liveCtx.age,
    excludedExercises:
      params.excludedExercises !== undefined ? params.excludedExercises : liveCtx.excludedExercises,
    healthRestrictions:
      params.healthRestrictions !== undefined
        ? params.healthRestrictions
        : liveCtx.healthRestrictions,
    generalPainLevel: liveCtx.generalPainLevel,
    painByMuscle: liveCtx.painByMuscle,
    daysSinceLastSession: liveCtx.daysSinceLastSession,
    hadRepDropRecently: liveCtx.hadRepDropRecently,
  };
}

function evaluateGeneratorExerciseSafety(
  candidate: ExerciseSafetyCandidate,
  params: GeneratorParams,
  safetyContextOverride?: SafetyUserContext
): ExerciseSafetyDecision {
  if (!hasSafetyOverrides(params) && !safetyContextOverride) {
    return checkAddExerciseSafety(candidate);
  }
  const ctx = safetyContextOverride || buildGeneratorSafetyContext(params);
  return evaluateExerciseSafety(candidate, ctx);
}

function parsePositiveIntInRange(value: unknown, min: number, max: number): number | null {
  if (value === undefined || value === null || value === '') return null;
  const num = Number(value);
  if (!Number.isFinite(num)) return null;
  const rounded = Math.round(num);
  if (rounded < min || rounded > max) return null;
  return rounded;
}

function isValidCatalogEntryFields(entry: UnifiedExerciseEntry): boolean {
  if (!entry || typeof entry.id !== 'string' || !entry.id.trim()) return false;
  if (typeof entry.name !== 'string' || !entry.name.trim()) return false;
  if (!CANONICAL_MUSCLE_KEYS.has(entry.primaryMuscle)) return false;
  if (typeof entry.isBodyweight !== 'boolean') return false;
  if (typeof entry.requiredEquipment !== 'string' || !entry.requiredEquipment.trim()) return false;
  if (!Number.isFinite(entry.defaultSets) || entry.defaultSets < 1) return false;
  if (!Number.isFinite(entry.defaultReps) || entry.defaultReps < 1) return false;
  if (!Number.isFinite(entry.defaultRestSeconds) || entry.defaultRestSeconds < 0) return false;
  return true;
}

function isValidTemplateFields(template: ProgramExerciseTemplate): boolean {
  if (!template.exerciseId || !template.exerciseId.trim()) return false;
  if (!template.name || !template.name.trim()) return false;
  if (!CANONICAL_MUSCLE_KEYS.has(template.targetMuscle)) return false;
  if (typeof template.isBodyweight !== 'boolean') return false;
  if (typeof template.requiredEquipment !== 'string' || !template.requiredEquipment.trim()) {
    return false;
  }
  if (!Number.isFinite(template.sets) || template.sets < 1) return false;
  if (!Number.isFinite(template.reps) || template.reps < 1) return false;
  if (!Number.isFinite(template.targetWeight) || template.targetWeight < 0) return false;
  if (!Number.isFinite(template.restSeconds) || template.restSeconds < 0) return false;
  if (typeof template.technique !== 'string' || !template.technique.trim()) return false;
  return true;
}

/**
 * Единый конвейер проверки кандидата упражнения для AI-пути, локальной генерации и резервного подбора:
 * 1) Подтверждённый поиск в каталоге (exact ID или однозначное имя)
 * 2) Проверка целостности полей каталога
 * 3) Проверка доступности оборудования пользователя (requiredEquipment)
 * 4) Проверка Safety Guard (checkAddExerciseSafety / evaluateExerciseSafety)
 * 5) Формирование и проверка валидности полей итогового упражнения
 */
export function validateProgramExerciseCandidate(
  proposed: ProposedProgramExercise,
  ctx: UnifiedValidationContext
): ExerciseValidationResult {
  const rawId = typeof proposed.exerciseId === 'string' ? proposed.exerciseId.trim() : '';
  const rawName = typeof proposed.name === 'string' ? proposed.name.trim() : '';
  if (!rawId && !rawName) {
    return { valid: false, exercise: null, catalogEntry: null, reason: 'missing_identifier' };
  }

  const lookup = resolveExerciseInUnifiedCatalog(
    rawId || null,
    rawName || null,
    ctx.customExercises,
    proposed.targetMuscle
  );
  if (!lookup.entry) {
    return { valid: false, exercise: null, catalogEntry: null, reason: 'not_in_catalog' };
  }

  const entry = lookup.entry;

  // Если переданы и ID, и имя, и имя однозначно указывает на другое упражнение — не принимаем конфликтную пару
  if (lookup.status === 'exact_id' && rawName) {
    const nameLookup = resolveExerciseInUnifiedCatalog(
      null,
      rawName,
      ctx.customExercises,
      proposed.targetMuscle
    );
    if (nameLookup.entry && nameLookup.entry.id !== entry.id) {
      return { valid: false, exercise: null, catalogEntry: null, reason: 'id_name_mismatch' };
    }
  }

  if (!isValidCatalogEntryFields(entry)) {
    return {
      valid: false,
      exercise: null,
      catalogEntry: entry,
      reason: 'invalid_catalog_fields',
    };
  }

  const normalizedEntryName = normalizeNameForSet(entry.name);
  if (ctx.usedExerciseIds?.has(entry.id) || ctx.usedExerciseNames?.has(normalizedEntryName)) {
    return { valid: false, exercise: null, catalogEntry: entry, reason: 'duplicate_in_day' };
  }

  if (!isEquipmentAvailable(entry.requiredEquipment, ctx.availableEquipmentSet)) {
    return {
      valid: false,
      exercise: null,
      catalogEntry: entry,
      reason: 'equipment_unavailable',
    };
  }

  const safetyDecision = evaluateGeneratorExerciseSafety(
    {
      exerciseId: entry.id,
      name: entry.name,
      targetMuscle: entry.primaryMuscle,
      secondaryMuscles: entry.secondaryMuscles,
      requiredEquipment: entry.requiredEquipment,
      isBodyweight: entry.isBodyweight,
    },
    ctx.params,
    ctx.safetyContextOverride
  );
  if (!safetyDecision.allowed) {
    return {
      valid: false,
      exercise: null,
      catalogEntry: entry,
      reason: 'safety_guard_veto',
    };
  }

  const sets = parsePositiveIntInRange(proposed.sets, 1, 20) ?? Math.round(entry.defaultSets);
  const reps = parsePositiveIntInRange(proposed.reps, 1, 200) ?? Math.round(entry.defaultReps);
  const restSeconds =
    parsePositiveIntInRange(proposed.restSeconds, 0, 600) ?? Math.round(entry.defaultRestSeconds);
  const technique =
    typeof entry.technique === 'string' && entry.technique.trim()
      ? entry.technique.trim()
      : 'Выполняйте в контролируемом темпе с правильной осанкой.';

  const template: ProgramExerciseTemplate = {
    exerciseId: entry.id,
    name: entry.name,
    targetMuscle: entry.primaryMuscle,
    secondaryMuscles: entry.secondaryMuscles,
    isBodyweight: entry.isBodyweight,
    requiredEquipment: entry.requiredEquipment,
    sets,
    reps,
    targetWeight: 0,
    targetWeightOrigin: 'none',
    restSeconds,
    technique,
  };

  if (!isValidTemplateFields(template)) {
    return {
      valid: false,
      exercise: null,
      catalogEntry: entry,
      reason: 'invalid_output_fields',
    };
  }

  return {
    valid: true,
    exercise: template,
    catalogEntry: entry,
  };
}

const MUSCLE_FAMILY_EXPANSION: Partial<Record<MuscleGroup, MuscleGroup[]>> = {
  chest: ['chest', 'chest_upper', 'chest_mid', 'chest_lower'],
  shoulders: ['shoulders', 'front_delts', 'side_delts'],
  quads: ['quads', 'quads_rectus', 'quads_lateralis', 'quads_medialis'],
  traps: ['traps', 'traps_upper', 'traps_mid', 'traps_lower'],
};

function computeSlotProgramming(
  entry: UnifiedExerciseEntry,
  params: GeneratorParams,
  preferredVolume?: { sets?: unknown; reps?: unknown; restSeconds?: unknown }
): { sets: number; reps: number; restSeconds: number } {
  if (
    preferredVolume &&
    (preferredVolume.sets !== undefined ||
      preferredVolume.reps !== undefined ||
      preferredVolume.restSeconds !== undefined)
  ) {
    return {
      sets: parsePositiveIntInRange(preferredVolume.sets, 1, 20) ?? entry.defaultSets,
      reps: parsePositiveIntInRange(preferredVolume.reps, 1, 200) ?? entry.defaultReps,
      restSeconds:
        parsePositiveIntInRange(preferredVolume.restSeconds, 0, 600) ?? entry.defaultRestSeconds,
    };
  }

  const effectiveAge =
    typeof params.age === 'number' && Number.isFinite(params.age) ? params.age : 0;
  const goalFocus = parseGoalFocus(params.goal);
  const tier = parseExperienceTier(params.experience);
  const isCompound = isCompoundStrengthType(entry);

  if (goalFocus === 'strength') {
    if (isCompound) {
      return {
        sets: tier === 'beginner' ? 3 : 4,
        reps: effectiveAge > 50 ? 8 : 6,
        restSeconds: 120,
      };
    }
    return {
      sets: 3,
      reps: effectiveAge > 50 ? 10 : 8,
      restSeconds: 90,
    };
  }

  if (goalFocus === 'endurance') {
    return {
      sets: 3,
      reps: 15,
      restSeconds: 45,
    };
  }

  if (goalFocus === 'hypertrophy') {
    return {
      sets: isCompound && tier !== 'beginner' ? 4 : entry.defaultSets || 3,
      reps: isCompound ? 10 : 12,
      restSeconds: isCompound ? 90 : 60,
    };
  }

  return {
    sets: entry.defaultSets || 3,
    reps: entry.defaultReps || 10,
    restSeconds: entry.defaultRestSeconds || 75,
  };
}

/**
 * Единый подбор и резервный подбор (`safeFallbackCandidates`) по группе мышц:
 * 1) Основной подбор — упражнения каталога с primaryMuscle из требуемой группы/семейства,
 *    отранжированные по условиям тренировок (зал/дом), оборудованию, цели, уровню и структуре дня.
 * 2) Резервный подбор (`safeFallbackCandidates`) — упражнения каталога с совпадением в secondaryMuscles
 *    или из списка альтернатив основных кандидатов, также отранжированные по релевантности.
 * Оба уровня ОБЯЗАТЕЛЬНО проходят единый конвейер `validateProgramExerciseCandidate`
 * (каталог + оборудование + Safety Guard + валидность полей).
 */
function pickValidatedExerciseForMuscle(
  requestedMuscle: MuscleGroup | string,
  catalog: readonly UnifiedExerciseEntry[],
  ctx: UnifiedValidationContext,
  preferredVolume?: { sets?: unknown; reps?: unknown; restSeconds?: unknown },
  scoringOptions?: CandidateScoringOptions
): ProgramExerciseTemplate | null {
  const normMuscle = normalizeMuscleKeyPure(requestedMuscle);
  if (!normMuscle) return null;

  const primaryTargets = new Set<MuscleGroup>(
    MUSCLE_FAMILY_EXPANSION[normMuscle] || [normMuscle]
  );

  // Уровень 1: основная целевая мышца с учётом ранжирования по условиям и оборудованию
  const primaryCandidates = catalog.filter((entry) => primaryTargets.has(entry.primaryMuscle));
  const rankedPrimary = sortCandidatesByScore(primaryCandidates, normMuscle, ctx, {
    ...scoringOptions,
    isFallbackLevel: false,
  });
  for (const candidate of rankedPrimary) {
    const programming = computeSlotProgramming(candidate, ctx.params, preferredVolume);
    const res = validateProgramExerciseCandidate(
      {
        exerciseId: candidate.id,
        name: candidate.name,
        targetMuscle: candidate.primaryMuscle,
        ...programming,
      },
      ctx
    );
    if (res.valid && res.exercise) {
      return res.exercise;
    }
  }

  // Уровень 2: резервный подбор (`safeFallbackCandidates`) — строго из каталога,
  // без обхода проверки оборудования и Safety Guard
  const alternativeHints = new Set<string>();
  for (const primary of primaryCandidates) {
    for (const alt of primary.alternatives || []) {
      const cleanAlt = alt.trim();
      if (cleanAlt) alternativeHints.add(cleanAlt);
    }
  }

  const safeFallbackCandidates = catalog.filter((entry) => {
    if (primaryTargets.has(entry.primaryMuscle)) return false;
    const matchesSecondary = entry.secondaryMuscles.some((m) => primaryTargets.has(m));
    const matchesAlternative =
      alternativeHints.has(entry.id) || alternativeHints.has(entry.name);
    return matchesSecondary || matchesAlternative;
  });

  const rankedFallbacks = sortCandidatesByScore(safeFallbackCandidates, normMuscle, ctx, {
    ...scoringOptions,
    isFallbackLevel: true,
  });

  for (const fallback of rankedFallbacks) {
    const programming = computeSlotProgramming(fallback, ctx.params, preferredVolume);
    const res = validateProgramExerciseCandidate(
      {
        exerciseId: fallback.id,
        name: fallback.name,
        targetMuscle: fallback.primaryMuscle,
        ...programming,
      },
      ctx
    );
    if (res.valid && res.exercise) {
      return res.exercise;
    }
  }

  return null;
}

function createNoSuitableExercisesError(
  availableEquipmentSet: ReadonlySet<string>,
  sourceLabel?: 'ai' | 'local'
): Error {
  if (availableEquipmentSet.size === 0) {
    return new Error(
      'Не удалось составить программу: не указан доступный инвентарь. Выберите хотя бы один тип оборудования в разделе «Мой инвентарь».'
    );
  }
  if (sourceLabel === 'ai') {
    return new Error(
      'Не удалось составить программу: предложенные ИИ упражнения не подтверждены в каталоге либо не подходят под текущий инвентарь и ограничения безопасности (Safety Guard).'
    );
  }
  return new Error(
    'Не удалось составить программу: для выбранного инвентаря и ограничений безопасности (Safety Guard) не найдено подходящих упражнений в каталоге.'
  );
}

export async function generateWorkoutProgram(
  params: GeneratorParams
): Promise<{ program: WorkoutProgram; source: 'ai' | 'algorithmic'; message?: string }> {
  const equipmentItems = StorageService.getEquipmentList();
  const availableEquipmentIds = equipmentItems
    .filter((e) => e.selected || e.owned)
    .map((e) => e.id);
  const availableEquipmentSet = buildAvailableEquipmentSet(availableEquipmentIds);

  await loadFullExerciseCatalog();
  const userParams = StorageService.getUserParameters();
  const profile = StorageService.getProfile();
  const customExercises = StorageService.getCustomExercises();
  const catalog = getUnifiedCatalog(customExercises);

  const effectiveParams = resolveEffectiveGeneratorParams(params);

  // Данные для запроса в AI backend (локальная проверка Safety Guard при этом использует единый конвейер)
  const requestPayloadParams: GeneratorParams = {
    ...effectiveParams,
    age: params.age !== undefined ? params.age : profile.age,
    excludedExercises:
      params.excludedExercises !== undefined
        ? params.excludedExercises
        : userParams.excludedExercises || [],
    healthRestrictions:
      params.healthRestrictions !== undefined
        ? params.healthRestrictions
        : userParams.healthRestrictions || [],
  };

  const safetyContextOverride = hasSafetyOverrides(effectiveParams)
    ? buildGeneratorSafetyContext(effectiveParams)
    : undefined;

  let aiResponseData: any = null;
  try {
    const res = await fetch('/api/generate-program', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        ...requestPayloadParams,
        availableEquipmentIds,
      }),
    });

    if (res.ok) {
      const data = await res.json();
      if (data?.success && data?.program && Array.isArray(data.program.workouts)) {
        aiResponseData = data.program;
      }
    }
  } catch (err) {
    console.warn('Backend AI generation unavailable, using smart algorithmic generator:', err);
  }

  if (aiResponseData) {
    const baseTimestamp = Date.now();
    const environment = resolveTrainingEnvironment(
      effectiveParams.location,
      availableEquipmentSet
    );
    const hasGymGear = hasWeightedGymEquipment(availableEquipmentSet);

    const rawWorkouts: ProgramWorkoutDay[] = aiResponseData.workouts.map(
      (w: any, idx: number) => {
        const validatedEntries: Array<{
          exercise: ProgramExerciseTemplate;
          catalogEntry: UnifiedExerciseEntry;
          rawSets: unknown;
          rawReps: unknown;
          rawRest: unknown;
        }> = [];
        const usedIds = new Set<string>();
        const usedNames = new Set<string>();

        const validationCtx: UnifiedValidationContext = {
          params: effectiveParams,
          customExercises,
          availableEquipmentSet,
          safetyContextOverride,
          usedExerciseIds: usedIds,
          usedExerciseNames: usedNames,
        };

        for (const ex of w?.exercises || []) {
          const check = validateProgramExerciseCandidate(
            {
              exerciseId: ex?.exerciseId,
              name: ex?.name,
              targetMuscle: ex?.targetMuscle,
              sets: ex?.sets,
              reps: ex?.reps,
              restSeconds: ex?.restSeconds,
            },
            validationCtx
          );

          if (check.valid && check.exercise && check.catalogEntry) {
            if (check.exercise.exerciseId) {
              usedIds.add(check.exercise.exerciseId);
            }
            usedNames.add(normalizeNameForSet(check.exercise.name));
            validatedEntries.push({
              exercise: check.exercise,
              catalogEntry: check.catalogEntry,
              rawSets: ex?.sets,
              rawReps: ex?.reps,
              rawRest: ex?.restSeconds,
            });
            continue;
          }

          // Замена выполняется только если предложенное упражнение подтверждено в каталоге,
          // но отклонено из-за оборудования или Safety Guard. Вымышленные названия вне каталога не подменяются.
          if (
            check.catalogEntry &&
            (check.reason === 'equipment_unavailable' || check.reason === 'safety_guard_veto')
          ) {
            const replacement = pickValidatedExerciseForMuscle(
              check.catalogEntry.primaryMuscle,
              catalog,
              validationCtx,
              {
                sets: ex?.sets,
                reps: ex?.reps,
                restSeconds: ex?.restSeconds,
              }
            );
            if (replacement) {
              if (replacement.exerciseId) {
                usedIds.add(replacement.exerciseId);
              }
              usedNames.add(normalizeNameForSet(replacement.name));
              const replacementEntry =
                catalog.find((c) => c.id === replacement.exerciseId) || check.catalogEntry;
              validatedEntries.push({
                exercise: replacement,
                catalogEntry: replacementEntry,
                rawSets: ex?.sets,
                rawReps: ex?.reps,
                rawRest: ex?.restSeconds,
              });
            }
          }
        }

        // Если тренировка проходит в тренажёрном зале с доступным силовым инвентарём,
        // а AI предложил простое домашнее упражнение (например, отжимания от пола) ВМЕСТО полноценного
        // упражнения на ту же группу мышц (и другого силового упражнения на эту группу в дне нет),
        // заменяем его на приоритетное зальное упражнение при наличии безопасного кандидата.
        const sanitizedExercises: ProgramExerciseTemplate[] = validatedEntries.map((item, itemIdx) => {
          if (
            environment === 'gym' &&
            hasGymGear &&
            isSimpleBodyweightExercise(item.catalogEntry) &&
            !CORE_MUSCLE_GROUPS.has(item.catalogEntry.primaryMuscle)
          ) {
            const hasWeightedSiblingInSameMuscle = validatedEntries.some(
              (other, otherIdx) =>
                otherIdx !== itemIdx &&
                other.catalogEntry.primaryMuscle === item.catalogEntry.primaryMuscle &&
                !isSimpleBodyweightExercise(other.catalogEntry)
            );
            if (!hasWeightedSiblingInSameMuscle) {
              const upgraded = pickValidatedExerciseForMuscle(
                item.catalogEntry.primaryMuscle,
                catalog,
                validationCtx,
                {
                  sets: item.rawSets,
                  reps: item.rawReps,
                  restSeconds: item.rawRest,
                },
                { preferWeightedOnly: true }
              );
              if (
                upgraded &&
                upgraded.exerciseId !== item.exercise.exerciseId &&
                upgraded.requiredEquipment !== 'bodyweight'
              ) {
                if (upgraded.exerciseId) {
                  usedIds.add(upgraded.exerciseId);
                }
                usedNames.add(normalizeNameForSet(upgraded.name));
                return upgraded;
              }
            }
          }
          return item.exercise;
        });

        const normalizedGroups = normalizeMuscleListPure(w?.targetMuscleGroups);
        const derivedGroups = Array.from(
          new Set(sanitizedExercises.map((e) => e.targetMuscle))
        ) as MuscleGroup[];

        return {
          id: `w_gen_${idx}_${baseTimestamp}`,
          dayName: w?.dayName || `День ${idx + 1}`,
          targetMuscleGroups:
            normalizedGroups.length > 0 ? normalizedGroups : derivedGroups,
          estimatedDuration: Number(w?.estimatedDuration) || effectiveParams.duration,
          exercises: sanitizedExercises,
        };
      }
    );

    const validWorkouts = rawWorkouts.filter((day) => day.exercises.length > 0);
    if (validWorkouts.length === 0) {
      throw createNoSuitableExercisesError(availableEquipmentSet, 'ai');
    }

    const weightedWorkouts = applyStartingWeightsToWorkouts(
      validWorkouts,
      effectiveParams,
      safetyContextOverride
    );

    const fullProgram: WorkoutProgram = {
      id: `prog_ai_${baseTimestamp}`,
      name: aiResponseData.name || `${effectiveParams.goal}: ${effectiveParams.daysPerWeek} дня`,
      description:
        aiResponseData.description ||
        'Индивидуальная программа с учетом вашего инвентаря и ограничений',
      goal: effectiveParams.goal,
      daysPerWeek: weightedWorkouts.length,
      workouts: weightedWorkouts,
      isCustom: true,
      createdAt: formatLocalIsoDate(new Date()),
    };

    return { program: fullProgram, source: 'ai' };
  }

  // Надёжный локальный алгоритмический генератор с тем же единым конвейером проверки
  const localProgram = generateLocalTemplateProgram(effectiveParams, availableEquipmentIds);
  return {
    program: localProgram,
    source: 'algorithmic',
    message:
      'Программа успешно составлена из реальных упражнений каталога строго с учетом выбранного инвентаря и ограничений.',
  };
}

export function generateLocalTemplateProgram(
  params: GeneratorParams,
  availableEquipmentIds?: string[]
): WorkoutProgram {
  const effectiveParams = resolveEffectiveGeneratorParams(params);
  const { goal, daysPerWeek, duration, experience } = effectiveParams;

  const customExercises = StorageService.getCustomExercises();
  const catalog = getUnifiedCatalog(customExercises);

  const rawEquipmentIds =
    availableEquipmentIds !== undefined
      ? availableEquipmentIds
      : StorageService.getEquipmentList()
          .filter((e) => e.selected || e.owned)
          .map((e) => e.id);
  const availableEquipmentSet = buildAvailableEquipmentSet(rawEquipmentIds);
  const safetyContextOverride = hasSafetyOverrides(effectiveParams)
    ? buildGeneratorSafetyContext(effectiveParams)
    : undefined;

  const programUseCounts = new Map<string, number>();

  const buildDayExercises = (muscleSlots: Array<MuscleGroup | string>): ProgramExerciseTemplate[] => {
    const result: ProgramExerciseTemplate[] = [];
    const usedIds = new Set<string>();
    const usedNames = new Set<string>();
    const slotCountsByMuscle = new Map<string, number>();

    const ctx: UnifiedValidationContext = {
      params: effectiveParams,
      customExercises,
      availableEquipmentSet,
      safetyContextOverride,
      usedExerciseIds: usedIds,
      usedExerciseNames: usedNames,
      programUseCounts,
    };

    for (const slot of muscleSlots) {
      const normSlot = normalizeMuscleKeyPure(slot) || String(slot);
      const slotIndexForMuscle = slotCountsByMuscle.get(normSlot) || 0;
      const picked = pickValidatedExerciseForMuscle(slot, catalog, ctx, undefined, {
        slotIndexForMuscle,
      });
      if (picked) {
        if (picked.exerciseId) {
          usedIds.add(picked.exerciseId);
          programUseCounts.set(picked.exerciseId, (programUseCounts.get(picked.exerciseId) || 0) + 1);
        }
        usedNames.add(normalizeNameForSet(picked.name));
        slotCountsByMuscle.set(normSlot, slotIndexForMuscle + 1);
        result.push(picked);
      }
    }
    return result;
  };

  const baseTimestamp = Date.now();
  let rawWorkouts: ProgramWorkoutDay[] = [];
  const safeDuration = Number(duration) || 60;

  if (daysPerWeek === 2) {
    const upperSlots: MuscleGroup[] =
      safeDuration >= 75
        ? ['chest', 'lats', 'shoulders', 'biceps', 'triceps', 'rear_delts']
        : ['chest', 'lats', 'shoulders', 'biceps', 'triceps'];
    const lowerSlots: MuscleGroup[] =
      safeDuration >= 60
        ? ['quads', 'hamstrings', 'glutes', 'calves', 'abs']
        : ['quads', 'hamstrings', 'calves', 'abs'];

    rawWorkouts = [
      {
        id: `w_gen_u_${baseTimestamp}`,
        dayName: 'День 1: Верх тела (Грудь, Спина, Плечи, Руки)',
        targetMuscleGroups: Array.from(new Set(upperSlots)),
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(upperSlots),
      },
      {
        id: `w_gen_l_${baseTimestamp}`,
        dayName: 'День 2: Низ тела и Кор (Квадрицепсы, Бедра, Пресс)',
        targetMuscleGroups: Array.from(new Set(lowerSlots)),
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(lowerSlots),
      },
    ];
  } else if (daysPerWeek === 3) {
    const pushSlots: MuscleGroup[] =
      safeDuration >= 75
        ? ['chest', 'chest', 'shoulders', 'shoulders', 'triceps', 'abs']
        : safeDuration >= 60
        ? ['chest', 'chest', 'shoulders', 'triceps', 'abs']
        : ['chest', 'shoulders', 'triceps', 'abs'];
    const pullSlots: MuscleGroup[] =
      safeDuration >= 75
        ? ['lats', 'lats', 'rear_delts', 'traps', 'biceps']
        : safeDuration >= 60
        ? ['lats', 'lats', 'rear_delts', 'biceps']
        : ['lats', 'rear_delts', 'biceps'];
    const legsSlots: MuscleGroup[] =
      safeDuration >= 75
        ? ['quads', 'quads', 'hamstrings', 'glutes', 'calves', 'abs']
        : safeDuration >= 60
        ? ['quads', 'hamstrings', 'glutes', 'calves', 'abs']
        : ['quads', 'hamstrings', 'calves', 'abs'];

    rawWorkouts = [
      {
        id: `w_gen_push_${baseTimestamp}`,
        dayName: 'День 1: Push (Грудь, Плечи, Трицепс)',
        targetMuscleGroups: ['chest', 'shoulders', 'triceps'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(pushSlots),
      },
      {
        id: `w_gen_pull_${baseTimestamp}`,
        dayName: 'День 2: Pull (Спина, Задние дельты, Бицепс)',
        targetMuscleGroups: ['lats', 'rear_delts', 'biceps'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(pullSlots),
      },
      {
        id: `w_gen_legs_${baseTimestamp}`,
        dayName: 'День 3: Legs (Квадрицепсы, Бедра, Икры)',
        targetMuscleGroups: ['quads', 'hamstrings', 'calves'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(legsSlots),
      },
    ];
  } else if (daysPerWeek === 4) {
    const u1Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['chest', 'lats', 'chest', 'lats', 'shoulders']
        : ['chest', 'lats', 'shoulders'];
    const l1Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['quads', 'hamstrings', 'calves', 'abs']
        : ['quads', 'calves', 'abs'];
    const u2Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['shoulders', 'rear_delts', 'biceps', 'triceps']
        : ['shoulders', 'biceps', 'triceps'];
    const l2Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['hamstrings', 'glutes', 'lowerback', 'abs']
        : ['hamstrings', 'glutes', 'abs'];

    rawWorkouts = [
      {
        id: `w_gen_u1_${baseTimestamp}`,
        dayName: 'День 1: Верх А (Сила — Грудь и Спина)',
        targetMuscleGroups: ['chest', 'lats'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(u1Slots),
      },
      {
        id: `w_gen_l1_${baseTimestamp}`,
        dayName: 'День 2: Низ А (Квадрицепсы и Икры)',
        targetMuscleGroups: ['quads', 'calves', 'abs'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(l1Slots),
      },
      {
        id: `w_gen_u2_${baseTimestamp}`,
        dayName: 'День 3: Верх Б (Плечи и Руки)',
        targetMuscleGroups: ['shoulders', 'biceps', 'triceps'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(u2Slots),
      },
      {
        id: `w_gen_l2_${baseTimestamp}`,
        dayName: 'День 4: Низ Б (Задняя поверхность бедра и Кор)',
        targetMuscleGroups: ['hamstrings', 'glutes', 'abs'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(l2Slots),
      },
    ];
  } else {
    const d1Slots: MuscleGroup[] =
      safeDuration >= 60 ? ['chest', 'chest', 'triceps', 'abs'] : ['chest', 'triceps', 'abs'];
    const d2Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['lats', 'lats', 'rear_delts', 'biceps']
        : ['lats', 'rear_delts', 'biceps'];
    const d3Slots: MuscleGroup[] =
      safeDuration >= 60 ? ['quads', 'quads', 'calves', 'abs'] : ['quads', 'calves', 'abs'];
    const d4Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['shoulders', 'shoulders', 'rear_delts', 'traps']
        : ['shoulders', 'rear_delts', 'traps'];
    const d5Slots: MuscleGroup[] =
      safeDuration >= 60
        ? ['hamstrings', 'glutes', 'lowerback', 'abs']
        : ['hamstrings', 'glutes', 'abs'];

    rawWorkouts = [
      {
        id: `w_gen_d1_${baseTimestamp}`,
        dayName: 'День 1: Грудь и Трицепс',
        targetMuscleGroups: ['chest', 'triceps', 'abs'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(d1Slots),
      },
      {
        id: `w_gen_d2_${baseTimestamp}`,
        dayName: 'День 2: Спина и Бицепс',
        targetMuscleGroups: ['lats', 'rear_delts', 'biceps'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(d2Slots),
      },
      {
        id: `w_gen_d3_${baseTimestamp}`,
        dayName: 'День 3: Ноги (Квадрицепсы и Икры)',
        targetMuscleGroups: ['quads', 'calves', 'abs'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(d3Slots),
      },
      {
        id: `w_gen_d4_${baseTimestamp}`,
        dayName: 'День 4: Плечи и Верх спины',
        targetMuscleGroups: ['shoulders', 'rear_delts', 'traps'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(d4Slots),
      },
      {
        id: `w_gen_d5_${baseTimestamp}`,
        dayName: 'День 5: Задняя цепь, Ягодицы и Кор',
        targetMuscleGroups: ['hamstrings', 'glutes', 'abs'],
        estimatedDuration: safeDuration,
        exercises: buildDayExercises(d5Slots),
      },
    ];
  }

  const workouts = rawWorkouts.filter((day) => day.exercises.length > 0);
  if (workouts.length === 0) {
    throw createNoSuitableExercisesError(availableEquipmentSet, 'local');
  }

  const weightedWorkouts = applyStartingWeightsToWorkouts(
    workouts,
    effectiveParams,
    safetyContextOverride
  );

  return {
    id: `prog_gen_${baseTimestamp}`,
    name: `${goal}: ${daysPerWeek} дня (${experience})`,
    description: `Составлена из упражнений каталога с учетом вашего инвентаря и восстановления. Длительность: ${safeDuration} мин.`,
    goal,
    daysPerWeek: weightedWorkouts.length,
    workouts: weightedWorkouts,
    isCustom: true,
    createdAt: formatLocalIsoDate(new Date()),
  };
}

function buildGeneratorStartingWeightSnapshot(
  params: GeneratorParams,
  safetyContextOverride?: SafetyUserContext
): StartingWeightSnapshot {
  const baseProfile = StorageService.getProfile();
  const baseUserParams = StorageService.getUserParameters();
  const resolvedAge =
    safetyContextOverride?.age !== undefined
      ? safetyContextOverride.age
      : params.age !== undefined
      ? params.age
      : baseProfile.age;
  return {
    profile: {
      ...baseProfile,
      age: typeof resolvedAge === 'number' && Number.isFinite(resolvedAge) ? resolvedAge : undefined,
    },
    userParameters: {
      ...baseUserParams,
      ...(params.goal ? { goal: params.goal as any } : {}),
      ...(params.experience ? { level: params.experience as any } : {}),
      ...(params.trainingExperienceMonths !== undefined
        ? { trainingExperienceMonths: params.trainingExperienceMonths }
        : {}),
      ...(params.priorSports !== undefined ? { priorSports: params.priorSports } : {}),
      ...(safetyContextOverride?.excludedExercises !== undefined
        ? { excludedExercises: safetyContextOverride.excludedExercises }
        : {}),
      ...(safetyContextOverride?.healthRestrictions !== undefined
        ? { healthRestrictions: safetyContextOverride.healthRestrictions }
        : {}),
    },
    checkins: StorageService.getWellbeingCheckins(),
    sessions: StorageService.getWorkoutSessions(),
    activeDraft: StorageService.getActiveDraft(),
    customExercises: StorageService.getCustomExercises(),
    equipmentList: StorageService.getEquipmentList(),
    sportSessions: StorageService.getSportSessions(),
    weeklySchedule: StorageService.getWeeklySchedule(),
  };
}

function applyStartingWeightsToWorkouts(
  workouts: ProgramWorkoutDay[],
  params: GeneratorParams,
  safetyContextOverride?: SafetyUserContext
): ProgramWorkoutDay[] {
  const snapshot = buildGeneratorStartingWeightSnapshot(params, safetyContextOverride);
  const customExercises = snapshot.customExercises || [];

  return workouts.map((day) => ({
    ...day,
    exercises: (day.exercises || []).map((ex) => {
      const bwOnly = isBodyweightOnlyExercise(ex, customExercises);
      if (bwOnly) {
        return {
          ...ex,
          targetWeight: 0,
          targetWeightOrigin: 'none' as const,
          weightRecommendationReason: 'Упражнение выполняется строго с собственным весом тела',
        };
      }

      const rec = recommendStartingWeight(
        {
          exerciseId: ex.exerciseId,
          exerciseName: ex.name,
          targetMuscle: ex.targetMuscle,
          secondaryMuscles: ex.secondaryMuscles,
          requiredEquipment: ex.requiredEquipment,
          isBodyweight: ex.isBodyweight,
          setsCount: ex.sets || 3,
          targetReps: ex.reps || 10,
          goal: params.goal,
          experience: params.experience,
          trainingExperienceMonths: params.trainingExperienceMonths,
          priorSports: params.priorSports,
        },
        snapshot
      );

      if (
        rec.workingWeightKg !== null &&
        Number.isFinite(rec.workingWeightKg) &&
        rec.workingWeightKg > 0 &&
        (rec.source === 'exact_history' ||
          rec.source === 'similar_exercise' ||
          rec.source === 'profile_estimate')
      ) {
        return {
          ...ex,
          targetWeight: rec.workingWeightKg,
          targetWeightOrigin: 'auto' as const,
          weightRecommendationReason: rec.reason,
        };
      }

      return {
        ...ex,
        targetWeight: 0,
        targetWeightOrigin: 'none' as const,
        weightRecommendationReason: rec.reason,
      };
    }),
  }));
}


