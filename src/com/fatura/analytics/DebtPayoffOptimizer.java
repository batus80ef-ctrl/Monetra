package com.fatura.analytics;

import com.fatura.model.DebtEntry;
import com.fatura.model.Subscription;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.Theme;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Debt Payoff Optimizer comparing Avalanche (Çığ — highest interest/APR first)
 * vs Snowball (Kar Topu — smallest balance first) across credit cards,
 * active installment plans, and personal payables.
 */
public final class DebtPayoffOptimizer {
    private static final DateTimeFormatter YM_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Theme.TR_LOCALE);

    public static class DebtItem {
        public final String id;
        public final String name;
        public final String sourceType;
        public final double initialBalance;
        public final double monthlyInterestRate; // e.g., 0.0485 = 4.85% / month
        public final double minPayment;

        public DebtItem(String id, String name, String sourceType, double initialBalance, double monthlyInterestRate, double minPayment) {
            this.id = id;
            this.name = name;
            this.sourceType = sourceType;
            this.initialBalance = Math.max(0.0, initialBalance);
            this.monthlyInterestRate = Math.max(0.0, monthlyInterestRate);
            this.minPayment = Math.max(100.0, Math.min(this.initialBalance, minPayment));
        }

        public double getEffectiveAnnualPercent() {
            return monthlyInterestRate * 12.0 * 100.0;
        }
    }

    public static class MonthlyStep {
        public final int monthNumber;
        public final YearMonth yearMonth;
        public final String monthLabel;
        public final double totalRemainingDebt;
        public final double monthlyPayment;
        public final double interestPaidThisMonth;
        public final String focusTargetName;
        public final String clearedNames;

        public MonthlyStep(int monthNumber, YearMonth yearMonth, double totalRemainingDebt,
                           double monthlyPayment, double interestPaidThisMonth,
                           String focusTargetName, String clearedNames) {
            this.monthNumber = monthNumber;
            this.yearMonth = yearMonth;
            this.monthLabel = yearMonth.format(YM_FMT);
            this.totalRemainingDebt = totalRemainingDebt;
            this.monthlyPayment = monthlyPayment;
            this.interestPaidThisMonth = interestPaidThisMonth;
            this.focusTargetName = focusTargetName;
            this.clearedNames = clearedNames;
        }
    }

    public static class StrategyResult {
        public final String strategyName;
        public final int monthsToDebtFree;
        public final YearMonth debtFreeMonth;
        public final double totalInterestPaid;
        public final double totalPaid;
        public final List<String> payoffOrder;
        public final List<MonthlyStep> schedule;

        public StrategyResult(String strategyName, int monthsToDebtFree, YearMonth debtFreeMonth,
                              double totalInterestPaid, double totalPaid,
                              List<String> payoffOrder, List<MonthlyStep> schedule) {
            this.strategyName = strategyName;
            this.monthsToDebtFree = monthsToDebtFree;
            this.debtFreeMonth = debtFreeMonth;
            this.totalInterestPaid = totalInterestPaid;
            this.totalPaid = totalPaid;
            this.payoffOrder = payoffOrder;
            this.schedule = schedule;
        }

        public String getDebtFreeLabel() {
            return debtFreeMonth != null ? debtFreeMonth.format(YM_FMT) : "-";
        }
    }

    public static class ComparisonResult {
        public final List<DebtItem> debts;
        public final double totalDebt;
        public final double baseMinimumSum;
        public final double extraBudget;
        public final StrategyResult avalanche;
        public final StrategyResult snowball;
        public final double interestSavedByAvalanche;
        public final int monthsDifference;

        public ComparisonResult(List<DebtItem> debts, double extraBudget,
                                StrategyResult avalanche, StrategyResult snowball) {
            this.debts = debts;
            double td = 0.0, mins = 0.0;
            for (DebtItem d : debts) {
                td += d.initialBalance;
                mins += d.minPayment;
            }
            this.totalDebt = td;
            this.baseMinimumSum = mins;
            this.extraBudget = extraBudget;
            this.avalanche = avalanche;
            this.snowball = snowball;
            this.interestSavedByAvalanche = snowball.totalInterestPaid - avalanche.totalInterestPaid;
            this.monthsDifference = snowball.monthsToDebtFree - avalanche.monthsToDebtFree;
        }
    }

    private DebtPayoffOptimizer() {}

    public static List<DebtItem> collectDebtsFromRepository(CsvRepository repository) {
        List<DebtItem> list = new ArrayList<>();
        if (repository == null) return list;

        // 1. Credit card balances (4.25% CBRT ceiling + tax ~4.85%/mo effective)
        for (WalletAccount acc : repository.getAccounts()) {
            if (acc.isCreditCard() && acc.getCardUsedAmount() > 1.0) {
                double debt = acc.getCardUsedAmount();
                double minPay = Math.max(250.0, debt * 0.20);
                list.add(new DebtItem(acc.getId(), acc.getName(), "Kredi Kartı", debt, 0.0485, minPay));
            }
        }

        // 2. Active installment commitments from subscriptions
        ExchangeRateService fx = repository.getExchangeRateService();
        for (Subscription sub : repository.getSubscriptions()) {
            if (sub.isActive() && sub.getTotalInstallments() > 0 && !sub.isInstallmentFinished()) {
                int remCount = Math.max(1, sub.getTotalInstallments() - sub.getPaidInstallments());
                double monthlyTry = sub.getTryAmount(fx);
                double remainingTotal = remCount * monthlyTry;
                list.add(new DebtItem(sub.getId(), sub.getTitle() + " (" + sub.getInstallmentLabel() + ")",
                        "Taksit Planı", remainingTotal, 0.0149, monthlyTry));
            }
        }

        // 3. Pending personal payables from debt ledger
        for (DebtEntry d : repository.getDebtEntries()) {
            if (!d.isReceivable() && !d.isSettled() && d.getAmount() > 1.0) {
                list.add(new DebtItem(d.getId(), d.getPersonName() + " Borcu", "Borç Defteri",
                        d.getAmount(), 0.025, Math.min(d.getAmount(), Math.max(200.0, d.getAmount() * 0.35))));
            }
        }
        return list;
    }

    public static ComparisonResult compareFromRepository(CsvRepository repository, double extraMonthlyBudget) {
        return compareStrategies(collectDebtsFromRepository(repository), extraMonthlyBudget, YearMonth.from(LocalDate.now()));
    }

    public static ComparisonResult compareStrategies(List<DebtItem> items, double extraMonthlyBudget, YearMonth startMonth) {
        long t0 = System.nanoTime();
        List<DebtItem> activeItems = new ArrayList<>();
        if (items != null) {
            for (DebtItem d : items) {
                if (d != null && d.initialBalance > 0.01) activeItems.add(d);
            }
        }
        double cleanExtra = Math.max(0.0, extraMonthlyBudget);
        YearMonth ymStart = (startMonth != null) ? startMonth : YearMonth.from(LocalDate.now());

        StrategyResult avalanche = simulateStrategy("Çığ (Avalanche)", activeItems, cleanExtra, ymStart, true);
        StrategyResult snowball = simulateStrategy("Kar Topu (Snowball)", activeItems, cleanExtra, ymStart, false);
        double ms = (System.nanoTime() - t0) / 1_000_000.0;
        TelemetryRegistry.recordEngine(TelemetryRegistry.ENG_DEBT, ms, activeItems.size(),
                avalanche.monthsToDebtFree + " ay", "O(N log N + M·N)");
        return new ComparisonResult(activeItems, cleanExtra, avalanche, snowball);
    }

    private static StrategyResult simulateStrategy(String name, List<DebtItem> items, double extraBudget,
                                                   YearMonth startMonth, boolean isAvalanche) {
        if (items.isEmpty()) {
            return new StrategyResult(name, 0, startMonth, 0.0, 0.0,
                    Collections.emptyList(), Collections.emptyList());
        }

        class MutableDebt {
            final DebtItem def;
            double remaining;
            boolean paidOff;
            MutableDebt(DebtItem def) {
                this.def = def;
                this.remaining = def.initialBalance;
            }
        }

        List<MutableDebt> debts = new ArrayList<>();
        double totalBudgetPool = extraBudget;
        for (DebtItem d : items) {
            debts.add(new MutableDebt(d));
            totalBudgetPool += d.minPayment;
        }

        debts.sort((a, b) -> {
            if (isAvalanche) {
                int cmp = Double.compare(b.def.monthlyInterestRate, a.def.monthlyInterestRate);
                return cmp != 0 ? cmp : Double.compare(a.def.initialBalance, b.def.initialBalance);
            } else {
                int cmp = Double.compare(a.def.initialBalance, b.def.initialBalance);
                return cmp != 0 ? cmp : Double.compare(b.def.monthlyInterestRate, a.def.monthlyInterestRate);
            }
        });

        List<MonthlyStep> schedule = new ArrayList<>();
        List<String> payoffOrder = new ArrayList<>();
        double totalInterest = 0.0;
        double totalPaid = 0.0;
        int month = 0;

        while (month < 180) {
            boolean anyRemaining = false;
            for (MutableDebt d : debts) {
                if (!d.paidOff && d.remaining > 0.01) {
                    anyRemaining = true;
                    break;
                }
            }
            if (!anyRemaining) break;

            month++;
            YearMonth curYm = startMonth.plusMonths(month);
            double monthInterest = 0.0;
            for (MutableDebt d : debts) {
                if (!d.paidOff && d.remaining > 0.01) {
                    double interest = d.remaining * d.def.monthlyInterestRate;
                    d.remaining += interest;
                    monthInterest += interest;
                }
            }
            totalInterest += monthInterest;

            double budgetRemaining = totalBudgetPool;
            double monthPaid = 0.0;

            // Pay minimums across active debts
            for (MutableDebt d : debts) {
                if (!d.paidOff && d.remaining > 0.01 && budgetRemaining > 0.0) {
                    double pay = Math.min(budgetRemaining, Math.min(d.remaining, d.def.minPayment));
                    d.remaining -= pay;
                    budgetRemaining -= pay;
                    monthPaid += pay;
                }
            }

            // Apply snowball/avalanche surplus in priority order
            String focusTarget = "";
            for (MutableDebt d : debts) {
                if (!d.paidOff && d.remaining > 0.01) {
                    if (focusTarget.isEmpty()) focusTarget = d.def.name;
                    if (budgetRemaining > 0.0) {
                        double extraPay = Math.min(budgetRemaining, d.remaining);
                        d.remaining -= extraPay;
                        budgetRemaining -= extraPay;
                        monthPaid += extraPay;
                    }
                }
            }

            totalPaid += monthPaid;
            List<String> clearedThisMonth = new ArrayList<>();
            double remTotal = 0.0;
            for (MutableDebt d : debts) {
                if (!d.paidOff && d.remaining <= 0.01) {
                    d.remaining = 0.0;
                    d.paidOff = true;
                    payoffOrder.add(d.def.name + " (" + month + ". ay)");
                    clearedThisMonth.add(d.def.name);
                } else if (!d.paidOff) {
                    remTotal += d.remaining;
                }
            }

            schedule.add(new MonthlyStep(
                    month, curYm, remTotal, monthPaid, monthInterest,
                    focusTarget.isEmpty() ? "Tamamlandı" : focusTarget,
                    clearedThisMonth.isEmpty() ? "-" : String.join(", ", clearedThisMonth)
            ));
        }

        YearMonth debtFree = startMonth.plusMonths(month);
        return new StrategyResult(name, month, debtFree, totalInterest, totalPaid, payoffOrder, schedule);
    }
}
