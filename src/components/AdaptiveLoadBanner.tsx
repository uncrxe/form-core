import React from 'react';
import { motion } from 'motion/react';
import { AdaptiveRecommendation } from '../types/workout';
import { AlertTriangle, ShieldAlert, Info, Check, X } from 'lucide-react';
import { IOS_EASE, EXIT_EASE, androidTapFeedback } from '../utils/animations';
import { useAppAnimations } from '../context/AnimationContext';

interface AdaptiveLoadBannerProps {
  recommendation: AdaptiveRecommendation;
  onAccept: (recommendation: AdaptiveRecommendation) => void;
  onDismiss: (recommendation: AdaptiveRecommendation) => void;
}

export const AdaptiveLoadBanner: React.FC<AdaptiveLoadBannerProps> = ({
  recommendation,
  onAccept,
  onDismiss,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const isCritical = recommendation.severity === 'critical';
  const isWarning = recommendation.severity === 'warning';

  const borderClass = isCritical
    ? 'border-[#5C2626]'
    : isWarning
    ? 'border-[#4A3B18]'
    : 'border-[#243136]';

  const iconWrapClass = isCritical
    ? 'bg-[#2B1414] border-[#5C2626] text-[#F87171]'
    : isWarning
    ? 'bg-[#1F1A10] border-[#4A3B18] text-[#FCD34D]'
    : 'bg-[#13201C] border-[#243D32] text-[#58C995]';

  const labelText = isCritical
    ? 'FORM Adaptive Load · Внимание'
    : isWarning
    ? 'FORM Adaptive Load · Нагрузка'
    : 'FORM Adaptive Load · Наблюдение';

  const labelColorClass = isCritical
    ? 'text-[#FCA5A5]'
    : isWarning
    ? 'text-[#FCD34D]'
    : 'text-[#58C995]';

  return (
    <motion.section
      layout
      initial={isMotionReduced ? false : { opacity: 0, y: 8, scale: 0.99 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={{ opacity: 0, y: -6, scale: 0.99, transition: { duration: 0.14, ease: EXIT_EASE } }}
      transition={{ duration: 0.24, ease: IOS_EASE }}
      aria-label="Рекомендация адаптивной нагрузки"
      data-testid="adaptive-load-banner"
      data-recommendation-category={recommendation.category}
      className={`w-full bg-[#11181B] border ${borderClass} rounded-3xl p-4 sm:p-5 space-y-3.5 shadow-[0_4px_24px_rgba(0,0,0,0.35)]`}
    >
      {/* 1. Заголовок проблемы */}
      <div className="flex items-start gap-3">
        <div
          className={`w-10 h-10 rounded-2xl border flex items-center justify-center shrink-0 ${iconWrapClass}`}
        >
          {isCritical ? (
            <ShieldAlert className="w-5 h-5" />
          ) : isWarning ? (
            <AlertTriangle className="w-5 h-5" />
          ) : (
            <Info className="w-5 h-5" />
          )}
        </div>
        <div className="min-w-0 flex-1">
          <span className={`block text-[11px] font-bold uppercase tracking-wider ${labelColorClass}`}>
            {labelText}
          </span>
          <h2 className="text-sm sm:text-base font-extrabold text-[#E8E9E7] leading-snug mt-0.5">
            {recommendation.title}
          </h2>
        </div>
      </div>

      {/* 2. Объяснение, почему она возникла */}
      <p className="text-xs sm:text-sm text-[#B6BFC1] leading-relaxed">
        {recommendation.explanation}
      </p>

      {/* 3. Конкретные факты (даты, оценки, виды спорта, нагрузка) */}
      {recommendation.evidence.length > 0 && (
        <div className="bg-[#161F23] border border-[#1E282B] rounded-2xl p-3 space-y-1.5">
          <span className="text-[11px] font-semibold text-[#869194] block">
            Зафиксированные факты
          </span>
          <ul className="space-y-1">
            {recommendation.evidence.map((fact, idx) => (
              <li key={idx} className="text-xs text-[#E8E9E7] leading-snug tabular-nums">
                • {fact}
              </li>
            ))}
          </ul>
        </div>
      )}

      {/* 4. Предлагаемое изменение (и конкретные значения весов при наличии программы) */}
      <div className="bg-[#131D20] border border-[#243136] rounded-2xl p-3 space-y-2">
        <span className="text-[11px] font-semibold text-[#58C995] block">
          Предлагаемое изменение
        </span>
        <p className="text-xs text-[#E8E9E7] leading-relaxed">
          {recommendation.proposedChange}
        </p>

        {recommendation.exerciseDiffs && recommendation.exerciseDiffs.length > 0 && (
          <div className="space-y-1 pt-1.5 border-t border-[#1E282B]">
            {recommendation.exerciseDiffs.map((diff, idx) => (
              <div
                key={`${diff.dayId}-${diff.exerciseIndex}-${idx}`}
                className="flex items-center justify-between gap-2 text-xs tabular-nums"
              >
                <span className="text-[#869194] truncate">{diff.exerciseName}</span>
                <span className="font-bold text-[#E8E9E7] shrink-0">
                  {diff.currentWeightKg} кг{' '}
                  <span className="text-[#58C995]">→ {diff.proposedWeightKg} кг</span>
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Недиагностическое предупреждение для боли / резкого ухудшения (Сценарий 9) */}
      {recommendation.medicalNotice && (
        <div className="bg-[#2B1414]/60 border border-[#5C2626] rounded-2xl p-3 text-xs text-[#FCA5A5] leading-relaxed">
          {recommendation.medicalNotice}
        </div>
      )}

      {/* 5 & 6. Кнопки подтверждения и отклонения */}
      <div className="flex flex-col sm:flex-row gap-2 pt-0.5">
        <motion.button
          type="button"
          whileTap={isMotionReduced ? undefined : androidTapFeedback}
          onClick={() => onAccept(recommendation)}
          data-testid="adaptive-load-accept"
          className="flex-1 min-h-[44px] py-2.5 px-4 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-extrabold text-xs sm:text-sm rounded-2xl flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
        >
          <Check className="w-4 h-4 stroke-[2.5]" />
          <span>Принять рекомендацию</span>
        </motion.button>

        <motion.button
          type="button"
          whileTap={isMotionReduced ? undefined : androidTapFeedback}
          onClick={() => onDismiss(recommendation)}
          data-testid="adaptive-load-dismiss"
          className="sm:w-auto min-h-[44px] py-2.5 px-4 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] hover:text-[#E8E9E7] font-bold text-xs sm:text-sm rounded-2xl flex items-center justify-center gap-1.5 transition-colors cursor-pointer"
        >
          <X className="w-4 h-4" />
          <span>Отклонить</span>
        </motion.button>
      </div>
    </motion.section>
  );
};
