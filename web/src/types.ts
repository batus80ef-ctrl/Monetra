export type ViewKey = 'dashboard' | 'invoices' | 'analytics' | 'budgets' | 'rules' | 'settings';
export type ThemeMode = 'DARK' | 'LIGHT';

export interface PeriodOption {
  value: string;
  label: string;
}

export interface FxInfo {
  usd: number;
  eur: number;
  gold: number;
  status: string;
  online: boolean;
}

export interface HealthInfo {
  ok: boolean;
  version: string;
  dataDir: string;
  pinEnabled: boolean;
  unlocked: boolean;
  onboardingDone: boolean;
  themeMode: ThemeMode;
  demoMode: boolean;
  canUndo: boolean;
  fx: FxInfo;
}

export interface AlertInsight {
  type: string;
  typeLabel: string;
  severity: 'DANGER' | 'WARNING' | 'INFO' | 'SUCCESS';
  title: string;
  message: string;
  category: string;
}

export interface DonutSlice {
  category: string;
  displayName: string;
  color: string;
  amount: number;
  percent: number;
  limit: number;
  prevAmount?: number;
  diffAmount?: number;
}

export interface TrendBar {
  label: string;
  total: number;
  billCount: number;
  topCategory: string;
  topAmount: number;
  prevTotal?: number;
  diffAmount?: number;
  diffPct?: number;
}

export interface DashboardPayload {
  period: string;
  periodLabel: string;
  periods: PeriodOption[];
  kpis: {
    totalSpent: number;
    totalDiff: number;
    totalDiffPct: number;
    totalSpark: number[];
    highestCategory: string;
    highestDisplayName: string;
    highestColor: string;
    highestAmount: number;
    highestDiff: number;
    highestSpark: number[];
    budgetUsagePct: number;
    budgetDiffPct: number;
    totalBudget: number;
    pendingCount: number;
    pendingDiffCount: number;
    pendingTotal: number;
    pendingSpark: number[];
  };
  cashflow: {
    income: number;
    netCash: number;
    savingsRate: number;
    safeDaily: number;
    runwayMonths: number;
    runwayDays: number;
    totalAssets: number;
    cardUsed: number;
    cardLimit: number;
    cardUsagePct: number;
    shortfall: number;
    needsPct: number;
    wantsPct: number;
    savingsRulePct: number;
  };
  donut: DonutSlice[];
  donutTotal: number;
  trend: TrendBar[];
  alerts: AlertInsight[];
  fx: FxInfo;
  canUndo: boolean;
  demoMode: boolean;
}

export interface BillItem {
  id: string;
  category: string;
  categoryDisplay: string;
  categoryColor: string;
  title: string;
  amount: number;
  dueDate: string;
  businessDueDate: string;
  status: string;
  effectiveStatus: string;
  isOverdue: boolean;
  isPaid: boolean;
  description: string;
  paymentMethod: string;
  isAutomaticPayment: boolean;
  consumptionAmount: number;
  consumptionUnit: string;
  currency: string;
  originalAmount: number;
  accountId: string;
  receiptPath: string;
  hasReceipt: boolean;
  splitCount: number;
  totalBeforeSplit: number;
  shareSummary: string;
}

export interface CategoryMeta {
  name: string;
  displayName: string;
  color: string;
  fixedCost: boolean;
  unit: string;
}

export interface AccountItem {
  id: string;
  name: string;
  type: string;
  isCreditCard: boolean;
  balance: number;
  limit: number;
  usedAmount: number;
  statementDay: number;
  paymentDueDay: number;
  daysUntilCutoff?: number;
  nextInstallmentLoad?: number;
}

export interface SubscriptionItem {
  id: string;
  category: string;
  categoryDisplay: string;
  categoryColor: string;
  title: string;
  amount: number;
  tryAmount: number;
  currency: string;
  dayOfMonth: number;
  paymentMethod: string;
  active: boolean;
  installmentLabel: string;
}

export interface InvoicesPayload {
  bills: BillItem[];
  filteredTotal: number;
  overdueCount: number;
  periods: PeriodOption[];
  categories: CategoryMeta[];
  paymentMethods: string[];
  accounts: AccountItem[];
  subscriptions: SubscriptionItem[];
  calendarDayTotals: Record<string, number>;
  canUndo: boolean;
}

export interface TelemetryEngineMetric {
  name: string;
  latencyMs: number;
  inputSizeN: number;
  detailSpec: string;
  bigO: string;
}

export interface TelemetryZScoreRow {
  category: string;
  displayName: string;
  latestAmount: number;
  sampleCount: number;
  zScore: number;
  thresholdSigma: number;
  flagged: boolean;
}

