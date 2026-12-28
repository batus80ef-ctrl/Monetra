import React from 'react';
import {
  X,
  Cpu,
  ShieldCheck,
  Database,
  Activity,
  Terminal,
  RefreshCw,
} from 'lucide-react';
import { TelemetryPayload } from '../types';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency, formatPercent } from '../utils/format';

interface TelemetryDrawerProps {
  open: boolean;
  telemetry: TelemetryPayload | null | undefined;
  onClose: () => void;
  onRefresh: () => void;
}

/**
 * Slide-over Developer Telemetry Drawer (toggled via F11 or Ctrl+Shift+D).
 * Houses all algorithmic internals: Knapsack DP matrix, Big-O metrics,
 * Monte Carlo percentiles, Z-Score thresholds, and StorageEngine / Vault telemetry.
 */
export function TelemetryDrawer({ open, telemetry, onClose, onRefresh }: TelemetryDrawerProps) {
  const { isDark, privacyMode } = useTheme();

  if (!open) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex justify-end bg-slate-950/55 backdrop-blur-sm"
      onClick={onClose}
    >
      <aside
        onClick={(e) => e.stopPropagation()}
        className={`w-full max-w-xl h-full overflow-y-auto border-l p-6 shadow-2xl space-y-5 ${
          isDark
            ? 'bg-[#070B14]/95 border-white/15 text-slate-100'
            : 'bg-white/95 border-slate-200 text-slate-900'
        }`}
      >
        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-white/10 pb-4">
          <div>
            <div className="inline-flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-sky-400">
              <Terminal size={14} />
              <span>Geliştirici Telemetri Çekmecesi</span>
              <span className="px-1.5 py-0.5 rounded bg-sky-500/15 border border-sky-400/30 font-mono text-[10px]">
                F11 / Ctrl+Shift+D
              </span>
            </div>
            <h2 className="font-display text-lg font-bold mt-1">
              Canlı Algoritma, Matris & Depolama Telemetrisi
            </h2>
            {telemetry && (
              <p className="text-[11.5px] text-slate-400 mt-0.5">
                Dönem: <span className="font-mono">{telemetry.period}</span> • Son Tetikleyici:{' '}
                {telemetry.lastTrigger}
              </p>
            )}
          </div>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              onClick={onRefresh}
              title="Telemetriyi Yenile"
              className={`p-2 rounded-xl border ${
                isDark ? 'border-white/10 hover:bg-white/10 text-slate-300' : 'border-slate-200 hover:bg-slate-100'
              }`}
            >
              <RefreshCw size={15} />
            </button>
            <button
              type="button"
              onClick={onClose}
              aria-label="Telemetri Çekmecesini Kapat"
              className={`p-2 rounded-xl border ${
                isDark ? 'border-white/10 hover:bg-white/10 text-slate-200' : 'border-slate-200 hover:bg-slate-100 text-slate-700'
              }`}
            >
              <X size={16} />
            </button>
          </div>
        </div>

        {!telemetry ? (
          <div className="text-sm text-slate-400 py-8">Telemetri verisi yükleniyor...</div>
        ) : (
          <>
            {/* 1. StorageEngine, AES-256 Vault & Heartbeat */}
            <div
              className={`p-4 rounded-2xl border space-y-2.5 ${
                isDark ? 'bg-slate-900/70 border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div className="flex items-center justify-between">
                <span className="inline-flex items-center gap-2 text-xs font-bold text-emerald-400">
                  <Database size={14} />
                  <span>StorageEngine & Kasa Durumu</span>
                </span>
                <span className="text-[11px] font-mono px-2 py-0.5 rounded bg-emerald-500/15 text-emerald-400 border border-emerald-400/30">
                  Port :{telemetry.storage.port} • {telemetry.storage.uptimeSec}s
                </span>
              </div>
              <div className="grid grid-cols-2 gap-2 text-[11.5px]">
                <div className="p-2 rounded-xl border border-white/10">
                  <div className="text-slate-400">Eşzamanlılık Kilidi</div>
                  <div className="font-mono font-semibold mt-0.5">{telemetry.storage.lockMode}</div>
                </div>
                <div className="p-2 rounded-xl border border-white/10">
                  <div className="text-slate-400">Atomik Yazma</div>
                  <div className="font-mono font-semibold mt-0.5">{telemetry.storage.atomicMode}</div>
                </div>
                <div className="p-2 rounded-xl border border-white/10">
                  <div className="text-slate-400">AES-256-GCM Kasa</div>
                  <div className="font-semibold mt-0.5">
                    {telemetry.storage.pinEnabled
                      ? telemetry.storage.vaultFileExists
                        ? `Aktif (monetra.vault • ${telemetry.storage.vaultFileBytes} B)`
                        : 'PIN Aktif'
                      : 'Pasif (Düz CSV)'}
                  </div>
                </div>
                <div className="p-2 rounded-xl border border-white/10">
                  <div className="text-slate-400">Yedek & Yaşam Sinyali</div>
                  <div className="font-semibold mt-0.5">
                    {telemetry.storage.backupCount} yedek •{' '}
                    {telemetry.storage.heartbeatActive ? '5s Ping Aktif' : 'Manuel'}
                  </div>
                </div>
              </div>
              <div className="flex items-center gap-2 text-[11.5px] text-emerald-400 pt-1">
                <ShieldCheck size={14} />
                <span>
                  {telemetry.storage.auditBadge} ({telemetry.storage.checkedRecords} kayıt doğrulandı)
                </span>
              </div>
            </div>

            {/* 2. Knapsack DP Matrix & Monte Carlo Percentiles */}
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div
                className={`p-4 rounded-2xl border space-y-2 ${
                  isDark ? 'bg-slate-900/70 border-white/10' : 'bg-slate-50 border-slate-200'
                }`}
              >
                <div className="flex items-center gap-1.5 text-xs font-bold text-violet-400">
                  <Cpu size={14} />
                  <span>0/1 Knapsack DP Matrisi</span>
                </div>
                <div className="font-mono text-sm font-bold tabular-nums">
                  {telemetry.knapsackMatrix.n} × {telemetry.knapsackMatrix.w} (
                  {telemetry.knapsackMatrix.cells.toLocaleString('tr-TR')} hücre)
                </div>
                <div className="text-[11.5px] text-slate-400 tabular-nums">
                  Süre: <strong>{telemetry.knapsackMatrix.elapsedMs} ms</strong> • Karmaşıklık:{' '}
                  <code className="text-violet-400">O(N·W)</code>
                </div>
              </div>

              <div
                className={`p-4 rounded-2xl border space-y-2 ${
                  isDark ? 'bg-slate-900/70 border-white/10' : 'bg-slate-50 border-slate-200'
                }`}
              >
                <div className="flex items-center gap-1.5 text-xs font-bold text-sky-400">
                  <Activity size={14} />
                  <span>Monte Carlo P10 / P50 / P90 (12 Ay)</span>
                </div>
                <div className="space-y-0.5 text-[11.5px] font-mono tabular-nums">
                  <div>P90 (İyimser): {formatCurrency(telemetry.monteCarlo.p90End, privacyMode)}</div>
                  <div>P50 (Medyan): {formatCurrency(telemetry.monteCarlo.p50End, privacyMode)}</div>
                  <div>P10 (Stres): {formatCurrency(telemetry.monteCarlo.p10End, privacyMode)}</div>
                </div>
                <div className="text-[11px] text-emerald-400 font-semibold">
                  {telemetry.monteCarlo.iterations} senaryo • Hedef Olasılığı:{' '}
                  {formatPercent(telemetry.monteCarlo.goalHitProbabilityPct)}
                </div>
              </div>
            </div>

            {/* 3. All 6 Engine Latencies & Big-O */}
            <div
              className={`p-4 rounded-2xl border space-y-2.5 ${
                isDark ? 'bg-slate-900/70 border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div className="text-xs font-bold text-slate-300">Aktif Motor Yürütme Süreleri</div>
              <div className="space-y-1.5">
                {telemetry.engines.map((e) => (
                  <div
                    key={e.name}
                    className="flex items-center justify-between gap-2 p-2 rounded-xl border border-white/10 text-[11.5px]"
                  >
                    <div className="min-w-0">
                      <div className="font-semibold truncate">{e.name}</div>
                      <div className="text-[10.5px] text-slate-400">
                        N={e.inputSizeN} • {e.detailSpec}
                      </div>
                    </div>
                    <div className="text-right shrink-0 font-mono">
                      <div className="font-bold text-sky-400 tabular-nums">{e.latencyMs.toFixed(2)} ms</div>
                      <div className="text-[10px] text-violet-400">{e.bigO}</div>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* 4. Statistical Z-Score Thresholds */}
            <div
              className={`p-4 rounded-2xl border space-y-2.5 ${
                isDark ? 'bg-slate-900/70 border-white/10' : 'bg-slate-50 border-slate-200'
              }`}
            >
              <div className="flex items-center justify-between text-xs font-bold">
                <span>Kategori Z-Skor Eşikleri (σ ≥ 1.65)</span>
                <span className="text-[11px] text-slate-400 font-normal">
                  İstatistiksel anomali eşiği
                </span>
              </div>
              <div className="space-y-1.5 text-[11.5px]">
                {telemetry.zScores.map((z) => (
                  <div
                    key={z.category}
                    className="flex items-center justify-between px-2.5 py-1.5 rounded-xl border border-white/10 tabular-nums"
                  >
                    <span>
                      <strong>{z.displayName}</strong>{' '}
                      <span className="text-slate-400">({z.sampleCount} geçmiş örnek)</span>
                    </span>
                    <div className="flex items-center gap-2 font-mono">
                      <span>{z.zScore.toFixed(2)}σ</span>
                      <span
                        className={`px-1.5 py-0.5 rounded text-[10px] font-bold ${
                          z.flagged
                            ? 'bg-rose-500/20 text-rose-400 border border-rose-400/30'
                            : 'bg-emerald-500/15 text-emerald-400'
                        }`}
                      >
                        {z.flagged ? 'ANOMALİ' : 'Normal'}
                      </span>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </>
        )}
      </aside>
    </div>
  );
}
