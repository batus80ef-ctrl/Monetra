import React, { useMemo, useState } from 'react';
import { Sliders, Cpu, Sparkles, AlertTriangle, Info, CheckCircle2 } from 'lucide-react';
import { AnalyticsPayload, DonutSlice } from '../types';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency, formatPercent } from '../utils/format';
import { GlassCard } from '../components/GlassCard';
import { CategoryIcon } from '../components/CategoryIcon';
import {
  BottleneckRadarCard,
  HealthScoreGauge,
  MonteCarloChartCard,
  OrbitalGoalRingCard,
  SankeySvgChart,
} from '../components/charts/StudioCharts';
import { SpendingGravityGalaxy } from '../components/charts/SpendingGravityGalaxy';

interface AnalyticsViewProps {
  data: AnalyticsPayload | null;
  donutSlices?: DonutSlice[];
  monthlyIncome?: number;
  onResimulate: () => void;
  onToast: (msg: string) => void;
}

export function AnalyticsView({
  data,
  donutSlices = [],
  monthlyIncome = 0,
  onResimulate,
  onToast,
}: AnalyticsViewProps) {
  const { isDark, privacyMode } = useTheme();
  const [cuts, setCuts] = useState<Record<string, number>>({});
  const [cutTarget, setCutTarget] = useState('1500');
  const [knapsackResult, setKnapsackResult] = useState<AnalyticsPayload['knapsack'] | null>(null);

  const simMonthlySavings = useMemo(() => {
    if (!data) return 0;
    return data.simulatorCategories.reduce((sum, c) => {
      const pct = cuts[c.category] || 0;
      return sum + c.spent * (pct / 100);
    }, 0);
  }, [data, cuts]);

  if (!data) {
    return <div className="p-8 text-sm text-slate-400">Analiz motoru hesaplanıyor...</div>;
  }

  const activeKnapsack = knapsackResult || data.knapsack;
  const projDiff = data.projection.totalBudget - data.projection.projectedTotal;

  const handleSolveKnapsack = async () => {
    const val = Number(cutTarget.replace(',', '.')) || 1500;
    const sol = await api.solveKnapsack(data.period, val);
    setKnapsackResult(sol);
    onToast(`Optimal aylık tasarruf planı hazırlandı: ${formatCurrency(sol.achievedMonthlySavings, privacyMode)}.`);
  };

  return (
    <div className="space-y-4">
      {/* 1. Top 2 Cards: Health Score Gauge + Interactive Savings Simulator */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
        <div className="lg:col-span-5">
          <HealthScoreGauge
            score={data.health.score}
            label={data.health.label}
            color={data.health.color}
            bullets={data.health.bullets}
          />
        </div>

        <div className="lg:col-span-7">
          <GlassCard className="flex flex-col justify-between h-full">
            <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
              <div>
                <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
                  <Sliders size={16} className="text-emerald-400" />
                  <span>İnteraktif Tasarruf & Yıllık Projeksiyon Simülatörü</span>
                </div>
                <div className="text-[12px] text-slate-400 mt-0.5">
                  Değişken gider kalemlerinde %0–%40 arası kesinti deneyerek yıllık kazancı ölçün
                </div>
              </div>
              <div className="flex items-center gap-2">
                <button
                  onClick={() => {
                    const next: Record<string, number> = {};
                    data.simulatorCategories.forEach((c) => (next[c.category] = 15));
                    setCuts(next);
                  }}
                  className="px-2.5 py-1 rounded-lg bg-sky-500/15 border border-sky-400/30 text-sky-400 text-[11px] font-semibold"
                >
                  %15 Uygula
                </button>
                <button
                  onClick={() => setCuts({})}
                  className="px-2.5 py-1 rounded-lg bg-white/5 border border-white/10 text-slate-400 text-[11px] font-semibold"
                >
                  Sıfırla
                </button>
              </div>
            </div>

            <div className="space-y-2.5 my-2">
              {data.simulatorCategories.map((c) => {
                const pct = cuts[c.category] || 0;
                const cutAmt = c.spent * (pct / 100);
                return (
                  <div key={c.category} className="grid grid-cols-12 items-center gap-3">
                    <div className="col-span-4 flex items-center gap-2 text-[12.5px] font-semibold">
                      <CategoryIcon category={c.category} color={c.color} size={13} badgeSize="sm" />
                      <span>{c.displayName}</span>
                    </div>
                    <div className="col-span-5">
                      <input
                        type="range"
                        min={0}
                        max={40}
                        step={1}
                        value={pct}
                        onChange={(e) => setCuts({ ...cuts, [c.category]: Number(e.target.value) })}
                        className="w-full accent-sky-400 cursor-pointer"
                      />
                    </div>
                    <div className="col-span-3 text-right text-[12px] font-bold tabular-nums">
                      <span style={{ color: c.color }}>%{pct}</span>{' '}
                      <span className="text-slate-400">({formatCurrency(cutAmt, privacyMode)})</span>
                    </div>
                  </div>
                );
              })}
            </div>

            <div
              className={`mt-3 p-3.5 rounded-xl border grid grid-cols-3 gap-3 ${
                isDark ? 'bg-slate-950/60 border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div>
                <div className="text-[11px] text-slate-400">Aylık Tasarruf</div>
                <div className="text-[16px] font-bold text-emerald-400 tabular-nums">
                  +{formatCurrency(simMonthlySavings, privacyMode)}
                </div>
              </div>
              <div>
                <div className="text-[11px] text-slate-400">12 Aylık Kümülatif</div>
                <div className="text-[16px] font-bold text-sky-400 tabular-nums">
                  +{formatCurrency(simMonthlySavings * 12, privacyMode)}
                </div>
              </div>
              <div>
                <div className="text-[11px] text-slate-400">Simüle Aylık Gider</div>
                <div className="text-[16px] font-bold tabular-nums">
                  {formatCurrency(Math.max(0, data.totalSpending - simMonthlySavings), privacyMode)}
                </div>
              </div>
            </div>
          </GlassCard>
        </div>
      </div>

      {/* 1b. Live Orbital Goal Progress Ring synchronized with Simulator Sliders */}
      {data.goals && data.goals.length > 0 && (
        <OrbitalGoalRingCard
          goals={data.goals}
          simMonthlySavings={simMonthlySavings}
          baseMonthlySurplus={Math.max(5000, (data.monteCarlo.baseIncome || 46500) - data.totalSpending)}
        />
      )}

      {/* 2. Category-Based Month-End Projection Strip */}
      <GlassCard>
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <div className="text-[13px] font-semibold text-slate-500 dark:text-slate-400">
            Kategori Tabanlı Ay Sonu Projeksiyonu ({data.periodLabel})
          </div>
          <span
            className={`text-[12px] font-bold tabular-nums ${
              projDiff >= 0 ? 'text-emerald-400' : 'text-amber-400'
            }`}
          >
            {projDiff >= 0
              ? `Bütçe Dahilinde (${formatCurrency(projDiff, privacyMode)} pay)`
              : `Bütçe Aşımı Riski (+${formatCurrency(-projDiff, privacyMode)})`}
          </span>
        </div>
        <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
          <div>
            <div className="text-[11px] text-slate-400">Gerçekleşen ({data.projection.actualCategoryCount} kat.)</div>
            <div className="text-lg font-bold tabular-nums">{formatCurrency(data.projection.actualSpent, privacyMode)}</div>
          </div>
          <div>
            <div className="text-[11px] text-slate-400">Eksik Aktif Tahmin (3 Ay Ort.)</div>
            <div className="text-lg font-bold text-amber-400 tabular-nums">+{formatCurrency(data.projection.estimatedRemaining, privacyMode)}</div>
          </div>
          <div>
            <div className="text-[11px] text-slate-400">Ay Sonu Tahmini</div>
            <div className="text-lg font-bold text-sky-400 tabular-nums">{formatCurrency(data.projection.projectedTotal, privacyMode)}</div>
          </div>
          <div>
            <div className="text-[11px] text-slate-400">Net Bütçe Farkı</div>
            <div className={`text-lg font-bold tabular-nums ${projDiff >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
              {projDiff >= 0 ? '+' : ''}
              {formatCurrency(projDiff, privacyMode)}
            </div>
          </div>
        </div>
      </GlassCard>

      {/* 3. Studio SVG Sankey, Gravity Galaxy & Monte Carlo Fan Chart */}
      <SankeySvgChart sankey={data.sankey} />
      <SpendingGravityGalaxy
        slices={donutSlices}
        monthlyIncome={monthlyIncome || data.monteCarlo.baseIncome || 46500}
      />
      <MonteCarloChartCard mc={data.monteCarlo} onResimulate={onResimulate} />
      <BottleneckRadarCard bottleneck={data.bottleneck} />

      {/* 4. 0/1 Knapsack Dynamic Programming Budget Optimizer */}
      <GlassCard>
        <div className="flex flex-wrap items-center justify-between gap-3 mb-3">
          <div>
            <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
              <Cpu size={16} className="text-violet-400" />
              <span>Akıllı Tasarruf & Kesinti Planlayıcısı</span>
            </div>
            <p className="text-[12px] text-slate-400 mt-0.5">
              Hedeflediğiniz aylık tasarrufa minimum yaşam tarzı etkisiyle ulaşacak en verimli kesinti kombinasyonu
            </p>
          </div>
          <div className="flex items-center gap-2">
            <input
              value={cutTarget}
              onChange={(e) => setCutTarget(e.target.value)}
              className={`w-28 px-3 py-1.5 rounded-xl border text-xs font-bold tabular-nums outline-none ${
                isDark ? 'bg-slate-950/70 border-white/10' : 'bg-white border-slate-200'
              }`}
            />
            <button
              onClick={handleSolveKnapsack}
              className="px-3.5 py-1.5 rounded-xl bg-violet-600 hover:bg-violet-500 text-white text-xs font-semibold"
            >
              Optimal Planı Bul
            </button>
          </div>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3 mb-3">
          {activeKnapsack.selectedItems.map((it) => (
            <div
              key={it.id}
              className={`p-3 rounded-xl border ${
                isDark ? 'bg-white/[0.03] border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div className="flex items-center justify-between gap-2 mb-1">
                <span className="text-[12.5px] font-bold flex items-center gap-1.5">
                  <CheckCircle2 size={14} className="text-emerald-400 shrink-0" />
                  <span>{it.title}</span>
                </span>
                <span className="text-[12px] font-bold text-emerald-400 tabular-nums whitespace-nowrap shrink-0">
                  -{formatCurrency(it.maxCutAmount, privacyMode)}
                </span>
              </div>
              <div className="text-[11px] text-slate-400">
                Etki Skoru: {it.lifestyleImpact}/100 • {it.actionTip}
              </div>
            </div>
          ))}
        </div>
        <div className="text-[12px] text-slate-400 flex flex-wrap justify-between border-t border-white/10 pt-2.5">
          <span>
            Önerilen Aylık Tasarruf:{' '}
            <strong className="text-emerald-400 tabular-nums">
              {formatCurrency(activeKnapsack.achievedMonthlySavings, privacyMode)}
            </strong>{' '}
            (Yıllık: {formatCurrency(activeKnapsack.annualSavings, privacyMode)})
          </span>
          <span className="tabular-nums text-[11px]">
            {activeKnapsack.selectedItems.length} kesinti önerisi seçildi • Yaşam Etkisi: {activeKnapsack.totalLifestyleImpact} puan
          </span>
        </div>
      </GlassCard>

      {/* 5. Dynamic Insights & Z-Score Cards */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {data.insights.map((ins, i) => {
          const isDanger = ins.severity === 'DANGER';
          const isWarn = ins.severity === 'WARNING';
          const color = isDanger ? '#EF4444' : isWarn ? '#F59E0B' : ins.severity === 'SUCCESS' ? '#10B981' : '#38BDF8';
          const Icon = isDanger || isWarn ? AlertTriangle : ins.severity === 'SUCCESS' ? Sparkles : Info;
          return (
            <GlassCard key={i} hoverable>
              <div className="flex items-start gap-3">
                <span
                  className="w-8 h-8 rounded-xl flex items-center justify-center shrink-0 mt-0.5"
                  style={{ backgroundColor: `${color}1F`, color }}
                >
                  <Icon size={16} />
                </span>
                <div className="min-w-0">
                  <div className="flex items-center gap-2 flex-wrap">
                    <span className="text-[10px] font-bold uppercase tracking-wider px-2 py-0.5 rounded-full" style={{ backgroundColor: `${color}20`, color }}>
                      {ins.typeLabel}
                    </span>
                    <span className="text-[13.5px] font-bold">{ins.title}</span>
                  </div>
                  <p className="text-[12.5px] text-slate-400 mt-1.5 leading-relaxed">{ins.message}</p>
                </div>
              </div>
            </GlassCard>
          );
        })}
      </div>
    </div>
  );
}
