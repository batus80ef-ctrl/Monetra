package com.fatura.analytics;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;

import java.awt.Color;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

public class SmartAnalyzer {
    private final CsvRepository repository;
    public static final DateTimeFormatter MONTH_LABEL_FORMATTER = DateTimeFormatter.ofPattern("MMM yyyy", Theme.TR_LOCALE);
    public static final DateTimeFormatter MONTH_FULL_FORMATTER = DateTimeFormatter.ofPattern("MMMM yyyy", Theme.TR_LOCALE);

    public static class ProjectionResult {
        public final double actualSpent;
        public final double estimatedRemaining;
        public final double projectedTotal;
        public final double totalBudget;
        public final Map<Category, Double> estimatedByCategory;
        public final List<Category> actualCategories;

        public ProjectionResult(double actualSpent, double estimatedRemaining, double totalBudget,
                                Map<Category, Double> estimatedByCategory, List<Category> actualCategories) {
            this.actualSpent = actualSpent;
            this.estimatedRemaining = estimatedRemaining;
            this.projectedTotal = actualSpent + estimatedRemaining;
            this.totalBudget = totalBudget;
            this.estimatedByCategory = estimatedByCategory;
            this.actualCategories = actualCategories;
        }
    }

    public static class HealthSummary {
        public final int score;
        public final String label;
        public final Color color;
        public final List<String> bullets;

        public HealthSummary(int score, String label, Color color, List<String> bullets) {
            this.score = score;
            this.label = label;
            this.color = color;
            this.bullets = bullets;
        }
    }

    public SmartAnalyzer(CsvRepository repository) {
        this.repository = repository;
    }

    public List<Bill> getAllBills() {
        return repository.getBills();
    }

    public List<YearMonth> getAvailableYearMonths() {
        Set<YearMonth> months = new HashSet<>();
        for (Bill b : repository.getBills()) {
            if (b.getDueDate() != null) {
                months.add(YearMonth.from(b.getDueDate()));
            }
        }
        if (months.isEmpty()) {
            months.add(YearMonth.now());
        }
        List<YearMonth> sorted = new ArrayList<>(months);
        sorted.sort(Comparator.reverseOrder());
        return sorted;
    }

    public YearMonth getCurrentYearMonth() {
        List<YearMonth> available = getAvailableYearMonths();
        return available.isEmpty() ? YearMonth.now() : available.get(0);
    }

    public List<Bill> getBillsForPeriod(YearMonth yearMonth) {
        if (yearMonth == null) {
            return repository.getBills();
        }
        return repository.getBills().stream()
                .filter(b -> b.getDueDate() != null && YearMonth.from(b.getDueDate()).equals(yearMonth))
                .collect(Collectors.toList());
    }

    // --- CENTRAL PERIOD METRICS ---

    public double getSpendingForPeriod(YearMonth period) {
        return getBillsForPeriod(period).stream()
                .mapToDouble(Bill::getAmount)
                .sum();
    }

    public double getTotalMonthlyBudget() {
        return repository.getBudgetLimits().values().stream()
                .mapToDouble(b -> b.getMonthlyLimit())
                .sum();
    }

    public double getBudgetLimit(Category category) {
        return repository.getBudgetLimit(category);
    }

    public double getBudgetUsagePercentage(YearMonth period) {
        double totalBudget = getTotalMonthlyBudget();
        if (totalBudget <= 0) return 0.0;
        return (getSpendingForPeriod(period) / totalBudget) * 100.0;
    }

    public Map.Entry<Category, Double> getHighestExpenseCategoryForPeriod(YearMonth period) {
        Map<Category, Double> categoryMap = getCategorySpendingForPeriod(period);
        if (categoryMap.isEmpty()) {
            return new AbstractMap.SimpleEntry<>(Category.DIGER, 0.0);
        }
        return categoryMap.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(new AbstractMap.SimpleEntry<>(Category.DIGER, 0.0));
    }

    public int getPendingBillsCountForPeriod(YearMonth period) {
        return (int) getBillsForPeriod(period).stream()
                .filter(b -> !b.isPaid())
                .count();
    }

    public double getPendingBillsTotalForPeriod(YearMonth period) {
        return getBillsForPeriod(period).stream()
                .filter(b -> !b.isPaid())
                .mapToDouble(Bill::getAmount)
                .sum();
    }

    public int getOverdueBillsCount() {
        return (int) repository.getBills().stream()
                .filter(Bill::isOverdue)
                .count();
    }

    public double getOverdueBillsTotal() {
        return repository.getBills().stream()
                .filter(Bill::isOverdue)
                .mapToDouble(Bill::getAmount)
                .sum();
    }

    public Map<Category, Double> getCategorySpendingForPeriod(YearMonth period) {
        List<Bill> bills = getBillsForPeriod(period);
        Map<Category, Double> map = new EnumMap<>(Category.class);

        for (Category cat : Category.values()) {
            map.put(cat, 0.0);
        }

        for (Bill b : bills) {
            map.put(b.getCategory(), map.get(b.getCategory()) + b.getAmount());
        }
        return map;
    }

    public static class MonthlyBarStats {
        public final String label;
        public final double total;
        public final int billCount;
        public final String topCategoryName;
        public final double topCategoryAmount;

        public MonthlyBarStats(String label, double total, int billCount, String topCategoryName, double topCategoryAmount) {
            this.label = label;
            this.total = total;
            this.billCount = billCount;
            this.topCategoryName = topCategoryName;
            this.topCategoryAmount = topCategoryAmount;
        }
    }

    public List<MonthlyBarStats> getMonthlyBarStats(int count, boolean excludeRent) {
        YearMonth current = getCurrentYearMonth();
        List<MonthlyBarStats> result = new ArrayList<>();

        for (int i = count - 1; i >= 0; i--) {
            YearMonth ym = current.minusMonths(i);
            String label = ym.format(MONTH_LABEL_FORMATTER);
            List<Bill> filtered = getBillsForPeriod(ym).stream()
                    .filter(b -> !excludeRent || b.getCategory() != Category.KIRA)
                    .collect(Collectors.toList());

            double total = filtered.stream().mapToDouble(Bill::getAmount).sum();
            int billCount = filtered.size();

            Map<Category, Double> byCat = new EnumMap<>(Category.class);
            for (Bill b : filtered) {
                byCat.merge(b.getCategory(), b.getAmount(), Double::sum);
            }
            Map.Entry<Category, Double> top = byCat.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .orElse(null);

            String topName = (top != null) ? top.getKey().getDisplayName() : "-";
            double topAmt = (top != null) ? top.getValue() : 0.0;
            result.add(new MonthlyBarStats(label, total, billCount, topName, topAmt));
        }

        return result;
    }

    public Map<String, Double> getMonthlySpendingTrend(int count) {
        return getMonthlySpendingTrend(count, false);
    }

    public Map<String, Double> getMonthlySpendingTrend(int count, boolean excludeRent) {
        YearMonth current = getCurrentYearMonth();
        Map<String, Double> result = new LinkedHashMap<>();

        for (int i = count - 1; i >= 0; i--) {
            YearMonth ym = current.minusMonths(i);
            String label = ym.format(MONTH_LABEL_FORMATTER);
            double total = getBillsForPeriod(ym).stream()
                    .filter(b -> !excludeRent || b.getCategory() != Category.KIRA)
                    .mapToDouble(Bill::getAmount)
                    .sum();
            result.put(label, total);
        }

        return result;
    }

