/**
 * ============================================================================
 * FORM Core — Система интеллектуального подбора стартового рабочего веса
 * ============================================================================
 * Приоритет источников (строго сверху вниз):
 * 0. Явный безопасный вес пользователя (из редактора программы, при прохождении Safety Guard)
 * 1. Последний достоверный рабочий вес конкретного упражнения
 * 2. История обоснованно похожих упражнений (с пересчётом оборудования и повторов)
 * 3. Уровень подготовки, стаж, цель, антропометрия (осторожный стартовый диапазон + пробные подходы)
 * 4. Недостаточно данных -> не выдумывает вес (возвращает null -> «Подберите вес»)
 *
 * Правила безопасности:
 * - Strictly bodyweight-only всегда остаётся 0 кг («Собственный вес»).
 * - Упражнения с собственным весом на турнике/брусьях не получают навязанный внешний вес,
 *   но сохраняют историю и возможность ручного добавления отягощения.
 * - Опыт в боксе, беге, плавании и других несиловых видах спорта НЕ считается доказательством
 *   готовности к большим силовым весам.
 * - Для любого нового упражнения предусмотрен плавный выход на вес через пробные подходы.
 * - Никогда не назначает максимальные веса автоматически и всегда уважает Safety Guard.
 */

import type {
  EquipmentCategory,
  EquipmentItem,
  ExerciseSet,
  MuscleGroup,
  SportSession,
  SportType,
  UserFitnessParameters,
  UserProfile,
  WeeklyScheduleDay,
  WellbeingCheckin,
  WorkoutSession,
} from '../types/workout';
import type { FullExerciseItem } from '../data/exerciseTypes';
import {
  UnifiedExerciseEntry,
  isBodyweightOnlyExercise,
  resolveExerciseInUnifiedCatalog,
} from './catalog';
import { isConservativeAgeMode, isSetCompletedPure } from './coreMath';
import { getCalendarDaysAgo } from './dateUtils';
import { normalizeMuscleKeyPure } from './muscles';
import {
  evaluateWeightIncreaseSafetyFromData,
  SafetyStorageSnapshot,
} from './safetyGuard';

export type StartingWeightSource =
  | 'bodyweight_only'
  | 'user_target'
  | 'exact_history'
  | 'similar_exercise'
  | 'profile_estimate'
  | 'needs_selection';

export type ResolvedLevelTier = 'beginner' | 'intermediate' | 'advanced' | 'unknown';
export type GoalFocusType = 'strength' | 'hypertrophy' | 'endurance' | 'general';

export interface ResolvedAthleteExperience {
  levelTier: ResolvedLevelTier;
  experienceMonths: number | null;
  hasVerifiedStrengthHistory: boolean;
  strengthSessionsCount: number;
  nonStrengthSports: SportType[];
  hasRecentNonStrengthFatigue: boolean;
}

export interface StartingWeightRequest {
  exerciseName: string;
  exerciseId?: string | null;
  targetMuscle?: string | null;
  secondaryMuscles?: (MuscleGroup | string)[] | null;
  requiredEquipment?: string | null;
  isBodyweight?: boolean;
  setsCount: number;
  targetReps: number;
  explicitTargetWeight?: number | null;
  explicitTargetWeightOrigin?: 'user' | 'auto' | 'none';
  goal?: string | null;
  experience?: string | null;
  trainingExperienceMonths?: number | null;
  priorSports?: SportType[] | null;
  now?: Date;
}

export interface StartingWeightSnapshot
  extends Omit<SafetyStorageSnapshot, 'profile' | 'userParameters'> {
  profile?: (Partial<Omit<UserProfile, 'age'>> & { age?: number | null }) | null;
  userParameters?: Partial<UserFitnessParameters> | null;
  equipmentList?: EquipmentItem[];
  sportSessions?: SportSession[];
  weeklySchedule?: WeeklyScheduleDay[];
}

function toSafetySnapshot(snapshot: StartingWeightSnapshot): SafetyStorageSnapshot {
  const ageVal = snapshot.profile?.age;
  return {
    profile: typeof ageVal === 'number' && Number.isFinite(ageVal) ? { age: ageVal } : null,
    userParameters: snapshot.userParameters
      ? {
          excludedExercises: snapshot.userParameters.excludedExercises || [],
          healthRestrictions: snapshot.userParameters.healthRestrictions || [],
        }
      : null,
    checkins: snapshot.checkins,
    sessions: snapshot.sessions,
    activeDraft: snapshot.activeDraft,
    customExercises: snapshot.customExercises,
  };
}

export interface StartingWeightRecommendation {
  source: StartingWeightSource;
  workingWeightKg: number | null;
  sets: ExerciseSet[];
  displayLabel: string;
  reason: string;
  usedTrialRamp: boolean;
  similarSourceExerciseName?: string;
}

type EquipmentModality =
  | 'barbell'
  | 'dumbbells'
  | 'machine'
  | 'cable'
  | 'kettlebell'
  | 'bodyweight'
  | 'band'
  | 'other';

type MovementPattern =
  | 'horizontal_press'
  | 'chest_fly'
  | 'vertical_press'
  | 'lateral_raise'
  | 'front_raise'
  | 'rear_delt_fly'
  | 'vertical_pull'
  | 'horizontal_row'
  | 'back_pullover'
  | 'knee_squat_bilateral'
  | 'knee_lunge_unilateral'
  | 'leg_press_sled'
  | 'leg_extension'
  | 'hip_hinge'
  | 'hip_thrust'
  | 'leg_curl'
  | 'glute_abduction'
  | 'biceps_curl'
  | 'triceps_extension'
  | 'wrist_isolation'
  | 'grip_carry'
  | 'calf_raise'
  | 'shrug'
  | 'core_weighted';

interface BiomechanicalProfile {
  pattern: MovementPattern | null;
  modality: EquipmentModality;
  isUnilateral: boolean;
  isCompound: boolean;
  minFloorKg: number;
  defaultStepKg: number;
}

const COMPOUND_BARBELL_MIN_20KG_IDS = new Set([
  'barbell_bench_press_flat',
  'barbell_bench_press_incline',
  'barbell_bench_press_close_grip',
  'close_grip_bench_press_triceps',
  'bench_press',
  'barbell_row',
  'barbell_row_bent_over',
  'deadlift_classic',
  'deadlift',
  'barbell_back_squats',
  'barbell_front_squats',
  'pause_squats',
  'squat_barbell',
  'romanian_deadlift_barbell',
  'barbell_overhead_press_standing',
  'barbell_overhead_press_seated',
  'military_press',
  'glute_bridge_barbell',
  'hip_thrust_barbell',
]);

const LIGHT_BARBELL_10KG_IDS = new Set([
  'barbell_curl_straight',
  'ez_bar_curl',
  'skull_crusher_flat',
  'french_press_seated',
  'reverse_barbell_curl_forearms',
  'barbell_upright_row',
  'good_morning_light',
  'shrugs_barbell',
  'preacher_bench_curl',
]);

