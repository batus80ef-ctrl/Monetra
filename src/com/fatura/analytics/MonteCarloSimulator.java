package com.fatura.analytics;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.Income;
import com.fatura.model.SavingsGoal;
import com.fatura.storage.CsvRepository;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Monte Carlo Financial Digital Twin Simulator (500–1000 iterations over 12 months).
 * Uses historical category expenditure variance and income volatility to project
 * 10th (stress risk), 50th (expected median), and 90th (optimistic) net-worth cones,
 * plus statistical probability (%) of achieving the active SavingsGoal on time.
 */
public final class MonteCarloSimulator {
    public static final int DEFAULT_ITERATIONS = 1000;
    public static final int HORIZON_MONTHS = 12;

    public static class SimulationResult {
        public final int iterations;
        public final double startingNetWorth;
        public final double baselineMonthlyIncome;
        public final double baselineMonthlyExpense;
        public final double[] p10; // length 13 (m=0..12)
        public final double[] p50;
        public final double[] p90;
        public final String goalName;
        public final double goalTargetAdditional;
        public final int goalHorizonMonths;
        public final double goalHitProbabilityPct;

        public SimulationResult(int iterations, double startingNetWorth,
                                double baselineMonthlyIncome, double baselineMonthlyExpense,
                                double[] p10, double[] p50, double[] p90,
                                String goalName, double goalTargetAdditional,
                                int goalHorizonMonths, double goalHitProbabilityPct) {
            this.iterations = iterations;
            this.startingNetWorth = startingNetWorth;
            this.baselineMonthlyIncome = baselineMonthlyIncome;
            this.baselineMonthlyExpense = baselineMonthlyExpense;
            this.p10 = p10;
            this.p50 = p50;
            this.p90 = p90;
            this.goalName = goalName;
            this.goalTargetAdditional = goalTargetAdditional;
            this.goalHorizonMonths = goalHorizonMonths;
            this.goalHitProbabilityPct = goalHitProbabilityPct;
        }
    }

    private MonteCarloSimulator() {}

