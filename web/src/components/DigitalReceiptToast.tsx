import React, { useEffect, useState } from 'react';
import { CheckCircle2, ArrowDownLeft, ArrowUpRight } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency } from '../utils/format';

export interface ReceiptData {
  kind: 'bill' | 'income';
  title: string;
  categoryDisplay: string;
  amount: number;
  paymentMethod?: string;
  timestamp: string;
  refNo: string;
}

export function DigitalReceiptToast({
  receipt,
  onDone,
}: {
  receipt: ReceiptData | null;
  onDone: () => void;
}) {
  const { isDark, privacyMode } = useTheme();
  const [flying, setFlying] = useState(false);

  useEffect(() => {
    if (!receipt) {
      setFlying(false);
      return;
    }
    setFlying(false);
    const t1 = setTimeout(() => setFlying(true), 3200);
    const t2 = setTimeout(() => onDone(), 3780);
    return () => {
      clearTimeout(t1);
      clearTimeout(t2);
    };
  }, [receipt, onDone]);

  if (!receipt) return null;

  const isIncome = receipt.kind === 'income';
  const barcodeWidths = [2, 1, 3, 1, 2, 2, 1, 3, 2, 1, 1, 2, 3, 1, 2, 1, 2, 3, 1, 2, 1, 2, 1];

  return (
    <div
      className={`fixed bottom-5 right-5 z-[68] w-72 rounded-2xl border shadow-2xl backdrop-blur-2xl overflow-hidden ${
        flying ? 'animate-receipt-fly' : 'animate-receipt-in'
      } ${
        isDark
          ? 'bg-slate-900/95 border-white/15 text-slate-100 shadow-[0_24px_60px_-12px_rgba(0,0,0,0.85)]'
          : 'bg-white/95 border-slate-200 text-slate-900 shadow-[0_20px_50px_-14px_rgba(15,23,42,0.22)]'
      }`}
    >
      {/* Top Perforated / Receipt Header */}
      <div
        className={`px-4 py-3 border-b border-dashed flex items-center justify-between ${
          isDark ? 'border-white/15 bg-slate-950/60' : 'border-slate-200 bg-slate-50/80'
        }`}
      >
        <div className="flex items-center gap-2">
          <span
            className={`w-6 h-6 rounded-lg flex items-center justify-center text-white text-[10px] font-extrabold ${
              isIncome
                ? 'bg-gradient-to-br from-emerald-500 to-teal-500'
                : 'bg-gradient-to-br from-blue-600 to-cyan-500'
            }`}
          >
            {isIncome ? <ArrowDownLeft size={13} /> : <ArrowUpRight size={13} />}
          </span>
          <div>
            <div className="text-[11px] font-bold tracking-tight">MONETRA DİJİTAL FİŞ</div>
            <div className="text-[9.5px] text-slate-400 tabular-nums">{receipt.timestamp}</div>
          </div>
        </div>
        <CheckCircle2 size={15} className="text-emerald-400 shrink-0" />
      </div>

      {/* Body Details */}
      <div className="px-4 py-3 space-y-2 text-xs">
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <div className="font-bold text-[13px] truncate">{receipt.title}</div>
            <div className="text-[11px] text-slate-400 mt-0.5">
              {receipt.categoryDisplay} {receipt.paymentMethod ? `• ${receipt.paymentMethod}` : ''}
            </div>
          </div>
          <div
            className={`font-display text-sm font-extrabold tabular-nums whitespace-nowrap shrink-0 ${
              isIncome ? 'text-emerald-400' : 'text-sky-400'
            }`}
          >
            {isIncome ? '+' : ''}
            {formatCurrency(receipt.amount, privacyMode)}
          </div>
        </div>

        {/* SVG Code-128 Style Barcode Footer */}
        <div className="pt-2 border-t border-dashed border-white/10 flex items-center justify-between gap-3">
          <svg viewBox="0 0 120 18" className="h-4 w-32 opacity-70">
            {(() => {
              let x = 2;
              return barcodeWidths.map((w, i) => {
                const cur = x;
                x += w + 2.2;
                return (
                  <rect
                    key={i}
                    x={cur}
                    y={1}
                    width={w}
                    height={16}
                    rx={0.4}
                    fill={isDark ? '#CBD5E1' : '#334155'}
                  />
                );
              });
            })()}
          </svg>
          <span className="font-mono text-[9.5px] text-slate-400 tabular-nums">#{receipt.refNo}</span>
        </div>
      </div>
    </div>
  );
}
