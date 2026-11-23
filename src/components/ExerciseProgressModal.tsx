import React, { useState, useEffect, useMemo } from 'react';
import { createPortal } from 'react-dom';
import { motion, AnimatePresence } from 'motion/react';
import { StorageService } from '../services/storage';
import { ExerciseProgressPoint, MuscleGroup, MUSCLE_DEFINITIONS } from '../types/workout';
import { FullExerciseItem } from '../data/exerciseTypes';
import {
  IOS_EASE,
  IOS_SPRING_PILL,
  IOS_SPRING_SNAPPY,
  modalBackdropVariants,
  modalDialogVariants,
} from '../utils/animations';
import { AnimatedNumber } from './common/MotionPrimitives';
import { parseIsoDateLocal } from '../training-core/dateUtils';
import { isBodyweightOnlyExercise } from '../training-core/catalog';
import {
  X,
  TrendingUp,
  Dumbbell,
  Repeat,
  Layers,
  Award,
  Calendar,
  ArrowUpRight,
  ArrowDownRight,
  Minus,
  Info,
  CheckCircle2,
} from 'lucide-react';

export type ProgressMetric = 'weight' | 'reps' | 'volume';

interface ExerciseProgressModalProps {
  exercise: FullExerciseItem | { id?: string; name: string; nameEn?: string; primaryMuscle?: MuscleGroup; type?: string };
  onClose: () => void;
}