const UNILATERAL_EXERCISE_IDS = new Set([
  'dumbbell_row_single_arm',
  'cable_single_arm_curl',
  'concentration_curl',
  'overhead_dumbbell_tricep_extension_single',
  'cable_single_arm_tricep_extension',
  'bulgarian_split_squats',
  'bulgarian_split_squats_glutes',
  'forward_lunges',
  'reverse_lunges_quads',
  'reverse_lunges_glutes',
  'step_ups_box',
  'single_leg_romanian_deadlift',
]);

function isPositionalSyntheticId(rawId?: string | null): boolean {
  if (!rawId) return true;
  return /^ex_\d+(_\d+)?$/i.test(rawId.trim());
}

function normalizeToken(val?: string | null): string {
  return (val || '').trim().toLowerCase().replace(/ё/g, 'е');
}

function clampNumber(val: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, val));
}

function roundToStep(rawWeight: number, stepKg: number, minFloor: number): number {
  const safeStep = stepKg > 0 ? stepKg : 2.5;
  const rounded = Math.round(rawWeight / safeStep) * safeStep;
  const normalized = Math.round(rounded * 100) / 100;
  return Math.max(minFloor, normalized);
}

function parseSessionStartTime(raw?: string): string {
  if (!raw || typeof raw !== 'string') return '';
  const match = raw.trim().match(/^(\d{1,2}):(\d{2})$/);
  if (!match) return '';
  const hh = Number(match[1]);
  const mm = Number(match[2]);
  if (hh < 0 || hh > 23 || mm < 0 || mm > 59) return '';
  return `${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}`;
}

export function resolveLevelFromText(raw?: string | null): {
  tier: ResolvedLevelTier;
  parsedMonths: number | null;
} {
  const norm = normalizeToken(raw);
  if (!norm) return { tier: 'unknown', parsedMonths: null };

  let parsedMonths: number | null = null;
  const yearsPlus = norm.match(/(\d+(?:[.,]\d+)?)\s*\+?\s*(?:г|год|лет)/);
  const yearsRange = norm.match(/(\d+)\s*[-–]\s*(\d+)\s*(?:г|год|лет)/);
  const monthsMatch = norm.match(/(?:до\s*)?(\d+)\s*мес/);

  if (yearsRange) {
    const low = Number(yearsRange[1]);
    const high = Number(yearsRange[2]);
    if (Number.isFinite(low) && Number.isFinite(high)) {
      parsedMonths = Math.round(((low + high) / 2) * 12);
    }
  } else if (yearsPlus) {
    const yrs = Number(yearsPlus[1].replace(',', '.'));
    if (Number.isFinite(yrs)) {
      parsedMonths = Math.round(yrs * 12) + (norm.includes('+') ? 6 : 0);
    }
  } else if (monthsMatch) {
    const m = Number(monthsMatch[1]);
    if (Number.isFinite(m)) {
      parsedMonths = norm.includes('до') ? Math.max(1, Math.round(m / 2)) : m;
    }
  }

  if (
    norm.includes('нович') ||
    norm.includes('начина') ||
    norm.includes('beginner')
  ) {
    return { tier: 'beginner', parsedMonths: parsedMonths ?? 3 };
  }
  if (
    norm.includes('продвин') ||
    norm.includes('опыт') ||
    norm.includes('advanced') ||
    norm.includes('3+')
  ) {
    return { tier: 'advanced', parsedMonths: parsedMonths ?? 42 };
  }
  if (
    norm.includes('средн') ||
    norm.includes('intermediate') ||
    norm.includes('1-3')
  ) {
    return { tier: 'intermediate', parsedMonths: parsedMonths ?? 18 };
  }

  return { tier: 'unknown', parsedMonths };
}

function resolveGoalFocus(rawGoal?: string | null): GoalFocusType {
  const norm = normalizeToken(rawGoal);
  if (!norm) return 'general';
  if (norm.includes('сил')) return 'strength';
  if (norm.includes('мышц') || norm.includes('масс') || norm.includes('гипертроф')) {
    return 'hypertrophy';
  }
  if (norm.includes('вынослив') || norm.includes('рельеф') || norm.includes('похуд')) {
    return 'endurance';
  }
  return 'general';
}

function detectSportsInNotes(notes?: string | null): SportType[] {
  const norm = normalizeToken(notes);
  if (!norm) return [];
  const found: SportType[] = [];
  if (norm.includes('бокс') || norm.includes('единобор') || norm.includes('мма') || norm.includes('борьб')) {
    found.push('boxing');
  }
  if (norm.includes('бег') || norm.includes('марафон')) found.push('running');
  if (norm.includes('плаван') || norm.includes('бассейн')) found.push('swimming');
  if (norm.includes('баскетбол')) found.push('basketball');
  if (norm.includes('вело')) found.push('cycling');
  return found;
}

