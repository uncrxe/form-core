import React from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { AnnualHeatmapCalendar } from './AnnualHeatmapCalendar';
import {
  WorkoutProgram,
  WorkoutSession,
  WeeklyScheduleDay,
  AdaptiveRecommendation,
} from '../types/workout';
import type { AdaptiveLoadAnalysis } from '../training-core/adaptiveLoad';
import { AdaptiveLoadBanner } from './AdaptiveLoadBanner';
import { Play, Calendar, Plus, ArrowRight } from 'lucide-react';
import {
  IOS_EASE,
  androidTapFeedback,
  staggerListContainer,
  staggerListItem,
  toastVariants,
} from '../utils/animations';
import { AnimatedNumber } from './common/MotionPrimitives';
import { useAppAnimations } from '../context/AnimationContext';

interface OverviewTabProps {
  year: number;
  onYearChange: (year: number) => void;
  activityMap: Record<string, 'completed' | 'skipped' | 'none'>;
  sessions?: WorkoutSession[];
  recentlyCompletedDate?: string | null;
  stats: {
    total: number;
    completed: number;
    skipped: number;
    streakDays: number;
  };
  totalActivityStats?: {
    completedWorkoutsCount: number;
    completedSportsCount: number;
    totalSessionsCount: number;
    totalActiveMinutes: number;
    totalLoadScore: number;
    sportCounts: Record<string, number>;
  };
  weeklySchedule?: WeeklyScheduleDay[];
  adaptiveLoadAnalysis?: AdaptiveLoadAnalysis | null;
  onAcceptRecommendation?: (rec: AdaptiveRecommendation) => void;
  onDismissRecommendation?: (rec: AdaptiveRecommendation) => void;
  onDayClick: (dateStr: string, currentStatus: 'completed' | 'skipped' | 'none') => void;
  programs: WorkoutProgram[];
  onStartWorkout: (workoutDay: any, programName: string) => void;
  onOpenSettings?: () => void;
  onOpenWeeklySchedule: () => void;
  onOpenSportModal: (date?: string) => void;
  onCreateProgram?: () => void;
  onQuickStart?: () => void;
}

const CARD_SURFACE_CLASS =
  'w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-4 sm:p-5 shadow-[0_4px_24px_rgba(0,0,0,0.35)]';

