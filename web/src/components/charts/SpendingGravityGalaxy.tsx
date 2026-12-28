import React, { useEffect, useRef, useState } from 'react';
import { Orbit, Pause, Play, RotateCcw } from 'lucide-react';
import { DonutSlice } from '../../types';
import { useTheme } from '../../context/ThemeContext';
import { formatCompactCurrency, formatCurrency, formatPercent } from '../../utils/format';
import { GlassCard } from '../GlassCard';
import { CategoryIcon } from '../CategoryIcon';

interface SpendingGravityGalaxyProps {
  slices: DonutSlice[];
  monthlyIncome: number;
}

interface PlanetNode {
  slice: DonutSlice;
  orbitRx: number;
  orbitRy: number;
  baseAngle: number;
  speed: number;
  radius: number;
  x: number;
  y: number;
}

function hexToRgba(hex: string, alpha: number): string {
  const clean = (hex || '#38BDF8').replace('#', '');
  const full = clean.length === 3 ? clean.split('').map((c) => c + c).join('') : clean;
  const r = parseInt(full.slice(0, 2), 16) || 56;
  const g = parseInt(full.slice(2, 4), 16) || 189;
  const b = parseInt(full.slice(4, 6), 16) || 248;
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

/**
 * Interactive 60 FPS HTML5 Canvas "Spending Gravity Galaxy" visualization.
 * Monthly Income sits at the luminous center while expense categories orbit with mass-proportional radii & particle streams.
 */
export function SpendingGravityGalaxy({ slices, monthlyIncome }: SpendingGravityGalaxyProps) {
  const { isDark, privacyMode } = useTheme();
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const planetsRef = useRef<PlanetNode[]>([]);
  const [selectedCat, setSelectedCat] = useState<string | null>(null);
  const [hoveredCat, setHoveredCat] = useState<string | null>(null);
  const [paused, setPaused] = useState(false);

  const activeSlices = slices.filter((s) => s.amount > 0);
  const selectedSlice =
    activeSlices.find((s) => s.category === selectedCat) ||
    activeSlices.find((s) => s.category === hoveredCat) ||
    activeSlices[0] ||
    null;

  useEffect(() => {
    const maxAmt = Math.max(1, ...activeSlices.map((s) => s.amount));
    // Place largest planets (e.g. Kira at idx=0) on outer rings so their labels never collide with central income core
    planetsRef.current = activeSlices.map((s, idx) => {
      const ratio = s.amount / maxAmt;
      const outerFrac = (activeSlices.length - idx) / Math.max(1, activeSlices.length);
      return {
        slice: s,
        orbitRx: 128 + outerFrac * 116,
        orbitRy: 84 + outerFrac * 56,
        baseAngle: idx * 1.18 + 0.35,
        speed: (0.24 + (1 - outerFrac) * 0.24) * (idx % 2 === 0 ? 1 : -1),
        radius: 11 + Math.sqrt(ratio) * 18,
        x: 0,
        y: 0,
      };
    });
  }, [slices]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let raf = 0;
    let simTime = 0;
    let lastTs = performance.now();

    const particles = Array.from({ length: 28 }, (_, i) => ({
      planetIdx: i % Math.max(1, activeSlices.length),
      phase: (i * 0.17) % 1,
      speed: 0.28 + (i % 5) * 0.07,
    }));

    const draw = (now: number) => {
      const dt = Math.min(0.05, (now - lastTs) / 1000);
      lastTs = now;
      if (!paused) simTime += dt;

      const dpr = window.devicePixelRatio || 1;
      const cssW = canvas.clientWidth || 560;
      const cssH = canvas.clientHeight || 310;
      if (canvas.width !== Math.round(cssW * dpr) || canvas.height !== Math.round(cssH * dpr)) {
        canvas.width = Math.round(cssW * dpr);
        canvas.height = Math.round(cssH * dpr);
      }

      ctx.save();
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, cssW, cssH);

      const cx = cssW / 2;
      const cy = cssH / 2;
      const scaleFit = Math.min(cssW / 560, cssH / 410, 1.02);

      // Subtle Galactic Nebula Backdrop
      const bgGlow = ctx.createRadialGradient(cx, cy, 10, cx, cy, Math.max(cssW, cssH) * 0.55);
      bgGlow.addColorStop(0, isDark ? 'rgba(16, 185, 129, 0.14)' : 'rgba(14, 165, 233, 0.10)');
      bgGlow.addColorStop(0.55, isDark ? 'rgba(56, 189, 248, 0.05)' : 'rgba(59, 130, 246, 0.04)');
      bgGlow.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = bgGlow;
      ctx.fillRect(0, 0, cssW, cssH);

      const planets = planetsRef.current;

      // 1. Orbital Rings & Gravity Tether Paths
      planets.forEach((p) => {
        const isFocus =
          selectedCat === p.slice.category || hoveredCat === p.slice.category;
        const rx = p.orbitRx * scaleFit;
        const ry = p.orbitRy * scaleFit;

        ctx.beginPath();
        ctx.ellipse(cx, cy, rx, ry, 0, 0, Math.PI * 2);
        ctx.strokeStyle = isFocus
          ? hexToRgba(p.slice.color, 0.58)
          : isDark
          ? 'rgba(148, 163, 184, 0.14)'
          : 'rgba(100, 116, 139, 0.18)';
        ctx.lineWidth = isFocus ? 1.8 : 1;
        ctx.setLineDash(isFocus ? [] : [4, 5]);
        ctx.stroke();
        ctx.setLineDash([]);

        const ang = p.baseAngle + simTime * p.speed;
        p.x = cx + rx * Math.cos(ang);
        p.y = cy + ry * Math.sin(ang);
      });

      // 2. Flowing Energy Particle Streams (Core <-> Planets)
      if (planets.length > 0) {
        particles.forEach((pt) => {
          if (!paused) pt.phase = (pt.phase + dt * pt.speed) % 1;
          const p = planets[pt.planetIdx % planets.length];
          if (!p) return;
          const t = pt.phase;
          const px = cx + (p.x - cx) * t;
          const py = cy + (p.y - cy) * t;

          ctx.beginPath();
          ctx.arc(px, py, 2.2, 0, Math.PI * 2);
          ctx.fillStyle = hexToRgba(p.slice.color, 0.78 * (1 - Math.abs(t - 0.5) * 1.4));
          ctx.fill();
        });
      }

      // 3. Central Luminous Income Core
      const pulse = 1 + Math.sin(now * 0.0025) * 0.06;
      const coreR = 30 * scaleFit * pulse;
      const coreHalo = ctx.createRadialGradient(cx, cy, coreR * 0.3, cx, cy, coreR * 2.1);
      coreHalo.addColorStop(0, 'rgba(16, 185, 129, 0.55)');
      coreHalo.addColorStop(1, 'rgba(16, 185, 129, 0)');
      ctx.fillStyle = coreHalo;
      ctx.beginPath();
      ctx.arc(cx, cy, coreR * 2.1, 0, Math.PI * 2);
      ctx.fill();

      const coreGrad = ctx.createRadialGradient(cx - 6, cy - 6, 4, cx, cy, coreR);
      coreGrad.addColorStop(0, '#6EE7B7');
      coreGrad.addColorStop(0.6, '#10B981');
      coreGrad.addColorStop(1, '#047857');
      ctx.beginPath();
      ctx.arc(cx, cy, coreR, 0, Math.PI * 2);
      ctx.fillStyle = coreGrad;
      ctx.fill();
      ctx.strokeStyle = 'rgba(255,255,255,0.45)';
      ctx.lineWidth = 1.4;
      ctx.stroke();

      ctx.textAlign = 'center';
      ctx.fillStyle = '#FFFFFF';
      ctx.font = '700 10px Inter, system-ui, sans-serif';
      ctx.fillText('AYLIK GELİR', cx, cy - 3);
      ctx.font = '800 11px Inter, system-ui, sans-serif';
      ctx.fillText(formatCompactCurrency(monthlyIncome, privacyMode), cx, cy + 12);

      // 4. Category Planets (sorted by y for depth)
      const sorted = [...planets].sort((a, b) => a.y - b.y);
      sorted.forEach((p) => {
        const isSel = selectedCat === p.slice.category;
        const isHov = hoveredCat === p.slice.category;
        const r = p.radius * scaleFit * (isSel || isHov ? 1.15 : 1);

        // Glow Aura
        const pHalo = ctx.createRadialGradient(p.x, p.y, r * 0.4, p.x, p.y, r * 1.9);
        pHalo.addColorStop(0, hexToRgba(p.slice.color, isSel || isHov ? 0.55 : 0.3));
        pHalo.addColorStop(1, hexToRgba(p.slice.color, 0));
        ctx.fillStyle = pHalo;
        ctx.beginPath();
        ctx.arc(p.x, p.y, r * 1.9, 0, Math.PI * 2);
        ctx.fill();

        // 3D Shaded Planet Sphere
        const sphere = ctx.createRadialGradient(p.x - r * 0.35, p.y - r * 0.35, r * 0.1, p.x, p.y, r);
        sphere.addColorStop(0, '#FFFFFF');
        sphere.addColorStop(0.28, p.slice.color);
        sphere.addColorStop(1, hexToRgba(p.slice.color, 0.78));
        ctx.beginPath();
        ctx.arc(p.x, p.y, r, 0, Math.PI * 2);
        ctx.fillStyle = sphere;
        ctx.fill();

        if (isSel || isHov) {
          ctx.strokeStyle = '#FFFFFF';
          ctx.lineWidth = 2;
          ctx.stroke();
        }

        // Crisp Planet Label (placed safely so it never collides with central AYLIK GELİR sphere)
        ctx.fillStyle = isDark ? '#F8FAFC' : '#0F172A';
        ctx.font = `${isSel ? '700' : '600'} 10.5px Inter, system-ui, sans-serif`;
        const nearCoreAbove =
          Math.abs(p.x - cx) < coreR + 48 && p.y < cy && p.y + r + 15 > cy - coreR - 8;
        const labelY = nearCoreAbove ? Math.max(14, p.y - r - 8) : Math.min(cssH - 6, p.y + r + 13);
        ctx.fillText(p.slice.displayName, p.x, labelY);
      });

      ctx.restore();
      raf = requestAnimationFrame(draw);
    };

    raf = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(raf);
  }, [activeSlices, monthlyIncome, isDark, privacyMode, paused, selectedCat, hoveredCat]);

  const pickPlanetAt = (clientX: number, clientY: number): string | null => {
    const canvas = canvasRef.current;
    if (!canvas) return null;
    const rect = canvas.getBoundingClientRect();
    const mx = clientX - rect.left;
    const my = clientY - rect.top;
    for (const p of planetsRef.current) {
      const dist = Math.hypot(mx - p.x, my - p.y);
      if (dist <= p.radius + 10) {
        return p.slice.category;
      }
    }
    return null;
  };

  return (
    <GlassCard padding="pt-5 px-5 pb-5">
      <div className="flex flex-wrap items-center justify-between gap-2 mb-3.5 leading-normal">
        <div>
          <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
            <Orbit size={16} className="text-cyan-400" />
            <span>Harcama Yerçekimi Galaksisi (Etkileşimli HTML5 Canvas)</span>
          </div>
          <div className="text-[12px] text-slate-400 mt-0.5">
            Merkezdeki Aylık Gelir etrafında kütlesiyle orantılı yörüngeye oturan harcama kategorileri • Odaklamak için bir gezegene tıklayın
          </div>
        </div>
        <div className="flex items-center gap-1.5">
          {selectedCat && (
            <button
              onClick={() => setSelectedCat(null)}
              className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-xl border text-[11px] font-semibold ${
                isDark ? 'border-white/10 hover:bg-white/10 text-slate-300' : 'border-slate-200 hover:bg-slate-100 text-slate-700'
              }`}
            >
              <RotateCcw size={12} /> Sıfırla
            </button>
          )}
          <button
            onClick={() => setPaused((p) => !p)}
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-xl border text-[11px] font-semibold ${
              isDark ? 'border-white/10 hover:bg-white/10 text-slate-300' : 'border-slate-200 hover:bg-slate-100 text-slate-700'
            }`}
          >
            {paused ? <Play size={12} /> : <Pause size={12} />}
            <span>{paused ? 'Yörüngeyi Oynat' : 'Duraklat'}</span>
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-center">
        {/* Interactive Canvas */}
        <div
          className={`lg:col-span-8 rounded-2xl border overflow-hidden relative ${
            isDark ? 'bg-[#050811]/90 border-white/10' : 'bg-slate-50/90 border-slate-200'
          }`}
        >
          <canvas
            ref={canvasRef}
            onMouseMove={(e) => setHoveredCat(pickPlanetAt(e.clientX, e.clientY))}
            onMouseLeave={() => setHoveredCat(null)}
            onClick={(e) => {
              const hit = pickPlanetAt(e.clientX, e.clientY);
              setSelectedCat(hit);
            }}
            className={`w-full h-[352px] block ${hoveredCat ? 'cursor-pointer' : 'cursor-default'}`}
          />

          {/* Quick Planet Selector Strip */}
          <div className="px-3 pb-2.5 flex flex-wrap gap-1.5">
            {activeSlices.map((s) => {
              const isAct = selectedSlice?.category === s.category;
              return (
                <button
                  key={s.category}
                  onClick={() => setSelectedCat(s.category)}
                  className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-semibold border transition-all ${
                    isAct
                      ? 'bg-sky-500/20 border-sky-400/45 text-sky-400'
                      : isDark
                      ? 'bg-white/[0.04] border-white/10 text-slate-400 hover:text-slate-200'
                      : 'bg-white border-slate-200 text-slate-600'
                  }`}
                >
                  <span className="w-2 h-2 rounded-full" style={{ backgroundColor: s.color }} />
                  <span>{s.displayName}</span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Focused Planet Details Inspector */}
        <div className="lg:col-span-4">
          {selectedSlice ? (
            <div
              className={`p-5 rounded-2xl border space-y-3.5 ${
                isDark ? 'bg-slate-950/65 border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2.5">
                  <CategoryIcon category={selectedSlice.category} color={selectedSlice.color} size={18} />
                  <div>
                    <div className="text-[11px] uppercase tracking-wider text-slate-400 font-bold">
                      Odak Gezegen
                    </div>
                    <div className="font-display text-base font-extrabold">{selectedSlice.displayName}</div>
                  </div>
                </div>
                <span
                  className="px-2.5 py-0.5 rounded-full text-xs font-bold tabular-nums border"
                  style={{
                    backgroundColor: `${selectedSlice.color}1F`,
                    borderColor: `${selectedSlice.color}45`,
                    color: selectedSlice.color,
                  }}
                >
                  {formatPercent(selectedSlice.percent)}
                </span>
              </div>

              <div className="space-y-2 text-[12.5px]">
                <div className="flex justify-between">
                  <span className="text-slate-400">Dönem Harcaması</span>
                  <strong className="tabular-nums text-sky-400">
                    {formatCurrency(selectedSlice.amount, privacyMode)}
                  </strong>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Aylık Bütçe Limiti</span>
                  <strong className="tabular-nums">
                    {formatCurrency(selectedSlice.limit, privacyMode)}
                  </strong>
                </div>
                <div className="flex justify-between">
                  <span className="text-slate-400">Gelire Oranı</span>
                  <strong className="tabular-nums text-emerald-400">
                    {monthlyIncome > 0
                      ? formatPercent((selectedSlice.amount / monthlyIncome) * 100)
                      : '%0,0'}
                  </strong>
                </div>
              </div>

              {selectedSlice.limit > 0 && (
                <div>
                  <div className="text-[11px] text-slate-400 mb-1 flex justify-between tabular-nums">
                    <span>Limit Doluluğu</span>
                    <span>{formatPercent((selectedSlice.amount / selectedSlice.limit) * 100)}</span>
                  </div>
                  <div className={`h-2 rounded-full overflow-hidden ${isDark ? 'bg-white/10' : 'bg-slate-200'}`}>
                    <div
                      className="h-full rounded-full transition-all duration-300"
                      style={{
                        width: `${Math.min(100, (selectedSlice.amount / selectedSlice.limit) * 100)}%`,
                        backgroundColor: selectedSlice.color,
                      }}
                    />
                  </div>
                </div>
              )}
            </div>
          ) : (
            <div className="text-xs text-slate-400 p-4">Görüntülenecek kategori yok.</div>
          )}
        </div>
      </div>
    </GlassCard>
  );
}
