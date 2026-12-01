import React, { useRef, useEffect, useCallback } from 'react';
import { useAppAnimations } from '../context/AnimationContext';

interface ElasticScrollProps {
  children: React.ReactNode;
  className?: string;
  contentClassName?: string;
  onScroll?: (e: React.UIEvent<HTMLDivElement>) => void;
  maxPull?: number; // max pixels of stretch at boundaries
}

/**
 * Lightweight Elastic Boundary Scroll Container:
 * - Uses passive touch listeners so Android compositor scrolling never stalls
 * - Honors reduced motion preference (skips rubber-band physics & transforms)
 * - Avoids persistent will-change/transform layers when at rest
 */
export const ElasticScroll: React.FC<ElasticScrollProps> = ({
  children,
  className = '',
  contentClassName = '',
  onScroll,
  maxPull = 64,
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const contentRef = useRef<HTMLDivElement>(null);
  const { isMotionReduced } = useAppAnimations();

  const animFrameRef = useRef<number | null>(null);
  const currentOffsetRef = useRef<number>(0);
  const velocityRef = useRef<number>(0);

  const isInteractingRef = useRef<boolean>(false);
  const startXRef = useRef<number>(0);
  const startYRef = useRef<number>(0);
  const directionLockedRef = useRef<'none' | 'vertical' | 'horizontal'>('none');
  const isRubberBandingRef = useRef<boolean>(false);

  const computeRubberBand = useCallback(
    (delta: number): number => {
      const sign = delta < 0 ? -1 : 1;
      const absDelta = Math.abs(delta);
      return sign * (maxPull * (1 - 1 / ((absDelta * 0.4) / maxPull + 1)));
    },
    [maxPull]
  );

  const stopSpring = useCallback(() => {
    if (animFrameRef.current) {
      cancelAnimationFrame(animFrameRef.current);
      animFrameRef.current = null;
    }
  }, []);

  const startSpringAnimation = useCallback(
    (initialVelocity = 0) => {
      stopSpring();

      velocityRef.current = initialVelocity;
      let lastTime = performance.now();
      const springK = 0.08;
      const damping = 0.28;

      const step = (now: number) => {
        const dt = Math.min((now - lastTime) / 16.667, 2.0);
        lastTime = now;

        const currentY = currentOffsetRef.current;
        const springForce = -springK * currentY;
        const dampingForce = -damping * velocityRef.current;
        const accel = springForce + dampingForce;

        velocityRef.current += accel * dt;
        currentOffsetRef.current += velocityRef.current * dt;

        if (Math.abs(currentOffsetRef.current) < 0.35 && Math.abs(velocityRef.current) < 0.3) {
          currentOffsetRef.current = 0;
          velocityRef.current = 0;
          if (contentRef.current) {
            contentRef.current.style.transform = '';
          }
          animFrameRef.current = null;
          return;
        }

        if (contentRef.current) {
          contentRef.current.style.transform = `translate3d(0, ${currentOffsetRef.current.toFixed(2)}px, 0)`;
        }

        animFrameRef.current = requestAnimationFrame(step);
      };

      animFrameRef.current = requestAnimationFrame(step);
    },
    [stopSpring]
  );

  useEffect(() => {
    const container = containerRef.current;
    const content = contentRef.current;
    if (!container || !content) return;

    if (isMotionReduced) {
      stopSpring();
      currentOffsetRef.current = 0;
      isRubberBandingRef.current = false;
      content.style.transform = '';
      return;
    }

    const handleTouchStart = (e: TouchEvent) => {
      if (e.touches.length !== 1) return;
      stopSpring();

      if (currentOffsetRef.current !== 0) {
        currentOffsetRef.current = 0;
        content.style.transform = '';
      }

      const touch = e.touches[0];
      isInteractingRef.current = true;
      startXRef.current = touch.clientX;
      startYRef.current = touch.clientY;
      directionLockedRef.current = 'none';
      isRubberBandingRef.current = false;
    };

    const handleTouchMove = (e: TouchEvent) => {
      if (!isInteractingRef.current || e.touches.length !== 1) return;

      const touch = e.touches[0];
      const totalDX = touch.clientX - startXRef.current;
      const totalDY = touch.clientY - startYRef.current;

      if (directionLockedRef.current === 'none') {
        const absX = Math.abs(totalDX);
        const absY = Math.abs(totalDY);
        if (absX > 6 || absY > 6) {
          directionLockedRef.current = absY >= absX ? 'vertical' : 'horizontal';
        } else {
          return;
        }
      }

      if (directionLockedRef.current !== 'vertical') return;

      const scrollTop = container.scrollTop;
      const maxScroll = Math.max(0, container.scrollHeight - container.clientHeight);

      if (scrollTop <= 0 && totalDY > 0) {
        isRubberBandingRef.current = true;
        const elasticY = computeRubberBand(totalDY);
        currentOffsetRef.current = elasticY;
        content.style.transform = `translate3d(0, ${elasticY.toFixed(2)}px, 0)`;
        return;
      }

      if (maxScroll > 15 && scrollTop >= maxScroll - 2 && totalDY < 0) {
        isRubberBandingRef.current = true;
        const elasticY = computeRubberBand(totalDY);
        currentOffsetRef.current = elasticY;
        content.style.transform = `translate3d(0, ${elasticY.toFixed(2)}px, 0)`;
        return;
      }

      if (isRubberBandingRef.current) {
        isRubberBandingRef.current = false;
        currentOffsetRef.current = 0;
        content.style.transform = '';
      }
    };

    const handleTouchEnd = () => {
      if (!isInteractingRef.current) return;
      isInteractingRef.current = false;

      if (isRubberBandingRef.current || Math.abs(currentOffsetRef.current) > 0.5) {
        isRubberBandingRef.current = false;
        startSpringAnimation(0);
      }

      directionLockedRef.current = 'none';
    };

    container.addEventListener('touchstart', handleTouchStart, { passive: true });
    container.addEventListener('touchmove', handleTouchMove, { passive: true });
    container.addEventListener('touchend', handleTouchEnd, { passive: true });
    container.addEventListener('touchcancel', handleTouchEnd, { passive: true });

    return () => {
      stopSpring();
      container.removeEventListener('touchstart', handleTouchStart);
      container.removeEventListener('touchmove', handleTouchMove);
      container.removeEventListener('touchend', handleTouchEnd);
      container.removeEventListener('touchcancel', handleTouchEnd);
      content.style.transform = '';
    };
  }, [computeRubberBand, isMotionReduced, startSpringAnimation, stopSpring]);

  return (
    <div
      ref={containerRef}
      onScroll={onScroll}
      className={`overflow-y-auto overscroll-y-contain relative no-scrollbar ${className}`}
      style={{
        WebkitOverflowScrolling: 'touch',
        touchAction: 'pan-y',
        scrollbarWidth: 'none',
        msOverflowStyle: 'none',
      }}
    >
      <div
        ref={contentRef}
        className={`w-full ${contentClassName}`}
      >
        {children}
      </div>
    </div>
  );
};
