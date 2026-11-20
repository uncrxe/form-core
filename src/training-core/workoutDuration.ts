export interface WorkoutTimingInput {
  startTimestamp?: number;
  endTimestamp?: number;
  accumulatedPausedMs?: number;
  pausedAtTimestamp?: number | null;
  durationSeconds?: number;
  durationMinutes?: number;
}

export interface NormalizedWorkoutTiming {
  startTimestamp: number;
  endTimestamp?: number;
  accumulatedPausedMs: number;
  pausedAtTimestamp: number | null;
}

export interface FinalizedWorkoutTiming {
  startTimestamp: number;
  endTimestamp: number;
  accumulatedPausedMs: number;
  pausedAtTimestamp: null;
  durationSeconds: number;
  durationMinutes: number;
}

const isFinitePositiveOrZero = (val: unknown): val is number =>
  typeof val === 'number' && Number.isFinite(val) && val >= 0;

const MAX_WORKOUT_DURATION_MS = 24 * 3600 * 1000; // 24 hours safety clamp against extreme clock jumps

/**
 * Calculates active workout elapsed time in milliseconds using timestamps
 * rather than interval ticks, accurately subtracting accumulated and active pauses.
 */
export function calculateElapsedDurationMs(
  timing: WorkoutTimingInput | null | undefined,
  nowMs: number = Date.now()
): number {
  if (!timing) return 0;

  const safeNow = isFinitePositiveOrZero(nowMs) ? nowMs : Date.now();
  const hasStart = isFinitePositiveOrZero(timing.startTimestamp);

  if (hasStart) {
    const startTs = timing.startTimestamp!;
    if (startTs > safeNow) {
      return 0; // Guard against clock jumping backward or future startTimestamp
    }

    let effectiveEndMs = safeNow;

    if (isFinitePositiveOrZero(timing.endTimestamp)) {
      effectiveEndMs = Math.max(startTs, timing.endTimestamp!);
    } else if (isFinitePositiveOrZero(timing.pausedAtTimestamp)) {
      effectiveEndMs = Math.max(startTs, timing.pausedAtTimestamp!);
    } else {
      effectiveEndMs = Math.max(startTs, safeNow);
    }

    const accumulatedPause = isFinitePositiveOrZero(timing.accumulatedPausedMs)
      ? timing.accumulatedPausedMs!
      : 0;

    const rawElapsedMs = Math.max(0, effectiveEndMs - startTs - accumulatedPause);
    return Math.min(MAX_WORKOUT_DURATION_MS, rawElapsedMs);
  }

  // Legacy / fallback path when startTimestamp is missing
  if (isFinitePositiveOrZero(timing.durationSeconds)) {
    return Math.min(MAX_WORKOUT_DURATION_MS, Math.round(timing.durationSeconds! * 1000));
  }
  if (isFinitePositiveOrZero(timing.durationMinutes)) {
    return Math.min(MAX_WORKOUT_DURATION_MS, Math.round(timing.durationMinutes! * 60 * 1000));
  }

  return 0;
}

/**
 * Calculates elapsed workout duration in whole seconds (floored, matching live stopwatch behavior).
 */
export function calculateElapsedDurationSeconds(
  timing: WorkoutTimingInput | null | undefined,
  nowMs: number = Date.now()
): number {
  return Math.max(0, Math.floor(calculateElapsedDurationMs(timing, nowMs) / 1000));
}

/**
 * Pauses an active workout timer by recording pausedAtTimestamp.
 */
export function pauseWorkoutTiming(
  timing: WorkoutTimingInput,
  nowMs: number = Date.now()
): NormalizedWorkoutTiming {
  const safeNow = isFinitePositiveOrZero(nowMs) ? nowMs : Date.now();
  const startTimestamp = isFinitePositiveOrZero(timing.startTimestamp)
    ? timing.startTimestamp!
    : safeNow -
      (isFinitePositiveOrZero(timing.durationMinutes) ? timing.durationMinutes! * 60 * 1000 : 0);
  const accumulatedPausedMs = isFinitePositiveOrZero(timing.accumulatedPausedMs)
    ? timing.accumulatedPausedMs!
    : 0;

  if (isFinitePositiveOrZero(timing.pausedAtTimestamp)) {
    return {
      startTimestamp,
      accumulatedPausedMs,
      pausedAtTimestamp: timing.pausedAtTimestamp!,
    };
  }

  return {
    startTimestamp,
    accumulatedPausedMs,
    pausedAtTimestamp: Math.max(startTimestamp, safeNow),
  };
}

/**
 * Resumes a paused workout timer by accumulating paused interval into accumulatedPausedMs.
 */
