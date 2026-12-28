import React, { useState } from 'react';
import {
  Wallet,
  CreditCard,
  ArrowRightLeft,
  Shield,
  Database,
  Trash2,
  List,
  Plus,
  Check,
  X,
  RotateCcw,
  CheckCircle2,
  AlertTriangle,
  RefreshCw,
  Eye,
  Lock,
} from 'lucide-react';
import { AccountItem, BackupPreview, SettingsPayload } from '../types';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { formatCurrency } from '../utils/format';
import { GlassCard } from '../components/GlassCard';
import { LiquidWaveBar } from '../components/LiquidWaveBar';
import { HolographicCreditCard } from '../components/HolographicCreditCard';

interface SettingsViewProps {
  data: SettingsPayload | null;
  onRefresh: () => void;
  onToast: (msg: string) => void;
}

export function SettingsView({ data, onRefresh, onToast }: SettingsViewProps) {
  const { isDark, privacyMode, toggleTheme } = useTheme();
  const [subTab, setSubTab] = useState<'accounts' | 'goals' | 'backups' | 'security'>('accounts');

  // Add account state
  const [accName, setAccName] = useState('');
  const [accType, setAccType] = useState('Banka Hesabı');
  const [accBalance, setAccBalance] = useState('');
  const [accLimit, setAccLimit] = useState('0');

  // Transfer state
  const [fromId, setFromId] = useState('');
  const [toTarget, setToTarget] = useState('');
  const [txAmount, setTxAmount] = useState('');

  // Account ledger modal
  const [ledgerAcc, setLedgerAcc] = useState<AccountItem | null>(null);
  const [ledgerTx, setLedgerTx] = useState<any[]>([]);

  // Card pay modal
  const [payCardAcc, setPayCardAcc] = useState<AccountItem | null>(null);
  const [paySourceId, setPaySourceId] = useState('');
  const [payAmount, setPayAmount] = useState('');

  // Goal / Subscription / PIN
  const [goalName, setGoalName] = useState('');
  const [goalTarget, setGoalTarget] = useState('');
  const [pinInput, setPinInput] = useState('');
  const [backupPreview, setBackupPreview] = useState<BackupPreview | null>(null);
  const [previewLoading, setPreviewLoading] = useState<string | null>(null);
  const [auditing, setAuditing] = useState(false);
  const pinInputRef = React.useRef<HTMLInputElement | null>(null);

  if (!data) {
    return <div className="p-8 text-sm text-slate-400">Ayarlar yükleniyor...</div>;
  }

  const inputCls = `px-3 py-2 rounded-xl border text-[13px] outline-none ${
    isDark ? 'bg-slate-950/70 border-white/10 text-slate-100' : 'bg-white border-slate-200 text-slate-900'
  }`;

  const bankAccounts = data.accounts.filter((a) => !a.isCreditCard);

  const handleOpenLedger = async (acc: AccountItem) => {
    setLedgerAcc(acc);
    const res = await api.accountLedger(acc.id);
    setLedgerTx(res.transactions || []);
  };

  const handleAddAccount = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!accName.trim()) return;
    await api.addAccount({
      name: accName.trim(),
      type: accType,
      balance: Number(accBalance.replace(',', '.')) || 0,
      limit: Number(accLimit.replace(',', '.')) || 0,
    });
    setAccName('');
    setAccBalance('');
    setAccLimit('0');
    onToast('Hesap kaydedildi.');
    onRefresh();
  };

  const handleTransfer = async (e: React.FormEvent) => {
    e.preventDefault();
    const from = fromId || bankAccounts[0]?.id;
    const to = toTarget || (data.accounts[1] ? `ACC:${data.accounts[1].id}` : '');
    const amt = Number(txAmount.replace(',', '.'));
    if (!from || !to || !amt || amt <= 0) return;
    await api.transfer(from, to, amt, 'Web Çift Taraflı Transfer');
    setTxAmount('');
    onToast(`${formatCurrency(amt)} harcama KPI'larını bozmadan aktarıldı.`);
    onRefresh();
  };

  const handlePayCard = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!payCardAcc) return;
    const src = paySourceId || bankAccounts[0]?.id;
    const amt = Number(payAmount.replace(',', '.'));
    if (!src || !amt || amt <= 0) return;
    const res = await api.payCard(payCardAcc.id, src, amt);
    setPayCardAcc(null);
    onToast(`${formatCurrency(res.paid)} kredi kartı ekstresi ödendi.`);
    onRefresh();
  };

  const integrity = data.integrity;
  const integrityHealthy = integrity ? integrity.healthy : true;

  return (
    <div className="space-y-4">
      {/* Data Integrity Health Badge & Sub-navigation */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2">
          {[
            { k: 'accounts', label: 'Hesaplar & Cüzdan', icon: Wallet },
            { k: 'goals', label: 'Hedefler & Borç / Alacak', icon: CreditCard },
            { k: 'backups', label: 'Yedekleme & Veri Sıfırlama', icon: Database },
            { k: 'security', label: 'PIN Güvenliği & Görünüm', icon: Shield },
          ].map((t) => {
            const Icon = t.icon;
            const active = subTab === t.k;
            return (
              <button
                key={t.k}
                onClick={() => setSubTab(t.k as any)}
                className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl border text-[13px] font-semibold transition-all ${
                  active
                    ? 'bg-sky-500/15 border-sky-400/40 text-sky-400'
                    : isDark
                    ? 'bg-slate-900/60 border-white/10 text-slate-400 hover:text-slate-200'
                    : 'bg-white border-slate-200 text-slate-600'
                }`}
              >
                <Icon size={15} />
                <span>{t.label}</span>
              </button>
            );
          })}
        </div>

        <div
          className={`inline-flex items-center gap-2.5 px-3.5 py-1.5 rounded-xl border text-xs font-semibold ${
            integrityHealthy
              ? isDark
                ? 'bg-emerald-500/10 border-emerald-400/30 text-emerald-300'
                : 'bg-emerald-50 border-emerald-200 text-emerald-700'
              : isDark
              ? 'bg-amber-500/10 border-amber-400/30 text-amber-300'
              : 'bg-amber-50 border-amber-200 text-amber-700'
          }`}
        >
          {integrityHealthy ? <CheckCircle2 size={14} /> : <AlertTriangle size={14} />}
          <span>{integrity?.badgeText || 'Bütünlük Doğrulandı • 0 Hata'}</span>
          {integrity && (
            <span className="text-[11px] opacity-75 hidden sm:inline">
              ({integrity.checkedRecords} kayıt)
            </span>
          )}
          <button
            type="button"
            disabled={auditing}
            onClick={async () => {
              setAuditing(true);
              try {
                const rep = await api.runAudit();
                onToast(`${rep.badgeText} (${rep.checkedRecords} kayıt kontrol edildi)`);
                onRefresh();
              } finally {
                setAuditing(false);
              }
            }}
            className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-lg border text-[11px] font-semibold transition-colors ${
              isDark ? 'border-white/15 hover:bg-white/10' : 'border-slate-300 hover:bg-white/80'
            }`}
          >
            <RefreshCw size={11} className={auditing ? 'animate-spin' : ''} />
            <span>Yeniden Tara</span>
          </button>
        </div>
      </div>

      {integrity && !integrity.healthy && integrity.issues.length > 0 && (
        <GlassCard className="border-amber-400/30 space-y-2">
          <div className="flex items-center gap-2 text-xs font-bold text-amber-400">
            <AlertTriangle size={14} />
            <span>Veri Bütünlüğü Denetim Bulguları ({integrity.issues.length})</span>
          </div>
          <div className="space-y-1 max-h-36 overflow-y-auto text-xs">
            {integrity.issues.map((iss, idx) => (
              <div key={idx} className="flex items-center justify-between px-2.5 py-1.5 rounded-lg border border-white/10">
                <span>
                  <strong className="text-amber-400">[{iss.severity}]</strong> {iss.file}
                  {iss.recordId ? ` (${iss.recordId})` : ''}: {iss.message}
                </span>
              </div>
            ))}
          </div>
        </GlassCard>
      )}

      {/* TAB 1: ACCOUNTS */}
      {subTab === 'accounts' && (
        <div className="space-y-4">
          <GlassCard>
            <form onSubmit={handleAddAccount} className="grid grid-cols-1 md:grid-cols-12 gap-3">
              <input value={accName} onChange={(e) => setAccName(e.target.value)} placeholder="Hesap Adı" className={`${inputCls} md:col-span-3`} />
              <select value={accType} onChange={(e) => setAccType(e.target.value)} className={`${inputCls} md:col-span-3`}>
                <option value="Banka Hesabı" className={isDark ? 'bg-slate-900' : 'bg-white'}>Banka Hesabı</option>
                <option value="Kredi Kartı" className={isDark ? 'bg-slate-900' : 'bg-white'}>Kredi Kartı</option>
                <option value="Nakit / Birikim" className={isDark ? 'bg-slate-900' : 'bg-white'}>Nakit / Birikim</option>
              </select>
              <input value={accBalance} onChange={(e) => setAccBalance(e.target.value)} placeholder="Bakiye (₺)" className={`${inputCls} md:col-span-2 tabular-nums`} />
              <input value={accLimit} onChange={(e) => setAccLimit(e.target.value)} placeholder="Limit (Kart ise)" className={`${inputCls} md:col-span-2 tabular-nums`} />
              <button type="submit" className="md:col-span-2 inline-flex items-center justify-center gap-1.5 px-3 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold whitespace-nowrap">
                <Plus size={14} className="shrink-0" /> <span>Hesap Ekle</span>
              </button>
            </form>
          </GlassCard>

          <div className="space-y-4">
            {data.accounts.map((acc) => {
              const availLimit = acc.isCreditCard ? Math.max(0, acc.limit - acc.usedAmount) : acc.balance;
              const usedRatio = acc.isCreditCard && acc.limit > 0 ? Math.min(100, (acc.usedAmount / acc.limit) * 100) : 0;
              if (acc.isCreditCard) {
                return (
                  <GlassCard key={acc.id} padding="p-5">
                    <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-center">
                      {/* 3D Holographic Flippable Credit Card Preview */}
                      <div className="lg:col-span-5">
                        <HolographicCreditCard
                          acc={acc}
                          privacyMode={privacyMode}
                          subscriptions={data.subscriptions || []}
                        />
                      </div>

                      {/* Unambiguous Separated Debt vs Available Limit Metrics + Actions */}
                      <div className="lg:col-span-7 flex flex-col justify-between gap-4">
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                          <div
                            className={`p-3.5 rounded-2xl border ${
                              isDark ? 'bg-amber-500/10 border-amber-400/25' : 'bg-amber-50/90 border-amber-200'
                            }`}
                          >
                            <div className="text-[11px] font-semibold text-amber-400 uppercase tracking-wide">
                              Dönem Borcu
                            </div>
                            <div className="font-display text-xl font-extrabold text-rose-400 tabular-nums mt-0.5">
                              {formatCurrency(acc.usedAmount, privacyMode)}
                            </div>
                          </div>

                          <div
                            className={`p-3.5 rounded-2xl border ${
                              isDark ? 'bg-emerald-500/10 border-emerald-400/25' : 'bg-emerald-50/90 border-emerald-200'
                            }`}
                          >
                            <div className="text-[11px] font-semibold text-emerald-500 uppercase tracking-wide">
                              Kullanılabilir Limit
                            </div>
                            <div className="font-display text-xl font-extrabold text-emerald-400 tabular-nums mt-0.5">
                              {formatCurrency(availLimit, privacyMode)}
                            </div>
                          </div>
                        </div>

                        <div>
                          <div className="flex items-center justify-between text-[11px] text-slate-400 mb-1.5 tabular-nums">
                            <span>Kart Kullanım Oranı: %{usedRatio.toFixed(1).replace('.', ',')}</span>
                            <span>Gelecek Ay Taksit Yükü: {formatCurrency(acc.nextInstallmentLoad || 0, privacyMode)}</span>
                          </div>
                          <div className={`h-2 rounded-full overflow-hidden ${isDark ? 'bg-white/10' : 'bg-slate-200'}`}>
                            <div
                              className="h-full rounded-full transition-all duration-500"
                              style={{
                                width: `${Math.max(2, usedRatio)}%`,
                                background: usedRatio >= 80 ? '#EF4444' : 'linear-gradient(90deg, #10B981, #F59E0B)',
                              }}
                            />
                          </div>
                        </div>

                        <div className="flex flex-wrap items-center justify-end gap-2">
                          <button
                            onClick={() => handleOpenLedger(acc)}
                            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold ${
                              isDark ? 'border-white/10 hover:bg-white/10' : 'border-slate-200 hover:bg-slate-100'
                            }`}
                          >
                            <List size={13} /> Hareketler
                          </button>
                          {acc.usedAmount > 0.01 && (
                            <button
                              onClick={() => {
                                setPayCardAcc(acc);
                                setPaySourceId(bankAccounts[0]?.id || '');
                                setPayAmount(String(acc.usedAmount));
                              }}
                              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-gradient-to-r from-blue-600 to-cyan-500 hover:from-blue-500 hover:to-cyan-400 text-white text-xs font-semibold shadow-sm"
                            >
                              <CreditCard size={13} /> Kart Ekstresi
                            </button>
                          )}
                          <button
                            onClick={async () => {
                              await api.deleteAccount(acc.id);
                              onRefresh();
                            }}
                            className="p-2 rounded-xl text-slate-400 hover:text-rose-400 hover:bg-rose-500/10"
                          >
                            <Trash2 size={14} />
                          </button>
                        </div>
                      </div>
                    </div>
                  </GlassCard>
                );
              }

              return (
                <GlassCard key={acc.id} padding="px-5 py-4">
                  <div className="flex flex-wrap items-center justify-between gap-4">
                    <div className="min-w-0 flex-1">
                      <div className="font-bold text-[14px] flex flex-wrap items-center gap-2">
                        <span>{acc.name}</span>
                        <span className="text-xs font-normal text-slate-400">• {acc.type}</span>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-2.5 shrink-0">
                      <span className={`font-display font-bold text-[15px] tabular-nums ${acc.balance >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                        {formatCurrency(acc.balance, privacyMode)}
                      </span>
                      <button
                        onClick={() => handleOpenLedger(acc)}
                        className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl border text-xs font-semibold ${
                          isDark ? 'border-white/10 hover:bg-white/10' : 'border-slate-200 hover:bg-slate-100'
                        }`}
                      >
                        <List size={13} /> Hareketler
                      </button>
                      <button
                        onClick={async () => {
                          await api.deleteAccount(acc.id);
                          onRefresh();
                        }}
                        className="p-2 rounded-xl text-slate-400 hover:text-rose-400 hover:bg-rose-500/10"
                      >
                        <Trash2 size={14} />
                      </button>
                    </div>
                  </div>
                </GlassCard>
              );
            })}
          </div>

          {/* Double-Entry Transfer Strip */}
          <GlassCard>
            <div className="text-[12px] font-semibold text-slate-400 mb-2.5 flex items-center gap-1.5">
              <ArrowRightLeft size={14} className="text-emerald-400" /> Çift Taraflı İç Transfer / Kumbara Aktarımı
            </div>
            <form onSubmit={handleTransfer} className="grid grid-cols-1 md:grid-cols-4 gap-3">
              <select value={fromId || bankAccounts[0]?.id || ''} onChange={(e) => setFromId(e.target.value)} className={inputCls}>
                {bankAccounts.map((a) => (
                  <option key={a.id} value={a.id} className={isDark ? 'bg-slate-900' : 'bg-white'}>{a.name}</option>
                ))}
              </select>
              <select value={toTarget} onChange={(e) => setToTarget(e.target.value)} className={inputCls}>
                <option value="" className={isDark ? 'bg-slate-900' : 'bg-white'}>Hedef Seçin...</option>
                {data.accounts.map((a) => (
                  <option key={a.id} value={`ACC:${a.id}`} className={isDark ? 'bg-slate-900' : 'bg-white'}>{a.name}</option>
                ))}
                {data.goals.map((g) => (
                  <option key={g.id} value={`GOAL:${g.id}`} className={isDark ? 'bg-slate-900' : 'bg-white'}>Kumbara: {g.name}</option>
                ))}
              </select>
              <input value={txAmount} onChange={(e) => setTxAmount(e.target.value)} placeholder="Tutar (₺)" className={`${inputCls} tabular-nums`} />
              <button type="submit" className="px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold">
                Transfer Yap
              </button>
            </form>
          </GlassCard>
        </div>
      )}

      {/* TAB 2: GOALS & DEBTS */}
      {subTab === 'goals' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <GlassCard className="space-y-3">
            <h3 className="font-bold text-sm">Birikim Hedefleri (hedefler.csv)</h3>
            <form
              onSubmit={async (e) => {
                e.preventDefault();
                if (!goalName.trim()) return;
                await api.addGoal({ name: goalName.trim(), targetAmount: Number(goalTarget) || 25000, savedAmount: 0 });
                setGoalName('');
                setGoalTarget('');
                onRefresh();
              }}
              className="flex gap-2"
            >
              <input value={goalName} onChange={(e) => setGoalName(e.target.value)} placeholder="Hedef Adı" className={`${inputCls} flex-1`} />
              <input value={goalTarget} onChange={(e) => setGoalTarget(e.target.value)} placeholder="Tutar (₺)" className={`${inputCls} w-28`} />
              <button type="submit" className="px-3 py-2 rounded-xl bg-sky-500 text-white text-xs font-semibold">Ekle</button>
            </form>
            {data.goals.map((g) => (
              <div
                key={g.id}
                className={`p-3.5 rounded-2xl border space-y-2 ${
                  isDark ? 'border-white/10 bg-white/[0.03]' : 'border-slate-200 bg-slate-50/70'
                }`}
              >
                <div className="flex justify-between text-xs font-bold">
                  <span>{g.name} (Hedef Kumbarası)</span>
                  <span className="text-emerald-400 tabular-nums">
                    {formatCurrency(g.savedAmount, privacyMode)} / {formatCurrency(g.targetAmount, privacyMode)}
                  </span>
                </div>
                <LiquidWaveBar
                  percent={g.completionPercent}
                  color="#10B981"
                  height={20}
                  labelLeft={`%${g.completionPercent.toFixed(1).replace('.', ',')}`}
                  labelRight={`${formatCurrency(Math.max(0, g.targetAmount - g.savedAmount), privacyMode)} kaldı`}
                />
              </div>
            ))}
          </GlassCard>

          <GlassCard className="space-y-3">
            <h3 className="font-bold text-sm">Kişisel Borç & Alacak Defteri</h3>
            {data.debts.map((d) => (
              <div key={d.id} className="p-3 rounded-xl border border-white/10 bg-white/[0.03] flex items-center justify-between gap-2 text-xs">
                <div>
                  <div className="font-bold">{d.personName} • {d.type}</div>
                  <div className="text-slate-400">{d.description} ({d.dueDate})</div>
                </div>
                <div className="flex items-center gap-2">
                  <span className={`font-bold tabular-nums ${d.isReceivable ? 'text-emerald-400' : 'text-rose-400'}`}>
                    {formatCurrency(d.amount, privacyMode)}
                  </span>
                  {!d.settled && (
                    <button
                      onClick={async () => {
                        await api.settleDebt(d.id, bankAccounts[0]?.id || '');
                        onToast(`${d.personName} kaydı kapatıldı.`);
                        onRefresh();
                      }}
                      className="px-2.5 py-1 rounded-lg bg-emerald-600 text-white font-semibold"
                    >
                      Tahsil Et / Kapat
                    </button>
                  )}
                </div>
              </div>
            ))}
          </GlassCard>
        </div>
      )}

      {/* TAB 3: BACKUPS & RESET */}
      {subTab === 'backups' && (
        <div className="space-y-4">
          <GlassCard className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <div className="font-bold text-sm">Veri Sıfırlama / Örnek Veri Yükleme</div>
              <div className="text-xs text-slate-400">Tüm işlemler öncesi backups/ klasörüne otomatik koruma yedeği alınır.</div>
            </div>
            <div className="flex gap-2">
              <button
                onClick={async () => {
                  await api.loadSamples();
                  onToast('12 aylık mevsimsel örnek veri seti (Ara 2025 – Kas 2026) yüklendi.');
                  onRefresh();
                }}
                className="px-3.5 py-2 rounded-xl border border-white/15 text-xs font-semibold hover:bg-white/10"
              >
                Örnek Verileri Yükle
              </button>
              <button
                onClick={async () => {
                  if (!window.confirm('Tüm kayıtlar yedeklenip temizlenecek. Devam edilsin mi?')) return;
                  await api.resetWorkspace();
                  onToast('Çalışma alanı temizlendi.');
                  onRefresh();
                }}
                className="px-3.5 py-2 rounded-xl bg-rose-600 hover:bg-rose-500 text-white text-xs font-semibold"
              >
                Tüm Kayıtları Temizle
              </button>
            </div>
          </GlassCard>

          <GlassCard className="space-y-2">
            <div className="flex items-center justify-between mb-2">
              <h3 className="font-bold text-sm">Otomatik Zaman Damgalı Yedekler (data/backups • Son 10 Nokta)</h3>
              <span className="text-[11px] text-slate-400">{data.backups.length} anlık görüntü</span>
            </div>
            {data.backups.length === 0 && (
              <div className="text-xs text-slate-400 py-3">Henüz faturalar yedeği oluşturulmamış.</div>
            )}
            {data.backups.map((bk) => (
              <div key={bk.name} className="flex flex-wrap items-center justify-between gap-2 p-2.5 rounded-xl border border-white/10 text-xs">
                <span className="font-medium font-mono">{bk.name} ({Math.max(1, Math.round(bk.sizeBytes / 1024))} KB)</span>
                <div className="flex items-center gap-2">
                  <button
                    type="button"
                    disabled={previewLoading === bk.name}
                    onClick={async () => {
                      setPreviewLoading(bk.name);
                      try {
                        const prev = await api.previewBackup(bk.name);
                        setBackupPreview(prev);
                      } finally {
                        setPreviewLoading(null);
                      }
                    }}
                    className={`inline-flex items-center gap-1 px-3 py-1 rounded-lg border font-semibold ${
                      isDark
                        ? 'border-white/15 text-slate-200 hover:bg-white/10'
                        : 'border-slate-300 text-slate-700 hover:bg-slate-100'
                    }`}
                  >
                    <Eye size={12} /> {previewLoading === bk.name ? 'Yükleniyor...' : 'Önizle'}
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      await api.restoreBackup(bk.name);
                      setBackupPreview(null);
                      onToast(`${bk.name} yedeğinden geri yükleme tamamlandı.`);
                      onRefresh();
                    }}
                    className="inline-flex items-center gap-1 px-3 py-1 rounded-lg bg-sky-500/15 text-sky-400 border border-sky-400/30 font-semibold hover:bg-sky-500/25"
                  >
                    <RotateCcw size={12} /> Geri Yükle
                  </button>
                </div>
              </div>
            ))}

            {backupPreview && (
              <div className={`mt-3 p-3.5 rounded-xl border space-y-2.5 ${
                isDark ? 'bg-slate-950/60 border-sky-400/30' : 'bg-slate-50 border-sky-200'
              }`}>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="text-xs">
                    <span className="font-bold text-sky-400">Geri Yükleme Noktası Önizlemesi:</span>{' '}
                    <span className="font-mono">{backupPreview.fileName}</span> •{' '}
                    <strong>{backupPreview.billCount}</strong> fatura • Toplam{' '}
                    <strong className="tabular-nums">{formatCurrency(backupPreview.totalAmount, privacyMode)}</strong>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={async () => {
                        await api.restoreBackup(backupPreview.fileName);
                        onToast(`${backupPreview.fileName} yedeğine dönüldü.`);
                        setBackupPreview(null);
                        onRefresh();
                      }}
                      className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-sky-500 text-white text-[11px] font-semibold"
                    >
                      <RotateCcw size={11} /> Bu Noktaya Dön
                    </button>
                    <button
                      type="button"
                      onClick={() => setBackupPreview(null)}
                      className="text-slate-400 hover:text-slate-200"
                      aria-label="Önizlemeyi kapat"
                    >
                      <X size={14} />
                    </button>
                  </div>
                </div>
                <div className="max-h-44 overflow-y-auto space-y-1 text-[11px]">
                  {backupPreview.sampleRows.map((row) => (
                    <div key={row.id} className="flex items-center justify-between px-2 py-1 rounded-lg border border-white/10">
                      <span className="truncate max-w-[55%]">
                        <span className="font-mono opacity-70">{row.id}</span> • <strong>{row.title}</strong> ({row.category})
                      </span>
                      <span className="tabular-nums whitespace-nowrap">
                        {row.dueDate} • <strong>{formatCurrency(row.amount, privacyMode)}</strong>
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </GlassCard>
        </div>
      )}

      {/* TAB 4: SECURITY & THEME */}
      {subTab === 'security' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <GlassCard className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <Lock size={15} className={data.pinEnabled ? 'text-emerald-400' : 'text-slate-400'} />
                <h3 className="font-bold text-sm">AES-256-GCM Şifreli Kasa & PIN Kilidi</h3>
              </div>
              <button
                type="button"
                role="switch"
                aria-checked={data.pinEnabled}
                onClick={async () => {
                  if (data.pinEnabled) {
                    await api.setPin('');
                    onToast('AES-256-GCM kasa devre dışı bırakıldı.');
                    onRefresh();
                  } else if (pinInput.trim().length >= 4) {
                    await api.setPin(pinInput.trim());
                    setPinInput('');
                    onToast('AES-256-GCM şifreli kasa (data/monetra.vault) etkinleştirildi.');
                    onRefresh();
                  } else {
                    onToast('Kasayı şifrelemek için aşağıya 4-6 haneli PIN girin.');
                    pinInputRef.current?.focus();
                  }
                }}
                className={`relative inline-flex h-6 w-11 items-center rounded-full transition-colors ${
                  data.pinEnabled ? 'bg-emerald-500' : isDark ? 'bg-slate-700' : 'bg-slate-300'
                }`}
              >
                <span
                  className={`inline-block h-4 w-4 transform rounded-full bg-white transition-transform ${
                    data.pinEnabled ? 'translate-x-6' : 'translate-x-1'
                  }`}
                />
              </button>
            </div>
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-400">
              <span>
                Durum:{' '}
                <strong className={data.pinEnabled ? 'text-emerald-400' : 'text-amber-400'}>
                  {data.pinEnabled ? 'PIN Aktif (PBKDF2 + AES-256-GCM)' : 'PIN Tanımlı Değil'}
                </strong>
              </span>
              <span className="font-mono text-[11px] px-2 py-0.5 rounded-md border border-white/10">
                {data.vaultFileExists
                  ? `data/monetra.vault (${Math.max(1, Math.round((data.vaultFileBytes || 0) / 1024))} KB)`
                  : 'Düz CSV Modu'}
              </span>
            </div>
            <div className="flex gap-2 min-w-0">
              <input
                ref={pinInputRef}
                type="password"
                value={pinInput}
                onChange={(e) => setPinInput(e.target.value)}
                placeholder="4-6 haneli yeni PIN (boş = kaldır)"
                className={`${inputCls} flex-1 min-w-0`}
              />
              <button
                type="button"
                onClick={async () => {
                  await api.setPin(pinInput);
                  const hadPin = Boolean(pinInput.trim());
                  setPinInput('');
                  onToast(hadPin ? 'PIN kilidi ve monetra.vault etkinleştirildi.' : 'PIN kilidi kaldırıldı.');
                  onRefresh();
                }}
                className="shrink-0 px-4 py-2 rounded-xl bg-sky-500 text-white text-xs font-semibold hover:bg-sky-400"
              >
                Uygula
              </button>
            </div>
          </GlassCard>

          <GlassCard className="space-y-3">
            <h3 className="font-bold text-sm">Tema Motoru</h3>
            <p className="text-xs text-slate-400">
              Aktif Tema: <strong>{isDark ? 'Midnight Glass (Koyu Mod)' : 'Crystal Alabaster (Açık Mod)'}</strong>
            </p>
            <button
              onClick={toggleTheme}
              className="px-4 py-2 rounded-xl bg-gradient-to-r from-blue-600 to-sky-500 text-white text-xs font-semibold"
            >
              Temayı Değiştir
            </button>
          </GlassCard>
        </div>
      )}

      {/* Account Ledger Modal */}
      {ledgerAcc && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4" onClick={() => setLedgerAcc(null)}>
          <div onClick={(e) => e.stopPropagation()} className={`w-full max-w-2xl rounded-2xl border p-6 shadow-2xl max-h-[80vh] overflow-y-auto ${isDark ? 'bg-slate-900 border-white/15' : 'bg-white border-slate-200'}`}>
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-bold text-base">{ledgerAcc.name} — Hesap Hareketleri</h3>
              <button onClick={() => setLedgerAcc(null)} className="text-slate-400"><X size={18} /></button>
            </div>
            <div className="space-y-2">
              {ledgerTx.map((tx) => (
                <div key={tx.id} className="flex items-center justify-between p-2.5 rounded-xl border border-white/10 text-xs">
                  <div>
                    <div className="font-bold">{tx.description}</div>
                    <div className="text-slate-400">{tx.timestamp} • {tx.type}</div>
                  </div>
                  <div className="text-right tabular-nums">
                    <div className={`font-bold ${tx.amount >= 0 ? 'text-emerald-400' : 'text-rose-400'}`}>
                      {tx.amount >= 0 ? '+' : ''}{formatCurrency(tx.amount, privacyMode)}
                    </div>
                    <div className="text-slate-400">Bakiye: {formatCurrency(tx.balanceAfter, privacyMode)}</div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Credit Card Pay Modal */}
      {payCardAcc && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-sm p-4" onClick={() => setPayCardAcc(null)}>
          <div onClick={(e) => e.stopPropagation()} className={`w-full max-w-md rounded-2xl border p-6 shadow-2xl ${isDark ? 'bg-slate-900 border-white/15' : 'bg-white border-slate-200'}`}>
            <h3 className="font-bold text-base mb-3">{payCardAcc.name} — Ekstre Öde</h3>
            <form onSubmit={handlePayCard} className="space-y-3">
              <div>
                <label className="block text-xs text-slate-400 mb-1">Kaynak Banka Hesabı</label>
                <select value={paySourceId} onChange={(e) => setPaySourceId(e.target.value)} className={`${inputCls} w-full`}>
                  {bankAccounts.map((a) => (
                    <option key={a.id} value={a.id} className={isDark ? 'bg-slate-900' : 'bg-white'}>{a.name} ({formatCurrency(a.balance)})</option>
                  ))}
                </select>
              </div>
              <div>
                <label className="block text-xs text-slate-400 mb-1">Ödenecek Tutar (₺)</label>
                <input value={payAmount} onChange={(e) => setPayAmount(e.target.value)} className={`${inputCls} w-full tabular-nums`} />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => setPayCardAcc(null)} className="px-4 py-2 rounded-xl border border-white/10 text-xs">İptal</button>
                <button type="submit" className="inline-flex items-center gap-1 px-4 py-2 rounded-xl bg-sky-500 text-white text-xs font-semibold">
                  <Check size={14} /> Ekstreyi Öde
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
