import React, { useEffect, useState } from 'react';
import { X, Check, Wallet } from 'lucide-react';
import { AccountItem, PeriodOption } from '../../types';
import { api } from '../../api';
import { useTheme } from '../../context/ThemeContext';

interface IncomeModalProps {
  open: boolean;
  onClose: () => void;
  defaultMonth: string;
  periods: PeriodOption[];
  accounts: AccountItem[];
  onSaved: (
    msg: string,
    receipt?: { kind: 'bill' | 'income'; title: string; categoryDisplay: string; amount: number; paymentMethod?: string }
  ) => void;
  onDirtyChange?: (dirty: boolean) => void;
}

export function IncomeModal({
  open,
  onClose,
  defaultMonth,
  periods,
  accounts,
  onSaved,
  onDirtyChange,
}: IncomeModalProps) {
  const { isDark } = useTheme();
  const [month, setMonth] = useState(defaultMonth);
  const [source, setSource] = useState('Maaş Geliri');
  const [amount, setAmount] = useState('');
  const [status, setStatus] = useState('Alındı');
  const [accountId, setAccountId] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!open) {
      onDirtyChange?.(false);
      return;
    }
    onDirtyChange?.(false);
    setError('');
    setMonth(defaultMonth && defaultMonth !== 'ALL' ? defaultMonth : new Date().toISOString().slice(0, 7));
    setSource('Maaş Geliri');
    setAmount('');
    setStatus('Alındı');
    const bank = accounts.find((a) => !a.isCreditCard);
    setAccountId(bank?.id || '');
  }, [open, defaultMonth, accounts]);

  if (!open) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const numAmt = Number(amount.replace(/\s+/g, '').replace(',', '.'));
    if (!source.trim() || !Number.isFinite(numAmt) || numAmt <= 0) {
      setError('Lütfen geçerli bir gelir kaynağı ve tutar girin.');
      return;
    }
    setSaving(true);
    try {
      const res = await api.addIncome({ month, source: source.trim(), amount: numAmt, status, accountId });
      const autoNote = res.automationNote ? ` • ${res.automationNote}` : '';
      onSaved(`Gelir kaydedildi: ${source.trim()}${autoNote}`, {
        kind: 'income',
        title: source.trim(),
        categoryDisplay: 'Aylık Gelir',
        amount: numAmt,
        paymentMethod: status,
      });
      onDirtyChange?.(false);
      onClose();
    } catch (err: any) {
      setError(err.message || 'Gelir kaydedilemedi');
    } finally {
      setSaving(false);
    }
  };

  const inputCls = `w-full px-3 py-2 rounded-xl border text-[13px] outline-none ${
    isDark
      ? 'bg-slate-950/70 border-white/10 text-slate-100 focus:border-emerald-400'
      : 'bg-white border-slate-200 text-slate-900 focus:border-emerald-500'
  }`;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className={`w-full max-w-md rounded-2xl border p-6 shadow-2xl ${
          isDark
            ? 'bg-slate-900/95 border-white/15 text-slate-100'
            : 'bg-white border-slate-200 text-slate-900'
        }`}
      >
        <div className="flex items-center justify-between mb-4">
          <div className="flex items-center gap-2">
            <Wallet size={18} className="text-emerald-400" />
            <h3 className="font-display text-lg font-bold">Aylık Gelir Ekle</h3>
          </div>
          <button onClick={onClose} className="p-1.5 rounded-lg hover:bg-white/10 text-slate-400">
            <X size={18} />
          </button>
        </div>

        <form onSubmit={handleSubmit} onChange={() => onDirtyChange?.(true)} className="space-y-3.5">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Dönem (YYYY-AA)</label>
              <input value={month} onChange={(e) => setMonth(e.target.value)} className={inputCls} />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Durum</label>
              <select value={status} onChange={(e) => setStatus(e.target.value)} className={inputCls}>
                <option value="Alındı" className={isDark ? 'bg-slate-900' : 'bg-white'}>Alındı</option>
                <option value="Bekleniyor" className={isDark ? 'bg-slate-900' : 'bg-white'}>Bekleniyor</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Gelir Kaynağı</label>
            <input value={source} onChange={(e) => setSource(e.target.value)} className={inputCls} />
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Tutar (₺)</label>
            <input
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder="46500,00"
              className={`${inputCls} tabular-nums`}
            />
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Yatırılacak Hesap</label>
            <select value={accountId} onChange={(e) => setAccountId(e.target.value)} className={inputCls}>
              {accounts
                .filter((a) => !a.isCreditCard)
                .map((a) => (
                  <option key={a.id} value={a.id} className={isDark ? 'bg-slate-900' : 'bg-white'}>
                    {a.name}
                  </option>
                ))}
            </select>
          </div>

          {error && <div className="text-[12px] text-rose-400">{error}</div>}

          <div className="flex justify-end gap-2.5 pt-2">
            <button
              type="button"
              onClick={onClose}
              className={`px-4 py-2 rounded-xl border text-[13px] font-medium ${
                isDark ? 'border-white/10 hover:bg-white/5' : 'border-slate-200 hover:bg-slate-100'
              }`}
            >
              İptal
            </button>
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-1.5 px-5 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-[13px] font-semibold shadow-lg shadow-emerald-500/20"
            >
              <Check size={15} />
              <span>{saving ? 'Kaydediliyor...' : 'Geliri Kaydet'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
