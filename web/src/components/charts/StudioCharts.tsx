import React, { useId, useMemo, useState } from 'react';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Sector,
  Tooltip,
  BarChart,
  Bar,
  LabelList,
  XAxis,
  YAxis,
  CartesianGrid,
  ReferenceLine,
  ComposedChart,
  Area,
} from 'recharts';
import { RefreshCw, BarChart3, PieChart as PieIcon, Activity, Target, Calendar } from 'lucide-react';
import { AnalyticsPayload, DonutSlice, GoalItem, TrendBar } from '../../types';
import { useTheme } from '../../context/ThemeContext';
import { formatCompactCurrency, formatCurrency, formatPercent, formatSignedPercent } from '../../utils/format';
import { GlassCard } from '../GlassCard';
import { CategoryIcon } from '../CategoryIcon';

/* 1. Multi-Stop SVG Area Sparkline with Interactive Hover Tooltips */
export function SparklineSvg({
  data,
  color,
  labels,
}: {
  data: number[];
  color: string;
  labels?: string[];
}) {
  const { isDark, privacyMode } = useTheme();
  const uid = useId().replace(/:/g, '');
  const [hoverIdx, setHoverIdx] = useState<number | null>(null);

  const safe = data && data.length >= 2 ? data : [0, 0, 0, 0, 0];
  const min = Math.min(...safe);
  const max = Math.max(...safe);
  const span = Math.max(1, max - min);
  const w = 180;
  const h = 36;
  const padY = 6;

  const pts = safe.map((v, i) => ({
    val: v,
    x: (i / (safe.length - 1)) * (w - 10) + 4,
    y: h - padY - ((v - min) / span) * (h - padY * 2),
  }));

  let lineD = `M ${pts[0].x.toFixed(1)} ${pts[0].y.toFixed(1)}`;
  for (let i = 0; i < pts.length - 1; i++) {
    const cx = (pts[i].x + pts[i + 1].x) / 2;
    lineD += ` C ${cx.toFixed(1)} ${pts[i].y.toFixed(1)}, ${cx.toFixed(1)} ${pts[i + 1].y.toFixed(1)}, ${pts[i + 1].x.toFixed(1)} ${pts[i + 1].y.toFixed(1)}`;
  }
  const areaD = `${lineD} L ${pts[pts.length - 1].x.toFixed(1)} ${h} L ${pts[0].x.toFixed(1)} ${h} Z`;
  const last = pts[pts.length - 1];
  const activePt = hoverIdx != null ? pts[hoverIdx] : null;
  const gradId = `sp-${uid}`;

  return (
    <div className="relative pt-1">
      {activePt && (
        <div
          className={`pointer-events-none absolute -top-6 z-20 px-2 py-0.5 rounded-lg border text-[10px] font-bold tabular-nums shadow-lg whitespace-nowrap -translate-x-1/2 ${
            isDark
              ? 'bg-slate-900/95 border-white/15 text-slate-100'
              : 'bg-white/95 border-slate-200 text-slate-900'
          }`}
          style={{ left: `${(activePt.x / w) * 100}%` }}
        >
          {labels && labels[hoverIdx!] ? `${labels[hoverIdx!]}: ` : ''}
          {formatCompactCurrency(activePt.val, privacyMode)}
        </div>
      )}
      <svg viewBox={`0 0 ${w} ${h}`} className="w-full h-8 overflow-visible">
        <defs>
          <linearGradient id={gradId} x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor={color} stopOpacity={0.38} />
            <stop offset="55%" stopColor={color} stopOpacity={0.14} />
            <stop offset="100%" stopColor={color} stopOpacity={0.0} />
          </linearGradient>
        </defs>
        <path d={areaD} fill={`url(#${gradId})`} />
        <path d={lineD} fill="none" stroke={color} strokeWidth={2.2} strokeLinecap="round" />
        {activePt && (
          <line
            x1={activePt.x}
            y1={2}
            x2={activePt.x}
            y2={h}
            stroke={color}
            strokeWidth={1}
            strokeDasharray="2 2"
            opacity={0.65}
          />
        )}
        <circle cx={last.x} cy={last.y} r={4} fill={color} opacity={0.3} />
        <circle cx={last.x} cy={last.y} r={2.2} fill="#FFFFFF" stroke={color} strokeWidth={1.6} />
        {pts.map((p, i) => (
          <g key={i}>
            {hoverIdx === i && (
              <circle cx={p.x} cy={p.y} r={3.5} fill="#FFFFFF" stroke={color} strokeWidth={2} />
            )}
            <rect
              x={p.x - w / (pts.length * 2)}
              y={0}
              width={w / pts.length}
              height={h}
              fill="transparent"
              className="cursor-pointer"
              onMouseEnter={() => setHoverIdx(i)}
              onMouseLeave={() => setHoverIdx(null)}
            />
          </g>
        ))}
      </svg>
    </div>
  );
}

