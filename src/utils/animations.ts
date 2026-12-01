/**
 * Centralized Animation Presets for FORM Core
 * GPU-compositor-only motion system (transform + opacity): crisp deceleration, zero layout thrashing.
 */

export const IOS_EASE = [0.22, 1, 0.36, 1] as const;
export const EXIT_EASE = [0.4, 0, 1, 1] as const;

export const ANDROID_EASING = {
  standard: [0.22, 1, 0.36, 1] as const,
  decelerate: [0.16, 1, 0.3, 1] as const,
  accelerate: [0.4, 0, 1, 1] as const,
  expressive: [0.2, 0.9, 0.25, 1] as const,
};

export const ANIMATION_DURATIONS = {
  instant: 0.09,
  fast: 0.14,
  normal: 0.18,
  sheet: 0.2,
  smooth: 0.26,
};

export const IOS_SPRING_SNAPPY = {
  type: 'spring' as const,
  stiffness: 480,
  damping: 36,
  mass: 0.8,
};

export const IOS_SPRING_PILL = {
  type: 'spring' as const,
  stiffness: 520,
  damping: 38,
  mass: 0.72,
};

export const IOS_SPRING_SHEET = {
  type: 'tween' as const,
  duration: 0.19,
  ease: IOS_EASE,
};

export const androidTapFeedback = {
  scale: 0.97,
  transition: { duration: ANIMATION_DURATIONS.instant, ease: IOS_EASE },
};

export const androidCardTap = {
  scale: 0.985,
  transition: { duration: 0.1, ease: IOS_EASE },
};

export const tabContentVariants = {
  initial: { opacity: 0, y: 4 },
  animate: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.16, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -3,
    transition: { duration: 0.09, ease: EXIT_EASE },
  },
};

export const subTabVariants = {
  initial: { opacity: 0, y: 4 },
  animate: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.15, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -2,
    transition: { duration: 0.08, ease: EXIT_EASE },
  },
};

export const modalBackdropVariants = {
  initial: { opacity: 0 },
  animate: {
    opacity: 1,
    transition: { duration: 0.14, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    transition: { duration: 0.11, ease: EXIT_EASE },
  },
};

export const modalDialogVariants = {
  initial: { opacity: 0, scale: 0.97, y: 8 },
  animate: {
    opacity: 1,
    scale: 1,
    y: 0,
    transition: { duration: 0.19, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    scale: 0.98,
    y: 6,
    transition: { duration: 0.12, ease: EXIT_EASE },
  },
};

export const bottomSheetVariants = {
  initial: { y: 20, opacity: 0 },
  animate: {
    y: 0,
    opacity: 1,
    transition: { duration: 0.2, ease: IOS_EASE },
  },
  exit: {
    y: 14,
    opacity: 0,
    transition: { duration: 0.12, ease: EXIT_EASE },
  },
};

/* Compositor-only expand/collapse (no height: 'auto' layout thrashing) */
export const expandCollapseVariants = {
  initial: { opacity: 0, y: -4 },
  animate: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.16, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -3,
    transition: { duration: 0.1, ease: EXIT_EASE },
  },
};

export const toastVariants = {
  initial: { opacity: 0, y: -6, scale: 0.98 },
  animate: {
    opacity: 1,
    y: 0,
    scale: 1,
    transition: { duration: 0.16, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -4,
    scale: 0.98,
    transition: { duration: 0.11, ease: EXIT_EASE },
  },
};

export const staggerListContainer = {
  hidden: { opacity: 0 },
  show: {
    opacity: 1,
    transition: { staggerChildren: 0.025, delayChildren: 0.01 },
  },
};

export const staggerListItem = {
  hidden: { opacity: 0, y: 6 },
  show: {
    opacity: 1,
    y: 0,
    transition: { duration: ANIMATION_DURATIONS.normal, ease: IOS_EASE },
  },
};

export const checkmarkPopVariants = {
  initial: { scale: 0.75, opacity: 0 },
  animate: {
    scale: 1,
    opacity: 1,
    transition: { duration: 0.14, ease: IOS_EASE },
  },
  exit: {
    scale: 0.8,
    opacity: 0,
    transition: { duration: ANIMATION_DURATIONS.instant, ease: EXIT_EASE },
  },
};
