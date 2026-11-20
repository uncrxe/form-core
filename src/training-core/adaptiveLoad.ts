/**
 * ============================================================================
 * FORM Core — Post-Workout Wellbeing & Adaptive Load Engine
 * ============================================================================
 * Чистая логика анализа самочувствия и сопоставимой мультиспортивной нагрузки
 * без зависимостей от React / DOM / localStorage.
 */

import {
  AdaptiveRecommendation,
  AdaptiveRecommendationExerciseDiff,
  AdaptiveRecommendationHistoryEntry,
  POST_WORKOUT_WELLBEING_LABELS,
  PostWorkoutWellbeingScore,
  PostWorkoutWellbeingStatus,
  SPORT_DEFINITIONS,
  SportSession,
  SportType,
  WellbeingCheckin,
  WorkoutProgram,
  WorkoutSession,
} from '../types/workout';
import { calculateSportLoad, classifySet, isSetCompletedPure } from './coreMath';
import { formatLocalIsoDate, getCalendarDaysAgo } from './dateUtils';
import { resolveWellbeingPainStatePure } from './safetyGuard';

export const ADAPTIVE_LOAD_CONFIG = {
  // Пороги достаточности данных
  minTotalSessionsForAnalysis: 2,
  minRatedSessionsForWellbeingTrend: 2,

  // Окна анализа (дни, 0 = сегодня)
  recentWindowDays: 7,
  extendedWindowDays: 14,
  baselineWindowDays: 28,
  trendFreshnessDays: 21,

  // Границы самочувствия (шкала 1..5)
  lowWellbeingMaxScore: 2,
  goodWellbeingMinScore: 4,

  // Пороги нормализованной мультиспортивной нагрузки (у.е. за 7 дней)
  // 1 у.е. = 1 мин * эквивалент RPE (1..10) * фактор вида спорта (0.75..1.10)
  highIntensitySessionRpeThreshold: 7.5,
  highIntensitySessionUnitsThreshold: 420,
  highLoad7dUnitsThreshold: 1700,
  elevatedLoad7dUnitsThreshold: 1300,
  lowOrNormalLoad7dCeilingUnits: 750,
  consecutiveActiveDaysWarningThreshold: 4,
  highSessionsCount7dThreshold: 4,
  highIntensityCount7dThreshold: 3,
  loadSpikeRatioThreshold: 1.35,

  // Предлагаемое временное снижение рабочего веса при переутомлении (только с согласия пользователя)
  fatigueWeightReductionRatio: 0.1,
  painWeightReductionRatio: 0.15,
} as const;

export interface NormalizedActivityLoadItem {
  id: string;
  source: 'strength' | 'sport';
  sportType: SportType;
  sportLabelRu: string;
  title: string;
  date: string;
  daysAgo: number;
  durationMinutes: number;
  effectiveRpe: number | null;
  normalizedUnits: number;
  isHighIntensity: boolean;
  isReliableDuration: boolean;
  isEstimatedEffort: boolean;
  wellbeingStatus?: PostWorkoutWellbeingStatus;
  wellbeingScore?: PostWorkoutWellbeingScore | null;
}

export interface MultiSportLoadBreakdownItem {
  sportType: SportType;
  labelRu: string;
  sessionsCount: number;
  totalMinutes: number;
  normalizedUnits: number;
  sharePercent: number;
}

export interface PostWorkoutWellbeingPoint {
  sessionId: string;
  sessionName: string;
  date: string;
  score: PostWorkoutWellbeingScore;
  labelRu: string;
  timestamp: number;
}

export type AdaptiveLoadOverallStatus =
  | 'insufficient_data'
  | 'pain_or_severe_fatigue'
  | 'fatigue_warning'
  | 'overload_warning'
  | 'non_training_fatigue'
  | 'recovering_positive'
  | 'stable_normal';

export interface AdaptiveLoadAnalysis {
  status: AdaptiveLoadOverallStatus;
  hasEnoughData: boolean;
  allowLoadIncrease: boolean; // Никогда не разрешает автоповышение по одному высокому самочувствию
  summaryMessage: string;

  // Самочувствие (исключительно по реально оценённым сессиям; пропуски НЕ участвуют!)
  ratedSessionsCount: number;
  skippedSessionsCount: number;
  lowRatingSessionsCount: number; // оценки 1 или 2
  averageWellbeingScore: number | null;
  wellbeingSeries: PostWorkoutWellbeingPoint[]; // от старых к новым
  consecutiveLowRatingsCount: number;
  wellbeingTrend: 'improving' | 'declining' | 'stable' | 'insufficient_data';

  // Мультиспортивная сопоставимая нагрузка
  totalCompletedActivities: number;
  load7dUnits: number;
  load14dUnits: number;
  load30dUnits: number;
  weeklyBaselineUnits: number | null;
  activeDays7d: number;
  restDays7d: number;
  consecutiveActiveDays: number;
  highIntensitySessions7d: number;
  sportBreakdown7d: MultiSportLoadBreakdownItem[];
  sportBreakdown30d: MultiSportLoadBreakdownItem[];

  // Текущая рекомендация с учётом подавления отклонённых
  activeRecommendation: AdaptiveRecommendation | null;
  suppressedRecommendation: AdaptiveRecommendation | null;
}

export function isValidWellbeingScore(val: unknown): val is PostWorkoutWellbeingScore {
  return val === 1 || val === 2 || val === 3 || val === 4 || val === 5;
}

export function getWellbeingLabelRu(score: PostWorkoutWellbeingScore): string {
  return POST_WORKOUT_WELLBEING_LABELS[score];
}

/**
 * Безопасно извлекает фактическую оценку самочувствия из WorkoutSession.
 * Если статус === 'skipped' или значение не 1..5 -> null.
 */