export function resolveTrainingExperienceProfile(
  snapshot: StartingWeightSnapshot,
  request: Pick<
    StartingWeightRequest,
    'experience' | 'trainingExperienceMonths' | 'priorSports' | 'now'
  >
): ResolvedAthleteExperience {
  const now = request.now || new Date();
  const profile = snapshot.profile;
  const userParams = snapshot.userParameters;
  const sessions = Array.isArray(snapshot.sessions) ? snapshot.sessions : [];
  const sportSessions = Array.isArray(snapshot.sportSessions) ? snapshot.sportSessions : [];
  const weeklySchedule = Array.isArray(snapshot.weeklySchedule) ? snapshot.weeklySchedule : [];

  const fromReq = resolveLevelFromText(request.experience);
  const fromParams = resolveLevelFromText(userParams?.level);
  const fromProfile = resolveLevelFromText(profile?.experienceLevel);

  const chosenLevel =
    fromReq.tier !== 'unknown'
      ? fromReq
      : fromParams.tier !== 'unknown'
      ? fromParams
      : fromProfile;

  const explicitMonths = [
    request.trainingExperienceMonths,
    userParams?.trainingExperienceMonths,
    profile?.trainingExperienceMonths,
  ].find((m) => typeof m === 'number' && Number.isFinite(m) && m >= 0);

  let experienceMonths: number | null =
    typeof explicitMonths === 'number' ? explicitMonths : chosenLevel.parsedMonths;

  let resolvedTier: ResolvedLevelTier = chosenLevel.tier;
  if (resolvedTier === 'unknown' && typeof explicitMonths === 'number') {
    if (explicitMonths < 9) resolvedTier = 'beginner';
    else if (explicitMonths < 30) resolvedTier = 'intermediate';
    else resolvedTier = 'advanced';
  }

  // Проверяем реальную историю силовых тренировок с весом
  const completedStrengthSessions = sessions.filter(
    (s) =>
      s &&
      s.status === 'completed' &&
      Array.isArray(s.exercises) &&
      s.exercises.some(
        (ex) =>
          ex &&
          !ex.skipped &&
          Array.isArray(ex.sets) &&
          ex.sets.some(
            (st) =>
              isSetCompletedPure(st) &&
              typeof st.weightKg === 'number' &&
              Number.isFinite(st.weightKg) &&
              st.weightKg > 0
          )
      )
  );

  const hasVerifiedStrengthHistory = completedStrengthSessions.length > 0;

  if (experienceMonths === null && hasVerifiedStrengthHistory) {
    const sortedDates = completedStrengthSessions
      .map((s) => s.date)
      .filter(Boolean)
      .sort();
    if (sortedDates.length >= 2) {
      const oldestAgo = getCalendarDaysAgo(sortedDates[0], now);
      if (oldestAgo !== null && oldestAgo > 0) {
        experienceMonths = Math.max(1, Math.round(oldestAgo / 30));
      }
    }
  }

  // Сбор несилового спортивного опыта (бокс, бег, плавание, баскетбол, вело и т.д.)
  const sportSet = new Set<SportType>();
  const addSport = (st?: SportType | null) => {
    if (st && st !== 'strength' && st !== 'rest') {
      sportSet.add(st);
    }
  };
  for (const s of request.priorSports || []) addSport(s);
  for (const s of userParams?.priorSports || []) addSport(s);
  for (const s of profile?.priorSports || []) addSport(s);
  for (const sp of sportSessions) addSport(sp?.sportType);
  for (const day of weeklySchedule) {
    for (const act of day?.activities || []) addSport(act?.sportType);
  }
  for (const s of detectSportsInNotes(userParams?.notes)) addSport(s);

  const hasRecentNonStrengthFatigue = sportSessions.some((sp) => {
    if (!sp || sp.status !== 'completed') return false;
    if (sp.sportType === 'strength' || sp.sportType === 'rest') return false;
    const daysAgo = sp.date ? getCalendarDaysAgo(sp.date, now) : null;
    if (daysAgo === null || daysAgo < 0 || daysAgo > 2) return false;
    const isHeavy =
      sp.intensity === 'high' ||
      (typeof sp.rpe === 'number' && sp.rpe >= 7) ||
      (sp.actualDurationMinutes || sp.plannedDurationMinutes || 0) >= 60;
    return isHeavy;
  });

  return {
    levelTier: resolvedTier,
    experienceMonths,
    hasVerifiedStrengthHistory,
    strengthSessionsCount: completedStrengthSessions.length,
    nonStrengthSports: Array.from(sportSet),
    hasRecentNonStrengthFatigue,
  };
}

function resolveEquipmentModality(eq?: string | null, isBodyweight?: boolean): EquipmentModality {
  const clean = (eq || '').trim().toLowerCase();
  if (clean === 'barbell') return 'barbell';
  if (clean === 'dumbbells_adjustable' || clean === 'dumbbells_fixed') return 'dumbbells';
  if (clean === 'gym_machines') return 'machine';
  if (clean === 'crossover') return 'cable';
  if (clean === 'kettlebells') return 'kettlebell';
  if (clean === 'resistance_bands') return 'band';
  if (clean === 'bodyweight' || clean === 'pullup_bar' || clean === 'dip_bars') return 'bodyweight';
  if (clean === 'bench') return isBodyweight ? 'bodyweight' : 'barbell';
  if (clean === 'jump_rope' || clean === 'other') return 'other';
  return isBodyweight ? 'bodyweight' : 'other';
}

export function getExerciseBiomechanicalProfile(
  exercise: {
    exerciseId?: string | null;
    name?: string | null;
    targetMuscle?: string | null;
    isBodyweight?: boolean | null;
    requiredEquipment?: string | null;
  },
  catalogEntry?: UnifiedExerciseEntry | null
): BiomechanicalProfile {
  const id = (catalogEntry?.id || exercise.exerciseId || '').trim().toLowerCase();
  const normName = normalizeToken(catalogEntry?.name || exercise.name);
  const reqEq =
    (typeof exercise.requiredEquipment === 'string' && exercise.requiredEquipment.trim()) ||
    catalogEntry?.requiredEquipment ||
    '';
  const resolvedBw =
    typeof exercise.isBodyweight === 'boolean'
      ? exercise.isBodyweight
      : Boolean(catalogEntry?.isBodyweight);
  const modality = resolveEquipmentModality(reqEq, resolvedBw);
  const muscle = normalizeMuscleKeyPure(
    exercise.targetMuscle || catalogEntry?.primaryMuscle
  );
  const typeNorm = normalizeToken(catalogEntry?.type);
  const isCompound = !typeNorm.includes('изоляц') && !typeNorm.includes('функц');
  const isUnilateral = UNILATERAL_EXERCISE_IDS.has(id);

  let minFloorKg = 2;
  let defaultStepKg = 2.5;
  if (modality === 'barbell') {
    minFloorKg = COMPOUND_BARBELL_MIN_20KG_IDS.has(id)
      ? 20
      : LIGHT_BARBELL_10KG_IDS.has(id)
      ? 10
      : id === 'plate_front_raise'
      ? 5
      : 15;
    defaultStepKg = 2.5;
  } else if (modality === 'dumbbells') {
    minFloorKg = 2;
    defaultStepKg = 2;
  } else if (modality === 'kettlebell') {
    minFloorKg = 4;
    defaultStepKg = 4;
  } else if (modality === 'machine' || modality === 'cable') {
    minFloorKg = 5;
    defaultStepKg = 2.5;
  }

  let pattern: MovementPattern | null = null;
  if (id === 'preacher_bench_curl') {
    pattern = 'biceps_curl';
    minFloorKg = 10;
    defaultStepKg = 2.5;
  } else if (
    id.includes('bench_press') ||
    id === 'bench_press' ||
    id === 'incline_dumbbells' ||
    id === 'machine_chest_press_seated' ||
    id === 'close_grip_bench_press_triceps' ||
    normName.includes('жим лежа') ||
    normName.includes('жим гантелей') && (muscle === 'chest' || muscle === 'chest_upper' || muscle === 'chest_lower')
  ) {
    pattern = 'horizontal_press';
  } else if (
    id.includes('flyes') ||
    id === 'cable_crossover' ||
    id === 'machine_pec_deck'
  ) {
    pattern = 'chest_fly';
  } else if (
    id.includes('shoulder_press') ||
    id.includes('overhead_press') ||
    id === 'military_press' ||
    id === 'seated_dumbbell_press'
  ) {
    pattern = 'vertical_press';
  } else if (id.includes('lateral_raise') || id === 'lateral_raises') {
    pattern = 'lateral_raise';
  } else if (id.includes('front_raise')) {
    pattern = 'front_raise';
  } else if (
    id.includes('rear_delt') ||
    id === 'machine_reverse_fly_pec_deck' ||
    id === 'cable_face_pull' ||
    id === 'face_pull_traps'
  ) {
    pattern = 'rear_delt_fly';
  } else if (id.includes('lat_pulldown')) {
    pattern = 'vertical_pull';
  } else if (
    id.includes('_row') ||
    id.includes('row_') ||
    id === 'barbell_row' ||
    id === 'dumbbell_row_single' ||
    id === 't_bar_row'
  ) {
    pattern = 'horizontal_row';
  } else if (id.includes('pullover')) {
    pattern = 'back_pullover';
  } else if (
    id === 'leg_press_machine' ||
    id === 'leg_press_calf_raise'
  ) {
    pattern = id === 'leg_press_calf_raise' ? 'calf_raise' : 'leg_press_sled';
  } else if (id === 'leg_extensions_seated') {
    pattern = 'leg_extension';
  } else if (
    id === 'barbell_back_squats' ||
    id === 'barbell_front_squats' ||
    id === 'pause_squats' ||
    id === 'goblet_squats' ||
    id === 'dumbbell_squats' ||
    id === 'sumo_squats_dumbbell' ||
    id === 'hack_squats' ||
    id === 'smith_machine_squats'
  ) {
    pattern = 'knee_squat_bilateral';
  } else if (
    id.includes('lunges') ||
    id.includes('split_squats') ||
    id === 'step_ups_box'
  ) {
    pattern = 'knee_lunge_unilateral';
  } else if (
    id.includes('romanian_deadlift') ||
    id.includes('deadlift') ||
    id === 'good_morning_light'
  ) {
    pattern = 'hip_hinge';
  } else if (id.includes('glute_bridge') || id.includes('hip_thrust')) {
    pattern = 'hip_thrust';
  } else if (id.includes('leg_curls')) {
    pattern = 'leg_curl';
  } else if (id === 'seated_hip_abduction_machine') {
    pattern = 'glute_abduction';
  } else if (id.includes('curl') && (muscle === 'biceps' || muscle === 'brachialis' || id.includes('reverse_barbell_curl'))) {
    pattern = 'biceps_curl';
  } else if (
    id.includes('tricep') ||
    id === 'skull_crusher_flat' ||
    id === 'french_press_seated'
  ) {
    pattern = 'triceps_extension';
  } else if (
    id.includes('wrist_') ||
    id.includes('forearm_')
  ) {
    pattern = 'wrist_isolation';
  } else if (id === 'farmers_walk' || id === 'dumbbell_hold_grip') {
    pattern = 'grip_carry';
  } else if (id.includes('calf_raise') || id === 'tibialis_raise_seated') {
    pattern = 'calf_raise';
  } else if (id.includes('shrugs')) {
    pattern = 'shrug';
  } else if (id === 'cable_kneeling_crunch' || id === 'machine_ab_crunch' || id === 'pallof_press' || id === 'dumbbell_side_bends') {
    pattern = 'core_weighted';
  }

  return {
    pattern,
    modality,
    isUnilateral,
    isCompound,
    minFloorKg,
    defaultStepKg,
  };
}