export interface TelemetryPayload {
  period: string;
  lastTrigger: string;
  engines: TelemetryEngineMetric[];
  knapsackMatrix: {
    n: number;
    w: number;
    cells: number;
    elapsedMs: number;
    targetCut: number;
    achieved: number;
  };
  monteCarlo: {
    iterations: number;
    startNetWorth: number;
    p10End: number;
    p50End: number;
    p90End: number;
    goalName: string;
    goalHitProbabilityPct: number;
  };
  zScores: TelemetryZScoreRow[];
  storage: {
    lockMode: string;
    atomicMode: string;
    pinEnabled: boolean;
    unlocked: boolean;
    vaultFileExists: boolean;
    vaultFileBytes: number;
    backupCount: number;
    auditBadge: string;
    checkedRecords: number;
    heartbeatActive: boolean;
    port: number;
    uptimeSec: number;
  };
}

export interface AnalyticsPayload {
  period: string;
  periodLabel: string;
  periods: PeriodOption[];
  health: {
    score: number;
    label: string;
    color: string;
    bullets: string[];
  };
  projection: {
    actualSpent: number;
    estimatedRemaining: number;
    projectedTotal: number;
    totalBudget: number;
    actualCategoryCount: number;
  };
  sankey: {
    sourceLabel: string;
    sourceTotal: number;
    nodes: {
      id: string;
      label: string;
      amount: number;
      pct: number;
      color: string;
      subtitle: string;
    }[];
  };
  monteCarlo: {
    iterations: number;
    startingNetWorth: number;
    baseIncome: number;
    baseExpense: number;
    goalName: string;
    goalHitProbabilityPct: number;
    series: {
      month: number;
      label: string;
      p10: number;
      p50: number;
      p90: number;
    }[];
  };
  bottleneck: {
    daysInMonth: number;
    openingCash: number;
    paydayInflow: number;
    minProjectedCash: number;
    minCashDay: number;
    peakOutflowDay: number;
    peakOutflowAmount: number;
    hasBottleneck: boolean;
    safeBufferThreshold: number;
    summaryAdvice: string;
    series: {
      day: number;
      cash: number;
      outflow: number;
      isDip: boolean;
    }[];
  };
  knapsack: {
    requestedTargetCut: number;
    achievedMonthlySavings: number;
    annualSavings: number;
    totalLifestyleImpact: number;
    candidateCountN: number;
    capacityStatesW: number;
    elapsedMs: number;
    targetFullyMet: boolean;
    selectedItems: {
      id: string;
      title: string;
      category: string;
      categoryDisplay: string;
      categoryColor: string;
      sourceType: string;
      maxCutAmount: number;
      lifestyleImpact: number;
      actionTip: string;
    }[];
  };
  insights: AlertInsight[];
  simulatorCategories: {
    category: string;
    displayName: string;
    color: string;
    spent: number;
  }[];
  totalSpending: number;
  annualSubscriptionCost: number;
  goals: GoalItem[];
  telemetry?: TelemetryPayload;
}

export interface GoalItem {
  id: string;
  name: string;
  targetAmount: number;
  savedAmount: number;
  remainingAmount: number;
  completionPercent: number;
  targetDate: string;
}

export interface BudgetStatusItem {
  category: string;
  displayName: string;
  color: string;
  spent: number;
  limit: number;
  percentage: number;
  level: 'NORMAL' | 'WARNING' | 'DANGER';
  isFixed: boolean;
}

export interface BudgetsPayload {
  period: string;
  periodLabel: string;
  periods: PeriodOption[];
  totalSpent: number;
  totalBudget: number;
  totalIncome: number;
  unallocatedCash: number;
  usagePct: number;
  items: BudgetStatusItem[];
}

export interface RuleItem {
  id: string;
  name: string;
  triggerType: string;
  thresholdValue: number;
  actionType: string;
  targetId: string;
  actionParam: number;
  enabled: boolean;
  fireCount: number;
  lastFired: string;
  triggerDisplay: string;
  actionDisplay: string;
}

export interface DebtItem {
  id: string;
  personName: string;
  type: string;
  isReceivable: boolean;
  description: string;
  amount: number;
  dueDate: string;
  status: string;
  settled: boolean;
}

export interface AuditIssue {
  file: string;
  severity: string;
  recordId: string;
  message: string;
}

export interface AuditReport {
  healthy: boolean;
  errorCount: number;
  warningCount: number;
  checkedRecords: number;
  checkedAt: string;
  badgeText: string;
  issues: AuditIssue[];
}

export interface BackupPreview {
  fileName: string;
  sizeBytes: number;
  billCount: number;
  totalAmount: number;
  sampleRows: {
    id: string;
    title: string;
    category: string;
    amount: number;
    dueDate: string;
    status: string;
  }[];
}

export interface SettingsPayload {
  accounts: AccountItem[];
  backups: { name: string; sizeBytes: number }[];
  debts: DebtItem[];
  goals: GoalItem[];
  subscriptions: SubscriptionItem[];
  pinEnabled: boolean;
  themeMode: ThemeMode;
  fx: FxInfo;
  canUndo: boolean;
  vaultFileExists?: boolean;
  vaultFileBytes?: number;
  integrity?: AuditReport;
}
