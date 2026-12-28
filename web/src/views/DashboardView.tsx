import React, { useState } from 'react';
import {
  Wallet,
  TrendingUp,
  Target,
  Calendar,
  AlertTriangle,
  ChevronDown,
  ChevronUp,
  HeartPulse,
  CreditCard,
  Coins,
  ArrowUpRight,
} from 'lucide-react';
import { DashboardPayload, ViewKey } from '../types';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency, formatPercent, formatSignedPercent } from '../utils/format';
import { useCountUp } from '../utils/useCountUp';
import { GlassCard } from '../components/GlassCard';
import { SpatialGlassCard } from '../components/SpatialGlassCard';
import { LiquidWaveBar } from '../components/LiquidWaveBar';
import { CategoryIcon } from '../components/CategoryIcon';
import { DonutChartCard, SparklineSvg, TrendBarChartCard } from '../components/charts/StudioCharts';

interface DashboardViewProps {
  data: DashboardPayload | null;
  hideRent: boolean;
  onToggleHideRent: () => void;
  diffMode: boolean;
  onNavigate: (view: ViewKey) => void;
  unlockNonce?: number;
}

export function DashboardView({
  data,
  hideRent,
  onToggleHideRent,
  diffMode,
  onNavigate,
  unlockNonce = 0,
}: DashboardViewProps) {
  const { isDark, privacyMode } = useTheme();
  const [alertExpanded, setAlertExpanded] = useState(true);

  const animKey = `${unlockNonce}-${data?.period || 'init'}`;
  const animTotalSpent = useCountUp(data?.kpis.totalSpent || 0, animKey);
  const animHighestAmount = useCountUp(data?.kpis.highestAmount || 0, animKey);
  const animBudgetUsage = useCountUp(data?.kpis.budgetUsagePct || 0, animKey);
  const animPendingCount = Math.round(useCountUp(data?.kpis.pendingCount || 0, animKey, 520));
  const animPendingTotal = useCountUp(data?.kpis.pendingTotal || 0, animKey);

  if (!data) {
    return (
      <div className="p-8 text-sm text-slate-400">
        Finansal özet verileri yükleniyor...
      </div>
    );
  }

  const { kpis, cashflow, donut, donutTotal, trend, alerts } = data;
  const topAlert = alerts[0] || null;
  const extraAlerts = Math.max(0, alerts.length - 1);

  const usageColor =
    kpis.budgetUsagePct > 100
      ? '#EF4444'
      : kpis.budgetUsagePct >= 80
      ? '#F59E0B'
      : '#10B981';

  const cashPills = [
    {
      label: 'Gelir',
      val: formatCurrency(cashflow.income, privacyMode),
      color: '#38BDF8',
      icon: Wallet,
      tip: 'Seçili dönem toplam geliri',
    },
    {
      label: `Net (${formatPercent(cashflow.savingsRate)})`,
      val: `${cashflow.netCash >= 0 && !privacyMode ? '+' : ''}${formatCurrency(cashflow.netCash, privacyMode)}`,
      color: cashflow.netCash >= 0 ? '#10B981' : '#EF4444',
      icon: TrendingUp,
      tip: 'Gelir - Gider net nakit akışı',
    },
    {
      label: 'Günlük Limit',
      val: formatCurrency(cashflow.safeDaily, privacyMode),
      color: cashflow.safeDaily > 0 ? '#38BDF8' : '#EF4444',
      icon: Coins,
      tip: 'Kalan günlerde günlük güvenli harcama limiti',
    },
    {
      label: cashflow.netCash >= 0 ? 'Acil Rezerv (Runway)' : 'Nakit Dayanma (Runway)',
      val: `${cashflow.runwayMonths.toFixed(1).replace('.', ',')} Ay (${cashflow.runwayDays} g)`,
      color: cashflow.runwayMonths >= 1.5 ? '#10B981' : '#F59E0B',
      icon: HeartPulse,
      tip: `Hesap Varlığı / Aylık Gider oranı • 50/30/20 Dengesi: İhtiyaç ${formatPercent(cashflow.needsPct)}`,
    },
    {
      label: 'Hesap Varlığı',
      val: formatCurrency(cashflow.totalAssets, privacyMode),
      color: cashflow.totalAssets >= 0 ? '#10B981' : '#EF4444',
      icon: Wallet,
      tip: 'Vadesiz banka + nakit hesaplarının toplam bakiyesi',
    },
    {
      label: cashflow.cardLimit > 0 ? `Kart (${formatPercent(cashflow.cardUsagePct)})` : 'Kart Borcu',
      val: formatCurrency(cashflow.cardUsed, privacyMode),
      color: cashflow.cardUsagePct >= 80 ? '#EF4444' : '#F59E0B',
      icon: CreditCard,
      tip: 'Aktif kredi kartı dönem borcu',
    },
  ];

  return (
    <div className="space-y-4">
      {/* 1. Top 4 Spatial 3D Tilt KPI Cards */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        {/* Card 1: Total Spent */}
        <SpatialGlassCard
          className="flex flex-col justify-between gap-2 animate-stagger-in"
          style={{ animationDelay: '0ms' }}
        >
          <div className="flex items-center justify-between">
            <span className="text-[13px] font-medium text-slate-500 dark:text-slate-400">
              Toplam Harcama
            </span>
            <span className="w-8 h-8 rounded-xl bg-sky-500/15 border border-sky-400/30 flex items-center justify-center text-sky-400">
              <Wallet size={16} />
            </span>
          </div>
          <div>
            <div className="font-display text-[28px] font-bold tracking-tight tabular-nums">
              {formatCurrency(animTotalSpent, privacyMode)}
            </div>
            <div className="flex items-center justify-between gap-2 mt-0.5 text-[12px] text-slate-400">
              <span>{data.periodLabel} toplamı</span>
              {diffMode && (
                <span
                  className={`px-1.5 py-0.5 rounded-md text-[10px] font-bold tabular-nums ${
                    kpis.totalDiff > 0 ? 'bg-rose-500/15 text-rose-400' : 'bg-emerald-500/15 text-emerald-400'
                  }`}
                >
                  {kpis.totalDiff >= 0 ? '+' : ''}
                  {formatCurrency(kpis.totalDiff, privacyMode)} ({formatSignedPercent(kpis.totalDiffPct)})
                </span>
              )}
            </div>
          </div>
          <SparklineSvg data={kpis.totalSpark} color="#38BDF8" />
        </SpatialGlassCard>

        {/* Card 2: Highest Category */}
        <SpatialGlassCard
          className="flex flex-col justify-between gap-2 animate-stagger-in"
          style={{ animationDelay: '65ms' }}
        >
          <div className="flex items-center justify-between">
            <span className="text-[13px] font-medium text-slate-500 dark:text-slate-400">
              En Yüksek Kategori
            </span>
            {kpis.highestCategory ? (
              <CategoryIcon category={kpis.highestCategory} color={kpis.highestColor} size={16} />
            ) : (
              <span className="w-8 h-8 rounded-xl bg-violet-500/15 border border-violet-400/30 flex items-center justify-center text-violet-400">
                <TrendingUp size={16} />
              </span>
            )}
          </div>
          <div>
            <div className="font-display text-[28px] font-bold tracking-tight">
              {kpis.highestDisplayName}
            </div>
            <div className="flex items-center justify-between gap-2 mt-0.5 text-[12px] text-slate-400">
              <span className="tabular-nums">{formatCurrency(animHighestAmount, privacyMode)} harcandı</span>
              {diffMode && kpis.highestDiff !== 0 && (
                <span
                  className={`px-1.5 py-0.5 rounded-md text-[10px] font-bold tabular-nums ${
                    kpis.highestDiff > 0 ? 'bg-amber-500/15 text-amber-400' : 'bg-emerald-500/15 text-emerald-400'
                  }`}
                >
                  {kpis.highestDiff >= 0 ? '+' : ''}
                  {formatCurrency(kpis.highestDiff, privacyMode)}
                </span>
              )}
            </div>
          </div>
          <SparklineSvg data={kpis.highestSpark} color={kpis.highestColor || '#EC4899'} />
        </SpatialGlassCard>

        {/* Card 3: Budget Usage with Liquid Wave Surface */}
        <SpatialGlassCard
          className="flex flex-col justify-between gap-2 animate-stagger-in"
          style={{ animationDelay: '130ms' }}
        >
          <div className="flex items-center justify-between">
            <span className="text-[13px] font-medium text-slate-500 dark:text-slate-400">
              Bütçe Kullanımı
            </span>
            <span
              className="w-8 h-8 rounded-xl flex items-center justify-center border"
              style={{
                backgroundColor: `${usageColor}1F`,
                borderColor: `${usageColor}40`,
                color: usageColor,
              }}
            >
              <Target size={16} />
            </span>
          </div>
          <div>
            <div className="font-display text-[28px] font-bold tracking-tight tabular-nums">
              {formatPercent(animBudgetUsage)}
            </div>
            <div className="flex items-center justify-between gap-2 mt-0.5 text-[12px] text-slate-400">
              <span className="tabular-nums">Toplam Limit: {formatCurrency(kpis.totalBudget, privacyMode)}</span>
              {diffMode && (
                <span
                  className={`px-1.5 py-0.5 rounded-md text-[10px] font-bold tabular-nums ${
                    kpis.budgetDiffPct > 0 ? 'bg-amber-500/15 text-amber-400' : 'bg-emerald-500/15 text-emerald-400'
                  }`}
                >
                  {formatSignedPercent(kpis.budgetDiffPct)}
                </span>
              )}
            </div>
          </div>
          <div className="pt-2 pb-0.5">
            <LiquidWaveBar
              percent={animBudgetUsage}
              color={usageColor}
              height={12}
              thresholdPct={80}
            />
          </div>
        </SpatialGlassCard>

        {/* Card 4: Pending Bills */}
        <SpatialGlassCard
          className="flex flex-col justify-between gap-2 animate-stagger-in"
          style={{ animationDelay: '195ms' }}
        >
          <div className="flex items-center justify-between">
            <span className="text-[13px] font-medium text-slate-500 dark:text-slate-400">
              Ödenmemiş Faturalar
            </span>
            <span className="w-8 h-8 rounded-xl bg-amber-500/15 border border-amber-400/30 flex items-center justify-center text-amber-400">
              <Calendar size={16} />
            </span>
          </div>
          <div>
            <div className="font-display text-[28px] font-bold tracking-tight tabular-nums">
              {animPendingCount} Fatura
            </div>
            <div className="flex items-center justify-between gap-2 mt-0.5 text-[12px] text-slate-400">
              <span className="tabular-nums">Bekleyen: {formatCurrency(animPendingTotal, privacyMode)}</span>
              {diffMode && (
                <span className="px-1.5 py-0.5 rounded-md text-[10px] font-bold bg-amber-500/15 text-amber-400 tabular-nums">
                  {kpis.pendingDiffCount >= 0 ? '+' : ''}
                  {kpis.pendingDiffCount} fatura
                </span>
              )}
            </div>
          </div>
          <SparklineSvg data={kpis.pendingSpark} color="#F59E0B" />
        </SpatialGlassCard>
      </div>

      {/* 2. 6 Compact Cashflow Metric Pills */}
      <div className="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-6 gap-3 animate-stagger-in" style={{ animationDelay: '240ms' }}>
        {cashPills.map((p) => {
          const Icon = p.icon;
          return (
            <GlassCard key={p.label} hoverable padding="px-3.5 py-2.5" title={p.tip}>
              <div className="flex items-center gap-2.5">
                <span
                  className="w-7 h-7 rounded-lg flex items-center justify-center shrink-0"
                  style={{ backgroundColor: `${p.color}1F`, color: p.color }}
                >
                  <Icon size={14} />
                </span>
                <div className="min-w-0">
                  <div className="text-[11px] font-medium text-slate-500 dark:text-slate-400 truncate">
                    {p.label}
                  </div>
                  <div className="text-[13px] font-bold tabular-nums truncate" style={{ color: p.color }}>
                    {p.val}
                  </div>
                </div>
              </div>
            </GlassCard>
          );
        })}
      </div>

      {/* 3. Expandable Anomaly Alert Banner */}
      {topAlert && (
        <div
          className={`rounded-2xl border px-5 py-3.5 backdrop-blur-xl transition-all ${
            topAlert.severity === 'DANGER'
              ? isDark
                ? 'bg-rose-950/35 border-rose-500/30'
                : 'bg-rose-50/90 border-rose-200'
              : isDark
              ? 'bg-amber-950/30 border-amber-500/30'
              : 'bg-amber-50/90 border-amber-200'
          }`}
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <button
              onClick={() => setAlertExpanded((e) => !e)}
              className="flex items-center gap-2.5 text-left font-bold text-[13px]"
              style={{ color: topAlert.severity === 'DANGER' ? '#F87171' : '#FBBF24' }}
            >
              <AlertTriangle size={17} />
              <span>{topAlert.title}</span>
              {alertExpanded ? <ChevronUp size={15} /> : <ChevronDown size={15} />}
            </button>

            <div className="flex items-center gap-2">
              {extraAlerts > 0 && (
                <button
                  onClick={() => onNavigate('analytics')}
                  className="inline-flex items-center gap-1 text-[12px] font-semibold text-sky-500 hover:text-sky-400"
                >
                  <span>+{extraAlerts} uyarı daha → Akıllı Analiz</span>
                  <ArrowUpRight size={14} />
                </button>
              )}
            </div>
          </div>

          {alertExpanded && (
            <p className={`mt-2 text-[12.5px] leading-relaxed ${isDark ? 'text-slate-200' : 'text-slate-700'}`}>
              {topAlert.message}
            </p>
          )}
        </div>
      )}

      {/* 4. Bottom Row: Synced Donut Chart + Gradient Bar Chart */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 animate-stagger-in" style={{ animationDelay: '300ms' }}>
        <DonutChartCard slices={donut} total={donutTotal} diffMode={diffMode} hideRent={hideRent} />
        <TrendBarChartCard bars={trend} hideRent={hideRent} onToggleHideRent={onToggleHideRent} />
      </div>
    </div>
  );
}