function getEquipmentAdjustment(
  requiredEquipment: string | null | undefined,
  equipmentList: EquipmentItem[] | undefined,
  modality: EquipmentModality,
  fallbackStepKg: number,
  fallbackMinKg: number
): { minKg: number; maxKg: number | null; stepKg: number } {
  const clean = (requiredEquipment || '').trim();
  const matched = (equipmentList || []).find((e) => e.id === clean);

  const minKg =
    matched && typeof matched.minWeightKg === 'number' && Number.isFinite(matched.minWeightKg) && matched.minWeightKg > 0
      ? Math.max(fallbackMinKg, matched.minWeightKg)
      : fallbackMinKg;

  const maxKg =
    matched && typeof matched.maxWeightKg === 'number' && Number.isFinite(matched.maxWeightKg) && matched.maxWeightKg > 0
      ? matched.maxWeightKg
      : matched &&
        typeof matched.singleDumbbellWeightKg === 'number' &&
        Number.isFinite(matched.singleDumbbellWeightKg) &&
        matched.singleDumbbellWeightKg > 0 &&
        modality === 'dumbbells'
      ? matched.singleDumbbellWeightKg
      : null;

  const stepKg =
    matched && typeof matched.weightStepKg === 'number' && Number.isFinite(matched.weightStepKg) && matched.weightStepKg > 0
      ? matched.weightStepKg
      : fallbackStepKg;

  return { minKg, maxKg, stepKg };
}

function clampToEquipmentBounds(
  weightKg: number,
  bounds: { minKg: number; maxKg: number | null; stepKg: number }
): number {
  const effectiveStep =
    bounds.stepKg === 2 && weightKg < 6 ? 1 : bounds.stepKg;
  let adjusted = roundToStep(weightKg, effectiveStep, bounds.minKg);
  if (bounds.maxKg !== null && adjusted > bounds.maxKg) {
    adjusted = Math.max(bounds.minKg, roundToStep(bounds.maxKg, effectiveStep, bounds.minKg));
  }
  return adjusted;
}

/**
 * Строит плавную лесенку подходов (пробные подходы -> рабочий ориентир)
 * для нового упражнения, чтобы пользователь не начинал с тяжёлого веса с 1-го подхода.
 */
export function buildTrialRampWeights(params: {
  workingWeightKg: number;
  setsCount: number;
  minFloorKg: number;
  maxCapKg: number | null;
  stepKg: number;
}): number[] {
  const count = Math.max(1, Math.round(params.setsCount));
  const target = clampToEquipmentBounds(params.workingWeightKg, {
    minKg: params.minFloorKg,
    maxKg: params.maxCapKg,
    stepKg: params.stepKg,
  });

  if (count === 1) {
    return [target];
  }

  if (count === 2) {
    const probe1 = Math.min(
      target,
      clampToEquipmentBounds(target * 0.75, {
        minKg: params.minFloorKg,
        maxKg: target,
        stepKg: params.stepKg,
      })
    );
    return [probe1, target];
  }

  const probe1 = Math.min(
    target,
    clampToEquipmentBounds(target * 0.65, {
      minKg: params.minFloorKg,
      maxKg: target,
      stepKg: params.stepKg,
    })
  );
  const probe2 = Math.min(
    target,
    Math.max(
      probe1,
      clampToEquipmentBounds(target * 0.85, {
        minKg: params.minFloorKg,
        maxKg: target,
        stepKg: params.stepKg,
      })
    )
  );

  return Array.from({ length: count }).map((_, idx) => {
    if (idx === 0) return probe1;
    if (idx === 1) return probe2;
    return target;
  });
}

function getSortedCompletedSessionsNewestFirst(sessions: WorkoutSession[]): WorkoutSession[] {
  return sessions
    .map((s, originalIdx) => ({ s, originalIdx }))
    .filter(
      ({ s }) =>
        s &&
        s.status === 'completed' &&
        Array.isArray(s.exercises) &&
        s.exercises.length > 0
    )
    .sort((a, b) => {
      const dateA = (a.s.date || '').trim();
      const dateB = (b.s.date || '').trim();
      if (dateA !== dateB) return dateB.localeCompare(dateA);

      const timeA = parseSessionStartTime(a.s.startTime);
      const timeB = parseSessionStartTime(b.s.startTime);
      if (timeA && timeB && timeA !== timeB) return timeB.localeCompare(timeA);

      const compA =
        typeof a.s.completedAt === 'number' && Number.isFinite(a.s.completedAt)
          ? a.s.completedAt
          : 0;
      const compB =
        typeof b.s.completedAt === 'number' && Number.isFinite(b.s.completedAt)
          ? b.s.completedAt
          : 0;
      if (compA !== compB) return compB - compA;
      if (timeA !== timeB) return timeB.localeCompare(timeA);
      return a.originalIdx - b.originalIdx;
    })
    .map(({ s }) => s);
}

