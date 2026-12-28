import {
  AnalyticsPayload,
  BudgetsPayload,
  DashboardPayload,
  FxInfo,
  HealthInfo,
  InvoicesPayload,
  RuleItem,
  GoalItem,
  SettingsPayload,
  BackupPreview,
  AuditReport,
  TelemetryPayload,
} from './types';

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    headers: { 'Content-Type': 'application/json', ...(init?.headers || {}) },
    ...init,
  });
  const text = await res.text();
  const data = text ? JSON.parse(text) : {};
  if (!res.ok) {
    throw new Error(data?.error || `HTTP ${res.status}`);
  }
  return data as T;
}

export const api = {
  ping: () => request<{ pong: boolean; ts: number; port: number }>('/api/ping'),
  telemetry: (period?: string) =>
    request<TelemetryPayload>(
      period ? `/api/telemetry?period=${encodeURIComponent(period)}` : '/api/telemetry'
    ),
  health: () => request<HealthInfo>('/api/health'),
  verifyPin: (pin: string) =>
    request<{ verified: boolean; unlocked: boolean }>('/api/auth/verify', {
      method: 'POST',
      body: JSON.stringify({ pin }),
    }),
  setPin: (pin: string) =>
    request<{ pinEnabled: boolean; unlocked: boolean }>('/api/auth/pin', {
      method: 'POST',
      body: JSON.stringify({ pin }),
    }),
  completeOnboarding: (mode: 'real' | 'demo') =>
    request<HealthInfo>('/api/auth/onboarding', {
      method: 'POST',
      body: JSON.stringify({ mode }),
    }),
  toggleDemo: () => request<HealthInfo>('/api/demo/toggle', { method: 'POST' }),
  refreshFx: () => request<FxInfo>('/api/fx/refresh', { method: 'POST' }),

  dashboard: (period: string, hideRent: boolean, diff: boolean) =>
    request<DashboardPayload>(
      `/api/dashboard?period=${encodeURIComponent(period)}&hideRent=${hideRent}&diff=${diff}`
    ),

  invoices: (params: { period?: string; category?: string; status?: string; q?: string }) => {
    const qs = new URLSearchParams();
    if (params.period) qs.set('period', params.period);
    if (params.category) qs.set('category', params.category);
    if (params.status) qs.set('status', params.status);
    if (params.q) qs.set('q', params.q);
    return request<InvoicesPayload>(`/api/invoices?${qs.toString()}`);
  },
  createBill: (payload: Record<string, unknown>) =>
    request('/api/invoices', { method: 'POST', body: JSON.stringify(payload) }),
  updateBill: (id: string, payload: Record<string, unknown>) =>
    request(`/api/invoices/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(payload),
    }),
  deleteBill: (id: string) =>
    request(`/api/invoices/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  undo: () =>
    request<{ undone: boolean; message: string; canUndo: boolean }>('/api/invoices/undo', {
      method: 'POST',
    }),
  copyFixedBills: (month: string) =>
    request<{ copied: number; month: string }>('/api/invoices/copy-fixed', {
      method: 'POST',
      body: JSON.stringify({ month }),
    }),
  parseNlp: (text: string, save = false, overrides?: Record<string, unknown>) =>
    request<any>('/api/invoices/nlp', {
      method: 'POST',
      body: JSON.stringify({ text, save, ...(overrides || {}) }),
    }),
  smartPaste: (text: string) =>
    request<{ items: any[] }>('/api/invoices/smart-paste', {
      method: 'POST',
      body: JSON.stringify({ text }),
    }),
  importCsv: (csvText: string, preview: boolean) =>
    request<any>('/api/invoices/import-csv', {
      method: 'POST',
      body: JSON.stringify({ csvText, preview }),
    }),

  analytics: (period: string, seed = 202611, cutTarget = 1500) =>
    request<AnalyticsPayload>(
      `/api/analytics?period=${encodeURIComponent(period)}&seed=${seed}&cutTarget=${cutTarget}`
    ),
  solveKnapsack: (period: string, targetCut: number) =>
    request<AnalyticsPayload['knapsack']>('/api/analytics/knapsack', {
      method: 'POST',
      body: JSON.stringify({ period, targetCut }),
    }),

  budgets: (period: string) =>
    request<BudgetsPayload>(`/api/budgets?period=${encodeURIComponent(period)}`),
  updateBudget: (category: string, limit: number) =>
    request(`/api/budgets/${encodeURIComponent(category)}`, {
      method: 'PUT',
      body: JSON.stringify({ limit }),
    }),

  addIncome: (payload: Record<string, unknown>) =>
    request<any>('/api/incomes', { method: 'POST', body: JSON.stringify(payload) }),

  rules: () => request<{ rules: RuleItem[]; goals: GoalItem[] }>('/api/rules'),
  createRule: (payload: Record<string, unknown>) =>
    request<RuleItem>('/api/rules', { method: 'POST', body: JSON.stringify(payload) }),
  toggleRule: (id: string) =>
    request<RuleItem>(`/api/rules/${encodeURIComponent(id)}/toggle`, { method: 'PUT' }),
  deleteRule: (id: string) =>
    request(`/api/rules/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  evaluateRules: () =>
    request<{ evaluated: number; triggered: number; maxSpikePct: number; overdueCount: number }>(
      '/api/rules/evaluate',
      { method: 'POST' }
    ),

  settings: () => request<SettingsPayload>('/api/settings'),
  setThemeMode: (themeMode: 'DARK' | 'LIGHT') =>
    request('/api/settings/theme', {
      method: 'PUT',
      body: JSON.stringify({ themeMode }),
    }),
  addAccount: (payload: Record<string, unknown>) =>
    request('/api/settings/accounts', { method: 'POST', body: JSON.stringify(payload) }),
  deleteAccount: (id: string) =>
    request(`/api/settings/accounts/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  payCard: (id: string, sourceAccountId: string, amount: number) =>
    request<{ paid: number }>(`/api/settings/accounts/${encodeURIComponent(id)}/pay-card`, {
      method: 'POST',
      body: JSON.stringify({ sourceAccountId, amount }),
    }),
  accountLedger: (id: string) =>
    request<{ transactions: any[] }>(`/api/settings/accounts/${encodeURIComponent(id)}/ledger`),
  transfer: (fromAccountId: string, toTarget: string, amount: number, note: string) =>
    request<{ ok: boolean }>('/api/settings/transfer', {
      method: 'POST',
      body: JSON.stringify({ fromAccountId, toTarget, amount, note }),
    }),
  restoreBackup: (fileName: string) =>
    request<{ restored: boolean }>('/api/settings/backups/restore', {
      method: 'POST',
      body: JSON.stringify({ fileName }),
    }),
  previewBackup: (fileName: string) =>
    request<BackupPreview>(`/api/settings/backups/preview?fileName=${encodeURIComponent(fileName)}`),
  runAudit: () =>
    request<AuditReport>('/api/settings/audit', { method: 'POST' }),
  resetWorkspace: () =>
    request<{ reset: boolean }>('/api/settings/reset-workspace', { method: 'POST' }),
  loadSamples: () =>
    request<{ loaded: boolean }>('/api/settings/load-samples', { method: 'POST' }),
  addGoal: (payload: Record<string, unknown>) =>
    request('/api/settings/goals', { method: 'POST', body: JSON.stringify(payload) }),
  deleteGoal: (id: string) =>
    request(`/api/settings/goals/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  addSubscription: (payload: Record<string, unknown>) =>
    request('/api/settings/subscriptions', { method: 'POST', body: JSON.stringify(payload) }),
  deleteSubscription: (id: string) =>
    request(`/api/settings/subscriptions/${encodeURIComponent(id)}`, { method: 'DELETE' }),
  addDebt: (payload: Record<string, unknown>) =>
    request('/api/settings/debts', { method: 'POST', body: JSON.stringify(payload) }),
  settleDebt: (id: string, accountId: string) =>
    request(`/api/settings/debts/${encodeURIComponent(id)}/settle`, {
      method: 'POST',
      body: JSON.stringify({ accountId }),
    }),
  deleteDebt: (id: string) =>
    request(`/api/settings/debts/${encodeURIComponent(id)}`, { method: 'DELETE' }),
};