    // --- INCOME & NET CASH FLOW METRICS ---

    public double getIncomeForPeriod(YearMonth period) {
        return repository.getIncomesForPeriod(period).stream()
                .mapToDouble(com.fatura.model.Income::getAmount)
                .sum();
    }

    public double getNetCashFlowForPeriod(YearMonth period) {
        return getIncomeForPeriod(period) - getSpendingForPeriod(period);
    }

    public double getSavingsRateForPeriod(YearMonth period) {
        double income = getIncomeForPeriod(period);
        if (income <= 0) return 0.0;
        return ((income - getSpendingForPeriod(period)) / income) * 100.0;
    }

    // --- MULTI-ACCOUNT WALLET & CREDIT CARD METRICS ---

    public double getTotalBankAndCashBalance() {
        double sum = 0.0;
        for (com.fatura.model.WalletAccount acc : repository.getAccounts()) {
            if (!acc.isCreditCard()) {
                sum += acc.getBalance();
            }
        }
        return sum;
    }

    public double getTotalCreditCardUsed() {
        double used = 0.0;
        for (com.fatura.model.WalletAccount acc : repository.getAccounts()) {
            if (acc.isCreditCard()) {
                used += acc.getCardUsedAmount();
            }
        }
        return used;
    }

    public double getTotalCreditCardLimit() {
        double lim = 0.0;
        for (com.fatura.model.WalletAccount acc : repository.getAccounts()) {
            if (acc.isCreditCard()) {
                lim += acc.getLimit();
            }
        }
        return lim;
    }

    public double getCreditCardUsagePercent() {
        double lim = getTotalCreditCardLimit();
        if (lim <= 0) return 0.0;
        return (getTotalCreditCardUsed() / lim) * 100.0;
    }

    // --- CASH-FLOW RUNWAY, SAFE-TO-SPEND, SUBSCRIPTION LEAK & PERSONAL INFLATION ---

    /**
     * Returns cash shortfall (₺) if liquid bank+cash balances are insufficient for upcoming/overdue unpaid bills.
     */
    public double getCashShortfallForPeriod(YearMonth period) {
        double liquidCash = getTotalBankAndCashBalance();
        double unpaid = getPendingBillsTotalForPeriod(period);
        return Math.max(0.0, unpaid - liquidCash);
    }

    /**
     * Safe-to-Spend daily budget = (Monthly Income - Selected Month Expense - Planned Savings 10%) / Remaining Days.
     */
    public double getSafeToSpendDaily(YearMonth period) {
        YearMonth target = (period != null) ? period : getCurrentYearMonth();
        double income = getIncomeForPeriod(target);
        if (income <= 0) return 0.0;
        double spent = getSpendingForPeriod(target);
        double plannedSavings = income * 0.10;
        double remainingDiscretionary = income - spent - plannedSavings;
        if (remainingDiscretionary <= 0) return 0.0;

        java.time.LocalDate today = java.time.LocalDate.now();
        int remainingDays = target.equals(YearMonth.from(today))
                ? Math.max(1, target.lengthOfMonth() - today.getDayOfMonth() + 1)
                : target.lengthOfMonth();
        double baseDaily = remainingDiscretionary / remainingDays;

        // Apply active 'If-This-Then-That' daily limit tightening automation rules
        double maxSpike = getMaxUtilitySpikePercentForPeriod(target);
        for (com.fatura.model.AutomationRule r : repository.getAutomationRules()) {
            if (r.isEnabled()
                    && com.fatura.model.AutomationRule.TRIG_BILL_SPIKE.equals(r.getTriggerType())
                    && com.fatura.model.AutomationRule.ACT_TIGHTEN_DAILY_PCT.equals(r.getActionType())
                    && maxSpike > r.getThresholdValue()) {
                double tightenFactor = 1.0 - Math.max(0.0, Math.min(50.0, r.getActionParam())) / 100.0;
                baseDaily *= tightenFactor;
            }
        }
        return Math.max(0.0, baseDaily);
    }

    public double getMaxUtilitySpikePercentForPeriod(YearMonth period) {
        YearMonth target = (period != null) ? period : getCurrentYearMonth();
        List<Bill> all = repository.getBills();
        double maxSpike = 0.0;
        for (Category cat : Category.values()) {
            if (cat == Category.KIRA) continue;
            List<Bill> catBills = all.stream()
                    .filter(b -> b.getCategory() == cat && b.getDueDate() != null)
                    .sorted(Comparator.comparing(Bill::getDueDate))
                    .collect(Collectors.toList());
            if (catBills.size() < 2) continue;
            double curAmt = 0.0;
            List<Bill> prior = new ArrayList<>();
            for (Bill b : catBills) {
                YearMonth ym = YearMonth.from(b.getDueDate());
                if (ym.equals(target)) curAmt += b.getAmount();
                else if (ym.isBefore(target)) prior.add(b);
            }
            if (curAmt > 0 && !prior.isEmpty()) {
                int fromIdx = Math.max(0, prior.size() - 3);
                double avg3 = prior.subList(fromIdx, prior.size()).stream().mapToDouble(Bill::getAmount).average().orElse(0.0);
                if (avg3 > 0) {
                    maxSpike = Math.max(maxSpike, ((curAmt - avg3) / avg3) * 100.0);
                }
            }
        }
        return maxSpike;
    }

    /**
     * Financial Runway / Emergency Reserve Coverage (Months) = Liquid Bank+Cash Balances / Monthly Expenses.
     */
    public double getFinancialRunwayMonths() {
        return getFinancialRunwayMonths(null);
    }

    public double getFinancialRunwayMonths(YearMonth period) {
        double liquid = getTotalBankAndCashBalance();
        if (liquid <= 0) return 0.0;
        YearMonth curr = (period != null) ? period : getCurrentYearMonth();
        double monthCost = getSpendingForPeriod(curr);
        if (monthCost <= 0) {
            ProjectionResult proj = calculateMonthEndProjection(curr);
            monthCost = proj.projectedTotal;
        }
        if (monthCost <= 0) return 0.0;
        return liquid / monthCost;
    }

    public int getFinancialRunwayDays() {
        return getFinancialRunwayDays(null);
    }

    public int getFinancialRunwayDays(YearMonth period) {
        return (int) Math.round(getFinancialRunwayMonths(period) * 30.0);
    }

    public static class BudgetRuleBreakdown {
        public final double needsPct;   // 50% target (Kira, Elektrik, Su, Doğalgaz)
        public final double wantsPct;   // 30% target (İnternet, Telefon, Diğer)
        public final double savingsPct; // 20% target (Gelir - Gider)

        public BudgetRuleBreakdown(double needsPct, double wantsPct, double savingsPct) {
            this.needsPct = needsPct;
            this.wantsPct = wantsPct;
            this.savingsPct = savingsPct;
        }
    }

