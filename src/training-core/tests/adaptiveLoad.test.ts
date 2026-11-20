import { describe, it, beforeEach } from 'node:test';
import assert from 'node:assert/strict';
import {
  analyzeAdaptiveLoad,
  applyRecommendationDiffsToPrograms,
  getWellbeingLabelRu,
  isValidWellbeingScore,
  normalizeSportSessionLoad,
  normalizeStrengthSessionLoad,
  resolveSessionWellbeing,
} from '../adaptiveLoad';
import { formatLocalIsoDate } from '../dateUtils';
import { StorageService } from '../../services/storage';
import { resetMigrationSessionFlagForTests } from '../../services/migrations';
import {
  POST_WORKOUT_WELLBEING_LABELS,
  PostWorkoutWellbeingScore,
  SPORT_DEFINITIONS,
  SportSession,
  WellbeingCheckin,
  WorkoutProgram,
  WorkoutSession,
} from '../../types/workout';
import { evaluateWeightIncreaseSafetyFromData } from '../safetyGuard';

// ============================================================================
// In-memory Storage Shim for testing StorageService end-to-end persistence
// ============================================================================
function installMockLocalStorage() {
  const store = new Map<string, string>();
  const mockStorage = {
    get length() {
      return store.size;
    },
    clear() {
      store.clear();
    },
    getItem(key: string) {
      return store.has(key) ? store.get(key)! : null;
    },
    setItem(key: string, value: string) {
      store.set(key, String(value));
    },
    removeItem(key: string) {
      store.delete(key);
    },
    key(index: number) {
      return Array.from(store.keys())[index] ?? null;
    },
  };
  (globalThis as any).localStorage = mockStorage;
  (globalThis as any).window = {
    localStorage: mockStorage,
    dispatchEvent: () => true,
    addEventListener: () => {},
    removeEventListener: () => {},
  };
  resetMigrationSessionFlagForTests();
  return mockStorage;
}

function isoDaysAgo(daysAgo: number, now: Date): string {
  const d = new Date(now.getFullYear(), now.getMonth(), now.getDate() - daysAgo, 12, 0, 0);
  return formatLocalIsoDate(d);
}

function makeStrengthSession(
  id: string,
  daysAgo: number,
  now: Date,
  opts: {
    name?: string;
    durationMinutes?: number;
    sessionRpe?: number;
    rir?: 0 | 1 | 2 | 3 | 4;
    weightKg?: number;
    reps?: number;
    setsCount?: number;
    wellbeingStatus?: 'rated' | 'skipped';
    wellbeingScore?: PostWorkoutWellbeingScore | null;
    wellbeingAt?: number;
  } = {}
): WorkoutSession {
  const dateStr = isoDaysAgo(daysAgo, now);
  const completedAt = new Date(`${dateStr}T18:00:00`).getTime();
  const durationMinutes = opts.durationMinutes ?? 50;
  const setsCount = opts.setsCount ?? 3;
  const weightKg = opts.weightKg ?? 80;
  const reps = opts.reps ?? 8;

  const session: WorkoutSession = {
    id,
    name: opts.name ?? 'Силовая: Верх',
    date: dateStr,
    startTime: '17:00',
    completedAt,
    durationMinutes,
    durationSeconds: durationMinutes * 60,
    totalVolumeKg: setsCount * weightKg * reps,
    completedSets: setsCount,
    status: 'completed',
    sessionRpe: opts.sessionRpe,
    exercises: [
      {
        id: `ex_${id}`,
        exerciseId: 'bench_press',
        name: 'Жим штанги лежа',
        targetMuscle: 'chest',
        isBodyweight: false,
        restSeconds: 120,
        sets: Array.from({ length: setsCount }, (_, idx) => ({
          setNumber: idx + 1,
          weightKg,
          reps,
          completed: true,
          rir: opts.rir,
        })),
      },
    ],
  };

  if (opts.wellbeingStatus === 'skipped') {
    session.postWorkoutWellbeingStatus = 'skipped';
    session.postWorkoutWellbeing = null;
    session.postWorkoutWellbeingAt = opts.wellbeingAt ?? completedAt + 30_000;
  } else if (opts.wellbeingStatus === 'rated' && opts.wellbeingScore) {
    session.postWorkoutWellbeingStatus = 'rated';
    session.postWorkoutWellbeing = opts.wellbeingScore;
    session.postWorkoutWellbeingAt = opts.wellbeingAt ?? completedAt + 30_000;
  }

  return session;
}