export const OverviewTab: React.FC<OverviewTabProps> = ({
  year,
  activityMap,
  sessions,
  recentlyCompletedDate,
  stats,
  totalActivityStats,
  weeklySchedule = [],
  adaptiveLoadAnalysis,
  onAcceptRecommendation,
  onDismissRecommendation,
  onDayClick,
  programs,
  onStartWorkout,
  onOpenWeeklySchedule,
  onOpenSportModal,
  onCreateProgram,
  onQuickStart,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const now = new Date();
  const todayFormatted = new Intl.DateTimeFormat('ru-RU', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
  }).format(now);
  const capitalizedToday = todayFormatted.charAt(0).toUpperCase() + todayFormatted.slice(1);
  const todayIso = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;

  const currentDayOfWeek = (now.getDay() + 6) % 7;
  const todaySchedule = weeklySchedule[currentDayOfWeek]?.activities || [];
  const primaryTodayAct = todaySchedule[0] || null;

  const activeProgram = programs.length > 0 ? programs[0] : null;
  const nextWorkout = activeProgram && activeProgram.workouts.length > 0 ? activeProgram.workouts[0] : null;

  const completedSessionsTotal = totalActivityStats
    ? totalActivityStats.totalSessionsCount
    : stats.completed;
  const totalActiveMinutes = totalActivityStats ? totalActivityStats.totalActiveMinutes : 0;
  const formattedActiveTime =
    totalActiveMinutes >= 60
      ? `${Math.floor(totalActiveMinutes / 60)}ч ${totalActiveMinutes % 60}м`
      : `${totalActiveMinutes} мин`;

  const nextWorkoutSetsCount = nextWorkout
    ? nextWorkout.exercises?.reduce((acc, ex) => acc + (ex.sets || 4), 0) || 0
    : 0;

  const intensityLabel = (intensity?: 'low' | 'medium' | 'high') => {
    if (intensity === 'high') return 'Высокая нагрузка';
    if (intensity === 'low') return 'Лёгкий темп';
    return 'Средний темп';
  };

  const handleQuickStartClick = () => {
    if (onQuickStart) {
      onQuickStart();
    } else if (nextWorkout && activeProgram) {
      onStartWorkout(nextWorkout, activeProgram.name);
    } else if (onCreateProgram) {
      onCreateProgram();
    }
  };

  return (
    <motion.div
      variants={staggerListContainer}
      initial={isMotionReduced ? false : 'hidden'}
      animate="show"
      className="w-full flex flex-col pb-4 space-y-3"
    >
      {/* 1. Верхняя часть: FORM с мятной точкой и дата */}
      <motion.header
        variants={staggerListItem}
        className="flex items-center justify-between gap-3 pt-2 px-0.5"
      >
        <div className="flex items-center gap-1.5">
          <span className="text-xl sm:text-2xl font-black tracking-tight text-[#E8E9E7] whitespace-nowrap">
            FORM
          </span>
          <motion.span
            initial={isMotionReduced ? false : { scale: 0.6, opacity: 0 }}
            animate={{ scale: 1, opacity: 1 }}
            transition={{ duration: 0.25, ease: IOS_EASE }}
            className="w-2 h-2 rounded-full bg-[#58C995] shadow-[0_0_8px_rgba(88,201,149,0.7)]"
          />
        </div>
        <span className="text-xs sm:text-sm font-medium text-[#869194] text-right truncate">
          {capitalizedToday}
        </span>
      </motion.header>

      <AnimatePresence>
        {recentlyCompletedDate && (
          <motion.div
            key="overview-completion-toast"
            role="status"
            variants={toastVariants}
            initial="initial"
            animate="animate"
            exit="exit"
            className="w-full bg-[#11181B] border border-[#58C995]/40 rounded-2xl px-4 py-3 text-xs font-semibold text-[#58C995]"
          >
            Тренировка завершена — запись добавлена в календарь.
          </motion.div>
        )}
      </AnimatePresence>

      <AnimatePresence>
        {adaptiveLoadAnalysis?.activeRecommendation &&
          onAcceptRecommendation &&
          onDismissRecommendation && (
            <AdaptiveLoadBanner
              key={adaptiveLoadAnalysis.activeRecommendation.id || adaptiveLoadAnalysis.activeRecommendation.category}
              recommendation={adaptiveLoadAnalysis.activeRecommendation}
              onAccept={onAcceptRecommendation}
              onDismiss={onDismissRecommendation}
            />
          )}
      </AnimatePresence>

      {/* 2. Краткая статистика */}
      <motion.section
        variants={staggerListItem}
        aria-label="Краткая статистика"
        className={CARD_SURFACE_CLASS}
      >
        <div className="grid grid-cols-3 divide-x divide-[#1E282B] text-center">
          <div className="px-1.5 min-w-0">
            <span className="block text-[11px] sm:text-xs font-medium text-[#869194] truncate">
              Тренировки
            </span>
            <span
              data-testid="overview-total-sessions"
              className={`block mt-1.5 text-xl sm:text-2xl font-extrabold tabular-nums leading-none ${
                completedSessionsTotal > 0 ? 'text-[#58C995]' : 'text-[#E8E9E7]'
              }`}
            >
              <AnimatedNumber value={completedSessionsTotal} />
            </span>
          </div>

          <div className="px-1.5 min-w-0">
            <span className="block text-[11px] sm:text-xs font-medium text-[#869194] truncate">
              Время
            </span>
            <span className="block mt-1.5 text-xl sm:text-2xl font-extrabold text-[#E8E9E7] tabular-nums leading-none truncate">
              {formattedActiveTime}
            </span>
          </div>

          <div className="px-1.5 min-w-0">
            <span className="block text-[11px] sm:text-xs font-medium text-[#869194] truncate">
              Серия
            </span>
            <span
              className={`block mt-1.5 text-xl sm:text-2xl font-extrabold tabular-nums leading-none ${
                stats.streakDays > 0 ? 'text-[#58C995]' : 'text-[#E8E9E7]'
              }`}
            >
              <AnimatedNumber value={stats.streakDays} /> дн.
            </span>
          </div>
        </div>
      </motion.section>

      {/* 3. Полноценный календарь активности */}
      <motion.div variants={staggerListItem}>
        <AnnualHeatmapCalendar
          year={year}
          sessions={sessions}
          weeklySchedule={weeklySchedule}
          activityMap={activityMap}
          onDayClick={onDayClick}
          onOpenSportModal={onOpenSportModal}
          onStartQuickWorkout={onQuickStart}
        />
      </motion.div>

      {/* 4. План на сегодня */}
      <motion.section
        variants={staggerListItem}
        aria-label="План на сегодня"
        className={`${CARD_SURFACE_CLASS} space-y-3.5`}
      >
        <div className="flex items-center justify-between gap-2">
          <h2 className="text-sm sm:text-base font-bold text-[#E8E9E7] truncate">
            План на сегодня
          </h2>
          <motion.button
            type="button"
            whileTap={isMotionReduced ? undefined : androidTapFeedback}
            onClick={onOpenWeeklySchedule}
            className="min-h-[36px] px-2.5 py-1.5 -mr-2 rounded-xl text-xs font-semibold text-[#58C995] hover:text-[#68D7A4] hover:bg-[#161F23] transition-colors whitespace-nowrap shrink-0 flex items-center gap-1.5 cursor-pointer"
          >
            <Calendar className="w-3.5 h-3.5" />
            <span>Расписание</span>
          </motion.button>
        </div>

        {primaryTodayAct ? (
          <div className="space-y-3">
            <div className="min-w-0 space-y-1">
              <div className="text-base sm:text-lg font-extrabold text-[#E8E9E7] leading-snug truncate">
                {primaryTodayAct.title}
              </div>
              <div className="flex items-center flex-wrap gap-x-2 gap-y-0.5 text-xs text-[#869194] tabular-nums">
                {primaryTodayAct.startTime && (
                  <>
                    <span>{primaryTodayAct.startTime}</span>
                    <span aria-hidden="true">·</span>
                  </>
                )}
                <span>~{primaryTodayAct.durationMinutes} мин</span>
                <span aria-hidden="true">·</span>
                <span>{intensityLabel(primaryTodayAct.intensity)}</span>
              </div>
              {todaySchedule.length > 1 && (
                <div className="pt-1 text-[11px] text-[#869194] truncate">
                  Ещё сегодня: {todaySchedule.slice(1).map((a) => a.title).join(', ')}
                </div>
              )}
            </div>

            {primaryTodayAct.sportType === 'strength' && nextWorkout && activeProgram ? (
              <motion.button
                type="button"
                whileTap={isMotionReduced ? undefined : androidTapFeedback}
                onClick={() => onStartWorkout(nextWorkout, activeProgram.name)}
                className="w-full min-h-[44px] py-2.5 px-4 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs sm:text-sm font-bold text-[#E8E9E7] flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <span>Начать: {nextWorkout.dayName}</span>
                <ArrowRight className="w-4 h-4 text-[#58C995]" />
              </motion.button>
            ) : (
              <motion.button
                type="button"
                whileTap={isMotionReduced ? undefined : androidTapFeedback}
                onClick={() => onOpenSportModal(todayIso)}
                className="w-full min-h-[44px] py-2.5 px-4 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs sm:text-sm font-bold text-[#E8E9E7] flex items-center justify-center gap-2 transition-colors cursor-pointer"
              >
                <Plus className="w-4 h-4 text-[#58C995]" />
                <span>Записать: {primaryTodayAct.title}</span>
              </motion.button>
            )}
          </div>
        ) : nextWorkout && activeProgram ? (
          <div className="space-y-3">
            <div className="min-w-0 space-y-1">
              <div className="text-base sm:text-lg font-extrabold text-[#E8E9E7] leading-snug truncate">
                {nextWorkout.dayName}
              </div>
              <div className="flex items-center flex-wrap gap-x-2 gap-y-0.5 text-xs text-[#869194] tabular-nums">
                <span className="truncate max-w-[160px] text-[#B6BFC1] font-medium">
                  {activeProgram.name}
                </span>
                <span aria-hidden="true">·</span>
                <span>{nextWorkout.exercises?.length || 0} упр.</span>
                <span aria-hidden="true">·</span>
                <span>{nextWorkoutSetsCount} подх.</span>
                <span aria-hidden="true">·</span>
                <span>~{nextWorkout.estimatedDuration || 55} мин</span>
              </div>
            </div>

            <motion.button
              type="button"
              whileTap={isMotionReduced ? undefined : androidTapFeedback}
              onClick={() => onStartWorkout(nextWorkout, activeProgram.name)}
              className="w-full min-h-[44px] py-2.5 px-4 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs sm:text-sm font-bold tracking-wide text-[#E8E9E7] flex items-center justify-center gap-2 transition-colors cursor-pointer"
            >
              <span>НАЧАТЬ ТРЕНИРОВКУ</span>
              <ArrowRight className="w-4 h-4 text-[#58C995]" />
            </motion.button>
          </div>
        ) : (
          <div className="space-y-3">
            <p className="text-xs sm:text-sm text-[#869194] leading-relaxed">
              На сегодня тренировка не запланирована. Настройте расписание или создайте программу.
            </p>
            <div className="flex flex-wrap items-center gap-2">
              {onCreateProgram && (
                <motion.button
                  type="button"
                  whileTap={isMotionReduced ? undefined : androidTapFeedback}
                  onClick={onCreateProgram}
                  className="flex-1 min-w-[140px] min-h-[44px] py-2.5 px-4 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs font-bold text-[#E8E9E7] transition-colors cursor-pointer"
                >
                  Создать программу
                </motion.button>
              )}
              <motion.button
                type="button"
                whileTap={isMotionReduced ? undefined : androidTapFeedback}
                onClick={() => onOpenSportModal(todayIso)}
                className="min-h-[44px] py-2.5 px-4 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-xs font-semibold text-[#869194] hover:text-[#E8E9E7] transition-colors whitespace-nowrap cursor-pointer"
              >
                + Спорт
              </motion.button>
            </div>
          </div>
        )}
      </motion.section>

      {/* 5. Быстрый старт */}
      <motion.section
        variants={staggerListItem}
        aria-label="Быстрый старт"
        className="w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-5 sm:p-6 space-y-4 shadow-[0_4px_24px_rgba(0,0,0,0.35)]"
      >
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0">
            <h2 className="text-sm sm:text-base font-bold text-[#E8E9E7]">
              Быстрый старт
            </h2>
            <p className="text-xs text-[#869194] mt-0.5 truncate">
              Свободная тренировка без привязки к плану
            </p>
          </div>
          <motion.button
            type="button"
            whileTap={isMotionReduced ? undefined : androidTapFeedback}
            onClick={() => onOpenSportModal(todayIso)}
            className="min-h-[36px] px-2.5 py-1.5 -mr-2 rounded-xl text-xs font-semibold text-[#869194] hover:text-[#58C995] hover:bg-[#161F23] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            + Спорт
          </motion.button>
        </div>

        <motion.button
          type="button"
          whileTap={isMotionReduced ? undefined : { scale: 0.985 }}
          transition={{ duration: 0.1 }}
          onClick={handleQuickStartClick}
          className="w-full min-h-[48px] py-3.5 px-5 rounded-2xl bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-sm tracking-tight flex items-center justify-center gap-2 transition-colors cursor-pointer shadow-md"
        >
          <Play className="w-4 h-4 fill-[#080D0E]" />
          <span>Быстрый старт</span>
        </motion.button>
      </motion.section>
    </motion.div>
  );
};
