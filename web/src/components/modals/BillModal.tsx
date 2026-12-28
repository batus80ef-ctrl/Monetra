import React, { useEffect, useState } from 'react';
import { X, Wand2, Check } from 'lucide-react';
import { AccountItem, BillItem, CategoryMeta } from '../../types';
import { api } from '../../api';
import { useTheme } from '../../context/ThemeContext';

interface ReceiptInfo {
  kind: 'bill' | 'income';
  title: string;
  categoryDisplay: string;
  amount: number;
  paymentMethod?: string;
}

interface BillModalProps {
  open: boolean;
  onClose: () => void;
  bill?: BillItem | null;
  initialDraft?: Record<string, any> | null;
  categories: CategoryMeta[];
  paymentMethods: string[];
  accounts: AccountItem[];
  onSaved: (msg: string, receipt?: ReceiptInfo) => void;
  onDirtyChange?: (dirty: boolean) => void;
}

export function BillModal({
  open,
  onClose,
  bill,
  initialDraft,
  categories,
  paymentMethods,
  accounts,
  onSaved,
  onDirtyChange,
}: BillModalProps) {
  const { isDark } = useTheme();
  const [pasteText, setPasteText] = useState('');
  const [category, setCategory] = useState('ELEKTRIK');
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [currency, setCurrency] = useState('TRY');
  const [dueDate, setDueDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [status, setStatus] = useState('Bekliyor');
  const [paymentMethod, setPaymentMethod] = useState('Otomatik Talimat');
  const [accountId, setAccountId] = useState('');
  const [consumptionAmount, setConsumptionAmount] = useState('0');
  const [splitCount, setSplitCount] = useState(1);
  const [sharedPerson, setSharedPerson] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!open) {
      onDirtyChange?.(false);
      return;
    }
    onDirtyChange?.(Boolean(initialDraft));
    setError('');
    setPasteText('');
    if (bill) {
      setCategory(bill.category);
      setTitle(bill.title);
      setAmount(String(bill.totalBeforeSplit || bill.amount));
      setCurrency(bill.currency || 'TRY');
      setDueDate(bill.dueDate || new Date().toISOString().slice(0, 10));
      setStatus(bill.isPaid ? 'Ödendi' : 'Bekliyor');
      setPaymentMethod(bill.paymentMethod || 'Otomatik Talimat');
      setAccountId(bill.accountId || '');
      setConsumptionAmount(String(bill.consumptionAmount || 0));
      setSplitCount(bill.splitCount || 1);
      setSharedPerson('');
      setDescription(bill.description || '');
    } else if (initialDraft) {
      setCategory(initialDraft.category || 'ELEKTRIK');
      setTitle(initialDraft.title || '');
      setAmount(initialDraft.amount != null ? String(initialDraft.amount) : '');
      setCurrency(initialDraft.currency || 'TRY');
      setDueDate(initialDraft.dueDate || new Date().toISOString().slice(0, 10));
      setStatus(initialDraft.status || 'Bekliyor');
      setPaymentMethod(initialDraft.paymentMethod || 'Otomatik Talimat');
      setAccountId(accounts[0]?.id || '');
      setConsumptionAmount(initialDraft.consumption != null ? String(initialDraft.consumption) : '0');
      setSplitCount(1);
      setSharedPerson('');
      setDescription(initialDraft.description || 'Dosyadan otomatik ayrıştırıldı');
    } else {
      setCategory('ELEKTRIK');
      setTitle('');
      setAmount('');
      setCurrency('TRY');
      setDueDate(new Date().toISOString().slice(0, 10));
      setStatus('Bekliyor');
      setPaymentMethod('Otomatik Talimat');
      setAccountId(accounts[0]?.id || '');
      setConsumptionAmount('0');
      setSplitCount(1);
      setSharedPerson('');
      setDescription('');
    }
  }, [open, bill, initialDraft, accounts]);

  if (!open) return null;

  const activeCatMeta = categories.find((c) => c.name === category);
  const consumptionLabel =
    category === 'ELEKTRIK'
      ? 'Tüketim Miktarı (kWh)'
      : category === 'DOGALGAZ' || category === 'SU'
      ? 'Tüketim Miktarı (m³)'
      : 'Birim / Adet';

  const handleSmartPaste = async () => {
    if (!pasteText.trim()) return;
    try {
      const res = await api.smartPaste(pasteText);
      const first = res.items?.[0];
      if (first) {
        if (first.category) setCategory(first.category);
        if (first.title) setTitle(first.title);
        if (first.amount != null) setAmount(String(first.amount));
        if (first.currency) setCurrency(first.currency);
        if (first.dueDate) setDueDate(first.dueDate);
        if (first.consumption) setConsumptionAmount(String(first.consumption));
        if (first.paymentMethod) setPaymentMethod(first.paymentMethod);
        onDirtyChange?.(true);
      } else {
        setError('Metin içinden tutar veya fatura bilgisi ayrıştırılamadı.');
      }
    } catch (e: any) {
      setError(e.message || 'Smart Paste ayrıştırma hatası');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    const numAmt = Number(amount.replace(/\s+/g, '').replace(',', '.'));
    if (!title.trim()) {
      setError('Lütfen fatura / kurum başlığını girin.');
      return;
    }
    if (!Number.isFinite(numAmt) || numAmt <= 0) {
      setError('Lütfen 0’dan büyük geçerli bir tutar girin.');
      return;
    }
    setSaving(true);
    try {
      const payload = {
        category,
        title: title.trim(),
        amount: numAmt,
        originalAmount: numAmt,
        currency,
        dueDate,
        status,
        paymentMethod,
        accountId,
        consumptionAmount: Number(consumptionAmount.replace(',', '.')) || 0,
        splitCount,
        sharedPerson: sharedPerson.trim(),
        description: description.trim(),
      };
      const catLabel = activeCatMeta?.displayName || category;
      if (bill) {
        await api.updateBill(bill.id, payload);
        onSaved(`'${title.trim()}' güncellendi.`);
      } else {
        await api.createBill(payload);
        onSaved(`'${title.trim()}' kaydedildi.`, {
          kind: 'bill',
          title: title.trim(),
          categoryDisplay: catLabel,
          amount: numAmt,
          paymentMethod,
        });
      }
      onDirtyChange?.(false);
      onClose();
    } catch (err: any) {
      setError(err.message || 'Kayıt başarısız');
    } finally {
      setSaving(false);
    }
  };

  const inputCls = `w-full px-3 py-2 rounded-xl border text-[13px] outline-none transition-colors ${
    isDark
      ? 'bg-slate-950/70 border-white/10 text-slate-100 focus:border-sky-400'
      : 'bg-white border-slate-200 text-slate-900 focus:border-blue-500'
  }`;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className={`w-full max-w-xl rounded-2xl border p-6 shadow-2xl max-h-[90vh] overflow-y-auto ${
          isDark
            ? 'bg-slate-900/95 border-white/15 text-slate-100'
            : 'bg-white border-slate-200 text-slate-900'
        }`}
      >
        <div className="flex items-center justify-between mb-4">
          <h3 className="font-display text-lg font-bold">
            {bill ? 'Faturayı Düzenle' : 'Yeni Fatura Ekle'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Kapat"
            className={`p-2 rounded-xl border transition-colors ${
              isDark
                ? 'bg-white/10 border-white/15 text-slate-100 hover:bg-white/20 hover:text-white'
                : 'bg-slate-100 border-slate-200 text-slate-700 hover:bg-slate-200 hover:text-slate-950'
            }`}
          >
            <X size={18} />
          </button>
        </div>

        {/* Smart Paste */}
        {!bill && (
          <div
            className={`mb-4 p-3 rounded-xl border ${
              isDark ? 'bg-sky-500/10 border-sky-400/25' : 'bg-sky-50 border-sky-200'
            }`}
          >
            <div className="text-[11px] font-semibold text-sky-500 mb-1.5 flex items-center gap-1.5">
              <Wand2 size={13} /> SMS / E-Fatura Akıllı Ayrıştırıcı (Smart Paste)
            </div>
            <div className="flex gap-2">
              <input
                value={pasteText}
                onChange={(e) => setPasteText(e.target.value)}
                placeholder='Örn: "İGDAŞ 2.350,00 TL son ödeme 25.11.2026 (275 m3)"'
                className={inputCls}
              />
              <button
                type="button"
                onClick={handleSmartPaste}
                className="shrink-0 px-3 py-2 rounded-xl bg-sky-500 hover:bg-sky-400 text-white text-[12px] font-semibold"
              >
                Ayrıştır
              </button>
            </div>
          </div>
        )}

        <form onSubmit={handleSubmit} onChange={() => onDirtyChange?.(true)} className="space-y-3.5">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Kategori</label>
              <select value={category} onChange={(e) => setCategory(e.target.value)} className={inputCls}>
                {categories.map((c) => (
                  <option key={c.name} value={c.name} className={isDark ? 'bg-slate-900' : 'bg-white'}>
                    {c.displayName}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Durum</label>
              <select value={status} onChange={(e) => setStatus(e.target.value)} className={inputCls}>
                <option value="Bekliyor" className={isDark ? 'bg-slate-900' : 'bg-white'}>Bekliyor</option>
                <option value="Ödendi" className={isDark ? 'bg-slate-900' : 'bg-white'}>Ödendi</option>
              </select>
            </div>
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Fatura / Kurum Adı</label>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Örn: CK Boğaziçi Elektrik"
              className={inputCls}
            />
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2">
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Tutar</label>
              <input
                value={amount}
                onChange={(e) => setAmount(e.target.value)}
                placeholder="1450,00"
                className={`${inputCls} tabular-nums`}
              />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Para Birimi</label>
              <select value={currency} onChange={(e) => setCurrency(e.target.value)} className={inputCls}>
                <option value="TRY" className={isDark ? 'bg-slate-900' : 'bg-white'}>TRY (₺)</option>
                <option value="USD" className={isDark ? 'bg-slate-900' : 'bg-white'}>USD ($)</option>
                <option value="EUR" className={isDark ? 'bg-slate-900' : 'bg-white'}>EUR (€)</option>
              </select>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Son Ödeme Tarihi</label>
              <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} className={inputCls} />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Ödeme Yöntemi</label>
              <select value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value)} className={inputCls}>
                {paymentMethods.map((pm) => (
                  <option key={pm} value={pm} className={isDark ? 'bg-slate-900' : 'bg-white'}>
                    {pm}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">Bağlı Hesap / Kart</label>
              <select value={accountId} onChange={(e) => setAccountId(e.target.value)} className={inputCls}>
                <option value="" className={isDark ? 'bg-slate-900' : 'bg-white'}>Seçilmedi</option>
                {accounts.map((a) => (
                  <option key={a.id} value={a.id} className={isDark ? 'bg-slate-900' : 'bg-white'}>
                    {a.name}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">
                {consumptionLabel}
              </label>
              <input
                value={consumptionAmount}
                onChange={(e) => setConsumptionAmount(e.target.value)}
                placeholder="0"
                className={`${inputCls} tabular-nums`}
              />
            </div>
          </div>

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Ortak Paylaşım</label>
            <select
              value={splitCount}
              onChange={(e) => setSplitCount(Number(e.target.value))}
              className={inputCls}
            >
              <option value={1} className={isDark ? 'bg-slate-900' : 'bg-white'}>1 Kişi (Tamamı)</option>
              <option value={2} className={isDark ? 'bg-slate-900' : 'bg-white'}>2 Kişi (%50)</option>
              <option value={3} className={isDark ? 'bg-slate-900' : 'bg-white'}>3 Kişi</option>
              <option value={4} className={isDark ? 'bg-slate-900' : 'bg-white'}>4 Kişi</option>
            </select>
          </div>

          {splitCount > 1 && (
            <div>
              <label className="block text-[11px] font-semibold text-slate-400 mb-1">
                Alacak Kaydı Açılacak Kişi (Opsiyonel)
              </label>
              <input
                value={sharedPerson}
                onChange={(e) => setSharedPerson(e.target.value)}
                placeholder="Örn: Ahmet (Ev Arkadaşı)"
                className={inputCls}
              />
            </div>
          )}

          <div>
            <label className="block text-[11px] font-semibold text-slate-400 mb-1">Açıklama</label>
            <input
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Kısa not..."
              className={inputCls}
            />
          </div>

          {error && <div className="text-[12px] text-rose-400 font-medium">{error}</div>}

          <div className="flex justify-end gap-2.5 pt-2">
            <button
              type="button"
              onClick={onClose}
              className={`px-4 py-2 rounded-xl border text-[13px] font-medium ${
                isDark ? 'border-white/10 hover:bg-white/5' : 'border-slate-200 hover:bg-slate-100'
              }`}
            >
              Vazgeç
            </button>
            <button
              type="submit"
              disabled={saving}
              className="inline-flex items-center gap-1.5 px-5 py-2 rounded-xl bg-gradient-to-r from-blue-600 to-sky-500 text-white text-[13px] font-semibold shadow-lg shadow-sky-500/25"
            >
              <Check size={15} />
              <span>{saving ? 'Kaydediliyor...' : 'Kaydet'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