    public BudgetRuleBreakdown getBudgetRuleBreakdown(YearMonth period) {
        double income = getIncomeForPeriod(period);
        Map<Category, Double> cats = getCategorySpendingForPeriod(period);
        double needs = cats.getOrDefault(Category.KIRA, 0.0)
                + cats.getOrDefault(Category.ELEKTRIK, 0.0)
                + cats.getOrDefault(Category.SU, 0.0)
                + cats.getOrDefault(Category.DOGALGAZ, 0.0);
        double wants = cats.getOrDefault(Category.INTERNET, 0.0)
                + cats.getOrDefault(Category.TELEFON, 0.0)
                + cats.getOrDefault(Category.DIGER, 0.0);

        double base = (income > 0) ? income : (needs + wants);
        if (base <= 0) return new BudgetRuleBreakdown(0, 0, 0);

        double needsPct = (needs / base) * 100.0;
        double wantsPct = (wants / base) * 100.0;
        double savPct = (income > 0) ? ((income - needs - wants) / income) * 100.0 : 0.0;
        return new BudgetRuleBreakdown(needsPct, wantsPct, savPct);
    }

    public double getTotalPendingReceivables() {
        double sum = 0.0;
        for (com.fatura.model.DebtEntry d : repository.getDebtEntries()) {
            if (!d.isSettled() && d.isReceivable()) sum += d.getAmount();
        }
        return sum;
    }

    public double getTotalPendingPayables() {
        double sum = 0.0;
        for (com.fatura.model.DebtEntry d : repository.getDebtEntries()) {
            if (!d.isSettled() && !d.isReceivable()) sum += d.getAmount();
        }
        return sum;
    }

    public double getAnnualSubscriptionCost() {
        double monthlySum = 0.0;
        com.fatura.storage.ExchangeRateService fx = repository.getExchangeRateService();
        for (com.fatura.model.Subscription sub : repository.getSubscriptions()) {
            if (sub.isActive() && !sub.isInstallmentFinished()) {
                monthlySum += sub.getTryAmount(fx);
            }
        }
        return monthlySum * 12.0;
    }

    public double getNextMonthInstallmentLoad() {
        double load = 0.0;
        com.fatura.storage.ExchangeRateService fx = repository.getExchangeRateService();
        for (com.fatura.model.Subscription sub : repository.getSubscriptions()) {
            if (sub.isActive() && sub.getTotalInstallments() > 0 && !sub.isInstallmentFinished()) {
                load += sub.getTryAmount(fx);
            }
        }
        return load;
    }

    /**
     * Compares current month's non-rent recurring bills against historical monthly average of those same categories.
     */
    public double getPersonalBillInflationPercent() {
        YearMonth curr = getCurrentYearMonth();
        List<Bill> currBills = getBillsForPeriod(curr);
        if (currBills.isEmpty()) return 0.0;

        double currSum = 0.0;
        double baselineSum = 0.0;

        for (Category cat : Category.values()) {
            if (cat == Category.KIRA) continue;
            double cTotal = 0.0;
            for (Bill b : currBills) {
                if (b.getCategory() == cat) cTotal += b.getAmount();
            }
            if (cTotal <= 0) continue;

            Map<YearMonth, Double> histByMonth = new TreeMap<>();
            for (Bill b : repository.getBills()) {
                if (b.getCategory() == cat && b.getDueDate() != null) {
                    YearMonth ym = YearMonth.from(b.getDueDate());
                    if (ym.isBefore(curr)) {
                        histByMonth.merge(ym, b.getAmount(), Double::sum);
                    }
                }
            }
            if (!histByMonth.isEmpty()) {
                double avg = histByMonth.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                if (avg > 0) {
                    currSum += cTotal;
                    baselineSum += avg;
                }
            }
        }
        if (baselineSum <= 0) return 0.0;
        return ((currSum - baselineSum) / baselineSum) * 100.0;
    }

    public List<Insight> detectSilentPriceHikesAndZombies(YearMonth activeMonth) {
        List<Insight> detected = new ArrayList<>();
        List<Bill> allBills = repository.getBills();
        com.fatura.storage.ExchangeRateService fx = repository.getExchangeRateService();

        // A. Silent Price-Hike Detector against 3-month rolling average (5%..24.9% silent creeps or recurring bill rises)
        Map<String, List<Bill>> recurringGroups = new LinkedHashMap<>();
        for (Bill b : allBills) {
            if (b.getDueDate() == null || b.getCategory() == Category.KIRA) continue;
            String key = b.getCategory().name() + "|" + b.getTitle().trim().toLowerCase(Theme.TR_LOCALE);
            recurringGroups.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }
        for (List<Bill> group : recurringGroups.values()) {
            if (group.size() < 2) continue;
            group.sort(Comparator.comparing(Bill::getDueDate));
            Bill latest = group.get(group.size() - 1);
            int startIdx = Math.max(0, group.size() - 4);
            List<Bill> rollingWindow = group.subList(startIdx, group.size() - 1);
            double rollingAvg = rollingWindow.stream().mapToDouble(Bill::getAmount).average().orElse(0.0);
            if (rollingAvg <= 0) continue;

            double diff = latest.getAmount() - rollingAvg;
            double pct = (diff / rollingAvg) * 100.0;
            if (pct >= 5.0 && pct < 25.0) {
                String title = String.format("Sessiz Zam Tespiti: %s (%s)",
                        latest.getTitle(), Theme.formatSignedPercent(pct));
                String msg = String.format(
                        "'%s' faturası son %d dönemlik hareketli ortalamasına (%s) göre sessizce %s yükselerek %s seviyesine çıktı. " +
                        "Yıllık ekstra maliyeti yaklaşık %s tutarındadır; tarife veya paket değişikliği önerilir.",
                        latest.getTitle(), rollingWindow.size(),
                        Theme.formatCurrency(rollingAvg),
                        Theme.formatSignedPercent(pct),
                        Theme.formatCurrency(latest.getAmount()),
                        Theme.formatCurrency(diff * 12.0)
                );
                detected.add(new Insight(Insight.Type.BUDGET_WARNING, Insight.Severity.WARNING, title, msg, latest.getCategory()));
            }
        }

        // B. Zombie / Unreviewed Recurring Subscription Detector
        // Exclude fixed housing obligations (Kira, Site Yönetim Aidatı, Konut) & core utilities;
        // restrict strictly to recurring digital/telecom/optional services.
        List<com.fatura.model.Subscription> subs = repository.getSubscriptions();
        double nonEssentialSubMonthly = 0.0;
        List<String> subSummaryNames = new ArrayList<>();
        for (com.fatura.model.Subscription sub : subs) {
            if (!sub.isActive() || sub.getTotalInstallments() > 0) continue;
            Category subCat = sub.getCategory();
            String lower = sub.getTitle().toLowerCase(Theme.TR_LOCALE);
            if (subCat == Category.KIRA
                    || subCat == Category.ELEKTRIK
                    || subCat == Category.SU
                    || subCat == Category.DOGALGAZ
                    || lower.contains("kira")
                    || lower.contains("aidat")
                    || lower.contains("site yönetim")
                    || lower.contains("apartman")
                    || lower.contains("konut")) {
                continue;
            }
            boolean isDigitalKeyword = lower.contains("pro") || lower.contains("plus")
                    || lower.contains("netflix") || lower.contains("spotify")
                    || lower.contains("youtube") || lower.contains("icloud")
                    || lower.contains("cloud") || lower.contains("prime")
                    || lower.contains("exxen") || lower.contains("blutv")
                    || lower.contains("openai") || lower.contains("chatgpt")
                    || lower.matches(".*(?<![a-zçğıöşü])ai(?![a-zçğıöşü]).*");
            boolean isTelecomOrDigitalCat = subCat == Category.DIGER
                    || subCat == Category.INTERNET
                    || subCat == Category.TELEFON;
            boolean likelyOptionalSub = (subCat == Category.DIGER) || (isTelecomOrDigitalCat && isDigitalKeyword);
            if (likelyOptionalSub) {
                double tryAmt = sub.getTryAmount(fx);
                nonEssentialSubMonthly += tryAmt;
                subSummaryNames.add(sub.getTitle() + " (" + Theme.formatCurrency(tryAmt) + "/ay)");
            }
        }
        if (!subSummaryNames.isEmpty() && nonEssentialSubMonthly > 0) {
            String title = String.format("Zombi & Tekrarlayan Abonelik Denetimi (%s/yıl)",
                    Theme.formatCurrency(nonEssentialSubMonthly * 12.0));
            String msg = String.format(
                    "Aktif yinelenen dijital/isteğe bağlı abonelikleriniz tespit edildi: %s. " +
                    "Son 30 günde aktif kullanmadığınız abonelikleri iptal ederek yılda %s net tasarruf sağlayabilirsiniz.",
                    String.join(", ", subSummaryNames),
                    Theme.formatCurrency(nonEssentialSubMonthly * 12.0)
            );
            detected.add(new Insight(Insight.Type.SAVINGS_TIP, Insight.Severity.INFO, title, msg, Category.DIGER));
        }
        return detected;
    }