export function resumeWorkoutTiming(
  timing: WorkoutTimingInput,
  nowMs: number = Date.now()
): NormalizedWorkoutTiming {
  const safeNow = isFinitePositiveOrZero(nowMs) ? nowMs : Date.now();
  const startTimestamp = isFinitePositiveOrZero(timing.startTimestamp)
    ? timing.startTimestamp!
    : safeNow;
  const baseAccumulated = isFinitePositiveOrZero(timing.accumulatedPausedMs)
    ? timing.accumulatedPausedMs!
    : 0;

  if (!isFinitePositiveOrZero(timing.pausedAtTimestamp)) {
    return {
      startTimestamp,
      accumulatedPausedMs: baseAccumulated,
      pausedAtTimestamp: null,
    };
  }

  const pauseDeltaMs = Math.max(0, safeNow - timing.pausedAtTimestamp!);
  return {
    startTimestamp,
    accumulatedPausedMs: baseAccumulated + pauseDeltaMs,
    pausedAtTimestamp: null,
  };
}

/**
 * Finalizes timing when finishing a workout, fixing endTimestamp and computing duration.
 * If the workout is currently paused at completion time, the final pause interval is excluded.
 */
export function finalizeWorkoutTiming(
  timing: WorkoutTimingInput,
  endTimestamp: number = Date.now()
): FinalizedWorkoutTiming {
  const safeEnd = isFinitePositiveOrZero(endTimestamp) ? endTimestamp : Date.now();
  const startTimestamp = isFinitePositiveOrZero(timing.startTimestamp)
    ? Math.min(timing.startTimestamp!, safeEnd)
    : safeEnd -
      (isFinitePositiveOrZero(timing.durationSeconds)
        ? timing.durationSeconds! * 1000
        : isFinitePositiveOrZero(timing.durationMinutes)
        ? timing.durationMinutes! * 60 * 1000
        : 0);

  let accumulatedPausedMs = isFinitePositiveOrZero(timing.accumulatedPausedMs)
    ? timing.accumulatedPausedMs!
    : 0;

  if (isFinitePositiveOrZero(timing.pausedAtTimestamp)) {
    const activePauseEnd = Math.max(startTimestamp, timing.pausedAtTimestamp!);
    accumulatedPausedMs += Math.max(0, safeEnd - activePauseEnd);
  }

  const elapsedMs = Math.min(
    MAX_WORKOUT_DURATION_MS,
    Math.max(0, safeEnd - startTimestamp - accumulatedPausedMs)
  );
  const durationSeconds = Math.max(0, Math.floor(elapsedMs / 1000));
  const durationMinutes = Math.max(1, Math.round(durationSeconds / 60));

  return {
    startTimestamp,
    endTimestamp: safeEnd,
    accumulatedPausedMs,
    pausedAtTimestamp: null,
    durationSeconds,
    durationMinutes,
  };
}

/**
 * Resolves exact duration in seconds for a completed (or legacy) WorkoutSession.
 * Handles both timestamped sessions and legacy sessions that only store durationMinutes.
 */
export function resolveSessionDurationSeconds(
  session: WorkoutTimingInput | null | undefined
): number {
  if (!session) return 0;

  if (isFinitePositiveOrZero(session.durationSeconds)) {
    return Math.round(session.durationSeconds!);
  }

  if (
    isFinitePositiveOrZero(session.startTimestamp) &&
    isFinitePositiveOrZero(session.endTimestamp)
  ) {
    return calculateElapsedDurationSeconds(session, session.endTimestamp!);
  }

  if (isFinitePositiveOrZero(session.durationMinutes)) {
    return Math.round(session.durationMinutes! * 60);
  }

  return 0;
}

/**
 * Formats seconds into "ЧЧ:ММ:СС" (e.g. "01:24:05", "00:05:12").
 */
export function formatDurationHMS(totalSeconds: number): string {
  const safe = isFinitePositiveOrZero(totalSeconds) ? Math.floor(totalSeconds) : 0;
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  const seconds = safe % 60;

  const hh = String(hours).padStart(2, '0');
  const mm = String(minutes).padStart(2, '0');
  const ss = String(seconds).padStart(2, '0');
  return `${hh}:${mm}:${ss}`;
}

/**
 * Formats seconds into compact Russian display:
 * - >= 1 hour with minutes: "1 ч 24 мин"
 * - >= 1 hour exact: "2 ч"
 * - >= 1 minute: "24 мин"
 * - < 1 minute: "42 сек"
 */
export function formatDurationCompact(totalSeconds: number): string {
  const safe = isFinitePositiveOrZero(totalSeconds) ? Math.floor(totalSeconds) : 0;
  if (safe >= 3600) {
    const hours = Math.floor(safe / 3600);
    const minutes = Math.floor((safe % 3600) / 60);
    return minutes > 0 ? `${hours} ч ${minutes} мин` : `${hours} ч`;
  }
  if (safe >= 60) {
    const minutes = Math.floor(safe / 60);
    return `${minutes} мин`;
  }
  return `${safe} сек`;
}
