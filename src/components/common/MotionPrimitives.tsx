import React, { useEffect, useRef, useState } from 'react';
import { motion } from 'motion/react';
import { useAppAnimations } from '../../context/AnimationContext';
import { IOS_EASE, IOS_SPRING_PILL } from '../../utils/animations';

interface AnimatedNumberProps {
  value: number;
  format?: (val: number) => string;
  durationMs?: number;
  className?: string;
}

/**
 * Displays a numeric value synchronously on initial mount (safe for JSDOM/SSR tests),
 * and smoothly interpolates on subsequent prop changes unless reduced motion is enabled.
 */
export const AnimatedNumber: React.FC<AnimatedNumberProps> = ({
  value,
  format = (v) => String(Math.round(v)),
  durationMs = 280,
  className,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const [displayValue, setDisplayValue] = useState<number>(value);
  const prevValueRef = useRef<number>(value);
  const isFirstMountRef = useRef<boolean>(true);

  useEffect(() => {
    if (isFirstMountRef.current) {
      isFirstMountRef.current = false;
      prevValueRef.current = value;
      setDisplayValue(value);
      return;
    }

    const from = prevValueRef.current;
    const to = value;
    prevValueRef.current = value;

    if (
      isMotionReduced ||
      from === to ||
      typeof window === 'undefined' ||
      typeof window.requestAnimationFrame !== 'function'
    ) {
      setDisplayValue(to);
      return;
    }

    let rafId = 0;
    const startTime = performance.now();

    const step = (now: number) => {
      const elapsed = now - startTime;
      const progress = Math.min(1, elapsed / durationMs);
      const eased = 1 - Math.pow(1 - progress, 3);
      const current = from + (to - from) * eased;
      setDisplayValue(current);

      if (progress < 1) {
        rafId = window.requestAnimationFrame(step);
      } else {
        setDisplayValue(to);
      }
    };

    rafId = window.requestAnimationFrame(step);
    return () => {
      if (rafId && typeof window.cancelAnimationFrame === 'function') {
        window.cancelAnimationFrame(rafId);
      }
    };
  }, [value, durationMs, isMotionReduced]);

  return <span className={className}>{format(displayValue)}</span>;
};

interface MotionSwitchProps {
  checked: boolean;
  onChange: (next: boolean) => void;
  ariaLabel?: string;
  id?: string;
  disabled?: boolean;
  className?: string;
}

/**
 * Accessible iOS-inspired spring toggle switch for Settings and preference controls.
 */
export const MotionSwitch: React.FC<MotionSwitchProps> = ({
  checked,
  onChange,
  ariaLabel,
  id,
  disabled = false,
  className = '',
}) => {
  const { isMotionReduced } = useAppAnimations();

  return (
    <button
      id={id}
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={ariaLabel}
      disabled={disabled}
      onClick={() => {
        if (!disabled) {
          onChange(!checked);
        }
      }}
      className={`w-11 h-6 rounded-full p-0.5 border transition-colors duration-150 flex items-center justify-start shrink-0 cursor-pointer focus:outline-none focus-visible:ring-2 focus-visible:ring-[#58C995]/60 ${
        checked ? 'bg-[#58C995] border-[#58C995]' : 'bg-[#1C2629] border-[#2C3A3F]'
      } ${disabled ? 'opacity-50 cursor-not-allowed' : ''} ${className}`}
    >
      <motion.span
        initial={false}
        animate={{ x: checked ? 18 : 0 }}
        transition={isMotionReduced ? { duration: 0 } : IOS_SPRING_PILL}
        className={`w-4.5 h-4.5 rounded-full block pointer-events-none ${
          checked ? 'bg-[#080D0E]' : 'bg-[#E8E9E7]'
        }`}
      />
    </button>
  );
};

interface MotionBarProps {
  percent: number;
  className?: string;
  barClassName?: string;
  delay?: number;
}

/**
 * Smooth progress bar fill using GPU-composited scaleX from left origin.
 */
export const MotionBar: React.FC<MotionBarProps> = ({
  percent,
  className = 'w-full h-1.5 rounded-full bg-[#162320] overflow-hidden',
  barClassName = 'h-full bg-[#58C995] rounded-full',
  delay = 0,
}) => {
  const { isMotionReduced } = useAppAnimations();
  const clamped = Math.max(0, Math.min(1, percent / 100));

  return (
    <div className={className}>
      <motion.div
        className={barClassName}
        style={{ transformOrigin: 'left center' }}
        initial={isMotionReduced ? false : { scaleX: 0 }}
        animate={{ scaleX: clamped }}
        transition={
          isMotionReduced
            ? { duration: 0 }
            : { duration: 0.38, delay, ease: IOS_EASE }
        }
      />
    </div>
  );
};