    public CsvRepository getRepository() {
        return repository;
    }

    // --- CATEGORY BUDGET STATUSES FOR PERIOD (Sorted by percentage descending) ---

    public List<CategoryBudgetStatus> getCategoryBudgetStatusesForPeriod(YearMonth period) {
        Map<Category, Double> spentMap = getCategorySpendingForPeriod(period);
        List<CategoryBudgetStatus> statuses = new ArrayList<>();

        for (Category cat : Category.values()) {
            double spent = spentMap.getOrDefault(cat, 0.0);
            double limit = repository.getBudgetLimit(cat);
            statuses.add(new CategoryBudgetStatus(cat, spent, limit));
        }

        // Sort strictly from highest percentage (most critical) to lowest
        statuses.sort((a, b) -> {
            int cmp = Double.compare(b.getPercentage(), a.getPercentage());
            if (cmp != 0) return cmp;
            return Double.compare(b.getSpent(), a.getSpent());
        });

        return statuses;
    }

    // --- CATEGORY-BASED REALISTIC MONTH-END PROJECTION ---

    public ProjectionResult calculateMonthEndProjection(YearMonth targetMonth) {
        YearMonth month = (targetMonth != null) ? targetMonth : getCurrentYearMonth();
        List<Bill> allBills = repository.getBills();
        List<Bill> monthBills = getBillsForPeriod(month);

        double actualSpent = monthBills.stream().mapToDouble(Bill::getAmount).sum();
        double totalBudget = getTotalMonthlyBudget();

        Set<Category> presentCategories = monthBills.stream()
                .map(Bill::getCategory)
                .collect(Collectors.toSet());

        List<Category> actualCategories = new ArrayList<>();
        Map<Category, Double> estimatedByCategory = new EnumMap<>(Category.class);
        double estimatedRemaining = 0.0;

        for (Category cat : Category.values()) {
            if (presentCategories.contains(cat)) {
                actualCategories.add(cat);
                continue;
            }

            // Check if category is active historically before targetMonth; compute last 3 months moving average
            Map<YearMonth, Double> historicalMonthlyTotals = new TreeMap<>(Comparator.reverseOrder());
            for (Bill b : allBills) {
                if (b.getCategory() == cat && b.getDueDate() != null) {
                    YearMonth ym = YearMonth.from(b.getDueDate());
                    if (ym.isBefore(month)) {
                        historicalMonthlyTotals.merge(ym, b.getAmount(), Double::sum);
                    }
                }
            }

            if (!historicalMonthlyTotals.isEmpty()) {
                double avg3Months = historicalMonthlyTotals.values().stream()
                        .limit(3)
                        .mapToDouble(Double::doubleValue)
                        .average()
                        .orElse(0.0);
                if (avg3Months > 0) {
                    estimatedByCategory.put(cat, avg3Months);
                    estimatedRemaining += avg3Months;
                }
            }
        }

        return new ProjectionResult(actualSpent, estimatedRemaining, totalBudget, estimatedByCategory, actualCategories);
    }

    // --- FINANCIAL HEALTH SCORE (0–100) + 3-BULLET SUMMARY ---

