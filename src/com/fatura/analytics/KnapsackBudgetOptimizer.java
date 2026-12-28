package com.fatura.analytics;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.Subscription;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.Theme;

import java.time.YearMonth;
import java.util.*;

/**
 * 0/1 Knapsack Budget Optimizer using Dynamic Programming O(N * W):
 * Given a user's target monthly savings cut (₺), finds the optimal subset of
 * variable expense reductions & non-essential subscriptions achieving >= target
 * savings with MINIMUM cumulative lifestyle impact.
 */
public final class KnapsackBudgetOptimizer {
    private static final int STEP_TRY = 10; // 10 TL DP unit resolution
    private static final int INF = 1_000_000_000;

    public static class TrimCandidate {
        public final String id;
        public final String title;
        public final Category category;
        public final String sourceType;
        public final double maxCutAmount;
        public final int lifestyleImpact; // 1..100 (lower = easier to cut without hurting quality of life)
        public final String actionTip;

        public TrimCandidate(String id, String title, Category category, String sourceType,
                             double maxCutAmount, int lifestyleImpact, String actionTip) {
            this.id = id;
            this.title = title;
            this.category = category;
            this.sourceType = sourceType;
            this.maxCutAmount = Math.max(0.0, maxCutAmount);
            this.lifestyleImpact = Math.max(1, Math.min(100, lifestyleImpact));
            this.actionTip = actionTip;
        }
    }

    public static class Solution {
        public final double requestedTargetCut;
        public final double achievedMonthlySavings;
        public final int totalLifestyleImpact;
        public final int candidateCountN;
        public final int capacityStatesW;
        public final double elapsedMs;
        public final boolean targetFullyMet;
        public final List<TrimCandidate> selectedItems;
        public final List<TrimCandidate> allCandidates;

        public Solution(double requestedTargetCut, double achievedMonthlySavings, int totalLifestyleImpact,
                        int candidateCountN, int capacityStatesW, double elapsedMs, boolean targetFullyMet,
                        List<TrimCandidate> selectedItems, List<TrimCandidate> allCandidates) {
            this.requestedTargetCut = requestedTargetCut;
            this.achievedMonthlySavings = achievedMonthlySavings;
            this.totalLifestyleImpact = totalLifestyleImpact;
            this.candidateCountN = candidateCountN;
            this.capacityStatesW = capacityStatesW;
            this.elapsedMs = elapsedMs;
            this.targetFullyMet = targetFullyMet;
            this.selectedItems = selectedItems;
            this.allCandidates = allCandidates;
        }

        public double getAnnualSavings() {
            return achievedMonthlySavings * 12.0;
        }
    }

    private KnapsackBudgetOptimizer() {}

    public static List<TrimCandidate> collectCandidates(SmartAnalyzer analyzer, YearMonth period) {
        List<TrimCandidate> items = new ArrayList<>();
        if (analyzer == null) return items;
        CsvRepository repo = analyzer.getRepository();
        ExchangeRateService fx = repo.getExchangeRateService();

        // 1. Optional & discretionary subscriptions (highest savings ease, lowest lifestyle impact)
        for (Subscription sub : repo.getSubscriptions()) {
            if (!sub.isActive() || sub.getTotalInstallments() > 0) continue;
            double tryAmt = sub.getTryAmount(fx);
            if (tryAmt < 20.0) continue;
            String low = sub.getTitle().toLowerCase(Theme.TR_LOCALE);
            if (low.contains("aidat") || low.contains("kira") || low.contains("konut")
                    || low.contains("site yönetim") || sub.getCategory() == Category.KIRA) continue;

            int impact = (low.contains("pro") || low.contains("netflix") || low.contains("spotify")
                    || low.matches(".*(?<![a-zçğıöşü])ai(?![a-zçğıöşü]).*"))
                    ? 14 : 28;
            items.add(new TrimCandidate(
                    "SUB-" + sub.getId(),
                    sub.getTitle() + " (Abonelik)",
                    sub.getCategory(),
                    "Abonelik İptali / Dondurma",
                    tryAmt,
                    impact,
                    "Aylık aboneliği 1 dönem duraklatarak tam tutar tasarrufu"
            ));
        }

        // 2. Category expenditure reduction levers from the active period
        Map<Category, Double> spent = analyzer.getCategorySpendingForPeriod(period);
        for (Map.Entry<Category, Double> e : spent.entrySet()) {
            Category cat = e.getKey();
            double amt = e.getValue();
            if (amt < 40.0 || cat == Category.KIRA) continue;

            if (cat == Category.DOGALGAZ) {
                items.add(new TrimCandidate("CAT-GAZ-A", "Doğalgaz (-%20 Kombi Gece Modu)", cat,
                        "Isı Optimizasyonu", round10(amt * 0.20), 22, "Termostatı 1-2°C düşürme & vana dengesi"));
                if (amt >= 800.0) {
                    items.add(new TrimCandidate("CAT-GAZ-B", "Doğalgaz Ek Tasarruf (-%15)", cat,
                            "Yoğun Kademe Kısma", round10(amt * 0.15), 38, "Oda bazlı ısı izolasyonu & çalışma saati"));
                }
            } else if (cat == Category.ELEKTRIK) {
                items.add(new TrimCandidate("CAT-ELK-A", "Elektrik (-%25 240kWh Altı)", cat,
                        "Kademe Düşürme", round10(amt * 0.25), 24, "Eco mod & klima/ısıtıcı saat planlaması"));
            } else if (cat == Category.DIGER) {
                items.add(new TrimCandidate("CAT-DGR-A", "Diğer / Market & Ek Harcama (-%35)", cat,
                        "İsteğe Bağlı Kısma", round10(amt * 0.35), 18, "Ortak alan/market harcamalarında tavan sınır"));
            } else if (cat == Category.SU) {
                items.add(new TrimCandidate("CAT-SU-A", "Su Tasarrufu (-%20 Perlatör)", cat,
                        "Su Verimliliği", round10(amt * 0.20), 15, "Basınçlı musluk ucu & kısa program"));
            } else if (cat == Category.INTERNET) {
                items.add(new TrimCandidate("CAT-NET-A", "İnternet Paket Revizyonu (-%25)", cat,
                        "Tarife Düşürme", round10(amt * 0.25), 34, "Kullanılmayan ek hız paketini standart tarifeye çekme"));
            } else if (cat == Category.TELEFON) {
                items.add(new TrimCandidate("CAT-TEL-A", "GSM Paket Küçültme (-%30)", cat,
                        "Tarife Optimizasyonu", round10(amt * 0.30), 26, "Fazla GB/dakika içeren tarifeden alt pakete geçiş"));
            }
        }
        return items;
    }