export function resolveSessionWellbeing(session: WorkoutSession | null | undefined): {
  status: PostWorkoutWellbeingStatus | 'unanswered';
  score: PostWorkoutWellbeingScore | null;
  recordedAt: number | null;
} {
  if (!session) {
    return { status: 'unanswered', score: null, recordedAt: null };
  }
  if (session.postWorkoutWellbeingStatus === 'skipped') {
    return {
      status: 'skipped',
      score: null,
      recordedAt:
        typeof session.postWorkoutWellbeingAt === 'number' &&
        Number.isFinite(session.postWorkoutWellbeingAt)
          ? session.postWorkoutWellbeingAt
          : null,
    };
  }
  if (isValidWellbeingScore(session.postWorkoutWellbeing)) {
    return {
      status: 'rated',
      score: session.postWorkoutWellbeing,
      recordedAt:
        typeof session.postWorkoutWellbeingAt === 'number' &&
        Number.isFinite(session.postWorkoutWellbeingAt)
          ? session.postWorkoutWellbeingAt
          : session.completedAt || null,
    };
  }
  return { status: 'unanswered', score: null, recordedAt: null };
}

/**
 * Округляет вес до ближайшего практического шага (2.5 кг) строго вниз/безопасно.
 */
function roundReducedWeightKg(rawKg: number): number {
  if (!Number.isFinite(rawKg) || rawKg <= 0) return 0;
  const step = rawKg >= 20 ? 2.5 : 1;
  const rounded = Math.floor(rawKg / step) * step;
  return Math.max(step, Math.round(rounded * 10) / 10);
}

/**
 * Нормализация силовой тренировки в сопоставимые единицы нагрузки (у.е. = длительность * эквивалент RPE * фактор).
 * Никогда не суммирует килограммы тоннажа с минутами кардио/бокса.
 */
export function normalizeStrengthSessionLoad(
  session: WorkoutSession,
  now: Date = new Date()
): NormalizedActivityLoadItem | null {
  if (!session || session.status !== 'completed' || typeof session.date !== 'string') {
    return null;
  }
  const daysAgo = getCalendarDaysAgo(session.date, now);
  if (daysAgo === null || daysAgo < 0) return null;

  let durationMinutes = 0;
  let isReliableDuration = true;

  if (
    typeof session.durationSeconds === 'number' &&
    Number.isFinite(session.durationSeconds) &&
    session.durationSeconds > 0
  ) {
    durationMinutes = Math.max(1, Math.round(session.durationSeconds / 60));
  } else if (
    typeof session.durationMinutes === 'number' &&
    Number.isFinite(session.durationMinutes) &&
    session.durationMinutes > 0
  ) {
    durationMinutes = Math.round(session.durationMinutes);
  } else {
    isReliableDuration = false;
  }

  let completedSetsCount = 0;
  const rirRpeValues: number[] = [];

  if (Array.isArray(session.exercises)) {
    for (const ex of session.exercises) {
      if (!ex || ex.skipped || !Array.isArray(ex.sets)) continue;
      for (const st of ex.sets) {
        if (!isSetCompletedPure(st)) continue;
        completedSetsCount += 1;
        const classified = classifySet(st);
        if (classified.status === 'counted' && typeof st.rir === 'number') {
          // RIR 0 -> RPE 9.5, RIR 1 -> 8.5, RIR 2 -> 7.5, RIR 3 -> 6.5
          rirRpeValues.push(Math.max(5, Math.min(10, 9.5 - st.rir)));
        } else if (classified.status === 'too_easy_working') {
          rirRpeValues.push(5);
        }
      }
    }
  } else if (typeof session.completedSets === 'number' && session.completedSets > 0) {
    completedSetsCount = session.completedSets;
  }

  // Если длительность в старой записи нулевая, но были выполненные подходы — мягкая оценка без завышения
  if (durationMinutes <= 0 && completedSetsCount > 0) {
    durationMinutes = Math.min(90, Math.max(15, completedSetsCount * 3));
  }

  let effectiveRpe: number | null = null;
  let isEstimatedEffort = false;

  if (
    typeof session.sessionRpe === 'number' &&
    Number.isFinite(session.sessionRpe) &&
    session.sessionRpe >= 1 &&
    session.sessionRpe <= 10
  ) {
    effectiveRpe = session.sessionRpe;
  } else if (rirRpeValues.length > 0) {
    const sum = rirRpeValues.reduce((acc, v) => acc + v, 0);
    effectiveRpe = Math.round((sum / rirRpeValues.length) * 10) / 10;
  } else if (completedSetsCount > 0 || durationMinutes > 0) {
    // Без оценки RIR/RPE ставим нейтральный базовый уровень 6.0 (не выдумываем предельную тяжесть)
    effectiveRpe = 6.0;
    isEstimatedEffort = true;
  }

  const strengthFactor = (SPORT_DEFINITIONS.strength?.loadMultiplier ?? 2.0) / 2.0;
  const normalizedUnits =
    durationMinutes > 0 && effectiveRpe !== null
      ? Math.round(durationMinutes * effectiveRpe * strengthFactor)
      : 0;

  const wellbeing = resolveSessionWellbeing(session);

  return {
    id: session.id,
    source: 'strength',
    sportType: 'strength',
    sportLabelRu: SPORT_DEFINITIONS.strength.nameRu,
    title: session.name || 'Силовая тренировка',
    date: session.date,
    daysAgo,
    durationMinutes,
    effectiveRpe,
    normalizedUnits,
    isHighIntensity:
      (effectiveRpe !== null &&
        effectiveRpe >= ADAPTIVE_LOAD_CONFIG.highIntensitySessionRpeThreshold) ||
      normalizedUnits >= ADAPTIVE_LOAD_CONFIG.highIntensitySessionUnitsThreshold,
    isReliableDuration,
    isEstimatedEffort,
    wellbeingStatus: wellbeing.status === 'unanswered' ? undefined : wellbeing.status,
    wellbeingScore: wellbeing.score,
  };
}

