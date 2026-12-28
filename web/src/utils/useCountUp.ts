import { useEffect, useState } from 'react';

/**
 * Smooth cubic-out count-up animation for financial KPI metrics.
 */
export function useCountUp(target: number, triggerKey: string | number = 0, durationMs = 680): number {
  const [value, setValue] = useState<number>(target);

  useEffect(() => {
    let raf = 0;
    const end = Number.isFinite(target) ? target : 0;
    const start = 0;
    const t0 = performance.now();

    const step = (now: number) => {
      const elapsed = now - t0;
      const progress = Math.min(1, elapsed / durationMs);
      const eased = 1 - Math.pow(1 - progress, 3);
      setValue(start + (end - start) * eased);
      if (progress < 1) {
        raf = requestAnimationFrame(step);
      } else {
        setValue(end);
      }
    };

    raf = requestAnimationFrame(step);
    return () => cancelAnimationFrame(raf);
  }, [target, triggerKey, durationMs]);

  return value;
}
