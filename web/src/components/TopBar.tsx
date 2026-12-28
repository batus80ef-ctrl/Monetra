import React from 'react';
import {
  Calendar,
  GitCompare,
  Plus,
  Wallet,
  Sun,
  Moon,
  Eye,
  EyeOff,
  Search,
  RefreshCw,
  Sparkles,
  Lock,
  Compass,
  Terminal,
} from 'lucide-react';
import { FxInfo, PeriodOption, ViewKey } from '../types';
import { useTheme } from '../context/ThemeContext';

interface TopBarProps {
  activeView: ViewKey;
  period: string;
  periods: PeriodOption[];
  onPeriodChange: (period: string) => void;
  diffMode: boolean;
  onToggleDiff: () => void;
  fx?: FxInfo;
  onRefreshFx: () => void;
  onOpenIncome: () => void;
  onOpenNewBill: () => void;
  onOpenCommandPalette: () => void;
  demoMode: boolean;
  onToggleDemo: () => void;
  onOpenVault: () => void;
  onOpenZen: () => void;
  telemetryOpen?: boolean;
  onToggleTelemetry?: () => void;
}

const VIEW_META: Record<ViewKey, { title: string; subtitle: string }> = {
  dashboard: {
    title: 'Genel Bakış & Finansal Özet',
    subtitle: 'Aylık harcama grafikleri, KPI metrikleri ve anlık bütçe performansı.',
  },
  invoices: {
    title: 'Fatura Yönetimi',
    subtitle: 'Faturalarınızı arayın, filtreleyin, içe/dışa aktarın veya sabit kalemleri kopyalayın.',
  },
  analytics: {
    title: 'Akıllı Analiz & Tasarruf Merkezi',
    subtitle: 'Finansal sağlık skoru, Sankey akışı, 1.000 senaryo Monte Carlo ikizi ve optimizasyon.',
  },
  budgets: {
    title: 'Bütçe Limitleri & Akıllı Uyarılar',
    subtitle: 'Kategori bazlı aylık hedefler, %80 eşik bildirimleri ve nakit koruma özeti.',
  },
  rules: {
    title: 'Otomasyon Kuralları Stüdyosu',
    subtitle: 'Gelir veya fatura sıçramalarında otomatik tetiklenen yerel kurallar.',
  },
  settings: {
    title: 'Ayarlar & Veri Merkezi',
    subtitle: 'Banka/kart hesapları, çift taraflı transfer, yedekleme, PIN güvenlik ve döviz kuru.',
  },
};