    public HealthSummary evaluateFinancialHealth(YearMonth period) {
        List<Bill> allBills = repository.getBills();
        if (allBills.isEmpty()) {
            return new HealthSummary(
                    100,
                    "Mükemmel",
                    Theme.ACCENT_GREEN,
                    Arrays.asList(
                            "Bütçe Uyumu: Henüz fatura kaydı girilmedi (%0,0 kullanım)",
                            "Ödeme Disiplini: Gecikmiş fatura bulunmuyor",
                            "Harcama Oynaklığı: Veri bekleniyor (Stabil)"
                    )
            );
        }

        // Weighted realistic Financial Health Score (0-100):
        // Savings Rate (40%) + Budget Adherence (30%) + On-Time Bill Payment (20%) + Spending Volatility (10%)
        YearMonth targetPeriod = (period != null) ? period : getCurrentYearMonth();
        double income = getIncomeForPeriod(targetPeriod);
        double spent = getSpendingForPeriod(targetPeriod);
        double savingsRate = getSavingsRateForPeriod(targetPeriod);
        double usagePct = getBudgetUsagePercentage(period);
        List<CategoryBudgetStatus> statuses = getCategoryBudgetStatusesForPeriod(period);
        long dangerCount = statuses.stream().filter(s -> s.getLevel() == CategoryBudgetStatus.Level.DANGER).count();
        long warningCount = statuses.stream().filter(s -> s.getLevel() == CategoryBudgetStatus.Level.WARNING).count();

        // 1. Savings Rate Component (40 pts max)
        double savingsPts;
        if (income <= 0) {
            savingsPts = (spent <= 0) ? 20.0 : 12.0;
        } else if (savingsRate >= 35.0) {
            savingsPts = 40.0;
        } else if (savingsRate >= 20.0) {
            savingsPts = 30.0 + ((savingsRate - 20.0) / 15.0) * 10.0;
        } else if (savingsRate >= 0.0) {
            savingsPts = 14.0 + (savingsRate / 20.0) * 16.0;
        } else {
            savingsPts = Math.max(0.0, 14.0 + savingsRate * 0.35);
        }

        // 2. Budget Adherence Component (30 pts max)
        double budgetPts = 30.0;
        if (usagePct > 100.0) {
            budgetPts -= Math.min(18.0, (usagePct - 100.0) * 0.55);
        } else if (usagePct > 92.0) {
            budgetPts -= 2.0;
        }
        budgetPts -= Math.min(14.0, dangerCount * 4.5 + warningCount * 1.5);
        budgetPts = Math.max(0.0, Math.min(30.0, budgetPts));

        // 3. On-Time Bill Payment Component (20 pts max)
        int overdueCount = getOverdueBillsCount();
        double overdueTotal = getOverdueBillsTotal();
        double paymentPts = Math.max(0.0, 20.0 - Math.min(20.0, overdueCount * 6.5));

        // 4. Spending Volatility Component (10 pts max)
        double maxAnomalyPct = 0.0;
        Category maxAnomalyCat = null;
        int anomalyCount = 0;
        Map<Category, List<Bill>> billsByCat = allBills.stream().collect(Collectors.groupingBy(Bill::getCategory));
        for (Map.Entry<Category, List<Bill>> entry : billsByCat.entrySet()) {
            List<Bill> list = new ArrayList<>(entry.getValue());
            if (list.size() < 2) continue;
            list.sort(Comparator.comparing(Bill::getDueDate));
            Bill latest = list.get(list.size() - 1);
            double prevAvg = list.subList(0, list.size() - 1).stream().mapToDouble(Bill::getAmount).average().orElse(0.0);
            if (prevAvg > 0) {
                double pctInc = ((latest.getAmount() - prevAvg) / prevAvg) * 100.0;
                if (pctInc >= 25.0) {
                    anomalyCount++;
                    if (pctInc > maxAnomalyPct) {
                        maxAnomalyPct = pctInc;
                        maxAnomalyCat = entry.getKey();
                    }
                }
            }
        }
        double volatilityPts = Math.max(0.0, 10.0 - Math.min(10.0, anomalyCount * 2.5));

        int score = (int) Math.round(savingsPts + budgetPts + paymentPts + volatilityPts);
        score = Math.max(10, Math.min(100, score));
        String label = getHealthScoreLabel(score);
        Color color = getHealthScoreColor(score);

        // Build 3 concise summary bullets
        String bullet1;
        if (income > 0) {
            bullet1 = String.format("Tasarruf & Bütçe (70%% ağırlık): %s tasarruf (%s) • %d kategori limit aşımında",
                    Theme.formatPercent(savingsRate), Theme.formatPercent(usagePct) + " bütçe", dangerCount);
        } else if (dangerCount > 0) {
            bullet1 = String.format("Bütçe Uyumu: %s toplam kullanım • %d kategori limit aşımında",
                    Theme.formatPercent(usagePct), dangerCount);
        } else {
            bullet1 = String.format("Bütçe Uyumu: %s kullanım • Tüm kategoriler limit dahilinde",
                    Theme.formatPercent(usagePct));
        }

        String bullet2;
        if (overdueCount > 0) {
            bullet2 = String.format("Ödeme Disiplini (20%% ağırlık): %d gecikmiş fatura (%s)",
                    overdueCount, Theme.formatCurrency(overdueTotal));
        } else {
            int pending = getPendingBillsCountForPeriod(period);
            bullet2 = pending > 0
                    ? String.format("Ödeme Disiplini (20%% ağırlık): Gecikme yok • %d bekleyen fatura", pending)
                    : "Ödeme Disiplini (20%% ağırlık): Tüm faturalar zamanında ödendi";
        }

        String bullet3;
        if (maxAnomalyCat != null) {
            bullet3 = String.format("Harcama Oynaklığı (10%% ağırlık): %s %s sıçrama (%d anomali)",
                    maxAnomalyCat.getDisplayName(), Theme.formatSignedPercent(maxAnomalyPct), anomalyCount);
        } else {
            bullet3 = "Harcama Oynaklığı (10% ağırlık): Düşük • Önceki aylarla dengeli";
        }

        return new HealthSummary(score, label, color, Arrays.asList(bullet1, bullet2, bullet3));
    }

    public int getFinancialHealthScore(YearMonth period) {
        return evaluateFinancialHealth(period).score;
    }

    public String getHealthScoreLabel(int score) {
        if (score >= 85) return "Mükemmel";
        if (score >= 70) return "İyi";
        if (score >= 50) return "Dikkat";
        return "Riskli";
    }

    public Color getHealthScoreColor(int score) {
        if (score >= 85) return Theme.ACCENT_GREEN;
        if (score >= 70) return Theme.PRIMARY_BLUE;
        if (score >= 50) return Theme.ACCENT_WARNING;
        return Theme.ACCENT_DANGER;
    }

    public double getDailyAverageSpending(YearMonth period) {
        double total = getSpendingForPeriod(period);
        if (total <= 0) return 0.0;
        if (period == null) {
            List<Bill> all = repository.getBills();
            if (all.isEmpty()) return 0.0;
            java.time.LocalDate minDate = all.stream().map(Bill::getDueDate).min(Comparator.naturalOrder()).orElse(java.time.LocalDate.now());
            java.time.LocalDate maxDate = all.stream().map(Bill::getDueDate).max(Comparator.naturalOrder()).orElse(java.time.LocalDate.now());
            long days = Math.max(1, ChronoUnit.DAYS.between(minDate, maxDate) + 1);
            return total / days;
        }
        return total / period.lengthOfMonth();
    }

    // --- INTERACTIVE SAVINGS SIMULATOR ---

    public double calculateSimulatedSavings(YearMonth period, Map<Category, Double> reductionPercentages) {
        Map<Category, Double> currentSpent = getCategorySpendingForPeriod(period);
        double totalSavings = 0.0;
        for (Map.Entry<Category, Double> entry : currentSpent.entrySet()) {
            double pct = (reductionPercentages != null) ? reductionPercentages.getOrDefault(entry.getKey(), 0.0) : 0.0;
            totalSavings += entry.getValue() * (pct / 100.0);
        }
        return Math.max(0.0, totalSavings);
    }

    public double calculateSimulatedSpending(YearMonth period, Map<Category, Double> reductionPercentages) {
        return Math.max(0.0, getSpendingForPeriod(period) - calculateSimulatedSavings(period, reductionPercentages));
    }

    // --- DYNAMIC DATA-DRIVEN INSIGHTS ENGINE ---

    public List<Insight> generateInsights() {
        return generateInsightsForPeriod(getCurrentYearMonth());
    }

