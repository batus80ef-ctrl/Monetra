package com.fatura.storage;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zero-dependency asynchronous FX rate service fetching live USD/TRY & EUR/TRY rates
 * with AppConfig persistent offline caching.
 */
public class ExchangeRateService {
    public static final String CURRENCY_TRY = "TRY";
    public static final String CURRENCY_USD = "USD";
    public static final String CURRENCY_EUR = "EUR";
    public static final String[] SUPPORTED_CURRENCIES = {CURRENCY_TRY, CURRENCY_USD, CURRENCY_EUR};

    private final AppConfig config;
    private volatile double usdToTry;
    private volatile double eurToTry;
    private volatile double goldGramTry;
    private volatile boolean liveOnline = false;
    private volatile String statusLabel;

    public ExchangeRateService(AppConfig config) {
        this.config = config;
        this.usdToTry = (config != null) ? config.getCachedUsdRate() : 34.80;
        this.eurToTry = (config != null) ? config.getCachedEurRate() : 37.40;
        this.goldGramTry = (config != null) ? config.getCachedGoldGramRate() : 2985.00;
        this.statusLabel = (config != null) ? config.getRateUpdatedTimestamp() : "Önbellek";
    }

    public double getUsdToTry() { return usdToTry; }
    public double getEurToTry() { return eurToTry; }
    public double getGoldGramTry() { return goldGramTry; }
    public boolean isLiveOnline() { return liveOnline; }
    public String getStatusLabel() { return statusLabel; }

    public double convertToTry(double amount, String currency) {
        if (currency == null) return amount;
        String c = currency.trim().toUpperCase();
        if (c.equals(CURRENCY_USD) || c.equals("$")) return round2(amount * usdToTry);
        if (c.equals(CURRENCY_EUR) || c.equals("€")) return round2(amount * eurToTry);
        return round2(amount);
    }

    public static String normalizeCurrency(String raw) {
        if (raw == null || raw.trim().isEmpty()) return CURRENCY_TRY;
        String u = raw.trim().toUpperCase();
        if (u.contains("USD") || u.contains("$")) return CURRENCY_USD;
        if (u.contains("EUR") || u.contains("€")) return CURRENCY_EUR;
        return CURRENCY_TRY;
    }

    public static String getSymbol(String currency) {
        String norm = normalizeCurrency(currency);
        if (CURRENCY_USD.equals(norm)) return "$";
        if (CURRENCY_EUR.equals(norm)) return "€";
        return "₺";
    }

    public CompletableFuture<Boolean> refreshAsync(Runnable onSuccessUiCallback) {
        return CompletableFuture.supplyAsync(() -> {
            Double fetchedUsd = fetchRateAgainstTry("https://open.er-api.com/v6/latest/USD");
            Double fetchedEur = fetchRateAgainstTry("https://open.er-api.com/v6/latest/EUR");
            Double fetchedXauTry = fetchRateAgainstTry("https://open.er-api.com/v6/latest/XAU");

            if (fetchedUsd != null && fetchedUsd > 1.0 && fetchedEur != null && fetchedEur > 1.0) {
                this.usdToTry = round2(fetchedUsd);
                this.eurToTry = round2(fetchedEur);
                if (fetchedXauTry != null && fetchedXauTry > 1000.0) {
                    this.goldGramTry = round2(fetchedXauTry / 31.1034768);
                }
                this.liveOnline = true;
                this.statusLabel = "Canlı • " + DateTimeFormatter.ofPattern("HH:mm").format(LocalTime.now());
                if (config != null) {
                    config.saveRates(this.usdToTry, this.eurToTry, this.goldGramTry, this.statusLabel);
                }
                if (onSuccessUiCallback != null) {
                    javax.swing.SwingUtilities.invokeLater(onSuccessUiCallback);
                }
                return true;
            }
            this.liveOnline = false;
            this.statusLabel = "Önbellek (Çevrimdışı)";
            return false;
        });
    }

    private Double fetchRateAgainstTry(String urlStr) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(3500);
            conn.setReadTimeout(3500);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "Monetra/2.2");

            if (conn.getResponseCode() != 200) return null;

            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            Matcher m = Pattern.compile("\"TRY\"\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)").matcher(sb.toString());
            if (m.find()) {
                return Double.parseDouble(m.group(1));
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