/* 2. Interactive 3D-Styled Slim Donut Chart */
export function DonutChartCard({
  slices,
  total,
  diffMode,
  hideRent,
}: {
  slices: DonutSlice[];
  total: number;
  diffMode: boolean;
  hideRent: boolean;
}) {
  const { isDark, privacyMode } = useTheme();
  const [hoveredCat, setHoveredCat] = useState<string | null>(null);
  const activeIdx = slices.findIndex((s) => s.category === hoveredCat);
  const activeSlice = activeIdx >= 0 ? slices[activeIdx] : null;

  const renderActiveSector = (props: any) => {
    const { cx, cy, innerRadius, outerRadius, startAngle, endAngle, fill } = props;
    return (
      <g>
        <Sector
          cx={cx}
          cy={cy}
          innerRadius={innerRadius - 2}
          outerRadius={outerRadius + 6}
          startAngle={startAngle}
          endAngle={endAngle}
          cornerRadius={7}
          fill={fill}
        />
        <Sector
          cx={cx}
          cy={cy}
          innerRadius={outerRadius + 9}
          outerRadius={outerRadius + 12}
          startAngle={startAngle}
          endAngle={endAngle}
          cornerRadius={3}
          fill={fill}
          fillOpacity={0.45}
        />
      </g>
    );
  };

  return (
    <GlassCard className="flex flex-col justify-between h-full">
      <div className="flex items-center justify-between mb-3">
        <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
          <PieIcon size={16} className="text-sky-500" />
          <span>Kategori Dağılımı</span>
          {hideRent && (
            <span className="text-[11px] px-2 py-0.5 rounded-full bg-sky-500/15 text-sky-400 border border-sky-400/30">
              Kira Hariç
            </span>
          )}
        </div>
      </div>

      {slices.length === 0 ? (
        <div className="h-64 flex items-center justify-center text-sm text-slate-500">
          Bu dönem için harcama kaydı yok.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
          {/* Donut Ring */}
          <div className="md:col-span-5 relative h-60 flex items-center justify-center">
            <div
              className="pointer-events-none absolute w-32 h-32 rounded-full blur-2xl opacity-25"
              style={{ backgroundColor: activeSlice ? activeSlice.color : '#38BDF8' }}
            />
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={slices}
                  dataKey="amount"
                  nameKey="displayName"
                  cx="50%"
                  cy="50%"
                  innerRadius={64}
                  outerRadius={86}
                  paddingAngle={slices.length > 1 ? 3 : 0}
                  cornerRadius={6}
                  stroke="none"
                  activeIndex={activeIdx >= 0 ? activeIdx : undefined}
                  activeShape={renderActiveSector}
                  onMouseEnter={(_, idx) => setHoveredCat(slices[idx]?.category || null)}
                  onMouseLeave={() => setHoveredCat(null)}
                >
                  {slices.map((s) => (
                    <Cell
                      key={s.category}
                      fill={s.color}
                      opacity={hoveredCat && hoveredCat !== s.category ? 0.45 : 1}
                      style={{ cursor: 'pointer', transition: 'opacity 160ms ease' }}
                    />
                  ))}
                </Pie>
                <Tooltip wrapperStyle={{ display: 'none' }} />
              </PieChart>
            </ResponsiveContainer>
            {/* Crossfading Single Center Label (zero overlap guaranteed) */}
            <div className="pointer-events-none absolute inset-0 flex items-center justify-center px-3">
              <div className="relative w-28 h-20 flex items-center justify-center text-center">
                {/* Default Total Layer */}
                <div
                  className={`absolute inset-0 flex flex-col items-center justify-center transition-all duration-200 ${
                    activeSlice ? 'opacity-0 scale-95' : 'opacity-100 scale-100'
                  }`}
                >
                  <span className="text-[11px] font-semibold text-slate-400">
                    Toplam
                  </span>
                  <span className="font-display font-bold text-[14.5px] tabular-nums mt-0.5">
                    {formatCurrency(total, privacyMode)}
                  </span>
                </div>

                {/* Hovered Category Layer (crossfade cleanly, never overlaps default Toplam) */}
                <div
                  className={`absolute inset-0 flex flex-col items-center justify-center transition-all duration-200 ${
                    activeSlice ? 'opacity-100 scale-100' : 'opacity-0 scale-95'
                  }`}
                >
                  {activeSlice && (
                    <>
                      <span
                        className="text-[11px] font-bold truncate max-w-full"
                        style={{ color: activeSlice.color }}
                      >
                        {activeSlice.displayName}
                      </span>
                      <span className="font-display font-bold text-[14.5px] tabular-nums mt-0.5">
                        {formatCurrency(activeSlice.amount, privacyMode)}
                      </span>
                      <span className="text-[11px] font-semibold text-slate-400 tabular-nums">
                        {formatPercent(activeSlice.percent)}
                      </span>
                    </>
                  )}
                </div>
              </div>
            </div>
          </div>

          {/* Interactive Legend Breakdown */}
          <div className="md:col-span-7 space-y-2">
            {slices.map((s) => {
              const isAct = hoveredCat === s.category;
              return (
                <div
                  key={s.category}
                  onMouseEnter={() => setHoveredCat(s.category)}
                  onMouseLeave={() => setHoveredCat(null)}
                  className={`px-2.5 py-1.5 rounded-xl cursor-pointer transition-colors ${
                    isAct
                      ? isDark
                        ? 'bg-white/10'
                        : 'bg-slate-100'
                      : 'hover:bg-white/5'
                  }`}
                >
                  <div className="flex items-center justify-between text-[12px] mb-1">
                    <span className="flex items-center gap-2 font-semibold">
                      <CategoryIcon category={s.category} color={s.color} size={13} badgeSize="sm" />
                      <span>
                        {s.displayName}{' '}
                        <span className="text-slate-400 font-medium tabular-nums">
                          ({formatPercent(s.percent)})
                        </span>
                      </span>
                    </span>
                    <span className="font-semibold tabular-nums flex items-center gap-1.5">
                      <span>{formatCurrency(s.amount, privacyMode)}</span>
                      {diffMode && s.diffAmount != null && Math.abs(s.diffAmount) >= 1 && (
                        <span
                          className={`text-[10px] font-bold ${
                            s.diffAmount > 0 ? 'text-amber-400' : 'text-emerald-400'
                          }`}
                        >
                          ({s.diffAmount > 0 ? '+' : ''}
                          {formatCompactCurrency(s.diffAmount, privacyMode)})
                        </span>
                      )}
                    </span>
                  </div>
                  <div className={`h-1 rounded-full overflow-hidden ${isDark ? 'bg-white/10' : 'bg-slate-200'}`}>
                    <div
                      className="h-full rounded-full transition-all duration-300"
                      style={{ width: `${Math.max(3, s.percent)}%`, backgroundColor: s.color }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}
    </GlassCard>
  );
}

/* 3. Gradient Monthly Trend Bar Chart synced with Sabit Kirayı Gizle */
export function TrendBarChartCard({
  bars,
  hideRent,
  onToggleHideRent,
}: {
  bars: TrendBar[];
  hideRent: boolean;
  onToggleHideRent: () => void;
}) {
  const { isDark, privacyMode } = useTheme();
  const visibleBars = useMemo(() => {
    const active = bars.filter((b) => b.total > 0.01);
    return active.length > 0 ? active : bars;
  }, [bars]);

  const avg = useMemo(() => {
    if (!visibleBars.length) return 0;
    return visibleBars.reduce((a, b) => a + b.total, 0) / visibleBars.length;
  }, [visibleBars]);

  const compactMode = visibleBars.length > 7;

  const renderBarTopPill = (props: any) => {
    const { x, y, width, value } = props;
    if (value == null || width <= 0) return null;
    const numVal = Number(value);
    const text = privacyMode
      ? '•••• ₺'
      : compactMode
      ? `${(numVal / 1000).toFixed(1).replace('.', ',')}k`
      : `${Math.round(numVal).toLocaleString('tr-TR')} ₺`;
    const pillW = compactMode ? Math.max(36, text.length * 5.6 + 8) : Math.max(48, text.length * 6.4 + 14);
    const pillX = x + width / 2 - pillW / 2;
    const pillY = Math.max(2, y - 22);
    return (
      <g className="pointer-events-none">
        <rect
          x={pillX}
          y={pillY}
          width={pillW}
          height={compactMode ? 16 : 18}
          rx={8}
          fill={isDark ? 'rgba(15, 23, 42, 0.92)' : 'rgba(255, 255, 255, 0.95)'}
          stroke={isDark ? 'rgba(56, 189, 248, 0.35)' : 'rgba(37, 99, 235, 0.25)'}
          strokeWidth={1}
        />
        <text
          x={x + width / 2}
          y={pillY + (compactMode ? 11.2 : 12.5)}
          textAnchor="middle"
          fill={isDark ? '#E2E8F0' : '#0F172A'}
          fontSize={compactMode ? 9 : 10}
          fontWeight={700}
          className="tabular-nums"
        >
          {text}
        </text>
      </g>
    );
  };

  return (
    <GlassCard className="flex flex-col justify-between h-full">
      <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
        <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
          <BarChart3 size={16} className="text-sky-500" />
          <span>Aylık Harcama Trendi</span>
          {avg > 0 && (
            <span className="text-[11px] px-2 py-0.5 rounded-full bg-sky-500/15 text-sky-400 border border-sky-400/30 font-bold tabular-nums">
              Ort: {formatCurrency(avg, privacyMode)}
            </span>
          )}
        </div>
        <button
          onClick={onToggleHideRent}
          className="inline-flex items-center gap-2 text-[12px] font-semibold text-slate-400 hover:text-slate-200 transition-colors"
        >
          <span>Sabit Kirayı Gizle</span>
          <span
            className={`w-9 h-5 rounded-full p-0.5 transition-colors flex items-center ${
              hideRent ? 'bg-sky-500 justify-end' : isDark ? 'bg-white/15 justify-start' : 'bg-slate-300 justify-start'
            }`}
          >
            <span className="w-4 h-4 rounded-full bg-white shadow" />
          </span>
        </button>
      </div>

      <div className="h-64 w-full">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart data={visibleBars} margin={{ top: 32, right: 12, left: -12, bottom: 4 }}>
            <defs>
              <linearGradient id="monetraBarGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#38BDF8" />
                <stop offset="55%" stopColor="#3B82F6" />
                <stop offset="100%" stopColor="#1D4ED8" />
              </linearGradient>
            </defs>
            <CartesianGrid
              strokeDasharray="4 4"
              vertical={false}
              stroke={isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)'}
            />
            <XAxis
              dataKey="label"
              interval={0}
              angle={compactMode ? -24 : 0}
              textAnchor={compactMode ? 'end' : 'middle'}
              height={compactMode ? 36 : 26}
              tick={{ fill: '#94A3B8', fontSize: compactMode ? 9.5 : 11, fontWeight: 500 }}
              axisLine={false}
              tickLine={false}
            />
            <YAxis
              tick={{ fill: '#94A3B8', fontSize: 11 }}
              axisLine={false}
              tickLine={false}
              tickFormatter={(v) => (privacyMode ? '•••' : `${Math.round(v / 1000)}k`)}
            />
            {avg > 0 && (
              <ReferenceLine
                y={avg}
                stroke="#38BDF8"
                strokeDasharray="5 4"
                strokeWidth={1.5}
                strokeOpacity={0.85}
              />
            )}
            <Tooltip
              cursor={{ fill: isDark ? 'rgba(255,255,255,0.04)' : 'rgba(15,23,42,0.04)' }}
              content={({ active, payload }) => {
                if (!active || !payload?.length) return null;
                const b = payload[0].payload as TrendBar;
                return (
                  <div
                    className={`px-3 py-2.5 rounded-xl border text-xs shadow-xl backdrop-blur-xl ${
                      isDark
                        ? 'bg-slate-900/95 border-white/15 text-slate-100'
                        : 'bg-white/95 border-slate-200 text-slate-900'
                    }`}
                  >
                    <div className="font-bold text-sky-400">{b.label}</div>
                    <div className="font-bold text-sm tabular-nums mt-0.5">
                      {formatCurrency(b.total, privacyMode)}
                    </div>
                    <div className="text-slate-400 mt-0.5">
                      {b.billCount} fatura • En yüksek: {b.topCategory}
                    </div>
                    {b.diffAmount != null && (
                      <div className={`font-semibold mt-0.5 ${b.diffAmount > 0 ? 'text-amber-400' : 'text-emerald-400'}`}>
                        Önceki aya göre: {b.diffAmount >= 0 ? '+' : ''}
                        {formatCurrency(b.diffAmount, privacyMode)} ({formatSignedPercent(b.diffPct || 0)})
                      </div>
                    )}
                  </div>
                );
              }}
            />
            <Bar
              dataKey="total"
              fill="url(#monetraBarGrad)"
              radius={[8, 8, 2, 2]}
              maxBarSize={46}
            >
              <LabelList dataKey="total" content={renderBarTopPill} />
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      </div>
    </GlassCard>
  );
}

/* 4. Financial Health Score Semi-Circular SVG Gauge */
export function HealthScoreGauge({
  score,
  label,
  color,
  bullets,
}: {
  score: number;
  label: string;
  color: string;
  bullets: string[];
}) {
  const { isDark } = useTheme();
  const radius = 84;
  const cx = 110;
  const cy = 104;
  const clamped = Math.max(0, Math.min(100, score));
  const angle = Math.PI - (clamped / 100) * Math.PI;
  const nx = cx + (radius - 14) * Math.cos(angle);
  const ny = cy - (radius - 14) * Math.sin(angle);

  return (
    <GlassCard className="flex flex-col justify-between h-full">
      <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
        <Activity size={16} style={{ color }} />
        <span>Finansal Sağlık Skoru (0–100)</span>
      </div>

      <div className="flex flex-col items-center my-2 relative">
        <svg viewBox="0 0 220 132" className="w-60 h-34 overflow-visible">
          <defs>
            <linearGradient id="healthArcGrad" x1="0%" y1="0%" x2="100%" y2="0%">
              <stop offset="0%" stopColor="#EF4444" />
              <stop offset="38%" stopColor="#F59E0B" />
              <stop offset="72%" stopColor="#38BDF8" />
              <stop offset="100%" stopColor="#10B981" />
            </linearGradient>
          </defs>
          {/* Outer Concentric Breathing Pulse Rings */}
          <path
            d={`M ${cx - (radius + 14)} ${cy} A ${radius + 14} ${radius + 14} 0 0 1 ${cx + (radius + 14)} ${cy}`}
            fill="none"
            stroke={color}
            strokeWidth={2}
            strokeLinecap="round"
            opacity={0.22}
          >
            <animate attributeName="opacity" values="0.10;0.38;0.10" dur="3s" repeatCount="indefinite" />
            <animate attributeName="stroke-width" values="1.5;3.5;1.5" dur="3s" repeatCount="indefinite" />
          </path>
          <path
            d={`M ${cx - (radius + 22)} ${cy} A ${radius + 22} ${radius + 22} 0 0 1 ${cx + (radius + 22)} ${cy}`}
            fill="none"
            stroke={color}
            strokeWidth={1}
            strokeDasharray="4 6"
            opacity={0.18}
          >
            <animate attributeName="opacity" values="0.06;0.26;0.06" dur="4s" repeatCount="indefinite" />
          </path>
          {/* Background Track */}
          <path
            d={`M ${cx - radius} ${cy} A ${radius} ${radius} 0 0 1 ${cx + radius} ${cy}`}
            fill="none"
            stroke={isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)'}
            strokeWidth={14}
            strokeLinecap="round"
          />
          {/* Colored Arc */}
          <path
            d={`M ${cx - radius} ${cy} A ${radius} ${radius} 0 0 1 ${cx + radius} ${cy}`}
            fill="none"
            stroke="url(#healthArcGrad)"
            strokeWidth={14}
            strokeLinecap="round"
            strokeDasharray={`${(clamped / 100) * (Math.PI * radius)} ${Math.PI * radius}`}
          />
          {/* Needle */}
          <line
            x1={cx}
            y1={cy}
            x2={nx}
            y2={ny}
            stroke={isDark ? '#F8FAFC' : '#0F172A'}
            strokeWidth={3}
            strokeLinecap="round"
          />
          <circle cx={cx} cy={cy} r={6} fill={color} />
          <text
            x={cx}
            y={cy + 22}
            textAnchor="middle"
            fill={isDark ? '#F8FAFC' : '#0F172A'}
            className="font-display font-extrabold text-[22px] tabular-nums"
          >
            {clamped}
          </text>
        </svg>
        <span
          className="px-3 py-0.5 rounded-full text-[12px] font-bold border"
          style={{
            backgroundColor: `${color}20`,
            borderColor: `${color}55`,
            color,
          }}
        >
          {label} • {clamped}/100
        </span>
      </div>

      <div className={`pt-3 border-t space-y-1.5 text-[12px] ${isDark ? 'border-white/10 text-slate-300' : 'border-slate-200 text-slate-600'}`}>
        {bullets.map((b, i) => (
          <div key={i} className="flex items-start gap-2">
            <span className="mt-1.5 w-1.5 h-1.5 rounded-full shrink-0" style={{ backgroundColor: color }} />
            <span>{b}</span>
          </div>
        ))}
      </div>
    </GlassCard>
  );
}

/* 5. True Multi-Node Curved SVG Sankey Cash-Flow Diagram */
export function SankeySvgChart({ sankey }: { sankey: AnalyticsPayload['sankey'] }) {
  const { isDark, privacyMode } = useTheme();
  const [hoveredId, setHoveredId] = useState<string | null>(null);

  const w = 820;
  const h = 256;
  const topY = 16;
  const usableH = h - 32;
  const srcX = 166;
  const srcW = 14;
  const dstX = 584;
  const dstW = 14;

  const nodes = sankey.nodes || [];
  const gap = 16;
  const availH = Math.max(60, usableH - gap * Math.max(0, nodes.length - 1));
  const totalOut = Math.max(1, nodes.reduce((a, n) => a + n.amount, 0));

  const rawSpans = nodes.map((n) => Math.max(24, (n.amount / totalOut) * availH));
  const rawSum = rawSpans.reduce((a, b) => a + b, 0);
  const norm = rawSum > availH ? availH / rawSum : 1;

  // Vertically center both source bar and target nodes with identical total height
  const totalDstStackH =
    nodes.length > 0
      ? rawSpans.reduce((acc, s) => acc + s * norm, 0) + gap * Math.max(0, nodes.length - 1)
      : usableH;
  const stackTop = topY + Math.max(0, (usableH - totalDstStackH) / 2);
  const srcTop = stackTop;
  const srcH = Math.max(60, totalDstStackH);

  let curSrcY = srcTop;
  let curDstY = stackTop;

  const computed = nodes.map((n, i) => {
    const sh = i === nodes.length - 1 ? srcTop + srcH - curSrcY : (n.amount / totalOut) * srcH;
    const dh = rawSpans[i] * norm;
    const x1 = srcX + srcW + 2;
    const x2 = dstX - 2;
    const cx = (x1 + x2) / 2;
    const pathD = [
      `M ${x1} ${curSrcY}`,
      `C ${cx} ${curSrcY}, ${cx} ${curDstY}, ${x2} ${curDstY}`,
      `L ${x2} ${curDstY + dh}`,
      `C ${cx} ${curDstY + dh}, ${cx} ${curSrcY + sh}, ${x1} ${curSrcY + sh}`,
      'Z',
    ].join(' ');
    const srcMid = curSrcY + sh / 2;
    const dstMid = curDstY + dh / 2;
    const pulseD = `M ${x1} ${srcMid} C ${cx} ${srcMid}, ${cx} ${dstMid}, ${x2} ${dstMid}`;
    const item = { ...n, dstY: curDstY, dstH: dh, pathD, pulseD, dstMid };
    curSrcY += sh;
    curDstY += dh + gap;
    return item;
  });

  const hoveredItem = computed.find((c) => c.id === hoveredId) || null;

  return (
    <GlassCard className="relative">
      <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
        <div>
          <div className="text-[13px] font-semibold text-slate-500 dark:text-slate-400">
            Nakit Akışı & Sankey Dağılım Diyagramı
          </div>
          <div className="text-[12px] text-slate-500">
            Aylık gelirin kira, faturalar, tasarruf ve kalan nakite kıvrımlı akış dağılımı
          </div>
        </div>
        {hoveredItem && (
          <div
            className="px-3 py-1 rounded-full border text-xs font-bold tabular-nums shadow-sm transition-all"
            style={{
              backgroundColor: `${hoveredItem.color}22`,
              borderColor: `${hoveredItem.color}65`,
              color: hoveredItem.color,
            }}
          >
            {hoveredItem.label}: {formatCurrency(hoveredItem.amount, privacyMode)} ({formatPercent(hoveredItem.pct)})
          </div>
        )}
      </div>

      <div className="w-full flex justify-center">
      <svg viewBox={`0 0 ${w} ${h}`} className="w-full max-w-[920px] h-64 overflow-visible">
        <defs>
          {computed.map((n) => (
            <linearGradient key={`sg-${n.id}`} id={`sg-${n.id}`} x1="0%" y1="0%" x2="100%" y2="0%">
              <stop
                offset="0%"
                stopColor="#10B981"
                stopOpacity={hoveredId === n.id ? 0.72 : 0.45}
              />
              <stop
                offset="100%"
                stopColor={n.color}
                stopOpacity={hoveredId === n.id ? 0.88 : 0.58}
              />
            </linearGradient>
          ))}
        </defs>

        {/* Source Node (Aylik Gelir) */}
        <text x={24} y={srcTop + srcH / 2 - 6} fill={isDark ? '#94A3B8' : '#475569'} fontSize={12} fontWeight={600}>
          {sankey.sourceLabel}
        </text>
        <text x={24} y={srcTop + srcH / 2 + 14} fill="#10B981" fontSize={15} fontWeight={700} className="tabular-nums">
          {formatCurrency(sankey.sourceTotal, privacyMode)}
        </text>
        <rect x={srcX} y={srcTop} width={srcW} height={srcH} rx={7} fill="#10B981" />

        {/* Ribbons, Animated Flow Pulses & Glowing Particles */}
        {computed.map((n, idx) => {
          const isHov = hoveredId === n.id;
          const pId = `sk-p-${n.id}`;
          return (
            <g
              key={n.id}
              onMouseEnter={() => setHoveredId(n.id)}
              onMouseLeave={() => setHoveredId(null)}
              className="cursor-pointer"
            >
              <path
                d={n.pathD}
                fill={`url(#sg-${n.id})`}
                stroke={isHov ? n.color : isDark ? 'rgba(255,255,255,0.10)' : 'rgba(15,23,42,0.08)'}
                strokeWidth={isHov ? 1.6 : 0.7}
                opacity={hoveredId && !isHov ? 0.42 : 1}
                style={{ transition: 'all 180ms ease' }}
              />
              {/* Animated Light Pulse Path + Flowing Particle Orb */}
              <path
                id={pId}
                d={n.pulseD}
                fill="none"
                stroke={isDark ? '#FFFFFF' : n.color}
                strokeWidth={isHov ? 2.8 : 1.8}
                strokeLinecap="round"
                opacity={isHov ? 0.92 : 0.58}
                className="sankey-flow-pulse pointer-events-none"
                style={{ animationDelay: `${idx * 0.45}s` }}
              />
              <circle r={isHov ? 4.2 : 3} fill="#FFFFFF" opacity={0.9} className="pointer-events-none">
                <animateMotion dur={`${2.4 + idx * 0.35}s`} repeatCount="indefinite" begin={`${idx * 0.4}s`}>
                  <mpath href={`#${pId}`} />
                </animateMotion>
              </circle>
              <rect x={dstX} y={n.dstY} width={dstW} height={n.dstH} rx={6} fill={n.color} />
              <text
                x={dstX + dstW + 14}
                y={n.dstY + n.dstH / 2 - 2}
                fill={isDark ? '#F8FAFC' : '#0F172A'}
                fontSize={12.5}
                fontWeight={600}
              >
                {n.label} ({formatPercent(n.pct)})
              </text>
              <text
                x={dstX + dstW + 14}
                y={n.dstY + n.dstH / 2 + 14}
                fill={isHov ? n.color : isDark ? '#94A3B8' : '#64748B'}
                fontSize={12}
                fontWeight={600}
                className="tabular-nums"
              >
                {formatCurrency(n.amount, privacyMode)}
              </text>
            </g>
          );
        })}
      </svg>
      </div>
    </GlassCard>
  );
}

/* 6. True SVG Fan Polygon Monte Carlo 1,000-Iteration Probability Cone Chart */
export function MonteCarloChartCard({
  mc,
  onResimulate,
}: {
  mc: AnalyticsPayload['monteCarlo'];
  onResimulate: () => void;
}) {
  const { isDark, privacyMode } = useTheme();
  const uid = useId().replace(/:/g, '');
  const [hoverIdx, setHoverIdx] = useState<number | null>(null);

  const series = mc.series || [];
  const W = 780;
  const H = 250;
  const padL = 62;
  const padR = 24;
  const padT = 18;
  const padB = 30;
  const plotW = W - padL - padR;
  const plotH = H - padT - padB;

  const { coords, minVal, maxVal, gridTicks } = useMemo(() => {
    if (!series.length) {
      return { coords: [], minVal: 0, maxVal: 100, gridTicks: [0, 50, 100] };
    }
    const vals = series.flatMap((s) => [s.p10, s.p50, s.p90]);
    const rawMin = Math.min(...vals);
    const rawMax = Math.max(...vals);
    const pad = Math.max(1000, (rawMax - rawMin) * 0.08);
    const mn = Math.max(0, Math.floor((rawMin - pad) / 1000) * 1000);
    const mx = Math.ceil((rawMax + pad) / 1000) * 1000;
    const span = Math.max(1, mx - mn);

    const mapY = (v: number) => padT + plotH - ((v - mn) / span) * plotH;
    const mapX = (i: number) => padL + (i / Math.max(1, series.length - 1)) * plotW;

    const c = series.map((pt, i) => ({
      ...pt,
      x: mapX(i),
      y10: mapY(pt.p10),
      y50: mapY(pt.p50),
      y90: mapY(pt.p90),
    }));

    const ticks = [0, 0.25, 0.5, 0.75, 1].map((t) => ({
      val: mn + span * t,
      y: mapY(mn + span * t),
    }));

    return { coords: c, minVal: mn, maxVal: mx, gridTicks: ticks };
  }, [series, plotW, plotH]);

  const smoothLine = (pts: { x: number; y: number }[]) => {
    if (!pts.length) return '';
    let d = `M ${pts[0].x.toFixed(1)} ${pts[0].y.toFixed(1)}`;
    for (let i = 0; i < pts.length - 1; i++) {
      const cx = (pts[i].x + pts[i + 1].x) / 2;
      d += ` C ${cx.toFixed(1)} ${pts[i].y.toFixed(1)}, ${cx.toFixed(1)} ${pts[i + 1].y.toFixed(1)}, ${pts[i + 1].x.toFixed(1)} ${pts[i + 1].y.toFixed(1)}`;
    }
    return d;
  };

  const p90Line = smoothLine(coords.map((c) => ({ x: c.x, y: c.y90 })));
  const p50Line = smoothLine(coords.map((c) => ({ x: c.x, y: c.y50 })));
  const p10Line = smoothLine(coords.map((c) => ({ x: c.x, y: c.y10 })));

  // Closed polygon fan between P90 upper bound and P10 lower bound
  const fanPolygonPath = useMemo(() => {
    if (!coords.length) return '';
    let top = `M ${coords[0].x.toFixed(1)} ${coords[0].y90.toFixed(1)}`;
    for (let i = 0; i < coords.length - 1; i++) {
      const cx = (coords[i].x + coords[i + 1].x) / 2;
      top += ` C ${cx.toFixed(1)} ${coords[i].y90.toFixed(1)}, ${cx.toFixed(1)} ${coords[i + 1].y90.toFixed(1)}, ${coords[i + 1].x.toFixed(1)} ${coords[i + 1].y90.toFixed(1)}`;
    }
    const last = coords[coords.length - 1];
    let bot = ` L ${last.x.toFixed(1)} ${last.y10.toFixed(1)}`;
    for (let i = coords.length - 1; i > 0; i--) {
      const cx = (coords[i].x + coords[i - 1].x) / 2;
      bot += ` C ${cx.toFixed(1)} ${coords[i].y10.toFixed(1)}, ${cx.toFixed(1)} ${coords[i - 1].y10.toFixed(1)}, ${coords[i - 1].x.toFixed(1)} ${coords[i - 1].y10.toFixed(1)}`;
    }
    return `${top}${bot} Z`;
  }, [coords]);

  const activePt = hoverIdx != null ? coords[hoverIdx] : null;
  const coneGradId = `mc-fan-${uid}`;

  return (
    <GlassCard>
      <div className="flex flex-wrap items-center justify-between gap-3 mb-3">
        <div>
          <div className="text-[13px] font-semibold text-slate-500 dark:text-slate-400">
            Monte Carlo Finansal İkiz ({mc.iterations} Senaryo • 12 Aylık Olasılık Konisi)
          </div>
          <div className="flex flex-wrap items-center gap-3 text-[12px] mt-1">
            <span className="text-sky-400 font-semibold tabular-nums">
              12 Ay Medyan (P50): {formatCurrency(series[series.length - 1]?.p50 || 0, privacyMode)}
            </span>
            {mc.goalName && (
              <span className="px-2.5 py-0.5 rounded-full bg-emerald-500/15 border border-emerald-400/30 text-emerald-400 font-semibold tabular-nums">
                {mc.goalName} Olasılığı: {formatPercent(mc.goalHitProbabilityPct)}
              </span>
            )}
          </div>
        </div>
        <button
          onClick={onResimulate}
          className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold transition-colors ${
            isDark
              ? 'bg-white/5 border-white/10 hover:bg-white/10 text-slate-200'
              : 'bg-slate-100 border-slate-200 hover:bg-slate-200 text-slate-700'
          }`}
        >
          <RefreshCw size={13} />
          <span>Yeniden Simüle Et</span>
        </button>
      </div>

      <div className="relative">
        {/* Hover Crosshair Glass Tooltip */}
        {activePt && (
          <div
            className={`pointer-events-none absolute top-2 z-20 px-3.5 py-2.5 rounded-xl border text-xs shadow-2xl backdrop-blur-xl transition-all ${
              isDark ? 'bg-slate-900/95 border-white/15 text-slate-100' : 'bg-white/95 border-slate-200 text-slate-900'
            }`}
            style={{
              left: `${Math.min(72, Math.max(8, (activePt.x / W) * 100))}%`,
            }}
          >
            <div className="font-bold mb-1 flex items-center justify-between gap-4">
              <span>{activePt.label}</span>
              <span className="text-[10px] text-slate-400">Olasılık Konisi</span>
            </div>
            <div className="text-emerald-400 font-semibold tabular-nums">
              P90 İyimser: {formatCurrency(activePt.p90, privacyMode)}
            </div>
            <div className="text-sky-400 font-semibold tabular-nums">
              P50 Beklenen: {formatCurrency(activePt.p50, privacyMode)}
            </div>
            <div className="text-rose-400 font-semibold tabular-nums">
              P10 Stres: {formatCurrency(activePt.p10, privacyMode)}
            </div>
            <div className="mt-1 pt-1 border-t border-white/10 text-[10px] text-slate-400 tabular-nums">
              Aralık ({formatCompactCurrency(minVal, privacyMode)}–{formatCompactCurrency(maxVal, privacyMode)}): {formatCompactCurrency(Math.max(0, activePt.p90 - activePt.p10), privacyMode)}
            </div>
          </div>
        )}

        <svg
          viewBox={`0 0 ${W} ${H}`}
          className="w-full h-64 overflow-visible select-none"
          onMouseLeave={() => setHoverIdx(null)}
        >
          <defs>
            <linearGradient id={coneGradId} x1="0" y1="0" x2="1" y2="0">
              <stop offset="0%" stopColor="#38BDF8" stopOpacity={isDark ? 0.14 : 0.18} />
              <stop offset="55%" stopColor="#38BDF8" stopOpacity={isDark ? 0.24 : 0.26} />
              <stop offset="100%" stopColor="#10B981" stopOpacity={isDark ? 0.30 : 0.32} />
            </linearGradient>
          </defs>

          {/* Horizontal Dashed Grid & Y-Axis Labels */}
          {gridTicks.map((t: any, idx: number) => (
            <g key={idx}>
              <line
                x1={padL}
                y1={t.y}
                x2={W - padR}
                y2={t.y}
                stroke={isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)'}
                strokeDasharray="4 4"
              />
              <text
                x={padL - 8}
                y={t.y + 4}
                textAnchor="end"
                fill="#94A3B8"
                fontSize={10.5}
                className="tabular-nums"
              >
                {formatCompactCurrency(t.val, privacyMode)}
              </text>
            </g>
          ))}

          {/* Shaded P90–P10 Probability Cone Polygon */}
          {fanPolygonPath && <path d={fanPolygonPath} fill={`url(#${coneGradId})`} />}

          {/* P90, P50, P10 Smooth Curves */}
          {p90Line && (
            <path d={p90Line} fill="none" stroke="#10B981" strokeWidth={1.8} strokeDasharray="5 4" />
          )}
          {p10Line && (
            <path d={p10Line} fill="none" stroke="#EF4444" strokeWidth={1.8} strokeDasharray="4 4" />
          )}
          {p50Line && (
            <path d={p50Line} fill="none" stroke="#38BDF8" strokeWidth={2.8} strokeLinecap="round" />
          )}

          {/* X-Axis Labels */}
          {coords.map((c, i) => (
            <text
              key={i}
              x={c.x}
              y={H - 8}
              textAnchor="middle"
              fill={hoverIdx === i ? '#38BDF8' : '#94A3B8'}
              fontSize={10.5}
              fontWeight={hoverIdx === i ? 700 : 500}
            >
              {c.label}
            </text>
          ))}

          {/* Interactive Crosshair & Hover Hit-Strips */}
          {activePt && (
            <g className="pointer-events-none">
              <line
                x1={activePt.x}
                y1={padT}
                x2={activePt.x}
                y2={padT + plotH}
                stroke="#38BDF8"
                strokeWidth={1.4}
                strokeDasharray="4 4"
              />
              <circle cx={activePt.x} cy={activePt.y90} r={4.5} fill="#10B981" stroke="#FFF" strokeWidth={1.5} />
              <circle cx={activePt.x} cy={activePt.y50} r={5.5} fill="#38BDF8" stroke="#FFF" strokeWidth={2} />
              <circle cx={activePt.x} cy={activePt.y10} r={4.5} fill="#EF4444" stroke="#FFF" strokeWidth={1.5} />
            </g>
          )}

          {coords.map((c, i) => (
            <rect
              key={`hit-${i}`}
              x={c.x - plotW / Math.max(1, coords.length * 2)}
              y={padT}
              width={plotW / Math.max(1, coords.length)}
              height={plotH}
              fill="transparent"
              className="cursor-crosshair"
              onMouseEnter={() => setHoverIdx(i)}
            />
          ))}
        </svg>
      </div>
    </GlassCard>
  );
}

/* 7. Cash-Flow Bottleneck Radar Chart */
export function BottleneckRadarCard({ bottleneck }: { bottleneck: AnalyticsPayload['bottleneck'] }) {
  const { isDark, privacyMode } = useTheme();
  return (
    <GlassCard>
      <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
        <div>
          <div className="text-[13px] font-semibold text-slate-500 dark:text-slate-400">
            Nakit Akışı Darboğaz Radarı (Gün Bazlı Likidite Taraması)
          </div>
          <div className="text-[12px] text-amber-400 font-medium mt-0.5">
            {bottleneck.summaryAdvice}
          </div>
        </div>
        <span className="px-2.5 py-1 rounded-full text-[11px] font-bold bg-amber-500/15 border border-amber-400/30 text-amber-400 tabular-nums">
          Dip: {bottleneck.minCashDay}. gün ({formatCurrency(bottleneck.minProjectedCash, privacyMode)})
        </span>
      </div>

      <div className="h-52 w-full">
        <ResponsiveContainer width="100%" height="100%">
          <ComposedChart data={bottleneck.series} margin={{ top: 8, right: 12, left: 0, bottom: 0 }}>
            <defs>
              <linearGradient id="liqGrad" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="#3B82F6" stopOpacity={0.28} />
                <stop offset="100%" stopColor="#3B82F6" stopOpacity={0.02} />
              </linearGradient>
            </defs>
            <CartesianGrid strokeDasharray="4 4" vertical={false} stroke={isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)'} />
            <XAxis dataKey="day" tick={{ fill: '#94A3B8', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={(d) => `${d}.`} />
            <YAxis tick={{ fill: '#94A3B8', fontSize: 11 }} axisLine={false} tickLine={false} tickFormatter={(v) => formatCompactCurrency(v, privacyMode)} />
            <ReferenceLine y={bottleneck.safeBufferThreshold} stroke="#F59E0B" strokeDasharray="4 4" />
            <Tooltip
              content={({ active, payload }) => {
                if (!active || !payload?.length) return null;
                const d = payload[0].payload;
                return (
                  <div className={`px-3 py-2 rounded-xl border text-xs shadow-xl ${isDark ? 'bg-slate-900/95 border-white/15' : 'bg-white border-slate-200'}`}>
                    <div className="font-bold">Ayın {d.day}. Günü</div>
                    <div className="text-sky-400 tabular-nums">Tahmini Bakiye: {formatCurrency(d.cash, privacyMode)}</div>
                    {d.outflow > 0 && <div className="text-rose-400 tabular-nums">Çıkış Yükü: -{formatCurrency(d.outflow, privacyMode)}</div>}
                  </div>
                );
              }}
            />
            <Area type="monotone" dataKey="cash" stroke="#3B82F6" strokeWidth={2.2} fill="url(#liqGrad)" />
            <Bar dataKey="outflow" fill="#EF4444" opacity={0.55} maxBarSize={10} radius={[3, 3, 0, 0]} />
          </ComposedChart>
        </ResponsiveContainer>
      </div>
    </GlassCard>
  );
}

/* 8. Glowing Orbital Goal Progress Ring synchronized in real time with Savings Simulator */
export function OrbitalGoalRingCard({
  goals,
  simMonthlySavings,
  baseMonthlySurplus,
}: {
  goals: GoalItem[];
  simMonthlySavings: number;
  baseMonthlySurplus: number;
}) {
  const { isDark, privacyMode } = useTheme();
  const [selectedIdx, setSelectedIdx] = useState(0);
  const goal = goals[selectedIdx] || goals[0];

  if (!goal) return null;

  const pct = Math.max(0, Math.min(100, goal.completionPercent || 0));
  const remaining = Math.max(0, goal.targetAmount - goal.savedAmount);
  const baseSavePace = Math.max(3500, baseMonthlySurplus * 0.45);
  const activeSavePace = baseSavePace + Math.max(0, simMonthlySavings);

  const monthsBase = remaining / baseSavePace;
  const monthsSim = remaining / activeSavePace;
  const daysSaved = Math.max(0, Math.round((monthsBase - monthsSim) * 30));

  const targetEta = new Date();
  targetEta.setDate(targetEta.getDate() + Math.max(1, Math.round(monthsSim * 30)));
  const trMonths = ['Oca', 'Şub', 'Mar', 'Nis', 'May', 'Haz', 'Tem', 'Ağu', 'Eyl', 'Eki', 'Kas', 'Ara'];
  const etaStr = `${targetEta.getDate()} ${trMonths[targetEta.getMonth()]} ${targetEta.getFullYear()}`;

  const R = 64;
  const CX = 90;
  const CY = 90;
  const C = 2 * Math.PI * R;
  const dashLen = (pct / 100) * C;
  const endAngle = -Math.PI / 2 + (pct / 100) * 2 * Math.PI;
  const dotX = CX + R * Math.cos(endAngle);
  const dotY = CY + R * Math.sin(endAngle);

  // Projected orbital arc when simulation boost is applied over next 1 month
  const boostedPct = Math.min(100, ((goal.savedAmount + simMonthlySavings * 3) / Math.max(1, goal.targetAmount)) * 100);
  const boostedDash = (boostedPct / 100) * C;

  return (
    <GlassCard className="flex flex-col justify-between h-full">
      <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
        <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-500 dark:text-slate-400">
          <Target size={16} className="text-cyan-400" />
          <span>Orbital Hedef Halkası</span>
        </div>
        {goals.length > 1 && (
          <div className="flex gap-1">
            {goals.map((g, i) => (
              <button
                key={g.id}
                onClick={() => setSelectedIdx(i)}
                className={`px-2 py-0.5 rounded-full text-[10px] font-bold border transition-colors ${
                  i === selectedIdx
                    ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-400'
                    : isDark
                    ? 'border-white/10 text-slate-400 hover:text-slate-200'
                    : 'border-slate-200 text-slate-500'
                }`}
              >
                {g.name.split('/')[0].trim()}
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="flex flex-col sm:flex-row items-center gap-5 my-1">
        {/* Multi-Ring SVG Orbital Progress Ring */}
        <div className="relative shrink-0">
          <svg viewBox="0 0 180 180" className="w-40 h-40 overflow-visible">
            <defs>
              <linearGradient id="orbitalGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                <stop offset="0%" stopColor="#38BDF8" />
                <stop offset="55%" stopColor="#06B6D4" />
                <stop offset="100%" stopColor="#10B981" />
              </linearGradient>
            </defs>

            {/* Outer Orbital Trajectory Ring */}
            <circle
              cx={CX}
              cy={CY}
              r={R + 12}
              fill="none"
              stroke={isDark ? 'rgba(56,189,248,0.18)' : 'rgba(14,165,233,0.2)'}
              strokeWidth={1}
              strokeDasharray="3 5"
            />
            {/* Track */}
            <circle
              cx={CX}
              cy={CY}
              r={R}
              fill="none"
              stroke={isDark ? 'rgba(255,255,255,0.08)' : 'rgba(15,23,42,0.08)'}
              strokeWidth={11}
            />
            {/* Boost Preview Halo (dynamic with simulator) */}
            {simMonthlySavings > 0 && (
              <circle
                cx={CX}
                cy={CY}
                r={R}
                fill="none"
                stroke="#10B981"
                strokeWidth={11}
                strokeOpacity={0.28}
                strokeLinecap="round"
                transform={`rotate(-90 ${CX} ${CY})`}
                strokeDasharray={`${boostedDash} ${C}`}
                style={{ transition: 'stroke-dasharray 240ms ease' }}
              />
            )}
            {/* Active Illuminated Progress Arc */}
            <circle
              cx={CX}
              cy={CY}
              r={R}
              fill="none"
              stroke="url(#orbitalGrad)"
              strokeWidth={11}
              strokeLinecap="round"
              transform={`rotate(-90 ${CX} ${CY})`}
              strokeDasharray={`${dashLen} ${C}`}
            />
            {/* Glowing Orbiting Satellite Orb */}
            <circle cx={dotX} cy={dotY} r={8} fill="#10B981" opacity={0.3}>
              <animate attributeName="r" values="7;11;7" dur="2.2s" repeatCount="indefinite" />
            </circle>
            <circle cx={dotX} cy={dotY} r={4.2} fill="#FFFFFF" stroke="#10B981" strokeWidth={2} />

            {/* Center Stats */}
            <text
              x={CX}
              y={CY - 4}
              textAnchor="middle"
              fill={isDark ? '#F8FAFC' : '#0F172A'}
              className="font-display font-extrabold text-[22px] tabular-nums"
            >
              %{pct.toFixed(1).replace('.', ',')}
            </text>
            <text x={CX} y={CY + 14} textAnchor="middle" fill="#94A3B8" fontSize={10.5} fontWeight={600}>
              Tamamlandı
            </text>
          </svg>
        </div>

        {/* Live Goal ETA & Simulator Feedback */}
        <div className="flex-1 min-w-0 space-y-2.5 w-full">
          <div>
            <div className="font-bold text-[14px] truncate">{goal.name}</div>
            <div className="text-[12px] text-slate-400 tabular-nums mt-0.5">
              <strong className="text-emerald-400">{formatCurrency(goal.savedAmount, privacyMode)}</strong> /{' '}
              {formatCurrency(goal.targetAmount, privacyMode)}
            </div>
          </div>

          <div
            className={`p-3 rounded-xl border space-y-1 ${
              isDark ? 'bg-slate-950/60 border-white/10' : 'bg-slate-50 border-slate-200'
            }`}
          >
            <div className="flex items-center justify-between text-[11px] text-slate-400">
              <span className="inline-flex items-center gap-1">
                <Calendar size={12} className="text-sky-400" /> Tahmini Tamamlanma
              </span>
              {daysSaved > 0 && (
                <span className="px-2 py-0.5 rounded-full bg-emerald-500/15 text-emerald-400 font-bold text-[10px] tabular-nums">
                  {daysSaved} gün erken!
                </span>
              )}
            </div>
            <div className="font-display text-base font-extrabold text-sky-400 tabular-nums">
              {etaStr}
            </div>
            <div className="text-[11px] text-slate-400 tabular-nums">
              Kalan: {formatCurrency(remaining, privacyMode)} • Hız: {formatCurrency(activeSavePace, privacyMode)}/ay
            </div>
          </div>
        </div>
      </div>
    </GlassCard>
  );
}