export function TopBar({
  activeView,
  period,
  periods,
  onPeriodChange,
  diffMode,
  onToggleDiff,
  fx,
  onRefreshFx,
  onOpenIncome,
  onOpenNewBill,
  onOpenCommandPalette,
  demoMode,
  onToggleDemo,
  onOpenVault,
  onOpenZen,
  telemetryOpen,
  onToggleTelemetry,
}: TopBarProps) {
  const { isDark, toggleTheme, privacyMode, togglePrivacy } = useTheme();
  const meta = VIEW_META[activeView];

  return (
    <header
      className={`px-7 py-4 border-b flex flex-wrap items-center justify-between gap-4 backdrop-blur-2xl transition-colors duration-200 ${
        isDark
          ? 'bg-[#050811]/80 border-white/10'
          : 'bg-white/80 border-slate-200/80'
      }`}
    >
      {/* Left: Title + Subtitle */}
      <div>
        <h1 className={`font-display text-[22px] font-bold tracking-tight ${isDark ? 'text-slate-50' : 'text-slate-900'}`}>
          {meta.title}
        </h1>
        <p className="text-[13px] text-slate-500 dark:text-slate-400">
          {meta.subtitle}
        </p>
      </div>

      {/* Right: Streamlined Controls */}
      <div className="flex flex-wrap items-center gap-2.5">
        {/* Month Selector */}
        <div
          className={`inline-flex items-center gap-2 px-3 py-1.5 rounded-xl border text-[13px] font-medium ${
            isDark
              ? 'bg-slate-900/70 border-white/10 text-slate-100'
              : 'bg-white border-slate-200 text-slate-800 shadow-sm'
          }`}
        >
          <Calendar size={15} className="text-sky-500 shrink-0" />
          <select
            value={period}
            onChange={(e) => onPeriodChange(e.target.value)}
            className="bg-transparent outline-none cursor-pointer pr-1 font-medium text-[13px]"
          >
            <option value="ALL" className={isDark ? 'bg-slate-900 text-slate-100' : 'bg-white text-slate-900'}>
              Tüm Aylar
            </option>
            {periods.map((p) => (
              <option
                key={p.value}
                value={p.value}
                className={isDark ? 'bg-slate-900 text-slate-100' : 'bg-white text-slate-900'}
              >
                {p.label}
              </option>
            ))}
          </select>
        </div>

        {/* Karşılaştır (Diff) toggle */}
        {activeView === 'dashboard' && (
          <button
            onClick={onToggleDiff}
            title="Önceki ayla farkları karşılaştır (Diff)"
            className={[
              'inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold transition-all',
              diffMode
                ? 'bg-sky-500/15 border-sky-400/40 text-sky-400'
                : isDark
                ? 'bg-slate-900/60 border-white/10 text-slate-300 hover:border-white/20'
                : 'bg-white border-slate-200 text-slate-600 hover:bg-slate-50 shadow-sm',
            ].join(' ')}
          >
            <GitCompare size={14} />
            <span>Karşılaştır</span>
          </button>
        )}

        {/* Live FX Pill */}
        {fx && (
          <button
            onClick={onRefreshFx}
            title={`Döviz kurlarını yenile (${fx.status})`}
            className={`hidden xl:inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[11px] font-semibold tabular-nums transition-all ${
              isDark
                ? 'bg-slate-900/50 border-white/10 text-slate-300 hover:border-white/20'
                : 'bg-white border-slate-200 text-slate-700 hover:bg-slate-50 shadow-sm'
            }`}
          >
            <RefreshCw size={12} className={fx.online ? 'text-emerald-400' : 'text-amber-400'} />
            <span>USD ₺{fx.usd.toFixed(2).replace('.', ',')}</span>
            <span className="opacity-40">•</span>
            <span>EUR ₺{fx.eur.toFixed(2).replace('.', ',')}</span>
          </button>
        )}

        {/* + Gelir Ekle */}
        <button
          onClick={onOpenIncome}
          className={`inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl border text-[13px] font-semibold transition-all ${
            isDark
              ? 'bg-slate-900/75 border-white/10 text-slate-100 hover:bg-slate-800 hover:border-white/20'
              : 'bg-white border-slate-200 text-slate-800 hover:bg-slate-50 shadow-sm'
          }`}
        >
          <Wallet size={15} className="text-emerald-500" />
          <span>+ Gelir Ekle</span>
        </button>

        {/* + Yeni Fatura (Primary glowing gradient pill) */}
        <button
          onClick={onOpenNewBill}
          className="inline-flex items-center gap-1.5 px-4 py-1.5 rounded-full text-[13px] font-semibold text-white bg-gradient-to-r from-blue-600 via-sky-500 to-cyan-500 hover:from-blue-500 hover:to-cyan-400 shadow-lg shadow-sky-500/25 transition-all active:scale-[0.98]"
        >
          <Plus size={16} />
          <span>Yeni Fatura</span>
        </button>

        {/* Compact right-side utility pill */}
        <div
          className={`inline-flex items-center gap-1 px-1.5 py-1 rounded-full border ${
            isDark
              ? 'bg-slate-900/70 border-white/10'
              : 'bg-white border-slate-200 shadow-sm'
          }`}
        >
          <button
            onClick={(e) => toggleTheme(e)}
            title={isDark ? 'Açık Temaya Geç (Crystal Alabaster)' : 'Koyu Temaya Geç (Obsidian Cockpit)'}
            className={`p-1.5 rounded-full transition-colors ${
              isDark ? 'hover:bg-white/10 text-amber-400' : 'hover:bg-slate-100 text-blue-600'
            }`}
          >
            {isDark ? <Sun size={15} /> : <Moon size={15} />}
          </button>

          <button
            onClick={togglePrivacy}
            title="Gizlilik Gözü (Tutarları Maskele)"
            className={`p-1.5 rounded-full transition-colors ${
              privacyMode
                ? 'bg-amber-500/20 text-amber-400'
                : isDark
                ? 'hover:bg-white/10 text-slate-300'
                : 'hover:bg-slate-100 text-slate-600'
            }`}
          >
            {privacyMode ? <EyeOff size={15} /> : <Eye size={15} />}
          </button>

          <button
            onClick={onToggleDemo}
            title="12 Aylık Sunum / Demo Modu"
            className={`p-1.5 rounded-full transition-colors ${
              demoMode
                ? 'bg-violet-500/20 text-violet-400'
                : isDark
                ? 'hover:bg-white/10 text-slate-300'
                : 'hover:bg-slate-100 text-slate-600'
            }`}
          >
            <Sparkles size={15} />
          </button>

          <button
            onClick={onOpenZen}
            title="Zen Odak Modu (Z)"
            className={`p-1.5 rounded-full transition-colors ${
              isDark
                ? 'hover:bg-white/10 text-slate-300 hover:text-cyan-400'
                : 'hover:bg-slate-100 text-slate-600 hover:text-blue-600'
            }`}
          >
            <Compass size={14} />
          </button>

          {onToggleTelemetry && (
            <button
              onClick={onToggleTelemetry}
              title="Geliştirici Telemetri Çekmecesi (F11 / Ctrl+Shift+D)"
              className={`p-1.5 rounded-full transition-colors ${
                telemetryOpen
                  ? 'bg-sky-500/20 text-sky-400'
                  : isDark
                  ? 'hover:bg-white/10 text-slate-300 hover:text-sky-400'
                  : 'hover:bg-slate-100 text-slate-600 hover:text-blue-600'
              }`}
            >
              <Terminal size={14} />
            </button>
          )}

          <button
            onClick={onOpenVault}
            title="Karşılama & Kasa Kilidi Ekranı"
            className={`p-1.5 rounded-full transition-colors ${
              isDark
                ? 'hover:bg-white/10 text-slate-300 hover:text-sky-400'
                : 'hover:bg-slate-100 text-slate-600 hover:text-blue-600'
            }`}
          >
            <Lock size={14} />
          </button>

          <button
            onClick={onOpenCommandPalette}
            title="Komut Çubuğu & Doğal Dil Hızlı Giriş (Ctrl+K)"
            className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-semibold transition-colors ${
              isDark
                ? 'bg-white/5 hover:bg-white/10 text-slate-300'
                : 'bg-slate-100 hover:bg-slate-200/80 text-slate-700'
            }`}
          >
            <Search size={13} />
            <span>Ctrl+K</span>
          </button>
        </div>
      </div>
    </header>
  );
}
