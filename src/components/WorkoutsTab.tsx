import React, { useState, useMemo, useEffect, useRef } from 'react';
import {
  WorkoutProgram,
  WorkoutSession,
  ProgramWorkoutDay,
  WeeklyScheduleDay,
  MuscleGroup,
  MUSCLE_DEFINITIONS,
  SPORT_DEFINITIONS,
  AdaptiveRecommendation,
  AdaptiveRecommendationHistoryEntry,
  POST_WORKOUT_WELLBEING_LABELS,
} from '../types/workout';
import { StorageService } from '../services/storage';
import { formatLocalIsoDate } from '../training-core/dateUtils';
import { findExerciseInUnifiedCatalog, isBodyweightOnlyExercise } from '../training-core/catalog';
import { normalizeMuscleKeyPure } from '../training-core/muscles';
import {
  resolveSessionDurationSeconds,
  formatDurationHMS,
} from '../training-core/workoutDuration';
import {
  AdaptiveLoadAnalysis,
  resolveSessionWellbeing,
} from '../training-core/adaptiveLoad';
import {
  checkWorkoutLaunchSafety,
  confirmWellbeingPainArea,
  StalePainArea,
} from '../services/safetyContext';
import { WorkoutAnalyticsView } from './WorkoutAnalyticsView';