export const ExerciseProgressModal: React.FC<ExerciseProgressModalProps> = ({
  exercise,
  onClose,
}) => {
  const exerciseName = exercise?.name || '';
  const isBodyweightOnly = useMemo(
    () =>
      isBodyweightOnlyExercise(
        {
          exerciseId: exercise?.id,
          name: exercise?.name,
          targetMuscle: exercise?.primaryMuscle,
          isBodyweight: (exercise as any)?.isBodyweight,
          requiredEquipment: (exercise as any)?.requiredEquipment,
        },
        StorageService.getCustomExercises()
      ),
    [exercise]
  );

  // Fetch real history points strictly from completed workouts in StorageService
  const [history, setHistory] = useState<ExerciseProgressPoint[]>(() =>
    StorageService.getExerciseDetailedHistory(exerciseName)
  );
  const [metric, setMetric] = useState<ProgressMetric>(() => {
    if (isBodyweightOnly) return 'reps';
    const initialHistory = StorageService.getExerciseDetailedHistory(exerciseName);
    if (initialHistory.length > 0 && initialHistory.every((h) => h.maxWeight <= 0)) {
      return 'reps';
    }
    return 'weight';
  });

  // Reactive subscription: auto-refresh if workouts are completed, edited, or deleted
  useEffect(() => {
    if (!exerciseName) return;
    const unsub = StorageService.subscribe(() => {
      const updated = StorageService.getExerciseDetailedHistory(exerciseName);
      setHistory(updated);
    });
    return () => unsub();
  }, [exerciseName]);

  const [selectedPointIndex, setSelectedPointIndex] = useState<number | null>(null);

  // Keep selectedPointIndex pointing to the latest point by default when data loads
  useEffect(() => {
    if (history.length > 0) {
      setSelectedPointIndex(history.length - 1);
    } else {
      setSelectedPointIndex(null);
    }
  }, [history.length]);

  // Handle ESC key to close modal
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [onClose]);

  // Extract metric values
  const getMetricValue = (p: ExerciseProgressPoint, m: ProgressMetric): number => {
    switch (m) {
      case 'weight':
        return p.maxWeight;
      case 'reps':
        return p.maxReps;
      case 'volume':
        return p.volume;
    }
  };

  const getMetricLabel = (m: ProgressMetric): string => {
    switch (m) {
      case 'weight':
        return 'Макс. рабочий вес';
      case 'reps':
        return 'Количество повторений';
      case 'volume':
        return 'Тренировочный объём';
    }
  };

  const getMetricUnit = (m: ProgressMetric): string => {
    switch (m) {
      case 'weight':
        return 'кг';
      case 'reps':
        return 'повт';
      case 'volume':
        return 'кг';
    }
  };

  // KPI Statistics: Best result, Last result, Delta vs previous
  const stats = useMemo(() => {
    if (history.length === 0) {
      return null;
    }

    const values = history.map((p) => getMetricValue(p, metric));
    const bestValue = Math.max(...values);
    const lastValue = values[values.length - 1];
    const prevValue = values.length >= 2 ? values[values.length - 2] : null;

    let delta: number | null = null;
    let deltaPercent: number | null = null;

    if (prevValue !== null) {
      delta = lastValue - prevValue;
      if (prevValue > 0) {
        deltaPercent = Math.round(((lastValue - prevValue) / prevValue) * 100);
      }
    }

    return {
      bestValue,
      lastValue,
      prevValue,
      delta,
      deltaPercent,
      totalSessions: history.length,
    };
  }, [history, metric]);

  // Selected point details (defaults to latest)
  const activePoint: ExerciseProgressPoint | null = useMemo(() => {
    if (history.length === 0) return null;
    if (selectedPointIndex !== null && history[selectedPointIndex]) {
      return history[selectedPointIndex];
    }
    return history[history.length - 1];
  }, [history, selectedPointIndex]);

  // Format full Russian date
  const formatFullDateRu = (isoDate: string): string => {
    if (!isoDate) return '';
    try {
      const d = parseIsoDateLocal(isoDate, 12);
      if (!d) return isoDate;
      return d.toLocaleDateString('ru-RU', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
      });
    } catch {
      return isoDate;
    }
  };

  // SVG Chart geometry calculations
  const chartData = useMemo(() => {
    if (history.length < 2) return null;

    const width = 520;
    const height = 210;
    const padding = { top: 25, right: 25, bottom: 35, left: 55 };

    const plotWidth = width - padding.left - padding.right;
    const plotHeight = height - padding.top - padding.bottom;

    const values = history.map((p) => getMetricValue(p, metric));
    const rawMin = Math.min(...values);
    const rawMax = Math.max(...values);

    // Add visual headroom to prevent points touching borders
    const margin = rawMax === rawMin ? (rawMax === 0 ? 10 : rawMax * 0.2) : (rawMax - rawMin) * 0.15;
    const minY = Math.max(0, Math.floor(rawMin - margin));
    const maxY = Math.ceil(rawMax + margin);
    const rangeY = maxY - minY || 1;

    // Coordinate mapping
    const points = history.map((p, idx) => {
      const val = getMetricValue(p, metric);
      const x = padding.left + (idx / (history.length - 1)) * plotWidth;
      const y = padding.top + plotHeight - ((val - minY) / rangeY) * plotHeight;
      return { x, y, val, point: p, idx };
    });

    // Generate smooth cubic bezier SVG path
    let linePath = `M ${points[0].x} ${points[0].y}`;
    for (let i = 0; i < points.length - 1; i++) {
      const curr = points[i];
      const next = points[i + 1];
      const cpX = (curr.x + next.x) / 2;
      linePath += ` C ${cpX} ${curr.y}, ${cpX} ${next.y}, ${next.x} ${next.y}`;
    }

    // Area closed path under the curve
    const lastP = points[points.length - 1];
    const firstP = points[0];
    const baselineY = padding.top + plotHeight;
    const areaPath = `${linePath} L ${lastP.x} ${baselineY} L ${firstP.x} ${baselineY} Z`;

    // Horizontal Y grid lines (3 steps)
    const gridTicks = [
      { val: minY, y: baselineY },
      { val: Math.round(minY + rangeY * 0.5), y: padding.top + plotHeight * 0.5 },
      { val: maxY, y: padding.top },
    ];

    // X axis ticks (limit labels if many points to avoid clutter on mobile)
    const xStep = history.length <= 6 ? 1 : Math.ceil(history.length / 5);
    const xTicks = points.filter((_, idx) => idx % xStep === 0 || idx === points.length - 1);

    return {
      width,
      height,
      points,
      linePath,
      areaPath,
      gridTicks,
      xTicks,
      baselineY,
    };
  }, [history, metric]);

  const primaryMuscleRu =
    exercise?.primaryMuscle && MUSCLE_DEFINITIONS[exercise.primaryMuscle]?.nameRu
      ? MUSCLE_DEFINITIONS[exercise.primaryMuscle].nameRu
      : null;

  if (typeof document === 'undefined') {
    return null;
  }

  return createPortal(
    <motion.div
      variants={modalBackdropVariants}
      initial="initial"
      animate="animate"
      exit="exit"
      className="fixed inset-0 z-[100] bg-black/85 backdrop-blur-md flex items-center justify-center p-3.5 sm:p-5 select-none font-sans"
      onClick={onClose}
    >
      <motion.div
        variants={modalDialogVariants}
        initial="initial"
        animate="animate"
        exit="exit"
        className="bg-[#11181B] border border-[#1E282B] rounded-3xl w-full max-w-xl shadow-[0_24px_80px_rgba(0,0,0,0.85)] overflow-hidden flex flex-col max-h-[88vh]"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header */}
        <div className="flex items-start justify-between p-4 sm:p-5 border-b border-[#1E282B] bg-[#11181B]">
          <div className="flex-1 min-w-0 pr-3">
            <div className="flex items-center gap-2 mb-1">
              <span className="flex items-center gap-1 text-[11px] font-semibold text-[#58C995] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg">
                <TrendingUp className="w-3 h-3 text-[#58C995]" />
                Прогресс
              </span>
              {primaryMuscleRu && (
                <span className="text-[11px] text-[#869194] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg">
                  {primaryMuscleRu}
                </span>
              )}
            </div>
            <h2 className="text-base sm:text-lg font-extrabold text-[#E8E9E7] truncate leading-tight">
              {exercise?.name || 'Упражнение'}
            </h2>
            {exercise?.nameEn && (
              <p className="text-xs text-[#869194] font-medium tracking-tight truncate">
                {exercise.nameEn}
              </p>
            )}
          </div>

          <motion.button
            type="button"
            whileTap={{ scale: 0.9 }}
            onClick={onClose}
            className="w-8 h-8 flex items-center justify-center text-[#869194] hover:text-[#E8E9E7] bg-[#161F23] border border-[#243136] rounded-full transition-colors cursor-pointer shrink-0"
            title="Закрыть"
          >
            <X className="w-4 h-4" />
          </motion.button>
        </div>

        <div className="p-4 sm:p-5 overflow-y-auto space-y-4">
          {/* Metric Selector Tabs */}
          <div className={`grid ${isBodyweightOnly ? 'grid-cols-2' : 'grid-cols-3'} gap-1.5 p-1 bg-[#161F23] border border-[#243136] rounded-2xl`}>
            {!isBodyweightOnly && (
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={() => setMetric('weight')}
                className={`relative flex items-center justify-center gap-1.5 py-2 px-2 rounded-xl text-xs font-semibold transition-colors cursor-pointer ${
                  metric === 'weight'
                    ? 'text-[#080D0E] font-bold'
                    : 'text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                {metric === 'weight' && (
                  <motion.span
                    layoutId="progress-metric-pill"
                    transition={IOS_SPRING_PILL}
                    className="absolute inset-0 rounded-xl bg-[#58C995]"
                  />
                )}
                <Dumbbell className="w-3.5 h-3.5 shrink-0 relative z-10" />
                <span className="truncate relative z-10">Макс. вес</span>
              </motion.button>
            )}

            <motion.button
              type="button"
              whileTap={{ scale: 0.97 }}
              onClick={() => setMetric('reps')}
              className={`relative flex items-center justify-center gap-1.5 py-2 px-2 rounded-xl text-xs font-semibold transition-colors cursor-pointer ${
                metric === 'reps'
                  ? 'text-[#080D0E] font-bold'
                  : 'text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              {metric === 'reps' && (
                <motion.span
                  layoutId="progress-metric-pill"
                  transition={IOS_SPRING_PILL}
                  className="absolute inset-0 rounded-xl bg-[#58C995]"
                />
              )}
              <Repeat className="w-3.5 h-3.5 shrink-0 relative z-10" />
              <span className="truncate relative z-10">Повторения</span>
            </motion.button>

            <motion.button
              type="button"
              whileTap={{ scale: 0.97 }}
              onClick={() => setMetric('volume')}
              className={`relative flex items-center justify-center gap-1.5 py-2 px-2 rounded-xl text-xs font-semibold transition-colors cursor-pointer ${
                metric === 'volume'
                  ? 'text-[#080D0E] font-bold'
                  : 'text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              {metric === 'volume' && (
                <motion.span
                  layoutId="progress-metric-pill"
                  transition={IOS_SPRING_PILL}
                  className="absolute inset-0 rounded-xl bg-[#58C995]"
                />
              )}
              <Layers className="w-3.5 h-3.5 shrink-0 relative z-10" />
              <span className="truncate relative z-10">Объём</span>
            </motion.button>
          </div>

          {/* Compact Statistics Bar (KPI Strip) */}
          {stats && (
            <div className="grid grid-cols-3 gap-2">
              {/* Best Result */}
              <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-2.5 sm:p-3 flex flex-col justify-between">
                <span className="text-[11px] font-medium text-[#869194] flex items-center gap-1">
                  <Award className="w-3 h-3 text-[#E5A83B]" />
                  <span>Рекорд (PR)</span>
                </span>
                <div className="mt-1">
                  {metric === 'weight' && stats.bestValue <= 0 ? (
                    <span className="text-base sm:text-lg font-extrabold text-[#869194]">—</span>
                  ) : (
                    <>
                      <span className="text-base sm:text-lg font-extrabold text-[#E8E9E7] tabular-nums">
                        <AnimatedNumber
                          value={stats.bestValue}
                          format={(n) => Math.round(n).toLocaleString('ru-RU')}
                        />
                      </span>
                      <span className="text-xs text-[#869194] ml-1 font-medium">
                        {getMetricUnit(metric)}
                      </span>
                    </>
                  )}
                </div>
              </div>

              {/* Last Result */}
              <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-2.5 sm:p-3 flex flex-col justify-between">
                <span className="text-[11px] font-medium text-[#869194] flex items-center gap-1">
                  <Calendar className="w-3 h-3 text-[#58C995]" />
                  <span>Последний</span>
                </span>
                <div className="mt-1">
                  {metric === 'weight' && stats.lastValue <= 0 ? (
                    <span className="text-base sm:text-lg font-extrabold text-[#869194]">—</span>
                  ) : (
                    <>
                      <span className="text-base sm:text-lg font-extrabold text-[#E8E9E7] tabular-nums">
                        <AnimatedNumber
                          value={stats.lastValue}
                          format={(n) => Math.round(n).toLocaleString('ru-RU')}
                        />
                      </span>
                      <span className="text-xs text-[#869194] ml-1 font-medium">
                        {getMetricUnit(metric)}
                      </span>
                    </>
                  )}
                </div>
              </div>

              {/* Delta */}
              <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-2.5 sm:p-3 flex flex-col justify-between">
                <span className="text-[11px] font-medium text-[#869194]">
                  Динамика (Δ)
                </span>
                <div className="mt-1 flex items-center gap-1">
                  {stats.delta === null ? (
                    <span className="text-xs text-[#869194]">База</span>
                  ) : stats.delta > 0 ? (
                    <span className="text-xs sm:text-sm font-bold text-[#58C995] flex items-center tabular-nums">
                      <ArrowUpRight className="w-3.5 h-3.5" />
                      +{stats.delta.toLocaleString('ru-RU')} {getMetricUnit(metric)}
                    </span>
                  ) : stats.delta < 0 ? (
                    <span className="text-xs sm:text-sm font-bold text-[#E05353] flex items-center tabular-nums">
                      <ArrowDownRight className="w-3.5 h-3.5" />
                      {stats.delta.toLocaleString('ru-RU')} {getMetricUnit(metric)}
                    </span>
                  ) : (
                    <span className="text-xs sm:text-sm font-bold text-[#869194] flex items-center tabular-nums">
                      <Minus className="w-3.5 h-3.5" />
                      0 {getMetricUnit(metric)}
                    </span>
                  )}
                </div>
              </div>
            </div>
          )}

          {/* Interactive Chart Container */}
          <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-3 sm:p-4">
            <div className="flex items-center justify-between mb-2">
              <span className="text-xs font-semibold text-[#869194]">
                {getMetricLabel(metric)} ({getMetricUnit(metric)})
              </span>
              <span className="text-[11px] text-[#58C995] tabular-nums">
                {history.length > 0 ? `${history.length} тренировок` : '0 записей'}
              </span>
            </div>

            {/* Empty State: 0 completed workouts */}
            {history.length === 0 && (
              <div className="py-8 sm:py-10 text-center flex flex-col items-center justify-center px-4">
                <div className="w-12 h-12 rounded-2xl bg-[#11181B] border border-[#1E282B] flex items-center justify-center text-[#58C995] mb-3">
                  <TrendingUp className="w-6 h-6 opacity-75" />
                </div>
                <h3 className="text-sm font-bold text-[#E8E9E7] mb-1">
                  История тренировок пуста
                </h3>
                <p className="text-xs text-[#869194] max-w-sm mb-3">
                  Выполните и завершите хотя бы одну тренировку с этим упражнением, чтобы здесь появился график динамики рабочих весов, повторений и объёма.
                </p>
                <div className="flex items-center gap-1.5 text-[11px] text-[#58C995] bg-[#11181B] border border-[#1E282B] px-3 py-1.5 rounded-xl">
                  <Info className="w-3.5 h-3.5 shrink-0" />
                  <span>Учитываются только завершённые тренировки</span>
                </div>
              </div>
            )}

            {/* Single Point State: 1 completed workout */}
            {history.length === 1 && (
              <div className="py-6 text-center flex flex-col items-center justify-center px-4">
                <div className="w-10 h-10 rounded-xl bg-[#11181B] border border-[#1E282B] flex items-center justify-center text-[#58C995] mb-2.5">
                  <CheckCircle2 className="w-5 h-5 text-[#58C995]" />
                </div>
                <h3 className="text-sm font-bold text-[#E8E9E7] mb-1">
                  Зафиксирован первый результат: {getMetricValue(history[0], metric)} {getMetricUnit(metric)}
                </h3>
                <p className="text-xs text-[#869194] max-w-sm mb-2">
                  {formatFullDateRu(history[0].fullDate)} · {history[0].sessionName}
                </p>
                <span className="text-[11px] text-[#58C995] bg-[#11181B] border border-[#1E282B] px-2.5 py-1 rounded-xl">
                  Завершите ещё одну тренировку для построения линии прогресса
                </span>
              </div>
            )}

            {/* Full Interactive Chart: 2 or more points */}
            {chartData && (
              <div className="relative w-full overflow-hidden select-none">
                <svg
                  viewBox={`0 0 ${chartData.width} ${chartData.height}`}
                  className="w-full h-auto overflow-visible"
                  style={{ maxHeight: '240px' }}
                >
                  <defs>
                    {/* Area fill mint gradient */}
                    <linearGradient id="mintAreaGradient" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="0%" stopColor="#58C995" stopOpacity="0.32" />
                      <stop offset="65%" stopColor="#58C995" stopOpacity="0.08" />
                      <stop offset="100%" stopColor="#58C995" stopOpacity="0" />
                    </linearGradient>

                    {/* Glow filter for active point */}
                    <filter id="pointGlow" x="-50%" y="-50%" width="200%" height="200%">
                      <feDropShadow dx="0" dy="0" stdDeviation="3" floodColor="#58C995" floodOpacity="0.8" />
                    </filter>
                  </defs>

                  {/* Horizontal gridlines & Y labels */}
                  {chartData.gridTicks.map((tick, i) => (
                    <g key={i}>
                      <line
                        x1="50"
                        y1={tick.y}
                        x2={chartData.width - 20}
                        y2={tick.y}
                        stroke="#1F282B"
                        strokeDasharray="3 3"
                        strokeWidth="1"
                      />
                      <text
                        x="44"
                        y={tick.y + 3.5}
                        textAnchor="end"
                        fill="#6B7578"
                        fontSize="10"
                        fontFamily="inherit"
                        fontWeight="500"
                      >
                        {tick.val}
                      </text>
                    </g>
                  ))}

                  {/* Shaded Area */}
                  <motion.path
                    key={`area-${metric}-${history.length}`}
                    d={chartData.areaPath}
                    fill="url(#mintAreaGradient)"
                    initial={{ opacity: 0 }}
                    animate={{ opacity: 1 }}
                    transition={{ duration: 0.4, ease: IOS_EASE }}
                  />

                  {/* Smooth Metric Line */}
                  <motion.path
                    key={`line-${metric}-${history.length}`}
                    d={chartData.linePath}
                    fill="none"
                    stroke="#58C995"
                    strokeWidth="2.5"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                    initial={{ pathLength: 0, opacity: 0.45 }}
                    animate={{ pathLength: 1, opacity: 1 }}
                    transition={{ duration: 0.55, ease: IOS_EASE }}
                  />

                  {/* Selected point vertical guide line */}
                  {selectedPointIndex !== null && chartData.points[selectedPointIndex] && (
                    <motion.line
                      initial={{ opacity: 0 }}
                      animate={{ opacity: 0.6 }}
                      transition={{ duration: 0.16, ease: IOS_EASE }}
                      x1={chartData.points[selectedPointIndex].x}
                      y1={chartData.points[selectedPointIndex].y}
                      x2={chartData.points[selectedPointIndex].x}
                      y2={chartData.baselineY}
                      stroke="#58C995"
                      strokeDasharray="2 2"
                      strokeWidth="1.2"
                    />
                  )}

                  {/* X axis dates */}
                  {chartData.xTicks.map((tick, i) => (
                    <text
                      key={i}
                      x={tick.x}
                      y={chartData.baselineY + 18}
                      textAnchor="middle"
                      fill={selectedPointIndex === tick.idx ? '#58C995' : '#788285'}
                      fontSize="10"
                      fontFamily="inherit"
                      fontWeight={selectedPointIndex === tick.idx ? '700' : '500'}
                    >
                      {tick.point.date}
                    </text>
                  ))}

                  {/* Data Points */}
                  {chartData.points.map((pt) => {
                    const isSelected = selectedPointIndex === pt.idx;
                    return (
                      <g
                        key={pt.idx}
                        className="cursor-pointer"
                        onClick={() => setSelectedPointIndex(pt.idx)}
                      >
                        {/* Invisible large touch target circle for Android/mobile friendliness */}
                        <circle cx={pt.x} cy={pt.y} r="18" fill="transparent" />

                        {/* Outer halo when selected */}
                        {isSelected && (
                          <motion.circle
                            cx={pt.x}
                            cy={pt.y}
                            r="10"
                            fill="#58C995"
                            initial={{ scale: 0.6, opacity: 0 }}
                            animate={{ scale: 1, opacity: 0.22 }}
                            transition={IOS_SPRING_SNAPPY}
                          />
                        )}

                        {/* Outer ring */}
                        <circle
                          cx={pt.x}
                          cy={pt.y}
                          r={isSelected ? '6.5' : '4.5'}
                          fill="#11181B"
                          stroke="#58C995"
                          strokeWidth={isSelected ? '2.5' : '2'}
                          filter={isSelected ? 'url(#pointGlow)' : undefined}
                        />

                        {/* Inner core */}
                        <circle
                          cx={pt.x}
                          cy={pt.y}
                          r={isSelected ? '3' : '2'}
                          fill={isSelected ? '#FFFFFF' : '#58C995'}
                        />
                      </g>
                    );
                  })}
                </svg>
              </div>
            )}
          </div>

          {/* Interactive Detailed Result Card for Selected Session */}
          <AnimatePresence mode="wait" initial={false}>
            {activePoint && (
              <motion.div
                key={`${activePoint.fullDate}-${activePoint.sessionName}-${metric}`}
                initial={{ opacity: 0, y: 6 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: -4 }}
                transition={{ duration: 0.18, ease: IOS_EASE }}
                className="bg-[#161F23] border border-[#243136] rounded-2xl p-3.5 sm:p-4 space-y-3"
              >
                <div className="flex items-start justify-between gap-2 border-b border-[#1E282B] pb-2.5">
                  <div>
                    <span className="text-[11px] text-[#58C995] font-semibold block">
                      Выбранная тренировка
                    </span>
                    <h4 className="text-sm font-bold text-[#E8E9E7]">
                      {activePoint.sessionName}
                    </h4>
                    <p className="text-xs text-[#869194] mt-0.5">
                      {formatFullDateRu(activePoint.fullDate)}
                    </p>
                  </div>

                  <div className="text-right">
                    <span className="text-xs text-[#869194] block">Значение</span>
                    <span className="text-base font-extrabold text-[#58C995] tabular-nums">
                      {getMetricValue(activePoint, metric).toLocaleString('ru-RU')} {getMetricUnit(metric)}
                    </span>
                  </div>
                </div>

                {/* Breakdown of sets */}
                <div>
                  <span className="text-[11px] font-semibold text-[#869194] block mb-2">
                    Выполненные сеты ({activePoint.setsCount})
                  </span>
                  <div className="flex flex-wrap gap-2">
                    {activePoint.setsDetails.map((st, i) => (
                      <div
                        key={i}
                        className="px-2.5 py-1.5 bg-[#11181B] border border-[#1E282B] rounded-xl text-xs flex items-center gap-2"
                      >
                        <span className="text-[11px] font-bold text-[#58C995] bg-[#161F23] px-1.5 py-0.5 rounded-md tabular-nums">
                          #{st.setNumber}
                        </span>
                        <span className="font-semibold text-[#E8E9E7] tabular-nums">
                          {st.weightKg > 0 ? `${st.weightKg} кг × ${st.reps}` : `${st.reps} повт`}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>

                {/* Additional Session Stats */}
                <div className="flex items-center justify-between text-xs text-[#869194] pt-2 border-t border-[#1E282B]">
                  <span>
                    Всего повторений: <strong className="text-[#E8E9E7] tabular-nums">{activePoint.totalReps}</strong>
                  </span>
                  <span>
                    Общий тоннаж: <strong className="text-[#E8E9E7] tabular-nums">{activePoint.volume.toLocaleString('ru-RU')} кг</strong>
                  </span>
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </div>

        {/* Footer */}
        <div className="p-3 sm:p-4 bg-[#11181B] border-t border-[#1E282B] flex items-center justify-between">
          <span className="text-[11px] text-[#869194]">
            Данные формируются автоматически из завершённых тренировок
          </span>
          <motion.button
            type="button"
            whileTap={{ scale: 0.96 }}
            onClick={onClose}
            className="px-4 py-2 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-[#E8E9E7] text-xs font-bold rounded-xl transition-colors cursor-pointer"
          >
            Закрыть
          </motion.button>
        </div>
      </motion.div>
    </motion.div>,
    document.body
  );
};
