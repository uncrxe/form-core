import React, { createContext, useContext, useState, useEffect, useCallback, useMemo, useRef } from 'react';
import { MotionConfig } from 'motion/react';
import {
  ANDROID_EASING,
  ANIMATION_DURATIONS,
  androidTapFeedback,
  androidCardTap,
  modalBackdropVariants,
  modalDialogVariants,
  bottomSheetVariants,
  tabContentVariants,
  staggerListContainer,
  staggerListItem,
} from '../utils/animations';
import { safeGetRaw, safeSetItem } from '../services/migrations';
import { StorageService } from '../services/storage';

interface AnimationContextValue {
  isMotionReduced: boolean;
  toggleReducedMotion: () => void;
  setReducedMotion: (reduced: boolean) => void;
  durations: typeof ANIMATION_DURATIONS;
  easings: typeof ANDROID_EASING;
  variants: {
    tap: typeof androidTapFeedback;
    cardTap: typeof androidCardTap;
    modalBackdrop: typeof modalBackdropVariants;
    modalDialog: typeof modalDialogVariants;
    bottomSheet: typeof bottomSheetVariants;
    tabContent: typeof tabContentVariants;
    staggerContainer: typeof staggerListContainer;
    staggerItem: typeof staggerListItem;
  };
}

const AnimationContext = createContext<AnimationContextValue | null>(null);

function readInitialUserReducedMotion(): boolean {
  if (typeof window === 'undefined') return false;
  try {
    if (StorageService.getSettings().reducedMotion) return true;
  } catch {
    // Ignore early read failure
  }
  return safeGetRaw('form_reduced_motion') === 'true';
}

function readOsReducedMotion(): boolean {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false;
  }
  try {
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  } catch {
    return false;
  }
}

export const AnimationProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [userReduced, setUserReduced] = useState<boolean>(readInitialUserReducedMotion);
  const [osReduced, setOsReduced] = useState<boolean>(readOsReducedMotion);
  const prevSettingsReducedRef = useRef<boolean | null>(null);

  const isMotionReduced = userReduced || osReduced;

  // Listen for OS prefers-reduced-motion changes
  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return;
    const mq = window.matchMedia('(prefers-reduced-motion: reduce)');
    const handleChange = (e: MediaQueryListEvent) => {
      setOsReduced(e.matches);
    };
    setOsReduced(mq.matches);
    if (typeof mq.addEventListener === 'function') {
      mq.addEventListener('change', handleChange);
      return () => mq.removeEventListener('change', handleChange);
    }
    return undefined;
  }, []);

  // Subscribe to StorageService settings changes (e.g. SettingsModal or JSON import)
  useEffect(() => {
    try {
      prevSettingsReducedRef.current = StorageService.getSettings().reducedMotion;
    } catch {
      prevSettingsReducedRef.current = false;
    }
    const unsubscribe = StorageService.subscribe(() => {
      try {
        const nextSetting = StorageService.getSettings().reducedMotion;
        if (nextSetting !== prevSettingsReducedRef.current) {
          prevSettingsReducedRef.current = nextSetting;
          setUserReduced(nextSetting);
          safeSetItem('form_reduced_motion', String(nextSetting));
        }
      } catch {
        // Ignore storage read errors in restricted frames
      }
    });
    return () => unsubscribe();
  }, []);

  // Keep form_reduced_motion & root DOM class synchronized
  useEffect(() => {
    safeSetItem('form_reduced_motion', String(userReduced));
  }, [userReduced]);

  useEffect(() => {
    if (typeof document !== 'undefined' && document.documentElement) {
      document.documentElement.classList.toggle('reduce-motion', isMotionReduced);
    }
  }, [isMotionReduced]);

  const setReducedMotion = useCallback((reduced: boolean) => {
    prevSettingsReducedRef.current = reduced;
    setUserReduced(reduced);
    safeSetItem('form_reduced_motion', String(reduced));
  }, []);

  const toggleReducedMotion = useCallback(() => {
    setUserReduced((prev) => {
      const next = !prev;
      prevSettingsReducedRef.current = next;
      safeSetItem('form_reduced_motion', String(next));
      return next;
    });
  }, []);

  const value = useMemo<AnimationContextValue>(
    () => ({
      isMotionReduced,
      toggleReducedMotion,
      setReducedMotion,
      durations: ANIMATION_DURATIONS,
      easings: ANDROID_EASING,
      variants: {
        tap: androidTapFeedback,
        cardTap: androidCardTap,
        modalBackdrop: modalBackdropVariants,
        modalDialog: modalDialogVariants,
        bottomSheet: bottomSheetVariants,
        tabContent: tabContentVariants,
        staggerContainer: staggerListContainer,
        staggerItem: staggerListItem,
      },
    }),
    [isMotionReduced, toggleReducedMotion, setReducedMotion]
  );

  return (
    <AnimationContext.Provider value={value}>
      <MotionConfig reducedMotion={isMotionReduced ? 'always' : 'user'}>
        {children}
      </MotionConfig>
    </AnimationContext.Provider>
  );
};

export const useAppAnimations = (): AnimationContextValue => {
  const ctx = useContext(AnimationContext);
  if (!ctx) {
    return {
      isMotionReduced: false,
      toggleReducedMotion: () => {},
      setReducedMotion: () => {},
      durations: ANIMATION_DURATIONS,
      easings: ANDROID_EASING,
      variants: {
        tap: androidTapFeedback,
        cardTap: androidCardTap,
        modalBackdrop: modalBackdropVariants,
        modalDialog: modalDialogVariants,
        bottomSheet: bottomSheetVariants,
        tabContent: tabContentVariants,
        staggerContainer: staggerListContainer,
        staggerItem: staggerListItem,
      },
    };
  }
  return ctx;
};
