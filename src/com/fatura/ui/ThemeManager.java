package com.fatura.ui;

import java.awt.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Centralized Dual-Theme Singleton ('Midnight Glass' Dark Mode & 'Crystal Alabaster' Light Mode).
 * Delegates color token swaps to {@link Theme} and notifies registered UI listeners for instant hot-swapping.
 */
public final class ThemeManager {
    private static final ThemeManager INSTANCE = new ThemeManager();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<Runnable>();

    private ThemeManager() {
    }

    public static ThemeManager getInstance() {
        return INSTANCE;
    }

    public Theme.Mode getMode() {
        return Theme.getThemeMode();
    }

    public boolean isLightMode() {
        return Theme.isLightMode();
    }

    public boolean isDarkMode() {
        return !Theme.isLightMode();
    }

    public synchronized void setMode(Theme.Mode mode) {
        Theme.setThemeMode(mode);
        notifyListeners();
    }

    public synchronized void setModeFromString(String raw) {
        Theme.setThemeModeFromString(raw);
        notifyListeners();
    }

    public synchronized Theme.Mode toggleMode() {
        Theme.Mode next = Theme.toggleThemeMode();
        notifyListeners();
        return next;
    }

    public synchronized Theme.Mode toggleAndRepaint(Window window) {
        Theme.Mode next = toggleMode();
        if (window != null) {
            Theme.recursivelyRepaint(window);
        }
        return next;
    }

    public void addListener(Runnable listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    public void removeListener(Runnable listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void notifyListeners() {
        for (Runnable r : listeners) {
            try {
                r.run();
            } catch (Exception ignored) {
            }
        }
    }
}
