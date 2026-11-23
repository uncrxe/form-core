import React, { useState, useEffect } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { CheckCircle2, X, Check } from 'lucide-react';
import {
  WorkoutSession,
  PostWorkoutWellbeingScore,
  POST_WORKOUT_WELLBEING_LABELS,
} from '../types/workout';
import {
  resolveSessionDurationSeconds,
  formatDurationCompact,
  formatDurationHMS,
} from '../training-core/workoutDuration';
import { resolveSessionWellbeing } from '../training-core/adaptiveLoad';
import { useAppAnimations } from '../context/AnimationContext';
import { IOS_EASE, IOS_SPRING_PILL, IOS_SPRING_SHEET, IOS_SPRING_SNAPPY } from '../utils/animations';

interface WorkoutCompletionScreenProps {
  session: WorkoutSession;
  onRecordWellbeing: (
    sessionId: string,
    payload: { status: 'rated' | 'skipped'; rating?: PostWorkoutWellbeingScore }
  ) => { ok: boolean; error?: string | null; alreadyRecorded?: boolean; session?: WorkoutSession };
  onGoToHistory: () => void;
  onClose: () => void;
}

const WELLBEING_SCORES: PostWorkoutWellbeingScore[] = [1, 2, 3, 4, 5];

export const WorkoutCompletionScreen: React.FC<WorkoutCompletionScreenProps> = ({
  session,
  onRecordWellbeing,
  onGoToHistory,
  onClose,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const totalSeconds = resolveSessionDurationSeconds(session);
  const showCompactPrimary = totalSeconds >= 60;
  const primaryDurationText = showCompactPrimary
    ? formatDurationCompact(totalSeconds)
    : formatDurationHMS(totalSeconds);
  const secondaryClockText = showCompactPrimary ? formatDurationHMS(totalSeconds) : null;

  const existingWellbeing = resolveSessionWellbeing(session);

  const [selectedScore, setSelectedScore] = useState<PostWorkoutWellbeingScore | null>(null);
  const [feedbackError, setFeedbackError] = useState<string | null>(null);

  useEffect(() => {
    setSelectedScore(null);
    setFeedbackError(null);
  }, [session.id]);

  const handleSaveRating = () => {
    if (!selectedScore || existingWellbeing.status !== 'unanswered') return;
    const res = onRecordWellbeing(session.id, {
      status: 'rated',
      rating: selectedScore,
    });
    if (!res.ok && !res.alreadyRecorded) {
      setFeedbackError(res.error || 'Не удалось сохранить оценку.');
    } else {
      setFeedbackError(null);
    }
  };

  const handleSkipRating = () => {
    if (existingWellbeing.status !== 'unanswered') return;
    const res = onRecordWellbeing(session.id, { status: 'skipped' });
    if (!res.ok && !res.alreadyRecorded) {
      setFeedbackError(res.error || 'Не удалось сохранить ответ.');
    } else {
      setFeedbackError(null);
    }
  };

  return (
    <motion.div
      role="dialog"
      aria-modal="true"
      aria-labelledby="workout-completion-title"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      exit={{ opacity: 0 }}
      className="fixed inset-0 z-50 bg-[#080D0E]/95 backdrop-blur-md flex items-center justify-center p-4 select-none font-sans overflow-y-auto"
    >
      <motion.div
        initial={isMotionReduced ? false : { opacity: 0, scale: 0.95, y: 12 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        exit={{ opacity: 0, scale: 0.96, y: 10 }}
        transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_SHEET}
        className="relative w-full max-w-sm bg-[#11181B] border border-[#1E282B] rounded-3xl px-5 py-6 text-center shadow-[0_12px_40px_rgba(0,0,0,0.55)] max-h-[92dvh] overflow-y-auto"
      >
        <button
          type="button"
          onClick={onClose}
          aria-label="Закрыть"
          className="absolute top-4 right-4 w-8 h-8 rounded-full bg-[#161F23] border border-[#243136] text-[#869194] hover:text-[#E8E9E7] flex items-center justify-center transition-colors cursor-pointer"
        >
          <X className="w-4 h-4" />
        </button>

        <motion.div
          initial={isMotionReduced ? false : { scale: 0.6, opacity: 0 }}
          animate={{ scale: 1, opacity: 1 }}
          transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_SNAPPY}
          className="w-11 h-11 rounded-2xl bg-[#13201C] border border-[#58C995]/30 text-[#58C995] flex items-center justify-center mx-auto mb-4"
        >
          <CheckCircle2 className="w-5 h-5" />
        </motion.div>

        <h2
          id="workout-completion-title"
          className="text-xl sm:text-2xl font-black tracking-tight text-[#E8E9E7]"
        >
          Тренировка завершена
        </h2>

        {session.name && (
          <p className="text-xs font-medium text-[#869194] mt-1 truncate">
            {session.name}
          </p>
        )}

        <div className="mt-5 mb-5 space-y-1.5">
          <p className="text-xs sm:text-sm font-medium text-[#869194]">
            Ваша тренировка длилась
          </p>
          <div
            data-testid="completion-duration"
            className="text-3xl sm:text-4xl font-black tracking-tight text-[#58C995] tabular-nums leading-tight"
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

        {/* Компактный баннер оценки самочувствия (без эмодзи) */}
        <section
          aria-label="Оценка самочувствия после тренировки"
          data-testid="post-workout-wellbeing-banner"
          className="mb-5 bg-[#161F23] border border-[#243136] rounded-2xl p-4 text-left space-y-3"
        >
          <AnimatePresence mode="wait" initial={false}>
            {existingWellbeing.status === 'rated' && existingWellbeing.score !== null ? (
              <motion.div
                key="wellbeing-rated"
                initial={isMotionReduced ? false : { opacity: 0, y: 4 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: -4 }}
                transition={{ duration: 0.18, ease: IOS_EASE }}
                data-testid="wellbeing-saved-confirmation"
                className="flex items-center justify-between gap-2 text-xs"
              >
                <span className="text-[#869194] font-medium">Самочувствие сохранено</span>
                <span className="font-bold text-[#58C995] tabular-nums">
                  {existingWellbeing.score} — {POST_WORKOUT_WELLBEING_LABELS[existingWellbeing.score]}
                </span>
              </motion.div>
            ) : existingWellbeing.status === 'skipped' ? (
              <motion.div
                key="wellbeing-skipped"
                initial={isMotionReduced ? false : { opacity: 0, y: 4 }}
                animate={{ opacity: 1, y: 0 }}
                exit={{ opacity: 0, y: -4 }}
                transition={{ duration: 0.18, ease: IOS_EASE }}
                data-testid="wellbeing-skipped-confirmation"
                className="text-xs text-[#869194] font-medium text-center"
              >
                Оценка самочувствия пропущена
              </motion.div>
            ) : (
              <motion.div
                key="wellbeing-form"
                initial={isMotionReduced ? false : { opacity: 0 }}
                animate={{ opacity: 1 }}
                exit={{ opacity: 0 }}
                transition={{ duration: 0.15 }}
                className="space-y-3"
              >
                <h3 className="text-xs sm:text-sm font-bold text-[#E8E9E7] text-center leading-snug">
                  Как ты себя чувствуешь после тренировки?
                </h3>

                {/* 5 отдельных кнопок с цифрами */}
                <div
                  role="radiogroup"
                  aria-label="Шкала самочувствия от 1 до 5"
                  className="grid grid-cols-5 gap-1.5"
                >
                  {WELLBEING_SCORES.map((score) => {
                    const isSelected = selectedScore === score;
                    const label = POST_WORKOUT_WELLBEING_LABELS[score];
                    return (
                      <motion.button
                        key={score}
                        type="button"
                        role="radio"
                        aria-checked={isSelected}
                        aria-label={`${score} — ${label}`}
                        data-testid={`wellbeing-score-${score}`}
                        whileTap={isMotionReduced ? undefined : { scale: 0.92 }}
                        onClick={() => {
                          setSelectedScore(score);
                          if (feedbackError) setFeedbackError(null);
                        }}
                        className={`relative min-h-[44px] rounded-xl border text-base font-extrabold tabular-nums transition-colors cursor-pointer flex items-center justify-center ${
                          isSelected
                            ? 'border-[#58C995] text-[#58C995]'
                            : 'bg-[#11181B] border-[#1E282B] text-[#E8E9E7] hover:border-[#2C3A3F]'
                        }`}
                      >
                        {isSelected && (
                          <motion.span
                            layoutId="wellbeing-score-highlight"
                            transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_PILL}
                            className="absolute inset-0 rounded-[11px] bg-[#13201C]"
                            aria-hidden="true"
                          />
                        )}
                        <span className="relative z-10">{score}</span>
                      </motion.button>
                    );
                  })}
                </div>

                {/* Текстовые пояснения ко всем 5 оценкам */}
                <div className="space-y-1 pt-0.5">
                  {WELLBEING_SCORES.map((score) => {
                    const isSelected = selectedScore === score;
                    return (
                      <div
                        key={score}
                        className={`flex items-center justify-between text-[11px] px-1.5 py-0.5 rounded-lg transition-colors ${
                          isSelected ? 'text-[#58C995] font-bold bg-[#11181B]' : 'text-[#869194]'
                        }`}
                      >
                        <span className="tabular-nums">{score} — {POST_WORKOUT_WELLBEING_LABELS[score]}</span>
                        {isSelected && (
                          <motion.span
                            initial={isMotionReduced ? false : { scale: 0.5, opacity: 0 }}
                            animate={{ scale: 1, opacity: 1 }}
                            transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_SNAPPY}
                          >
                            <Check className="w-3 h-3 text-[#58C995] shrink-0" />
                          </motion.span>
                        )}
                      </div>
                    );
                  })}
                </div>

                {feedbackError && (
                  <p className="text-[11px] text-[#FCA5A5] text-center">{feedbackError}</p>
                )}

                <div className="flex gap-2 pt-1">
                  <button
                    type="button"
                    onClick={handleSkipRating}
                    data-testid="wellbeing-skip-btn"
                    className="min-h-[44px] px-3.5 py-2 rounded-xl bg-[#11181B] hover:bg-[#1C272C] border border-[#243136] text-xs font-semibold text-[#869194] hover:text-[#E8E9E7] transition-colors cursor-pointer"
                  >
                    Пропустить
                  </button>
                  <button
                    type="button"
                    disabled={selectedScore === null}
                    onClick={handleSaveRating}
                    data-testid="wellbeing-save-btn"
                    className="flex-1 min-h-[44px] px-3.5 py-2 rounded-xl bg-[#58C995] hover:bg-[#68D7A4] disabled:bg-[#1C272C] disabled:text-[#6D777B] text-[#080D0E] font-extrabold text-xs transition-colors cursor-pointer disabled:cursor-not-allowed"
                  >
                    Сохранить оценку
                  </button>
                </div>
              </motion.div>
            )}
          </AnimatePresence>
        </section>

        <motion.button
          type="button"
          whileTap={isMotionReduced ? undefined : { scale: 0.985 }}
          onClick={onGoToHistory}
          className="w-full min-h-[44px] py-3 px-5 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-sm rounded-2xl shadow-[0_4px_24px_rgba(88,201,149,0.28)] transition-colors cursor-pointer"
        >
          К истории тренировок
        </motion.button>
      </motion.div>
    </motion.div>
  );
};
