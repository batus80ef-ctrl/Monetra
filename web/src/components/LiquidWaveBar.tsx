import React, { useId } from 'react';
import { useTheme } from '../context/ThemeContext';

interface LiquidWaveBarProps {
  percent: number;
  color: string;
  height?: number;
  thresholdPct?: number;
  labelLeft?: string;
  labelRight?: string;
}

/**
 * Animated SVG liquid wave progress indicator for Budget Usage & Savings Goals.
 */
export function LiquidWaveBar({
  percent,
  color,
  height = 24,
  thresholdPct,
  labelLeft,
  labelRight,
}: LiquidWaveBarProps) {
  const { isDark } = useTheme();
  const uid = useId().replace(/:/g, '');
  const clamped = Math.max(2, Math.min(100, Number.isFinite(percent) ? percent : 0));

  return (
    <div
      className={`relative w-full rounded-xl overflow-hidden border ${
        isDark ? 'bg-slate-950/70 border-white/10' : 'bg-slate-100/90 border-slate-200'
      }`}
      style={{ height }}
    >
      {/* Animated Liquid Fill Container */}
      <div
        className="absolute inset-y-0 left-0 overflow-hidden transition-all duration-700 ease-out"
        style={{ width: `${clamped}%` }}
      >
        <div
          className="w-full h-full opacity-90"
          style={{
            background: `linear-gradient(90deg, ${color}BB, ${color})`,
          }}
        />
        {/* Animated SVG Wave Edge on the Right / Top Surface */}
        <svg
          viewBox="0 0 200 24"
          preserveAspectRatio="none"
          className="absolute inset-0 w-[200%] h-full animate-liquid-wave opacity-45"
        >
          <defs>
            <linearGradient id={`lw-${uid}`} x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#FFFFFF" stopOpacity="0.65" />
              <stop offset="50%" stopColor="#FFFFFF" stopOpacity="0.15" />
              <stop offset="100%" stopColor="#FFFFFF" stopOpacity="0.65" />
            </linearGradient>
          </defs>
          <path
            d="M0,10 Q25,2 50,10 T100,10 T150,10 T200,10 L200,24 L0,24 Z"
            fill={`url(#lw-${uid})`}
          />
        </svg>
      </div>

      {/* Optional Threshold Marker (e.g. %80) */}
      {thresholdPct != null && (
        <span
          title={`%${thresholdPct} Uyarı Eşiği`}
          className="absolute top-0 bottom-0 w-0.5 bg-white/85 z-10 shadow"
          style={{ left: `${thresholdPct}%` }}
        />
      )}

      {/* Crisp Overlaid Micro-Labels */}
      {(labelLeft || labelRight) && (
        <div className="relative z-10 h-full px-2.5 flex items-center justify-between text-[10.5px] font-bold tabular-nums pointer-events-none">
          <span className={isDark ? 'text-white drop-shadow' : 'text-slate-900'}>
            {labelLeft}
          </span>
          <span className={isDark ? 'text-white/90 drop-shadow' : 'text-slate-800'}>
            {labelRight}
          </span>
        </div>
      )}
    </div>
  );
}
