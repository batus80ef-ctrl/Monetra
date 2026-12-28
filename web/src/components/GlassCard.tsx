import React, { useRef, useState } from 'react';
import { useTheme } from '../context/ThemeContext';

interface GlassCardProps extends React.HTMLAttributes<HTMLDivElement> {
  hoverable?: boolean;
  spotlight?: boolean;
  padding?: string;
}

export function GlassCard({
  hoverable = false,
  spotlight = true,
  padding = 'p-5',
  className = '',
  children,
  onMouseMove,
  onMouseLeave,
  ...rest
}: GlassCardProps) {
  const { isDark } = useTheme();
  const cardRef = useRef<HTMLDivElement | null>(null);
  const [spot, setSpot] = useState<{ x: number; y: number; active: boolean }>({
    x: 0,
    y: 0,
    active: false,
  });

  const handleMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (spotlight && cardRef.current) {
      const rect = cardRef.current.getBoundingClientRect();
      setSpot({
        x: e.clientX - rect.left,
        y: e.clientY - rect.top,
        active: true,
      });
    }
    if (onMouseMove) onMouseMove(e);
  };

  const handleLeave = (e: React.MouseEvent<HTMLDivElement>) => {
    if (spotlight) {
      setSpot((prev) => ({ ...prev, active: false }));
    }
    if (onMouseLeave) onMouseLeave(e);
  };

  return (
    <div
      ref={cardRef}
      {...rest}
      onMouseMove={handleMove}
      onMouseLeave={handleLeave}
      className={[
        'relative rounded-2xl border backdrop-blur-xl transition-all duration-200 overflow-hidden',
        padding,
        isDark
          ? 'bg-slate-900/65 border-white/10 shadow-[0_14px_40px_-14px_rgba(0,0,0,0.72)]'
          : 'bg-white/85 border-slate-200/85 shadow-sm',
        hoverable
          ? isDark
            ? 'hover:bg-slate-900/80 hover:border-white/20 hover:-translate-y-0.5 hover:shadow-[0_18px_46px_-12px_rgba(14,165,233,0.18)]'
            : 'hover:bg-white/95 hover:border-slate-300/90 hover:shadow-md hover:-translate-y-0.5'
          : '',
        className,
      ].join(' ')}
    >
      {/* Interactive Mouse-Tracking Radial Spotlight */}
      {spotlight && (
        <div
          className="pointer-events-none absolute inset-0 transition-opacity duration-300"
          style={{
            opacity: spot.active ? 1 : 0,
            background: `radial-gradient(280px circle at ${spot.x}px ${spot.y}px, ${
              isDark ? 'rgba(56, 189, 248, 0.12)' : 'rgba(37, 99, 235, 0.065)'
            }, transparent 72%)`,
          }}
        />
      )}

      {/* Subtle Top Specular Glass Edge */}
      <div
        className={`pointer-events-none absolute inset-x-5 top-0 h-px bg-gradient-to-r from-transparent ${
          isDark ? 'via-white/20' : 'via-white'
        } to-transparent`}
      />

      <div className="relative z-10">{children}</div>
    </div>
  );
}
