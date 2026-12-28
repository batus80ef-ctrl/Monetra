import React, { useCallback, useEffect, useState } from 'react';
import { CheckCircle2, Sparkles, Wallet, Compass } from 'lucide-react';
import {
  AnalyticsPayload,
  BillItem,
  BudgetsPayload,
  DashboardPayload,
  HealthInfo,
  InvoicesPayload,
  RuleItem,
  GoalItem,
  SettingsPayload,
  TelemetryPayload,
  ViewKey,
} from './types';
import { api } from './api';
import { ThemeProvider, useTheme } from './context/ThemeContext';
import { Sidebar } from './components/Sidebar';
import { TopBar } from './components/TopBar';
import { CommandPalette } from './components/CommandPalette';
import { WelcomeVaultScreen } from './components/WelcomeVaultScreen';
import { FileDropPortal } from './components/FileDropPortal';
import { DigitalReceiptToast, ReceiptData } from './components/DigitalReceiptToast';
import { ZenAmbientModal } from './components/ZenAmbientModal';
import { TelemetryDrawer } from './components/TelemetryDrawer';
import { BillModal } from './components/modals/BillModal';
import { IncomeModal } from './components/modals/IncomeModal';
import { DashboardView } from './views/DashboardView';
import { InvoicesView } from './views/InvoicesView';
import { AnalyticsView } from './views/AnalyticsView';
import { BudgetsView } from './views/BudgetsView';
import { RulesView } from './views/RulesView';
import { SettingsView } from './views/SettingsView';

