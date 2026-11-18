import React, { useState, useMemo } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { StorageService } from '../services/storage';
import { WeeklyScheduleDay, WorkoutSession } from '../types/workout';
import {
  AnnualCalendarSquare,
  buildAnnualCalendarData,
  getWorkoutsPluralRu,
} from '../training-core/calendar';
import { Activity, Check, X } from 'lucide-react';

interface AnnualHeatmapCalendarProps {
  year?: number;
  sessions?: WorkoutSession[];
  weeklySchedule?: WeeklyScheduleDay[];
  activityMap?: Record<string, 'completed' | 'skipped' | 'none'>;
  onDayClick?: (dateStr: string, status: 'completed' | 'skipped' | 'none') => void;
  onOpenSportModal?: (date?: string) => void;
  onStartQuickWorkout?: () => void;
}

const MONTH_NAMES = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export const AnnualHeatmapCalendar: React.FC<AnnualHeatmapCalendarProps> = ({
  year,
  sessions,
  weeklySchedule,
  activityMap,
  onDayClick,
  onOpenSportModal,
}) => {
  const currentYear = year ?? new Date().getFullYear();
  const [inspectingDay, setInspectingDay] = useState<AnnualCalendarSquare | null>(null);

  const resolvedSessions = sessions ?? StorageService.getWorkoutSessions();
  const resolvedSchedule = weeklySchedule ?? StorageService.getWeeklySchedule();
  const sportSessions = useMemo(
    () => StorageService.getSportSessions(),
    // Re-read sports whenever activityMap or sessions change
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [activityMap, resolvedSessions]
  );

  // Compute heatmap strictly from real saved sessions in form_workout_sessions
  const yearData = useMemo(() => {
    return buildAnnualCalendarData({
      year: currentYear,
      workoutSessions: resolvedSessions,
      sportSessions,
      weeklySchedule: resolvedSchedule,
      rawActivityMap: activityMap,
    });
  }, [currentYear, resolvedSessions, sportSessions, resolvedSchedule, activityMap]);

  // Group squares into 52/53 columns x 7 rows
  const matrix = useMemo(() => {
    const cols = Math.max(...yearData.squares.map((s) => s.weekIndex)) + 1;
    const m: AnnualCalendarSquare[][] = Array.from({ length: cols }, () => []);
    yearData.squares.forEach((sq) => {
      if (m[sq.weekIndex]) {
        m[sq.weekIndex].push(sq);
      }
    });
    return m;
  }, [yearData]);

  const columnsCount = matrix.length;

  // Compute exact week column indices for each month label start
  const monthStartMap = useMemo(() => {
    const map: Record<number, string> = {};
    const firstDayOfYear = new Date(currentYear, 0, 1);
    const startDayOfWeek = (firstDayOfYear.getDay() + 6) % 7;

    for (let m = 0; m < 12; m++) {
      const firstOfMonth = new Date(currentYear, m, 1);
      const dayOfYear0Based = Math.floor(
        (firstOfMonth.getTime() - firstDayOfYear.getTime()) / (1000 * 60 * 60 * 24)
      );
      const weekIdx = Math.floor((dayOfYear0Based + startDayOfWeek) / 7);
      if (!(weekIdx in map)) {
        map[weekIdx] = MONTH_NAMES[m];
      }
    }
    return map;
  }, [currentYear]);

  // Helper Russian month name for day inspector
  const formatRussianDayDate = (dateStr: string) => {
    const parts = dateStr.split('-');
    if (parts.length !== 3) return dateStr;
    const months = [
      'января', 'февраля', 'марта', 'апреля', 'мая', 'июня',
      'июля', 'августа', 'сентября', 'октября', 'ноября', 'декабря',
    ];
    const day = parseInt(parts[2], 10);
    const month = months[parseInt(parts[1], 10) - 1];
    return `${day} ${month} ${parts[0]} г.`;
  };

  const completedCount = yearData.completedWorkoutsCount;

  return (
    <div className="w-full flex flex-col select-none space-y-2">
      {/* Main Reference Card Container in FORM Core style */}
      <motion.div
        initial={{ opacity: 0, y: 12, scale: 0.99 }}
        animate={{ opacity: 1, y: 0, scale: 1 }}
        transition={{ duration: 0.3, ease: [0.16, 1, 0.3, 1] }}
        className="w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-4 sm:p-5 shadow-[0_4px_24px_rgba(0,0,0,0.35)] flex flex-col space-y-4 relative overflow-hidden"
      >
        {/* Top Header Row: Year left, Real completed workouts count right */}
        <div className="flex items-baseline justify-between px-0.5">
          <h1 className="text-3xl sm:text-4xl font-black text-[#E8E9E7] tracking-tight font-sans">
            {currentYear}
          </h1>

          <div className="flex items-baseline gap-1.5 font-sans">
            <span
              data-testid="calendar-completed-count"
              className="text-2xl sm:text-3xl font-extrabold text-[#58C995] tabular-nums tracking-tight"
            >
              {completedCount}
            </span>
            <span className="text-sm sm:text-base font-semibold text-[#869194] uppercase tracking-wider">
              {getWorkoutsPluralRu(completedCount)}
            </span>
          </div>
        </div>

        {/* Month Labels & Heatmap Grid */}
        <div className="w-full flex flex-col space-y-1">
          {/* Month Labels Row - Aligned precisely over column indices */}
          <div className="w-full flex justify-between gap-[1.5px] sm:gap-[2px] px-0.5 min-h-[16px]">
            {Array.from({ length: columnsCount }).map((_, colIdx) => (
              <div key={colIdx} className="flex-1 min-w-0 text-left relative">
                {monthStartMap[colIdx] && (
                  <span className="text-[10px] sm:text-[11px] font-bold text-[#92999A] absolute left-0 top-0 whitespace-nowrap">
                    {monthStartMap[colIdx]}
                  </span>
                )}
              </div>
            ))}
          </div>

          {/* Matrix Grid: 52/53 columns x 7 rows */}
          <div className="w-full flex justify-between gap-[1.5px] sm:gap-[2px] items-center pt-1">
            {matrix.map((week, weekIdx) => (
              <div key={weekIdx} className="flex flex-col gap-[1.5px] sm:gap-[2px] flex-1 min-w-0">
                {Array.from({ length: 7 }).map((_, dayRowIdx) => {
                  const daySq = week.find((s) => s.dayOfWeekIndex === dayRowIdx);

                  if (!daySq) {
                    return (
                      <div
                        key={dayRowIdx}
                        className="w-full aspect-square bg-transparent opacity-0"
                      />
                    );
                  }

                  const isCompleted = daySq.status === 'completed';
                  const isSkipped = daySq.status === 'skipped';
                  const hasHighlight = isCompleted || isSkipped;

                  const targetBg = isCompleted ? '#58C995' : isSkipped ? '#EF4444' : '#121A1C';
                  const targetBorder = isCompleted ? '#58C995' : isSkipped ? '#EF4444' : '#223236';

                  const isInspecting = inspectingDay?.dateStr === daySq.dateStr;

                  const columnStartDelay = weekIdx * 0.045;
                  const cellInColumnDelay = dayRowIdx * 0.006;
                  const cellDelaySec = columnStartDelay + cellInColumnDelay;

                  return (
                    <motion.div
                      key={daySq.dateStr}
                      data-date={daySq.dateStr}
                      data-status={daySq.status}
                      initial={{
                        backgroundColor: '#121A1C',
                        borderColor: '#223236',
                      }}
                      animate={{
                        backgroundColor: targetBg,
                        borderColor: targetBorder,
                      }}
                      transition={{
                        duration: hasHighlight ? 0.12 : 0,
                        delay: hasHighlight ? cellDelaySec : 0,
                        ease: 'easeOut',
                      }}
                      onClick={(e) => {
                        e.stopPropagation();
                        setInspectingDay(daySq);
                        if (onDayClick) {
                          onDayClick(daySq.dateStr, daySq.status === 'future' ? 'none' : daySq.status);
                        }
                      }}
                      className={`w-full aspect-square rounded-[1px] cursor-pointer border transition-transform duration-150 ${
                        isCompleted ? 'shadow-[0_0_4px_rgba(88,201,149,0.35)]' : ''
                      } ${
                        daySq.isToday ? 'ring-1 ring-white scale-125 z-10' : ''
                      } ${
                        isInspecting ? 'ring-2 ring-white scale-150 z-20' : ''
                      }`}
                    />
                  );
                })}
              </div>
            ))}
          </div>
        </div>

        {/* Legend Footer */}
        <div className="flex items-center gap-4 text-xs sm:text-sm font-semibold text-[#E8E9E7] pt-1 px-0.5">
          <span className="text-white font-extrabold text-sm sm:text-base">Days</span>

          <div className="flex items-center gap-1.5">
            <span className="w-3 h-3 rounded-[1px] bg-[#EF4444] inline-block" />
            <span className="text-[#92999A]">Missed</span>
          </div>

          <div className="flex items-center gap-1.5">
            <span className="w-3 h-3 rounded-[1px] bg-[#58C995] inline-block shadow-[0_0_6px_rgba(88,201,149,0.4)]" />
            <span className="text-[#92999A]">Trained</span>
          </div>
        </div>
      </motion.div>

      {/* Interactive Day Inspector Card on Tap */}
      <AnimatePresence>
        {inspectingDay && (
          <motion.div
            initial={{ opacity: 0, y: 10, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 8, scale: 0.98 }}
            className="bg-[#11181B] border border-[#274537] rounded-2xl p-3 shadow-2xl flex items-center justify-between gap-2"
          >
            <div className="flex items-center gap-2.5 min-w-0">
              <div
                className={`w-8 h-8 rounded-xl flex items-center justify-center shrink-0 border ${
                  inspectingDay.status === 'completed'
                    ? 'bg-[#14261E] border-[#58C995] text-[#58C995]'
                    : inspectingDay.status === 'skipped'
                    ? 'bg-[#261517] border-[#E05353] text-[#E05353]'
                    : 'bg-[#152024] border-[#223035] text-[#869194]'
                }`}
              >
                {inspectingDay.status === 'completed' ? (
                  <Check className="w-4 h-4 stroke-[3]" />
                ) : inspectingDay.status === 'skipped' ? (
                  <X className="w-4 h-4 stroke-[3]" />
                ) : (
                  <Activity className="w-3.5 h-3.5" />
                )}
              </div>

              <div className="min-w-0">
                <div className="flex items-center gap-1.5 flex-wrap">
                  <h3 className="text-xs sm:text-sm font-bold text-white truncate">
                    {formatRussianDayDate(inspectingDay.dateStr)}
                  </h3>
                  <span
                    className={`text-[9px] font-bold px-1.5 py-0.5 rounded-md border uppercase tracking-wider ${
                      inspectingDay.status === 'completed'
                        ? 'bg-[#14261E] text-[#58C995] border-[#254A37]'
                        : inspectingDay.status === 'skipped'
                        ? 'bg-[#261517] text-[#E05353] border-[#4A2024]'
                        : 'bg-[#152024] text-[#869194] border-[#223035]'
                    }`}
                  >
                    {inspectingDay.status === 'completed'
                      ? 'Тренировка'
                      : inspectingDay.status === 'skipped'
                      ? 'Пропущена'
                      : 'День отдыха'}
                  </span>
                </div>

                <p className="text-[11px] text-[#869194] truncate mt-0.5">
                  {inspectingDay.completedWorkouts.length > 0
                    ? inspectingDay.completedWorkouts.map((s) => s.name).join(', ')
                    : 'Записи о зафиксированных тренировках отсутствуют'}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1 shrink-0">
              {onOpenSportModal && (
                <button
                  onClick={() => onOpenSportModal(inspectingDay.dateStr)}
                  className="px-2.5 py-1.5 bg-[#14231b] hover:bg-[#1c3529] border border-[#2f553f] rounded-xl text-xs font-bold text-[#58C995] transition-colors cursor-pointer"
                >
                  Записать
                </button>
              )}
              <button
                onClick={() => setInspectingDay(null)}
                className="p-1 bg-[#101719] hover:bg-[#1b2628] text-[#92999A] hover:text-white rounded-xl transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
};