/**
 * Нормализация спортивной сессии (бокс, бег, баскетбол, вело, плавание, др.) в ту же шкалу у.е.
 * Дни отдыха ('rest') возвращают null и не считаются физической нагрузкой.
 */
export function normalizeSportSessionLoad(
  session: SportSession,
  now: Date = new Date()
): NormalizedActivityLoadItem | null {
  if (!session || session.status !== 'completed' || session.sportType === 'rest') {
    return null;
  }
  if (typeof session.date !== 'string') return null;

  const daysAgo = getCalendarDaysAgo(session.date, now);
  if (daysAgo === null || daysAgo < 0) return null;

  const rawDuration =
    typeof session.actualDurationMinutes === 'number' &&
    Number.isFinite(session.actualDurationMinutes) &&
    session.actualDurationMinutes > 0
      ? session.actualDurationMinutes
      : typeof session.plannedDurationMinutes === 'number' &&
          Number.isFinite(session.plannedDurationMinutes) &&
          session.plannedDurationMinutes > 0
        ? session.plannedDurationMinutes
        : 0;

  if (rawDuration <= 0) {
    return {
      id: session.id,
      source: 'sport',
      sportType: session.sportType,
      sportLabelRu: SPORT_DEFINITIONS[session.sportType]?.nameRu || 'Спорт',
      title: session.title || SPORT_DEFINITIONS[session.sportType]?.nameRu || 'Спорт',
      date: session.date,
      daysAgo,
      durationMinutes: 0,
      effectiveRpe: null,
      normalizedUnits: 0,
      isHighIntensity: false,
      isReliableDuration: false,
      isEstimatedEffort: true,
    };
  }

  const sportLoad = calculateSportLoad({
    durationMinutes: rawDuration,
    rpe: session.rpe,
    legacyIntensity: session.intensity,
  });

  if (!sportLoad.isValid || sportLoad.usedRpe === null) {
    return null;
  }

  const def = SPORT_DEFINITIONS[session.sportType] || SPORT_DEFINITIONS.other_sport;
  const demandFactor = (def.loadMultiplier || 1.5) / 2.0;
  const normalizedUnits = Math.round(sportLoad.loadUnits * demandFactor);

  return {
    id: session.id,
    source: 'sport',
    sportType: session.sportType,
    sportLabelRu: def.nameRu,
    title: session.title || def.nameRu,
    date: session.date,
    daysAgo,
    durationMinutes: Math.round(rawDuration),
    effectiveRpe: sportLoad.usedRpe,
    normalizedUnits,
    isHighIntensity:
      sportLoad.usedRpe >= ADAPTIVE_LOAD_CONFIG.highIntensitySessionRpeThreshold ||
      normalizedUnits >= ADAPTIVE_LOAD_CONFIG.highIntensitySessionUnitsThreshold,
    isReliableDuration: true,
    isEstimatedEffort: sportLoad.isLegacyMapping,
  };
}

function buildSportBreakdown(items: NormalizedActivityLoadItem[]): MultiSportLoadBreakdownItem[] {
  const bySport = new Map<SportType, { count: number; minutes: number; units: number }>();
  let totalUnits = 0;

  for (const item of items) {
    const prev = bySport.get(item.sportType) || { count: 0, minutes: 0, units: 0 };
    bySport.set(item.sportType, {
      count: prev.count + 1,
      minutes: prev.minutes + item.durationMinutes,
      units: prev.units + item.normalizedUnits,
    });
    totalUnits += item.normalizedUnits;
  }

  const list: MultiSportLoadBreakdownItem[] = [];
  for (const [sportType, agg] of bySport.entries()) {
    list.push({
      sportType,
      labelRu: SPORT_DEFINITIONS[sportType]?.nameRu || sportType,
      sessionsCount: agg.count,
      totalMinutes: agg.minutes,
      normalizedUnits: agg.units,
      sharePercent: totalUnits > 0 ? Math.round((agg.units / totalUnits) * 100) : 0,
    });
  }

  return list.sort((a, b) => b.normalizedUnits - a.normalizedUnits);
}

function computeConsecutiveActiveDays(items: NormalizedActivityLoadItem[]): number {
  const activeDayOffsets = new Set<number>();
  for (const item of items) {
    if (item.daysAgo >= 0 && item.daysAgo <= 30 && item.normalizedUnits > 0) {
      activeDayOffsets.add(item.daysAgo);
    }
  }
  if (activeDayOffsets.size === 0) return 0;

  // Считаем непрерывную серию, начиная с сегодня (0) или вчера (1)
  let startOffset = activeDayOffsets.has(0) ? 0 : activeDayOffsets.has(1) ? 1 : -1;
  if (startOffset === -1) return 0;

  let streak = 0;
  for (let d = startOffset; d <= 30; d++) {
    if (activeDayOffsets.has(d)) {
      streak += 1;
    } else {
      break;
    }
  }
  return streak;
}