    public static Solution solveFromAnalyzer(SmartAnalyzer analyzer, YearMonth period, double targetCutTry) {
        return solve(collectCandidates(analyzer, period), targetCutTry);
    }

    /**
     * Exact 0/1 Knapsack DP solver minimizing total lifestyleImpact subject to savings >= targetCut.
     * Complexity: O(N * W) where N = candidate count, W = sum of discretized savings units.
     */
    public static Solution solve(List<TrimCandidate> candidates, double targetCutTry) {
        long t0 = System.nanoTime();
        List<TrimCandidate> items = candidates != null ? new ArrayList<>(candidates) : new ArrayList<>();
        double cleanTarget = Math.max(50.0, targetCutTry);

        int n = items.size();
        int[] weights = new int[n];
        int maxPossibleUnits = 0;
        for (int i = 0; i < n; i++) {
            int u = Math.max(1, (int) Math.round(items.get(i).maxCutAmount / STEP_TRY));
            weights[i] = u;
            maxPossibleUnits += u;
        }

        int targetUnits = Math.max(1, (int) Math.ceil(cleanTarget / STEP_TRY));
        if (n == 0 || maxPossibleUnits == 0) {
            double ms = (System.nanoTime() - t0) / 1_000_000.0;
            TelemetryRegistry.recordEngine(TelemetryRegistry.ENG_KNAPSACK, ms, n, "W=0", "O(N·W)");
            return new Solution(cleanTarget, 0.0, 0, n, 0, ms, false, Collections.emptyList(), items);
        }

        int effectiveTarget = Math.min(targetUnits, maxPossibleUnits);
        boolean targetPossible = maxPossibleUnits >= targetUnits;

        // dp[i][s] = minimum lifestyleImpact to achieve at least 's' savings units (clamped at effectiveTarget)
        int[][] dp = new int[n + 1][effectiveTarget + 1];
        boolean[][] take = new boolean[n + 1][effectiveTarget + 1];
        int[][] prevState = new int[n + 1][effectiveTarget + 1];

        for (int s = 1; s <= effectiveTarget; s++) dp[0][s] = INF;
        dp[0][0] = 0;

        for (int i = 1; i <= n; i++) {
            int w = weights[i - 1];
            int cost = items.get(i - 1).lifestyleImpact;
            for (int s = 0; s <= effectiveTarget; s++) {
                // Skip item i-1
                dp[i][s] = dp[i - 1][s];
                take[i][s] = false;
                prevState[i][s] = s;
            }
            for (int s = 0; s <= effectiveTarget; s++) {
                if (dp[i - 1][s] >= INF) continue;
                int nextS = Math.min(effectiveTarget, s + w);
                int candidateCost = dp[i - 1][s] + cost;
                if (candidateCost < dp[i][nextS]) {
                    dp[i][nextS] = candidateCost;
                    take[i][nextS] = true;
                    prevState[i][nextS] = s;
                }
            }
        }

        // Backtrack chosen items from (n, effectiveTarget)
        List<TrimCandidate> chosen = new ArrayList<>();
        int curS = effectiveTarget;
        if (dp[n][effectiveTarget] < INF) {
            for (int i = n; i >= 1; i--) {
                if (take[i][curS]) {
                    chosen.add(items.get(i - 1));
                    curS = prevState[i][curS];
                }
            }
            Collections.reverse(chosen);
        }

        double achieved = 0.0;
        int totalImpact = 0;
        for (TrimCandidate tc : chosen) {
            achieved += tc.maxCutAmount;
            totalImpact += tc.lifestyleImpact;
        }

        double elapsedMs = (System.nanoTime() - t0) / 1_000_000.0;
        TelemetryRegistry.recordEngine(
                TelemetryRegistry.ENG_KNAPSACK,
                elapsedMs,
                n,
                "W=" + effectiveTarget + " durum",
                "O(N·W)"
        );

        return new Solution(cleanTarget, achieved, totalImpact, n, effectiveTarget,
                elapsedMs, targetPossible && achieved + 0.01 >= cleanTarget, chosen, items);
    }

    private static double round10(double val) {
        return Math.max(10.0, Math.round(val / 10.0) * 10.0);
    }
}