interface ExactHistoryMatch {
  sessionId: string;
  sessionDate: string;
  sets: ExerciseSet[];
  lastWeightKg: number;
}

function findExactReliableHistory(
  request: StartingWeightRequest,
  snapshot: StartingWeightSnapshot,
  targetCatalog: UnifiedExerciseEntry | null
): ExactHistoryMatch | null {
  const sessions = Array.isArray(snapshot.sessions) ? snapshot.sessions : [];
  const customExercises = snapshot.customExercises || [];
  const sorted = getSortedCompletedSessionsNewestFirst(sessions);

  const rawTargetId = isPositionalSyntheticId(request.exerciseId)
    ? null
    : request.exerciseId?.trim() || null;
  const targetNormName = normalizeToken(request.exerciseName);
  const targetNormMuscle = normalizeMuscleKeyPure(
    request.targetMuscle || targetCatalog?.primaryMuscle
  );
  const isAmbiguousName =
    !rawTargetId &&
    Boolean(targetNormName) &&
    resolveExerciseInUnifiedCatalog(null, request.exerciseName, customExercises, null).status ===
      'ambiguous_name';

  const allowZeroWeight =
    typeof request.isBodyweight === 'boolean'
      ? request.isBodyweight
      : Boolean(targetCatalog?.isBodyweight);

  for (const session of sorted) {
    for (const ex of session.exercises) {
      if (!ex || ex.skipped || !Array.isArray(ex.sets) || ex.sets.length === 0) continue;

      const rawExId = isPositionalSyntheticId(ex.exerciseId)
        ? null
        : ex.exerciseId?.trim() || null;
      const exLookup = resolveExerciseInUnifiedCatalog(
        rawExId,
        ex.name,
        customExercises,
        ex.targetMuscle
      );
      const exNormName = normalizeToken(ex.name);
      const exNormMuscle = normalizeMuscleKeyPure(
        ex.targetMuscle || exLookup.entry?.primaryMuscle
      );

      let isMatch = false;
      if (rawTargetId && rawExId) {
        isMatch = rawTargetId === rawExId;
      } else if (targetCatalog && exLookup.entry) {
        isMatch = targetCatalog.id === exLookup.entry.id;
      } else {
        isMatch = Boolean(targetNormName) && exNormName === targetNormName;
        if (isMatch && isAmbiguousName && targetNormMuscle && exNormMuscle) {
          isMatch = targetNormMuscle === exNormMuscle;
        }
      }

      if (!isMatch) continue;

      const completedSets = ex.sets.filter((st) => {
        if (!isSetCompletedPure(st)) return false;
        if (st.weightKg === undefined || st.weightKg === null || (st.weightKg as unknown) === '') {
          return false;
        }
        const w = typeof st.weightKg === 'number' ? st.weightKg : Number(st.weightKg);
        if (!Number.isFinite(w) || w < 0) return false;
        return allowZeroWeight ? true : w > 0;
      });

      if (completedSets.length === 0) continue;

      const normalizedSets: ExerciseSet[] = completedSets.map((st, idx) => {
        const w = typeof st.weightKg === 'number' ? st.weightKg : Number(st.weightKg);
        const r = Number.isFinite(Number(st.reps)) ? Number(st.reps) : 0;
        return {
          setNumber: st.setNumber || idx + 1,
          weightKg: w,
          reps: r,
          completed: false,
          previousWeightKg: w,
          previousReps: r,
        };
      });

      const lastW = normalizedSets[normalizedSets.length - 1].weightKg;
      return {
        sessionId: session.id,
        sessionDate: session.date,
        sets: normalizedSets,
        lastWeightKg: typeof lastW === 'number' ? lastW : 0,
      };
    }
  }

  return null;
}

function getCrossModalityTransferFactor(
  sourceModality: EquipmentModality,
  targetModality: EquipmentModality,
  sourcePattern: MovementPattern | null,
  targetPattern: MovementPattern | null
): number | null {
  if (
    sourceModality === 'bodyweight' ||
    targetModality === 'bodyweight' ||
    sourceModality === 'band' ||
    targetModality === 'band' ||
    sourceModality === 'other' ||
    targetModality === 'other'
  ) {
    return null;
  }

  // Никогда не переносим вес из тренажёров нижней части тела (жим ногами, гакк) в свободные приседания/тяги со штангой
  if (
    (sourceModality === 'machine' || sourcePattern === 'leg_press_sled') &&
    targetModality === 'barbell' &&
    (targetPattern === 'knee_squat_bilateral' || targetPattern === 'hip_hinge')
  ) {
    return null;
  }

  if (sourceModality === targetModality) {
    return 0.85;
  }

  if (sourceModality === 'barbell' && targetModality === 'dumbbells') {
    return 0.34;
  }
  if (sourceModality === 'dumbbells' && targetModality === 'barbell') {
    return 1.85;
  }
  if (
    (sourceModality === 'barbell' && (targetModality === 'machine' || targetModality === 'cable')) ||
    ((sourceModality === 'machine' || sourceModality === 'cable') && targetModality === 'barbell')
  ) {
    return sourceModality === 'barbell' ? 0.72 : 0.78;
  }
  if (
    (sourceModality === 'dumbbells' && (targetModality === 'machine' || targetModality === 'cable')) ||
    ((sourceModality === 'machine' || sourceModality === 'cable') && targetModality === 'dumbbells')
  ) {
    return sourceModality === 'dumbbells' ? 1.8 : 0.42;
  }
  if (
    (sourceModality === 'machine' && targetModality === 'cable') ||
    (sourceModality === 'cable' && targetModality === 'machine')
  ) {
    return 0.8;
  }

  return null;
}