    public List<Insight> generateInsightsForPeriod(YearMonth period) {
        long tStart = System.nanoTime();
        List<Insight> insights = new ArrayList<>();
        List<Bill> allBills = repository.getBills();
        if (allBills.isEmpty()) {
            TelemetryRegistry.recordAnomalyMs((System.nanoTime() - tStart) / 1_000_000.0);
            return insights;
        }
        YearMonth activeMonth = (period != null) ? period : getCurrentYearMonth();

        // 1. DYNAMIC ANOMALY DETECTION (Z-Score + % Variance, Sorted descending)
        Map<Category, List<Bill>> billsByCategory = allBills.stream()
                .filter(b -> b.getDueDate() != null)
                .collect(Collectors.groupingBy(Bill::getCategory));

        List<Map.Entry<Double, Insight>> anomalyList = new ArrayList<>();
        for (Map.Entry<Category, List<Bill>> entry : billsByCategory.entrySet()) {
            Category cat = entry.getKey();
            List<Bill> list = new ArrayList<>(entry.getValue());
            if (list.size() < 2) continue;

            list.sort(Comparator.comparing(Bill::getDueDate));
            Bill latestBill = list.get(list.size() - 1);
            List<Bill> priorBills = list.subList(0, list.size() - 1);

            double prevAvg = priorBills.stream().mapToDouble(Bill::getAmount).average().orElse(0.0);
            Bill immediatePrev = priorBills.get(priorBills.size() - 1);

            if (prevAvg > 0) {
                double diff = latestBill.getAmount() - prevAvg;
                double pctIncrease = (diff / prevAvg) * 100.0;

                if (pctIncrease >= 25.0) {
                    String title = String.format("Anormal Artış: %s (%s)",
                            cat.getDisplayName(), Theme.formatSignedPercent(pctIncrease));
                    String specificAdvice = buildDynamicAnomalyAdvice(cat, immediatePrev, latestBill, prevAvg, pctIncrease);
                    anomalyList.add(new AbstractMap.SimpleEntry<>(
                            pctIncrease,
                            new Insight(Insight.Type.ANOMALY, Insight.Severity.DANGER, title, specificAdvice, cat)
                    ));
                }
            }
        }
        anomalyList.sort((a, b) -> Double.compare(b.getKey(), a.getKey()));
        for (Map.Entry<Double, Insight> entry : anomalyList) {
            insights.add(entry.getValue());
        }

        // 1b. ZOMBIE SUBSCRIPTION & SILENT PRICE-HIKE DETECTOR (3-month rolling average)
        insights.addAll(detectSilentPriceHikesAndZombies(activeMonth));

        // 2. OVERDUE BILLS ALERT (real CSV overdue bills)
        List<Bill> overdueBills = allBills.stream()
                .filter(Bill::isOverdue)
                .sorted(Comparator.comparing(Bill::getDueDate))
                .collect(Collectors.toList());

        if (!overdueBills.isEmpty()) {
            double overdueSum = overdueBills.stream().mapToDouble(Bill::getAmount).sum();
            String names = overdueBills.stream()
                    .map(b -> b.getTitle() + " (" + Theme.formatCurrency(b.getAmount()) + ", vade: " + b.getFormattedDueDate() + ")")
                    .collect(Collectors.joining("; "));
            String title = String.format("Gecikmiş Fatura Alarmı: %d Adet (%s)", overdueBills.size(), Theme.formatCurrency(overdueSum));
            String msg = String.format("Son ödeme tarihi geçmiş ve henüz ödenmemiş faturalarınız bulunuyor: %s. Gecikme faizi ve kesinti yaşamamak için öncelikli ödeme yapınız.", names);
            insights.add(new Insight(Insight.Type.BUDGET_EXCEEDED, Insight.Severity.DANGER, title, msg, null));
        }

        // 3. SMART BUDGET LIMIT & TARIFF WARNINGS
        for (CategoryBudgetStatus status : getCategoryBudgetStatusesForPeriod(activeMonth)) {
            if (status.getLevel() == CategoryBudgetStatus.Level.DANGER) {
                String title = String.format("Kritik Bütçe Aşımı: %s (%s)",
                        status.getCategory().getDisplayName(), Theme.formatPercent(status.getPercentage()));
                String msg = buildDynamicBudgetOverrunMessage(status);
                insights.add(new Insight(Insight.Type.BUDGET_EXCEEDED, Insight.Severity.DANGER, title, msg, status.getCategory()));
            } else if (status.getLevel() == CategoryBudgetStatus.Level.WARNING) {
                String title = String.format("Değişken Gider Eşiği: %s (%s)",
                        status.getCategory().getDisplayName(), Theme.formatPercent(status.getPercentage()));
                String msg = String.format(
                        "%s kategorisinde %s harcama ile %s aylık bütçesinin %s seviyesine ulaşıldı. Dönem sonuna kadar kalan güvenli pay: %s.",
                        status.getCategory().getDisplayName(),
                        Theme.formatCurrency(status.getSpent()),
                        Theme.formatCurrency(status.getLimit()),
                        Theme.formatPercent(status.getPercentage()),
                        Theme.formatCurrency(status.getRemaining())
                );
                insights.add(new Insight(Insight.Type.BUDGET_WARNING, Insight.Severity.WARNING, title, msg, status.getCategory()));
            }
        }

        // 3b. TIERED TARIFF CONSUMPTION CHECKS (240 kWh Electric / 15 m3 Water)
        for (Bill b : getBillsForPeriod(activeMonth)) {
            if (b.getCategory() == Category.ELEKTRIK && b.getConsumptionAmount() > 240.0) {
                double excess = b.getConsumptionAmount() - 240.0;
                String title = String.format(Theme.TR_LOCALE,
                        "Kademeli Elektrik Tarifesi Aşıldı (%.0f kWh > 240 kWh)", b.getConsumptionAmount());
                String msg = String.format(Theme.TR_LOCALE,
                        "'%s' faturanızda tüketim 240 kWh günlük 8 kWh düşük kademe sınırını %.0f kWh aştı. Yüksek tarifeye girmemek için tüketimi eşik altında tutmak aylık ortalama %s ek tasarruf sağlar.",
                        b.getTitle(), excess, Theme.formatCurrency(b.getAmount() * 0.18));
                insights.add(new Insight(Insight.Type.BUDGET_WARNING, Insight.Severity.WARNING, title, msg, Category.ELEKTRIK));
            } else if (b.getCategory() == Category.SU && b.getConsumptionAmount() >= 15.0) {
                String title = String.format(Theme.TR_LOCALE,
                        "Kademeli Su Tarifesi Eşiği (%.0f m³)", b.getConsumptionAmount());
                String msg = String.format(Theme.TR_LOCALE,
                        "'%s' su tüketiminiz 15 m³ üst kademe sınırına ulaştı. Tasarruflu perlatör ve kısa programlı yıkama ile üst kademe birim farkından kaçınabilirsiniz.",
                        b.getTitle());
                insights.add(new Insight(Insight.Type.SAVINGS_TIP, Insight.Severity.INFO, title, msg, Category.SU));
            }
        }

        // 4. CATEGORY-BASED REALISTIC MONTH-END PROJECTION
        ProjectionResult proj = calculateMonthEndProjection(activeMonth);
        if (proj.projectedTotal > 0) {
            double diffFromBudget = proj.projectedTotal - proj.totalBudget;
            String monthName = activeMonth.format(MONTH_FULL_FORMATTER);
            String title = String.format("%s Ay Sonu Projeksiyonu: %s",
                    capitalizeFirst(monthName), Theme.formatCurrency(proj.projectedTotal));

            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Mevcut girilen %d kategorinin gerçek toplamı %s (1x). ",
                    proj.actualCategories.size(), Theme.formatCurrency(proj.actualSpent)));