    public static SimulationResult runFromRepository(SmartAnalyzer analyzer, SavingsGoal goal, int iterations, long seed) {
        long t0 = System.nanoTime();
        int iters = Math.max(500, Math.min(2000, iterations));
        CsvRepository repo = analyzer.getRepository();
        YearMonth curYm = analyzer.getCurrentYearMonth();

        double startWealth = analyzer.getTotalBankAndCashBalance() - analyzer.getTotalCreditCardUsed();
        double baseIncome = Math.max(0.0, analyzer.getIncomeForPeriod(curYm));
        double baseExpense = Math.max(0.0, analyzer.getSpendingForPeriod(curYm));

        // Estimate income volatility from historical income records (fallback 7% std dev)
        List<Double> monthlyIncomes = new ArrayList<>();
        Map<YearMonth, Double> incMap = new HashMap<>();
        for (Income inc : repo.getIncomes()) {
            if (inc.getMonth() != null) {
                incMap.merge(inc.getMonth(), inc.getAmount(), Double::sum);
            }
        }
        monthlyIncomes.addAll(incMap.values());
        double incStd = (monthlyIncomes.size() >= 2)
                ? Math.max(baseIncome * 0.05, computeStdDev(monthlyIncomes))
                : baseIncome * 0.07;

        // Estimate category-level mean and variance from bill history
        Map<Category, Double> catMean = new EnumMap<>(Category.class);
        Map<Category, Double> catStd = new EnumMap<>(Category.class);
        Map<Category, Double> currentCats = analyzer.getCategorySpendingForPeriod(curYm);

        for (Category cat : Category.values()) {
            Map<YearMonth, Double> byMonth = new HashMap<>();
            for (Bill b : repo.getBills()) {
                if (b.getCategory() == cat && b.getDueDate() != null) {
                    byMonth.merge(YearMonth.from(b.getDueDate()), b.getAmount(), Double::sum);
                }
            }
            double curVal = currentCats.getOrDefault(cat, 0.0);
            double mean = curVal > 0 ? curVal : computeMean(byMonth.values());
            double histStd = computeStdDev(byMonth.values());
            double minRatio = cat.isFixedCost() ? 0.03 : 0.14;
            double std = Math.max(mean * minRatio, histStd * (cat.isFixedCost() ? 0.45 : 0.85));
            catMean.put(cat, mean);
            catStd.put(cat, std);
        }

        // Fallback if repository has empty current month
        if (baseExpense <= 0.01) {
            for (double v : catMean.values()) baseExpense += v;
        }

        int goalMonths = 6;
        double goalRem = 0.0;
        String goalName = "";
        if (goal != null) {
            goalName = goal.getName();
            goalRem = Math.max(0.0, goal.getRemainingAmount());
            long days = Math.max(30, ChronoUnit.DAYS.between(LocalDate.now(), goal.getTargetDate() != null ? goal.getTargetDate() : LocalDate.now().plusMonths(6)));
            goalMonths = (int) Math.max(1, Math.min(HORIZON_MONTHS, Math.round(days / 30.0)));
        }

        Random rng = new Random(seed);
        double[][] matrix = new double[HORIZON_MONTHS + 1][iters];
        int goalHits = 0;

        for (int i = 0; i < iters; i++) {
            double wealth = startWealth;
            matrix[0][i] = wealth;
            double cumulativeGoalSavings = 0.0;

            for (int m = 1; m <= HORIZON_MONTHS; m++) {
                double drawnIncome = Math.max(baseIncome * 0.45, baseIncome + rng.nextGaussian() * incStd);
                double drawnExpense = 0.0;
                for (Category cat : Category.values()) {
                    double mu = catMean.getOrDefault(cat, 0.0);
                    double sd = catStd.getOrDefault(cat, 0.0);
                    double val = Math.max(mu * 0.30, mu + rng.nextGaussian() * sd);
                    drawnExpense += val;
                }
                // 8% monthly probability of an unforeseen tail shock (+15% to +35% of expense baseline)
                if (rng.nextDouble() < 0.08 && baseExpense > 0) {
                    drawnExpense += baseExpense * (0.15 + rng.nextDouble() * 0.20);
                }

                double monthlyNet = drawnIncome - drawnExpense;
                wealth += monthlyNet;
                matrix[m][i] = wealth;

                if (m <= goalMonths && monthlyNet > 0) {
                    cumulativeGoalSavings += monthlyNet * 0.45; // Matches Sankey & Goal allocation share (45% of surplus)
                }
            }

            if (goal != null && (goalRem <= 0.01 || cumulativeGoalSavings >= goalRem)) {
                goalHits++;
            }
        }

        double[] p10 = new double[HORIZON_MONTHS + 1];
        double[] p50 = new double[HORIZON_MONTHS + 1];
        double[] p90 = new double[HORIZON_MONTHS + 1];

        for (int m = 0; m <= HORIZON_MONTHS; m++) {
            double[] col = Arrays.copyOf(matrix[m], iters);
            Arrays.sort(col);
            p10[m] = percentile(col, 0.10);
            p50[m] = percentile(col, 0.50);
            p90[m] = percentile(col, 0.90);
        }

        double goalProb = (goal != null) ? (goalHits * 100.0) / iters : 0.0;
        TelemetryRegistry.recordMonteCarloMs((System.nanoTime() - t0) / 1_000_000.0);
        return new SimulationResult(iters, startWealth, baseIncome, baseExpense,
                p10, p50, p90, goalName, goalRem, goalMonths, goalProb);
    }

    private static double percentile(double[] sorted, double q) {
        if (sorted.length == 0) return 0.0;
        double idx = q * (sorted.length - 1);
        int lo = (int) Math.floor(idx);
        int hi = (int) Math.ceil(idx);
        if (lo == hi) return sorted[lo];
        double frac = idx - lo;
        return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
    }

    private static double computeMean(Collection<Double> vals) {
        if (vals == null || vals.isEmpty()) return 0.0;
        double sum = 0.0;
        for (double v : vals) sum += v;
        return sum / vals.size();
    }

    private static double computeStdDev(Collection<Double> vals) {
        if (vals == null || vals.size() < 2) return 0.0;
        double mean = computeMean(vals);
        double sq = 0.0;
        for (double v : vals) {
            double d = v - mean;
            sq += d * d;
        }
        return Math.sqrt(sq / (vals.size() - 1));
    }
}