function buildActiveProgramWeightDiffs(
  programs: WorkoutProgram[],
  sessions: WorkoutSession[],
  reductionRatio: number
): AdaptiveRecommendationExerciseDiff[] {
  const activeProgram = programs.find((p) => (p.status || 'active') === 'active');
  if (!activeProgram || !Array.isArray(activeProgram.workouts)) {
    return [];
  }

  // Находим последний фактический рабочий вес по имени упражнения из завершённых тренировок
  const lastCompletedWeightByName = new Map<string, number>();
  const completedSorted = sessions
    .filter((s) => s.status === 'completed' && Array.isArray(s.exercises))
    .sort((a, b) => {
      const dCmp = (b.date || '').localeCompare(a.date || '');
      if (dCmp !== 0) return dCmp;
      return (b.completedAt || 0) - (a.completedAt || 0);
    });

  for (const sess of completedSorted) {
    for (const ex of sess.exercises || []) {
      if (!ex || ex.isBodyweight || ex.skipped || !Array.isArray(ex.sets)) continue;
      const key = (ex.name || '').trim().toLowerCase();
      if (!key || lastCompletedWeightByName.has(key)) continue;
      const maxW = ex.sets
        .filter((st) => isSetCompletedPure(st) && typeof st.weightKg === 'number' && st.weightKg > 0)
        .reduce((acc, st) => Math.max(acc, st.weightKg || 0), 0);
      if (maxW > 0) {
        lastCompletedWeightByName.set(key, maxW);
      }
    }
  }

  const diffs: AdaptiveRecommendationExerciseDiff[] = [];
  for (const day of activeProgram.workouts) {
    if (!day || !Array.isArray(day.exercises)) continue;
    day.exercises.forEach((ex, exIdx) => {
      if (!ex || ex.isBodyweight) return;
      const explicitW =
        typeof ex.targetWeight === 'number' && Number.isFinite(ex.targetWeight) && ex.targetWeight > 0
          ? ex.targetWeight
          : 0;
      const historyW = lastCompletedWeightByName.get((ex.name || '').trim().toLowerCase()) || 0;
      const currentW = explicitW > 0 ? explicitW : historyW;
      if (currentW <= 0) return;

      const proposedW = roundReducedWeightKg(currentW * (1 - reductionRatio));
      if (proposedW > 0 && proposedW < currentW && diffs.length < 4) {
        diffs.push({
          programId: activeProgram.id,
          programName: activeProgram.name,
          dayId: day.id,
          dayName: day.dayName,
          exerciseIndex: exIdx,
          exerciseName: ex.name,
          currentWeightKg: currentW,
          proposedWeightKg: proposedW,
        });
      }
    });
  }

  return diffs;
}

function formatShortRuDate(isoDate: string): string {
  const parts = isoDate.split('-');
  if (parts.length !== 3) return isoDate;
  return `${parts[2]}.${parts[1]}`;
}

export interface AdaptiveLoadAnalysisInput {
  workouts: WorkoutSession[];
  sports: SportSession[];
  checkins: WellbeingCheckin[];
  programs: WorkoutProgram[];
  recommendationHistory: AdaptiveRecommendationHistoryEntry[];
  now?: Date;
}