function findSimilarExerciseTransfer(params: {
  request: StartingWeightRequest;
  snapshot: StartingWeightSnapshot;
  targetCatalog: UnifiedExerciseEntry | null;
  targetBio: BiomechanicalProfile;
  bounds: { minKg: number; maxKg: number | null; stepKg: number };
  experience: ResolvedAthleteExperience;
  now: Date;
}): { workingWeightKg: number; sourceName: string; reason: string } | null {
  const { request, snapshot, targetCatalog, targetBio, bounds, experience, now } = params;
  if (!targetBio.pattern || targetBio.modality === 'bodyweight' || targetBio.modality === 'band') {
    return null;
  }

  const targetIsBw =
    typeof request.isBodyweight === 'boolean'
      ? request.isBodyweight
      : Boolean(targetCatalog?.isBodyweight);
  if (targetIsBw) {
    return null;
  }

  const sessions = Array.isArray(snapshot.sessions) ? snapshot.sessions : [];
  const customExercises = snapshot.customExercises || [];
  const sorted = getSortedCompletedSessionsNewestFirst(sessions);
  const targetPrimaryMuscle = normalizeMuscleKeyPure(
    request.targetMuscle || targetCatalog?.primaryMuscle
  );
  const targetAltNames = new Set(
    (targetCatalog?.alternatives || []).map((a) => normalizeToken(a))
  );

  for (const session of sorted) {
    for (const ex of session.exercises) {
      if (!ex || ex.skipped || !Array.isArray(ex.sets) || ex.sets.length === 0) continue;

      const rawExId = isPositionalSyntheticId(ex.exerciseId)
        ? null
        : ex.exerciseId?.trim() || null;
      const exCatalog = resolveExerciseInUnifiedCatalog(
        rawExId,
        ex.name,
        customExercises,
        ex.targetMuscle
      ).entry;

      // Исключаем полностью совпадающее упражнение (оно обрабатывается на шаге 1)
      if (targetCatalog && exCatalog && targetCatalog.id === exCatalog.id) continue;

      const sourceBwOnly = isBodyweightOnlyExercise(ex, customExercises);
      const sourceIsBw =
        typeof ex.isBodyweight === 'boolean' ? ex.isBodyweight : Boolean(exCatalog?.isBodyweight);
      if (sourceBwOnly || sourceIsBw) continue;

      const sourceBio = getExerciseBiomechanicalProfile(ex, exCatalog);
      if (!sourceBio.pattern) continue;

      // Допускаем перенос только при одинаковой латеральности (2 руки <-> 2 руки, 1 <-> 1)
      if (sourceBio.isUnilateral !== targetBio.isUnilateral) continue;

      const samePattern = sourceBio.pattern === targetBio.pattern;
      const sourcePrimaryMuscle = normalizeMuscleKeyPure(
        ex.targetMuscle || exCatalog?.primaryMuscle
      );
      const sourceAltNames = new Set(
        (exCatalog?.alternatives || []).map((a) => normalizeToken(a))
      );
      const isDirectAlternative =
        (targetCatalog && sourceAltNames.has(normalizeToken(targetCatalog.name))) ||
        (exCatalog && targetAltNames.has(normalizeToken(exCatalog.name))) ||
        (exCatalog && targetAltNames.has(normalizeToken(exCatalog.id)));

      const sameBroadClass = sourceBio.isCompound === targetBio.isCompound;
      const sameMuscle = Boolean(
        targetPrimaryMuscle && sourcePrimaryMuscle && targetPrimaryMuscle === sourcePrimaryMuscle
      );

      if (!samePattern && !(isDirectAlternative && sameBroadClass && sameMuscle)) {
        continue;
      }

      const transferFactor = getCrossModalityTransferFactor(
        sourceBio.modality,
        targetBio.modality,
        sourceBio.pattern,
        targetBio.pattern
      );
      if (transferFactor === null) continue;

      const validSets = ex.sets.filter((st) => {
        if (!isSetCompletedPure(st)) return false;
        const w = typeof st.weightKg === 'number' ? st.weightKg : Number(st.weightKg);
        return Number.isFinite(w) && w > 0 && Number(st.reps || 0) > 0;
      });
      if (validSets.length === 0) continue;

      // Берём медианный/рабочий вес из выполненных подходов, а не случайный пиковый максимум
      const weights = validSets
        .map((st) => Number(st.weightKg))
        .sort((a, b) => a - b);
      const representativeWeight = weights[Math.floor((weights.length - 1) / 2)];
      const avgReps =
        validSets.reduce((acc, st) => acc + Math.max(1, Number(st.reps || 10)), 0) /
        validSets.length;

      let converted = representativeWeight * transferFactor;

      // Коррекция по целевым повторениям относительно выполненных
      const targetReps = Math.max(1, Number(request.targetReps) || 10);
      if (Math.abs(targetReps - avgReps) >= 2) {
        const repFactor =
          avgReps <= 12 && targetReps <= 12
            ? (1 + avgReps / 30) / (1 + targetReps / 30)
            : Math.sqrt(avgReps / targetReps);
        converted *= clampNumber(repFactor, 0.75, 1.08);
      }

      // Если перерыв по исходному упражнению > 21 дня — мягкое снижение на возврат
      const daysAgo = session.date ? getCalendarDaysAgo(session.date, now) : null;
      if (daysAgo !== null && daysAgo > 21) {
        converted *= 0.85;
      }

      // Консервативный возрастной режим (<18 или не указан возраст)
      if (isConservativeAgeMode(snapshot.profile?.age)) {
        converted *= 0.85;
      }

      // Ограничиваем потолком каталога для новичка и общим потолком нового упражнения
      const refWeight = targetCatalog?.defaultWeight || 0;
      if (refWeight > 0) {
        const capRatio = experience.levelTier === 'beginner' ? 0.65 : 0.88;
        converted = Math.min(converted, refWeight * capRatio);
      }

      const finalWorking = clampToEquipmentBounds(converted, bounds);

      const safety = evaluateWeightIncreaseSafetyFromData(
        {
          exerciseId: request.exerciseId || targetCatalog?.id,
          name: request.exerciseName,
          targetMuscle: request.targetMuscle || targetCatalog?.primaryMuscle,
          secondaryMuscles: request.secondaryMuscles || targetCatalog?.secondaryMuscles,
          requiredEquipment: request.requiredEquipment || targetCatalog?.requiredEquipment,
          isBodyweight: targetIsBw,
        },
        finalWorking,
        undefined,
        toSafetySnapshot(snapshot),
        now
      );
      if (!safety.allowed) continue;

      return {
        workingWeightKg: finalWorking,
        sourceName: ex.name,
        reason: `На основе похожего упражнения «${ex.name}» (${representativeWeight} кг × ${Math.round(avgReps)}) с учётом оборудования и пробных подходов`,
      };
    }
  }

  return null;
}

