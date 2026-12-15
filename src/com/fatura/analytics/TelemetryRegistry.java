package com.fatura.analytics;

import com.fatura.ui.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Live Algorithm Telemetry Registry tracking execution latency (ms),
 * input size (N), auxiliary capacity/steps (W), and Big-O complexity
 * for every active engine in Monetra v5.0 Apex.
 */
public final class TelemetryRegistry {
    public static final String ENG_KNAPSACK = "0/1 Knapsack Optimizatörü";
    public static final String ENG_MONTE_CARLO = "Monte Carlo Finansal İkiz";
    public static final String ENG_ANOMALY = "Z-Skor Anomali & Zombi Motoru";
    public static final String ENG_BOTTLENECK = "Nakit Darboğaz Radarı";
    public static final String ENG_DEBT = "Borç Kapatma (Çığ/Kar Topu)";
    public static final String ENG_AES_VAULT = "AES-256 PBKDF2 Kasa";

    public static final class EngineMetric {
        public final String name;
        public final double latencyMs;
        public final int inputSizeN;
        public final String detailSpec;
        public final String bigO;

        public EngineMetric(String name, double latencyMs, int inputSizeN, String detailSpec, String bigO) {
            this.name = name;
            this.latencyMs = latencyMs;
            this.inputSizeN = inputSizeN;
            this.detailSpec = detailSpec;
            this.bigO = bigO;
        }
    }

    private static final Map<String, EngineMetric> metrics = new ConcurrentHashMap<>();
    private static final AtomicReference<Double> monteCarloMs = new AtomicReference<>(0.0);
    private static final AtomicReference<Double> anomalyEngineMs = new AtomicReference<>(0.0);
    private static final AtomicReference<Double> aesVaultMs = new AtomicReference<>(0.0);
    private static final AtomicReference<String> lastTrigger = new AtomicReference<>("Hazır");

    static {
        metrics.put(ENG_KNAPSACK, new EngineMetric(ENG_KNAPSACK, 0.05, 0, "DP Kapasite W=0", "O(N·W)"));
        metrics.put(ENG_MONTE_CARLO, new EngineMetric(ENG_MONTE_CARLO, 0.05, 1000, "1.000 x 12 ay", "O(N·M log N)"));
        metrics.put(ENG_ANOMALY, new EngineMetric(ENG_ANOMALY, 0.05, 0, "Kategori + 3-Ay", "O(N log N)"));
        metrics.put(ENG_BOTTLENECK, new EngineMetric(ENG_BOTTLENECK, 0.05, 30, "Günlük Tarama", "O(B + D)"));
        metrics.put(ENG_DEBT, new EngineMetric(ENG_DEBT, 0.05, 0, "Çoklu Öncelik", "O(N log N + M·N)"));
        metrics.put(ENG_AES_VAULT, new EngineMetric(ENG_AES_VAULT, 0.05, 65536, "PBKDF2 + GCM", "O(K + L)"));
    }

    private TelemetryRegistry() {}

    public static void recordEngine(String name, double ms, int n, String detailSpec, String bigO) {
        if (name == null) return;
        metrics.put(name, new EngineMetric(name, Math.max(0.01, ms), Math.max(0, n),
                detailSpec != null ? detailSpec : "-", bigO != null ? bigO : "O(N)"));
    }

    public static void recordMonteCarloMs(double ms) {
        double clean = Math.max(0.01, ms);
        monteCarloMs.set(clean);
        recordEngine(ENG_MONTE_CARLO, clean, 1000, "1.000 senaryo x 12 ay", "O(N·M log N)");
    }

    public static void recordAnomalyMs(double ms) {
        recordAnomalyMs(ms, 0);
    }

    public static void recordAnomalyMs(double ms, int billCount) {
        double clean = Math.max(0.01, ms);
        anomalyEngineMs.set(clean);
        recordEngine(ENG_ANOMALY, clean, billCount, billCount + " fatura", "O(N log N)");
    }

    public static void recordVaultMs(double ms) {
        double clean = Math.max(0.01, ms);
        aesVaultMs.set(clean);
        recordEngine(ENG_AES_VAULT, clean, 65536, "256-bit GCM", "O(K + L)");
    }

    public static void setLastTrigger(String source) {
        if (source != null) lastTrigger.set(source);
    }

    public static double getMonteCarloMs() { return monteCarloMs.get(); }
    public static double getAnomalyEngineMs() { return anomalyEngineMs.get(); }
    public static double getAesVaultMs() { return aesVaultMs.get(); }
    public static String getLastTrigger() { return lastTrigger.get(); }

    public static EngineMetric getMetric(String name) {
        return metrics.get(name);
    }

    public static List<EngineMetric> getAllMetrics() {
        List<EngineMetric> ordered = new ArrayList<>();
        String[] keys = {ENG_KNAPSACK, ENG_MONTE_CARLO, ENG_ANOMALY, ENG_BOTTLENECK, ENG_DEBT, ENG_AES_VAULT};
        for (String k : keys) {
            EngineMetric m = metrics.get(k);
            if (m != null) ordered.add(m);
        }
        return ordered;
    }

    public static String formatCompactBanner(boolean demoModeActive) {
        String prefix = demoModeActive ? "DEMO MODU (F11 Çıkış)  •  " : "";
        EngineMetric knap = metrics.get(ENG_KNAPSACK);
        double knapMs = knap != null ? knap.latencyMs : 0.05;
        return String.format(Theme.TR_LOCALE,
                "%sMonte Carlo: %.2f ms  •  Knapsack DP: %.2f ms  •  Z-Skor: %.2f ms  •  AES-256: %.2f ms",
                prefix, getMonteCarloMs(), knapMs, getAnomalyEngineMs(), getAesVaultMs());
    }
}