function makeSportSession(
  id: string,
  sportType: SportSession['sportType'],
  daysAgo: number,
  now: Date,
  durationMinutes: number,
  rpe: number
): SportSession {
  const dateStr = isoDaysAgo(daysAgo, now);
  return {
    id,
    sportType,
    title: sportType === 'boxing' ? 'Спарринг бокс' : sportType === 'running' ? 'Кросс' : 'Спорт',
    date: dateStr,
    plannedDurationMinutes: durationMinutes,
    actualDurationMinutes: durationMinutes,
    intensity: rpe >= 8 ? 'high' : rpe >= 5 ? 'medium' : 'low',
    rpe,
    status: 'completed',
    completedAt: new Date(`${dateStr}T19:00:00`).getTime(),
  };
}

function makeProgram(benchKg = 80, squatKg = 100): WorkoutProgram {
  return {
    id: 'prog_test_1',
    name: 'Базовая программа',
    description: 'Тест',
    goal: 'Сила и гипертрофия',
    daysPerWeek: 3,
    isCustom: true,
    createdAt: '2026-11-01',
    status: 'active',
    workouts: [
      {
        id: 'day_1',
        dayName: 'День A — Жим и присед',
        targetMuscleGroups: ['chest', 'quads'],
        estimatedDuration: 60,
        exercises: [
          {
            exerciseId: 'bench_press',
            name: 'Жим штанги лежа',
            targetMuscle: 'chest',
            sets: 4,
            reps: 8,
            targetWeight: benchKg,
            isBodyweight: false,
            restSeconds: 120,
          },
          {
            exerciseId: 'barbell_squat',
            name: 'Приседания со штангой',
            targetMuscle: 'quads',
            sets: 4,
            reps: 8,
            targetWeight: squatKg,
            isBodyweight: false,
            restSeconds: 120,
          },
        ],
      },
    ],
  };
}

// Fixed anchor date so calendar day deltas stay deterministic
const NOW = new Date(2026, 10, 20, 15, 0, 0);

