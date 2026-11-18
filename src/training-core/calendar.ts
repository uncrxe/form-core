import { SportSession, WeeklyScheduleDay, WorkoutSession } from '../types/workout';
import { formatLocalIsoDate } from './dateUtils';

export type CalendarDayStatus = 'completed' | 'skipped' | 'none';
export type HeatmapDayStatus = CalendarDayStatus | 'future';

export interface AnnualCalendarSquare {
  dateStr: string;
  dayOfYear: number;
  weekIndex: number;
  dayOfWeekIndex: number; // 0 = Mon, 6 = Sun
  status: HeatmapDayStatus;
  isToday: boolean;
  completedWorkouts: WorkoutSession[];
}

export interface AnnualCalendarData {
  year: number;
  squares: AnnualCalendarSquare[];
  completedDaysCount: number;
  completedWorkoutsCount: number;
  missedCount: number;
  totalDays: number;
}

export function isValidIsoDateString(value: unknown): value is string {
  return typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value);
}

export function getWorkoutsPluralRu(count: number): string {
  const abs = Math.abs(Math.trunc(count));
  const mod10 = abs % 10;
  const mod100 = abs % 100;
  if (mod10 === 1 && mod100 !== 11) return 'тренировка';
  if (mod10 >= 2 && mod10 <= 4 && (mod100 < 10 || mod100 >= 20)) return 'тренировки';
  return 'тренировок';
}

export function getCompletedWorkoutSessions(
  sessions: WorkoutSession[] | null | undefined
): WorkoutSession[] {
  if (!Array.isArray(sessions)) return [];
  return sessions.filter(
    (s): s is WorkoutSession =>
      Boolean(s && s.status === 'completed' && isValidIsoDateString(s.date))
  );
}

function getMondayBasedDayOfWeek(dateStr: string): number | null {
  if (!isValidIsoDateString(dateStr)) return null;
  const [y, m, d] = dateStr.split('-').map(Number);
  const dt = new Date(y, m - 1, d);
  if (
    dt.getFullYear() !== y ||
    dt.getMonth() !== m - 1 ||
    dt.getDate() !== d
  ) {
    return null;
  }
  return (dt.getDay() + 6) % 7;
}

/**
 * Вычисляет карту активности календаря исключительно из реальных данных:
 * - 'completed': только дни, в которых есть реально завершённая тренировка в form_workout_sessions (status === 'completed').
 * - 'skipped': только при наличии реальной запланированной тренировки и подтверждённого пропуска.
 * Прошедшие дни без тренировок никогда не помечаются автоматически как пропущенные.
 */
export function deriveRealActivityMap(params: {
  workoutSessions: WorkoutSession[] | null | undefined;
  sportSessions?: SportSession[] | null;
  weeklySchedule?: WeeklyScheduleDay[] | null;
  rawSkipMap?: Record<string, 'completed' | 'skipped' | 'none'> | null;
}): Record<string, CalendarDayStatus> {
  const result: Record<string, CalendarDayStatus> = {};
  const workouts = Array.isArray(params.workoutSessions) ? params.workoutSessions : [];
  const sports = Array.isArray(params.sportSessions) ? params.sportSessions : [];
  const schedule = Array.isArray(params.weeklySchedule) ? params.weeklySchedule : [];
  const rawSkipMap =
    params.rawSkipMap && typeof params.rawSkipMap === 'object' ? params.rawSkipMap : {};

  // 1. Зелёные дни — исключительно реально завершённые тренировки из form_workout_sessions
  for (const s of workouts) {
    if (s && s.status === 'completed' && isValidIsoDateString(s.date)) {
      result[s.date] = 'completed';
    }
  }

  // 2. Красные дни — только реальная запланированная/начатая тренировка + подтверждённый пропуск
  for (const s of workouts) {
    if (s && s.status === 'skipped' && isValidIsoDateString(s.date) && result[s.date] !== 'completed') {
      result[s.date] = 'skipped';
    }
  }

  for (const sp of sports) {
    if (sp && sp.status === 'skipped' && isValidIsoDateString(sp.date) && result[sp.date] !== 'completed') {
      result[sp.date] = 'skipped';
    }
  }

  for (const [dateStr, rawStatus] of Object.entries(rawSkipMap)) {
    if (rawStatus !== 'skipped' || !isValidIsoDateString(dateStr)) continue;
    if (result[dateStr] === 'completed') continue;

    const dow = getMondayBasedDayOfWeek(dateStr);
    if (dow === null) continue;
    const hasScheduledActivity = (schedule[dow]?.activities?.length || 0) > 0;
    if (hasScheduledActivity) {
      result[dateStr] = 'skipped';
    }
  }

  return result;
}

/**
 * Формирует годовую сетку тепловой карты календаря строго на основании реальных тренировок
 * из form_workout_sessions и подтверждённых пропусков запланированных тренировок.
 */
export function buildAnnualCalendarData(params: {
  year: number;
  workoutSessions: WorkoutSession[] | null | undefined;
  sportSessions?: SportSession[] | null;
  weeklySchedule?: WeeklyScheduleDay[] | null;
  rawActivityMap?: Record<string, 'completed' | 'skipped' | 'none'> | null;
  now?: Date;
}): AnnualCalendarData {
  const year = params.year;
  const now = params.now ?? new Date();
  const todayStr = formatLocalIsoDate(now);

  const completedWorkouts = getCompletedWorkoutSessions(params.workoutSessions);
  const completedByDate = new Map<string, WorkoutSession[]>();
  let completedWorkoutsCount = 0;

  for (const s of completedWorkouts) {
    const existing = completedByDate.get(s.date);
    if (existing) {
      existing.push(s);
    } else {
      completedByDate.set(s.date, [s]);
    }
    if (s.date.startsWith(`${year}-`)) {
      completedWorkoutsCount++;
    }
  }

  const realActivityMap = deriveRealActivityMap({
    workoutSessions: params.workoutSessions,
    sportSessions: params.sportSessions,
    weeklySchedule: params.weeklySchedule,
    rawSkipMap: params.rawActivityMap,
  });

  const isLeap = (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
  const totalDays = isLeap ? 366 : 365;
  const janFirstDayOffset = (new Date(year, 0, 1).getDay() + 6) % 7;

  const squares: AnnualCalendarSquare[] = [];
  let completedDaysCount = 0;
  let missedCount = 0;

  for (let i = 0; i < totalDays; i++) {
    const d = new Date(year, 0, 1 + i);
    const m = d.getMonth() + 1;
    const dayOfMonth = d.getDate();
    const dateStr = `${year}-${String(m).padStart(2, '0')}-${String(dayOfMonth).padStart(2, '0')}`;

    const dayOfWeekIndex = (d.getDay() + 6) % 7; // 0 = Mon, 6 = Sun
    const weekIndex = Math.floor((i + janFirstDayOffset) / 7);
    const isToday = dateStr === todayStr;
    const isFuture = dateStr > todayStr;

    const workoutsForDay = completedByDate.get(dateStr) || [];
    let status: HeatmapDayStatus = 'none';

    if (isFuture) {
      status = 'future';
    } else if (workoutsForDay.length > 0) {
      status = 'completed';
      completedDaysCount++;
    } else if (realActivityMap[dateStr] === 'skipped') {
      status = 'skipped';
      missedCount++;
    }

    squares.push({
      dateStr,
      dayOfYear: i + 1,
      weekIndex,
      dayOfWeekIndex,
      status,
      isToday,
      completedWorkouts: workoutsForDay,
    });
  }

  return {
    year,
    squares,
    completedDaysCount,
    completedWorkoutsCount,
    missedCount,
    totalDays,
  };
}