function estimateConservativeProfileWeight(params: {
  request: StartingWeightRequest;
  snapshot: StartingWeightSnapshot;
  targetCatalog: UnifiedExerciseEntry | null;
  targetBio: BiomechanicalProfile;
  bounds: { minKg: number; maxKg: number | null; stepKg: number };
  experience: ResolvedAthleteExperience;
  now: Date;
}): { workingWeightKg: number; reason: string } | null {
  const { request, snapshot, targetCatalog, targetBio, bounds, experience, now } = params;

  // Без знания уровня подготовки и при отсутствии силовой истории — не выдумываем вес
  if (experience.levelTier === 'unknown') {
    return null;
  }

  const targetIsBw =
    typeof request.isBodyweight === 'boolean'
      ? request.isBodyweight
      : Boolean(targetCatalog?.isBodyweight);
  if (targetIsBw) {
    // Для подтягиваний/брусьев без истории не навязываем дополнительный вес на пояс
    return null;
  }

  if (targetBio.modality === 'band' || targetBio.modality === 'other') {
    return null;
  }

  const refWeight = targetCatalog?.defaultWeight || 0;
  if (!Number.isFinite(refWeight) || refWeight <= 0) {
    return null;
  }

  const rawBodyWeight = snapshot.profile?.weightKg || 0;
  const hasValidBodyWeight =
    typeof rawBodyWeight === 'number' && Number.isFinite(rawBodyWeight) && rawBodyWeight >= 35;

  // Если не указан вес тела И нет ни одной завершённой силовой сессии -> данных недостаточно
  if (!hasValidBodyWeight && !experience.hasVerifiedStrengthHistory) {
    return null;
  }

  const effectiveBw = hasValidBodyWeight ? rawBodyWeight : 68;
  const bwFactor = clampNumber(effectiveBw / 75, 0.65, 1.25);

  // Базовый коэффициент строго ниже 0.75 (никаких максимальных весов автоматически!)
  let levelFactor = 0.34;
  if (experience.levelTier === 'beginner') {
    const m = experience.experienceMonths ?? 3;
    levelFactor = m <= 2 ? 0.28 : m <= 6 ? 0.34 : 0.40;
  } else if (experience.levelTier === 'intermediate') {
    // Если есть реальные силовые тренировки в истории — до 0.56; если только кардио/бокс без силовой базы — осторожно <= 0.44
    levelFactor = experience.hasVerifiedStrengthHistory ? 0.56 : 0.44;
  } else if (experience.levelTier === 'advanced') {
    // Даже опытному атлету на совершенно новом упражнении без истории даём ≤ 0.68 (не 1.0!)
    levelFactor = experience.hasVerifiedStrengthHistory ? 0.68 : 0.48;
  }

  // Цель и целевые повторения
  const effectiveGoal = request.goal || snapshot.userParameters?.goal || snapshot.profile?.fitnessGoal;
  const goalFocus = resolveGoalFocus(effectiveGoal);
  let goalFactor = 1.0;
  if (goalFocus === 'endurance') goalFactor = 0.80;
  else if (goalFocus === 'general') goalFactor = 0.90;
  else if (goalFocus === 'strength') {
    goalFactor = experience.levelTier === 'beginner' ? 0.94 : 1.06;
  }

  const defaultReps = Math.max(1, targetCatalog?.defaultReps || 10);
  const targetReps = Math.max(1, Number(request.targetReps) || defaultReps);
  const repScale = clampNumber(Math.pow(defaultReps / targetReps, 0.45), 0.78, 1.08);

  let rawEstimate = refWeight * bwFactor * levelFactor * goalFactor * repScale;

  // Учёт недавней высокой усталости от бокса/бега/спорта (снижение, никогда не повышение!)
  if (experience.hasRecentNonStrengthFatigue) {
    rawEstimate *= 0.90;
  }

  // Консервативный возрастной режим (<18 или возраст не указан)
  if (isConservativeAgeMode(snapshot.profile?.age)) {
    rawEstimate *= 0.85;
  }

  // Жёсткое ограничение сверху: не выше 78% каталожного ориентира (и 55% в консервативном режиме)
  const hardMaxRatio = isConservativeAgeMode(snapshot.profile?.age) ? 0.55 : 0.78;
  rawEstimate = Math.min(rawEstimate, refWeight * hardMaxRatio);

  const workingWeightKg = clampToEquipmentBounds(rawEstimate, bounds);

  const safety = evaluateWeightIncreaseSafetyFromData(
    {
      exerciseId: request.exerciseId || targetCatalog?.id,
      name: request.exerciseName,
      targetMuscle: request.targetMuscle || targetCatalog?.primaryMuscle,
      secondaryMuscles: request.secondaryMuscles || targetCatalog?.secondaryMuscles,
      requiredEquipment: request.requiredEquipment || targetCatalog?.requiredEquipment,
      isBodyweight: targetIsBw,
    },
    workingWeightKg,
    undefined,
    toSafetySnapshot(snapshot),
    now
  );

  if (!safety.allowed) {
    return null;
  }

  const tierLabel =
    experience.levelTier === 'beginner'
      ? 'новичка'
      : experience.levelTier === 'intermediate'
      ? 'среднего уровня'
      : 'опытного атлета';
  const sportNote =
    experience.nonStrengthSports.length > 0 && !experience.hasVerifiedStrengthHistory
      ? '; учтён несиловой спортивный опыт без завышения силовых весов'
      : experience.hasRecentNonStrengthFatigue
      ? '; учтена недавняя нагрузка в других видах спорта'
      : '';

  return {
    workingWeightKg,
    reason: `Осторожный стартовый ориентир для ${tierLabel} (${workingWeightKg} кг) с постепенным выходом через пробные подходы${sportNote}`,
  };
}

/**
 * Главная чистая функция расчёта стартовых весов и подходов упражнения.
 */