function Shell() {
  const { isDark, setTheme } = useTheme();
  const [health, setHealth] = useState<HealthInfo | null>(null);
  const [enteredVault, setEnteredVault] = useState(false);
  const [forceRelock, setForceRelock] = useState(false);
  const [unlockNonce, setUnlockNonce] = useState(0);

  const [activeView, setActiveView] = useState<ViewKey>('dashboard');
  const [period, setPeriod] = useState<string>('');
  const [hideRent, setHideRent] = useState(false);
  const [diffMode, setDiffMode] = useState(false);
  const [mcSeed, setMcSeed] = useState(202611);

  const [dashboardData, setDashboardData] = useState<DashboardPayload | null>(null);
  const [invoicesData, setInvoicesData] = useState<InvoicesPayload | null>(null);
  const [analyticsData, setAnalyticsData] = useState<AnalyticsPayload | null>(null);
  const [budgetsData, setBudgetsData] = useState<BudgetsPayload | null>(null);
  const [rulesData, setRulesData] = useState<{ rules: RuleItem[]; goals: GoalItem[] }>({ rules: [], goals: [] });
  const [settingsData, setSettingsData] = useState<SettingsPayload | null>(null);

  const [commandOpen, setCommandOpen] = useState(false);
  const [billModalOpen, setBillModalOpen] = useState(false);
  const [editingBill, setEditingBill] = useState<BillItem | null>(null);
  const [billDraft, setBillDraft] = useState<Record<string, any> | null>(null);
  const [droppedCsvText, setDroppedCsvText] = useState<string | null>(null);
  const [dragPortalOpen, setDragPortalOpen] = useState(false);
  const [zenOpen, setZenOpen] = useState(false);
  const [telemetryOpen, setTelemetryOpen] = useState(false);
  const [telemetryData, setTelemetryData] = useState<TelemetryPayload | null>(null);
  const [billDirty, setBillDirty] = useState(false);
  const [incomeDirty, setIncomeDirty] = useState(false);
  const [receipt, setReceipt] = useState<ReceiptData | null>(null);
  const [incomeModalOpen, setIncomeModalOpen] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3200);
  }, []);

  const triggerReceipt = useCallback(
    (info?: { kind: 'bill' | 'income'; title: string; categoryDisplay: string; amount: number; paymentMethod?: string }) => {
      if (!info) return;
      const now = new Date();
      const ts = now.toLocaleString('tr-TR', {
        day: '2-digit',
        month: 'short',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      });
      setReceipt({
        ...info,
        timestamp: ts,
        refNo: String(Math.floor(100000 + (now.getTime() % 899999))),
      });
    },
    []
  );

  const loadAll = useCallback(async () => {
    try {
      const h = await api.health();
      setHealth(h);
      if (h.themeMode === 'LIGHT' || h.themeMode === 'DARK') {
        setTheme(h.themeMode);
      }
      if (!h.unlocked) return;

      const [dash, inv, anal, bud, rul, setRes] = await Promise.all([
        api.dashboard(period, hideRent, diffMode),
        api.invoices({ period }),
        api.analytics(period, mcSeed, 1500),
        api.budgets(period),
        api.rules(),
        api.settings(),
      ]);

      if (!period && dash.period) {
        setPeriod(dash.period);
      }
      setDashboardData(dash);
      setInvoicesData(inv);
      setAnalyticsData(anal);
      setBudgetsData(bud);
      setRulesData(rul);
      setSettingsData(setRes);
      if (anal?.telemetry) {
        setTelemetryData(anal.telemetry);
      }
    } catch (err) {
      console.error(err);
    }
  }, [period, hideRent, diffMode, mcSeed]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  // 5-second Heartbeat Ping keeping Java HttpServer alive seamlessly across reloads
  useEffect(() => {
    api.ping().catch(() => {});
    const timer = window.setInterval(() => {
      api.ping().catch(() => {});
    }, 5000);
    return () => window.clearInterval(timer);
  }, []);

  const hasUnsavedModal = (billModalOpen && billDirty) || (incomeModalOpen && incomeDirty);

  // Native Confirmation Guard against accidental tab close / reload when editing forms
  useEffect(() => {
    if (!hasUnsavedModal) return;
    const onBeforeUnload = (e: BeforeUnloadEvent) => {
      e.preventDefault();
      e.returnValue = '';
    };
    window.addEventListener('beforeunload', onBeforeUnload);
    return () => window.removeEventListener('beforeunload', onBeforeUnload);
  }, [hasUnsavedModal]);

  const toggleTelemetryDrawer = useCallback(() => {
    setTelemetryOpen((prev) => {
      const next = !prev;
      if (next) {
        api.telemetry(period).then(setTelemetryData).catch(() => {});
      }
      return next;
    });
  }, [period]);

  // Global keyboard shortcuts (Ctrl+K, Ctrl+Z, F11/Ctrl+Shift+D Telemetry, Ctrl+W/F5 Guard, Z Zen Mode, Escape)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      // Unsaved modal Ctrl+W / F5 / Ctrl+R guard
      const isReloadKey = e.key === 'F5' || ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'r');
      const isCloseKey = (e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'w';
      if (hasUnsavedModal && (isReloadKey || isCloseKey)) {
        e.preventDefault();
        const confirmed = window.confirm(
          'Kaydedilmemiş fatura veya gelir düzenlemeleriniz var. Sayfadan çıkmak/yenilemek istediğinize emin misiniz?'
        );
        if (confirmed && isReloadKey) {
          window.location.reload();
        }
        return;
      }

      if (!enteredVault) return;

      // Developer Telemetry Drawer (F11 or Ctrl+Shift+D)
      if (e.key === 'F11' || ((e.ctrlKey || e.metaKey) && e.shiftKey && e.key.toLowerCase() === 'd')) {
        e.preventDefault();
        toggleTelemetryDrawer();
        return;
      }

      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setCommandOpen((prev) => !prev);
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') {
        const tag = (e.target as HTMLElement)?.tagName;
        if (tag === 'INPUT' || tag === 'TEXTAREA') return;
        e.preventDefault();
        api.undo().then((res) => {
          showToast(res.message);
          loadAll();
        });
      } else if (e.key === 'Escape' && telemetryOpen) {
        setTelemetryOpen(false);
      } else if (e.key === 'Escape' && zenOpen) {
        setZenOpen(false);
      } else if (!e.ctrlKey && !e.metaKey && !e.altKey && e.key.toLowerCase() === 'z') {
        const tag = (e.target as HTMLElement)?.tagName;
        if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
        e.preventDefault();
        setZenOpen((prev) => !prev);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [enteredVault, zenOpen, telemetryOpen, hasUnsavedModal, loadAll, showToast, toggleTelemetryDrawer]);

  // Global Full-Screen Drag-and-Drop Data Portal
  useEffect(() => {
    if (!enteredVault) return;
    let dragCounter = 0;

    const onDragEnter = (e: DragEvent) => {
      if (!e.dataTransfer?.types?.includes('Files')) return;
      e.preventDefault();
      dragCounter++;
      setDragPortalOpen(true);
    };
    const onDragOver = (e: DragEvent) => {
      if (!e.dataTransfer?.types?.includes('Files')) return;
      e.preventDefault();
    };
    const onDragLeave = (e: DragEvent) => {
      e.preventDefault();
      dragCounter = Math.max(0, dragCounter - 1);
      if (dragCounter === 0) setDragPortalOpen(false);
    };
    const onDrop = async (e: DragEvent) => {
      e.preventDefault();
      dragCounter = 0;
      setDragPortalOpen(false);
      const file = e.dataTransfer?.files?.[0];
      if (!file) return;
      const lower = file.name.toLowerCase();
      try {
        if (lower.endsWith('.csv') || lower.endsWith('.tsv')) {
          const text = await file.text();
          setDroppedCsvText(text);
          setActiveView('invoices');
          showToast(`'${file.name}' banka ekstresi ayrıştırıcıya yüklendi.`);
        } else {
          const raw = await file.text();
          const cleaned = lower.endsWith('.xml') || lower.endsWith('.html')
            ? raw.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
            : raw.replace(/[^\x20-\x7E\u00C0-\u024F\n\r]/g, ' ').replace(/\s+/g, ' ').trim();
          const res = await api.smartPaste(cleaned.slice(0, 6000));
          const first = res.items?.[0];
          if (first) {
            setEditingBill(null);
            setBillDraft({ ...first, description: `${file.name} dosyasından ayrıştırıldı` });
            setBillModalOpen(true);
            showToast(`'${file.name}' faturadan ayrıştırıldı.`);
          } else {
            setEditingBill(null);
            setBillDraft({ title: file.name.replace(/\.[^.]+$/, ''), description: `${file.name} dosyasından içe aktarıldı` });
            setBillModalOpen(true);
            showToast(`'${file.name}' için yeni fatura formu açıldı.`);
          }
        }
      } catch {
        showToast('Dosya okunamadı.');
      }
    };

    window.addEventListener('dragenter', onDragEnter);
    window.addEventListener('dragover', onDragOver);
    window.addEventListener('dragleave', onDragLeave);
    window.addEventListener('drop', onDrop);
    return () => {
      window.removeEventListener('dragenter', onDragEnter);
      window.removeEventListener('dragover', onDragOver);
      window.removeEventListener('dragleave', onDragLeave);
      window.removeEventListener('drop', onDrop);
    };
  }, [enteredVault, showToast]);

  // Welcome & Vault Gate
  const isLocked = Boolean(health && health.pinEnabled && (!health.unlocked || forceRelock));
  if (!enteredVault || isLocked) {
    return (
      <WelcomeVaultScreen
        pinEnabled={Boolean(health?.pinEnabled)}
        unlocked={Boolean(health?.unlocked) && !forceRelock}
        periodLabel={dashboardData?.periodLabel}
        pendingCount={dashboardData?.kpis.pendingCount}
        onVerifyPin={async (pin) => {
          const res = await api.verifyPin(pin);
          if (res.verified) {
            setForceRelock(false);
            await loadAll();
            return true;
          }
          return false;
        }}
        onUnlockSuccess={() => {
          setForceRelock(false);
          setEnteredVault(true);
          setUnlockNonce((n) => n + 1);
        }}
      />
    );
  }

  const healthScore = analyticsData?.health?.score ?? 80;
  const healthyAura = healthScore >= 70;

  return (
    <div
      className={`min-h-screen flex relative overflow-hidden transition-colors duration-200 ${
        isDark ? 'bg-[#050811] text-slate-50' : 'bg-[#F8FAFC] text-slate-900'
      }`}
    >
      {/* Dynamic Financial Aura shifting smoothly with Health Score */}
      <div
        className={`pointer-events-none fixed -top-32 left-48 w-[560px] h-[560px] rounded-full blur-[110px] transition-colors duration-1000 ${
          healthyAura
            ? isDark
              ? 'bg-emerald-500/[0.08]'
              : 'bg-teal-400/[0.09]'
            : isDark
            ? 'bg-amber-500/[0.09]'
            : 'bg-amber-400/[0.11]'
        }`}
      />
      <div
        className={`pointer-events-none fixed -bottom-40 right-10 w-[560px] h-[560px] rounded-full blur-[110px] transition-colors duration-1000 ${
          healthyAura
            ? isDark
              ? 'bg-cyan-500/[0.08]'
              : 'bg-sky-400/[0.09]'
            : isDark
            ? 'bg-rose-500/[0.08]'
            : 'bg-rose-400/[0.10]'
        }`}
      />

      <Sidebar
        activeView={activeView}
        onNavigate={setActiveView}
        alertCount={dashboardData?.alerts.length || 0}
      />

      <div className="flex-1 flex flex-col min-w-0 relative z-10">
        <TopBar
          activeView={activeView}
          period={period || dashboardData?.period || 'ALL'}
          periods={dashboardData?.periods || []}
          onPeriodChange={setPeriod}
          diffMode={diffMode}
          onToggleDiff={() => setDiffMode((d) => !d)}
          fx={dashboardData?.fx}
          onRefreshFx={async () => {
            await api.refreshFx();
            showToast('Canlı döviz kurları güncellendi.');
            loadAll();
          }}
          onOpenIncome={() => setIncomeModalOpen(true)}
          onOpenNewBill={() => {
            setEditingBill(null);
            setBillDraft(null);
            setBillModalOpen(true);
          }}
          onOpenCommandPalette={() => setCommandOpen(true)}
          demoMode={Boolean(health?.demoMode)}
          onToggleDemo={async () => {
            const next = await api.toggleDemo();
            showToast(next.demoMode ? '12 Aylık Sunum / Demo Modu etkin.' : 'Gerçek CSV verilerine dönüldü.');
            loadAll();
          }}
          onOpenVault={() => {
            if (health?.pinEnabled) setForceRelock(true);
            setEnteredVault(false);
          }}
          onOpenZen={() => setZenOpen(true)}
          telemetryOpen={telemetryOpen}
          onToggleTelemetry={toggleTelemetryDrawer}
        />

        <main className="flex-1 overflow-y-auto p-6">
          <div className="max-w-[1440px] mx-auto">
            {activeView === 'dashboard' && (
              <DashboardView
                data={dashboardData}
                hideRent={hideRent}
                onToggleHideRent={() => setHideRent((h) => !h)}
                diffMode={diffMode}
                onNavigate={setActiveView}
                unlockNonce={unlockNonce}
              />
            )}
            {activeView === 'invoices' && (
              <InvoicesView
                data={invoicesData}
                period={period || 'ALL'}
                onRefresh={loadAll}
                onEditBill={(bill) => {
                  setEditingBill(bill);
                  setBillDraft(null);
                  setBillModalOpen(true);
                }}
                onToast={showToast}
                droppedCsvText={droppedCsvText}
                onConsumeDroppedCsv={() => setDroppedCsvText(null)}
              />
            )}
            {activeView === 'analytics' && (
              <AnalyticsView
                data={analyticsData}
                donutSlices={dashboardData?.donut || []}
                monthlyIncome={dashboardData?.cashflow?.income || 0}
                onResimulate={() => setMcSeed((s) => s + 7919)}
                onToast={showToast}
              />
            )}
            {activeView === 'budgets' && (
              <BudgetsView
                data={budgetsData}
                onRefresh={loadAll}
                onNavigate={setActiveView}
                onToast={showToast}
              />
            )}
            {activeView === 'rules' && (
              <RulesView
                rules={rulesData.rules}
                goals={rulesData.goals}
                onRefresh={loadAll}
                onToast={showToast}
              />
            )}
            {activeView === 'settings' && (
              <SettingsView data={settingsData} onRefresh={loadAll} onToast={showToast} />
            )}
          </div>
        </main>
      </div>

      {/* Onboarding Welcome Overlay */}
      {health && health.unlocked && !health.onboardingDone && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/70 backdrop-blur-md p-4">
          <div
            className={`max-w-lg w-full rounded-3xl border p-6 shadow-2xl space-y-5 ${
              isDark
                ? 'bg-[#111827]/95 border-white/15 text-slate-50'
                : 'bg-white/95 border-slate-200 text-slate-900'
            }`}
          >
            <div className="flex items-center gap-3">
              <div className="w-11 h-11 rounded-2xl bg-gradient-to-br from-blue-600 to-cyan-500 flex items-center justify-center text-white shadow-lg shadow-blue-500/25">
                <Sparkles size={20} />
              </div>
              <div>
                <h2 className="text-lg font-bold tracking-tight">Monetra’ya Hoş Geldiniz</h2>
                <p className={`text-xs ${isDark ? 'text-slate-400' : 'text-slate-500'}`}>
                  Yerel CSV tabanlı akıllı kişisel finans & fatura istihbaratı
                </p>
              </div>
            </div>

            <p className={`text-sm leading-relaxed ${isDark ? 'text-slate-300' : 'text-slate-600'}`}>
              Verileriniz yalnızca cihazınızdaki <code className="px-1.5 py-0.5 rounded bg-sky-500/10 text-sky-500 text-xs font-mono">data/</code> klasöründe UTF-8 CSV olarak saklanır. Nasıl başlamak istersiniz?
            </p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <button
                onClick={async () => {
                  const h = await api.completeOnboarding('demo');
                  setHealth(h);
                  showToast('Örnek verilerle çalışma alanı hazırlandı');
                  loadAll();
                }}
                className={`p-4 rounded-2xl border text-left transition-all hover:scale-[1.01] ${
                  isDark
                    ? 'bg-sky-500/10 border-sky-400/30 hover:bg-sky-500/20'
                    : 'bg-blue-50/80 border-blue-200 hover:bg-blue-100/80'
                }`}
              >
                <Compass size={18} className="text-sky-500 mb-2" />
                <div className="font-semibold text-sm">Örnek Verilerle Keşfet</div>
                <div className={`text-xs mt-1 ${isDark ? 'text-slate-400' : 'text-slate-500'}`}>
                  Kasım 2026 örnek faturalarını, grafikleri ve Monte Carlo simülatörünü inceleyin.
                </div>
              </button>

              <button
                onClick={async () => {
                  const h = await api.completeOnboarding('real');
                  setHealth(h);
                  showToast('Temiz çalışma alanı oluşturuldu');
                  loadAll();
                }}
                className={`p-4 rounded-2xl border text-left transition-all hover:scale-[1.01] ${
                  isDark
                    ? 'bg-emerald-500/10 border-emerald-400/30 hover:bg-emerald-500/20'
                    : 'bg-emerald-50/80 border-emerald-200 hover:bg-emerald-100/80'
                }`}
              >
                <Wallet size={18} className="text-emerald-500 mb-2" />
                <div className="font-semibold text-sm">Kendi Bütçemle Başla</div>
                <div className={`text-xs mt-1 ${isDark ? 'text-slate-400' : 'text-slate-500'}`}>
                  Örnek kayıtları arşivleyip sıfırdan kendi gelir ve faturalarınızı girin.
                </div>
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Modals */}
      <CommandPalette
        open={commandOpen}
        onClose={() => setCommandOpen(false)}
        onNavigate={setActiveView}
        onSavedBill={(msg, rec) => {
          showToast(msg);
          triggerReceipt(rec);
          loadAll();
        }}
        onOpenNewBill={() => {
          setEditingBill(null);
          setBillModalOpen(true);
        }}
        onOpenIncome={() => setIncomeModalOpen(true)}
      />

      <BillModal
        open={billModalOpen}
        onClose={() => {
          setBillModalOpen(false);
          setBillDraft(null);
          setBillDirty(false);
        }}
        bill={editingBill}
        initialDraft={billDraft}
        categories={invoicesData?.categories || []}
        paymentMethods={invoicesData?.paymentMethods || ['Otomatik Talimat', 'Kredi Kartı', 'Banka Havalesi', 'Nakit']}
        accounts={invoicesData?.accounts || []}
        onDirtyChange={setBillDirty}
        onSaved={(msg, rec) => {
          showToast(msg);
          triggerReceipt(rec);
          loadAll();
        }}
      />

      <FileDropPortal active={dragPortalOpen} />

      <ZenAmbientModal
        open={zenOpen}
        onClose={() => setZenOpen(false)}
        safeDaily={dashboardData?.cashflow?.safeDaily || 0}
        goal={analyticsData?.goals?.[0] || settingsData?.goals?.[0] || null}
        bills={invoicesData?.bills || []}
      />

      <TelemetryDrawer
        open={telemetryOpen}
        telemetry={telemetryData || analyticsData?.telemetry}
        onClose={() => setTelemetryOpen(false)}
        onRefresh={() => {
          api.telemetry(period).then(setTelemetryData).catch(() => {});
        }}
      />

      <IncomeModal
        open={incomeModalOpen}
        onClose={() => {
          setIncomeModalOpen(false);
          setIncomeDirty(false);
        }}
        defaultMonth={period || dashboardData?.period || '2026-11'}
        periods={dashboardData?.periods || []}
        accounts={invoicesData?.accounts || []}
        onDirtyChange={setIncomeDirty}
        onSaved={(msg, rec) => {
          showToast(msg);
          triggerReceipt(rec);
          loadAll();
        }}
      />

      <DigitalReceiptToast receipt={receipt} onDone={() => setReceipt(null)} />

      {/* Floating Toast (suppressed while Digital Receipt is sliding up to prevent overlap) */}
      {toast && !receipt && (
        <div
          className={`fixed bottom-5 right-5 z-50 flex items-center gap-2 px-4 py-2.5 rounded-2xl border shadow-2xl text-[13px] font-semibold backdrop-blur-xl ${
            isDark
              ? 'bg-slate-900/95 border-emerald-400/30 text-emerald-300'
              : 'bg-white/95 border-emerald-200 text-emerald-700'
          }`}
        >
          <CheckCircle2 size={16} className="text-emerald-500" />
          <span>{toast}</span>
        </div>
      )}
    </div>
  );
}

export default function App() {
  return (
    <ThemeProvider>
      <Shell />
    </ThemeProvider>
  );
}
