import React from 'react';
import {
  LayoutGrid,
  FileText,
  TrendingUp,
  Target,
  Workflow,
  Settings,
} from 'lucide-react';
import { ViewKey } from '../types';
import { useTheme } from '../context/ThemeContext';

interface SidebarProps {
  activeView: ViewKey;
  onNavigate: (view: ViewKey) => void;
  alertCount: number;
}

const NAV_ITEMS: { key: ViewKey; label: string; icon: React.ComponentType<any> }[] = [
  { key: 'dashboard', label: 'Genel Bakış', icon: LayoutGrid },
  { key: 'invoices', label: 'Fatura Yönetimi', icon: FileText },
  { key: 'analytics', label: 'Akıllı Analiz & Tasarruf', icon: TrendingUp },
  { key: 'budgets', label: 'Bütçe Limitleri', icon: Target },
  { key: 'rules', label: 'Otomasyon Kuralları', icon: Workflow },
];

export function Sidebar({ activeView, onNavigate, alertCount }: SidebarProps) {
  const { isDark } = useTheme();

  return (
    <aside
      className={`w-64 shrink-0 flex flex-col justify-between border-r select-none transition-colors duration-200 ${
        isDark
          ? 'bg-[#050811]/90 border-white/10 backdrop-blur-2xl'
          : 'bg-slate-50/90 border-slate-200/80 backdrop-blur-xl'
      }`}
    >
      {/* Brand + Navigation */}
      <div>
        <div className="px-5 pt-6 pb-5 flex items-center gap-3">
          <div className="relative w-10 h-10 rounded-xl bg-gradient-to-br from-slate-900 via-blue-700 to-cyan-500 flex items-center justify-center shadow-lg shadow-sky-500/20 border border-white/20">
            <span className="font-display font-extrabold text-white text-sm tracking-tight">
              M₺
            </span>
            <span className="absolute -bottom-0.5 -right-0.5 w-2.5 h-2.5 rounded-full bg-emerald-400 border-2 border-slate-950" />
          </div>
          <div>
            <div className={`font-display font-bold text-base tracking-tight ${isDark ? 'text-slate-50' : 'text-slate-900'}`}>
              Monetra
            </div>
            <div className="text-[11px] font-semibold text-sky-500">
              v4.0 • Hibrit Finans Motoru
            </div>
          </div>
        </div>

        <nav className="px-3 space-y-1">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = activeView === item.key;
            return (
              <button
                key={item.key}
                onClick={() => onNavigate(item.key)}
                className={[
                  'relative w-full flex items-center justify-between px-3.5 py-2.5 rounded-xl text-[13px] font-medium transition-all duration-300',
                  active
                    ? isDark
                      ? 'bg-gradient-to-r from-sky-500/20 via-blue-600/15 to-transparent text-white border border-sky-400/30 shadow-[0_0_24px_-6px_rgba(56,189,248,0.45)]'
                      : 'bg-gradient-to-r from-blue-50 to-sky-50 text-blue-700 border border-blue-200/80 shadow-sm font-semibold'
                    : isDark
                    ? 'text-slate-400 hover:text-slate-100 hover:bg-white/5 border border-transparent'
                    : 'text-slate-600 hover:text-slate-900 hover:bg-slate-200/50 border border-transparent',
                ].join(' ')}
              >
                <span
                  className={`absolute left-1 w-1 rounded-full bg-gradient-to-b from-cyan-400 to-blue-600 transition-all duration-300 ${
                    active ? 'top-2 bottom-2 opacity-100' : 'top-1/2 bottom-1/2 opacity-0'
                  }`}
                />
                <span className="flex items-center gap-3 pl-1">
                  <Icon
                    size={17}
                    className={
                      active
                        ? isDark
                          ? 'text-sky-400'
                          : 'text-blue-600'
                        : isDark
                        ? 'text-slate-400'
                        : 'text-slate-500'
                    }
                  />
                  <span>{item.label}</span>
                </span>
                {item.key === 'analytics' && alertCount > 0 && (
                  <span className="px-1.5 py-0.5 text-[10px] font-bold rounded-full bg-rose-500/15 text-rose-400 border border-rose-500/30 tabular-nums">
                    {alertCount}
                  </span>
                )}
              </button>
            );
          })}
        </nav>
      </div>

      {/* Bottom Settings + CSV Storage Pill */}
      <div className="p-3 space-y-2.5">
        <button
          onClick={() => onNavigate('settings')}
          className={[
            'w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-[13px] font-medium transition-all',
            activeView === 'settings'
              ? isDark
                ? 'bg-sky-500/15 text-white border border-sky-400/25'
                : 'bg-blue-50 text-blue-700 border border-blue-200/80'
              : isDark
              ? 'text-slate-300 bg-white/[0.03] hover:bg-white/[0.07] border border-white/10'
              : 'text-slate-700 bg-white hover:bg-slate-100 border border-slate-200/80 shadow-sm',
          ].join(' ')}
        >
          <Settings size={16} />
          <span>Ayarlar & Veri Merkezi</span>
        </button>

        <div
          className={`px-3.5 py-2.5 rounded-xl border flex items-center gap-2.5 ${
            isDark
              ? 'bg-slate-900/60 border-white/[0.07]'
              : 'bg-white/80 border-slate-200/80'
          }`}
        >
          <span className="relative flex h-2 w-2 shrink-0">
            <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald-400 opacity-75" />
            <span className="relative inline-flex rounded-full h-2 w-2 bg-emerald-500" />
          </span>
          <div className="min-w-0">
            <div className={`text-[11px] font-semibold truncate ${isDark ? 'text-slate-200' : 'text-slate-800'}`}>
              CSV Depolama Aktif
            </div>
            <div className="text-[10px] text-slate-500 truncate">
              UTF-8 BOM • data/
            </div>
          </div>
        </div>
      </div>
    </aside>
  );
}
