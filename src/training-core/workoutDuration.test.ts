import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import {
  calculateElapsedDurationMs,
  calculateElapsedDurationSeconds,
  pauseWorkoutTiming,
  resumeWorkoutTiming,
  finalizeWorkoutTiming,
  resolveSessionDurationSeconds,
  formatDurationHMS,
  formatDurationCompact,
} from './workoutDuration';

describe('workoutDuration independent audit edge cases', () => {
  it('calculates elapsed duration from startTimestamp and current/end timestamp across app minimize', () => {
    const startTimestamp = 1_700_000_000_000;
    const afterMinimizeMs = startTimestamp + (1 * 3600 + 24 * 60 + 5) * 1000;

    const elapsedSec = calculateElapsedDurationSeconds({ startTimestamp }, afterMinimizeMs);
    assert.equal(elapsedSec, 5045);
    assert.equal(formatDurationCompact(elapsedSec), '1 ч 24 мин');
    assert.equal(formatDurationHMS(elapsedSec), '01:24:05');
  });

  it('freezes elapsed duration while paused and excludes paused duration after resume', () => {
    const t0 = 1_700_000_000_000;
    let timing = {
      startTimestamp: t0,
      accumulatedPausedMs: 0,
      pausedAtTimestamp: null as number | null,
    };

    assert.equal(calculateElapsedDurationSeconds(timing, t0 + 30_000), 30);

    timing = pauseWorkoutTiming(timing, t0 + 30_000);
    assert.equal(timing.pausedAtTimestamp, t0 + 30_000);
    assert.equal(calculateElapsedDurationSeconds(timing, t0 + 630_000), 30);

    timing = resumeWorkoutTiming(timing, t0 + 120_000);
    assert.equal(timing.pausedAtTimestamp, null);
    assert.equal(timing.accumulatedPausedMs, 90_000);
    assert.equal(calculateElapsedDurationSeconds(timing, t0 + 150_000), 60);

    timing = pauseWorkoutTiming(timing, t0 + 165_000);
    timing = resumeWorkoutTiming(timing, t0 + 185_000);
    const finalized = finalizeWorkoutTiming(timing, t0 + 200_000);

    assert.equal(finalized.startTimestamp, t0);
    assert.equal(finalized.endTimestamp, t0 + 200_000);
    assert.equal(finalized.accumulatedPausedMs, 110_000);
    assert.equal(finalized.durationSeconds, 90);
    assert.equal(finalized.durationMinutes, 2);
  });

  it('handles multiple (3+) consecutive pause and resume cycles correctly', () => {
    const t0 = 1_700_000_000_000;
    let timing = {
      startTimestamp: t0,
      accumulatedPausedMs: 0,
      pausedAtTimestamp: null as number | null,
    };

    // Cycle 1: pause at +10s, resume at +25s (15s paused)
    timing = pauseWorkoutTiming(timing, t0 + 10_000);
    timing = resumeWorkoutTiming(timing, t0 + 25_000);

    // Cycle 2: pause at +50s, resume at +110s (60s paused)
    timing = pauseWorkoutTiming(timing, t0 + 50_000);
    timing = resumeWorkoutTiming(timing, t0 + 110_000);

    // Cycle 3: pause at +130s, resume at +200s (70s paused)
    timing = pauseWorkoutTiming(timing, t0 + 130_000);
    timing = resumeWorkoutTiming(timing, t0 + 200_000);

    const finalized = finalizeWorkoutTiming(timing, t0 + 300_000);
    // Total elapsed = 300s wall clock - (15 + 60 + 70)s paused = 300 - 145 = 155s active
    assert.equal(finalized.accumulatedPausedMs, 145_000);
    assert.equal(finalized.durationSeconds, 155);
  });

  it('excludes trailing active pause when finishing workout while paused', () => {
    const t0 = 1_700_000_000_000;
    let timing = {
      startTimestamp: t0,
      accumulatedPausedMs: 0,
      pausedAtTimestamp: null as number | null,
    };

    timing = pauseWorkoutTiming(timing, t0 + 45_000);
    const finalized = finalizeWorkoutTiming(timing, t0 + 300_000);

    assert.equal(finalized.durationSeconds, 45);
    assert.equal(finalized.durationMinutes, 1);
    assert.equal(finalized.pausedAtTimestamp, null);
    assert.equal(finalized.accumulatedPausedMs, 255_000);
  });

  it('handles system time changes (clock skew backward and forward) gracefully without negative duration', () => {
    const t0 = 1_700_000_000_000;
    const timing = {
      startTimestamp: t0,
      accumulatedPausedMs: 0,
      pausedAtTimestamp: null,
    };

    // Clock jumped backward to before startTimestamp
    assert.equal(calculateElapsedDurationSeconds(timing, t0 - 10_000), 0);

    // Clock jumped forward by 4 hours
    const finalized = finalizeWorkoutTiming(timing, t0 + 4 * 3600 * 1000);
    assert.equal(finalized.durationSeconds, 14400);
    assert.equal(finalized.durationMinutes, 240);
  });

  it('supports legacy workout sessions without timestamps and edge values (0s, <1 min, 1 min, several hours)', () => {
    assert.equal(resolveSessionDurationSeconds({ durationMinutes: 52 }), 52 * 60);
    assert.equal(formatDurationCompact(resolveSessionDurationSeconds({ durationMinutes: 84 })), '1 ч 24 мин');
    assert.equal(formatDurationCompact(resolveSessionDurationSeconds({ durationMinutes: 45 })), '45 мин');
    assert.equal(resolveSessionDurationSeconds({ durationMinutes: 0 }), 0);

    // Edge values formatting
    assert.equal(formatDurationCompact(0), '0 сек');
    assert.equal(formatDurationCompact(30), '30 сек');
    assert.equal(formatDurationCompact(60), '1 мин');
    assert.equal(formatDurationCompact(14400), '4 ч');
    assert.equal(formatDurationHMS(0), '00:00:00');
    assert.equal(formatDurationHMS(45), '00:00:45');
    assert.equal(formatDurationHMS(3665), '01:01:05');
  });

  it('guards against corrupted or out-of-order timestamps', () => {
    const t0 = 1_700_000_000_000;
    assert.equal(calculateElapsedDurationMs({ startTimestamp: t0, endTimestamp: t0 - 5000 }), 0);
    assert.equal(calculateElapsedDurationSeconds(null), 0);
    assert.equal(formatDurationHMS(-10), '00:00:00');
    assert.equal(formatDurationCompact(-5), '0 сек');
  });
});