describe('FORM Adaptive Load — Post-Workout Wellbeing & Multi-Sport Engine', () => {
  it('validates 1..5 wellbeing scores, labels without emojis, and handles legacy sessions safely', () => {
    const expectedLabels: Record<PostWorkoutWellbeingScore, string> = {
      1: 'очень плохо',
      2: 'плохо',
      3: 'нормально',
      4: 'хорошо',
      5: 'отлично',
    };

    ([1, 2, 3, 4, 5] as PostWorkoutWellbeingScore[]).forEach((s) => {
      assert.equal(isValidWellbeingScore(s), true);
      assert.equal(getWellbeingLabelRu(s), expectedLabels[s]);
      assert.equal(POST_WORKOUT_WELLBEING_LABELS[s], expectedLabels[s]);
      // Zero emojis
      assert.equal(/\p{Extended_Pictographic}/u.test(getWellbeingLabelRu(s)), false);
    });

    assert.equal(isValidWellbeingScore(0), false);
    assert.equal(isValidWellbeingScore(6), false);
    assert.equal(isValidWellbeingScore(null), false);
    assert.equal(isValidWellbeingScore(undefined), false);

    // Legacy completed session without new fields must work safely
    const legacy = makeStrengthSession('legacy_1', 2, NOW);
    delete (legacy as any).postWorkoutWellbeing;
    delete (legacy as any).postWorkoutWellbeingStatus;
    delete (legacy as any).postWorkoutWellbeingAt;
    const resolved = resolveSessionWellbeing(legacy);
    assert.equal(resolved.status, 'unanswered');
    assert.equal(resolved.score, null);
  });

  it('normalizes multi-sport load in AU without mixing kg tonnage with minutes, and ignores rest days', () => {
    const strengthLightWeightHighDur = makeStrengthSession('str_1', 1, NOW, {
      durationMinutes: 60,
      sessionRpe: 7,
      weightKg: 200, // huge tonnage must NOT corrupt duration * RPE scale into thousands of minutes
    });
    const strNorm = normalizeStrengthSessionLoad(strengthLightWeightHighDur, NOW);
    assert.ok(strNorm);
    // 60 * 7 * (2.0 / 2.0) = 420 у.е.
    assert.equal(strNorm.normalizedUnits, 420);
    assert.equal(strNorm.sportType, 'strength');

    const boxing = makeSportSession('box_1', 'boxing', 1, NOW, 60, 8);
    const boxNorm = normalizeSportSessionLoad(boxing, NOW);
    assert.ok(boxNorm);
    const expectedBoxUnits = Math.round(60 * 8 * (SPORT_DEFINITIONS.boxing.loadMultiplier / 2.0));
    assert.equal(boxNorm.normalizedUnits, expectedBoxUnits);
    assert.equal(boxNorm.isHighIntensity, true);

    const restDay = makeSportSession('rest_1', 'rest', 1, NOW, 60, 1);
    assert.equal(normalizeSportSessionLoad(restDay, NOW), null);
  });

  it('Scenario 1: detects consecutive low ratings (1/2) on regular/elevated load and proposes weight reduction without mutating program', () => {
    const programs = [makeProgram(80, 100)];
    const workouts = [
      makeStrengthSession('w1', 4, NOW, {
        durationMinutes: 60,
        sessionRpe: 8,
        wellbeingStatus: 'rated',
        wellbeingScore: 2,
      }),
      makeStrengthSession('w2', 1, NOW, {
        durationMinutes: 65,
        sessionRpe: 8.5,
        wellbeingStatus: 'rated',
        wellbeingScore: 2,
      }),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs,
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'fatigue_warning');
    assert.equal(res.consecutiveLowRatingsCount, 2);
    assert.equal(res.allowLoadIncrease, false);
    assert.ok(res.activeRecommendation);
    assert.equal(res.activeRecommendation.category, 'consecutive_low_wellbeing');
    assert.equal(res.activeRecommendation.proposedActionKind, 'reduce_program_weights');
    assert.ok(res.activeRecommendation.exerciseDiffs && res.activeRecommendation.exerciseDiffs.length === 2);
    assert.equal(res.activeRecommendation.exerciseDiffs[0].currentWeightKg, 80);
    assert.ok(res.activeRecommendation.exerciseDiffs[0].proposedWeightKg < 80);

    // Program MUST NOT be mutated automatically by analysis
    assert.equal(programs[0].workouts[0].exercises[0].targetWeight, 80);
    assert.equal(programs[0].workouts[0].exercises[1].targetWeight, 100);
  });

  it('Scenario 2: detects high cumulative multi-sport load + rest deficit even without poor ratings', () => {
    const workouts = [
      makeStrengthSession('s1', 6, NOW, { durationMinutes: 60, sessionRpe: 8 }),
      makeStrengthSession('s2', 3, NOW, { durationMinutes: 60, sessionRpe: 8 }),
    ];
    const sports = [
      makeSportSession('sp1', 'boxing', 5, NOW, 75, 8.5),
      makeSportSession('sp2', 'running', 4, NOW, 55, 8),
      makeSportSession('sp3', 'basketball', 2, NOW, 60, 8),
      makeSportSession('sp4', 'boxing', 1, NOW, 60, 8.5),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports,
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'overload_warning');
    assert.equal(res.allowLoadIncrease, false);
    assert.ok(res.load7dUnits > 1700);
    assert.ok(res.sportBreakdown7d.length >= 3);
    assert.ok(res.activeRecommendation);
    assert.equal(res.activeRecommendation.category, 'multi_sport_overload');
    assert.ok(res.activeRecommendation.evidence.some((line) => line.includes('Бокс')));
  });

  it('Scenario 3: low wellbeing despite low/moderate load gives non-training advisory instead of blaming workout intensity', () => {
    const workouts = [
      makeStrengthSession('low1', 5, NOW, {
        durationMinutes: 35,
        sessionRpe: 5,
        wellbeingStatus: 'rated',
        wellbeingScore: 2,
      }),
      makeStrengthSession('low2', 1, NOW, {
        durationMinutes: 40,
        sessionRpe: 5,
        wellbeingStatus: 'rated',
        wellbeingScore: 2,
      }),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'non_training_fatigue');
    assert.equal(res.allowLoadIncrease, false);
    assert.ok(res.activeRecommendation);
    assert.equal(res.activeRecommendation.category, 'non_training_fatigue');
    assert.equal(res.activeRecommendation.severity, 'advisory');
    assert.equal(res.activeRecommendation.proposedActionKind, 'add_rest_day_note');
    assert.ok(
      res.activeRecommendation.explanation.toLowerCase().includes('сон') ||
        res.activeRecommendation.explanation.toLowerCase().includes('стресс')
    );
  });

  it('Scenario 4: mostly "3 — нормально" maintains quiet stable observation and never increases load', () => {
    const workouts = [
      makeStrengthSession('n1', 6, NOW, { durationMinutes: 50, sessionRpe: 6, wellbeingStatus: 'rated', wellbeingScore: 3 }),
      makeStrengthSession('n2', 3, NOW, { durationMinutes: 50, sessionRpe: 6, wellbeingStatus: 'rated', wellbeingScore: 3 }),
      makeStrengthSession('n3', 1, NOW, { durationMinutes: 50, sessionRpe: 6, wellbeingStatus: 'rated', wellbeingScore: 3 }),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'stable_normal');
    assert.equal(res.averageWellbeingScore, 3);
    assert.equal(res.activeRecommendation, null);
    assert.equal(res.allowLoadIncrease, false);
  });

  it('Scenario 5: improving trend resolves fatigue warnings and NEVER auto-increases weights from 4-5 scores', () => {
    const workouts = [
      makeStrengthSession('imp1', 9, NOW, { durationMinutes: 55, sessionRpe: 7, wellbeingStatus: 'rated', wellbeingScore: 2 }),
      makeStrengthSession('imp2', 6, NOW, { durationMinutes: 55, sessionRpe: 7, wellbeingStatus: 'rated', wellbeingScore: 2 }),
      makeStrengthSession('imp3', 3, NOW, { durationMinutes: 50, sessionRpe: 6.5, wellbeingStatus: 'rated', wellbeingScore: 4 }),
      makeStrengthSession('imp4', 1, NOW, { durationMinutes: 50, sessionRpe: 6.5, wellbeingStatus: 'rated', wellbeingScore: 5 }),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'recovering_positive');
    assert.equal(res.wellbeingTrend, 'improving');
    assert.equal(res.consecutiveLowRatingsCount, 0);
    assert.equal(res.activeRecommendation, null);
    assert.equal(res.allowLoadIncrease, false);
  });

  it('Scenario 6: skipped ratings are NEVER treated as 1/2/3 or averages, yet physical load is still tracked', () => {
    const workouts = [
      makeStrengthSession('sk1', 5, NOW, { durationMinutes: 65, sessionRpe: 8, wellbeingStatus: 'skipped' }),
      makeStrengthSession('sk2', 4, NOW, { durationMinutes: 65, sessionRpe: 8, wellbeingStatus: 'skipped' }),
      makeStrengthSession('sk3', 2, NOW, { durationMinutes: 65, sessionRpe: 8, wellbeingStatus: 'skipped' }),
      makeStrengthSession('rt1', 1, NOW, { durationMinutes: 60, sessionRpe: 8, wellbeingStatus: 'rated', wellbeingScore: 5 }),
    ];

    const res = analyzeAdaptiveLoad({
      workouts,
      sports: [makeSportSession('box_sk', 'boxing', 3, NOW, 60, 8.5)],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    // Skipped workouts MUST NOT pull average down or add low ratings
    assert.equal(res.skippedSessionsCount, 3);
    assert.equal(res.ratedSessionsCount, 1);
    assert.equal(res.averageWellbeingScore, 5);
    assert.equal(res.lowRatingSessionsCount, 0);
    assert.equal(res.consecutiveLowRatingsCount, 0);
    assert.equal(res.wellbeingSeries.length, 1);
    // Physical overload from the 4 workouts + boxing IS still caught
    assert.equal(res.status, 'overload_warning');
    assert.ok(res.load7dUnits > 1700);
  });

  it('Scenario 7: dismissed recommendation stays suppressed for same triggers and only re-triggers on meaningful new triggers', () => {
    const programs = [makeProgram(80, 100)];
    const workouts = [
      makeStrengthSession('d1', 4, NOW, { durationMinutes: 60, sessionRpe: 8, wellbeingStatus: 'rated', wellbeingScore: 2 }),
      makeStrengthSession('d2', 2, NOW, { durationMinutes: 60, sessionRpe: 8, wellbeingStatus: 'rated', wellbeingScore: 2 }),
    ];

    const initial = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs,
      recommendationHistory: [],
      now: NOW,
    });
    assert.ok(initial.activeRecommendation);

    const dismissedHistory = [
      {
        id: 'hist_1',
        recommendationId: initial.activeRecommendation.id,
        signature: initial.activeRecommendation.signature,
        category: initial.activeRecommendation.category,
        severity: initial.activeRecommendation.severity,
        title: initial.activeRecommendation.title,
        explanation: initial.activeRecommendation.explanation,
        evidence: initial.activeRecommendation.evidence,
        proposedChange: initial.activeRecommendation.proposedChange,
        status: 'dismissed' as const,
        decidedAt: NOW.getTime(),
        decidedDate: formatLocalIsoDate(NOW),
      },
    ];

    // Same data -> suppressed across tabs/reloads
    const suppressed = analyzeAdaptiveLoad({
      workouts,
      sports: [],
      checkins: [],
      programs,
      recommendationHistory: dismissedHistory,
      now: NOW,
    });
    assert.equal(suppressed.activeRecommendation, null);
    assert.ok(suppressed.suppressedRecommendation);
    assert.equal(programs[0].workouts[0].exercises[0].targetWeight, 80);

    // Meaningful new trigger: third low-rated workout arrives
    const withNewWorkout = [
      ...workouts,
      makeStrengthSession('d3', 0, NOW, { durationMinutes: 60, sessionRpe: 8.5, wellbeingStatus: 'rated', wellbeingScore: 1 }),
    ];
    const reTriggered = analyzeAdaptiveLoad({
      workouts: withNewWorkout,
      sports: [],
      checkins: [],
      programs,
      recommendationHistory: dismissedHistory,
      now: NOW,
    });
    assert.ok(reTriggered.activeRecommendation);
    assert.notEqual(reTriggered.activeRecommendation.signature, initial.activeRecommendation.signature);
  });

  it('Scenario 8: insufficient data shows neutral state with no confident warnings and no invented stats', () => {
    const resEmpty = analyzeAdaptiveLoad({
      workouts: [],
      sports: [],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });
    assert.equal(resEmpty.status, 'insufficient_data');
    assert.equal(resEmpty.hasEnoughData, false);
    assert.equal(resEmpty.activeRecommendation, null);
    assert.equal(resEmpty.averageWellbeingScore, null);
    assert.equal(resEmpty.load7dUnits, 0);

    const resSingle = analyzeAdaptiveLoad({
      workouts: [makeStrengthSession('only_1', 1, NOW, { durationMinutes: 45, sessionRpe: 6, wellbeingStatus: 'rated', wellbeingScore: 3 })],
      sports: [],
      checkins: [],
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });
    assert.equal(resSingle.status, 'insufficient_data');
    assert.equal(resSingle.activeRecommendation, null);
    assert.equal(resSingle.averageWellbeingScore, 3);
  });

  it('Scenario 9: pain or severe deterioration blocks load increase and includes non-diagnostic specialist guidance', () => {
    const checkins: WellbeingCheckin[] = [
      {
        id: 'chk_pain_1',
        date: isoDaysAgo(0, NOW),
        createdAt: NOW.getTime(),
        jointPain: 4,
        painByMuscle: { shoulders: 4 },
        notes: 'Дискомфорт в плече при жиме',
      },
    ];

    const res = analyzeAdaptiveLoad({
      workouts: [makeStrengthSession('p1', 1, NOW, { durationMinutes: 45, sessionRpe: 7, wellbeingStatus: 'rated', wellbeingScore: 2 })],
      sports: [],
      checkins,
      programs: [makeProgram(80, 100)],
      recommendationHistory: [],
      now: NOW,
    });

    assert.equal(res.status, 'pain_or_severe_fatigue');
    assert.equal(res.allowLoadIncrease, false);
    assert.ok(res.activeRecommendation);
    assert.equal(res.activeRecommendation.category, 'pain_or_severe_fatigue');
    assert.equal(res.activeRecommendation.severity, 'critical');
    assert.equal(res.activeRecommendation.requiresMedicalAttention, true);
    assert.ok(res.activeRecommendation.medicalNotice);
    assert.ok(res.activeRecommendation.medicalNotice.toLowerCase().includes('врач'));
    // Must not diagnose diseases
    assert.equal(/диагноз|разрыв|тендинит|грыжа/i.test(res.activeRecommendation.explanation), false);
    assert.equal(/диагноз|разрыв|тендинит|грыжа/i.test(res.activeRecommendation.medicalNotice), false);
  });

  it('StorageService end-to-end: persists rating & skip in form_workout_sessions, enforces no-overwrite guard, handles accept/dismiss & backup round-trip', () => {
    const mockStorage = installMockLocalStorage();

    // Seed program & completed workouts through real StorageService
    const prog = makeProgram(80, 100);
    assert.equal(StorageService.saveProgram(prog).ok, true);

    const w1 = makeStrengthSession('sess_r1', 3, NOW, { durationMinutes: 60, sessionRpe: 8 });
    const w2 = makeStrengthSession('sess_r2', 1, NOW, { durationMinutes: 60, sessionRpe: 8 });
    const w3 = makeStrengthSession('sess_sk', 0, NOW, { durationMinutes: 50, sessionRpe: 7 });

    assert.equal(StorageService.saveWorkoutSession(w1).ok, true);
    assert.equal(StorageService.saveWorkoutSession(w2).ok, true);
    assert.equal(StorageService.saveWorkoutSession(w3).ok, true);

    // Rate w1 = 2 and w2 = 1
    const r1 = StorageService.recordPostWorkoutWellbeing('sess_r1', { status: 'rated', rating: 2, timestamp: NOW.getTime() - 10_000 });
    assert.equal(r1.ok, true);
    const r2 = StorageService.recordPostWorkoutWellbeing('sess_r2', { status: 'rated', rating: 1, timestamp: NOW.getTime() - 5_000 });
    assert.equal(r2.ok, true);

    // Duplicate/overwrite attempt on w1 MUST be blocked
    const dupRated = StorageService.recordPostWorkoutWellbeing('sess_r1', { status: 'rated', rating: 5 });
    assert.equal(dupRated.ok, false);
    assert.equal(dupRated.alreadyRecorded, true);

    // Skip w3
    const skRes = StorageService.recordPostWorkoutWellbeing('sess_sk', { status: 'skipped', timestamp: NOW.getTime() });
    assert.equal(skRes.ok, true);
    assert.equal(skRes.session?.postWorkoutWellbeingStatus, 'skipped');
    assert.equal(skRes.session?.postWorkoutWellbeing, null);

    // Duplicate attempt on skipped w3 MUST also be blocked
    const dupSkipped = StorageService.recordPostWorkoutWellbeing('sess_sk', { status: 'rated', rating: 4 });
    assert.equal(dupSkipped.ok, false);
    assert.equal(dupSkipped.alreadyRecorded, true);

    // Verify stored directly inside form_workout_sessions (no parallel wellbeing rating key)
    const rawWorkouts = JSON.parse(mockStorage.getItem('form_workout_sessions') || '[]') as WorkoutSession[];
    assert.equal(rawWorkouts.find((s) => s.id === 'sess_r1')?.postWorkoutWellbeing, 2);
    assert.equal(rawWorkouts.find((s) => s.id === 'sess_sk')?.postWorkoutWellbeingStatus, 'skipped');
    assert.equal(rawWorkouts.find((s) => s.id === 'sess_sk')?.postWorkoutWellbeing, null);

    // updateSession preserves postWorkoutWellbeing fields even if caller doesn't re-specify them
    const w1Copy = { ...rawWorkouts.find((s) => s.id === 'sess_r1')! };
    delete (w1Copy as any).postWorkoutWellbeing;
    delete (w1Copy as any).postWorkoutWellbeingStatus;
    assert.equal(StorageService.updateSession({ ...w1Copy, name: 'Обновлённое название' }).ok, true);
    const afterUpdate = StorageService.getWorkoutSessions().find((s) => s.id === 'sess_r1')!;
    assert.equal(afterUpdate.postWorkoutWellbeing, 2);
    assert.equal(afterUpdate.postWorkoutWellbeingStatus, 'rated');

    // Analyze -> triggers consecutive low / severe wellbeing recommendation (w2=1, w1=2)
    const analysisBefore = StorageService.getAdaptiveLoadAnalysis(NOW);
    assert.ok(analysisBefore.activeRecommendation);
    // Program still untouched before explicit consent
    assert.equal(StorageService.getPrograms()[0].workouts[0].exercises[0].targetWeight, 80);

    // Dismiss -> suppressed & program STILL untouched
    assert.equal(StorageService.dismissAdaptiveRecommendation(analysisBefore.activeRecommendation, NOW).ok, true);
    assert.equal(StorageService.getAdaptiveLoadAnalysis(NOW).activeRecommendation, null);
    assert.equal(StorageService.getPrograms()[0].workouts[0].exercises[0].targetWeight, 80);

    // Pure diff application on explicit accept updates target weights cleanly
    const diffRes = applyRecommendationDiffsToPrograms([prog], analysisBefore.activeRecommendation);
    assert.ok(diffRes.appliedChangesSummary.length > 0);
    assert.ok(diffRes.updatedPrograms[0].workouts[0].exercises[0].targetWeight! < 80);

    // Explicit acceptAdaptiveRecommendation persists weight reductions + logs accepted status + clears active banner
    const acceptRes = StorageService.acceptAdaptiveRecommendation(analysisBefore.activeRecommendation, NOW);
    assert.equal(acceptRes.ok, true);
    assert.ok(acceptRes.appliedChanges && acceptRes.appliedChanges.length > 0);
    const reducedBench = StorageService.getPrograms()[0].workouts[0].exercises[0].targetWeight!;
    assert.ok(reducedBench < 80);
    assert.equal(StorageService.getAdaptiveLoadAnalysis(NOW).activeRecommendation, null);
    assert.equal(StorageService.getAdaptiveRecommendationsHistory()[0].status, 'accepted');

    // SafetyGuard compatibility: reduced weight is allowed cleanly without veto
    const safetyCheck = evaluateWeightIncreaseSafetyFromData(
      {
        exerciseId: 'bench_press',
        name: 'Жим штанги лежа',
        targetMuscle: 'chest',
        isBodyweight: false,
      },
      reducedBench,
      80,
      {
        profile: StorageService.getProfile(),
        userParameters: StorageService.getUserParameters(),
        checkins: StorageService.getWellbeingCheckins(),
        sessions: StorageService.getWorkoutSessions(),
        activeDraft: null,
        customExercises: [],
      }
    );
    assert.equal(safetyCheck.allowed, true);

    // Export & import backup preserves postWorkoutWellbeing & adaptiveRecommendations
    const backupJson = StorageService.exportBackupJson();
    mockStorage.clear();
    resetMigrationSessionFlagForTests();
    const importRes = StorageService.importBackupJsonWithResult(backupJson);
    assert.equal(importRes.ok, true);

    const restoredSess = StorageService.getWorkoutSessions();
    assert.equal(restoredSess.find((s) => s.id === 'sess_r1')?.postWorkoutWellbeing, 2);
    assert.equal(restoredSess.find((s) => s.id === 'sess_sk')?.postWorkoutWellbeingStatus, 'skipped');
    assert.equal(StorageService.getAdaptiveRecommendationsHistory().length, 2);
  });

  it('Regression test: strict RPE validation and inconsistent/negative duration handling prevents data skew and load inflation', () => {
    // 1. Sport session with invalid out-of-range RPE (e.g. 15 or -1) must return null (not inflated)
    const invalidRpeHigh = makeSportSession('sp_inv1', 'running', 1, NOW, 60, 15);
    assert.equal(normalizeSportSessionLoad(invalidRpeHigh, NOW), null);

    const invalidRpeNegative = makeSportSession('sp_inv2', 'running', 1, NOW, 60, -2);
    assert.equal(normalizeSportSessionLoad(invalidRpeNegative, NOW), null);

    // 2. Sport session with missing RPE must successfully fall back to legacy intensity without error or inflation
    const missingRpeSession: SportSession = {
      id: 'sp_missing_rpe',
      sportType: 'running',
      title: 'Кросс без RPE',
      date: isoDaysAgo(1, NOW),
      actualDurationMinutes: 45,
      plannedDurationMinutes: 45,
      intensity: 'high',
      rpe: undefined,
      status: 'completed',
      completedAt: NOW.getTime(),
    };
    const normMissing = normalizeSportSessionLoad(missingRpeSession, NOW);
    assert.ok(normMissing);
    assert.equal(normMissing.effectiveRpe, 8); // 'high' -> 8
    assert.equal(normMissing.isEstimatedEffort, true);
    assert.ok(normMissing.normalizedUnits > 0);

    // 3. Sport session with zero or negative duration must not inflate load (duration = 0, units = 0)
    const zeroDurSession: SportSession = {
      id: 'sp_zero_dur',
      sportType: 'running',
      title: 'Нулевая длительность',
      date: isoDaysAgo(1, NOW),
      actualDurationMinutes: 0,
      plannedDurationMinutes: 0,
      intensity: 'medium',
      rpe: 8,
      status: 'completed',
      completedAt: NOW.getTime(),
    };
    const normZero = normalizeSportSessionLoad(zeroDurSession, NOW);
    assert.ok(normZero);
    assert.equal(normZero.durationMinutes, 0);
    assert.equal(normZero.normalizedUnits, 0);
    assert.equal(normZero.isReliableDuration, false);

    const negativeDurSession: SportSession = {
      id: 'sp_neg_dur',
      sportType: 'boxing',
      title: 'Отрицательная длительность',
      date: isoDaysAgo(1, NOW),
      actualDurationMinutes: -30,
      plannedDurationMinutes: 0,
      intensity: 'medium',
      rpe: 8,
      status: 'completed',
      completedAt: NOW.getTime(),
    };
    const normNeg = normalizeSportSessionLoad(negativeDurSession, NOW);
    assert.ok(normNeg);
    assert.equal(normNeg.durationMinutes, 0);
    assert.equal(normNeg.normalizedUnits, 0);

    // 4. Strength session with NaN / negative duration seconds and no explicit duration falls back safely without NaN
    const invalidDurStrength: WorkoutSession = {
      id: 'str_bad_dur',
      name: 'Силовая с плохой длительностью',
      date: isoDaysAgo(1, NOW),
      startTime: '10:00',
      status: 'completed',
      durationSeconds: -3600,
      durationMinutes: NaN as any,
      completedSets: 4,
      totalVolumeKg: 3200,
      exercises: [
        {
          id: 'ex_bad',
          exerciseId: 'bench',
          name: 'Жим',
          targetMuscle: 'chest',
          isBodyweight: false,
          restSeconds: 90,
          sets: [
            { setNumber: 1, weightKg: 80, reps: 10, completed: true, rir: 1 },
          ],
        },
      ],
    };
    const normStrBad = normalizeStrengthSessionLoad(invalidDurStrength, NOW);
    assert.ok(normStrBad);
    assert.ok(Number.isFinite(normStrBad.durationMinutes));
    assert.ok(normStrBad.durationMinutes > 0);
    assert.ok(Number.isFinite(normStrBad.normalizedUnits));
  });
});