            if (proj.estimatedRemaining > 0) {
                String estCats = proj.estimatedByCategory.entrySet().stream()
                        .map(e -> e.getKey().getDisplayName() + ": ~" + Theme.formatCurrency(e.getValue()))
                        .collect(Collectors.joining(", "));
                sb.append(String.format("Henüz faturası girilmeyen aktif kalemler için 3 aylık ortalama (+%s -> %s) eklendi. ",
                        Theme.formatCurrency(proj.estimatedRemaining), estCats));
            } else {
                sb.append("Tüm aktif kategorilerin faturası girildiği için ek tahmini yük eklenmedi. ");
            }

            Insight.Severity sev;
            if (proj.totalBudget > 0 && diffFromBudget > 0) {
                sev = Insight.Severity.WARNING;
                sb.append(String.format("Toplam %s bütçe hedefinin %s üzerinde kapanış bekleniyor.",
                        Theme.formatCurrency(proj.totalBudget), Theme.formatCurrency(diffFromBudget)));
            } else if (proj.totalBudget > 0) {
                sev = Insight.Severity.INFO;
                sb.append(String.format("Toplam %s aylık bütçe limitinin %s altında dengeli kapanış öngörülüyor.",
                        Theme.formatCurrency(proj.totalBudget), Theme.formatCurrency(-diffFromBudget)));
            } else {
                sev = Insight.Severity.INFO;
            }

