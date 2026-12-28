import React, { useRef, useState } from 'react';
import { useTheme } from '../context/ThemeContext';

interface SpatialGlassCardProps extends React.HTMLAttributes<HTMLDivElement> {
  padding?: string;
  maxTiltDeg?: number;
}

/**
 * Spatial 3D tilt glass card with diagonal specular sheen & radial pointer spotlight.
 */
export function SpatialGlassCard({
  padding = 'p-5',
  maxTiltDeg = 3.5,
  className = '',
  style,
  children,
  onMouseMove,
  onMouseLeave,
  ...rest
}: SpatialGlassCardProps) {
  const { isDark } = useTheme();
  const cardRef = useRef<HTMLDivElement | null>(null);
  const [motion, setMotion] = useState({
    rx: 0,
    ry: 0,
    mx: 50,
    my: 50,
    px: 0,
    py: 0,
    active: false,
  });

  const handleMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (cardRef.current) {
      const r = cardRef.current.getBoundingClientRect();
      const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)));
      const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)));
      const ry = (nx - 0.5) * 2 * maxTiltDeg;
      const rx = -(ny - 0.5) * 2 * maxTiltDeg;
      setMotion({
        rx,
        ry,
        mx: nx * 100,
        my: ny * 100,
        px: e.clientX - r.left,
        py: e.clientY - r.top,
        active: true,
      });
    }
    if (onMouseMove) onMouseMove(e);
  };

  const handleLeave = (e: React.MouseEvent<HTMLDivElement>) => {
    setMotion((prev) => ({ ...prev, rx: 0, ry: 0, active: false }));
    if (onMouseLeave) onMouseLeave(e);
  };

  return (
    <div
      ref={cardRef}
      {...rest}
      onMouseMove={handleMove}
      onMouseLeave={handleLeave}
      style={{
        ...style,
        transform: motion.active
          ? `perspective(920px) rotateX(${motion.rx.toFixed(2)}deg) rotateY(${motion.ry.toFixed(2)}deg) translateY(-2px)`
          : 'perspective(920px) rotateX(0deg) rotateY(0deg) translateY(0px)',
        transition: motion.active
          ? 'transform 90ms ease-out, box-shadow 200ms ease, border-color 200ms ease'
          : 'transform 380ms cubic-bezier(0.22, 1, 0.36, 1), box-shadow 250ms ease, border-color 250ms ease',
      }}
      className={[
        'relative rounded-2xl border backdrop-blur-2xl overflow-hidden will-change-transform',
        padding,
        isDark
          ? 'bg-slate-900/65 border-white/10 shadow-[0_16px_44px_-14px_rgba(0,0,0,0.82)] hover:border-cyan-400/30 hover:shadow-[0_22px_54px_-12px_rgba(6,182,212,0.22)]'
          : 'bg-white/85 border-slate-200/90 shadow-sm hover:border-blue-300/80 hover:shadow-md',
        className,
      ].join(' ')}
    >
      {/* Pointer-Tracked Radial Spotlight */}
      <div
        className="pointer-events-none absolute inset-0 transition-opacity duration-300"
        style={{
          opacity: motion.active ? 1 : 0,
          background: `radial-gradient(280px circle at ${motion.px}px ${motion.py}px, ${
            isDark ? 'rgba(56, 189, 248, 0.14)' : 'rgba(37, 99, 235, 0.08)'
          }, transparent 72%)`,
        }}
      />

      {/* Diagonal Specular Sheen */}
      <div
        className="pointer-events-none absolute inset-0 transition-opacity duration-300"
        style={{
          opacity: motion.active ? (isDark ? 0.18 : 0.28) : 0,
          background: `linear-gradient(125deg, transparent 22%, rgba(255,255,255,0.55) ${Math.round(
            35 + motion.mx * 0.28
          )}%, transparent 72%)`,
        }}
      />

      {/* Crisp Top Glass Edge */}
      <div
        className={`pointer-events-none absolute inset-x-5 top-0 h-px bg-gradient-to-r from-transparent ${
          isDark ? 'via-cyan-200/30' : 'via-white'
        } to-transparent`}
      />

      <div className="relative z-10 h-full">{children}</div>
    </div>
  );
}