const LazyExerciseLibraryView = React.lazy(() =>
  import('./ExerciseLibraryView').then((m) => ({ default: m.ExerciseLibraryView }))
);
import { Modal, ConfirmModal } from './common/Modal';
import {
  Plus,
  Sparkles,
  Play,
  Calendar,
  Dumbbell,
  Trash2,
  Edit3,
  Copy,
  Clock,
  History,
  CheckCircle2,
  ChevronRight,
  ChevronDown,
  Award,
  RotateCcw,
  Layers,
  Zap,
  Target,
  Sliders,
  Pause,
  Archive,
  Trophy,
  Check,
  Flame,
  ArrowRightLeft,
  ShieldAlert,
  Moon,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import {
  IOS_EASE,
  IOS_SPRING_PILL,
  expandCollapseVariants,
  subTabVariants,
  toastVariants,
} from '../utils/animations';

interface WorkoutsTabProps {
  programs: WorkoutProgram[];
  sessions: WorkoutSession[];
  weeklySchedule?: WeeklyScheduleDay[];
  onOpenWeeklySchedule?: () => void;
  onStartProgramWorkout: (day: ProgramWorkoutDay, programName: string, programId: string) => void;
  onStartCustomQuickWorkout: () => void;
  onCreateProgram: () => void;
  onGenerateProgram: () => void;
  onEditProgram: (program: WorkoutProgram) => void;
  onDuplicateProgram: (programId: string) => void;
  onDeleteProgram: (programId: string) => void;
  onDeleteSession: (sessionId: string) => void;
  onOpenEquipment?: () => void;
  onOpenParameters?: () => void;
  activeDraft?: WorkoutSession | null;
  onResumeDraft?: (draft: WorkoutSession) => void;
  onDiscardDraft?: () => void;
  requestedSubTab?: {
    tab: 'programs' | 'analytics' | 'history' | 'library';
    nonce: number;
  } | null;
  adaptiveLoadAnalysis?: AdaptiveLoadAnalysis | null;
  adaptiveHistory?: AdaptiveRecommendationHistoryEntry[];
  onAcceptRecommendation?: (rec: AdaptiveRecommendation) => void;
  onDismissRecommendation?: (rec: AdaptiveRecommendation) => void;
}

const CARD_SURFACE_CLASS =
  'w-full bg-[#11181B] border border-[#1E282B] rounded-2xl p-3.5 sm:p-4 shadow-[0_4px_20px_rgba(0,0,0,0.28)]';

export const WorkoutsTab: React.FC<WorkoutsTabProps> = ({
  programs,
  sessions,
  weeklySchedule,
  onOpenWeeklySchedule,
  onStartProgramWorkout,
  onStartCustomQuickWorkout,
  onCreateProgram,
  onGenerateProgram,
  onEditProgram,
  onDuplicateProgram,
  onDeleteProgram,
  onDeleteSession,
  onOpenEquipment,
  onOpenParameters,
  activeDraft,
  onResumeDraft,
  onDiscardDraft,
  requestedSubTab,
  adaptiveLoadAnalysis,
  adaptiveHistory,
  onAcceptRecommendation,
  onDismissRecommendation,
}) => {
  const [activeSubTab, setActiveSubTab] = useState<'programs' | 'analytics' | 'history' | 'library'>(
    () => requestedSubTab?.tab || 'programs'
  );

  useEffect(() => {
    if (requestedSubTab?.tab) {
      setActiveSubTab(requestedSubTab.tab);
    }
  }, [requestedSubTab]);

  const [selectedProgramId, setSelectedProgramId] = useState<string>(
    () => (programs.find((p) => (p.status || 'active') === 'active') || programs[0])?.id || ''
  );
  const [expandedDayId, setExpandedDayId] = useState<string | null>(null);

  // When a new program is added (e.g. created or generated), focus it cleanly
  const prevProgramCountRef = useRef<number>(programs.length);
  useEffect(() => {
    if (programs.length > prevProgramCountRef.current) {
      const firstActive = programs.find((p) => (p.status || 'active') === 'active') || programs[0];
      if (firstActive) {
        setSelectedProgramId(firstActive.id);
      }
    }
    prevProgramCountRef.current = programs.length;
  }, [programs]);

  // Status Filter for "Мои программы"
  const [programFilter, setProgramFilter] = useState<'all' | 'active' | 'paused' | 'completed' | 'archived'>('all');

  // Program Management Modals State
  const [showManageModal, setShowManageModal] = useState<boolean>(false);
  const [showCompleteModal, setShowCompleteModal] = useState<boolean>(false);
  const [showChangeGoalModal, setShowChangeGoalModal] = useState<boolean>(false);
  const [showReplaceModal, setShowReplaceModal] = useState<boolean>(false);

  // Form states for modals
  const [completionNote, setCompletionNote] = useState<string>('');
  const [newGoalInput, setNewGoalInput] = useState<string>('');
  const [replacementTargetId, setReplacementTargetId] = useState<string>('');

  // Transition / Preview state for launching workout
  const [previewWorkoutData, setPreviewWorkoutData] = useState<{
    day: ProgramWorkoutDay;
    programName: string;
    programId: string;
  } | null>(null);
  const [wellbeingVersion, setWellbeingVersion] = useState<number>(0);

  // Confirmation Modals State
  const [deleteProgramConfirm, setDeleteProgramConfirm] = useState<{ id: string; name: string } | null>(null);
  const [deleteSessionConfirm, setDeleteSessionConfirm] = useState<string | null>(null);
  const [showDiscardDraftConfirm, setShowDiscardDraftConfirm] = useState<boolean>(false);

  // Counts for filters
  const statusCounts = useMemo(() => {
    const counts = { all: programs.length, active: 0, paused: 0, completed: 0, archived: 0 };
    programs.forEach((p) => {
      const st = p.status || 'active';
      if (st in counts) {
        counts[st as keyof typeof counts]++;
      }
    });
    return counts;
  }, [programs]);

  // Filtered programs list
  const filteredPrograms = useMemo(() => {
    if (programFilter === 'all') return programs;
    return programs.filter((p) => (p.status || 'active') === programFilter);
  }, [programs, programFilter]);

  // Selected program strictly from filteredPrograms (null when filteredPrograms is empty)
  const selectedProgram = useMemo(() => {
    if (filteredPrograms.length === 0) return null;
    const foundInFiltered = filteredPrograms.find((p) => p.id === selectedProgramId);
    if (foundInFiltered) return foundInFiltered;
    return filteredPrograms[0];
  }, [filteredPrograms, selectedProgramId]);

  // Selected program calculated stats
  const selectedProgramStats = useMemo(() => {
    if (!selectedProgram) return null;
    return StorageService.calculateProgramStats(selectedProgram.id);
  }, [selectedProgram, sessions]);

  // Completed sessions & current weight
  const completedSessions = useMemo(
    () => sessions.filter((s) => s.status === 'completed'),
    [sessions]
  );
  const currentWeightKg = StorageService.getProfile().weightKg;

  // First truly active program
  const activeProgram = useMemo(() => {
    return programs.find((p) => (p.status || 'active') === 'active') || null;
  }, [programs]);

  const effectiveWeeklySchedule = useMemo(
    () =>
      weeklySchedule && weeklySchedule.length > 0
        ? weeklySchedule
        : StorageService.getWeeklySchedule(),
    [weeklySchedule]
  );

  const todayIso = useMemo(() => formatLocalIsoDate(new Date()), []);
  const hasCompletedToday = useMemo(
    () => completedSessions.some((s) => s.date === todayIso),
    [completedSessions, todayIso]
  );

  // Resolve today's plan from real weeklySchedule + activeProgram + sessions
  const todayPlan = useMemo(() => {
    const now = new Date();
    const currentDayOfWeek = (now.getDay() + 6) % 7; // 0 = Mon .. 6 = Sun

    const hasRootSchedule = effectiveWeeklySchedule.some((d) => (d.activities?.length || 0) > 0);
    const programSchedule = activeProgram?.weeklySchedule;
    const hasProgramSchedule = Boolean(
      programSchedule && programSchedule.some((d) => (d.activities?.length || 0) > 0)
    );
    const scheduleSource = hasRootSchedule
      ? effectiveWeeklySchedule
      : hasProgramSchedule && programSchedule
      ? programSchedule
      : null;

    const todayScheduleDay = scheduleSource
      ? scheduleSource.find((d) => d.dayOfWeek === currentDayOfWeek) || scheduleSource[currentDayOfWeek]
      : null;
    const todayActivities = todayScheduleDay?.activities || [];
    const nonRestActivities = todayActivities.filter((a) => a.sportType !== 'rest');
    const restActivity = todayActivities.find((a) => a.sportType === 'rest');

    const getNextProgramDay = (preferredDayId?: string): ProgramWorkoutDay | null => {
      if (!activeProgram || !activeProgram.workouts || activeProgram.workouts.length === 0) {
        return null;
      }
      if (preferredDayId) {
        const matched = activeProgram.workouts.find((w) => w.id === preferredDayId);
        if (matched) return matched;
      }
      const lastProgramSession = completedSessions.find(
        (s) => s.programId === activeProgram.id || s.programSnapshot?.programId === activeProgram.id
      );
      if (lastProgramSession?.programDayId) {
        const lastIdx = activeProgram.workouts.findIndex((w) => w.id === lastProgramSession.programDayId);
        if (lastIdx >= 0) {
          return activeProgram.workouts[(lastIdx + 1) % activeProgram.workouts.length];
        }
      }
      return activeProgram.workouts[0];
    };

    // 1. Explicit rest day or configured schedule with today free
    if (scheduleSource && ((restActivity && nonRestActivities.length === 0) || todayActivities.length === 0)) {
      return {
        kind: 'rest' as const,
        title: restActivity?.title || 'Сегодня день отдыха',
        subtitle: restActivity?.notes || 'Запланировано восстановление',
      };
    }

    // 2. Strength workout in schedule today
    const strengthAct = nonRestActivities.find((a) => a.sportType === 'strength');
    if (strengthAct) {
      const matchedDay = getNextProgramDay(strengthAct.strengthWorkoutDayId);
      if (matchedDay && activeProgram) {
        return {
          kind: 'program_workout' as const,
          program: activeProgram,
          day: matchedDay,
          title: matchedDay.dayName,
          exerciseCount: matchedDay.exercises?.length || 0,
          durationMinutes: matchedDay.estimatedDuration || strengthAct.durationMinutes || 45,
        };
      }
      return {
        kind: 'scheduled_activity' as const,
        title: strengthAct.title || 'Силовая тренировка',
        sportLabel: SPORT_DEFINITIONS.strength.nameRu,
        durationMinutes: strengthAct.durationMinutes || 60,
      };
    }

    // 3. Other sport activity in schedule today
    if (nonRestActivities.length > 0) {
      const primaryAct = nonRestActivities[0];
      const sportMeta = SPORT_DEFINITIONS[primaryAct.sportType] || SPORT_DEFINITIONS.other_sport;
      return {
        kind: 'scheduled_activity' as const,
        title: primaryAct.title || sportMeta.nameRu,
        sportLabel: sportMeta.nameRu,
        durationMinutes: primaryAct.durationMinutes || 45,
      };
    }

    // 4. No weekly schedule configured -> next workout of active program
    const fallbackDay = getNextProgramDay();
    if (fallbackDay && activeProgram) {
      return {
        kind: 'program_workout' as const,
        program: activeProgram,
        day: fallbackDay,
        title: fallbackDay.dayName,
        exerciseCount: fallbackDay.exercises?.length || 0,
        durationMinutes: fallbackDay.estimatedDuration || 45,
      };
    }

    // 5. No active program & no scheduled activity
    return {
      kind: 'empty' as const,
    };
  }, [effectiveWeeklySchedule, activeProgram, completedSessions]);

  // Helper to open transition preview modal
  const handleOpenPreview = (day: ProgramWorkoutDay, programName: string, programId: string) => {
    setPreviewWorkoutData({ day, programName, programId });
  };

  // Helper to start from preview
  const handleConfirmStart = () => {
    if (previewWorkoutData) {
      onStartProgramWorkout(
        previewWorkoutData.day,
        previewWorkoutData.programName,
        previewWorkoutData.programId
      );
      setPreviewWorkoutData(null);
    }
  };

  // Status Badge Renderer Helper
  const renderStatusBadge = (status?: string) => {
    const st = status || 'active';
    switch (st) {
      case 'active':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-xl text-[11px] font-semibold bg-[#161F23] text-[#58C995] border border-[#243136]">
            <span className="w-1.5 h-1.5 rounded-full bg-[#58C995]" />
            <span>Активная</span>
          </span>
        );
      case 'paused':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-xl text-[11px] font-semibold bg-[#161F23] text-[#E5A83B] border border-[#243136]">
            <Pause className="w-3 h-3" />
            <span>На паузе</span>
          </span>
        );
      case 'completed':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-xl text-[11px] font-semibold bg-[#161F23] text-[#5EA2EF] border border-[#243136]">
            <CheckCircle2 className="w-3 h-3" />
            <span>Завершена</span>
          </span>
        );
      case 'archived':
        return (
          <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-xl text-[11px] font-semibold bg-[#161F23] text-[#869194] border border-[#243136]">
            <Archive className="w-3 h-3" />
            <span>В архиве</span>
          </span>
        );
      default:
        return null;
    }
  };

  return (
    <div className="w-full flex flex-col pb-4 space-y-3 font-sans select-none">
      {/* 1. Header & Title with Quick Start button */}
      <div className="flex items-center justify-between gap-3 pt-2 px-0.5">
        <h1 className="text-xl sm:text-2xl font-black tracking-tight text-[#E8E9E7]">
          Тренировки
        </h1>

        <button
          type="button"
          onClick={onStartCustomQuickWorkout}
          className="min-h-[38px] px-3.5 py-2 bg-[#11181B] hover:bg-[#161F23] border border-[#1E282B] hover:border-[#58C995]/50 text-[#E8E9E7] rounded-2xl text-xs font-bold flex items-center gap-1.5 cursor-pointer transition-colors shrink-0"
        >
          <Zap className="w-3.5 h-3.5 text-[#58C995]" />
          <span>Быстрый старт</span>
        </button>
      </div>

      {/* 2. Active Draft Alert Banner if unfinished workout exists */}
      <AnimatePresence>
        {activeDraft && onResumeDraft && (
          <motion.div
            variants={toastVariants}
            initial="initial"
            animate="animate"
            exit="exit"
            className="w-full bg-[#11181B] border border-[#58C995]/40 rounded-3xl p-4 sm:p-5 flex items-center justify-between gap-3 shadow-[0_4px_24px_rgba(0,0,0,0.35)]"
          >
            <div className="flex items-center gap-3 min-w-0">
              <div className="w-10 h-10 rounded-2xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0">
                <Play className="w-4 h-4 fill-[#58C995]" />
              </div>
              <div className="min-w-0">
                <span className="text-[11px] font-medium text-[#58C995] block">
                  Незавершённая тренировка
                </span>
                <p className="text-sm font-bold text-[#E8E9E7] truncate">{activeDraft.name}</p>
              </div>
            </div>
            <div className="flex items-center gap-2 shrink-0">
              {onDiscardDraft && (
                <motion.button
                  whileTap={{ scale: 0.95 }}
                  type="button"
                  onClick={() => setShowDiscardDraftConfirm(true)}
                  className="px-2.5 py-2 text-xs font-medium text-[#869194] hover:text-[#E05353] rounded-xl hover:bg-[#161F23] transition-colors cursor-pointer"
                >
                  Сбросить
                </motion.button>
              )}
              <motion.button
                whileTap={{ scale: 0.95 }}
                type="button"
                onClick={() => onResumeDraft(activeDraft)}
                className="px-4 py-2 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-bold text-xs rounded-2xl transition-colors cursor-pointer"
              >
                Продолжить
              </motion.button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* 3. Sub-navigation tabs: Programs, Analytics, History, Catalog */}
      <div className="w-full grid grid-cols-4 items-center gap-1 p-1 bg-[#11181B] rounded-2xl border border-[#1E282B] shadow-[0_4px_20px_rgba(0,0,0,0.28)]">
        {[
          { id: 'programs' as const, label: 'Программы' },
          { id: 'analytics' as const, label: 'Аналитика' },
          { id: 'history' as const, label: `История (${sessions.length})` },
          { id: 'library' as const, label: 'Каталог' },
        ].map((tab) => {
          const isActive = activeSubTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveSubTab(tab.id)}
              className={`relative min-h-[38px] py-2 px-1.5 text-[11px] sm:text-xs rounded-xl text-center truncate cursor-pointer transition-colors ${
                isActive ? 'text-[#58C995] font-bold' : 'font-semibold text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              {isActive && (
                <motion.div
                  layoutId="workouts-subtab-pill"
                  transition={IOS_SPRING_PILL}
                  className="absolute inset-0 bg-[#13201C] border border-[#58C995]/40 rounded-xl"
                />
              )}
              <span className="relative z-10">{tab.label}</span>
            </button>
          );
        })}
      </div>

      <AnimatePresence mode="wait" initial={false}>
      {/* SUB-TAB 1: MAIN WORKOUTS SCREEN (4 CORE ELEMENTS) */}
      {activeSubTab === 'programs' && (
        <motion.div
          key="programs"
          variants={subTabVariants}
          initial="initial"
          animate="animate"
          exit="exit"
          className="space-y-3"
        >
          {/* ========================================================= */}
          {/* 1. СЕГОДНЯШНИЙ ПЛАН                                       */}
          {/* ========================================================= */}
          <section
            aria-label="Сегодняшний план"
            className="w-full bg-[#101A17] border border-[#1E3029] rounded-2xl p-3.5 sm:p-4 shadow-[0_4px_20px_rgba(0,0,0,0.28)] space-y-3"
          >
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2 min-w-0">
                <span className="w-2 h-2 rounded-full bg-[#58C995] shrink-0" />
                <h2 className="text-xs sm:text-sm font-bold text-[#E8E9E7] truncate">
                  Сегодняшний план
                </h2>
                {hasCompletedToday && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg bg-[#15241E] border border-[#243D32] text-[11px] font-medium text-[#58C995] shrink-0">
                    <Check className="w-3 h-3" />
                    <span>Выполнено</span>
                  </span>
                )}
              </div>

              {onOpenWeeklySchedule && (
                <button
                  type="button"
                  onClick={onOpenWeeklySchedule}
                  className="min-h-[32px] px-2 py-1 -mr-1.5 rounded-lg text-xs font-medium text-[#869194] hover:text-[#58C995] hover:bg-[#15221D] transition-colors flex items-center gap-1 shrink-0 cursor-pointer"
                >
                  <Calendar className="w-3.5 h-3.5" />
                  <span>Расписание</span>
                </button>
              )}
            </div>

            {todayPlan.kind === 'program_workout' && (
              <div className="space-y-3">
                <div className="min-w-0 space-y-1">
                  <span className="text-xs font-medium text-[#869194] block truncate">
                    {todayPlan.program.name}
                  </span>
                  <h3 className="text-base sm:text-lg font-extrabold text-[#E8E9E7] leading-snug">
                    {todayPlan.title}
                  </h3>
                  <div className="flex items-center gap-2 text-xs text-[#869194] tabular-nums">
                    <span className="text-[#E8E9E7] font-semibold">
                      {todayPlan.exerciseCount} упр.
                    </span>
                    <span aria-hidden="true">·</span>
                    <span className="inline-flex items-center gap-1">
                      <Clock className="w-3.5 h-3.5 text-[#58C995]" />
                      <span>~{todayPlan.durationMinutes} мин</span>
                    </span>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={() =>
                    handleOpenPreview(todayPlan.day, todayPlan.program.name, todayPlan.program.id)
                  }
                  className="w-full min-h-[44px] py-2.5 px-4 bg-[#58C995] hover:bg-[#68D7A4] active:scale-[0.99] text-[#080D0E] font-extrabold text-xs sm:text-sm rounded-xl flex items-center justify-center gap-2 cursor-pointer transition-all"
                >
                  <Play className="w-4 h-4 fill-[#080D0E]" />
                  <span>Начать тренировку</span>
                </button>
              </div>
            )}

            {todayPlan.kind === 'scheduled_activity' && (
              <div className="space-y-3">
                <div className="min-w-0 space-y-1">
                  <span className="text-xs font-medium text-[#869194] block truncate">
                    {todayPlan.sportLabel}
                  </span>
                  <h3 className="text-base sm:text-lg font-extrabold text-[#E8E9E7] leading-snug">
                    {todayPlan.title}
                  </h3>
                  <div className="flex items-center gap-2 text-xs text-[#869194] tabular-nums">
                    <span className="inline-flex items-center gap-1">
                      <Clock className="w-3.5 h-3.5 text-[#58C995]" />
                      <span>~{todayPlan.durationMinutes} мин</span>
                    </span>
                  </div>
                </div>

                <button
                  type="button"
                  onClick={onStartCustomQuickWorkout}
                  className="w-full min-h-[44px] py-2.5 px-4 bg-[#58C995] hover:bg-[#68D7A4] active:scale-[0.99] text-[#080D0E] font-extrabold text-xs sm:text-sm rounded-xl flex items-center justify-center gap-2 cursor-pointer transition-all"
                >
                  <Play className="w-4 h-4 fill-[#080D0E]" />
                  <span>Начать тренировку</span>
                </button>
              </div>
            )}

            {todayPlan.kind === 'rest' && (
              <div className="flex items-center gap-3 py-1">
                <div className="w-10 h-10 rounded-xl bg-[#15221D] border border-[#22352D] text-[#58C995] flex items-center justify-center shrink-0">
                  <Moon className="w-4 h-4" />
                </div>
                <div className="min-w-0">
                  <h3 className="text-sm sm:text-base font-bold text-[#E8E9E7] truncate">
                    {todayPlan.title === 'День отдыха и суперкомпенсации' || todayPlan.title === 'Восстановление'
                      ? 'Сегодня день отдыха'
                      : todayPlan.title}
                  </h3>
                  <p className="text-xs text-[#869194] truncate mt-0.5">
                    {todayPlan.subtitle}
                  </p>
                </div>
              </div>
            )}

            {todayPlan.kind === 'empty' && (
              <div className="space-y-2.5">
                <div className="space-y-0.5">
                  <h3 className="text-sm sm:text-base font-bold text-[#E8E9E7]">
                    На сегодня тренировка не запланирована
                  </h3>
                  <p className="text-xs text-[#869194]">
                    Создайте программу вручную или сгенерируйте под ваши цели.
                  </p>
                </div>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={onCreateProgram}
                    className="min-h-[40px] py-2 px-3 bg-[#15221D] hover:bg-[#1A2B24] border border-[#243B31] text-xs font-bold text-[#E8E9E7] rounded-xl cursor-pointer transition-colors"
                  >
                    Создать
                  </button>
                  <button
                    type="button"
                    onClick={onGenerateProgram}
                    className="min-h-[40px] py-2 px-3 bg-[#58C995] hover:bg-[#68D7A4] text-xs font-extrabold text-[#080D0E] rounded-xl cursor-pointer transition-colors"
                  >
                    Сгенерировать
                  </button>
                </div>
              </div>
            )}
          </section>

          {/* ========================================================= */}
          {/* 2. СОЗДАТЬ ПРОГРАММУ & 3. СГЕНЕРИРОВАТЬ ПРОГРАММУ        */}
          {/* ========================================================= */}
          <section aria-label="Создание и генерация программы" className="grid grid-cols-2 gap-2.5">
            <button
              type="button"
              onClick={onCreateProgram}
              className="w-full min-h-[72px] p-3.5 bg-[#11181B] hover:bg-[#141F22] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex flex-col items-start justify-between gap-2 text-left cursor-pointer shadow-[0_4px_20px_rgba(0,0,0,0.28)] transition-colors"
            >
              <div className="w-8 h-8 rounded-xl bg-[#13201C] border border-[#21342C] text-[#58C995] flex items-center justify-center shrink-0">
                <Plus className="w-4 h-4" />
              </div>
              <div className="min-w-0 w-full">
                <span className="block text-xs sm:text-sm font-bold text-[#E8E9E7] leading-snug">
                  Создать программу
                </span>
                <span className="block text-[11px] text-[#869194] truncate mt-0.5">
                  Свой конструктор
                </span>
              </div>
            </button>

            <button
              type="button"
              onClick={onGenerateProgram}
              className="w-full min-h-[72px] p-3.5 bg-[#11181B] hover:bg-[#141F22] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex flex-col items-start justify-between gap-2 text-left cursor-pointer shadow-[0_4px_20px_rgba(0,0,0,0.28)] transition-colors"
            >
              <div className="w-8 h-8 rounded-xl bg-[#13201C] border border-[#21342C] text-[#58C995] flex items-center justify-center shrink-0">
                <Sparkles className="w-4 h-4" />
              </div>
              <div className="min-w-0 w-full">
                <span className="block text-xs sm:text-sm font-bold text-[#E8E9E7] leading-snug">
                  Сгенерировать программу
                </span>
                <span className="block text-[11px] text-[#869194] truncate mt-0.5">
                  Цели и инвентарь
                </span>
              </div>
            </button>
          </section>

          {/* ========================================================= */}
          {/* 4. МОИ ПРОГРАММЫ                                          */}
          {/* ========================================================= */}
          <section aria-label="Мои программы" className="space-y-2.5 pt-0.5">
            <div className="flex items-center justify-between px-0.5">
              <h2 className="text-sm font-bold text-[#E8E9E7]">
                Мои программы ({programs.length})
              </h2>
              {(onOpenEquipment || onOpenParameters) && (
                <div className="flex items-center gap-3">
                  {onOpenParameters && (
                    <button
                      type="button"
                      onClick={onOpenParameters}
                      className="text-xs font-medium text-[#869194] hover:text-[#58C995] cursor-pointer transition-colors"
                    >
                      Параметры
                    </button>
                  )}
                  {onOpenEquipment && (
                    <button
                      type="button"
                      onClick={onOpenEquipment}
                      className="text-xs font-medium text-[#869194] hover:text-[#58C995] cursor-pointer transition-colors"
                    >
                      Инвентарь
                    </button>
                  )}
                </div>
              )}
            </div>

            {/* Program Status Filter Chips */}
            {programs.length > 0 && (
              <div className="flex gap-1.5 overflow-x-auto pb-0.5 no-scrollbar">
                {[
                  { id: 'all', label: 'Все', count: statusCounts.all },
                  { id: 'active', label: 'Активные', count: statusCounts.active },
                  { id: 'paused', label: 'На паузе', count: statusCounts.paused },
                  { id: 'completed', label: 'Завершённые', count: statusCounts.completed },
                  { id: 'archived', label: 'Архив', count: statusCounts.archived },
                ].map((tab) => {
                  const isActive = programFilter === tab.id;
                  return (
                    <button
                      key={tab.id}
                      type="button"
                      onClick={() => setProgramFilter(tab.id as typeof programFilter)}
                      className={`px-2.5 py-1.5 rounded-xl text-xs font-semibold whitespace-nowrap cursor-pointer transition-colors border ${
                        isActive
                          ? 'bg-[#13201C] border-[#58C995]/50 text-[#58C995] font-bold'
                          : 'bg-[#11181B] border-[#1E282B] text-[#869194] hover:text-[#E8E9E7]'
                      }`}
                    >
                      <span>{tab.label}</span>
                      <span className="ml-1 text-[11px] opacity-75">({tab.count})</span>
                    </button>
                  );
                })}
              </div>
            )}

            {programs.length === 0 ? (
              <div className={`${CARD_SURFACE_CLASS} text-center py-5 space-y-1.5`}>
                <div className="w-9 h-9 rounded-xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center mx-auto">
                  <Dumbbell className="w-4 h-4" />
                </div>
                <p className="text-sm font-bold text-[#E8E9E7]">Нет сохранённых программ</p>
                <p className="text-xs text-[#869194] max-w-xs mx-auto">
                  Создайте свою программу или запустите генератор выше.
                </p>
              </div>
            ) : filteredPrograms.length === 0 ? (
              <div className={`${CARD_SURFACE_CLASS} text-center space-y-2.5`}>
                <p className="text-xs text-[#869194]">
                  Нет программ со статусом «
                  {programFilter === 'active'
                    ? 'Активные'
                    : programFilter === 'paused'
                    ? 'На паузе'
                    : programFilter === 'completed'
                    ? 'Завершённые'
                    : 'В архиве'}
                  ».
                </p>
                <button
                  type="button"
                  onClick={() => setProgramFilter('all')}
                  className="min-h-[38px] px-3.5 py-1.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-xs font-bold text-[#58C995] rounded-xl cursor-pointer transition-colors"
                >
                  Показать все ({programs.length})
                </button>
              </div>
            ) : (
              <div className="space-y-2.5">
                {filteredPrograms.map((p) => {
                  const isOpened = selectedProgram?.id === p.id;
                  const st = p.status || 'active';

                  if (!isOpened) {
                    const firstDay = p.workouts?.[0] || null;
                    return (
                      <div
                        key={p.id}
                        onClick={() => setSelectedProgramId(p.id)}
                        className="w-full bg-[#11181B] hover:bg-[#141D20] border border-[#1E282B] rounded-2xl p-3 sm:p-3.5 flex items-center justify-between gap-2.5 cursor-pointer transition-colors shadow-[0_2px_12px_rgba(0,0,0,0.22)]"
                      >
                        <div className="flex items-center gap-2.5 min-w-0">
                          <span
                            className={`w-2 h-2 rounded-full shrink-0 ${
                              st === 'active'
                                ? 'bg-[#58C995]'
                                : st === 'paused'
                                ? 'bg-[#E5A83B]'
                                : st === 'completed'
                                ? 'bg-[#5EA2EF]'
                                : 'bg-[#6D777B]'
                            }`}
                          />
                          <div className="min-w-0">
                            <h3 className="text-xs sm:text-sm font-bold text-[#E8E9E7] truncate">
                              {p.name}
                            </h3>
                            <span className="text-[11px] text-[#869194] block truncate">
                              {p.goal} · {p.daysPerWeek} дн./нед.
                            </span>
                          </div>
                        </div>

                        <div className="flex items-center gap-1 shrink-0">
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              onEditProgram(p);
                            }}
                            className="p-2 text-[#869194] hover:text-[#E8E9E7] rounded-xl hover:bg-[#161F23] cursor-pointer transition-colors"
                            title="Редактировать"
                            aria-label={`Редактировать ${p.name}`}
                          >
                            <Edit3 className="w-3.5 h-3.5" />
                          </button>
                          {firstDay && (
                            <button
                              type="button"
                              onClick={(e) => {
                                e.stopPropagation();
                                handleOpenPreview(firstDay, p.name, p.id);
                              }}
                              className="px-2.5 py-1.5 bg-[#13201C] hover:bg-[#192A24] border border-[#243D32] text-[#58C995] rounded-xl text-[11px] font-bold flex items-center gap-1 cursor-pointer transition-colors"
                            >
                              <Play className="w-3 h-3 fill-[#58C995]" />
                              <span>Старт</span>
                            </button>
                          )}
                          <ChevronDown className="w-4 h-4 text-[#869194]" />
                        </div>
                      </div>
                    );
                  }

                  return (
                    <div
                      key={p.id}
                      className="w-full bg-[#11181B] border border-[#22352E] rounded-2xl p-3.5 sm:p-4 shadow-[0_4px_20px_rgba(0,0,0,0.28)] space-y-3"
                    >
                      {/* Program Header */}
                      <div className="space-y-2">
                        <div className="flex items-start justify-between gap-2">
                          <div className="min-w-0 space-y-1">
                            <div className="flex items-center gap-1.5 flex-wrap">
                              {renderStatusBadge(p.status)}
                              {p.iterationCount && p.iterationCount > 1 && (
                                <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#58C995] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-xl">
                                  <RotateCcw className="w-3 h-3" />
                                  <span>Цикл {p.iterationCount}</span>
                                </span>
                              )}
                              <span className="text-[11px] font-medium text-[#869194]">
                                {p.goal} · {p.daysPerWeek} дн./нед.
                              </span>
                            </div>

                            <h3 className="text-sm sm:text-base font-bold text-[#E8E9E7] leading-snug">
                              {p.name}
                            </h3>
                            {p.description && (
                              <p className="text-xs text-[#869194] line-clamp-2 leading-relaxed">
                                {p.description}
                              </p>
                            )}
                          </div>
                        </div>

                        {/* Compact Program Actions Row */}
                        <div className="flex items-center justify-between gap-1.5 pt-0.5">
                          <div className="flex items-center gap-1.5">
                            <button
                              type="button"
                              onClick={() => onEditProgram(p)}
                              className="min-h-[34px] px-2.5 py-1.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#E8E9E7] rounded-xl text-xs font-semibold flex items-center gap-1.5 cursor-pointer transition-colors"
                              title="Редактировать"
                            >
                              <Edit3 className="w-3.5 h-3.5 text-[#58C995]" />
                              <span>Редактировать</span>
                            </button>

                            <button
                              type="button"
                              onClick={() => setShowManageModal(true)}
                              className="min-h-[34px] px-2.5 py-1.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-[#58C995] rounded-xl text-xs font-semibold flex items-center gap-1.5 cursor-pointer transition-colors"
                              title="Управление программой"
                            >
                              <Sliders className="w-3.5 h-3.5" />
                              <span>Управление</span>
                            </button>
                          </div>

                          <div className="flex items-center gap-1 shrink-0">
                            <button
                              type="button"
                              onClick={() => onDuplicateProgram(p.id)}
                              className="p-2 text-[#869194] hover:text-[#58C995] rounded-xl hover:bg-[#161F23] cursor-pointer transition-colors"
                              title="Дублировать"
                              aria-label="Дублировать"
                            >
                              <Copy className="w-3.5 h-3.5" />
                            </button>
                            <button
                              type="button"
                              onClick={() =>
                                setDeleteProgramConfirm({
                                  id: p.id,
                                  name: p.name,
                                })
                              }
                              className="p-2 text-[#869194] hover:text-[#E05353] rounded-xl hover:bg-[#161F23] cursor-pointer transition-colors"
                              title="Удалить"
                              aria-label="Удалить"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </div>
                      </div>

                      {/* Program Status Contextual Banners */}
                      {p.status === 'completed' && (
                        <div className="bg-[#161F23] border border-[#243136] rounded-xl p-3 space-y-2.5">
                          <div className="flex items-center justify-between gap-2">
                            <div className="flex items-center gap-2 min-w-0">
                              <Trophy className="w-4 h-4 text-[#5EA2EF] shrink-0" />
                              <div className="min-w-0">
                                <span className="text-xs font-bold text-[#E8E9E7] block">
                                  Программа завершена
                                </span>
                                <span className="text-[11px] text-[#869194] block truncate">
                                  {p.completedAt
                                    ? `Завершена ${new Date(p.completedAt).toLocaleDateString('ru-RU')}`
                                    : 'Результаты сохранены в истории'}
                                </span>
                              </div>
                            </div>
                            <button
                              type="button"
                              onClick={() => StorageService.repeatProgram(p.id)}
                              className="px-2.5 py-1.5 bg-[#11181B] hover:bg-[#1C272C] border border-[#243136] text-xs font-semibold text-[#58C995] rounded-xl cursor-pointer flex items-center gap-1 shrink-0 transition-colors"
                            >
                              <RotateCcw className="w-3 h-3" />
                              <span>Повторить</span>
                            </button>
                          </div>

                          {selectedProgramStats && (
                            <div className="grid grid-cols-4 gap-1.5 text-center">
                              <div className="bg-[#11181B] border border-[#1E282B] p-1.5 rounded-lg">
                                <span className="text-[10px] text-[#869194] block">Сессий</span>
                                <span className="text-xs font-bold text-[#E8E9E7] tabular-nums">
                                  {selectedProgramStats.totalWorkoutsCompleted}
                                </span>
                              </div>
                              <div className="bg-[#11181B] border border-[#1E282B] p-1.5 rounded-lg">
                                <span className="text-[10px] text-[#869194] block">Тоннаж</span>
                                <span className="text-xs font-bold text-[#58C995] tabular-nums truncate">
                                  {selectedProgramStats.totalVolumeKg >= 1000
                                    ? `${(selectedProgramStats.totalVolumeKg / 1000).toFixed(1)} т`
                                    : `${selectedProgramStats.totalVolumeKg} кг`}
                                </span>
                              </div>
                              <div className="bg-[#11181B] border border-[#1E282B] p-1.5 rounded-lg">
                                <span className="text-[10px] text-[#869194] block">Часов</span>
                                <span className="text-xs font-bold text-[#E8E9E7] tabular-nums">
                                  {(selectedProgramStats.totalDurationMinutes / 60).toFixed(1)}
                                </span>
                              </div>
                              <div className="bg-[#11181B] border border-[#1E282B] p-1.5 rounded-lg">
                                <span className="text-[10px] text-[#869194] block">Рекордов</span>
                                <span className="text-xs font-bold text-[#58C995] tabular-nums">
                                  {selectedProgramStats.personalRecordsCount}
                                </span>
                              </div>
                            </div>
                          )}
                        </div>
                      )}

                      {p.status === 'paused' && (
                        <div className="bg-[#161F23] border border-[#243136] rounded-xl p-2.5 flex items-center justify-between gap-2 text-xs">
                          <div className="flex items-center gap-2 min-w-0">
                            <Pause className="w-4 h-4 text-[#E5A83B] shrink-0" />
                            <span className="font-semibold text-[#E5A83B] truncate">На паузе</span>
                          </div>
                          <button
                            type="button"
                            onClick={() => StorageService.resumeProgram(p.id)}
                            className="px-3 py-1.5 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-bold rounded-xl cursor-pointer shrink-0 text-xs transition-colors"
                          >
                            Возобновить
                          </button>
                        </div>
                      )}

                      {p.status === 'archived' && (
                        <div className="bg-[#161F23] border border-[#243136] rounded-xl p-2.5 flex items-center justify-between gap-2 text-xs">
                          <div className="flex items-center gap-2 min-w-0">
                            <Archive className="w-4 h-4 text-[#869194] shrink-0" />
                            <span className="font-semibold text-[#E8E9E7] truncate">В архиве</span>
                          </div>
                          <button
                            type="button"
                            onClick={() => StorageService.resumeProgram(p.id)}
                            className="px-3 py-1.5 bg-[#11181B] hover:bg-[#1C272C] text-[#58C995] font-semibold rounded-xl cursor-pointer shrink-0 text-xs border border-[#243136] transition-colors"
                          >
                            Восстановить
                          </button>
                        </div>
                      )}

                      {/* Workout Days List */}
                      <div className="space-y-2 pt-0.5">
                        <span className="text-xs font-semibold text-[#869194] block">
                          Дни тренировок ({p.workouts.length})
                        </span>

                        {p.workouts.map((day) => {
                          const isExpanded = expandedDayId === day.id;

                          return (
                            <div
                              key={day.id}
                              className="bg-[#161F23] border border-[#1E282B] rounded-xl p-3 space-y-2 transition-colors"
                            >
                              <div
                                onClick={() => setExpandedDayId(isExpanded ? null : day.id)}
                                className="flex items-center justify-between cursor-pointer gap-2"
                              >
                                <div className="min-w-0">
                                  <h4 className="text-xs sm:text-sm font-bold text-[#E8E9E7] truncate">
                                    {day.dayName}
                                  </h4>
                                  <span className="text-[11px] text-[#869194] tabular-nums">
                                    {day.exercises.length} упр. · ~{day.estimatedDuration} мин
                                  </span>
                                </div>

                                <div className="flex items-center gap-2 shrink-0">
                                  <button
                                    type="button"
                                    onClick={(e) => {
                                      e.stopPropagation();
                                      handleOpenPreview(day, p.name, p.id);
                                    }}
                                    className="px-3 py-1.5 bg-[#13201C] hover:bg-[#192A24] border border-[#243D32] hover:border-[#58C995]/50 text-[#58C995] rounded-xl text-xs font-bold flex items-center gap-1 cursor-pointer transition-colors"
                                  >
                                    <Play className="w-3 h-3 fill-[#58C995]" />
                                    <span>Старт</span>
                                  </button>
                                  <ChevronDown
                                    className={`w-4 h-4 text-[#869194] transition-transform ${
                                      isExpanded ? 'rotate-180' : ''
                                    }`}
                                  />
                                </div>
                              </div>

                              <AnimatePresence initial={false}>
                                {isExpanded && day.exercises && day.exercises.length > 0 && (
                                  <motion.div
                                    variants={expandCollapseVariants}
                                    initial="initial"
                                    animate="animate"
                                    exit="exit"
                                    className="overflow-hidden"
                                  >
                                    <div className="space-y-1.5 pt-2 border-t border-[#1E282B] text-xs">
                                      {day.exercises.map((ex, exIdx) => (
                                        <div
                                          key={exIdx}
                                          className="flex items-center justify-between text-[#E8E9E7] py-1.5 px-2.5 rounded-lg bg-[#11181B] border border-[#1E282B]"
                                        >
                                          <span className="font-medium truncate pr-2">{ex.name}</span>
                                          <span className="text-[#869194] tabular-nums shrink-0 font-semibold">
                                            {ex.sets} × {ex.reps}
                                          </span>
                                        </div>
                                      ))}
                                      <motion.button
                                        whileTap={{ scale: 0.98 }}
                                        type="button"
                                        onClick={() => handleOpenPreview(day, p.name, p.id)}
                                        className="w-full mt-1 py-2 bg-[#11181B] hover:bg-[#1C272C] border border-[#243136] text-[#58C995] font-semibold text-xs rounded-xl flex items-center justify-center gap-1.5 cursor-pointer transition-colors"
                                      >
                                        <span>Открыть план дня</span>
                                        <ChevronRight className="w-3.5 h-3.5" />
                                      </motion.button>
                                    </div>
                                  </motion.div>
                                )}
                              </AnimatePresence>
                            </div>
                          );
                        })}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </section>
        </motion.div>
      )}

      {/* SUB-TAB 2: WORKOUT ANALYTICS */}
      {activeSubTab === 'analytics' && (
        <motion.div
          key="analytics"
          variants={subTabVariants}
          initial="initial"
          animate="animate"
          exit="exit"
        >
          <WorkoutAnalyticsView
            onStartWorkout={onStartCustomQuickWorkout}
            adaptiveLoadAnalysis={adaptiveLoadAnalysis}
            adaptiveHistory={adaptiveHistory}
            onAcceptRecommendation={onAcceptRecommendation}
            onDismissRecommendation={onDismissRecommendation}
          />
        </motion.div>
      )}

      {/* SUB-TAB 3: EXERCISE CATALOG */}
      {activeSubTab === 'library' && (
        <motion.div
          key="library"
          variants={subTabVariants}
          initial="initial"
          animate="animate"
          exit="exit"
        >
          <React.Suspense
            fallback={
              <div className={`${CARD_SURFACE_CLASS} py-10 text-center text-xs text-[#869194]`}>
                Загрузка каталога упражнений...
              </div>
            }
          >
            <LazyExerciseLibraryView />
          </React.Suspense>
        </motion.div>
      )}

      {/* SUB-TAB 4: WORKOUT HISTORY & REAL PRS */}
      {activeSubTab === 'history' && (
        <motion.div
          key="history"
          variants={subTabVariants}
          initial="initial"
          animate="animate"
          exit="exit"
          className="space-y-3"
        >
          {/* PRs overview */}
          {(() => {
            const benchPR = StorageService.getPersonalRecord('Жим штанги лежа');
            const squatPR = StorageService.getPersonalRecord('Приседания со штангой');
            const deadliftPR = StorageService.getPersonalRecord('Становая тяга');
            const pullupPR = StorageService.getPersonalRecord('Подтягивания широким хватом');
            const hasWeight = (pr: typeof benchPR) =>
              Boolean(pr && typeof pr.maxWeight === 'number' && pr.maxWeight > 0);
            const hasAnyPR = Boolean(
              hasWeight(benchPR) || hasWeight(squatPR) || hasWeight(deadliftPR) || pullupPR
            );

            return (
              <div className={`${CARD_SURFACE_CLASS} space-y-3.5`}>
                <div className="flex items-center gap-2">
                  <Award className="w-4 h-4 text-[#58C995]" />
                  <h2 className="text-sm sm:text-base font-bold text-[#E8E9E7]">
                    Личные рекорды
                  </h2>
                </div>

                {hasAnyPR ? (
                  <div className="grid grid-cols-2 gap-2.5">
                    <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                      <span className="text-xs font-medium text-[#869194] block">Жим лёжа</span>
                      <span className="text-base font-extrabold text-[#E8E9E7] tabular-nums mt-1 block">
                        {hasWeight(benchPR) ? `${benchPR!.maxWeight} кг` : '—'}
                      </span>
                    </div>
                    <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                      <span className="text-xs font-medium text-[#869194] block">Приседания</span>
                      <span className="text-base font-extrabold text-[#E8E9E7] tabular-nums mt-1 block">
                        {hasWeight(squatPR) ? `${squatPR!.maxWeight} кг` : '—'}
                      </span>
                    </div>
                    <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                      <span className="text-xs font-medium text-[#869194] block">Становая тяга</span>
                      <span className="text-base font-extrabold text-[#E8E9E7] tabular-nums mt-1 block">
                        {hasWeight(deadliftPR) ? `${deadliftPR!.maxWeight} кг` : '—'}
                      </span>
                    </div>
                    <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] p-3">
                      <span className="text-xs font-medium text-[#869194] block">Подтягивания</span>
                      <span className="text-base font-extrabold text-[#E8E9E7] tabular-nums mt-1 block">
                        {pullupPR
                          ? hasWeight(pullupPR)
                            ? `+${pullupPR.maxWeight} кг`
                            : `${pullupPR.maxReps} повт`
                          : '—'}
                      </span>
                    </div>
                  </div>
                ) : (
                  <p className="text-xs text-[#869194] text-center py-2">
                    Рекорды пока не зафиксированы.
                  </p>
                )}
              </div>
            );
          })()}

          {/* Past Sessions List */}
          {sessions.length === 0 ? (
            <div className={`${CARD_SURFACE_CLASS} p-7 text-center`}>
              <History className="w-7 h-7 text-[#58C995] mx-auto mb-2" />
              <p className="text-sm font-bold text-[#E8E9E7]">История пуста</p>
              <p className="text-xs text-[#869194] mt-1">
                Завершите свою первую тренировку, чтобы увидеть запись здесь.
              </p>
            </div>
          ) : (
            sessions.map((sess, sessIdx) => (
              <motion.div
                key={sess.id}
                initial={{ opacity: 0, y: 8 }}
                animate={{ opacity: 1, y: 0 }}
                transition={{
                  duration: 0.2,
                  delay: Math.min(sessIdx * 0.03, 0.18),
                  ease: IOS_EASE,
                }}
                className={`${CARD_SURFACE_CLASS} hover:border-[#2C3A3F] space-y-3 transition-colors`}
              >
                <div className="flex items-start gap-3">
                  {/* Duration Inset Squircle */}
                  <div className="w-16 h-16 sm:w-20 sm:h-20 rounded-2xl bg-[#161F23] border border-[#243136] shrink-0 flex flex-col items-center justify-center p-2 text-center">
                    {(() => {
                      const durSec = resolveSessionDurationSeconds(sess);
                      if (durSec >= 3600) {
                        const h = Math.floor(durSec / 3600);
                        const m = Math.floor((durSec % 3600) / 60);
                        return (
                          <>
                            <span className="tabular-nums font-extrabold text-[#E8E9E7] text-xs sm:text-sm leading-tight">
                              {h}ч {m}м
                            </span>
                            <span className="text-[10px] font-mono text-[#58C995] mt-1 tabular-nums">
                              {formatDurationHMS(durSec)}
                            </span>
                          </>
                        );
                      }
                      if (durSec > 0 && durSec < 60) {
                        return (
                          <>
                            <span className="tabular-nums font-extrabold text-[#E8E9E7] text-base sm:text-lg leading-none">
                              {durSec}
                            </span>
                            <span className="text-[10px] font-medium text-[#869194] mt-1">
                              сек
                            </span>
                          </>
                        );
                      }
                      const mins = durSec > 0 ? Math.floor(durSec / 60) : (sess.durationMinutes || 0);
                      return (
                        <>
                          <span className="tabular-nums font-extrabold text-[#E8E9E7] text-base sm:text-lg leading-none">
                            {mins}
                          </span>
                          <span className="text-[10px] font-medium text-[#869194] mt-1">
                            мин
                          </span>
                        </>
                      );
                    })()}
                  </div>

                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex items-center justify-between gap-2">
                      <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-lg bg-[#161F23] border border-[#243136] text-[11px] font-semibold text-[#58C995]">
                        <CheckCircle2 className="w-3 h-3 text-[#58C995]" />
                        <span>Завершено</span>
                      </span>
                      <button
                        type="button"
                        onClick={() => setDeleteSessionConfirm(sess.id)}
                        className="p-1 text-[#869194] hover:text-[#E05353] cursor-pointer transition-colors"
                        title="Удалить запись"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>

                    <h3 className="text-sm sm:text-base font-bold text-[#E8E9E7] leading-snug">
                      {sess.name}
                    </h3>
                    <span className="text-xs text-[#869194] block">{sess.date}</span>
                  </div>
                </div>

                {/* Secondary Info Bar */}
                <div className="rounded-2xl bg-[#161F23] border border-[#1E282B] py-2.5 px-3.5 flex items-center justify-between text-xs font-medium text-[#869194]">
                  <div className="flex items-center gap-1.5">
                    <Flame className="w-3.5 h-3.5 text-[#58C995]" />
                    <span>Тоннаж:</span>
                    <span className="font-bold text-[#58C995] tabular-nums">
                      {StorageService.getSessionVolumeKg(sess, currentWeightKg).toLocaleString('ru-RU')} кг
                    </span>
                  </div>
                  <div className="tabular-nums text-[#E8E9E7] font-semibold">
                    {sess.completedSets || 0} подх.
                  </div>
                </div>

                {/* Post-Workout Wellbeing Meta */}
                {(() => {
                  const wb = resolveSessionWellbeing(sess);
                  if (wb.status === 'rated' && wb.score !== null) {
                    const colorClass =
                      wb.score <= 2
                        ? 'text-[#FCA5A5]'
                        : wb.score === 3
                        ? 'text-[#B6BFC1]'
                        : 'text-[#58C995]';
                    return (
                      <div
                        data-testid={`history-wellbeing-${sess.id}`}
                        className="flex items-center justify-between text-[11px] px-1 text-[#869194]"
                      >
                        <span>Самочувствие после тренировки</span>
                        <span className={`font-bold tabular-nums ${colorClass}`}>
                          {wb.score}/5 — {POST_WORKOUT_WELLBEING_LABELS[wb.score]}
                        </span>
                      </div>
                    );
                  }
                  if (wb.status === 'skipped') {
                    return (
                      <div
                        data-testid={`history-wellbeing-${sess.id}`}
                        className="flex items-center justify-between text-[11px] px-1 text-[#6D777B]"
                      >
                        <span>Самочувствие после тренировки</span>
                        <span>Пропущено</span>
                      </div>
                    );
                  }
                  return null;
                })()}
              </motion.div>
            ))
          )}
        </motion.div>
      )}
      </AnimatePresence>

      {/* ======================================================================= */}
      {/* 2. UNIFIED MODAL: WORKOUT PREVIEW / LAUNCH SHEET                        */}
      {/* ======================================================================= */}
      {(() => {
        const customExercisesForPreview = StorageService.getCustomExercises();
        const enrichedPreviewExercises = previewWorkoutData
          ? (previewWorkoutData.day.exercises || []).map((ex) => {
              const catalogItem = findExerciseInUnifiedCatalog(
                ex.exerciseId,
                ex.name,
                customExercisesForPreview,
                ex.targetMuscle
              );
              return {
                ...ex,
                exerciseId: ex.exerciseId || catalogItem?.id,
                targetMuscle: ex.targetMuscle || catalogItem?.primaryMuscle,
                secondaryMuscles:
                  ex.secondaryMuscles && ex.secondaryMuscles.length > 0
                    ? ex.secondaryMuscles
                    : catalogItem?.secondaryMuscles,
                requiredEquipment: ex.requiredEquipment || catalogItem?.requiredEquipment,
              };
            })
          : [];
        const previewSafety =
          previewWorkoutData && wellbeingVersion >= 0
            ? checkWorkoutLaunchSafety(enrichedPreviewExercises)
            : null;
        const blockedIndexSet = new Set(
          (previewSafety?.blockedExercises || []).map((b) => b.index)
        );
        const hasGlobalBlock = Boolean(
          previewSafety?.blockedExercises.some(
            (b) => b.decision.blockedByAge || b.decision.blockedByPain
          )
        );
        const safeCount = previewSafety?.safeExercises.length || 0;
        const canStartSafeOnly = Boolean(
          previewSafety && !previewSafety.allowed && safeCount > 0 && !hasGlobalBlock
        );
        const formatStaleZoneRu = (area: StalePainArea): string => {
          if (area.areaType === 'general') return 'Суставы и связки';
          const def = MUSCLE_DEFINITIONS[area.zoneKey as MuscleGroup];
          return def?.nameRu || area.rawKey || area.zoneKey;
        };

        return (
          <Modal
            isOpen={Boolean(previewWorkoutData)}
            onClose={() => setPreviewWorkoutData(null)}
            title={previewWorkoutData?.day.dayName}
            subtitle={previewWorkoutData?.programName}
            surfaceVariant="graphite"
            icon={<Play className="w-5 h-5 fill-[#58C995] text-[#58C995]" />}
            footer={
              previewWorkoutData ? (
                <div className="space-y-2">
                  {previewSafety && !previewSafety.allowed ? (
                    canStartSafeOnly ? (
                      <button
                        type="button"
                        onClick={() => {
                          const filteredDay: ProgramWorkoutDay = {
                            ...previewWorkoutData.day,
                            exercises: (previewWorkoutData.day.exercises || []).filter(
                              (_, idx) => !blockedIndexSet.has(idx)
                            ),
                          };
                          onStartProgramWorkout(
                            filteredDay,
                            previewWorkoutData.programName,
                            previewWorkoutData.programId
                          );
                          setPreviewWorkoutData(null);
                        }}
                        className="w-full min-h-[44px] py-3 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-xs sm:text-sm rounded-2xl flex items-center justify-center gap-2 cursor-pointer transition-colors"
                      >
                        <Play className="w-4 h-4 fill-[#080D0E]" />
                        <span>Начать без заблокированных ({safeCount})</span>
                      </button>
                    ) : (
                      <button
                        type="button"
                        disabled
                        className="w-full min-h-[44px] py-3 bg-[#161F23] border border-[#5C2626] text-[#FCA5A5] font-bold text-xs rounded-2xl flex items-center justify-center gap-2 cursor-not-allowed opacity-80"
                      >
                        <ShieldAlert className="w-4 h-4 text-[#F87171]" />
                        <span>Запуск заблокирован Safety Guard</span>
                      </button>
                    )
                  ) : (
                    <button
                      type="button"
                      onClick={handleConfirmStart}
                      className="w-full min-h-[44px] py-3 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-sm rounded-2xl flex items-center justify-center gap-2 cursor-pointer transition-colors"
                    >
                      <Play className="w-4 h-4 fill-[#080D0E]" />
                      <span>Начать тренировку</span>
                    </button>
                  )}

                  <button
                    type="button"
                    onClick={() => setPreviewWorkoutData(null)}
                    className="w-full py-2 text-xs text-[#869194] hover:text-[#E8E9E7] font-medium text-center cursor-pointer"
                  >
                    Отмена
                  </button>
                </div>
              ) : undefined
            }
          >
            {previewWorkoutData && (
              <div className="space-y-3.5">
                {previewSafety && !previewSafety.allowed && (
                  <div
                    role="alert"
                    className="p-3 rounded-2xl bg-[#161F23] border border-[#5C2626] text-xs text-[#FCA5A5] space-y-1"
                  >
                    <div className="flex items-center gap-1.5 font-bold text-[#F87171]">
                      <ShieldAlert className="w-4 h-4 shrink-0" />
                      <span>Safety Guard обнаружил ограничения:</span>
                    </div>
                    {previewSafety.vetoReasons.map((r, i) => (
                      <div key={i} className="text-[11px]">
                        • {r}
                      </div>
                    ))}
                  </div>
                )}

                {previewSafety &&
                  !previewSafety.allowed &&
                  previewSafety.requiresWellbeingUpdate &&
                  previewSafety.stalePainAreas &&
                  previewSafety.stalePainAreas.length > 0 && (
                    <div className="p-3 rounded-2xl bg-[#161F23] border border-[#4A3B18] text-xs space-y-2.5">
                      <div className="font-bold text-[#FCD34D]">
                        Устаревшая отметка о боли — подтвердите текущее состояние:
                      </div>
                      <div className="space-y-2">
                        {previewSafety.stalePainAreas.map((area) => (
                          <div
                            key={`${area.areaType}:${area.zoneKey}`}
                            className="p-2.5 rounded-xl bg-[#11181B] border border-[#1E282B] space-y-2"
                          >
                            <div className="flex items-center justify-between gap-2 text-[#E8E9E7]">
                              <span className="font-bold">{formatStaleZoneRu(area)}</span>
                              <span className="text-[11px] text-[#FCD34D]">
                                {area.level}/10 ({area.daysAgo} дн. назад)
                              </span>
                            </div>
                            <div className="flex flex-wrap gap-1.5">
                              <button
                                type="button"
                                onClick={() => {
                                  confirmWellbeingPainArea(area, area.level);
                                  setWellbeingVersion((v) => v + 1);
                                }}
                                className="px-2.5 py-1.5 rounded-xl bg-[#161F23] hover:bg-[#1C272C] border border-[#5C2626] text-[#FCA5A5] text-[11px] font-bold cursor-pointer transition-colors"
                              >
                                Боль сохраняется
                              </button>
                              {area.level >= 2 && (
                                <button
                                  type="button"
                                  onClick={() => {
                                    confirmWellbeingPainArea(area, 1);
                                    setWellbeingVersion((v) => v + 1);
                                  }}
                                  className="px-2.5 py-1.5 rounded-xl bg-[#161F23] hover:bg-[#1C272C] border border-[#5C491C] text-[#FCD34D] text-[11px] font-bold cursor-pointer transition-colors"
                                >
                                  Стала слабее (1/10)
                                </button>
                              )}
                              <button
                                type="button"
                                onClick={() => {
                                  confirmWellbeingPainArea(area, 0);
                                  setWellbeingVersion((v) => v + 1);
                                }}
                                className="px-2.5 py-1.5 rounded-xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-[#58C995] text-[11px] font-bold cursor-pointer transition-colors"
                              >
                                Боль прошла (0)
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                {/* Workout Key Metrics Row */}
                <div className="grid grid-cols-3 gap-2">
                  <div className="bg-[#161F23] border border-[#1E282B] p-3 rounded-2xl text-center">
                    <Clock className="w-4 h-4 text-[#58C995] mx-auto mb-1" />
                    <span className="text-[11px] text-[#869194] block">Длительность</span>
                    <span className="text-xs font-bold text-[#E8E9E7] tabular-nums">
                      ~{previewWorkoutData.day.estimatedDuration || 55} мин
                    </span>
                  </div>

                  <div className="bg-[#161F23] border border-[#1E282B] p-3 rounded-2xl text-center">
                    <Dumbbell className="w-4 h-4 text-[#58C995] mx-auto mb-1" />
                    <span className="text-[11px] text-[#869194] block">Упражнений</span>
                    <span className="text-xs font-bold text-[#E8E9E7] tabular-nums">
                      {previewWorkoutData.day.exercises?.length || 0}
                    </span>
                  </div>

                  <div className="bg-[#161F23] border border-[#1E282B] p-3 rounded-2xl text-center">
                    <Layers className="w-4 h-4 text-[#58C995] mx-auto mb-1" />
                    <span className="text-[11px] text-[#869194] block">Подходов</span>
                    <span className="text-xs font-bold text-[#58C995] tabular-nums">
                      {previewWorkoutData.day.exercises?.reduce(
                        (acc, ex) => acc + (ex.sets || 4),
                        0
                      ) || 16}
                    </span>
                  </div>
                </div>

                {/* Scrollable Exercises List */}
                <div className="space-y-2">
                  <span className="text-xs font-semibold text-[#869194] block px-0.5">
                    План упражнений ({previewWorkoutData.day.exercises?.length || 0}):
                  </span>

                  {previewWorkoutData.day.exercises?.map((ex, idx) => {
                    const catalogItem = findExerciseInUnifiedCatalog(
                      ex.exerciseId,
                      ex.name,
                      customExercisesForPreview,
                      ex.targetMuscle
                    );
                    const muscleKey = (normalizeMuscleKeyPure(
                      ex.targetMuscle || catalogItem?.primaryMuscle
                    ) || 'quads_rectus') as MuscleGroup;
                    const muscleNameRu = MUSCLE_DEFINITIONS[muscleKey]?.nameRu || 'Мышцы';
                    const isBlockedEx = blockedIndexSet.has(idx);

                    return (
                      <div
                        key={idx}
                        className={`rounded-2xl p-3 flex items-center justify-between gap-3 border ${
                          isBlockedEx
                            ? 'bg-[#161F23] border-[#5C2626]'
                            : 'bg-[#161F23] border-[#1E282B]'
                        }`}
                      >
                        <div className="flex items-center gap-3 min-w-0">
                          <span
                            className={`w-6 h-6 rounded-lg text-xs font-bold tabular-nums flex items-center justify-center shrink-0 ${
                              isBlockedEx
                                ? 'bg-[#11181B] text-[#F87171]'
                                : 'bg-[#11181B] text-[#58C995]'
                            }`}
                          >
                            {idx + 1}
                          </span>
                          <div className="min-w-0">
                            <h4 className="text-xs font-bold text-[#E8E9E7] truncate">{ex.name}</h4>
                            <span className="text-[11px] text-[#869194] flex items-center gap-1 mt-0.5">
                              {isBlockedEx ? (
                                <>
                                  <ShieldAlert className="w-2.5 h-2.5 text-[#F87171]" />
                                  <span className="text-[#FCA5A5]">Заблокировано Safety Guard</span>
                                </>
                              ) : (
                                <>
                                  <Dumbbell className="w-2.5 h-2.5" />
                                  {muscleNameRu}
                                </>
                              )}
                            </span>
                          </div>
                        </div>

                        <div className="text-right shrink-0">
                          <span className="text-xs font-bold text-[#58C995] tabular-nums block">
                            {ex.sets} × {ex.reps}
                          </span>
                          <span className="text-[11px] text-[#869194]">
                            {isBodyweightOnlyExercise(ex, customExercisesForPreview)
                              ? 'Собственный вес'
                              : ex.targetWeight > 0
                              ? `${ex.isBodyweight ? '+' : ''}${ex.targetWeight} кг`
                              : 'Подберите вес'}
                          </span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            )}
          </Modal>
        );
      })()}

      {/* ======================================================================= */}
      {/* 2. PROGRAM LIFECYCLE & MANAGEMENT MODALS                                */}
      {/* ======================================================================= */}
      {/* 2.1 Program Management Menu Modal */}
      <Modal
        isOpen={showManageModal}
        onClose={() => setShowManageModal(false)}
        title="Управление программой"
        surfaceVariant="graphite"
      >
        {selectedProgram && (
          <div className="space-y-4">
            {/* Program Summary Header */}
            <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-4">
              <div className="flex items-center justify-between gap-2">
                <div className="min-w-0">
                  <h3 className="text-base font-extrabold text-[#E8E9E7] truncate">
                    {selectedProgram.name}
                  </h3>
                  <p className="text-xs text-[#869194] mt-0.5 truncate">
                    {selectedProgram.goal} · {selectedProgram.daysPerWeek} дн./нед.
                  </p>
                </div>
                <div className="shrink-0 flex flex-col items-end gap-1">
                  {renderStatusBadge(selectedProgram.status)}
                  {selectedProgram.iterationCount && selectedProgram.iterationCount > 1 && (
                    <span className="text-[11px] text-[#58C995] font-semibold">
                      Цикл {selectedProgram.iterationCount}
                    </span>
                  )}
                </div>
              </div>
            </div>

            {/* 7 Management Menu Actions */}
            <div className="space-y-2">
              {/* 1. Complete Program */}
              <button
                type="button"
                onClick={() => {
                  setShowManageModal(false);
                  setShowCompleteModal(true);
                }}
                className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0">
                    <Trophy className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs font-bold text-[#E8E9E7] block">Завершить программу</span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      Зафиксировать результаты, тоннаж и перейти к новому этапу
                    </span>
                  </div>
                </div>
                <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
              </button>

              {/* 2. Pause / Resume */}
              {selectedProgram.status === 'paused' ? (
                <button
                  type="button"
                  onClick={() => {
                    StorageService.resumeProgram(selectedProgram.id);
                    setShowManageModal(false);
                  }}
                  className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0">
                      <Play className="w-4 h-4 fill-[#58C995]" />
                    </div>
                    <div className="min-w-0">
                      <span className="text-xs font-bold text-[#58C995] block">Возобновить программу</span>
                      <span className="text-[11px] text-[#869194] block truncate">
                        Вернуть программу в активный статус и продолжить график
                      </span>
                    </div>
                  </div>
                  <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => {
                    StorageService.pauseProgram(selectedProgram.id);
                    setShowManageModal(false);
                  }}
                  className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#E5A83B]/50 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#E5A83B] flex items-center justify-center shrink-0">
                      <Pause className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <span className="text-xs font-bold text-[#E8E9E7] block">Приостановить</span>
                      <span className="text-[11px] text-[#869194] block truncate">
                        Временная пауза без сброса накопленного прогресса
                      </span>
                    </div>
                  </div>
                  <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
                </button>
              )}

              {/* 3. Change Goal */}
              <button
                type="button"
                onClick={() => {
                  setShowManageModal(false);
                  setNewGoalInput(selectedProgram.goal || '');
                  setShowChangeGoalModal(true);
                }}
                className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0">
                    <Target className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs font-bold text-[#E8E9E7] block">Изменить цель</span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      Текущая: {selectedProgram.goal}
                    </span>
                  </div>
                </div>
                <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
              </button>

              {/* 4. Replace Program */}
              <button
                type="button"
                onClick={() => {
                  setShowManageModal(false);
                  setShowReplaceModal(true);
                }}
                className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0">
                    <ArrowRightLeft className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs font-bold text-[#E8E9E7] block">Заменить программу</span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      Выбрать другой комплекс, сохранив историю текущего
                    </span>
                  </div>
                </div>
                <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
              </button>

              {/* 5. Repeat Program */}
              <button
                type="button"
                onClick={() => {
                  StorageService.repeatProgram(selectedProgram.id);
                  setShowManageModal(false);
                }}
                className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0">
                    <RotateCcw className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs font-bold text-[#E8E9E7] block">Повторить программу</span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      Начать новый тренировочный цикл (Цикл {(selectedProgram.iterationCount || 1) + 1})
                    </span>
                  </div>
                </div>
                <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
              </button>

              {/* 6. Archive / Unarchive */}
              {selectedProgram.status === 'archived' ? (
                <button
                  type="button"
                  onClick={() => {
                    StorageService.resumeProgram(selectedProgram.id);
                    setShowManageModal(false);
                  }}
                  className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#58C995]/40 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#869194] flex items-center justify-center shrink-0">
                      <RotateCcw className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <span className="text-xs font-bold text-[#E8E9E7] block">Восстановить из архива</span>
                      <span className="text-[11px] text-[#869194] block truncate">
                        Вернуть программу в активные
                      </span>
                    </div>
                  </div>
                  <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => {
                    StorageService.archiveProgram(selectedProgram.id);
                    setShowManageModal(false);
                  }}
                  className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#1E282B] hover:border-[#869194]/50 rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#869194] flex items-center justify-center shrink-0">
                      <Archive className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <span className="text-xs font-bold text-[#E8E9E7] block">В архив</span>
                      <span className="text-[11px] text-[#869194] block truncate">
                        Переместить в архив (вся история и тренировки сохранятся)
                      </span>
                    </div>
                  </div>
                  <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
                </button>
              )}

              {/* 7. Delete Program */}
              <button
                type="button"
                onClick={() => {
                  setShowManageModal(false);
                  setDeleteProgramConfirm({
                    id: selectedProgram.id,
                    name: selectedProgram.name,
                  });
                }}
                className="w-full p-3.5 bg-[#161F23] hover:bg-[#1C272C] border border-[#2D1B1E] hover:border-[#E05353] rounded-2xl flex items-center justify-between text-left cursor-pointer transition-colors"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#2D1B1E] text-[#E05353] flex items-center justify-center shrink-0">
                    <Trash2 className="w-4 h-4" />
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs font-bold text-[#E05353] block">Удалить программу</span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      Удалить шаблон программы (история тренировок останется)
                    </span>
                  </div>
                </div>
                <ChevronRight className="w-4 h-4 text-[#869194] shrink-0" />
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* 2.2 Program Completion Modal */}
      <Modal
        isOpen={showCompleteModal}
        onClose={() => setShowCompleteModal(false)}
        title="Завершение программы"
        surfaceVariant="graphite"
      >
        {selectedProgram && (
          <div className="space-y-4">
            {/* Trophy Header */}
            <div className="text-center py-1 space-y-1">
              <div className="w-12 h-12 rounded-2xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center mx-auto">
                <Trophy className="w-6 h-6" />
              </div>
              <h3 className="text-base font-extrabold text-[#E8E9E7] pt-2">
                Завершение «{selectedProgram.name}»
              </h3>
              <p className="text-xs text-[#869194]">
                Все тренировки сохранены в истории. Зафиксируйте достижения цикла.
              </p>
            </div>

            {/* Stats Summary Grid */}
            <div className="grid grid-cols-2 gap-2.5">
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 text-center">
                <span className="text-[11px] text-[#869194] block">Пройдено тренировок</span>
                <span className="text-lg font-extrabold text-[#58C995] tabular-nums mt-0.5 block">
                  {selectedProgramStats?.totalWorkoutsCompleted || 0}
                </span>
              </div>
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 text-center">
                <span className="text-[11px] text-[#869194] block">Общий тоннаж</span>
                <span className="text-lg font-extrabold text-[#58C995] tabular-nums mt-0.5 block">
                  {(selectedProgramStats?.totalVolumeKg || 0) >= 1000
                    ? `${((selectedProgramStats?.totalVolumeKg || 0) / 1000).toFixed(1)} т`
                    : `${selectedProgramStats?.totalVolumeKg || 0} кг`}
                </span>
              </div>
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 text-center">
                <span className="text-[11px] text-[#869194] block">Времени в зале</span>
                <span className="text-lg font-extrabold text-[#E8E9E7] tabular-nums mt-0.5 block">
                  {Math.floor((selectedProgramStats?.totalDurationMinutes || 0) / 60)} ч{' '}
                  {(selectedProgramStats?.totalDurationMinutes || 0) % 60} м
                </span>
              </div>
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 text-center">
                <span className="text-[11px] text-[#869194] block">Личных рекордов</span>
                <span className="text-lg font-extrabold text-[#58C995] tabular-nums mt-0.5 block">
                  {selectedProgramStats?.personalRecordsCount || 0}
                </span>
              </div>
            </div>

            {/* Note Input */}
            <div>
              <label className="text-xs font-semibold text-[#869194] block mb-1.5">
                Заметка о результатах (опционально)
              </label>
              <textarea
                value={completionNote}
                onChange={(e) => setCompletionNote(e.target.value)}
                placeholder="Как прошел цикл? Самочувствие, прирост силовых, выводы..."
                className="w-full bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995] resize-none h-20"
              />
            </div>

            {/* Action Options */}
            <div className="space-y-2 pt-1">
              <button
                type="button"
                onClick={() => {
                  StorageService.completeProgram(selectedProgram.id, completionNote);
                  setShowCompleteModal(false);
                  setCompletionNote('');
                  setShowReplaceModal(true);
                }}
                className="w-full min-h-[44px] py-3 bg-[#58C995] text-[#080D0E] font-bold text-xs rounded-2xl hover:bg-[#68D7A4] transition-colors cursor-pointer flex items-center justify-center gap-2"
              >
                <ArrowRightLeft className="w-4 h-4" />
                <span>Завершить и выбрать новый комплекс</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  StorageService.completeProgram(selectedProgram.id, completionNote);
                  StorageService.repeatProgram(selectedProgram.id);
                  setShowCompleteModal(false);
                  setCompletionNote('');
                }}
                className="w-full min-h-[44px] py-3 bg-[#161F23] border border-[#243136] text-[#58C995] font-bold text-xs rounded-2xl hover:bg-[#1C272C] transition-colors cursor-pointer flex items-center justify-center gap-2"
              >
                <RotateCcw className="w-4 h-4" />
                <span>Завершить и повторить этот цикл (Итерация {(selectedProgram.iterationCount || 1) + 1})</span>
              </button>

              <button
                type="button"
                onClick={() => {
                  StorageService.completeProgram(selectedProgram.id, completionNote);
                  setShowCompleteModal(false);
                  setCompletionNote('');
                }}
                className="w-full py-2.5 text-xs font-semibold text-[#869194] hover:text-[#E8E9E7] rounded-xl hover:bg-[#161F23] transition-colors cursor-pointer text-center block"
              >
                Просто переместить в завершённые
              </button>
            </div>
          </div>
        )}
      </Modal>

      {/* 2.3 Change Program Goal Modal */}
      <Modal
        isOpen={showChangeGoalModal}
        onClose={() => setShowChangeGoalModal(false)}
        title="Изменить цель программы"
        surfaceVariant="graphite"
      >
        <div className="space-y-4">
          <p className="text-xs text-[#869194]">
            Выберите новую цель для программы. Это поможет отслеживать прогресс и адаптировать тренировки.
          </p>

          <div className="space-y-2">
            {[
              'Развитие мышц (Гипертрофия)',
              'Увеличение силы',
              'Рельеф и сжигание жира',
              'Выносливость и функциональность',
              'Общая физическая подготовка (ОФП)',
              'Здоровье, осанка и тонус',
            ].map((goalOption) => (
              <button
                key={goalOption}
                type="button"
                onClick={() => setNewGoalInput(goalOption)}
                className={`w-full p-3 rounded-2xl border text-xs font-bold text-left flex items-center justify-between cursor-pointer transition-colors ${
                  newGoalInput === goalOption
                    ? 'bg-[#161F23] border-[#58C995] text-[#58C995]'
                    : 'bg-[#161F23] border-[#1E282B] text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                <span>{goalOption}</span>
                {newGoalInput === goalOption && <Check className="w-4 h-4 text-[#58C995]" />}
              </button>
            ))}
          </div>

          <div>
            <label className="text-xs font-semibold text-[#869194] block mb-1.5">
              Или укажите свою цель
            </label>
            <input
              type="text"
              value={newGoalInput}
              onChange={(e) => setNewGoalInput(e.target.value)}
              placeholder="Например: Подготовка к соревнованиям, жим лежа..."
              className="w-full bg-[#161F23] border border-[#1E282B] rounded-2xl px-3.5 py-2.5 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995]"
            />
          </div>

          <div className="flex gap-2 pt-2">
            <button
              type="button"
              onClick={() => setShowChangeGoalModal(false)}
              className="flex-1 py-2.5 bg-[#161F23] border border-[#243136] text-xs font-semibold text-[#869194] hover:text-[#E8E9E7] rounded-xl cursor-pointer"
            >
              Отмена
            </button>
            <button
              type="button"
              disabled={!newGoalInput.trim()}
              onClick={() => {
                if (selectedProgram && newGoalInput.trim()) {
                  StorageService.updateProgramGoal(selectedProgram.id, newGoalInput.trim());
                  setShowChangeGoalModal(false);
                }
              }}
              className="flex-1 py-2.5 bg-[#58C995] text-[#080D0E] text-xs font-bold rounded-xl hover:bg-[#68D7A4] disabled:opacity-40 cursor-pointer"
            >
              Сохранить цель
            </button>
          </div>
        </div>
      </Modal>

      {/* 2.4 Replace Program Modal */}
      <Modal
        isOpen={showReplaceModal}
        onClose={() => {
          setShowReplaceModal(false);
          setReplacementTargetId('');
        }}
        title="Замена программы"
        surfaceVariant="graphite"
      >
        <div className="space-y-4">
          {/* Safe retention info */}
          <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-3.5 flex items-start gap-3">
            <div className="w-7 h-7 rounded-xl bg-[#11181B] border border-[#1E282B] text-[#58C995] flex items-center justify-center shrink-0 mt-0.5">
              <CheckCircle2 className="w-4 h-4" />
            </div>
            <div className="text-xs">
              <span className="font-bold text-[#E8E9E7] block">Полная сохранность истории</span>
              <span className="text-[#869194] mt-0.5 block">
                Текущая программа перейдёт в архив. Вся история ваших тренировок, тоннаж и рекорды останутся в приложении.
              </span>
            </div>
          </div>

          {/* Choose other program */}
          <div className="space-y-2">
            <span className="text-xs font-semibold text-[#869194] block">
              Выберите программу для активации:
            </span>

            {programs.filter((p) => p.id !== selectedProgram?.id).length === 0 ? (
              <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-4 text-center space-y-2">
                <p className="text-xs text-[#869194]">
                  У вас пока нет других программ в списке. Вы можете создать новую или воспользоваться AI-генератором.
                </p>
              </div>
            ) : (
              <div className="space-y-2 max-h-48 overflow-y-auto">
                {programs
                  .filter((p) => p.id !== selectedProgram?.id)
                  .map((p) => (
                    <button
                      key={p.id}
                      type="button"
                      onClick={() => setReplacementTargetId(p.id)}
                      className={`w-full p-3 rounded-2xl border text-left flex items-center justify-between cursor-pointer transition-colors ${
                        replacementTargetId === p.id
                          ? 'bg-[#161F23] border-[#58C995] text-[#58C995]'
                          : 'bg-[#161F23] border-[#1E282B] text-[#E8E9E7] hover:border-[#2C3A3F]'
                      }`}
                    >
                      <div className="min-w-0 pr-2">
                        <div className="flex items-center gap-2 mb-0.5">
                          <span className="text-xs font-bold text-[#E8E9E7] truncate">{p.name}</span>
                          {renderStatusBadge(p.status)}
                        </div>
                        <span className="text-[11px] text-[#869194]">
                          {p.goal} · {p.daysPerWeek} дн./нед.
                        </span>
                      </div>
                      {replacementTargetId === p.id && (
                        <Check className="w-4 h-4 text-[#58C995] shrink-0" />
                      )}
                    </button>
                  ))}
              </div>
            )}
          </div>

          {/* Or create new / AI */}
          <div className="grid grid-cols-2 gap-2 pt-2 border-t border-[#1E282B]">
            <button
              type="button"
              onClick={() => {
                setShowReplaceModal(false);
                onCreateProgram();
              }}
              className="py-2.5 px-3 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs font-bold text-[#E8E9E7] rounded-xl cursor-pointer flex items-center justify-center gap-1.5 transition-colors"
            >
              <Plus className="w-3.5 h-3.5 text-[#58C995]" />
              <span>Создать новую</span>
            </button>

            <button
              type="button"
              onClick={() => {
                setShowReplaceModal(false);
                onGenerateProgram();
              }}
              className="py-2.5 px-3 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-xs font-bold text-[#58C995] rounded-xl cursor-pointer flex items-center justify-center gap-1.5 transition-colors"
            >
              <Sparkles className="w-3.5 h-3.5 text-[#58C995]" />
              <span>AI Генератор</span>
            </button>
          </div>

          {/* Confirmation button */}
          {replacementTargetId && selectedProgram && (
            <div className="pt-2">
              <button
                type="button"
                onClick={() => {
                  StorageService.replaceProgram(selectedProgram.id, replacementTargetId, true);
                  setSelectedProgramId(replacementTargetId);
                  setShowReplaceModal(false);
                  setReplacementTargetId('');
                }}
                className="w-full min-h-[44px] py-3 bg-[#58C995] text-[#080D0E] font-bold text-xs rounded-2xl hover:bg-[#68D7A4] transition-colors cursor-pointer"
              >
                Подтвердить замену и активировать
              </button>
            </div>
          )}
        </div>
      </Modal>

      {/* ======================================================================= */}
      {/* 3. CONFIRMATION MODALS (Unified system)                                */}
      {/* ======================================================================= */}
      {/* Delete Program Confirmation */}
      <ConfirmModal
        isOpen={Boolean(deleteProgramConfirm)}
        onClose={() => setDeleteProgramConfirm(null)}
        onConfirm={() => {
          if (deleteProgramConfirm) {
            onDeleteProgram(deleteProgramConfirm.id);
            setDeleteProgramConfirm(null);
          }
        }}
        title="Удалить программу?"
        description={`Вы уверены, что хотите удалить программу «${deleteProgramConfirm?.name}»? Это действие нельзя отменить.`}
        confirmText="Удалить"
        cancelText="Отмена"
        variant="danger"
      />

      {/* Delete Session Confirmation */}
      <ConfirmModal
        isOpen={Boolean(deleteSessionConfirm)}
        onClose={() => setDeleteSessionConfirm(null)}
        onConfirm={() => {
          if (deleteSessionConfirm) {
            onDeleteSession(deleteSessionConfirm);
            setDeleteSessionConfirm(null);
          }
        }}
        title="Удалить запись?"
        description="Вы уверены, что хотите удалить эту тренировку из истории? Статистика будет обновлена."
        confirmText="Удалить"
        cancelText="Отмена"
        variant="danger"
      />

      {/* Discard Draft Confirmation */}
      <ConfirmModal
        isOpen={showDiscardDraftConfirm}
        onClose={() => setShowDiscardDraftConfirm(false)}
        onConfirm={() => {
          if (onDiscardDraft) {
            onDiscardDraft();
            setShowDiscardDraftConfirm(false);
          }
        }}
        title="Сбросить черновик?"
        description="Несохранённый прогресс активной тренировки будет удалён. Вы уверены?"
        confirmText="Сбросить"
        cancelText="Отмена"
        variant="warning"
      />
    </div>
  );
};