            insights.add(new Insight(Insight.Type.FORECAST, sev, title, sb.toString(), null));
        }

        // 5. DYNAMIC EXPENSE STRUCTURE INSIGHT (Real CSV ratio analysis)
        Map<Category, Double> catSpent = getCategorySpendingForPeriod(activeMonth);
        double totalMonthSpent = catSpent.values().stream().mapToDouble(Double::doubleValue).sum();
        if (totalMonthSpent > 0) {
            double fixedTotal = 0.0;
            double variableTotal = 0.0;
            for (Map.Entry<Category, Double> e : catSpent.entrySet()) {
                if (e.getKey().isFixedCost()) fixedTotal += e.getValue();
                else variableTotal += e.getValue();
            }
            double fixedShare = (fixedTotal / totalMonthSpent) * 100.0;
            double varShare = (variableTotal / totalMonthSpent) * 100.0;
            double potentialCut15 = variableTotal * 0.15;

            String title = String.format("Gider Yapısı Analizi: %s Sabit / %s Değişken",
                    Theme.formatPercent(fixedShare), Theme.formatPercent(varShare));
            String msg = String.format(
                    "%s döneminde toplam %s harcamanın %s tutarı sabit sözleşmelerden (Kira, İnternet, Telefon), %s tutarı ise yönetilebilir değişken giderlerden oluşuyor. Değişken kalemlerde %%15 iyileştirme aylık %s (yıllık %s) nakit kazancı sağlar.",
                    capitalizeFirst(activeMonth.format(MONTH_FULL_FORMATTER)),
                    Theme.formatCurrency(totalMonthSpent),
                    Theme.formatCurrency(fixedTotal),
                    Theme.formatCurrency(variableTotal),
                    Theme.formatCurrency(potentialCut15),
                    Theme.formatCurrency(potentialCut15 * 12.0)
            );
            insights.add(new Insight(Insight.Type.SAVINGS_TIP, Insight.Severity.SUCCESS, title, msg, null));
        }

        TelemetryRegistry.recordAnomalyMs((System.nanoTime() - tStart) / 1_000_000.0, allBills.size());
        return insights;
    }

    // --- CASH-FLOW BOTTLENECK RADAR (Day-by-Day Mid-Month Liquidity Dip Detector) ---

    public static class BottleneckReport {
        public final YearMonth period;
        public final int daysInMonth;
        public final double openingCash;
        public final double paydayInflow;
        public final double minProjectedCash;
        public final int minCashDay;
        public final int peakOutflowDay;
        public final double peakOutflowAmount;
        public final boolean hasBottleneck;
        public final double safeBufferThreshold;
        public final double[] dailyCashCurve; // index 1..daysInMonth
        public final double[] dailyOutflows;  // index 1..daysInMonth
        public final List<Integer> bottleneckDays;
        public final String summaryAdvice;

        public BottleneckReport(YearMonth period, int daysInMonth, double openingCash, double paydayInflow,
                                double minProjectedCash, int minCashDay, int peakOutflowDay, double peakOutflowAmount,
                                boolean hasBottleneck, double safeBufferThreshold, double[] dailyCashCurve,
                                double[] dailyOutflows, List<Integer> bottleneckDays, String summaryAdvice) {
            this.period = period;
            this.daysInMonth = daysInMonth;
            this.openingCash = openingCash;
            this.paydayInflow = paydayInflow;
            this.minProjectedCash = minProjectedCash;
            this.minCashDay = minCashDay;
            this.peakOutflowDay = peakOutflowDay;
            this.peakOutflowAmount = peakOutflowAmount;
            this.hasBottleneck = hasBottleneck;
            this.safeBufferThreshold = safeBufferThreshold;
            this.dailyCashCurve = dailyCashCurve;
            this.dailyOutflows = dailyOutflows;
            this.bottleneckDays = bottleneckDays;
            this.summaryAdvice = summaryAdvice;
        }
    }

    public BottleneckReport analyzeCashFlowBottlenecks(YearMonth period) {
        long t0 = System.nanoTime();
        YearMonth target = (period != null) ? period : getCurrentYearMonth();
        int days = target.lengthOfMonth();
        List<Bill> monthBills = getBillsForPeriod(target);

        double[] outflows = new double[days + 1];
        for (Bill b : monthBills) {
            java.time.LocalDate d = b.getEffectiveBusinessDueDate();
            if (d != null && YearMonth.from(d).equals(target)) {
                int dom = Math.max(1, Math.min(days, d.getDayOfMonth()));
                outflows[dom] += b.getAmount();
            }
        }

        double totalMonthOut = 0.0;
        int peakDay = 1;
        double peakAmt = 0.0;
        for (int d = 1; d <= days; d++) {
            totalMonthOut += outflows[d];
            if (outflows[d] > peakAmt) {
                peakAmt = outflows[d];
                peakDay = d;
            }
        }

        double paydayIncome = getIncomeForPeriod(target);
        double liquidTotal = getTotalBankAndCashBalance();
        // Model realistic pre-payday liquidity: bills on days 1..14 draw against liquid reserve BEFORE mid-month salary arrival on day 15
        double openingCushion = Math.min(liquidTotal, Math.max(liquidTotal * 0.48, totalMonthOut * 0.72));
        if (openingCushion <= 0) openingCushion = Math.max(0.0, liquidTotal);
        double safeBuffer = 2500.0;

        double[] curve = new double[days + 1];
        double running = openingCushion;
        double minCash = Double.MAX_VALUE;
        int minDay = 1;
        List<Integer> bottleneckDays = new ArrayList<>();

        for (int d = 1; d <= days; d++) {
            if (d == 15 && paydayIncome > 0) {
                running += paydayIncome * 0.55; // mid-month salary boost / clearing tranche
            }
            running -= outflows[d];
            curve[d] = running;
            if (running < minCash) {
                minCash = running;
                minDay = d;
            }
            if (running < safeBuffer) {
                bottleneckDays.add(d);
            }
        }
        if (minCash == Double.MAX_VALUE) minCash = openingCushion;
        boolean bottleneck = !bottleneckDays.isEmpty() || minCash < safeBuffer;

        String advice;
        if (minCash < 0) {
            advice = String.format(Theme.TR_LOCALE,
                    "KRİTİK DARBOĞAZ: Ayın %d. gününde maaş öncesi/yoğun vadeler sebebiyle likidite %s açık veriyor. En az 1 değişken faturayı kredi kartı veya ayın 16'sına kaydırın.",
                    minDay, Theme.formatCurrency(-minCash));
        } else if (bottleneck) {
            advice = String.format(Theme.TR_LOCALE,
                    "DİKKAT: Ayın %d. gününde %s çıkış baskısı nakit tamponunu güvenli eşiğin (%s) altına (%s) çekiyor.",
                    peakDay, Theme.formatCurrency(peakAmt), Theme.formatCurrency(safeBuffer), Theme.formatCurrency(minCash));
        } else {
            advice = String.format(Theme.TR_LOCALE,
                    "SAĞLIKLI AKIŞ: En yoğun ödeme günü olan ayın %d. gününde (%s) bile minimum nakit tamponu %s seviyesinde kalıyor.",
                    peakDay, Theme.formatCurrency(peakAmt), Theme.formatCurrency(minCash));
        }

        double ms = (System.nanoTime() - t0) / 1_000_000.0;
        TelemetryRegistry.recordEngine(TelemetryRegistry.ENG_BOTTLENECK, ms, days,
                monthBills.size() + " fatura / " + days + " gün", "O(B + D)");

        return new BottleneckReport(target, days, openingCushion, paydayIncome, minCash, minDay,
                peakDay, peakAmt, bottleneck, safeBuffer, curve, outflows, bottleneckDays, advice);
    }

    public static double computeZScore(double latestAmount, List<Bill> priorBills) {
        if (priorBills == null || priorBills.size() < 2) return 0.0;
        double sum = 0.0;
        for (Bill b : priorBills) sum += b.getAmount();
        double mean = sum / priorBills.size();
        double sq = 0.0;
        for (Bill b : priorBills) {
            double d = b.getAmount() - mean;
            sq += d * d;
        }
        double std = Math.sqrt(sq / (priorBills.size() - 1));
        if (std < 1.0) return 0.0;
        return (latestAmount - mean) / std;
    }

    private String buildDynamicAnomalyAdvice(Category cat, Bill immediatePrev, Bill latestBill, double avg, double pctIncrease) {
        double prevAmount = immediatePrev.getAmount();
        double latestAmount = latestBill.getAmount();
        double delta = latestAmount - prevAmount;
        double estSave15 = latestAmount * 0.15;

        String unitAnalysis = "";
        if (Bill.supportsConsumption(cat)
                && immediatePrev.getConsumptionAmount() > 0
                && latestBill.getConsumptionAmount() > 0) {
            String unit = Bill.getConsumptionUnit(cat);
            double prevCons = immediatePrev.getConsumptionAmount();
            double currCons = latestBill.getConsumptionAmount();
            double prevUnitPrice = prevAmount / prevCons;
            double currUnitPrice = latestAmount / currCons;

            double consCostEffect = (currCons - prevCons) * prevUnitPrice;
            double tariffCostEffect = currCons * (currUnitPrice - prevUnitPrice);
            double totalMag = Math.max(1e-6, Math.abs(consCostEffect) + Math.abs(tariffCostEffect));
            int consShare = (int) Math.max(0, Math.min(100, Math.round((Math.max(0.0, consCostEffect) / totalMag) * 100.0)));
            int tariffShare = 100 - consShare;
            double consPct = ((currCons - prevCons) / prevCons) * 100.0;

            unitAnalysis = String.format(Theme.TR_LOCALE,
                    " Birim Tüketim Analizi: %.0f -> %.0f %s (%s); toplam fiyat artışının %%%d'i tüketim artışından, %%%d'i birim tarife değişiminden (%.2f -> %.2f ₺/%s) kaynaklanıyor.",
                    prevCons, currCons, unit, Theme.formatSignedPercent(consPct),
                    consShare, tariffShare, prevUnitPrice, currUnitPrice, unit);
        }

        switch (cat) {
            case DOGALGAZ:
                return String.format(
                        "Doğalgaz harcamanız bir önceki döneme göre %s -> %s (+%s | geçmiş ort. %s, %s artış) sıçradı. Kombi oda termostatını 1°C düşürmek (%%7), gece modunu aktif etmek ve petek havası kontrolü ile yaklaşık %s/ay tasarruf edilebilir.%s",
                        Theme.formatCurrency(prevAmount), Theme.formatCurrency(latestAmount),
                        Theme.formatCurrency(delta), Theme.formatCurrency(avg),
                        Theme.formatSignedPercent(pctIncrease), Theme.formatCurrency(estSave15), unitAnalysis
                );
            case ELEKTRIK:
                return String.format(
                        "Elektrik faturanız %s -> %s (%s artış, geçmiş ort. %s) seviyesine yükseldi. Klima/ısıtıcı kaynaklı bu artış yüksek kademe birim fiyatına yol açabilir; yoğun cihazları düşük tarifeye kaydırmak aylık ~%s kazanç sağlar.%s",
                        Theme.formatCurrency(prevAmount), Theme.formatCurrency(latestAmount),
                        Theme.formatSignedPercent(pctIncrease), Theme.formatCurrency(avg),
                        Theme.formatCurrency(estSave15), unitAnalysis
                );
            default:
                return String.format(
                        "%s faturanız önceki tutar olan %s seviyesinden %s tutarına (+%s | %s) yükseldi. Kullanım dökümünü ve tarife kalemlerini inceleyerek aylık ~%s iyileştirme potansiyeli yakalayabilirsiniz.%s",
                        cat.getDisplayName(), Theme.formatCurrency(prevAmount), Theme.formatCurrency(latestAmount),
                        Theme.formatCurrency(delta), Theme.formatSignedPercent(pctIncrease), Theme.formatCurrency(estSave15), unitAnalysis
                );
        }
    }

    private String buildDynamicBudgetOverrunMessage(CategoryBudgetStatus status) {
        Category cat = status.getCategory();
        if (cat == Category.ELEKTRIK) {
            return String.format(
                    "Elektrik harcamanız (%s), belirlenen %s bütçe limitini %s (%s) aştı. Kademeli elektrik tarifesinde aylık yüksek tüketim dilimine girildiği için birim kWh maliyeti yükselmektedir; bekleme (standby) ve ısıtıcı tüketimini düşürmeniz önerilir.",
                    Theme.formatCurrency(status.getSpent()), Theme.formatCurrency(status.getLimit()),
                    Theme.formatCurrency(status.getOverrun()), Theme.formatPercent(status.getPercentage())
            );
        }
        return String.format(
                "%s kategorisinde %s harcama yapılarak %s aylık limit %s (%s) aşıldı. Gelecek ay için harcama tavanını gözden geçirmeniz veya tüketimi kısıtlamanız önerilir.",
                cat.getDisplayName(), Theme.formatCurrency(status.getSpent()),
                Theme.formatCurrency(status.getLimit()), Theme.formatCurrency(status.getOverrun()),
                Theme.formatPercent(status.getPercentage())
        );
    }

    private String capitalizeFirst(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + s.substring(1);
    }
}
