import React from 'react';
import { motion } from 'framer-motion';
import { CheckCircle2, X } from 'lucide-react';
import { WorkoutSession } from '../types/workout';
import {
  resolveSessionDurationSeconds,
  formatDurationCompact,
  formatDurationHMS,
} from '../training-core/workoutDuration';

interface WorkoutCompletionScreenProps {
  session: WorkoutSession;
  onGoToHistory: () => void;
  onClose: () => void;
}

export const WorkoutCompletionScreen: React.FC<WorkoutCompletionScreenProps> = ({
  session,
  onGoToHistory,
  onClose,
}) => {
  const totalSeconds = resolveSessionDurationSeconds(session);
  const showCompactPrimary = totalSeconds >= 60;
  const primaryDurationText = showCompactPrimary
    ? formatDurationCompact(totalSeconds)
    : formatDurationHMS(totalSeconds);
  const secondaryClockText = showCompactPrimary ? formatDurationHMS(totalSeconds) : null;

  return (
    <motion.div
      role="dialog"
      aria-modal="true"
      aria-labelledby="workout-completion-title"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      className="fixed inset-0 z-50 bg-[#080D0E]/95 backdrop-blur-md flex items-center justify-center p-4 select-none font-sans"
    >
      <motion.div
        initial={{ opacity: 0, scale: 0.96, y: 12 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        exit={{ opacity: 0, scale: 0.96, y: 12 }}
        transition={{ duration: 0.22, ease: 'easeOut' }}
        className="relative w-full max-w-sm bg-[#11181B] border border-[#1E282B] rounded-3xl px-6 py-8 text-center shadow-[0_12px_40px_rgba(0,0,0,0.55)]"
      >
        <button
          type="button"
          onClick={onClose}
          aria-label="Закрыть"
          className="absolute top-4 right-4 w-8 h-8 rounded-full bg-[#161F23] border border-[#243136] text-[#869194] hover:text-[#E8E9E7] flex items-center justify-center transition-colors cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>

        <div className="w-12 h-12 rounded-2xl bg-[#13201C] border border-[#58C995]/30 text-[#58C995] flex items-center justify-center mx-auto mb-5">
          <CheckCircle2 className="w-6 h-6" />
        </div>

        <h2
          id="workout-completion-title"
          className="text-xl sm:text-2xl font-black tracking-tight text-[#E8E9E7]"
        >
          Тренировка завершена
        </h2>

        {session.name && (
          <p className="text-xs font-medium text-[#869194] mt-1.5 truncate">
            {session.name}
          </p>
        )}

        <div className="mt-7 mb-8 space-y-2">
          <p className="text-sm font-medium text-[#869194]">
            Ваша тренировка длилась
          </p>
          <div
            data-testid="completion-duration"
            className="text-4xl sm:text-5xl font-black tracking-tight text-[#58C995] tabular-nums leading-tight"
          >
            {primaryDurationText}
          </div>
          {secondaryClockText && (
            <div
              data-testid="completion-duration-hms"
              className="text-xs font-mono font-semibold text-[#869194] tabular-nums tracking-wider"
            >
              {secondaryClockText}
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={onGoToHistory}
          className="w-full py-3.5 px-5 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-sm rounded-2xl shadow-[0_4px_24px_rgba(88,201,149,0.28)] active:scale-[0.99] transition-all cursor-pointer"
        >
          К истории тренировок
        </button>
      </motion.div>
    </motion.div>
  );
};
