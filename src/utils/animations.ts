/**
 * Centralized Animation Presets for FORM Core
 * Restrained iOS-inspired motion system: crisp deceleration, subtle scale, zero visual clutter.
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
  instant: 0.1,
  fast: 0.16,
  normal: 0.22,
  sheet: 0.28,
  smooth: 0.34,
};

export const IOS_SPRING_SNAPPY = {
  type: 'spring' as const,
  stiffness: 460,
  damping: 34,
  mass: 0.85,
};

export const IOS_SPRING_PILL = {
  type: 'spring' as const,
  stiffness: 500,
  damping: 36,
  mass: 0.75,
};

export const IOS_SPRING_SHEET = {
  type: 'spring' as const,
  stiffness: 360,
  damping: 32,
  mass: 0.9,
};

export const androidTapFeedback = {
  scale: 0.965,
  transition: { duration: ANIMATION_DURATIONS.instant, ease: IOS_EASE },
};

export const androidCardTap = {
  scale: 0.985,
  transition: { duration: 0.12, ease: IOS_EASE },
};

export const tabContentVariants = {
  initial: { opacity: 0, y: 6 },
  animate: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.2, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -4,
    transition: { duration: 0.11, ease: EXIT_EASE },
  },
};

export const subTabVariants = {
  initial: { opacity: 0, y: 5 },
  animate: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.18, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -3,
    transition: { duration: 0.1, ease: EXIT_EASE },
  },
};

export const modalBackdropVariants = {
  initial: { opacity: 0 },
  animate: {
    opacity: 1,
    transition: { duration: 0.18, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    transition: { duration: 0.14, ease: EXIT_EASE },
  },
};

export const modalDialogVariants = {
  initial: { opacity: 0, scale: 0.96, y: 10 },
  animate: {
    opacity: 1,
    scale: 1,
    y: 0,
    transition: IOS_SPRING_SHEET,
  },
  exit: {
    opacity: 0,
    scale: 0.97,
    y: 6,
    transition: { duration: 0.13, ease: EXIT_EASE },
  },
};

export const bottomSheetVariants = {
  initial: { y: 28, opacity: 0 },
  animate: {
    y: 0,
    opacity: 1,
    transition: IOS_SPRING_SHEET,
  },
  exit: {
    y: 20,
    opacity: 0,
    transition: { duration: 0.14, ease: EXIT_EASE },
  },
};

export const expandCollapseVariants = {
  initial: { opacity: 0, height: 0 },
  animate: {
    opacity: 1,
    height: 'auto',
    transition: { duration: 0.22, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    height: 0,
    transition: { duration: 0.16, ease: EXIT_EASE },
  },
};

export const toastVariants = {
  initial: { opacity: 0, y: -8, scale: 0.98 },
  animate: {
    opacity: 1,
    y: 0,
    scale: 1,
    transition: { duration: 0.2, ease: IOS_EASE },
  },
  exit: {
    opacity: 0,
    y: -6,
    scale: 0.98,
    transition: { duration: 0.13, ease: EXIT_EASE },
  },
};

export const staggerListContainer = {
  hidden: { opacity: 0 },
  show: {
    opacity: 1,
    transition: { staggerChildren: 0.035, delayChildren: 0.02 },
  },
};

export const staggerListItem = {
  hidden: { opacity: 0, y: 8 },
  show: {
    opacity: 1,
    y: 0,
    transition: { duration: ANIMATION_DURATIONS.normal, ease: IOS_EASE },
  },
};

export const checkmarkPopVariants = {
  initial: { scale: 0.7, opacity: 0 },
  animate: {
    scale: 1,
    opacity: 1,
    transition: IOS_SPRING_SNAPPY,
  },
  exit: {
    scale: 0.75,
    opacity: 0,
    transition: { duration: ANIMATION_DURATIONS.instant, ease: EXIT_EASE },
  },
};
