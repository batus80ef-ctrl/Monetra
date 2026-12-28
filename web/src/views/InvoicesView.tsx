import React, { useMemo, useState } from 'react';
import {
  Search,
  CheckCircle2,
  Edit3,
  Trash2,
  RotateCcw,
  Copy,
  Download,
  Upload,
  FileSpreadsheet,
  Calendar as CalIcon,
  Table as TableIcon,
  X,
  Flame,
} from 'lucide-react';
import { BillItem, InvoicesPayload } from '../types';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency } from '../utils/format';
import { GlassCard } from '../components/GlassCard';
import { CategoryIcon } from '../components/CategoryIcon';
import { MerchantBadge } from '../components/MerchantBadge';

interface InvoicesViewProps {
  data: InvoicesPayload | null;
  period: string;
  onRefresh: () => void;
  onEditBill: (bill: BillItem) => void;
  onToast: (msg: string) => void;
  droppedCsvText?: string | null;
  onConsumeDroppedCsv?: () => void;
}

export function InvoicesView({
  data,
  period,
  onRefresh,
  onEditBill,
  onToast,
  droppedCsvText,
  onConsumeDroppedCsv,
}: InvoicesViewProps) {
  const { isDark, privacyMode } = useTheme();
  const [search, setSearch] = useState('');
  const [catFilter, setCatFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [sortCol, setSortCol] = useState<'dueDate' | 'amount' | 'title' | 'categoryDisplay'>('dueDate');
  const [sortAsc, setSortAsc] = useState(false);
  const [tab, setTab] = useState<'table' | 'calendar'>('table');
  const [importOpen, setImportOpen] = useState(false);
  const [csvText, setCsvText] = useState('');
  const [previewRows, setPreviewRows] = useState<any[] | null>(null);
  const [selectedDayKey, setSelectedDayKey] = useState<string | null>(null);

  React.useEffect(() => {
    if (!droppedCsvText) return;
    setCsvText(droppedCsvText);
    setImportOpen(true);
    api
      .importCsv(droppedCsvText, true)
      .then((res) => setPreviewRows(res.rows || []))
      .catch(() => {});
    if (onConsumeDroppedCsv) onConsumeDroppedCsv();
  }, [droppedCsvText, onConsumeDroppedCsv]);

  const filtered = useMemo(() => {
    const bills = data?.bills || [];
    const q = search.trim().toLowerCase();
    return bills
      .filter((b) => {
        if (catFilter !== 'ALL' && b.category !== catFilter) return false;
        if (statusFilter !== 'ALL' && b.effectiveStatus !== statusFilter) return false;
        if (q) {
          const hay = `${b.id} ${b.title} ${b.description} ${b.categoryDisplay} ${b.paymentMethod}`.toLowerCase();
          if (!hay.includes(q)) return false;
        }
        return true;
      })
      .sort((a, b) => {
        let cmp = 0;
        if (sortCol === 'amount') cmp = a.amount - b.amount;
        else cmp = String(a[sortCol] || '').localeCompare(String(b[sortCol] || ''), 'tr');
        return sortAsc ? cmp : -cmp;
      });
  }, [data, search, catFilter, statusFilter, sortCol, sortAsc]);

  const totalFiltered = filtered.reduce((sum, b) => sum + b.amount, 0);

  const toggleSort = (col: typeof sortCol) => {
    if (sortCol === col) setSortAsc(!sortAsc);
    else {
      setSortCol(col);
      setSortAsc(true);
    }
  };

  const handleMarkPaid = async (b: BillItem) => {
    await api.updateBill(b.id, { status: 'Ödendi' });
    onToast(`'${b.title}' ödendi olarak işaretlendi.`);
    onRefresh();
  };

  const handleDelete = async (b: BillItem) => {
    if (!window.confirm(`"${b.title}" (${formatCurrency(b.amount)}) faturasını silmek istediğinize emin misiniz?`)) {
      return;
    }
    await api.deleteBill(b.id);
    onToast(`'${b.title}' silindi (Ctrl+Z ile geri alınabilir).`);
    onRefresh();
  };

  const handleUndo = async () => {
    const res = await api.undo();
    onToast(res.message);
    onRefresh();
  };

  const handleCopyFixed = async () => {
    const targetMonth = period !== 'ALL' ? period : new Date().toISOString().slice(0, 7);
    const res = await api.copyFixedBills(targetMonth);
    onToast(`${res.month} dönemine ${res.copied} sabit fatura kopyalandı.`);
    onRefresh();
  };

  const handlePreviewCsv = async () => {
    if (!csvText.trim()) return;
    const res = await api.importCsv(csvText, true);
    setPreviewRows(res.rows || []);
  };

  const handleCommitCsv = async () => {
    const res = await api.importCsv(csvText, false);
    onToast(`${res.importedBills} fatura ve ${res.importedIncomes} gelir içe aktarıldı.`);
    setImportOpen(false);
    setCsvText('');
    setPreviewRows(null);
    onRefresh();
  };

  const calendarDays = useMemo(() => {
    const calMap = data?.calendarDayTotals || {};
    const bills = data?.bills || [];
    const ym = period !== 'ALL' ? period : '2026-11';
    const [y, m] = ym.split('-').map(Number);
    const daysInMonth = y && m ? new Date(y, m, 0).getDate() : 30;
    const firstJsDay = y && m ? new Date(y, m - 1, 1).getDay() : 0; // 0=Sun..6=Sat
    const leadingBlanks = (firstJsDay + 6) % 7; // Monday=0..Sunday=6

    const billsByDay: Record<string, BillItem[]> = {};
    bills.forEach((b) => {
      const dKey = b.businessDueDate || b.dueDate;
      if (dKey) {
        if (!billsByDay[dKey]) billsByDay[dKey] = [];
        billsByDay[dKey].push(b);
      }
    });

    const arr = [];
    let noSpendStreak = 0;
    let bestStreak = 0;
    for (let d = 1; d <= daysInMonth; d++) {
      const key = `${ym}-${String(d).padStart(2, '0')}`;
      const dayBills = billsByDay[key] || [];
      const billAmtSum = dayBills.reduce((s, b) => s + b.amount, 0);
      const amt = calMap[key] != null ? calMap[key] : billAmtSum;
      if (amt <= 0) {
        noSpendStreak++;
        bestStreak = Math.max(bestStreak, noSpendStreak);
      } else {
        noSpendStreak = 0;
      }
      arr.push({ day: d, key, amt, dayBills });
    }
    return { arr, bestStreak, leadingBlanks, ym };
  }, [data, period]);

  const inputCls = `px-3 py-2 rounded-xl border text-[13px] outline-none ${
    isDark
      ? 'bg-slate-900/70 border-white/10 text-slate-100'
      : 'bg-white border-slate-200 text-slate-900 shadow-sm'
  }`;

  return (
    <div className="space-y-4">
      {/* Toolbar */}
      <GlassCard padding="p-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={() => setTab('table')}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-[12px] font-semibold border transition-all ${
                tab === 'table'
                  ? 'bg-sky-500/15 border-sky-400/40 text-sky-400'
                  : isDark
                  ? 'border-white/10 text-slate-400 hover:text-slate-200'
                  : 'border-slate-200 text-slate-600'
              }`}
            >
              <TableIcon size={14} /> Tablo Görünümü
            </button>
            <button
              onClick={() => setTab('calendar')}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-[12px] font-semibold border transition-all ${
                tab === 'calendar'
                  ? 'bg-sky-500/15 border-sky-400/40 text-sky-400'
                  : isDark
                  ? 'border-white/10 text-slate-400 hover:text-slate-200'
                  : 'border-slate-200 text-slate-600'
              }`}
            >
              <CalIcon size={14} /> Ödeme Takvimi & Isı Haritası
            </button>

            <button
              onClick={handleCopyFixed}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold ${
                isDark ? 'border-white/10 bg-white/5 hover:bg-white/10' : 'border-slate-200 bg-slate-50 hover:bg-slate-100'
              }`}
            >
              <Copy size={13} className="text-sky-400" /> Sabitleri Kopyala
            </button>

            <button
              onClick={handleUndo}
              disabled={!data?.canUndo}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold disabled:opacity-40 ${
                isDark ? 'border-white/10 bg-white/5 hover:bg-white/10' : 'border-slate-200 bg-slate-50 hover:bg-slate-100'
              }`}
            >
              <RotateCcw size={13} /> Geri Al (Ctrl+Z)
            </button>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={() => setImportOpen(true)}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold ${
                isDark ? 'border-white/10 bg-white/5 hover:bg-white/10' : 'border-slate-200 bg-white hover:bg-slate-50'
              }`}
            >
              <Upload size={13} className="text-emerald-400" /> Banka CSV İçe Aktar
            </button>
            <a
              href={`/api/invoices/export-csv?period=${encodeURIComponent(period)}`}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold ${
                isDark ? 'border-white/10 bg-white/5 hover:bg-white/10' : 'border-slate-200 bg-white hover:bg-slate-50'
              }`}
            >
              <Download size={13} className="text-sky-400" /> CSV İndir
            </a>
            <a
              href={`/api/invoices/export-html?period=${encodeURIComponent(period)}`}
              target="_blank"
              rel="noreferrer"
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-[12px] font-semibold ${
                isDark ? 'border-white/10 bg-white/5 hover:bg-white/10' : 'border-slate-200 bg-white hover:bg-slate-50'
              }`}
            >
              <FileSpreadsheet size={13} className="text-violet-400" /> HTML / PDF Ekstre
            </a>
          </div>
        </div>

        {/* Filter Bar */}
        {tab === 'table' && (
          <div className="mt-3 pt-3 border-t border-white/10 flex flex-wrap items-center gap-3">
            <div className="relative flex-1 min-w-[200px]">
              <Search size={14} className="absolute left-3 top-2.5 text-slate-400" />
              <input
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Fatura, ID, kurum veya açıklama ara..."
                className={`${inputCls} w-full pl-9`}
              />
            </div>
            <select value={catFilter} onChange={(e) => setCatFilter(e.target.value)} className={inputCls}>
              <option value="ALL" className={isDark ? 'bg-slate-900' : 'bg-white'}>Tüm Kategoriler</option>
              {(data?.categories || []).map((c) => (
                <option key={c.name} value={c.name} className={isDark ? 'bg-slate-900' : 'bg-white'}>
                  {c.displayName}
                </option>
              ))}
            </select>
            <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className={inputCls}>
              <option value="ALL" className={isDark ? 'bg-slate-900' : 'bg-white'}>Tüm Durumlar</option>
              <option value="Ödendi" className={isDark ? 'bg-slate-900' : 'bg-white'}>Ödendi</option>
              <option value="Bekliyor" className={isDark ? 'bg-slate-900' : 'bg-white'}>Bekliyor</option>
              <option value="Gecikti" className={isDark ? 'bg-slate-900' : 'bg-white'}>Gecikti</option>
            </select>
          </div>
        )}
      </GlassCard>

      {tab === 'table' ? (
        <GlassCard padding="p-0 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className={`border-b text-[12px] font-semibold text-slate-400 ${isDark ? 'bg-slate-950/50 border-white/10' : 'bg-slate-50 border-slate-200'}`}>
                  <th className="py-3 px-4 whitespace-nowrap">ID</th>
                  <th className="py-3 px-4 whitespace-nowrap cursor-pointer hover:text-sky-400" onClick={() => toggleSort('categoryDisplay')}>Kategori</th>
                  <th className="py-3 px-4 cursor-pointer hover:text-sky-400" onClick={() => toggleSort('title')}>Fatura / Kurum</th>
                  <th className="py-3 px-4 text-right whitespace-nowrap cursor-pointer hover:text-sky-400" onClick={() => toggleSort('amount')}>Tutar</th>
                  <th className="py-3 px-4 whitespace-nowrap cursor-pointer hover:text-sky-400" onClick={() => toggleSort('dueDate')}>Son Ödeme Tarihi</th>
                  <th className="py-3 px-4 text-center whitespace-nowrap">Durum</th>
                  <th className="py-3 px-4">Açıklama</th>
                  <th className="py-3 px-4 text-right whitespace-nowrap">İşlem</th>
                </tr>
              </thead>
              <tbody className={`divide-y text-[13px] ${isDark ? 'divide-white/[0.06]' : 'divide-slate-100'}`}>
                {filtered.map((b) => (
                  <tr
                    key={b.id}
                    className={`transition-colors ${
                      isDark ? 'hover:bg-white/[0.04]' : 'hover:bg-slate-50/90'
                    }`}
                  >
                    <td className="py-3 px-4 align-middle whitespace-nowrap font-semibold text-slate-400 text-[12px] tabular-nums">{b.id}</td>
                    <td className="py-3 px-4 align-middle whitespace-nowrap">
                      <span className="inline-flex items-center gap-2 font-semibold">
                        <CategoryIcon category={b.category} color={b.categoryColor} size={13} badgeSize="sm" />
                        <span>{b.categoryDisplay}</span>
                      </span>
                    </td>
                    <td className="py-3 px-4 align-middle">
                      <div className="flex items-center gap-2.5">
                        <MerchantBadge title={b.title} fallbackColor={b.categoryColor} />
                        <div className="flex flex-wrap items-center gap-1.5 min-w-0">
                          <span className="font-semibold">{b.title}</span>
                          {b.isAutomaticPayment && (
                            <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-sky-500/15 text-sky-400 border border-sky-400/25 whitespace-nowrap">
                              Otomatik Talimat
                            </span>
                          )}
                          {b.splitCount > 1 && (
                            <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-violet-500/15 text-violet-400 border border-violet-400/25 whitespace-nowrap">
                              {b.splitCount} Kişi Ortak
                            </span>
                          )}
                        </div>
                      </div>
                    </td>
                    <td className="py-3 px-4 align-middle text-right whitespace-nowrap font-bold text-sky-400 tabular-nums">
                      {formatCurrency(b.amount, privacyMode)}
                    </td>
                    <td className="py-3 px-4 align-middle whitespace-nowrap tabular-nums font-medium">{b.dueDate}</td>
                    <td className="py-3 px-4 align-middle text-center whitespace-nowrap">
                      <span
                        className={`inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold border ${
                          b.effectiveStatus === 'Ödendi'
                            ? 'bg-emerald-500/15 border-emerald-400/30 text-emerald-400'
                            : b.effectiveStatus === 'Gecikti'
                            ? 'bg-rose-500/15 border-rose-400/30 text-rose-400'
                            : 'bg-sky-500/15 border-sky-400/30 text-sky-400'
                        }`}
                      >
                        <span className="w-1.5 h-1.5 rounded-full bg-current" />
                        {b.effectiveStatus}
                      </span>
                    </td>
                    <td className="py-3 px-4 text-slate-400 max-w-[200px] truncate" title={b.description}>
                      {b.description}
                    </td>
                    <td className="py-3 px-4">
                      <div className="flex items-center justify-end gap-1">
                        {!b.isPaid && (
                          <button
                            onClick={() => handleMarkPaid(b)}
                            title="Ödendi İşaretle"
                            className="p-1.5 rounded-lg text-emerald-400 hover:bg-emerald-500/15"
                          >
                            <CheckCircle2 size={15} />
                          </button>
                        )}
                        <button
                          onClick={() => onEditBill(b)}
                          title="Düzenle"
                          className="p-1.5 rounded-lg text-slate-400 hover:text-sky-400 hover:bg-sky-500/10"
                        >
                          <Edit3 size={15} />
                        </button>
                        <button
                          onClick={() => handleDelete(b)}
                          title="Sil"
                          className="p-1.5 rounded-lg text-slate-400 hover:text-rose-400 hover:bg-rose-500/10"
                        >
                          <Trash2 size={15} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div
            className={`px-5 py-3 border-t flex flex-wrap items-center justify-between text-[12px] ${
              isDark ? 'border-white/10 text-slate-400' : 'border-slate-200 text-slate-600'
            }`}
          >
            <span className="font-medium tabular-nums">
              Gösterilen: {filtered.length} fatura • Filtrelenen Toplam: {formatCurrency(totalFiltered, privacyMode)}
            </span>
            <span>Çift tık/Kalem: Düzenle • Ctrl+K: Hızlı Giriş</span>
          </div>
        </GlassCard>
      ) : (
        <GlassCard className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h3 className="text-[15px] font-bold">Ödeme Takvimi & Harcama Isı Haritası</h3>
              <p className="text-[12px] text-slate-400">
                {calendarDays.ym} dönemi vade dağılımı ve günlük harcama yoğunluğu (hafta sonları iş gününe kaydırılır)
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2.5">
              <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full bg-emerald-500/15 border border-emerald-400/35 text-emerald-400 text-xs font-bold tabular-nums">
                <Flame size={14} />
                Harcamasız Gün Serisi: {calendarDays.bestStreak} Gün
              </span>
              <div className="hidden sm:flex items-center gap-1.5 text-[11px] text-slate-400">
                <span className="w-2.5 h-2.5 rounded bg-emerald-500/25 border border-emerald-400/40" /> 0 ₺
                <span className="w-2.5 h-2.5 rounded bg-sky-500/30 border border-sky-400/50 ml-1" /> Düşük
                <span className="w-2.5 h-2.5 rounded bg-amber-500/30 border border-amber-400/50 ml-1" /> Orta
                <span className="w-2.5 h-2.5 rounded bg-rose-500/35 border border-rose-400/60 ml-1" /> Yüksek
              </div>
            </div>
          </div>

          {/* Turkish Weekday Headers */}
          <div className="grid grid-cols-7 gap-2 text-center text-[11px] font-bold uppercase tracking-wider text-slate-400">
            {['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz'].map((wd) => (
              <div key={wd} className="py-1">
                {wd}
              </div>
            ))}
          </div>

          <div className="grid grid-cols-7 gap-2.5">
            {Array.from({ length: calendarDays.leadingBlanks }).map((_, i) => (
              <div key={`blank-${i}`} className="min-h-[82px]" />
            ))}
            {calendarDays.arr.map((cell) => {
              const high = cell.amt > 5000;
              const med = cell.amt > 1500 && cell.amt <= 5000;
              const low = cell.amt > 0 && cell.amt <= 1500;
              const isSelected = selectedDayKey === cell.key;
              return (
                <button
                  type="button"
                  key={cell.key}
                  onClick={() => setSelectedDayKey(isSelected ? null : cell.key)}
                  className={`p-2.5 rounded-xl border min-h-[82px] flex flex-col justify-between text-left transition-all hover:-translate-y-0.5 ${
                    isSelected ? 'ring-2 ring-sky-400' : ''
                  } ${
                    high
                      ? isDark
                        ? 'bg-rose-500/18 border-rose-400/40'
                        : 'bg-rose-50 border-rose-200'
                      : med
                      ? isDark
                        ? 'bg-amber-500/15 border-amber-400/35'
                        : 'bg-amber-50 border-amber-200'
                      : low
                      ? isDark
                        ? 'bg-sky-500/15 border-sky-400/35'
                        : 'bg-sky-50 border-sky-200'
                      : isDark
                      ? 'bg-emerald-500/[0.05] border-white/[0.08] hover:border-white/20'
                      : 'bg-emerald-50/50 border-slate-200 hover:border-slate-300'
                  }`}
                >
                  <div className="flex items-center justify-between w-full">
                    <span className="text-[11px] font-bold text-slate-400 tabular-nums">{cell.day}</span>
                    {cell.dayBills.length > 0 && (
                      <div className="flex items-center gap-0.5">
                        {cell.dayBills.slice(0, 3).map((db) => (
                          <span
                            key={db.id}
                            className="w-2 h-2 rounded-full"
                            style={{ backgroundColor: db.categoryColor }}
                            title={`${db.title}: ${formatCurrency(db.amount, privacyMode)}`}
                          />
                        ))}
                        {cell.dayBills.length > 3 && (
                          <span className="text-[9px] font-bold text-slate-400">+{cell.dayBills.length - 3}</span>
                        )}
                      </div>
                    )}
                  </div>

                  <div>
                    <div
                      className={`text-[12px] font-bold tabular-nums ${
                        high
                          ? 'text-rose-400'
                          : med
                          ? 'text-amber-400'
                          : low
                          ? 'text-sky-400'
                          : 'text-emerald-500/70'
                      }`}
                    >
                      {cell.amt > 0 ? formatCurrency(cell.amt, privacyMode) : '0 ₺'}
                    </div>
                    {cell.dayBills.length > 0 && (
                      <div className="text-[10px] text-slate-400 truncate mt-0.5">
                        {cell.dayBills[0].title}
                      </div>
                    )}
                  </div>
                </button>
              );
            })}
          </div>

          {/* Selected Day Bill Inspector */}
          {selectedDayKey && (() => {
            const picked = calendarDays.arr.find((c) => c.key === selectedDayKey);
            if (!picked) return null;
            return (
              <div
                className={`p-3.5 rounded-xl border flex flex-wrap items-center justify-between gap-2 ${
                  isDark ? 'bg-slate-950/60 border-white/10' : 'bg-slate-50 border-slate-200'
                }`}
              >
                <div className="text-xs font-bold">
                  {picked.key} • Toplam {formatCurrency(picked.amt, privacyMode)}
                </div>
                <div className="flex flex-wrap gap-2">
                  {picked.dayBills.length === 0 ? (
                    <span className="text-xs text-emerald-400 font-medium">Bu günde fatura ödemesi yok.</span>
                  ) : (
                    picked.dayBills.map((b) => (
                      <span
                        key={b.id}
                        className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-semibold border border-white/10 bg-white/5"
                      >
                        <span className="w-2 h-2 rounded-full" style={{ backgroundColor: b.categoryColor }} />
                        <span>{b.title}</span>
                        <span className="text-sky-400 tabular-nums">{formatCurrency(b.amount, privacyMode)}</span>
                      </span>
                    ))
                  )}
                </div>
              </div>
            );
          })()}
        </GlassCard>
      )}

      {/* Bank Statement CSV Import Modal */}
      {importOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4"
          onClick={() => setImportOpen(false)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className={`w-full max-w-2xl rounded-2xl border p-6 shadow-2xl ${
              isDark ? 'bg-slate-900 border-white/15' : 'bg-white border-slate-200'
            }`}
          >
            <div className="flex items-center justify-between mb-3">
              <h3 className="font-display font-bold text-lg">Akıllı Banka Ekstresi İçe Aktarıcı</h3>
              <button onClick={() => setImportOpen(false)} className="p-1 text-slate-400">
                <X size={18} />
              </button>
            </div>
            <p className="text-[12px] text-slate-400 mb-3">
              Banka ekstrenizin satırlarını yapıştırın veya CSV dosyası seçin. Kurum adları otomatik kategorize edilir ve mükerrer kayıtlar tespit edilir.
            </p>
            <input
              type="file"
              accept=".csv,.tsv,.txt"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (!file) return;
                const reader = new FileReader();
                reader.onload = () => setCsvText(String(reader.result || ''));
                reader.readAsText(file, 'UTF-8');
              }}
              className="mb-3 text-xs"
            />
            <textarea
              rows={5}
              value={csvText}
              onChange={(e) => setCsvText(e.target.value)}
              placeholder={'25.11.2026  IGDAS DOGALGAZ  -2.350,00 TL\n28.11.2026  TurkNet Fiber  -699,90 TL'}
              className={`${inputCls} w-full font-mono text-xs mb-3`}
            />

            {previewRows && (
              <div className="max-h-44 overflow-y-auto mb-3 space-y-1.5 border border-white/10 rounded-xl p-2">
                {previewRows.map((r, i) => (
                  <div key={i} className="flex items-center justify-between text-xs px-2 py-1 rounded bg-white/5">
                    <span>
                      {r.date} • <strong>{r.title}</strong> ({r.categoryDisplay})
                      {r.duplicate && <span className="ml-2 text-amber-400">[Mükerrer - Atlandı]</span>}
                    </span>
                    <span className={`font-bold tabular-nums ${r.isIncome ? 'text-emerald-400' : 'text-sky-400'}`}>
                      {formatCurrency(r.amount)}
                    </span>
                  </div>
                ))}
              </div>
            )}

            <div className="flex justify-end gap-2">
              <button
                onClick={handlePreviewCsv}
                className="px-4 py-2 rounded-xl border border-white/15 text-xs font-semibold hover:bg-white/10"
              >
                Önizle & Eşleştir
              </button>
              <button
                onClick={handleCommitCsv}
                disabled={!csvText.trim()}
                className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold"
              >
                Tümünü İçe Aktar
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
