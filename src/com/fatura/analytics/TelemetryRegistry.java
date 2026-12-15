package com.fatura.analytics;

import com.fatura.ui.Theme;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Live Engine Telemetry Registry measuring sub-millisecond & millisecond execution
 * latencies for Monte Carlo simulation, Z-Score anomaly engine, and AES-256 PBKDF2 Vault.
 */
public final class TelemetryRegistry {
    private static final AtomicReference<Double> monteCarloMs = new AtomicReference<>(0.0);
    private static final AtomicReference<Double> anomalyEngineMs = new AtomicReference<>(0.0);
    private static final AtomicReference<Double> aesVaultMs = new AtomicReference<>(0.0);
    private static final AtomicReference<String> lastTrigger = new AtomicReference<>("Hazır");

    private TelemetryRegistry() {}

    public static void recordMonteCarloMs(double ms) {
        monteCarloMs.set(Math.max(0.01, ms));
    }

    public static void recordAnomalyMs(double ms) {
        anomalyEngineMs.set(Math.max(0.01, ms));
    }

    public static void recordVaultMs(double ms) {
        aesVaultMs.set(Math.max(0.01, ms));
    }

    public static void setLastTrigger(String source) {
        if (source != null) lastTrigger.set(source);
    }

    public static double getMonteCarloMs() { return monteCarloMs.get(); }
    public static double getAnomalyEngineMs() { return anomalyEngineMs.get(); }
    public static double getAesVaultMs() { return aesVaultMs.get(); }
    public static String getLastTrigger() { return lastTrigger.get(); }

    public static String formatCompactBanner(boolean demoModeActive) {
        String prefix = demoModeActive ? "DEMO MODU (F11 Çıkış)  •  " : "";
        return String.format(Theme.TR_LOCALE,
                "%sMonte Carlo: %.2f ms  •  Z-Skor Motoru: %.2f ms  •  AES-256 Kasa: %.2f ms",
                prefix, getMonteCarloMs(), getAnomalyEngineMs(), getAesVaultMs());
    }
}
