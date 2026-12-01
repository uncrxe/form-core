import React, { useState, useMemo } from 'react';
import { UserProfile, MuscleLoadStats, MuscleGroup, WorkoutSession } from '../types/workout';
import { StorageService } from '../services/storage';
import { FormSelect } from './common/FormSelect';
import { ExerciseProgressModal } from './ExerciseProgressModal';
import { Modal } from './common/Modal';
import {
  User,
  Edit2,
  TrendingUp,
  Award,
  Zap,
  Clock,
  Settings,
  CheckCircle2,
  ChevronRight,
  Sliders,
  Dumbbell,
  Shield,
  Activity,
  X,
  AlertCircle,
  Target,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import {
  IOS_EASE,
  IOS_SPRING_PILL,
  subTabVariants,
} from '../utils/animations';
import { AnimatedNumber } from './common/MotionPrimitives';
import { useAppAnimations } from '../context/AnimationContext';
import { DS_BUTTON, DS_INPUT } from '../styles/designSystem';

interface ProfileTabProps {
  profile: UserProfile;
  onUpdateProfile: (updated: Partial<UserProfile>) => void;
  muscleStats: Record<MuscleGroup, MuscleLoadStats>;
  sessions: WorkoutSession[];
  onOpenEquipment: () => void;
  onOpenParameters: () => void;
  onOpenSettings: () => void;
}

const LIFT_NAMES = {
  bench: 'Жим штанги лежа',
  squat: 'Приседания со штангой',
  deadlift: 'Становая тяга',
  pullups: 'Подтягивания',
};

// Те же поверхности, что в OverviewTab (графитовая карточка + внутренний блок)
const CARD = 'w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-4 sm:p-5 shadow-[0_4px_20px_rgba(0,0,0,0.35)]';
const CARD_BTN = CARD + ' flex items-center justify-between text-left group hover:border-[#58C995]/40 active:scale-[0.99] transition-colors cursor-pointer';
const INNER = 'bg-[#161F23] border border-[#243136]';
const LABEL = 'block text-[11px] sm:text-xs font-medium text-[#869194] truncate';
const PILL = 'px-3 py-1 rounded-full bg-[#161F23] border border-[#243136] text-xs';

export const ProfileTab: React.FC<ProfileTabProps> = ({
  profile,
  onUpdateProfile,
  muscleStats,
  sessions,
  onOpenEquipment,
  onOpenParameters,
  onOpenSettings,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const [isEditingProfile, setIsEditingProfile] = useState(false);
  const [editName, setEditName] = useState(profile.name || '');
  const [editAge, setEditAge] = useState(profile.age > 0 ? String(profile.age) : '');
  const [editHeight, setEditHeight] = useState(profile.heightCm > 0 ? String(profile.heightCm) : '');
  const [editWeight, setEditWeight] = useState(profile.weightKg > 0 ? String(profile.weightKg) : '');
  const [editGoal, setEditGoal] = useState(profile.fitnessGoal || '');
  const [editLevel, setEditLevel] = useState(profile.experienceLevel || 'Средний');

  // Selected lift for weight progression
  const [selectedLift, setSelectedLift] = useState<'bench' | 'squat' | 'deadlift' | 'pullups'>('bench');
  const [showDetailedProgress, setShowDetailedProgress] = useState(false);

  const userParams = StorageService.getUserParameters();
  const equipmentList = StorageService.getEquipmentList();
  const activeEquipmentCount = equipmentList.filter((e) => e.selected || e.owned).length;

  const handleSaveProfile = (e: React.FormEvent) => {
    e.preventDefault();
    const updated = {
      name: editName.trim(),
      age: Number(editAge) || 0,
      heightCm: Number(editHeight) || 0,
      weightKg: Number(editWeight) || 0,
      fitnessGoal: editGoal.trim() || 'Развитие мышц',
      experienceLevel: editLevel || 'Средний',
    };
    onUpdateProfile(updated);

    // Synchronize to user fitness parameters
    const currentParams = StorageService.getUserParameters();
    StorageService.saveUserParameters({
      ...currentParams,
      goal: (updated.fitnessGoal as any) || currentParams.goal,
      level: (updated.experienceLevel as any) || currentParams.level,
    });

    setIsEditingProfile(false);
  };

  // Real lifetime stats computed strictly from actual sessions
  const completedSessions = useMemo(
    () => sessions.filter((s) => s.status === 'completed'),
    [sessions]
  );
  const totalCompletedCount = completedSessions.length;
  const totalTonnageKg = useMemo(
    () => completedSessions.reduce((acc, s) => acc + StorageService.getSessionVolumeKg(s, profile.weightKg), 0),
    [completedSessions, profile.weightKg]
  );
  const totalTons = totalTonnageKg > 0 ? (totalTonnageKg / 1000).toFixed(1) : '0';

  const totalMinutes = completedSessions.reduce((acc, s) => acc + (s.durationMinutes || 0), 0);
  const avgDurationMinutes = totalCompletedCount > 0 ? Math.round(totalMinutes / totalCompletedCount) : 0;

  const yearStats = StorageService.getYearStats();
  const realStreak = yearStats.streakDays || 0;
  const complianceRate =
    yearStats.total > 0 ? Math.round((yearStats.completed / yearStats.total) * 100) : 0;

  // Real Progression Data for selected lift
  const currentLiftName = LIFT_NAMES[selectedLift];
  const realLiftHistory = useMemo(() => {
    return StorageService.getExerciseHistory(currentLiftName);
  }, [currentLiftName, sessions]);

  const realPersonalRecord = useMemo(() => {
    return StorageService.getPersonalRecord(currentLiftName);
  }, [currentLiftName, sessions]);

  const hasLiftData = realLiftHistory.length > 0 || Boolean(realPersonalRecord);

  return (
    <div className="w-full flex flex-col pb-4 space-y-4">
      {/* Profile Header */}
      <div className="pt-2 px-1 flex items-center justify-between">
        <h1 className="text-2xl font-bold tracking-tight text-[#E8E9E7]">
          Профиль
        </h1>

        <motion.button
          whileTap={{ scale: 0.95 }}
          onClick={() => {
            setEditName(profile.name || '');
            setEditAge(profile.age > 0 ? String(profile.age) : '');
            setEditHeight(profile.heightCm > 0 ? String(profile.heightCm) : '');
            setEditWeight(profile.weightKg > 0 ? String(profile.weightKg) : '');
            setEditGoal(profile.fitnessGoal || '');
            setEditLevel(profile.experienceLevel || 'Средний');
            setIsEditingProfile(true);
          }}
          className="h-9 px-3 bg-[#161F23] border border-[#243136] rounded-xl text-xs font-semibold text-[#869194] hover:text-[#E8E9E7] flex items-center gap-1.5 transition-colors cursor-pointer"
        >
          <Edit2 className="w-3.5 h-3.5 text-[#58C995]" />
          <span>Изменить</span>
        </motion.button>
      </div>

      {/* Athlete Bio Card */}
      <div className={CARD + ' space-y-4'}>
        <div className="flex items-start gap-4">
          {/* Hallmark Left Inset Squircle with User Avatar */}
          <div className={'w-16 h-16 sm:w-20 sm:h-20 rounded-2xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0'}>
            <User className="w-8 h-8 text-[#58C995]" />
          </div>

          <div className="min-w-0 flex-1 space-y-1">
            <div className="flex items-center justify-between gap-2">
              <span className={PILL + ' font-bold text-[#58C995]'}>
                {profile.experienceLevel || 'Средний'}
              </span>
            </div>
            <h2 className="text-lg sm:text-xl font-extrabold text-[#E8E9E7] truncate tracking-tight">
              {profile.name || 'Атлет FORM Core'}
            </h2>
            <span className="text-xs sm:text-sm text-[#869194] flex items-center gap-1.5 min-w-0">
              <Target className="w-3.5 h-3.5 text-[#58C995] shrink-0" />
              <span className="truncate">{profile.fitnessGoal || 'Развитие силы и выносливости'}</span>
            </span>
          </div>
        </div>

        {/* 4 Stats Grid: Age, Height, Weight, Total Sessions */}
        <div className="grid grid-cols-4 gap-2 text-center py-3 bg-[#161F23] rounded-2xl border border-[#243136]">
          <div>
            <span className={LABEL}>Возраст</span>
            <span className="text-xs sm:text-sm font-bold text-[#F2F5F3] font-mono tabular-nums mt-0.5 block">
              {profile.age > 0 ? `${profile.age}` : '—'}
            </span>
          </div>
          <div>
            <span className={LABEL}>Рост</span>
            <span className="text-xs sm:text-sm font-bold text-[#F2F5F3] font-mono tabular-nums mt-0.5 block">
              {profile.heightCm > 0 ? `${profile.heightCm}` : '—'}
            </span>
          </div>
          <div>
            <span className={LABEL}>Вес</span>
            <span className="text-xs sm:text-sm font-bold text-[#F2F5F3] font-mono tabular-nums mt-0.5 block">
              {profile.weightKg > 0 ? `${profile.weightKg}` : '—'}
            </span>
          </div>
          <div>
            <span className={LABEL}>Сессий</span>
            <span className="text-xs sm:text-sm font-bold text-[#58C995] font-mono tabular-nums mt-0.5 block">
              <AnimatedNumber value={totalCompletedCount} />
            </span>
          </div>
        </div>
      </div>

      {/* PERSONAL FITNESS SETTINGS & EQUIPMENT ENTRANCES */}
      <div className="space-y-2.5">
        <span className="text-xs font-semibold text-[#869194] px-1">
          Персональные настройки и инвентарь
        </span>

        {/* 1. Мои параметры */}
        <motion.button
          whileTap={{ scale: 0.985 }}
          onClick={onOpenParameters}
          className={CARD_BTN}
        >
          <div className="space-y-1.5 min-w-0 pr-2">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0">
                <Sliders className="w-5 h-5 text-[#58C995]" />
              </div>
              <span className="text-sm sm:text-base font-bold text-[#E8E9E7] group-hover:text-[#58C995] transition-colors">
                Мои параметры
              </span>
            </div>

            <div className="flex items-center gap-1.5 flex-wrap text-xs pt-1">
              <span className={PILL + ' font-bold text-[#58C995]'}>
                {userParams.goal || 'Цель не выбрана'}
              </span>
              <span className={PILL + ' font-medium text-[#B6BFC1]'}>
                {userParams.level || 'Уровень не указан'}
              </span>
              <span className={PILL + ' font-medium text-[#B6BFC1]'}>
                {userParams.daysPerWeek > 0 ? `${userParams.daysPerWeek} дня/нед` : 'Дни не выбраны'}
              </span>
            </div>
          </div>

          <ChevronRight className="w-5 h-5 text-[#869194] group-hover:text-[#58C995] transition-colors shrink-0" />
        </motion.button>

        {/* 2. Мой инвентарь */}
        <motion.button
          whileTap={{ scale: 0.985 }}
          onClick={onOpenEquipment}
          className={CARD_BTN}
        >
          <div className="space-y-1.5 min-w-0 pr-2">
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0">
                <Dumbbell className="w-5 h-5 text-[#58C995]" />
              </div>
              <span className="text-sm sm:text-base font-bold text-[#E8E9E7] group-hover:text-[#58C995] transition-colors">
                Мой инвентарь
              </span>
            </div>

            <p className="text-xs sm:text-sm text-[#B6BFC1]">
              {activeEquipmentCount > 0 ? (
                <>Выбрано: <span className="font-bold text-[#58C995]">{activeEquipmentCount} предметов</span></>
              ) : (
                <span className="text-[#869194]">Инвентарь не выбран (0 предметов)</span>
              )}
            </p>
          </div>

          <ChevronRight className="w-5 h-5 text-[#869194] group-hover:text-[#58C995] transition-colors shrink-0" />
        </motion.button>
      </div>

      {/* WORKING WEIGHT PROGRESSION (1RM / ИСТОРИЯ ВЕСОВ) */}
      <div className={`${CARD} space-y-3`}>
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <TrendingUp className="w-4 h-4 text-[#58C995]" />
            <span className="text-sm font-bold text-[#E8E9E7]">
              Динамика рабочих весов
            </span>
          </div>
          {realPersonalRecord &&
          typeof realPersonalRecord.maxWeight === 'number' &&
          realPersonalRecord.maxWeight > 0 ? (
            <span className="text-xs font-mono font-bold text-[#58C995] tabular-nums">
              {selectedLift === 'pullups' ? `+${realPersonalRecord.maxWeight}` : realPersonalRecord.maxWeight} кг (макс)
            </span>
          ) : realPersonalRecord && realPersonalRecord.maxReps > 0 ? (
            <span className="text-xs font-mono font-bold text-[#58C995] tabular-nums">
              {realPersonalRecord.maxReps} повт (макс)
            </span>
          ) : (
            <span className="text-xs text-[#5F6B6E]">Пока нет рекорда</span>
          )}
        </div>

        {/* Lift Selector Tabs */}
        <div className="grid grid-cols-4 gap-1 p-1 bg-[#161F23] rounded-xl border border-[#243136]">
          {(['bench', 'squat', 'deadlift', 'pullups'] as const).map((key) => {
            const isSelected = selectedLift === key;
            return (
              <motion.button
                key={key}
                type="button"
                whileTap={{ scale: 0.96 }}
                onClick={() => setSelectedLift(key)}
                className={`relative py-1.5 text-[11px] font-bold rounded-lg transition-colors cursor-pointer ${
                  isSelected
                    ? 'text-[#58C995]'
                    : 'text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                {isSelected && (
                  <motion.span
                    layoutId="profile-lift-pill"
                    transition={IOS_SPRING_PILL}
                    className="absolute inset-0 rounded-lg bg-[#1C272C] border border-[#243136]"
                  />
                )}
                <span className="relative z-10">
                  {key === 'bench' ? 'Жим' : key === 'squat' ? 'Присед' : key === 'deadlift' ? 'Тяга' : 'Турник'}
                </span>
              </motion.button>
            );
          })}
        </div>

        {/* Progression Visualizer or Clean Empty State */}
        <AnimatePresence mode="wait" initial={false}>
          <motion.div
            key={selectedLift}
            variants={subTabVariants}
            initial="initial"
            animate="animate"
            exit="exit"
          >
            {hasLiftData ? (
              <motion.div
                whileTap={{ scale: 0.985 }}
                onClick={() => setShowDetailedProgress(true)}
                className="bg-[#161F23] rounded-xl p-3 border border-[#243136] hover:border-[#58C995]/50 transition-colors cursor-pointer group shadow-xs"
                title="Нажмите, чтобы открыть подробный интерактивный график"
              >
                <div className="flex items-center justify-between mb-2">
                  <span className="text-xs text-[#869194] group-hover:text-[#58C995] font-medium transition-colors">
                    {currentLiftName} — прогресс:
                  </span>
                  <span className="text-[11px] text-[#58C995] flex items-center gap-1 font-semibold">
                    <TrendingUp className="w-3 h-3 text-[#58C995]" />
                    <span>Подробный график</span>
                  </span>
                </div>
                <div className="flex items-end justify-between h-24 pt-4 px-2 gap-3">
                  {realLiftHistory.map((pt, idx) => {
                    const useRepsBars =
                      selectedLift === 'pullups' && realLiftHistory.every((h) => h.maxWeight <= 0);
                    const val = useRepsBars ? pt.maxReps : pt.maxWeight;
                    const maxVal = Math.max(
                      ...realLiftHistory.map((h) => (useRepsBars ? h.maxReps : h.maxWeight)),
                      1
                    );
                    const heightPercent = Math.max(15, Math.round((val / maxVal) * 100));

                    return (
                      <div key={idx} className="flex-1 flex flex-col items-center gap-1 h-full justify-end">
                        <span className="text-[10px] font-mono font-bold text-[#E8E9E7] tabular-nums">
                          {val}
                        </span>
                        <div className="w-full bg-[#162124] rounded-t-md h-full max-h-16 flex items-end overflow-hidden">
                          <motion.div
                            className="w-full bg-[#58C995] rounded-t-md"
                            style={{ height: `${heightPercent}%`, transformOrigin: 'bottom center' }}
                            initial={isMotionReduced ? false : { scaleY: 0 }}
                            animate={{ scaleY: 1 }}
                            transition={
                              isMotionReduced
                                ? { duration: 0 }
                                : {
                                    duration: 0.28,
                                    delay: Math.min(idx * 0.03, 0.16),
                                    ease: IOS_EASE,
                                  }
                            }
                          />
                        </div>
                        <span className="text-[10px] text-[#5F6B6E] font-mono">{pt.date}</span>
                      </div>
                    );
                  })}
                </div>
              </motion.div>
            ) : (
              <div className="bg-[#161F23] rounded-xl p-4 border border-[#243136] text-center space-y-1.5">
                <AlertCircle className="w-5 h-5 text-[#5F6B6E] mx-auto opacity-70" />
                <p className="text-xs font-semibold text-[#E8E9E7]">
                  Пока нет данных для «{currentLiftName}»
                </p>
                <p className="text-[11px] text-[#5F6B6E] max-w-xs mx-auto">
                  Проведите тренировку с записью рабочих весов в этом упражнении, чтобы увидеть динамику и личные рекорды.
                </p>
              </div>
            )}
          </motion.div>
        </AnimatePresence>
      </div>

      {/* OVERALL ACTIVITY & REAL LIFETIME STATS */}
      <div className={`${CARD} space-y-3`}>
        <span className="text-[11px] font-bold text-[#869194] uppercase tracking-wider block">
          Общая статистика активности
        </span>

        <div className="grid grid-cols-2 gap-2.5">
          <div className="bg-[#161F23] p-3 rounded-xl border border-[#243136]">
            <div className="flex items-center gap-2 text-xs text-[#869194] mb-1">
              <Award className="w-3.5 h-3.5 text-[#58C995]" />
              <span>Общий тоннаж</span>
            </div>
            <span className="text-lg font-mono font-bold text-[#E8E9E7] tabular-nums">
              {totalTons} тонн
            </span>
          </div>

          <div className="bg-[#161F23] p-3 rounded-xl border border-[#243136]">
            <div className="flex items-center gap-2 text-xs text-[#869194] mb-1">
              <Zap className="w-3.5 h-3.5 text-[#58C995]" />
              <span>Регулярность</span>
            </div>
            <span className="text-lg font-mono font-bold text-[#E8E9E7] tabular-nums">
              <AnimatedNumber value={complianceRate} />%
            </span>
          </div>

          <div className="bg-[#161F23] p-3 rounded-xl border border-[#243136]">
            <div className="flex items-center gap-2 text-xs text-[#869194] mb-1">
              <Clock className="w-3.5 h-3.5 text-[#869194]" />
              <span>Ср. длительность</span>
            </div>
            <span className="text-lg font-mono font-bold text-[#E8E9E7] tabular-nums">
              {avgDurationMinutes > 0 ? `${avgDurationMinutes} мин` : '—'}
            </span>
          </div>

          <div className="bg-[#161F23] p-3 rounded-xl border border-[#243136]">
            <div className="flex items-center gap-2 text-xs text-[#869194] mb-1">
              <CheckCircle2 className="w-3.5 h-3.5 text-[#58C995]" />
              <span>Дней без пропуска</span>
            </div>
            <span className="text-lg font-mono font-bold text-[#58C995] tabular-nums">
              <AnimatedNumber value={realStreak} /> дней
            </span>
          </div>
        </div>
      </div>

      {/* APP SETTINGS ENTRANCE */}
      <div className={CARD}>
        <motion.button
          whileTap={{ scale: 0.985 }}
          onClick={onOpenSettings}
          className="w-full py-3.5 px-3.5 bg-[#161F23] border border-[#243136] hover:border-[#58C995]/50 rounded-xl flex items-center justify-between text-xs text-[#E8E9E7] font-semibold transition-colors cursor-pointer group"
        >
          <div className="flex items-center gap-3">
            <div className="w-8 h-8 rounded-xl bg-[#1C272C] border border-[#243136] flex items-center justify-center text-[#58C995] group-hover:scale-105 transition-transform">
              <Settings className="w-4 h-4" />
            </div>
            <div className="text-left">
              <span className="block text-sm font-bold text-[#E8E9E7] group-hover:text-[#58C995] transition-colors">
                Настройки приложения
              </span>
              <span className="block text-[11px] text-[#869194]">
                Внешний вид, таймер отдыха, вибрация, уведомления
              </span>
            </div>
          </div>
          <ChevronRight className="w-4 h-4 text-[#869194] group-hover:text-[#58C995] transition-colors" />
        </motion.button>
      </div>

      {/* Edit Profile Modal */}
      <Modal
        isOpen={isEditingProfile}
        onClose={() => setIsEditingProfile(false)}
        title="Редактирование профиля"
        subtitle="Атлет FORM Core"
        icon={<User className="w-5 h-5 text-[#58C995]" />}
        maxWidth="max-w-md"
        footer={
          <div className="grid grid-cols-2 gap-2.5 w-full">
            <button
              type="button"
              onClick={() => setIsEditingProfile(false)}
              className={DS_BUTTON.secondary + ' w-full'}
            >
              Отмена
            </button>
            <button
              type="button"
              onClick={handleSaveProfile}
              className={DS_BUTTON.primary + ' w-full'}
            >
              Сохранить
            </button>
          </div>
        }
      >
        <form onSubmit={handleSaveProfile} className="space-y-3.5">
          <div>
            <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
              Имя пользователя
            </label>
            <input
              type="text"
              value={editName}
              onChange={(e) => setEditName(e.target.value)}
              placeholder="Например, Иван"
              className={DS_INPUT.text + ' w-full'}
            />
          </div>

          <div className="grid grid-cols-3 gap-2">
            <div>
              <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
                Возраст
              </label>
              <input
                type="number"
                value={editAge}
                onChange={(e) => setEditAge(e.target.value)}
                placeholder="—"
                className={DS_INPUT.numeric + ' w-full'}
              />
            </div>
            <div>
              <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
                Рост (см)
              </label>
              <input
                type="number"
                value={editHeight}
                onChange={(e) => setEditHeight(e.target.value)}
                placeholder="—"
                className={DS_INPUT.numeric + ' w-full'}
              />
            </div>
            <div>
              <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
                Вес (кг)
              </label>
              <input
                type="number"
                step="0.5"
                value={editWeight}
                onChange={(e) => setEditWeight(e.target.value)}
                placeholder="—"
                className={DS_INPUT.numeric + ' w-full'}
              />
            </div>
          </div>

          {/* Level of preparation */}
          <div>
            <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
              Уровень подготовки
            </label>
            <div className="grid grid-cols-3 gap-1.5">
              {(['Начинающий', 'Средний', 'Продвинутый'] as const).map((lvl) => (
                <button
                  key={lvl}
                  type="button"
                  onClick={() => setEditLevel(lvl)}
                  className={`min-h-[40px] px-2 text-xs font-semibold rounded-xl transition-colors border cursor-pointer ${
                    editLevel === lvl
                      ? 'bg-[#142921] text-[#58C995] border-[#58C995]/50'
                      : 'bg-[#161F23] text-[#869194] border-[#243136] hover:text-[#E8E9E7]'
                  }`}
                >
                  {lvl}
                </button>
              ))}
            </div>
          </div>

          {/* Goal Selector */}
          <div>
            <label className="block text-[11px] font-bold text-[#869194] uppercase tracking-wider mb-1.5">
              Основная цель
            </label>
            <div className="flex flex-wrap gap-1.5 mb-2.5">
              {['Развитие мышц', 'Сила', 'Похудение / Рельеф', 'Выносливость', 'Общая форма'].map((g) => (
                <button
                  key={g}
                  type="button"
                  onClick={() => setEditGoal(g)}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-xl border transition-colors cursor-pointer ${
                    editGoal === g
                      ? 'bg-[#142921] text-[#58C995] border-[#58C995]/50'
                      : 'bg-[#161F23] text-[#869194] border-[#243136] hover:text-[#E8E9E7]'
                  }`}
                >
                  {g}
                </button>
              ))}
            </div>
            <input
              type="text"
              value={editGoal}
              onChange={(e) => setEditGoal(e.target.value)}
              placeholder="Или укажите свою цель..."
              className={DS_INPUT.text + ' w-full'}
            />
          </div>
        </form>
      </Modal>

      {/* Exercise Progress Modal */}
      <AnimatePresence>
        {showDetailedProgress && (
          <ExerciseProgressModal
            exercise={{ name: currentLiftName }}
            onClose={() => setShowDetailedProgress(false)}
          />
        )}
      </AnimatePresence>
    </div>
  );
};
