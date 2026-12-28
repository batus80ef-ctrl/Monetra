import React from 'react';
import { UploadCloud, FileText, FileSpreadsheet, FileCode2 } from 'lucide-react';
import { useTheme } from '../context/ThemeContext';

export function FileDropPortal({ active }: { active: boolean }) {
  const { isDark } = useTheme();
  if (!active) return null;

  return (
    <div className="fixed inset-0 z-[70] flex items-center justify-center bg-slate-950/75 backdrop-blur-xl p-6 pointer-events-none">
      <div
        className={`relative w-full max-w-lg rounded-3xl border-2 border-dashed p-10 text-center shadow-2xl overflow-hidden ${
          isDark
            ? 'bg-slate-900/85 border-cyan-400/60 text-slate-50 shadow-[0_0_80px_-12px_rgba(56,189,248,0.45)]'
            : 'bg-white/95 border-blue-500/60 text-slate-900'
        }`}
      >
        {/* Concentric Animated Radar Rings */}
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-25">
          <div className="w-64 h-64 rounded-full border border-cyan-400 animate-ping" />
        </div>
        <div className="pointer-events-none absolute inset-0 flex items-center justify-center opacity-35">
          <div className="w-44 h-44 rounded-full border border-sky-400/60" />
        </div>

        <div className="relative z-10 flex flex-col items-center space-y-4">
          <div className="w-16 h-16 rounded-2xl bg-gradient-to-br from-blue-600 via-sky-500 to-cyan-400 flex items-center justify-center text-white shadow-xl shadow-sky-500/35">
            <UploadCloud size={30} />
          </div>

          <div>
            <div className="text-[11px] font-bold uppercase tracking-[0.2em] text-cyan-400">
              Spatial Data Portal
            </div>
            <h2 className="font-display text-2xl font-extrabold tracking-tight mt-1">
              Fatura veya Banka Ekstresini Bırakın
            </h2>
            <p className="text-xs text-slate-400 mt-1.5 leading-relaxed max-w-sm mx-auto">
              Dosya otomatik olarak ayrıştırılıp kurum, kategori ve tutar alanlarıyla içe aktarılır.
            </p>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-2 pt-2">
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border border-emerald-400/35 bg-emerald-500/15 text-emerald-400 text-[11px] font-semibold">
              <FileSpreadsheet size={12} /> .CSV / .TSV Ekstre
            </span>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border border-sky-400/35 bg-sky-500/15 text-sky-400 text-[11px] font-semibold">
              <FileText size={12} /> .PDF / .TXT Fatura
            </span>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full border border-violet-400/35 bg-violet-500/15 text-violet-400 text-[11px] font-semibold">
              <FileCode2 size={12} /> .XML e-Fatura
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