export function recommendStartingWeight(
  request: StartingWeightRequest,
  snapshot: StartingWeightSnapshot
): StartingWeightRecommendation {
  const now = request.now || new Date();
  const safeSetsCount = Math.max(1, Number(request.setsCount) || 3);
  const safeReps = Math.max(1, Number(request.targetReps) || 10);
  const customExercises = snapshot.customExercises || [];

  const targetCatalog = resolveExerciseInUnifiedCatalog(
    isPositionalSyntheticId(request.exerciseId) ? null : request.exerciseId,
    request.exerciseName,
    customExercises,
    request.targetMuscle
  ).entry;

  const bodyweightOnly = isBodyweightOnlyExercise(
    {
      exerciseId: request.exerciseId,
      name: request.exerciseName,
      targetMuscle: request.targetMuscle,
      isBodyweight: request.isBodyweight,
      requiredEquipment: request.requiredEquipment,
    },
    customExercises
  );

  const exactHistory = findExactReliableHistory(request, snapshot, targetCatalog);

  // 0. Strictly bodyweight-only: всегда 0 кг («Собственный вес»)
  if (bodyweightOnly) {
    const fallbackReps =
      exactHistory && exactHistory.sets.length > 0
        ? exactHistory.sets[exactHistory.sets.length - 1]?.reps
        : undefined;
    const sets: ExerciseSet[] = Array.from({ length: safeSetsCount }).map((_, sIdx) => {
      const matched = exactHistory?.sets?.[sIdx];
      const prevReps = matched ? matched.reps : fallbackReps;
      return {
        setNumber: sIdx + 1,
        weightKg: 0,
        reps: safeReps,
        completed: false,
        ...(prevReps !== undefined ? { previousReps: prevReps } : {}),
      };
    });
    return {
      source: 'bodyweight_only',
      workingWeightKg: 0,
      sets,
      displayLabel: 'Собственный вес',
      reason: 'Упражнение выполняется строго с собственным весом тела',
      usedTrialRamp: false,
    };
  }

  // 0b. Ручной пользовательский targetWeight из редактора программы (не auto-подбор; для комбинированных — доп. вес)
  const isManualUserTarget =
    request.explicitTargetWeightOrigin !== 'auto' &&
    typeof request.explicitTargetWeight === 'number' &&
    Number.isFinite(request.explicitTargetWeight) &&
    request.explicitTargetWeight > 0;

  if (isManualUserTarget) {
    const explicitW = request.explicitTargetWeight as number;
    const safetyDecision = evaluateWeightIncreaseSafetyFromData(
      {
        exerciseId: request.exerciseId || targetCatalog?.id,
        name: request.exerciseName,
        targetMuscle: request.targetMuscle || targetCatalog?.primaryMuscle,
        secondaryMuscles: request.secondaryMuscles || targetCatalog?.secondaryMuscles,
        requiredEquipment: request.requiredEquipment || targetCatalog?.requiredEquipment,
        isBodyweight: Boolean(request.isBodyweight),
      },
      explicitW,
      undefined,
      toSafetySnapshot(snapshot),
      now
    );

    if (safetyDecision.allowed) {
      return {
        source: 'user_target',
        workingWeightKg: explicitW,
        sets: Array.from({ length: safeSetsCount }).map((_, sIdx) => ({
          setNumber: sIdx + 1,
          weightKg: explicitW,
          reps: safeReps,
          completed: false,
        })),
        displayLabel: `${explicitW} кг`,
        reason: 'Использован вес, заданный пользователем в программе',
        usedTrialRamp: false,
      };
    }
    // Если явный targetWeight заблокирован Safety Guard — откатываемся к приоритетам 1–4
  }

  // 1. Приоритет 1: последний достоверный рабочий вес этого же упражнения
  if (exactHistory && exactHistory.sets.length > 0) {
    const fallbackReps = exactHistory.sets[exactHistory.sets.length - 1]?.reps;
    const sets: ExerciseSet[] = Array.from({ length: safeSetsCount }).map((_, sIdx) => {
      const matched = exactHistory.sets[sIdx];
      const rawW = matched ? matched.weightKg : exactHistory.lastWeightKg;
      const weightKg =
        typeof rawW === 'number' && Number.isFinite(rawW) && rawW >= 0 ? rawW : null;
      const prevReps = matched ? matched.reps : fallbackReps;
      return {
        setNumber: sIdx + 1,
        weightKg,
        reps: safeReps,
        completed: false,
        previousWeightKg: weightKg,
        previousReps: prevReps,
      };
    });

    const repWeights = sets
      .map((s) => s.weightKg)
      .filter((w): w is number => typeof w === 'number' && Number.isFinite(w));
    const workingWeight =
      repWeights.length > 0 ? repWeights[repWeights.length - 1] : exactHistory.lastWeightKg;

    return {
      source: 'exact_history',
      workingWeightKg: workingWeight,
      sets,
      displayLabel: workingWeight === 0 ? 'Свой вес (0 кг)' : `${workingWeight} кг`,
      reason: `Последний сохранённый рабочий вес (${exactHistory.sessionDate})`,
      usedTrialRamp: false,
    };
  }

  const targetBio = getExerciseBiomechanicalProfile(
    {
      exerciseId: request.exerciseId,
      name: request.exerciseName,
      targetMuscle: request.targetMuscle,
      isBodyweight: request.isBodyweight,
      requiredEquipment: request.requiredEquipment,
    },
    targetCatalog
  );

  const resolvedReqEq =
    (typeof request.requiredEquipment === 'string' && request.requiredEquipment.trim()) ||
    targetCatalog?.requiredEquipment;

  const bounds = getEquipmentAdjustment(
    resolvedReqEq,
    snapshot.equipmentList,
    targetBio.modality,
    targetBio.defaultStepKg,
    targetBio.minFloorKg
  );

  const experience = resolveTrainingExperienceProfile(snapshot, request);

  // 2. Приоритет 2: история обоснованно похожих упражнений
  const similar = findSimilarExerciseTransfer({
    request,
    snapshot,
    targetCatalog,
    targetBio,
    bounds,
    experience,
    now,
  });

  if (similar) {
    const ramp = buildTrialRampWeights({
      workingWeightKg: similar.workingWeightKg,
      setsCount: safeSetsCount,
      minFloorKg: bounds.minKg,
      maxCapKg: bounds.maxKg,
      stepKg: bounds.stepKg,
    });
    const usedTrialRamp = ramp.length >= 2 && ramp[0] < ramp[ramp.length - 1];
    const sets: ExerciseSet[] = ramp.map((w, sIdx) => ({
      setNumber: sIdx + 1,
      weightKg: w,
      reps: safeReps,
      completed: false,
      isAutoFilled: true,
      note:
        usedTrialRamp && sIdx < ramp.length - 1
          ? `Пробный подход ${sIdx + 1}: плавный подбор нагрузки`
          : 'Целевой ориентир по похожему упражнению',
    }));

    return {
      source: 'similar_exercise',
      workingWeightKg: similar.workingWeightKg,
      sets,
      displayLabel: `${similar.workingWeightKg} кг`,
      reason: similar.reason,
      usedTrialRamp,
      similarSourceExerciseName: similar.sourceName,
    };
  }

  // 3. Приоритет 3: уровень подготовки, стаж и профиль (консервативный диапазон)
  const estimate = estimateConservativeProfileWeight({
    request,
    snapshot,
    targetCatalog,
    targetBio,
    bounds,
    experience,
    now,
  });

  if (estimate) {
    const ramp = buildTrialRampWeights({
      workingWeightKg: estimate.workingWeightKg,
      setsCount: safeSetsCount,
      minFloorKg: bounds.minKg,
      maxCapKg: bounds.maxKg,
      stepKg: bounds.stepKg,
    });
    const usedTrialRamp = ramp.length >= 2 && ramp[0] < ramp[ramp.length - 1];
    const sets: ExerciseSet[] = ramp.map((w, sIdx) => ({
      setNumber: sIdx + 1,
      weightKg: w,
      reps: safeReps,
      completed: false,
      isAutoFilled: true,
      note:
        usedTrialRamp && sIdx < ramp.length - 1
          ? `Пробный подход ${sIdx + 1}: проверка техники и запаса сил`
          : 'Осторожный стартовый ориентир (подберите при необходимости)',
    }));

    return {
      source: 'profile_estimate',
      workingWeightKg: estimate.workingWeightKg,
      sets,
      displayLabel: `${estimate.workingWeightKg} кг`,
      reason: estimate.reason,
      usedTrialRamp,
    };
  }

  // 4. Приоритет 4: недостаточно данных — не выдумываем вес
  return {
    source: 'needs_selection',
    workingWeightKg: null,
    sets: Array.from({ length: safeSetsCount }).map((_, sIdx) => ({
      setNumber: sIdx + 1,
      weightKg: null,
      reps: safeReps,
      completed: false,
    })),
    displayLabel: 'Подберите вес',
    reason: 'Недостаточно данных о силовом опыте и истории — начните с лёгкого пробного подхода и подберите вес вручную',
    usedTrialRamp: false,
  };
}
