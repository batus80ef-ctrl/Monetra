import React, { useRef, useState } from 'react';
import { RotateCw } from 'lucide-react';
import { AccountItem, SubscriptionItem } from '../types';
import { formatCurrency } from '../utils/format';

interface HolographicCreditCardProps {
  acc: AccountItem;
  privacyMode: boolean;
  subscriptions: SubscriptionItem[];
}

/**
 * 3D Holographic Flippable Bank Card with prismatic foil shimmer & click-to-flip installment breakdown.
 */
export function HolographicCreditCard({
  acc,
  privacyMode,
  subscriptions,
}: HolographicCreditCardProps) {
  const cardRef = useRef<HTMLDivElement | null>(null);
  const [flipped, setFlipped] = useState(false);
  const [tilt, setTilt] = useState({ rx: 0, ry: 0, mx: 50, my: 50, hovered: false });

  const installmentSubs = subscriptions.filter(
    (s) => s.active && s.installmentLabel && s.installmentLabel.includes('/')
  );

  const handleMove = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!cardRef.current) return;
    const r = cardRef.current.getBoundingClientRect();
    const nx = Math.max(0, Math.min(1, (e.clientX - r.left) / Math.max(1, r.width)));
    const ny = Math.max(0, Math.min(1, (e.clientY - r.top) / Math.max(1, r.height)));
    setTilt({
      rx: -(ny - 0.5) * 7,
      ry: (nx - 0.5) * 7,
      mx: nx * 100,
      my: ny * 100,
      hovered: true,
    });
  };

  const handleLeave = () => {
    setTilt((prev) => ({ ...prev, rx: 0, ry: 0, hovered: false }));
  };

  return (
    <div
      ref={cardRef}
      onClick={() => setFlipped((f) => !f)}
      onMouseMove={handleMove}
      onMouseLeave={handleLeave}
      role="button"
      tabIndex={0}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          setFlipped((f) => !f);
        }
      }}
      title={flipped ? 'Ön yüze dönmek için tıklayın' : 'Taksit detaylarını görmek için karta tıklayın'}
      className="cursor-pointer select-none outline-none"
      style={{ perspective: '1100px' }}
    >
      <div
        className="relative w-full h-[194px]"
        style={{
          transformStyle: 'preserve-3d',
          transform: `rotateX(${tilt.rx.toFixed(2)}deg) rotateY(${(flipped ? 180 : 0) + tilt.ry}deg)`,
          transition: tilt.hovered
            ? 'transform 160ms ease-out'
            : 'transform 650ms cubic-bezier(0.22, 1, 0.36, 1)',
        }}
      >
        {/* FRONT FACE */}
        <div
          className="absolute inset-0 rounded-2xl p-5 text-white overflow-hidden border border-white/25 shadow-2xl bg-gradient-to-br from-[#0F172A] via-[#1E3A8A] to-[#0E7490] flex flex-col justify-between"
          style={{ backfaceVisibility: 'hidden', WebkitBackfaceVisibility: 'hidden' }}
        >
          {/* Prismatic Holographic Foil Shimmer */}
          <div
            className="pointer-events-none absolute inset-0 transition-opacity duration-300"
            style={{
              opacity: tilt.hovered ? 0.52 : 0.14,
              mixBlendMode: 'screen',
              background: `conic-gradient(from 115deg at ${tilt.mx}% ${tilt.my}%, rgba(56,189,248,0.45), rgba(236,72,153,0.35), rgba(16,185,129,0.38), rgba(250,204,21,0.32), rgba(56,189,248,0.45))`,
            }}
          />
          <div className="pointer-events-none absolute -top-12 -right-12 w-36 h-36 rounded-full bg-cyan-400/20 blur-2xl" />
          <div className="pointer-events-none absolute -bottom-10 -left-10 w-32 h-32 rounded-full bg-indigo-400/25 blur-2xl" />

          <div className="relative z-10 flex items-center justify-between">
            <div>
              <div className="text-[10px] uppercase tracking-[0.18em] text-cyan-200/85 font-bold">
                Sanal Kredi Kartı
              </div>
              <div className="font-display font-bold text-base mt-0.5">{acc.name}</div>
            </div>
            {acc.daysUntilCutoff != null && (
              <span className="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-amber-400/20 border border-amber-300/35 text-amber-200">
                Kesime {acc.daysUntilCutoff}g
              </span>
            )}
          </div>

          <div className="relative z-10 flex items-center justify-between my-1">
            <svg width="36" height="26" viewBox="0 0 36 26" className="opacity-95">
              <rect x="1" y="1" width="34" height="24" rx="5" fill="#FDE68A" fillOpacity="0.9" stroke="#F59E0B" />
              <line x1="12" y1="1" x2="12" y2="25" stroke="#B45309" strokeOpacity="0.55" />
              <line x1="24" y1="1" x2="24" y2="25" stroke="#B45309" strokeOpacity="0.55" />
              <line x1="1" y1="13" x2="35" y2="13" stroke="#B45309" strokeOpacity="0.55" />
            </svg>
            <span className="font-mono text-sm tracking-[0.22em] text-slate-100/95 tabular-nums">
              •••• •••• •••• {acc.id.slice(-4).padStart(4, '8')}
            </span>
          </div>

          <div className="relative z-10 flex items-center justify-between text-[11px] text-cyan-100/85">
            <span className="inline-flex items-center gap-1 opacity-85">
              <RotateCw size={11} /> Taksit detayı için tıkla
            </span>
            <span className="tabular-nums font-semibold">Limit: {formatCurrency(acc.limit, privacyMode)}</span>
          </div>
        </div>

        {/* BACK FACE (180° Flipped Installment & Cycle Breakdown) */}
        <div
          className="absolute inset-0 rounded-2xl p-4 text-white overflow-hidden border border-white/25 shadow-2xl bg-gradient-to-br from-[#060913] via-[#0F172A] to-[#1E293B] flex flex-col justify-between"
          style={{
            transform: 'rotateY(180deg)',
            backfaceVisibility: 'hidden',
            WebkitBackfaceVisibility: 'hidden',
          }}
        >
          {/* Magnetic Strip */}
          <div className="-mx-4 -mt-1 h-7 bg-slate-950/95 border-y border-white/10 flex items-center justify-between px-4 text-[10px] text-slate-400">
            <span>TAKSİT & EKSTRE DÖKÜMÜ</span>
            <span className="tabular-nums">
              Kesim: {acc.statementDay || 15}. • Son Ödeme: {acc.paymentDueDay || 25}.
            </span>
          </div>

          <div className="space-y-1.5 my-1 overflow-y-auto max-h-[88px]">
            {installmentSubs.length === 0 ? (
              <div className="text-[11px] text-slate-300">
                Aktif taksitli ödeme bulunmuyor. Gelecek ay tahmini taksit yükü:{' '}
                <strong className="text-sky-400 tabular-nums">
                  {formatCurrency(acc.nextInstallmentLoad || 0, privacyMode)}
                </strong>
              </div>
            ) : (
              installmentSubs.map((sub) => (
                <div
                  key={sub.id}
                  className="flex items-center justify-between px-2.5 py-1.5 rounded-lg bg-white/5 border border-white/10 text-[11px]"
                >
                  <span className="truncate font-medium">
                    {sub.title}{' '}
                    <span className="text-sky-400 font-semibold">({sub.installmentLabel})</span>
                  </span>
                  <span className="font-bold text-amber-300 tabular-nums shrink-0 ml-2">
                    {formatCurrency(sub.tryAmount || sub.amount, privacyMode)}
                  </span>
                </div>
              ))
            )}
          </div>

          <div className="flex items-center justify-between text-[11px] border-t border-white/10 pt-2">
            <span className="text-amber-300 font-semibold tabular-nums">
              Toplam Taksit Yükü: {formatCurrency(acc.nextInstallmentLoad || 0, privacyMode)}
            </span>
            <span className="inline-flex items-center gap-1 text-cyan-300">
              <RotateCw size={11} /> Ön yüze dön
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