export function analyzeAdaptiveLoad(input: AdaptiveLoadAnalysisInput): AdaptiveLoadAnalysis {
  const now = input.now || new Date();
  const workouts = Array.isArray(input.workouts) ? input.workouts : [];
  const sports = Array.isArray(input.sports) ? input.sports : [];
  const checkins = Array.isArray(input.checkins) ? input.checkins : [];
  const programs = Array.isArray(input.programs) ? input.programs : [];
  const recHistory = Array.isArray(input.recommendationHistory) ? input.recommendationHistory : [];

  // 1. Нормализация завершённых тренировок всех видов спорта
  const normalizedStrength: NormalizedActivityLoadItem[] = [];
  const normalizedSports: NormalizedActivityLoadItem[] = [];

  for (const w of workouts) {
    const item = normalizeStrengthSessionLoad(w, now);
    if (item) normalizedStrength.push(item);
  }
  for (const sp of sports) {
    const item = normalizeSportSessionLoad(sp, now);
    if (item) normalizedSports.push(item);
  }

  const allActivities = [...normalizedStrength, ...normalizedSports].sort((a, b) => {
    if (a.daysAgo !== b.daysAgo) return a.daysAgo - b.daysAgo;
    return (b.date || '').localeCompare(a.date || '');
  });

  // 2. Статистика послетренировочного самочувствия (строго по оценённым сессиям; пропуски игнорируются!)
  const completedWorkouts = workouts.filter((w) => w && w.status === 'completed');
  let skippedSessionsCount = 0;
  const ratedPoints: PostWorkoutWellbeingPoint[] = [];

  for (const w of completedWorkouts) {
    const wb = resolveSessionWellbeing(w);
    if (wb.status === 'skipped') {
      skippedSessionsCount += 1;
    } else if (wb.status === 'rated' && wb.score !== null) {
      const ts =
        wb.recordedAt ??
        w.completedAt ??
        (typeof w.date === 'string' ? new Date(`${w.date}T12:00:00`).getTime() : 0);
      ratedPoints.push({
        sessionId: w.id,
        sessionName: w.name || 'Силовая тренировка',
        date: w.date,
        score: wb.score,
        labelRu: getWellbeingLabelRu(wb.score),
        timestamp: Number.isFinite(ts) ? ts : 0,
      });
    }
  }

  // Хронологический порядок: от старых к новым для графика динамики
  const wellbeingSeries = [...ratedPoints].sort((a, b) => {
    const dateCmp = (a.date || '').localeCompare(b.date || '');
    if (dateCmp !== 0) return dateCmp;
    return a.timestamp - b.timestamp;
  });

  // От новых к старым для анализа последних оценок
  const ratedNewestFirst = [...wellbeingSeries].reverse();
  const ratedSessionsCount = ratedNewestFirst.length;
  const lowRatingSessionsCount = ratedNewestFirst.filter(
    (p) => p.score <= ADAPTIVE_LOAD_CONFIG.lowWellbeingMaxScore
  ).length;
  const averageWellbeingScore =
    ratedSessionsCount > 0
      ? Math.round(
          (ratedNewestFirst.reduce((acc, p) => acc + p.score, 0) / ratedSessionsCount) * 10
        ) / 10
      : null;

  // Серия подряд идущих низких оценок (<= 2) среди оценённых за последние 21 день
  let consecutiveLowRatingsCount = 0;
  const recentLowStreakItems: PostWorkoutWellbeingPoint[] = [];
  for (const pt of ratedNewestFirst) {
    const dAgo = getCalendarDaysAgo(pt.date, now);
    if (dAgo !== null && dAgo > ADAPTIVE_LOAD_CONFIG.trendFreshnessDays) break;
    if (pt.score <= ADAPTIVE_LOAD_CONFIG.lowWellbeingMaxScore) {
      consecutiveLowRatingsCount += 1;
      recentLowStreakItems.push(pt);
    } else {
      break;
    }
  }

  // Оценка тренда улучшения/ухудшения самочувствия
  let wellbeingTrend: AdaptiveLoadAnalysis['wellbeingTrend'] = 'insufficient_data';
  const freshRatedAsc = wellbeingSeries.filter((p) => {
    const dAgo = getCalendarDaysAgo(p.date, now);
    return dAgo === null || dAgo <= 45;
  });

  if (freshRatedAsc.length >= 3) {
    const recentSlice = freshRatedAsc.slice(-2);
    const earlierSlice = freshRatedAsc.slice(0, -2);
    const recentAvg =
      recentSlice.reduce((acc, p) => acc + p.score, 0) / recentSlice.length;
    const earlierAvg =
      earlierSlice.reduce((acc, p) => acc + p.score, 0) / earlierSlice.length;

    if (
      recentAvg - earlierAvg >= 1.0 &&
      recentSlice.every((p) => p.score >= ADAPTIVE_LOAD_CONFIG.goodWellbeingMinScore)
    ) {
      wellbeingTrend = 'improving';
    } else if (earlierAvg - recentAvg >= 1.0 && recentAvg <= 2.5) {
      wellbeingTrend = 'declining';
    } else {
      wellbeingTrend = 'stable';
    }
  } else if (freshRatedAsc.length === 2) {
    const [prevPt, lastPt] = freshRatedAsc;
    if (
      lastPt.score >= ADAPTIVE_LOAD_CONFIG.goodWellbeingMinScore &&
      prevPt.score <= ADAPTIVE_LOAD_CONFIG.lowWellbeingMaxScore &&
      lastPt.score - prevPt.score >= 2
    ) {
      wellbeingTrend = 'improving';
    } else if (
      lastPt.score <= ADAPTIVE_LOAD_CONFIG.lowWellbeingMaxScore &&
      prevPt.score <= ADAPTIVE_LOAD_CONFIG.lowWellbeingMaxScore
    ) {
      wellbeingTrend = 'declining';
    } else {
      wellbeingTrend = 'stable';
    }
  }

  // 3. Мультиспортивная нагрузка за 7 / 14 / 30 дней и базовый фон
  const items7d = allActivities.filter(
    (item) => item.daysAgo >= 0 && item.daysAgo < ADAPTIVE_LOAD_CONFIG.recentWindowDays
  );
  const items14d = allActivities.filter(
    (item) => item.daysAgo >= 0 && item.daysAgo < ADAPTIVE_LOAD_CONFIG.extendedWindowDays
  );
  const items30d = allActivities.filter((item) => item.daysAgo >= 0 && item.daysAgo < 30);

  const load7dUnits = items7d.reduce((acc, i) => acc + i.normalizedUnits, 0);
  const load14dUnits = items14d.reduce((acc, i) => acc + i.normalizedUnits, 0);
  const load30dUnits = items30d.reduce((acc, i) => acc + i.normalizedUnits, 0);

  // Базовая недельная нагрузка (предыдущие 3 недели 7..27 дней назад) для сравнения всплеска
  const priorBaselineItems = allActivities.filter(
    (item) =>
      item.daysAgo >= ADAPTIVE_LOAD_CONFIG.recentWindowDays &&
      item.daysAgo < ADAPTIVE_LOAD_CONFIG.baselineWindowDays
  );
  const priorActiveWeeks = new Set(priorBaselineItems.map((i) => Math.floor(i.daysAgo / 7)));
  const weeklyBaselineUnits =
    priorActiveWeeks.size >= 2
      ? Math.round(
          priorBaselineItems.reduce((acc, i) => acc + i.normalizedUnits, 0) /
            Math.max(1, priorActiveWeeks.size)
        )
      : null;

  const activeDays7dSet = new Set(items7d.map((i) => i.date));
  const activeDays7d = activeDays7dSet.size;
  const restDays7d = Math.max(0, 7 - activeDays7d);
  const consecutiveActiveDays = computeConsecutiveActiveDays(allActivities);
  const highIntensitySessions7d = items7d.filter((i) => i.isHighIntensity).length;

  const sportBreakdown7d = buildSportBreakdown(items7d);
  const sportBreakdown30d = buildSportBreakdown(items30d);

  // 4. Проверка боли из WellbeingCheckin (SafetyGuard)
  const painState = resolveWellbeingPainStatePure(checkins, now);
  const latestFreshCheckin = [...checkins]
    .filter((c) => {
      if (!c || typeof c.date !== 'string') return false;
      const d = getCalendarDaysAgo(c.date, now);
      return d !== null && d >= 0 && d <= 3;
    })
    .sort((a, b) => (b.date || '').localeCompare(a.date || '') || (b.createdAt || 0) - (a.createdAt || 0))[0];

  const maxActiveMusclePain = painState.painByMuscle
    ? Object.values(painState.painByMuscle).reduce<number>(
        (max, v) => (typeof v === 'number' && Number.isFinite(v) && v > max ? v : max),
        0
      )
    : 0;
  const maxActivePainLevel = Math.max(painState.generalPainLevel || 0, maxActiveMusclePain);
  const hasFreshPain =
    painState.wellbeingFreshnessStatus === 'fresh' && maxActivePainLevel >= 1;
  const hasSeverePain =
    painState.wellbeingFreshnessStatus === 'fresh' && maxActivePainLevel >= 3;
  const hasRepeatedSevereWellbeing =
    consecutiveLowRatingsCount >= 2 &&
    recentLowStreakItems.slice(0, 2).every((p) => p.score === 1);
  const hasSuddenSevereDrop =
    ratedNewestFirst.length >= 2 &&
    ratedNewestFirst[0].score === 1 &&
    ratedNewestFirst[1].score >= 4 &&
    hasFreshPain;

  // 5. Проверка достаточности данных (Сценарий 8)
  const totalCompletedActivities = allActivities.length;
  const hasEnoughData = totalCompletedActivities >= ADAPTIVE_LOAD_CONFIG.minTotalSessionsForAnalysis;

  let candidate: AdaptiveRecommendation | null = null;
  let status: AdaptiveLoadOverallStatus = 'stable_normal';
  let summaryMessage = 'Нагрузка и самочувствие сбалансированы. Продолжайте в текущем режиме.';

  // Приоритет 1 (Сценарий 9): Боль или резкое тяжёлое ухудшение состояния (даже при короткой истории!)
  if (hasSeverePain || (hasFreshPain && consecutiveLowRatingsCount >= 1) || hasRepeatedSevereWellbeing || hasSuddenSevereDrop) {
    status = 'pain_or_severe_fatigue';
    summaryMessage =
      'Зафиксирована боль или выраженное ухудшение самочувствия. Повышение нагрузки заблокировано.';

    const painEvidence: string[] = [];
    if (hasFreshPain && latestFreshCheckin) {
      painEvidence.push(
        `${formatShortRuDate(latestFreshCheckin.date)}: отмечена боль (${maxActivePainLevel}/10)`
      );
    }
    for (const pt of ratedNewestFirst.slice(0, 3)) {
      if (pt.score <= 2) {
        painEvidence.push(
          `${formatShortRuDate(pt.date)} (${pt.sessionName}): оценка ${pt.score}/5 — ${pt.labelRu}`
        );
      }
    }
    if (load7dUnits > 0) {
      painEvidence.push(`Нагрузка за 7 дней: ${load7dUnits} у.е. (${items7d.length} тр.)`);
    }

    const diffs = buildActiveProgramWeightDiffs(
      programs,
      workouts,
      ADAPTIVE_LOAD_CONFIG.painWeightReductionRatio
    );
    const sigTrigger = [
      'pain',
      maxActivePainLevel,
      latestFreshCheckin?.id || 'no_checkin',
      recentLowStreakItems.map((p) => `${p.sessionId}:${p.score}`).join(','),
      items7d.map((i) => i.id).slice(0, 3).join(','),
    ].join('|');

    candidate = {
      id: `rec_pain_${sigTrigger}`,
      signature: sigTrigger,
      category: 'pain_or_severe_fatigue',
      severity: 'critical',
      title: 'Боль или выраженное ухудшение самочувствия',
      explanation:
        'Зафиксированы сигналы боли или крайне тяжёлой переносимости нагрузки. Продолжать работу через боль или повышать веса небезопасно.',
      evidence: painEvidence,
      proposedChange:
        diffs.length > 0
          ? 'Временно снизить рабочие веса на 15%, убрать провоцирующие движения и сделать паузу 1–2 дня для восстановления.'
          : 'Прекратить нагрузку на беспокоящую область, временно снизить интенсивность и взять 1–2 дня восстановления.',
      proposedActionKind: diffs.length > 0 ? 'reduce_program_weights' : 'add_rest_day_note',
      weightReductionRatio: ADAPTIVE_LOAD_CONFIG.painWeightReductionRatio,
      exerciseDiffs: diffs.length > 0 ? diffs : undefined,
      medicalNotice:
        'Если боль или выраженное ухудшение самочувствия сохраняются, прекратите нагрузку на эту зону и обратитесь к врачу или профильному специалисту.',
      requiresMedicalAttention: true,
      createdAt: now.getTime(),
    };
  } else if (!hasEnoughData) {
    // Сценарий 8: Недостаточно данных
    status = 'insufficient_data';
    summaryMessage =
      'Недостаточно данных для надёжных выводов по трендам нагрузки и самочувствия. Фиксируйте тренировки и оценки после занятий.';
    candidate = null;
  } else {
    // Определяем факт высокой/накопленной мультиспортивной нагрузки (Сценарий 2)
    const hasMultipleSportsInWeek = sportBreakdown7d.length >= 2;
    const isHighMultiSportLoad =
      load7dUnits >= ADAPTIVE_LOAD_CONFIG.highLoad7dUnitsThreshold ||
      (load7dUnits >= ADAPTIVE_LOAD_CONFIG.elevatedLoad7dUnitsThreshold &&
        (consecutiveActiveDays >= ADAPTIVE_LOAD_CONFIG.consecutiveActiveDaysWarningThreshold ||
          highIntensitySessions7d >= ADAPTIVE_LOAD_CONFIG.highIntensityCount7dThreshold ||
          restDays7d <= 1)) ||
      (hasMultipleSportsInWeek &&
        items7d.length >= ADAPTIVE_LOAD_CONFIG.highSessionsCount7dThreshold &&
        restDays7d <= 2) ||
      (weeklyBaselineUnits !== null &&
        weeklyBaselineUnits >= 500 &&
        load7dUnits >= weeklyBaselineUnits * ADAPTIVE_LOAD_CONFIG.loadSpikeRatioThreshold &&
        items7d.length >= 4);

    const isLowOrModerateLoad =
      load7dUnits <= ADAPTIVE_LOAD_CONFIG.lowOrNormalLoad7dCeilingUnits &&
      !isHighMultiSportLoad &&
      items7d.length <= 2 &&
      consecutiveActiveDays < ADAPTIVE_LOAD_CONFIG.consecutiveActiveDaysWarningThreshold &&
      highIntensitySessions7d === 0;

    // Приоритет 2 (Сценарий 1 & Сценарий 3): 2+ низкие оценки (1 или 2) подряд
    if (consecutiveLowRatingsCount >= 2) {
      if (isLowOrModerateLoad) {
        // Сценарий 3: плохое самочувствие при нормальной/низкой тренировочной нагрузке
        status = 'non_training_fatigue';
        summaryMessage =
          'Самочувствие снижено, хотя тренировочная нагрузка за последние дни умеренная.';

        const evidence = recentLowStreakItems.slice(0, 4).map(
          (pt) => `${formatShortRuDate(pt.date)} (${pt.sessionName}): ${pt.score}/5 — ${pt.labelRu}`
        );
        evidence.push(
          `Суммарная нагрузка за 7 дней: ${load7dUnits} у.е. (${items7d.length} тр., ${restDays7d} дн. отдыха)`
        );

        const sigTrigger = [
          'non_training_fatigue',
          recentLowStreakItems.slice(0, 3).map((p) => `${p.sessionId}:${p.score}`).join(','),
          Math.round(load7dUnits / 100),
        ].join('|');

        candidate = {
          id: `rec_nontrain_${sigTrigger}`,
          signature: sigTrigger,
          category: 'non_training_fatigue',
          severity: 'advisory',
          title: 'Снижение самочувствия при умеренной нагрузке',
          explanation:
            'Несколько оценок подряд низкие, но суммарная нагрузка по тренировкам оставалась умеренной. Причина может быть не только в зале: сон, стресс, питание или общее восстановление.',
          evidence,
          proposedChange:
            'Не повышать интенсивность на ближайшей тренировке, обратить внимание на сон и восстановление или провести занятие в облегчённом темпе.',
          proposedActionKind: 'add_rest_day_note',
          createdAt: now.getTime(),
        };
      } else {
        // Сценарий 1: усталость на фоне регулярных / повышенных тренировок (или мультиспорта)
        status = 'fatigue_warning';
        summaryMessage =
          'Несколько тренировок подряд оценены тяжело. Рекомендуется временное снижение нагрузки.';

        const evidence = recentLowStreakItems.slice(0, 4).map(
          (pt) => `${formatShortRuDate(pt.date)} (${pt.sessionName}): ${pt.score}/5 — ${pt.labelRu}`
        );
        if (sportBreakdown7d.length > 0) {
          const breakdownText = sportBreakdown7d
            .map((s) => `${s.labelRu}: ${s.sessionsCount} (${s.normalizedUnits} у.е.)`)
            .join(' · ');
          evidence.push(`Нагрузка за 7 дней: ${load7dUnits} у.е. (${breakdownText})`);
        }
        if (consecutiveActiveDays >= 3) {
          evidence.push(`Серия дней с нагрузкой подряд: ${consecutiveActiveDays}`);
        }

        const diffs = buildActiveProgramWeightDiffs(
          programs,
          workouts,
          ADAPTIVE_LOAD_CONFIG.fatigueWeightReductionRatio
        );
        const sigTrigger = [
          'consecutive_low',
          recentLowStreakItems.slice(0, 4).map((p) => `${p.sessionId}:${p.score}`).join(','),
          items7d.map((i) => i.id).slice(0, 4).join(','),
        ].join('|');

        candidate = {
          id: `rec_fatigue_${sigTrigger}`,
          signature: sigTrigger,
          category: 'consecutive_low_wellbeing',
          severity: 'warning',
          title: 'Несколько тренировок подряд дались тяжело',
          explanation: isHighMultiSportLoad
            ? 'Повторяющиеся низкие оценки самочувствия совпали с высокой накопленной нагрузкой. Организм не успевает полностью восстанавливаться.'
            : 'Несколько занятий подряд прошли с тяжёлым самочувствием. Временное облегчение поможет восстановить качество работы и избежать перетренированности.',
          evidence,
          proposedChange:
            diffs.length > 0
              ? 'Снизить рабочие веса программы на 10% на ближайший цикл и добавить 1 день отдыха.'
              : 'Запланировать день отдыха или провести следующую тренировку с пониженной интенсивностью (без тяжёлых подходов).',
          proposedActionKind: diffs.length > 0 ? 'reduce_program_weights' : 'add_rest_day_note',
          weightReductionRatio: ADAPTIVE_LOAD_CONFIG.fatigueWeightReductionRatio,
          exerciseDiffs: diffs.length > 0 ? diffs : undefined,
          createdAt: now.getTime(),
        };
      }
    } else if (isHighMultiSportLoad && wellbeingTrend !== 'improving') {
      // Приоритет 3 (Сценарий 2): Высокая мультиспортивная нагрузка (даже при пропусках оценок — Сценарий 6!)
      status = 'overload_warning';
      summaryMessage =
        'Накопилась высокая нагрузка за последние дни с учётом всех видов активности.';

      const breakdownStr = sportBreakdown7d
        .map((s) => `${s.labelRu}: ${s.sessionsCount} тр. · ${s.totalMinutes} мин (${s.normalizedUnits} у.е.)`)
        .join('; ');
      const evidence: string[] = [
        `Суммарно за 7 дней: ${items7d.length} тр., ${load7dUnits} у.е., дней отдыха: ${restDays7d}`,
        `Состав нагрузки: ${breakdownStr}`,
      ];
      if (consecutiveActiveDays >= ADAPTIVE_LOAD_CONFIG.consecutiveActiveDaysWarningThreshold) {
        evidence.push(`Тренировки без полноценного дня отдыха: ${consecutiveActiveDays} дн. подряд`);
      }
      if (highIntensitySessions7d >= ADAPTIVE_LOAD_CONFIG.highIntensityCount7dThreshold) {
        evidence.push(`Высокоинтенсивных сессий за неделю: ${highIntensitySessions7d}`);
      }

      const diffs = buildActiveProgramWeightDiffs(
        programs,
        workouts,
        ADAPTIVE_LOAD_CONFIG.fatigueWeightReductionRatio
      );
      const sigTrigger = [
        'multi_sport_overload',
        items7d.map((i) => i.id).join(','),
        Math.round(load7dUnits / 100),
      ].join('|');

      candidate = {
        id: `rec_overload_${sigTrigger}`,
        signature: sigTrigger,
        category: 'multi_sport_overload',
        severity: 'warning',
        title: 'Высокая нагрузка за последние дни',
        explanation: hasMultipleSportsInWeek
          ? 'Суммарный объём силовых тренировок и других видов спорта за последние дни высок, а времени на восстановление было мало.'
          : 'За последние дни накопилось много нагрузочных тренировок подряд при дефиците дней отдыха.',
        evidence,
        proposedChange:
          diffs.length > 0
            ? 'Добавить 1–2 дня отдыха или временно облегчить силовые рабочие веса на 10% до восстановления.'
            : 'Запланировать 1–2 дня отдыха или заменить ближайшую тяжёлую сессию на лёгкую восстановительную.',
        proposedActionKind: diffs.length > 0 ? 'reduce_program_weights' : 'add_rest_day_note',
        weightReductionRatio: ADAPTIVE_LOAD_CONFIG.fatigueWeightReductionRatio,
        exerciseDiffs: diffs.length > 0 ? diffs : undefined,
        createdAt: now.getTime(),
      };
    } else if (wellbeingTrend === 'improving') {
      // Сценарий 5: Положительная динамика — старые предупреждения снимаются, автоповышения веса НЕТ
      status = 'recovering_positive';
      summaryMessage =
        'Самочувствие улучшается по сравнению с прошлыми занятиями. Можно спокойно придерживаться текущего плана без резкого форсирования нагрузки.';
      candidate = null;
    } else {
      // Сценарий 4 (оценки ~3 «нормально») и Сценарий 6 (много пропусков без перегрузки)
      status = 'stable_normal';
      summaryMessage =
        ratedSessionsCount > 0
          ? 'Самочувствие и нагрузка в рабочем диапазоне. Продолжаем наблюдение в текущем режиме.'
          : 'Физическая нагрузка в норме. Оценка самочувствия после тренировок остаётся на ваше усмотрение.';
      candidate = null;
    }
  }

  // 6. Сценарий 7: Подавление уже отклонённых (или уже принятых при тех же данных) рекомендаций
  let activeRecommendation: AdaptiveRecommendation | null = candidate;
  let suppressedRecommendation: AdaptiveRecommendation | null = null;

  if (candidate) {
    const matchingDecision = recHistory.find(
      (entry) =>
        entry &&
        entry.signature === candidate.signature &&
        (entry.status === 'dismissed' || entry.status === 'accepted')
    );
    if (matchingDecision) {
      activeRecommendation = null;
      suppressedRecommendation = candidate;
    }
  }

  // Безопасность прежде всего: автоповышение веса/нагрузки по оценкам самочувствия всегда запрещено
  const allowLoadIncrease = false;

  return {
    status,
    hasEnoughData,
    allowLoadIncrease,
    summaryMessage,
    ratedSessionsCount,
    skippedSessionsCount,
    lowRatingSessionsCount,
    averageWellbeingScore,
    wellbeingSeries,
    consecutiveLowRatingsCount,
    wellbeingTrend,
    totalCompletedActivities,
    load7dUnits,
    load14dUnits,
    load30dUnits,
    weeklyBaselineUnits,
    activeDays7d,
    restDays7d,
    consecutiveActiveDays,
    highIntensitySessions7d,
    sportBreakdown7d,
    sportBreakdown30d,
    activeRecommendation,
    suppressedRecommendation,
  };
}

