import React, { useState, useMemo } from 'react';
import {
  MusclePeriod,
  MuscleGroup,
  AdaptiveRecommendation,
  AdaptiveRecommendationHistoryEntry,
} from '../types/workout';
import type { AdaptiveLoadAnalysis } from '../training-core/adaptiveLoad';
import { AdaptiveLoadBanner } from './AdaptiveLoadBanner';
import { StorageService } from '../services/storage';
import {
  Activity,
  Dumbbell,
  Clock,
  TrendingUp,
  TrendingDown,
  Layers,
  ChevronRight,
  Flame,
  BarChart3,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import {
  IOS_EASE,
  IOS_SPRING_PILL,
  staggerListContainer,
  staggerListItem,
  expandCollapseVariants,
} from '../utils/animations';
import { AnimatedNumber, MotionBar } from './common/MotionPrimitives';
import { useAppAnimations } from '../context/AnimationContext';

interface WorkoutAnalyticsViewProps {
  onStartWorkout?: () => void;
  adaptiveLoadAnalysis?: AdaptiveLoadAnalysis | null;
  adaptiveHistory?: AdaptiveRecommendationHistoryEntry[];
  onAcceptRecommendation?: (rec: AdaptiveRecommendation) => void;
  onDismissRecommendation?: (rec: AdaptiveRecommendation) => void;
}

const CARD_SURFACE_CLASS =
  'w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-4 sm:p-5 shadow-[0_4px_24px_rgba(0,0,0,0.35)]';

// Major Muscle Group Category mapping
interface MuscleCategorySummary {
  id: string;
  nameRu: string;
  muscles: MuscleGroup[];
  totalSets: number;
  totalVolumeKg: number;
  distinctExercisesCount: number;
  sharePercent: number;
  status: 'recovered' | 'recovering' | 'fatigued';
}

const MAJOR_CATEGORIES: { id: string; nameRu: string; muscles: MuscleGroup[] }[] = [
  {
    id: 'chest',
    nameRu: 'Грудные мышцы',
    muscles: ['chest', 'chest_upper', 'chest_mid', 'chest_lower'],
  },
  {
    id: 'back',
    nameRu: 'Спина',
    muscles: ['lats', 'traps', 'lowerback', 'traps_upper', 'traps_mid', 'traps_lower', 'rhomboids'],
  },
  {
    id: 'shoulders',
    nameRu: 'Плечи (Дельты)',
    muscles: ['shoulders', 'front_delts', 'side_delts', 'rear_delts', 'rearDelts'],
  },
  {
    id: 'arms',
    nameRu: 'Руки (Бицепс, Трицепс, Предплечья)',
    muscles: ['biceps', 'triceps', 'forearms', 'brachialis'],
  },
  {
    id: 'legs',
    nameRu: 'Ноги и ягодицы',
    muscles: ['quads', 'hamstrings', 'glutes', 'calves', 'tibialis', 'quads_rectus', 'quads_lateralis', 'quads_medialis'],
  },
  {
    id: 'core',
    nameRu: 'Кор и пресс',
    muscles: ['abs', 'obliques'],
  },
];

export const WorkoutAnalyticsView: React.FC<WorkoutAnalyticsViewProps> = ({
  onStartWorkout,
  adaptiveLoadAnalysis,
  adaptiveHistory,
  onAcceptRecommendation,
  onDismissRecommendation,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const [musclePeriod, setMusclePeriod] = useState<MusclePeriod>('30d');
  const [sportLoadPeriod, setSportLoadPeriod] = useState<'7d' | '30d'>('7d');
  const [showDetailedMuscles, setShowDetailedMuscles] = useState(false);

  // Compute analytics from StorageService
  const analytics = useMemo(() => {
    return StorageService.getWorkoutAnalytics(musclePeriod);
  }, [musclePeriod]);

  const resolvedAdaptive = useMemo(() => {
    return adaptiveLoadAnalysis || StorageService.getAdaptiveLoadAnalysis();
  }, [adaptiveLoadAnalysis]);

  const resolvedRecHistory = useMemo(() => {
    return adaptiveHistory || StorageService.getAdaptiveRecommendationsHistory();
  }, [adaptiveHistory]);

  const sportBreakdown =
    sportLoadPeriod === '7d'
      ? resolvedAdaptive.sportBreakdown7d
      : resolvedAdaptive.sportBreakdown30d;
  const totalSportLoadUnits =
    sportLoadPeriod === '7d'
      ? resolvedAdaptive.load7dUnits
      : resolvedAdaptive.load30dUnits;

  // Aggregate muscle load into major categories
  const categoriesSummary = useMemo(() => {
    const raw = analytics.rawMuscleStats;
    let totalAllVolume = 0;

    const list: MuscleCategorySummary[] = MAJOR_CATEGORIES.map((cat) => {
      let catVolume = 0;
      let catSets = 0;
      const exSet = new Set<string>();
      let isFatigued = false;
      let isRecovering = false;

      cat.muscles.forEach((m) => {
        const mStat = raw[m];
        if (mStat && mStat.hasData) {
          catVolume += mStat.weeklyTonnageKg || 0;
          catSets += mStat.setsCount || 0;
          if (mStat.status === 'fatigued') isFatigued = true;
          if (mStat.status === 'recovering') isRecovering = true;
          mStat.history?.forEach((h) => exSet.add(h.exerciseName));
        }
      });

      totalAllVolume += catVolume;

      let status: 'recovered' | 'recovering' | 'fatigued' = 'recovered';
      if (isFatigued) status = 'fatigued';
      else if (isRecovering) status = 'recovering';

      return {
        id: cat.id,
        nameRu: cat.nameRu,
        muscles: cat.muscles,
        totalSets: catSets,
        totalVolumeKg: Math.round(catVolume),
        distinctExercisesCount: exSet.size,
        sharePercent: 0,
        status,
      };
    });

    return list.map((item) => ({
      ...item,
      sharePercent: totalAllVolume > 0 ? Math.round((item.totalVolumeKg / totalAllVolume) * 100) : 0,
    }));
  }, [analytics.rawMuscleStats]);

  // Helper formatting for tonnage
  const formatTonnage = (kg: number) => {
    if (kg >= 1000) {
      return `${(kg / 1000).toFixed(1)} т`;
    }
    return `${kg} кг`;
  };

  // Deltas for week and month workouts
  const weekDiff = analytics.weekWorkoutsCount - analytics.prevWeekWorkoutsCount;
  const monthDiff = analytics.monthWorkoutsCount - analytics.prevMonthWorkoutsCount;

  // Max count in weekly dynamics for bar scale calculation
  const maxWeeklyWorkouts = useMemo(() => {
    const max = Math.max(...analytics.weeklyDynamics.map((w) => w.count), 1);
    return Math.max(max, 4);
  }, [analytics.weeklyDynamics]);

  // Max volume in monthly dynamics for bar scale calculation
  const maxMonthlyVolume = useMemo(() => {
    const max = Math.max(...analytics.monthlyDynamics.map((m) => m.volumeKg), 1);
    return Math.max(max, 5000);
  }, [analytics.monthlyDynamics]);

  return (
    <motion.div
      variants={staggerListContainer}
      initial={isMotionReduced ? false : 'hidden'}
      animate="show"
      className="space-y-3 select-none pb-4"
    >
      {/* Header with Title and Metric icon */}
      <div className={`${CARD_SURFACE_CLASS} flex items-center justify-between gap-3`}>
        <div className="min-w-0">
          <h2 className="text-base sm:text-lg font-extrabold text-[#E8E9E7] leading-snug">
            Аналитика тренировок
          </h2>
          <p className="text-xs text-[#869194] mt-0.5">
            Общая статистика, динамика прогресса и распределение нагрузки
          </p>
        </div>
        <div className="w-10 h-10 rounded-2xl bg-[#161F23] border border-[#243136] flex items-center justify-center text-[#58C995] shrink-0">
          <BarChart3 className="w-4 h-4 text-[#58C995]" />
        </div>
      </div>

      {/* Empty State only if there are literally zero completed activities AND zero recommendation logs */}
      {analytics.totalCompletedWorkouts === 0 &&
      resolvedAdaptive.totalCompletedActivities === 0 &&
      resolvedRecHistory.length === 0 ? (
        <div className={`${CARD_SURFACE_CLASS} p-7 text-center space-y-3`}>
          <div className="w-11 h-11 rounded-2xl bg-[#161F23] border border-[#243136] flex items-center justify-center mx-auto text-[#58C995]">
            <Activity className="w-5 h-5" />
          </div>
          <div>
            <h3 className="text-sm sm:text-base font-bold text-[#E8E9E7]">
              Пока нет завершённых тренировок
            </h3>
            <p className="text-xs text-[#869194] mt-1 max-w-xs mx-auto leading-relaxed">
              Завершите свою первую тренировку, чтобы здесь появились графики динамики, самочувствия и распределения нагрузки.
            </p>
          </div>
          {onStartWorkout && (
            <button
              type="button"
              onClick={onStartWorkout}
              className="min-h-[44px] px-5 py-2.5 rounded-2xl bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-xs sm:text-sm inline-flex items-center justify-center cursor-pointer transition-colors"
            >
              Начать тренировку
            </button>
          )}
        </div>
      ) : (
        <>
          {/* 0. FORM Adaptive Load & Post-Workout Wellbeing */}
          {resolvedAdaptive.activeRecommendation &&
            onAcceptRecommendation &&
            onDismissRecommendation && (
              <AdaptiveLoadBanner
                recommendation={resolvedAdaptive.activeRecommendation}
                onAccept={onAcceptRecommendation}
                onDismiss={onDismissRecommendation}
              />
            )}

          <div
            data-testid="analytics-adaptive-load-section"
            className={`${CARD_SURFACE_CLASS} space-y-3.5`}
          >
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <h3 className="text-sm font-bold text-[#E8E9E7]">
                  Самочувствие и адаптивная нагрузка
                </h3>
                <p className="text-[11px] text-[#869194] mt-0.5 leading-relaxed">
                  {resolvedAdaptive.summaryMessage}
                </p>
              </div>
            </div>

            {/* Post-workout wellbeing metrics */}
            <div className="grid grid-cols-3 gap-2">
              <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                <span className="text-[11px] text-[#869194] block">Ср. оценка</span>
                <span
                  data-testid="wellbeing-avg-score"
                  className="text-base sm:text-lg font-extrabold text-[#58C995] tabular-nums mt-0.5 block"
                >
                  {resolvedAdaptive.averageWellbeingScore !== null
                    ? `${resolvedAdaptive.averageWellbeingScore}/5`
                    : '—'}
                </span>
              </div>
              <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                <span className="text-[11px] text-[#869194] block">Тяжёлых (1–2)</span>
                <span
                  data-testid="wellbeing-low-count"
                  className={`text-base sm:text-lg font-extrabold tabular-nums mt-0.5 block ${
                    resolvedAdaptive.lowRatingSessionsCount > 0 ? 'text-[#FCA5A5]' : 'text-[#E8E9E7]'
                  }`}
                >
                  {resolvedAdaptive.lowRatingSessionsCount}
                </span>
              </div>
              <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                <span className="text-[11px] text-[#869194] block">Пропущено</span>
                <span
                  data-testid="wellbeing-skipped-count"
                  className="text-base sm:text-lg font-extrabold text-[#869194] tabular-nums mt-0.5 block"
                >
                  {resolvedAdaptive.skippedSessionsCount}
                </span>
              </div>
            </div>

            {/* Wellbeing dynamics */}
            {resolvedAdaptive.wellbeingSeries.length > 0 && (
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 space-y-2">
                <div className="flex items-center justify-between text-[11px] text-[#869194]">
                  <span className="font-semibold text-[#E8E9E7]">
                    Динамика самочувствия (последние {Math.min(8, resolvedAdaptive.wellbeingSeries.length)})
                  </span>
                  <span className="tabular-nums">
                    Оценок: {resolvedAdaptive.ratedSessionsCount}
                  </span>
                </div>
                <div className="grid grid-cols-8 gap-1.5 items-end h-16 pt-1">
                  {resolvedAdaptive.wellbeingSeries.slice(-8).map((pt, idx) => {
                    const heightPct = Math.max(20, pt.score * 20);
                    const barColor =
                      pt.score <= 2
                        ? 'bg-[#E05353]'
                        : pt.score === 3
                        ? 'bg-[#869194]'
                        : 'bg-[#58C995]';
                    return (
                      <div
                        key={pt.sessionId}
                        title={`${pt.date} · ${pt.sessionName}: ${pt.score}/5 (${pt.labelRu})`}
                        className="flex flex-col items-center justify-end h-full"
                      >
                        <span className="text-[10px] font-bold tabular-nums text-[#E8E9E7] mb-0.5">
                          {pt.score}
                        </span>
                        <div className="w-full max-w-[20px] h-10 flex items-end">
                          <motion.div
                            initial={isMotionReduced ? false : { scaleY: 0 }}
                            animate={{ scaleY: 1 }}
                            transition={{
                              duration: 0.34,
                              delay: idx * 0.03,
                              ease: IOS_EASE,
                            }}
                            style={{ height: `${heightPct}%`, transformOrigin: 'bottom center' }}
                            className={`w-full rounded-t-md ${barColor}`}
                          />
                        </div>
                        <span className="text-[9px] text-[#869194] tabular-nums mt-0.5 truncate max-w-full">
                          {pt.date.slice(5).split('-').reverse().join('.')}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}

            {/* Multi-Sport Normalized Load */}
            <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <div>
                  <span className="text-xs font-bold text-[#E8E9E7] block">
                    Суммарная нагрузка (все виды спорта)
                  </span>
                  <span className="text-[11px] text-[#869194] tabular-nums">
                    {totalSportLoadUnits} у.е. · активных дней за 7д: {resolvedAdaptive.activeDays7d} · отдыха: {resolvedAdaptive.restDays7d}
                  </span>
                </div>
                <div className="flex items-center p-0.5 bg-[#11181B] border border-[#1E282B] rounded-xl shrink-0">
                  {(['7d', '30d'] as const).map((period) => {
                    const isActive = sportLoadPeriod === period;
                    return (
                      <button
                        key={period}
                        type="button"
                        onClick={() => setSportLoadPeriod(period)}
                        className={`relative px-2 py-1 text-[10px] font-semibold rounded-lg cursor-pointer transition-colors ${
                          isActive
                            ? 'text-[#58C995] font-bold'
                            : 'text-[#869194] hover:text-[#E8E9E7]'
                        }`}
                      >
                        {isActive && (
                          <motion.span
                            layoutId="analytics-sport-period-pill"
                            transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_PILL}
                            className="absolute inset-0 rounded-lg bg-[#161F23]"
                            aria-hidden="true"
                          />
                        )}
                        <span className="relative z-10">{period === '7d' ? '7 дн.' : '30 дн.'}</span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {sportBreakdown.length === 0 ? (
                <p className="text-[11px] text-[#869194]">
                  Нет завершённых тренировок за выбранный период.
                </p>
              ) : (
                <div className="space-y-1.5">
                  {sportBreakdown.map((item, idx) => (
                    <div key={item.sportType} className="space-y-1">
                      <div className="flex items-center justify-between text-[11px] tabular-nums">
                        <span className="text-[#E8E9E7] font-medium truncate pr-2">
                          {item.labelRu} ({item.sessionsCount} тр. · {item.totalMinutes} мин)
                        </span>
                        <span className="text-[#58C995] font-bold shrink-0">
                          {item.normalizedUnits} у.е. ({item.sharePercent}%)
                        </span>
                      </div>
                      <MotionBar
                        percent={Math.max(4, item.sharePercent)}
                        className="w-full h-1.5 bg-[#11181B] rounded-full overflow-hidden"
                        barClassName="h-full bg-[#58C995] rounded-full"
                        delay={idx * 0.04}
                      />
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* Adaptive Recommendations History */}
            {resolvedRecHistory.length > 0 && (
              <div
                data-testid="adaptive-recommendations-history"
                className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 space-y-2"
              >
                <span className="text-xs font-bold text-[#E8E9E7] block">
                  История рекомендаций ({resolvedRecHistory.length})
                </span>
                <div className="space-y-2 max-h-56 overflow-y-auto">
                  {resolvedRecHistory.slice(0, 10).map((entry) => (
                    <div
                      key={entry.id}
                      className="p-2.5 rounded-xl bg-[#11181B] border border-[#1E282B] space-y-1"
                    >
                      <div className="flex items-center justify-between gap-2 text-[11px]">
                        <span className="font-bold text-[#E8E9E7] truncate">{entry.title}</span>
                        <span
                          className={`font-semibold shrink-0 ${
                            entry.status === 'accepted' ? 'text-[#58C995]' : 'text-[#869194]'
                          }`}
                        >
                          {entry.status === 'accepted' ? 'Принята' : 'Отклонена'}
                        </span>
                      </div>
                      <div className="flex items-center justify-between gap-2 text-[10px] text-[#869194] tabular-nums">
                        <span>{entry.decidedDate}</span>
                      </div>
                      {entry.appliedDetails && (
                        <p className="text-[11px] text-[#B6BFC1] leading-snug">
                          {entry.appliedDetails}
                        </p>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>

          {analytics.totalCompletedWorkouts > 0 && (
            <>
          {/* 1. General Statistics KPI Grid */}
          <motion.div variants={staggerListItem} className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
            {/* Total Workouts */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 flex flex-col justify-between shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between text-[#869194] mb-1.5">
                <span className="text-xs font-medium">Тренировки</span>
                <Dumbbell className="w-3.5 h-3.5 text-[#58C995]" />
              </div>
              <div>
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#E8E9E7] leading-none">
                  <AnimatedNumber value={analytics.totalCompletedWorkouts} />
                </span>
                <span className="text-[11px] text-[#869194] block mt-1">завершено</span>
              </div>
            </div>

            {/* Total Completed Sets */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 flex flex-col justify-between shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between text-[#869194] mb-1.5">
                <span className="text-xs font-medium">Подходы</span>
                <Layers className="w-3.5 h-3.5 text-[#58C995]" />
              </div>
              <div>
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#E8E9E7] leading-none">
                  <AnimatedNumber value={analytics.totalCompletedSets} />
                </span>
                <span className="text-[11px] text-[#869194] block mt-1">подходов</span>
              </div>
            </div>

            {/* Total Training Volume */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 flex flex-col justify-between shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between text-[#869194] mb-1.5">
                <span className="text-xs font-medium">Тоннаж</span>
                <Flame className="w-3.5 h-3.5 text-[#58C995]" />
              </div>
              <div>
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#58C995] leading-none">
                  {formatTonnage(analytics.totalVolumeKg)}
                </span>
                <span className="text-[11px] text-[#869194] block mt-1">суммарный вес</span>
              </div>
            </div>

            {/* Average Duration */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 flex flex-col justify-between shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between text-[#869194] mb-1.5">
                <span className="text-xs font-medium">Ср. время</span>
                <Clock className="w-3.5 h-3.5 text-[#58C995]" />
              </div>
              <div>
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#E8E9E7] leading-none">
                  <AnimatedNumber value={analytics.avgDurationMinutes} />
                </span>
                <span className="text-[11px] text-[#869194] block mt-1">мин/сессия</span>
              </div>
            </div>
          </motion.div>

          {/* Period Rates & Comparisons: Week and Month */}
          <div className="grid grid-cols-2 gap-2.5">
            {/* Week Activity Card */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 space-y-2 shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between gap-1">
                <span className="text-xs font-bold text-[#E8E9E7] truncate">На этой неделе</span>
                {weekDiff !== 0 && (
                  <span
                    className={`text-[11px] font-semibold px-2 py-0.5 rounded-xl flex items-center gap-0.5 bg-[#161F23] border border-[#243136] ${
                      weekDiff > 0 ? 'text-[#58C995]' : 'text-[#E05353]'
                    }`}
                  >
                    {weekDiff > 0 ? (
                      <TrendingUp className="w-2.5 h-2.5" />
                    ) : (
                      <TrendingDown className="w-2.5 h-2.5" />
                    )}
                    <span>{weekDiff > 0 ? `+${weekDiff}` : weekDiff}</span>
                  </span>
                )}
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#E8E9E7]">
                  {analytics.weekWorkoutsCount}
                </span>
                <span className="text-xs text-[#869194]">тренировок</span>
              </div>
              <div className="text-[11px] text-[#869194] flex items-center justify-between pt-1.5 border-t border-[#1E282B]">
                <span>Объём:</span>
                <span className="font-bold text-[#58C995] tabular-nums">
                  {formatTonnage(analytics.weekVolumeKg)}
                </span>
              </div>
            </div>

            {/* Month Activity Card */}
            <div className="rounded-3xl bg-[#11181B] border border-[#1E282B] p-4 space-y-2 shadow-[0_4px_24px_rgba(0,0,0,0.35)]">
              <div className="flex items-center justify-between gap-1">
                <span className="text-xs font-bold text-[#E8E9E7] truncate">В этом месяце</span>
                {monthDiff !== 0 && (
                  <span
                    className={`text-[11px] font-semibold px-2 py-0.5 rounded-xl flex items-center gap-0.5 bg-[#161F23] border border-[#243136] ${
                      monthDiff > 0 ? 'text-[#58C995]' : 'text-[#E05353]'
                    }`}
                  >
                    {monthDiff > 0 ? (
                      <TrendingUp className="w-2.5 h-2.5" />
                    ) : (
                      <TrendingDown className="w-2.5 h-2.5" />
                    )}
                    <span>{monthDiff > 0 ? `+${monthDiff}` : monthDiff}</span>
                  </span>
                )}
              </div>
              <div className="flex items-baseline gap-2">
                <span className="text-xl sm:text-2xl font-extrabold tabular-nums text-[#E8E9E7]">
                  {analytics.monthWorkoutsCount}
                </span>
                <span className="text-xs text-[#869194]">тренировок</span>
              </div>
              <div className="text-[11px] text-[#869194] flex items-center justify-between pt-1.5 border-t border-[#1E282B]">
                <span>Объём:</span>
                <span className="font-bold text-[#58C995] tabular-nums">
                  {formatTonnage(analytics.monthVolumeKg)}
                </span>
              </div>
            </div>
          </div>

          {/* 3. Dynamics: Weekly Workouts Bar Chart (8 weeks) */}
          <div className={`${CARD_SURFACE_CLASS} space-y-3`}>
            <div className="flex items-center justify-between gap-2">
              <div className="min-w-0">
                <h3 className="text-sm font-bold text-[#E8E9E7]">
                  Динамика тренировок по неделям
                </h3>
                <span className="text-[11px] text-[#869194]">
                  Количество занятий за последние 8 недель
                </span>
              </div>
              <div className="text-[11px] text-[#58C995] font-semibold bg-[#161F23] border border-[#243136] px-2.5 py-1 rounded-xl shrink-0">
                8 недель
              </div>
            </div>

            {/* Weekly Bars Grid */}
            <div className="pt-3 pb-1">
              <div className="grid grid-cols-8 gap-2 items-end h-28 border-b border-[#1E282B] pb-2">
                {analytics.weeklyDynamics.map((w, idx) => {
                  const heightPercent = Math.max(6, Math.round((w.count / maxWeeklyWorkouts) * 100));
                  return (
                    <div
                      key={idx}
                      className="flex flex-col items-center justify-end h-full group relative"
                    >
                      {/* Tooltip on hover/active */}
                      <div className="absolute -top-7 opacity-0 group-hover:opacity-100 transition-opacity bg-[#161F23] border border-[#243136] text-[10px] text-[#E8E9E7] px-1.5 py-0.5 rounded shadow pointer-events-none whitespace-nowrap z-20">
                        {w.count} тр. · {formatTonnage(w.volumeKg)}
                      </div>

                      {/* Number above bar */}
                      <span
                        className={`text-[10px] tabular-nums mb-1 font-bold ${
                          w.count > 0 ? (w.isCurrentWeek ? 'text-[#58C995]' : 'text-[#E8E9E7]') : 'text-[#4A5558]'
                        }`}
                      >
                        {w.count > 0 ? w.count : '·'}
                      </span>

                      {/* Bar */}
                      <div className="w-full max-w-[28px] h-full flex items-end">
                        <motion.div
                          initial={isMotionReduced ? false : { scaleY: 0 }}
                          animate={{ scaleY: 1 }}
                          transition={{
                            duration: 0.35,
                            delay: idx * 0.03,
                            ease: IOS_EASE,
                          }}
                          style={{
                            height: `${w.count > 0 ? heightPercent : 4}%`,
                            transformOrigin: 'bottom center',
                          }}
                          className={`w-full rounded-t-md transition-colors duration-200 ${
                            w.isCurrentWeek
                              ? 'bg-[#58C995]'
                              : w.count > 0
                              ? 'bg-[#2E5E4B] hover:bg-[#58C995]'
                              : 'bg-[#161F23]'
                          }`}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* X-axis labels */}
              <div className="grid grid-cols-8 gap-2 pt-1.5 text-center text-[10px] text-[#869194] tabular-nums">
                {analytics.weeklyDynamics.map((w, idx) => (
                  <span
                    key={idx}
                    className={`truncate ${w.isCurrentWeek ? 'text-[#58C995] font-bold' : ''}`}
                    title={w.rangeLabel}
                  >
                    {w.label}
                  </span>
                ))}
              </div>
            </div>
          </div>

          {/* 3b. Monthly Volume Dynamics (6 months) */}
          <div className={`${CARD_SURFACE_CLASS} space-y-3`}>
            <div className="flex items-center justify-between gap-2">
              <div className="min-w-0">
                <h3 className="text-sm font-bold text-[#E8E9E7]">
                  Объём нагрузки по месяцам
                </h3>
                <span className="text-[11px] text-[#869194]">
                  Суммарный тоннаж за последние 6 месяцев
                </span>
              </div>
              <div className="text-[11px] text-[#58C995] font-semibold bg-[#161F23] border border-[#243136] px-2.5 py-1 rounded-xl shrink-0">
                6 месяцев
              </div>
            </div>

            {/* Monthly Volume Bars */}
            <div className="pt-3 pb-1">
              <div className="grid grid-cols-6 gap-2.5 items-end h-28 border-b border-[#1E282B] pb-2">
                {analytics.monthlyDynamics.map((m, idx) => {
                  const heightPercent =
                    maxMonthlyVolume > 0 && m.volumeKg > 0
                      ? Math.max(8, Math.round((m.volumeKg / maxMonthlyVolume) * 100))
                      : 4;

                  return (
                    <div
                      key={idx}
                      className="flex flex-col items-center justify-end h-full group relative"
                    >
                      {/* Tooltip */}
                      <div className="absolute -top-7 opacity-0 group-hover:opacity-100 transition-opacity bg-[#161F23] border border-[#243136] text-[10px] text-[#E8E9E7] px-1.5 py-0.5 rounded shadow pointer-events-none whitespace-nowrap z-20">
                        {m.count} тр. · {formatTonnage(m.volumeKg)}
                      </div>

                      {/* Volume text above bar */}
                      <span className="text-[10px] tabular-nums mb-1 font-semibold text-[#58C995] truncate max-w-full">
                        {m.volumeKg > 0 ? (m.volumeKg >= 1000 ? `${(m.volumeKg / 1000).toFixed(0)}т` : `${m.volumeKg}`) : '—'}
                      </span>

                      {/* Bar */}
                      <div className="w-full max-w-[34px] h-full flex items-end">
                        <motion.div
                          initial={isMotionReduced ? false : { scaleY: 0 }}
                          animate={{ scaleY: 1 }}
                          transition={{
                            duration: 0.38,
                            delay: idx * 0.04,
                            ease: IOS_EASE,
                          }}
                          style={{
                            height: `${heightPercent}%`,
                            transformOrigin: 'bottom center',
                          }}
                          className={`w-full rounded-t-md transition-colors duration-200 ${
                            m.isCurrentMonth
                              ? 'bg-[#58C995]'
                              : m.volumeKg > 0
                              ? 'bg-[#2E5E4B] hover:bg-[#58C995]'
                              : 'bg-[#161F23]'
                          }`}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* X-axis Month labels */}
              <div className="grid grid-cols-6 gap-2.5 pt-1.5 text-center text-[10px] text-[#869194] font-semibold">
                {analytics.monthlyDynamics.map((m, idx) => (
                  <span
                    key={idx}
                    className={`truncate ${m.isCurrentMonth ? 'text-[#58C995] font-bold' : ''}`}
                  >
                    {m.label}
                  </span>
                ))}
              </div>
            </div>
          </div>

          {/* 2. Muscle Load Distribution (StorageService.getMuscleStats with 7d/30d/90d/all) */}
          <div className={`${CARD_SURFACE_CLASS} space-y-3.5`}>
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2.5">
              <div>
                <h3 className="text-sm font-bold text-[#E8E9E7]">
                  Распределение нагрузки по мышцам
                </h3>
                <span className="text-[11px] text-[#869194]">
                  На основе реальных завершённых подходов и весов
                </span>
              </div>

              {/* Period Selector Tabs: 7d, 30d, 90d, all */}
              <div className="flex items-center p-1 bg-[#161F23] border border-[#1E282B] rounded-xl self-start sm:self-auto">
                {(
                  [
                    { id: '7d', label: '7 дней' },
                    { id: '30d', label: '30 дней' },
                    { id: '90d', label: '90 дней' },
                    { id: 'all', label: 'Всё время' },
                  ] as const
                ).map((tab) => {
                  const isActive = musclePeriod === tab.id;
                  return (
                    <button
                      key={tab.id}
                      type="button"
                      onClick={() => setMusclePeriod(tab.id)}
                      className={`relative px-2.5 py-1 text-[11px] font-semibold rounded-lg transition-colors cursor-pointer ${
                        isActive
                          ? 'text-[#58C995] font-bold'
                          : 'text-[#869194] hover:text-[#E8E9E7]'
                      }`}
                    >
                      {isActive && (
                        <motion.span
                          layoutId="analytics-muscle-period-pill"
                          transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_PILL}
                          className="absolute inset-0 rounded-lg bg-[#11181B] border border-[#58C995]/40"
                          aria-hidden="true"
                        />
                      )}
                      <span className="relative z-10">{tab.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            {/* Muscle Categories Breakdown */}
            <div className="space-y-2.5">
              {categoriesSummary.map((cat) => {
                const hasLoad = cat.totalVolumeKg > 0 || cat.totalSets > 0;

                return (
                  <div
                    key={cat.id}
                    className="p-3.5 bg-[#161F23] border border-[#1E282B] rounded-2xl space-y-2"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <div className="flex items-center gap-2 min-w-0">
                        <span className="text-xs font-bold text-[#E8E9E7] truncate">{cat.nameRu}</span>
                        {cat.status === 'fatigued' && (
                          <span className="text-[10px] font-semibold px-2 py-0.5 bg-[#11181B] text-[#E05353] border border-[#243136] rounded-lg shrink-0">
                            Нагрузка
                          </span>
                        )}
                        {cat.status === 'recovering' && (
                          <span className="text-[10px] font-semibold px-2 py-0.5 bg-[#11181B] text-[#E5A83B] border border-[#243136] rounded-lg shrink-0">
                            Восстановление
                          </span>
                        )}
                        {cat.status === 'recovered' && hasLoad && (
                          <span className="text-[10px] font-semibold px-2 py-0.5 bg-[#11181B] text-[#58C995] border border-[#243136] rounded-lg shrink-0">
                            Готова
                          </span>
                        )}
                      </div>

                      <div className="flex items-center gap-2.5 text-xs shrink-0 tabular-nums">
                        <span className="text-[#869194]">
                          {cat.totalSets} подх.
                        </span>
                        <span className="font-bold text-[#58C995]">
                          {formatTonnage(cat.totalVolumeKg)}
                        </span>
                        <span className="font-extrabold text-[#E8E9E7] w-8 text-right">
                          {cat.sharePercent}%
                        </span>
                      </div>
                    </div>

                    {/* Progress Bar */}
                    <MotionBar
                      percent={hasLoad ? Math.max(2, cat.sharePercent) : 0}
                      className="w-full h-1.5 bg-[#11181B] rounded-full overflow-hidden"
                      barClassName={`h-full rounded-full ${hasLoad ? 'bg-[#58C995]' : 'bg-transparent'}`}
                    />
                  </div>
                );
              })}
            </div>

            {/* Toggle Detailed Muscle Groups Breakdown */}
            <div className="pt-2 border-t border-[#1E282B]">
              <button
                type="button"
                onClick={() => setShowDetailedMuscles(!showDetailedMuscles)}
                className="w-full min-h-[40px] bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] rounded-2xl text-xs font-semibold text-[#58C995] flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
              >
                <span>{showDetailedMuscles ? 'Скрыть детальные пучки' : 'Показать детальные мышцы'}</span>
                <ChevronRight
                  className={`w-3.5 h-3.5 transition-transform duration-200 ${showDetailedMuscles ? 'rotate-90' : ''}`}
                />
              </button>

              <AnimatePresence initial={false}>
                {showDetailedMuscles && (
                  <motion.div
                    variants={expandCollapseVariants}
                    initial="initial"
                    animate="animate"
                    exit="exit"
                    className="space-y-1.5 pt-3 overflow-hidden"
                  >
                    {Object.entries(analytics.rawMuscleStats)
                      .filter(([_, stat]) => stat && stat.hasData)
                      .sort((a, b) => (b[1].weeklyTonnageKg || 0) - (a[1].weeklyTonnageKg || 0))
                      .map(([key, stat]) => (
                        <div
                          key={key}
                          className="flex items-center justify-between py-2 px-3 bg-[#161F23] rounded-xl text-xs border border-[#1E282B]"
                        >
                          <span className="text-[#E8E9E7]">{stat.nameRu}</span>
                          <div className="flex items-center gap-3 tabular-nums text-[11px]">
                            <span className="text-[#869194]">{stat.setsCount} подх.</span>
                            <span className="font-bold text-[#58C995]">
                              {formatTonnage(stat.weeklyTonnageKg || 0)}
                            </span>
                          </div>
                        </div>
                      ))}
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          </div>
            </>
          )}
        </>
      )}
    </motion.div>
  );
};
