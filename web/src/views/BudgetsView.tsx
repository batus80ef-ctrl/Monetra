import React, { useState } from 'react';
import { Edit3, Wallet, ArrowUpRight, X, Check } from 'lucide-react';
import { BudgetsPayload, BudgetStatusItem, ViewKey } from '../types';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency, formatPercent } from '../utils/format';
import { GlassCard } from '../components/GlassCard';
import { CategoryIcon } from '../components/CategoryIcon';

interface BudgetsViewProps {
  data: BudgetsPayload | null;
  onRefresh: () => void;
  onNavigate: (view: ViewKey) => void;
  onToast: (msg: string) => void;
}

export function BudgetsView({ data, onRefresh, onNavigate, onToast }: BudgetsViewProps) {
  const { isDark, privacyMode } = useTheme();
  const [editing, setEditing] = useState<BudgetStatusItem | null>(null);
  const [limitVal, setLimitVal] = useState('');

  if (!data) {
    return <div className="p-8 text-sm text-slate-400">Bütçe limitleri yükleniyor...</div>;
  }

  const openEdit = (item: BudgetStatusItem) => {
    setEditing(item);
    setLimitVal(String(item.limit));
  };

  const saveEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    const num = Number(limitVal.replace(/\s+/g, '').replace(',', '.'));
    if (!Number.isFinite(num) || num <= 0) return;
    await api.updateBudget(editing.category, num);
    onToast(`${editing.displayName} aylık limiti güncellendi: ${formatCurrency(num)}`);
    setEditing(null);
    onRefresh();
  };

  const criticalItems = data.items
    .filter((i) => i.level === 'DANGER' || i.level === 'WARNING')
    .slice(0, 2);

  return (
    <div className="space-y-4">
      {/* Top Summary Banner */}
      <GlassCard padding="px-5 py-4">
        <div className="flex flex-wrap items-center justify-between gap-2 text-[13px] font-semibold">
          <span>
            Dönem ({data.periodLabel}) — Toplam Harcama:{' '}
            <strong className="text-sky-400 tabular-nums">{formatCurrency(data.totalSpent, privacyMode)}</strong>
          </span>
          <span className="text-slate-400">
            Tanımlı Aylık Limit:{' '}
            <strong className={isDark ? 'text-slate-100' : 'text-slate-900'} style={{ fontVariantNumeric: 'tabular-nums' }}>
              {formatCurrency(data.totalBudget, privacyMode)}
            </strong>{' '}
            • Kullanım: <strong className="tabular-nums">{formatPercent(data.usagePct)}</strong>
          </span>
        </div>
      </GlassCard>

      {/* 4x2 Symmetric Bento Grid (7 Categories + 8th Cash Protection Card) */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {data.items.map((st) => {
          const isDanger = st.level === 'DANGER';
          const isWarn = st.level === 'WARNING';
          const statusColor = isDanger ? '#EF4444' : isWarn ? '#F59E0B' : '#10B981';
          const statusLabel = isDanger
            ? `AŞILDI (${formatPercent(st.percentage)})`
            : isWarn
            ? `UYARI (${formatPercent(st.percentage)})`
            : st.isFixed
            ? `Sabit / Normal (${formatPercent(st.percentage)})`
            : `Normal (${formatPercent(st.percentage)})`;

          const remaining = st.limit - st.spent;

          return (
            <GlassCard
              key={st.category}
              hoverable
              className={`flex flex-col justify-between gap-3 ${
                isDanger
                  ? 'animate-thermal-aura !border-rose-500/45 bg-gradient-to-br from-rose-500/[0.06] via-transparent to-amber-500/[0.06]'
                  : ''
              }`}
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2 min-w-0">
                  <CategoryIcon category={st.category} color={st.color} size={15} />
                  <span className="font-bold text-[14px] whitespace-nowrap shrink-0">{st.displayName}</span>
                  <span
                    className="px-2.5 py-0.5 rounded-full text-[11px] font-bold border tabular-nums whitespace-nowrap shrink-0"
                    style={{
                      backgroundColor: `${statusColor}1F`,
                      borderColor: `${statusColor}45`,
                      color: statusColor,
                    }}
                  >
                    {statusLabel}
                  </span>
                </div>
                <button
                  onClick={() => openEdit(st)}
                  className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-xl border text-[12px] font-semibold shrink-0 whitespace-nowrap transition-colors ${
                    isDark ? 'border-white/10 hover:bg-white/10 text-slate-300' : 'border-slate-200 hover:bg-slate-100 text-slate-700'
                  }`}
                >
                  <Edit3 size={12} /> Düzenle
                </button>
              </div>

              <div className={`relative h-2 rounded-full overflow-hidden ${isDark ? 'bg-white/10' : 'bg-slate-200'}`}>
                <div
                  className="h-full rounded-full transition-all duration-500"
                  style={{
                    width: `${Math.min(100, Math.max(2, st.percentage))}%`,
                    backgroundColor: statusColor,
                  }}
                />
                <span className="absolute top-0 bottom-0 left-[80%] w-0.5 bg-white/80" title="%80 eşiği" />
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 text-[12px] tabular-nums">
                <span className="text-slate-400 whitespace-nowrap">
                  {formatCurrency(st.spent, privacyMode)} / {formatCurrency(st.limit, privacyMode)}
                </span>
                <span className="font-bold whitespace-nowrap" style={{ color: remaining >= 0 ? '#10B981' : '#EF4444' }}>
                  {remaining >= 0
                    ? `Kalan: ${formatCurrency(remaining, privacyMode)}`
                    : `Aşım: +${formatCurrency(-remaining, privacyMode)}`}
                </span>
              </div>
            </GlassCard>
          );
        })}

        {/* 8th Bento Slot: Cash Protection Summary */}
        <GlassCard hoverable className="flex flex-col justify-between gap-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2.5">
              <span className="w-8 h-8 rounded-xl bg-sky-500/15 border border-sky-400/30 flex items-center justify-center text-sky-400">
                <Wallet size={16} />
              </span>
              <span className="font-bold text-[14px]">Bütçe & Nakit Koruma Özeti</span>
            </div>
            <button
              onClick={() => onNavigate('analytics')}
              className="inline-flex items-center gap-1 text-[12px] font-semibold text-sky-500 hover:text-sky-400 whitespace-nowrap shrink-0"
            >
              <span>Akıllı Analiz</span>
              <ArrowUpRight size={14} />
            </button>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
            <div>
              <div className="text-[11px] text-slate-400 whitespace-nowrap">Toplam Gelir</div>
              <div className="text-[12.5px] font-bold text-sky-400 tabular-nums whitespace-nowrap">
                {formatCurrency(data.totalIncome, privacyMode)}
              </div>
            </div>
            <div>
              <div className="text-[11px] text-slate-400 whitespace-nowrap">Bütçe Tavanı</div>
              <div className="text-[12.5px] font-bold tabular-nums whitespace-nowrap">
                {formatCurrency(data.totalBudget, privacyMode)}
              </div>
            </div>
            <div>
              <div className="text-[11px] text-slate-400 whitespace-nowrap">Bütçe Dışı Pay</div>
              <div
                className={`text-[12.5px] font-bold tabular-nums whitespace-nowrap ${
                  data.unallocatedCash >= 0 ? 'text-emerald-400' : 'text-rose-400'
                }`}
              >
                {formatCurrency(data.unallocatedCash, privacyMode)}
              </div>
            </div>
          </div>

          <div className="text-[12px] font-semibold text-amber-400 leading-snug">
            {criticalItems.length > 0
              ? `Kritik Takip: ${criticalItems
                  .map((c) => `${c.displayName} (${formatPercent(c.percentage)})`)
                  .join(' • ')}`
              : 'Tüm kategoriler güvenli bölgede'}
          </div>
        </GlassCard>
      </div>

      {/* Edit Limit Modal */}
      {editing && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4"
          onClick={() => setEditing(null)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className={`w-full max-w-sm rounded-2xl border p-6 shadow-2xl ${
              isDark ? 'bg-slate-900 border-white/15' : 'bg-white border-slate-200'
            }`}
          >
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-display font-bold text-base">
                {editing.displayName} Bütçe Limiti
              </h3>
              <button onClick={() => setEditing(null)} className="text-slate-400">
                <X size={16} />
              </button>
            </div>
            <form onSubmit={saveEdit} className="space-y-4">
              <div>
                <label className="block text-xs text-slate-400 mb-1">Aylık Limit Tutarı (₺)</label>
                <input
                  autoFocus
                  value={limitVal}
                  onChange={(e) => setLimitVal(e.target.value)}
                  className={`w-full px-3 py-2 rounded-xl border text-sm font-bold tabular-nums outline-none ${
                    isDark ? 'bg-slate-950 border-white/15' : 'bg-white border-slate-200'
                  }`}
                />
              </div>
              <div className="flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setEditing(null)}
                  className="px-4 py-2 rounded-xl border border-white/10 text-xs font-semibold"
                >
                  İptal
                </button>
                <button
                  type="submit"
                  className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-sky-500 text-white text-xs font-semibold"
                >
                  <Check size={14} /> Kaydet
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
