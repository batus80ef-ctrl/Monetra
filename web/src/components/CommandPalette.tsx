import React, { useEffect, useState } from 'react';
import {
  Search,
  Sparkles,
  CornerDownLeft,
  X,
  ArrowRight,
  CreditCard,
  Tag,
  Calendar,
  CheckCircle2,
} from 'lucide-react';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { ViewKey } from '../types';
import { formatCurrency } from '../utils/format';

interface CommandPaletteProps {
  open: boolean;
  onClose: () => void;
  onNavigate: (view: ViewKey) => void;
  onSavedBill: (
    msg: string,
    receipt?: { kind: 'bill' | 'income'; title: string; categoryDisplay: string; amount: number; paymentMethod?: string }
  ) => void;
  onOpenNewBill: () => void;
  onOpenIncome: () => void;
}

export function CommandPalette({
  open,
  onClose,
  onNavigate,
  onSavedBill,
  onOpenNewBill,
  onOpenIncome,
}: CommandPaletteProps) {
  const { isDark } = useTheme();
  const [query, setQuery] = useState('');
  const [nlp, setNlp] = useState<any>(null);
  const [saving, setSaving] = useState(false);
  const [activeIdx, setActiveIdx] = useState(0);

  useEffect(() => {
    if (!open) {
      setQuery('');
      setNlp(null);
      setActiveIdx(0);
      return;
    }
  }, [open]);

  useEffect(() => {
    if (!open || !query.trim()) {
      setNlp(null);
      return;
    }
    const id = setTimeout(() => {
      api.parseNlp(query, false).then(setNlp).catch(() => setNlp(null));
    }, 95);
    return () => clearTimeout(id);
  }, [query, open]);

  const quickActions: { label: string; hint: string; badge: string; run: () => void }[] = [
    { label: 'Genel Bakış', hint: 'Dashboard & KPI Kartları', badge: '1', run: () => { onNavigate('dashboard'); onClose(); } },
    { label: 'Fatura Yönetimi', hint: 'Banka Defteri & Takvim', badge: '2', run: () => { onNavigate('invoices'); onClose(); } },
    { label: 'Akıllı Analiz & Tasarruf', hint: 'Sankey, Monte Carlo, Orbital', badge: '3', run: () => { onNavigate('analytics'); onClose(); } },
    { label: 'Bütçe Limitleri', hint: 'Kategori hedefleri', badge: '4', run: () => { onNavigate('budgets'); onClose(); } },
    { label: 'Otomasyon Kuralları', hint: 'If-This-Then-That Stüdyo', badge: '5', run: () => { onNavigate('rules'); onClose(); } },
    { label: 'Ayarlar & Veri Merkezi', hint: 'Holografik Kart & Yedekleme', badge: '6', run: () => { onNavigate('settings'); onClose(); } },
    { label: '+ Yeni Fatura Ekle', hint: 'Modal formu aç', badge: 'N', run: () => { onClose(); onOpenNewBill(); } },
    { label: '+ Gelir Ekle', hint: 'Aylık gelir tanımla', badge: 'G', run: () => { onClose(); onOpenIncome(); } },
  ];

  const filteredActions = quickActions.filter(
    (a) =>
      a.label.toLowerCase().includes(query.trim().toLowerCase()) ||
      a.hint.toLowerCase().includes(query.trim().toLowerCase())
  );

  useEffect(() => {
    setActiveIdx(0);
  }, [query]);

  if (!open) return null;

  const confirmNlp = async () => {
    if (!nlp?.valid || saving) return;
    setSaving(true);
    try {
      await api.parseNlp(query, true);
      onSavedBill(`Hızlı giriş eklendi: ${nlp.title} (${formatCurrency(nlp.amount)})`, {
        kind: 'bill',
        title: nlp.title,
        categoryDisplay: nlp.categoryDisplay || 'Fatura',
        amount: Number(nlp.amount) || 0,
        paymentMethod: nlp.paymentMethod || 'Otomatik Talimat',
      });
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-[65] flex items-start justify-center pt-20 sm:pt-24 bg-slate-950/70 backdrop-blur-md p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className={`relative w-full max-w-2xl rounded-3xl border shadow-[0_30px_90px_-15px_rgba(0,0,0,0.8)] overflow-hidden backdrop-blur-2xl ${
          isDark
            ? 'bg-[#0B1222]/90 border-white/15 text-slate-100'
            : 'bg-white/95 border-slate-200/90 text-slate-900'
        }`}
      >
        {/* Top Specular Raycast Rim */}
        <div
          className={`pointer-events-none absolute inset-x-10 top-0 h-px bg-gradient-to-r from-transparent ${
            isDark ? 'via-cyan-300/45' : 'via-blue-400/50'
          } to-transparent`}
        />

        {/* Raycast Search Input Bar */}
        <div className={`flex items-center gap-3 px-5 py-4 border-b ${isDark ? 'border-white/10' : 'border-slate-200'}`}>
          <span className="w-8 h-8 rounded-xl bg-sky-500/15 border border-sky-400/30 flex items-center justify-center text-sky-400 shrink-0">
            <Search size={16} />
          </span>
          <input
            autoFocus
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Escape') {
                onClose();
              } else if (e.key === 'ArrowDown' && filteredActions.length > 0) {
                e.preventDefault();
                setActiveIdx((i) => (i + 1) % filteredActions.length);
              } else if (e.key === 'ArrowUp' && filteredActions.length > 0) {
                e.preventDefault();
                setActiveIdx((i) => (i - 1 + filteredActions.length) % filteredActions.length);
              } else if (e.key === 'Enter') {
                if (nlp?.valid) {
                  confirmNlp();
                } else if (filteredActions[activeIdx]) {
                  filteredActions[activeIdx].run();
                }
              }
            }}
            placeholder='Doğal dille fatura girin ("doğalgaz 1450 ödendi") veya komut arayın...'
            className="w-full bg-transparent outline-none text-[14.5px] font-medium placeholder:text-slate-500"
          />
          <button
            onClick={onClose}
            className={`p-1.5 rounded-xl transition-colors ${isDark ? 'hover:bg-white/10 text-slate-400' : 'hover:bg-slate-100 text-slate-500'}`}
          >
            <X size={16} />
          </button>
        </div>

        {/* Live Turkish Natural-Language Parsing Preview Chips */}
        {nlp?.valid && (
          <div
            className={`px-5 py-3.5 border-b flex flex-wrap items-center justify-between gap-2.5 ${
              isDark ? 'bg-sky-500/10 border-white/10' : 'bg-sky-50/90 border-sky-100'
            }`}
          >
            <div className="flex flex-wrap items-center gap-2 text-[12px]">
              <span className="inline-flex items-center gap-1 font-bold text-sky-400 mr-1">
                <Sparkles size={14} /> Canlı Ayrıştırma:
              </span>
              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-sky-500/15 border border-sky-400/30 font-semibold">
                <Tag size={11} /> {nlp.categoryDisplay}
              </span>
              <span className="px-2.5 py-1 rounded-full bg-emerald-500/15 border border-emerald-400/30 font-bold text-emerald-400 tabular-nums">
                {formatCurrency(nlp.amount)}
              </span>
              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-amber-500/15 border border-amber-400/30 font-semibold text-amber-400">
                <CheckCircle2 size={11} /> {nlp.status}
              </span>
              {nlp.paymentMethod && (
                <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-violet-500/15 border border-violet-400/30 font-medium text-violet-300">
                  <CreditCard size={11} /> {nlp.paymentMethod}
                </span>
              )}
              <span className="inline-flex items-center gap-1 px-2.5 py-1 rounded-full bg-slate-500/15 border border-slate-400/30 font-medium text-slate-400">
                <Calendar size={11} /> {nlp.date}
              </span>
            </div>
            <button
              onClick={confirmNlp}
              disabled={saving}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl text-[12px] font-semibold bg-gradient-to-r from-blue-600 to-cyan-500 hover:from-blue-500 hover:to-cyan-400 text-white shadow-md"
            >
              <CornerDownLeft size={13} />
              <span>Kaydet</span>
            </button>
          </div>
        )}

        {/* Quick Actions List */}
        <div className="max-h-72 overflow-y-auto p-2.5 space-y-1">
          {filteredActions.length === 0 && !nlp?.valid && (
            <div className="py-6 text-center text-xs text-slate-400">
              Eşleşen komut yok — örnek deneyin: <code className="text-sky-400">"doğalgaz 1450 ödendi"</code>
            </div>
          )}
          {filteredActions.map((act, idx) => {
            const isSel = idx === activeIdx;
            return (
              <button
                key={act.label}
                onMouseEnter={() => setActiveIdx(idx)}
                onClick={act.run}
                className={`w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl text-left text-[13px] transition-all ${
                  isSel
                    ? isDark
                      ? 'bg-sky-500/15 border border-sky-400/30 text-white'
                      : 'bg-blue-50 border border-blue-200 text-blue-800'
                    : 'border border-transparent hover:bg-white/[0.04]'
                }`}
              >
                <span className="font-semibold">{act.label}</span>
                <span className="flex items-center gap-2 text-[11px] text-slate-400">
                  <span>{act.hint}</span>
                  <kbd
                    className={`px-1.5 py-0.5 rounded text-[10px] font-bold border ${
                      isDark ? 'bg-slate-950/70 border-white/10' : 'bg-slate-100 border-slate-300'
                    }`}
                  >
                    {act.badge}
                  </kbd>
                  <ArrowRight size={12} />
                </span>
              </button>
            );
          })}
        </div>

        {/* Raycast Keycap Footer */}
        <div
          className={`px-5 py-2.5 border-t flex items-center justify-between text-[11px] text-slate-400 ${
            isDark ? 'bg-slate-950/60 border-white/10' : 'bg-slate-50 border-slate-200'
          }`}
        >
          <span>Doğal dil girişi veya hızlı komut seçimi</span>
          <div className="flex items-center gap-3">
            <span><strong className="text-slate-300">↑↓</strong> Gezin</span>
            <span><strong className="text-slate-300">↵</strong> Çalıştır</span>
            <span><strong className="text-slate-300">ESC</strong> Kapat</span>
          </div>
        </div>
      </div>
    </div>
  );
}
