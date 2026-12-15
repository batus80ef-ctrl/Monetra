package com.fatura.storage;

import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;

/**
 * Persistent application preferences, window bounds, cached FX rates,
 * onboarding flag, and SHA-256 salted PIN lock stored in config.properties.
 */
public class AppConfig {
    private static final String CONFIG_FILE = "config.properties";

    private final File configFile;
    private final Properties props = new Properties();

    public AppConfig(File baseDir) {
        File dir = (baseDir != null) ? baseDir : new File(".");
        this.configFile = new File(dir, CONFIG_FILE);
        load();
    }

    public synchronized void load() {
        props.clear();
        if (!configFile.exists()) return;
        try (Reader r = new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8)) {
            props.load(r);
        } catch (IOException ignored) {}
    }

    public synchronized void save() {
        File parent = configFile.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File tmp = new File(parent, CONFIG_FILE + ".tmp");
        try (Writer w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
            props.store(w, "Monetra Application Configuration");
        } catch (IOException e) {
            return;
        }
        try {
            Files.move(tmp.toPath(), configFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            try {
                Files.move(tmp.toPath(), configFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }
    }

    public synchronized boolean isOnboardingDone() {
        return Boolean.parseBoolean(props.getProperty("onboarding_done", "false"));
    }

    public synchronized void setOnboardingDone(boolean done) {
        props.setProperty("onboarding_done", String.valueOf(done));
        save();
    }

    public synchronized String getThemeMode() {
        return props.getProperty("ui.theme", "DARK");
    }

    public synchronized void setThemeMode(String mode) {
        props.setProperty("ui.theme", "LIGHT".equalsIgnoreCase(mode) ? "LIGHT" : "DARK");
        save();
    }

    public synchronized boolean configExists() {
        return configFile.exists();
    }

    // --- Window Bounds Persistence ---

    public synchronized Rectangle getSavedWindowBounds() {
        try {
            int x = Integer.parseInt(props.getProperty("window.x"));
            int y = Integer.parseInt(props.getProperty("window.y"));
            int w = Integer.parseInt(props.getProperty("window.width"));
            int h = Integer.parseInt(props.getProperty("window.height"));
            if (w >= 960 && h >= 620) {
                return new Rectangle(x, y, w, h);
            }
        } catch (Exception ignored) {}
        return null;
    }

    public synchronized void saveWindowBounds(Rectangle bounds) {
        if (bounds == null || bounds.width < 960 || bounds.height < 620) return;
        props.setProperty("window.x", String.valueOf(bounds.x));
        props.setProperty("window.y", String.valueOf(bounds.y));
        props.setProperty("window.width", String.valueOf(bounds.width));
        props.setProperty("window.height", String.valueOf(bounds.height));
        save();
    }

    // --- Cached FX Rates ---

    public synchronized double getCachedUsdRate() {
        try {
            double v = Double.parseDouble(props.getProperty("rate.usd", "34.80"));
            return v > 1.0 ? v : 34.80;
        } catch (Exception e) {
            return 34.80;
        }
    }

    public synchronized double getCachedEurRate() {
        try {
            double v = Double.parseDouble(props.getProperty("rate.eur", "37.40"));
            return v > 1.0 ? v : 37.40;
        } catch (Exception e) {
            return 37.40;
        }
    }

    public synchronized double getCachedGoldGramRate() {
        try {
            double v = Double.parseDouble(props.getProperty("rate.gold", "2985.00"));
            return v > 100.0 ? v : 2985.00;
        } catch (Exception e) {
            return 2985.00;
        }
    }

    public synchronized String getRateUpdatedTimestamp() {
        return props.getProperty("rate.updated", "Önbellek");
    }

    public synchronized void saveRates(double usdTry, double eurTry, double goldGramTry, String updatedLabel) {
        props.setProperty("rate.usd", String.valueOf(usdTry));
        props.setProperty("rate.eur", String.valueOf(eurTry));
        props.setProperty("rate.gold", String.valueOf(goldGramTry));
        props.setProperty("rate.updated", updatedLabel != null ? updatedLabel : "");
        save();
    }

    // --- Salted SHA-256 PIN Lock ---

    public synchronized String getPinSalt() {
        return props.getProperty("pin.salt", "");
    }

    public synchronized boolean isMinimizeToTray() {
        return "true".equalsIgnoreCase(props.getProperty("tray.minimize", "true"));
    }

    public synchronized void setMinimizeToTray(boolean enabled) {
        props.setProperty("tray.minimize", String.valueOf(enabled));
        save();
    }

    public synchronized boolean hasPin() {
        String hash = props.getProperty("pin.hash", "");
        String salt = props.getProperty("pin.salt", "");
        return !hash.isEmpty() && !salt.isEmpty();
    }

    public synchronized void setPin(String pin) {
        if (pin == null || pin.trim().isEmpty()) {
            props.remove("pin.salt");
            props.remove("pin.hash");
            save();
            return;
        }
        byte[] saltBytes = new byte[16];
        new SecureRandom().nextBytes(saltBytes);
        String saltB64 = Base64.getEncoder().encodeToString(saltBytes);
        String hashB64 = hashPin(saltB64, pin.trim());
        props.setProperty("pin.salt", saltB64);
        props.setProperty("pin.hash", hashB64);
        save();
    }

    public synchronized boolean verifyPin(String candidate) {
        if (!hasPin()) return true;
        if (candidate == null) return false;
        String salt = props.getProperty("pin.salt", "");
        String expected = props.getProperty("pin.hash", "");
        String actual = hashPin(salt, candidate.trim());
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String hashPin(String saltB64, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(saltB64.getBytes(StandardCharsets.UTF_8));
            md.update((byte) ':');
            byte[] digest = md.digest(pin.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(digest);
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 unavailable", e);
        }
    }
}
