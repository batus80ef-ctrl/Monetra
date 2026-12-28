import React, { useEffect, useMemo, useRef, useState } from 'react';
import { X, Calendar, Target, Coins, Sparkles } from 'lucide-react';
import { BillItem, GoalItem } from '../types';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency } from '../utils/format';

interface ZenAmbientModalProps {
  open: boolean;
  onClose: () => void;
  safeDaily: number;
  goal?: GoalItem | null;
  bills: BillItem[];
}

/**
 * Full-Screen Zen Ambient Focus Mode ('Z' key) over a drifting 60 FPS constellation particle canvas.
 */
export function ZenAmbientModal({
  open,
  onClose,
  safeDaily,
  goal,
  bills,
}: ZenAmbientModalProps) {
  const { privacyMode } = useTheme();
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const [clock, setClock] = useState(() => new Date());

  useEffect(() => {
    if (!open) return;
    const t = setInterval(() => setClock(new Date()), 10000);
    return () => clearInterval(t);
  }, [open]);

  // Constellation Particle Field
  useEffect(() => {
    if (!open) return;
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const nodes = Array.from({ length: 48 }, () => ({
      x: Math.random(),
      y: Math.random(),
      vx: (Math.random() - 0.5) * 0.00028,
      vy: (Math.random() - 0.5) * 0.00028,
      r: 1.2 + Math.random() * 1.8,
    }));

    let raf = 0;
    const frame = () => {
      const dpr = window.devicePixelRatio || 1;
      const w = window.innerWidth;
      const h = window.innerHeight;
      if (canvas.width !== Math.round(w * dpr) || canvas.height !== Math.round(h * dpr)) {
        canvas.width = Math.round(w * dpr);
        canvas.height = Math.round(h * dpr);
      }

      ctx.save();
      ctx.scale(dpr, dpr);
      ctx.clearRect(0, 0, w, h);

      nodes.forEach((n) => {
        n.x = (n.x + n.vx + 1) % 1;
        n.y = (n.y + n.vy + 1) % 1;
      });

      // Connections
      for (let i = 0; i < nodes.length; i++) {
        const ax = nodes[i].x * w;
        const ay = nodes[i].y * h;
        for (let j = i + 1; j < nodes.length; j++) {
          const bx = nodes[j].x * w;
          const by = nodes[j].y * h;
          const d = Math.hypot(ax - bx, ay - by);
          if (d < 155) {
            ctx.beginPath();
            ctx.moveTo(ax, ay);
            ctx.lineTo(bx, by);
            ctx.strokeStyle = `rgba(56, 189, 248, ${(1 - d / 155) * 0.16})`;
            ctx.lineWidth = 1;
            ctx.stroke();
          }
        }
      }

      // Glowing Stars
      nodes.forEach((n) => {
        ctx.beginPath();
        ctx.arc(n.x * w, n.y * h, n.r, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(186, 230, 253, 0.55)';
        ctx.fill();
      });

      ctx.restore();
      raf = requestAnimationFrame(frame);
    };

    raf = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(raf);
  }, [open]);

  const nextBill = useMemo(() => {
    const unpaid = bills.filter((b) => !b.isPaid);
    if (!unpaid.length) return null;
    return [...unpaid].sort((a, b) => a.dueDate.localeCompare(b.dueDate))[0];
  }, [bills]);

  const daysUntilNext = useMemo(() => {
    if (!nextBill) return null;
    const due = new Date(`${nextBill.dueDate}T00:00:00`);
    const now = new Date();
    const todayZero = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    return Math.round((due.getTime() - todayZero.getTime()) / (1000 * 60 * 60 * 24));
  }, [nextBill]);

  if (!open) return null;

  const pct = goal ? Math.max(0, Math.min(100, goal.completionPercent || 0)) : 0;
  const R = 48;
  const C = 2 * Math.PI * R;
  const hhmm = clock.toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' });
  const dateLabel = clock.toLocaleDateString('tr-TR', {
    weekday: 'long',
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  });

  return (
    <div className="fixed inset-0 z-[80] bg-[#040710] text-slate-50 flex flex-col justify-between p-8 overflow-hidden select-none">
      <canvas ref={canvasRef} className="pointer-events-none fixed inset-0 w-full h-full" />

      {/* Top Ambient Header */}
      <div className="relative z-10 flex items-center justify-between">
        <div className="flex items-center gap-2.5">
          <span className="w-2.5 h-2.5 rounded-full bg-emerald-400 animate-pulse" />
          <span className="text-xs font-bold uppercase tracking-[0.22em] text-sky-400">
            Monetra Zen Ambient Mode
          </span>
        </div>
        <button
          onClick={onClose}
          className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full border border-white/15 bg-white/5 hover:bg-white/10 text-xs font-semibold transition-colors"
        >
          <X size={14} />
          <span>Çıkış (ESC / Z)</span>
        </button>
      </div>

      {/* Minimalist Centerpiece Telemetry */}
      <div className="relative z-10 max-w-5xl w-full mx-auto text-center space-y-10">
        <div>
          <div className="font-display text-6xl sm:text-7xl font-extrabold tracking-tight tabular-nums bg-gradient-to-b from-white to-slate-400 bg-clip-text text-transparent">
            {hhmm}
          </div>
          <div className="text-sm text-slate-400 mt-2 capitalize">{dateLabel}</div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-3 gap-5 text-left">
          {/* Card 1: Daily Safe Limit */}
          <div className="rounded-3xl border border-white/10 bg-slate-900/55 backdrop-blur-2xl p-6 space-y-2 shadow-2xl">
            <div className="flex items-center gap-2 text-xs font-semibold text-sky-400 uppercase tracking-wider">
              <Coins size={15} /> Bugün Kalan Günlük Limit
            </div>
            <div className="font-display text-3xl font-extrabold tabular-nums text-white pt-1">
              {formatCurrency(safeDaily, privacyMode)}
            </div>
            <div className="text-xs text-slate-400">
              Planlı giderler sonrası güvenli günlük harcama payı
            </div>
          </div>

          {/* Card 2: Orbital Savings Goal Ring */}
          <div className="rounded-3xl border border-white/10 bg-slate-900/55 backdrop-blur-2xl p-6 flex items-center gap-4 shadow-2xl">
            <svg viewBox="0 0 120 120" className="w-24 h-24 shrink-0">
              <circle cx={60} cy={60} r={R} fill="none" stroke="rgba(255,255,255,0.08)" strokeWidth={9} />
              <circle
                cx={60}
                cy={60}
                r={R}
                fill="none"
                stroke="#10B981"
                strokeWidth={9}
                strokeLinecap="round"
                transform="rotate(-90 60 60)"
                strokeDasharray={`${(pct / 100) * C} ${C}`}
              />
              <text x={60} y={65} textAnchor="middle" fill="#F8FAFC" className="font-display font-extrabold text-base tabular-nums">
                %{pct.toFixed(0)}
              </text>
            </svg>
            <div className="min-w-0">
              <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-400 uppercase tracking-wider">
                <Target size={14} /> Hedef Kumbarası
              </div>
              <div className="font-bold text-sm truncate mt-1">
                {goal ? goal.name : 'Aktif Hedef Yok'}
              </div>
              {goal && (
                <div className="text-xs text-slate-400 tabular-nums mt-0.5">
                  {formatCurrency(goal.savedAmount, privacyMode)} / {formatCurrency(goal.targetAmount, privacyMode)}
                </div>
              )}
            </div>
          </div>

          {/* Card 3: Next Bill Countdown */}
          <div className="rounded-3xl border border-white/10 bg-slate-900/55 backdrop-blur-2xl p-6 space-y-2 shadow-2xl">
            <div className="flex items-center gap-2 text-xs font-semibold text-amber-400 uppercase tracking-wider">
              <Calendar size={15} /> Sıradaki Fatura Geri Sayımı
            </div>
            {nextBill ? (
              <>
                <div className="font-display text-2xl font-extrabold tabular-nums text-white pt-1">
                  {daysUntilNext !== null && daysUntilNext < 0
                    ? `${Math.abs(daysUntilNext)} gün gecikti`
                    : daysUntilNext === 0
                    ? 'Bugün son ödeme'
                    : `${daysUntilNext} gün kaldı`}
                </div>
                <div className="text-xs text-slate-300 truncate">
                  {nextBill.title} •{' '}
                  <strong className="text-amber-300 tabular-nums">
                    {formatCurrency(nextBill.amount, privacyMode)}
                  </strong>
                </div>
              </>
            ) : (
              <div className="text-sm font-semibold text-emerald-400 pt-2">
                Bekleyen fatura yok, tüm ödemeler tamamlandı!
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Bottom Subtle Tip */}
      <div className="relative z-10 text-center text-xs text-slate-500 flex items-center justify-center gap-2">
        <Sparkles size={13} className="text-sky-400" />
        <span>Kısayollar: <strong>Z</strong> Zen Modu • <strong>Ctrl+K</strong> Komut Çubuğu • <strong>ESC</strong> Çıkış</span>
      </div>
    </div>
  );
}