/**
 * Создаёт обновлённый список программ после явного согласия пользователя на рекомендацию снизить веса.
 * Чистая функция — вызывается ТОЛЬКО при нажатии «Принять рекомендацию».
 */
export function applyRecommendationDiffsToPrograms(
  programs: WorkoutProgram[],
  recommendation: AdaptiveRecommendation
): {
  updatedPrograms: WorkoutProgram[];
  appliedChangesSummary: string[];
} {
  if (
    !recommendation.exerciseDiffs ||
    recommendation.exerciseDiffs.length === 0 ||
    recommendation.proposedActionKind !== 'reduce_program_weights'
  ) {
    return { updatedPrograms: programs, appliedChangesSummary: [] };
  }

  const diffsByTarget = new Map<string, AdaptiveRecommendationExerciseDiff>();
  for (const d of recommendation.exerciseDiffs) {
    diffsByTarget.set(`${d.programId}::${d.dayId}::${d.exerciseIndex}`, d);
  }

  const appliedChangesSummary: string[] = [];
  const updatedPrograms = programs.map((prog) => {
    const matchesProg = recommendation.exerciseDiffs!.some((d) => d.programId === prog.id);
    if (!matchesProg) return prog;

    return {
      ...prog,
      workouts: (prog.workouts || []).map((day) => ({
        ...day,
        exercises: (day.exercises || []).map((ex, exIdx) => {
          const diff = diffsByTarget.get(`${prog.id}::${day.id}::${exIdx}`);
          if (!diff) return ex;
          appliedChangesSummary.push(
            `${ex.name}: ${diff.currentWeightKg} → ${diff.proposedWeightKg} кг`
          );
          return {
            ...ex,
            targetWeight: diff.proposedWeightKg,
          };
        }),
      })),
    };
  });

  return { updatedPrograms, appliedChangesSummary };
}

export function buildRecommendationHistoryEntry(
  recommendation: AdaptiveRecommendation,
  status: 'accepted' | 'dismissed',
  appliedDetails?: string,
  now: Date = new Date()
): AdaptiveRecommendationHistoryEntry {
  return {
    id: `rec_dec_${now.getTime()}_${Math.random().toString(36).slice(2, 7)}`,
    recommendationId: recommendation.id,
    signature: recommendation.signature,
    category: recommendation.category,
    severity: recommendation.severity,
    title: recommendation.title,
    explanation: recommendation.explanation,
    evidence: [...recommendation.evidence],
    proposedChange: recommendation.proposedChange,
    status,
    decidedAt: now.getTime(),
    decidedDate: formatLocalIsoDate(now),
    appliedDetails,
  };
}
