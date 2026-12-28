package com.fatura.ui;

import com.fatura.analytics.Insight;
import com.fatura.ui.components.ModernScrollBarUI;
import com.fatura.ui.components.VisualKit;

import javax.swing.*;
import javax.swing.plaf.ColorUIResource;
import java.awt.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Dynamic Dual-Theme Palette Engine (DARK & LIGHT Apple/Stripe SaaS Modes).
 */
public class Theme {
    public enum Mode {
        DARK,
        LIGHT
    }

    private static volatile Mode currentMode = Mode.DARK;

    // --- DYNAMIC COLOR PALETTE (Updated live via setThemeMode) ---
    public static Color BG_DARK = new Color(0x0A, 0x0E, 0x1A);          // Dark #0A0E1A | Light #F8FAFC
    public static Color TITLEBAR_BG = new Color(0x0A, 0x0E, 0x17);      // Dark #0A0E17 | Light #FFFFFF
    public static Color CARD_BG = new Color(0x11, 0x18, 0x27);          // Dark #111827 | Light #FFFFFF
    public static Color CARD_BORDER = new Color(0x22, 0x30, 0x4A);      // Dark #22304A | Light #E2E8F0
    public static Color GLASS_BORDER = new Color(0x26, 0x32, 0x48);     // Dark #263248 | Light #CBD5E1
    public static Color CARD_HOVER = new Color(0x1F, 0x2D, 0x46);       // Dark #1F2D46 | Light #F1F5F9
    public static Color SIDEBAR_BG = new Color(0x09, 0x0D, 0x16);       // Dark #090D16 | Light #F8FAFC
    public static Color SIDEBAR_HOVER = new Color(0x16, 0x1F, 0x30);    // Dark #161F30 | Light #EEF2FF
    public static Color SIDEBAR_ACTIVE = new Color(0x1E, 0x29, 0x3B);   // Dark #1E293B | Light #EFF6FF
    public static Color SIDEBAR_BORDER = new Color(0x1B, 0x25, 0x3B);   // Dark #1B253B | Light #E2E8F0

    // Glass surface gradients & embedded surfaces
    public static Color GLASS_TOP = new Color(0x14, 0x1D, 0x32);
    public static Color GLASS_BOTTOM = new Color(0x0D, 0x14, 0x24);
    public static Color GLASS_HOVER_TOP = new Color(0x19, 0x25, 0x3F);
    public static Color SURFACE_SUB = new Color(0x0B, 0x11, 0x20);
    public static Color TRACK_BG = new Color(0x0A, 0x10, 0x1E);
    public static Color TRACK_BORDER = new Color(0x23, 0x31, 0x4B);
    public static Color TABLE_HEADER_BG = new Color(0x0B, 0x13, 0x22);
    public static Color TABLE_ALT_ROW = new Color(0x15, 0x1F, 0x32);
    public static Color TABLE_SELECT_BG = new Color(0x1E, 0x3A, 0x5F);
    public static Color CHROME_PILL_BG = new Color(0x16, 0x1E, 0x2E);

    // macOS Elevated Popup / Dropdown Surfaces
    public static Color POPUP_BG = new Color(0x16, 0x1E, 0x2E);         // Dark #161E2E | Light #FFFFFF
    public static Color POPUP_BORDER = new Color(0x2A, 0x36, 0x4F);     // Dark #2A364F | Light #CBD5E1
    public static Color POPUP_HOVER = new Color(0x22, 0x2D, 0x42);      // Dark #222D42 | Light #EFF6FF
    public static Color MODAL_BG = new Color(0x14, 0x1C, 0x2B);         // Dark #141C2B | Light #FFFFFF
    public static Color DIM_OVERLAY = new Color(4, 7, 14, 173);         // Dark rgba(4,7,14,0.68) | Light rgba(15,23,42,0.38)

    public static Color PRIMARY_BLUE = new Color(0x38, 0xBD, 0xF8);     // Dark #38BDF8 | Light #2563EB
    public static Color PRIMARY_BLUE_HOVER = new Color(0x02, 0x84, 0xC7);// Dark #0284C7 | Light #1D4ED8
    public static Color ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);     // #10B981
    public static Color ACCENT_WARNING = new Color(0xF5, 0x9E, 0x0B);   // #F59E0B
    public static Color ACCENT_DANGER = new Color(0xEF, 0x44, 0x44);    // #EF4444
    public static Color ACCENT_PURPLE = new Color(0x8B, 0x5C, 0xF6);    // #8B5CF6

    public static Color TEXT_PRIMARY = new Color(0xF8, 0xFA, 0xFC);     // Dark #F8FAFC | Light #0F172A
    public static Color TEXT_SECONDARY = new Color(0x94, 0xA3, 0xB8);   // Dark #94A3B8 | Light #334155
    public static Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);       // #64748B
    public static Color INPUT_BG = new Color(0x0B, 0x13, 0x22);         // Dark #0B1322 | Light #FFFFFF
    public static Color INPUT_BORDER = new Color(0x33, 0x41, 0x55);     // Dark #334155 | Light #CBD5E1

    // Badge backgrounds & foregrounds
    public static Color BADGE_GREEN_BG = new Color(0x06, 0x4E, 0x3B);
    public static Color BADGE_GREEN_FG = new Color(0x34, 0xD3, 0x99);
    public static Color BADGE_BLUE_BG = new Color(0x0C, 0x32, 0x4D);
    public static Color BADGE_BLUE_FG = new Color(0x38, 0xBD, 0xF8);
    public static Color BADGE_AMBER_BG = new Color(0x45, 0x2A, 0x10);
    public static Color BADGE_AMBER_FG = new Color(0xFB, 0xBF, 0x24);
    public static Color BADGE_RED_BG = new Color(0x45, 0x1A, 0x1A);
    public static Color BADGE_RED_FG = new Color(0xF8, 0x71, 0x71);

    // --- FONTS (Inter -> Plus Jakarta Sans -> Segoe UI Variable -> Segoe UI -> SansSerif) ---
    public static final String FONT_FAMILY = resolveFontFamily();
    public static final String FONT_FAMILY_SEMIBOLD = resolveSemiboldFontFamily();
    public static final Font FONT_TITLE = new Font(FONT_FAMILY_SEMIBOLD, Font.BOLD, 22);
    public static final Font FONT_SUBTITLE = new Font(FONT_FAMILY_SEMIBOLD, Font.BOLD, 15);
    public static final Font FONT_HEADER = new Font(FONT_FAMILY_SEMIBOLD, Font.BOLD, 13);
    public static final Font FONT_BODY = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_FAMILY_SEMIBOLD, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(FONT_FAMILY_SEMIBOLD, Font.BOLD, 12);
    public static final Font FONT_KPI_NUMBER = new Font(FONT_FAMILY, Font.BOLD, 28);

    static {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        setThemeMode(Mode.DARK);
    }

    public static Mode getThemeMode() {
        return currentMode;
    }

    public static boolean isLightMode() {
        return currentMode == Mode.LIGHT;
    }

    public static Mode toggleThemeMode() {
        Mode next = isLightMode() ? Mode.DARK : Mode.LIGHT;
        setThemeMode(next);
        return next;
    }

    public static void setThemeModeFromString(String raw) {
        setThemeMode("LIGHT".equalsIgnoreCase(raw) ? Mode.LIGHT : Mode.DARK);
    }

    public static synchronized void setThemeMode(Mode mode) {
        currentMode = (mode != null) ? mode : Mode.DARK;
        if (currentMode == Mode.LIGHT) {
            BG_DARK = new Color(0xF4, 0xF6, 0xFA);          // Clean Alabaster #F4F6FA
            TITLEBAR_BG = new Color(0xFA, 0xFB, 0xFD);      // Translucent White #FAFBFD
            CARD_BG = new Color(0xFF, 0xFF, 0xFF);          // Pure Elevated White #FFFFFF
            CARD_BORDER = new Color(15, 23, 42, 20);        // Subtle 8% border rgba(15,23,42,0.08)
            GLASS_BORDER = new Color(15, 23, 42, 20);       // Subtle 8% hairline
            CARD_HOVER = new Color(0xF1, 0xF5, 0xF9);
            SIDEBAR_BG = new Color(0xF8, 0xFA, 0xFC);
            SIDEBAR_HOVER = new Color(0xEE, 0xF2, 0xFF);
            SIDEBAR_ACTIVE = new Color(0xEF, 0xF6, 0xFF);
            SIDEBAR_BORDER = new Color(15, 23, 42, 18);

            GLASS_TOP = new Color(0xFF, 0xFF, 0xFF);
            GLASS_BOTTOM = new Color(0xFA, 0xFB, 0xFC);
            GLASS_HOVER_TOP = new Color(0xFF, 0xFF, 0xFF);
            SURFACE_SUB = new Color(0xF4, 0xF6, 0xFA);
            TRACK_BG = new Color(0xE2, 0xE8, 0xF0);
            TRACK_BORDER = new Color(15, 23, 42, 16);
            TABLE_HEADER_BG = new Color(0xF8, 0xFA, 0xFC);
            TABLE_ALT_ROW = new Color(0xFA, 0xFB, 0xFC);
            TABLE_SELECT_BG = new Color(0xEB, 0xF3, 0xFE);
            CHROME_PILL_BG = new Color(15, 23, 42, 10);

            POPUP_BG = new Color(0xFF, 0xFF, 0xFF);
            POPUP_BORDER = new Color(15, 23, 42, 24);
            POPUP_HOVER = new Color(0xEF, 0xF6, 0xFF);
            MODAL_BG = new Color(0xFF, 0xFF, 0xFF);
            DIM_OVERLAY = new Color(15, 23, 42, 95);

            PRIMARY_BLUE = new Color(0x25, 0x63, 0xEB);
            PRIMARY_BLUE_HOVER = new Color(0x1D, 0x4E, 0xD8);
            ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);
            ACCENT_WARNING = new Color(0xF5, 0x9E, 0x0B);
            ACCENT_DANGER = new Color(0xEF, 0x44, 0x44);
            ACCENT_PURPLE = new Color(0x8B, 0x5C, 0xF6);

            TEXT_PRIMARY = new Color(0x0F, 0x17, 0x2A);
            TEXT_SECONDARY = new Color(0x47, 0x55, 0x69);
            TEXT_MUTED = new Color(0x64, 0x74, 0x8B);
            INPUT_BG = new Color(0xFF, 0xFF, 0xFF);
            INPUT_BORDER = new Color(15, 23, 42, 26);

            BADGE_GREEN_BG = new Color(0xEC, 0xFD, 0xF5);
            BADGE_GREEN_FG = new Color(0x05, 0x96, 0x69);
            BADGE_BLUE_BG = new Color(0xEF, 0xF6, 0xFF);
            BADGE_BLUE_FG = new Color(0x25, 0x63, 0xEB);
            BADGE_AMBER_BG = new Color(0xFF, 0xFB, 0xEB);
            BADGE_AMBER_FG = new Color(0xD9, 0x77, 0x06);
            BADGE_RED_BG = new Color(0xFE, 0xF2, 0xF2);
            BADGE_RED_FG = new Color(0xDC, 0x26, 0x26);
        } else {
            BG_DARK = new Color(0x09, 0x0D, 0x16);          // Deep Obsidian Canvas #090D16
            TITLEBAR_BG = new Color(0x0A, 0x0E, 0x17);
            CARD_BG = new Color(0x11, 0x18, 0x27);          // Elevated Matte Slate #111827
            CARD_BORDER = new Color(255, 255, 255, 15);     // Nearly invisible rgba(255,255,255,0.06)
            GLASS_BORDER = new Color(255, 255, 255, 15);
            CARD_HOVER = new Color(0x17, 0x20, 0x33);
            SIDEBAR_BG = new Color(0x09, 0x0D, 0x16);
            SIDEBAR_HOVER = new Color(255, 255, 255, 12);
            SIDEBAR_ACTIVE = new Color(0x16, 0x20, 0x33);
            SIDEBAR_BORDER = new Color(255, 255, 255, 14);

            GLASS_TOP = new Color(0x13, 0x1B, 0x2C);
            GLASS_BOTTOM = new Color(0x0E, 0x14, 0x22);
            GLASS_HOVER_TOP = new Color(0x17, 0x21, 0x36);
            SURFACE_SUB = new Color(0x0D, 0x13, 0x20);
            TRACK_BG = new Color(255, 255, 255, 14);
            TRACK_BORDER = new Color(255, 255, 255, 12);
            TABLE_HEADER_BG = new Color(0x0D, 0x13, 0x21);
            TABLE_ALT_ROW = new Color(0x13, 0x1B, 0x2B);
            TABLE_SELECT_BG = new Color(56, 189, 248, 30);
            CHROME_PILL_BG = new Color(255, 255, 255, 10);

            POPUP_BG = new Color(0x15, 0x1D, 0x2E);
            POPUP_BORDER = new Color(255, 255, 255, 22);
            POPUP_HOVER = new Color(255, 255, 255, 18);
            MODAL_BG = new Color(0x11, 0x18, 0x27);
            DIM_OVERLAY = new Color(4, 7, 14, 178);

            PRIMARY_BLUE = new Color(0x38, 0xBD, 0xF8);
            PRIMARY_BLUE_HOVER = new Color(0x02, 0x84, 0xC7);
            ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);
            ACCENT_WARNING = new Color(0xF5, 0x9E, 0x0B);
            ACCENT_DANGER = new Color(0xEF, 0x44, 0x44);
            ACCENT_PURPLE = new Color(0x8B, 0x5C, 0xF6);

            TEXT_PRIMARY = new Color(0xF8, 0xFA, 0xFC);
            TEXT_SECONDARY = new Color(0x94, 0xA3, 0xB8);
            TEXT_MUTED = new Color(0x64, 0x74, 0x8B);
            INPUT_BG = new Color(0x0B, 0x11, 0x1E);
            INPUT_BORDER = new Color(255, 255, 255, 20);

            BADGE_GREEN_BG = new Color(0x06, 0x4E, 0x3B);
            BADGE_GREEN_FG = new Color(0x34, 0xD3, 0x99);
            BADGE_BLUE_BG = new Color(0x0C, 0x32, 0x4D);
            BADGE_BLUE_FG = new Color(0x38, 0xBD, 0xF8);
            BADGE_AMBER_BG = new Color(0x45, 0x2A, 0x10);
            BADGE_AMBER_FG = new Color(0xFB, 0xBF, 0x24);
            BADGE_RED_BG = new Color(0x45, 0x1A, 0x1A);
            BADGE_RED_FG = new Color(0xF8, 0x71, 0x71);
        }
    }

    public static Color getSeverityBgTint(Insight.Severity sev) {
        if (sev == null) return CARD_BG;
        if (isLightMode()) {
            switch (sev) {
                case DANGER: return new Color(0xFE, 0xF2, 0xF2);
                case WARNING: return new Color(0xFF, 0xFB, 0xEB);
                case SUCCESS: return new Color(0xEC, 0xFD, 0xF5);
                case INFO:
                default: return new Color(0xEF, 0xF6, 0xFF);
            }
        }
        return sev.getBgTint();
    }

    public static Color getSeverityBorder(Insight.Severity sev) {
        if (sev == null) return CARD_BORDER;
        if (isLightMode()) {
            switch (sev) {
                case DANGER: return new Color(0xFE, 0xCA, 0xCA);
                case WARNING: return new Color(0xFD, 0xE6, 0x8A);
                case SUCCESS: return new Color(0xA7, 0xF3, 0xD0);
                case INFO:
                default: return new Color(0xBF, 0xDB, 0xFE);
            }
        }
        return VisualKit.withAlpha(sev.getAccentColor(), 58);
    }

    private static String resolveFontFamily() {
        try {
            String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            Set<String> set = new HashSet<>(Arrays.asList(available));
            if (set.contains("Inter")) return "Inter";
            if (set.contains("Plus Jakarta Sans")) return "Plus Jakarta Sans";
            if (set.contains("Segoe UI Variable Text")) return "Segoe UI Variable Text";
            if (set.contains("Segoe UI")) return "Segoe UI";
        } catch (Throwable ignored) {}
        return Font.SANS_SERIF;
    }

    private static String resolveSemiboldFontFamily() {
        try {
            String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            Set<String> set = new HashSet<>(Arrays.asList(available));
            if (set.contains("Inter")) return "Inter";
            if (set.contains("Plus Jakarta Sans")) return "Plus Jakarta Sans";
            if (set.contains("Segoe UI Variable Text Semibold")) return "Segoe UI Variable Text Semibold";
            if (set.contains("Segoe UI Semibold")) return "Segoe UI Semibold";
            if (set.contains("Segoe UI Variable Text")) return "Segoe UI Variable Text";
            if (set.contains("Segoe UI")) return "Segoe UI";
        } catch (Throwable ignored) {}
        return FONT_FAMILY;
    }

    // --- FORMATTERS (Standardized tr-TR) ---
    public static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private static final DecimalFormat CURRENCY_FORMAT;
    private static final DecimalFormat PERCENT_FORMAT;

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(TR_LOCALE);
        symbols.setGroupingSeparator('.');
        symbols.setDecimalSeparator(',');
        CURRENCY_FORMAT = new DecimalFormat("#,##0.00 ₺", symbols);
        PERCENT_FORMAT = new DecimalFormat("'%'#,##0.0", symbols);
    }

    private static volatile boolean privacyMode = false;

    public static boolean isPrivacyMode() {
        return privacyMode;
    }

    public static void setPrivacyMode(boolean privacy) {
        privacyMode = privacy;
    }

    public static boolean togglePrivacyMode() {
        privacyMode = !privacyMode;
        return privacyMode;
    }

    public static synchronized String formatCurrency(double amount) {
        return CURRENCY_FORMAT.format(amount);
    }

    public static synchronized String displayCurrency(double amount) {
        return privacyMode ? "••••• ₺" : CURRENCY_FORMAT.format(amount);
    }

    public static synchronized String formatPercent(double percent) {
        return PERCENT_FORMAT.format(percent);
    }

    public static synchronized String formatSignedPercent(double percent) {
        String abs = PERCENT_FORMAT.format(Math.abs(percent));
        if (percent > 0) return "+" + abs;
        if (percent < 0) return "-" + abs;
        return abs;
    }

    public static void setupAntiAliasing(Graphics g) {
        if (g instanceof Graphics2D) {
            VisualKit.applyQualityHints((Graphics2D) g);
        }
    }

    public static void recursivelyRepaint(Component root) {
        if (root == null) return;
        root.invalidate();
        if (root instanceof JComponent) {
            ((JComponent) root).revalidate();
        }
        root.repaint();
        if (root instanceof Container) {
            for (Component child : ((Container) root).getComponents()) {
                recursivelyRepaint(child);
            }
        }
    }

    public static void applyGlobalTheme() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}

        UIManager.put("ScrollBarUI", ModernScrollBarUI.class.getName());
        UIManager.put("Panel.background", new ColorUIResource(BG_DARK));
        UIManager.put("Label.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BODY_BOLD);
        UIManager.put("TextField.background", new ColorUIResource(INPUT_BG));
        UIManager.put("TextField.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("TextField.caretForeground", new ColorUIResource(PRIMARY_BLUE));
        UIManager.put("ComboBox.background", new ColorUIResource(INPUT_BG));
        UIManager.put("ComboBox.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("ComboBox.selectionBackground", new ColorUIResource(POPUP_HOVER));
        UIManager.put("ComboBox.selectionForeground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("List.background", new ColorUIResource(POPUP_BG));
        UIManager.put("List.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("List.selectionBackground", new ColorUIResource(POPUP_HOVER));
        UIManager.put("List.selectionForeground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("PopupMenu.background", new ColorUIResource(POPUP_BG));
        UIManager.put("PopupMenu.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(POPUP_BORDER, 1));
        UIManager.put("MenuItem.background", new ColorUIResource(POPUP_BG));
        UIManager.put("MenuItem.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("MenuItem.selectionBackground", new ColorUIResource(POPUP_HOVER));
        UIManager.put("MenuItem.selectionForeground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("Separator.foreground", new ColorUIResource(POPUP_BORDER));
        UIManager.put("Table.background", new ColorUIResource(CARD_BG));
        UIManager.put("Table.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("Table.selectionBackground", new ColorUIResource(TABLE_SELECT_BG));
        UIManager.put("Table.selectionForeground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("TableHeader.background", new ColorUIResource(TABLE_HEADER_BG));
        UIManager.put("TableHeader.foreground", new ColorUIResource(TEXT_SECONDARY));
        UIManager.put("TableHeader.font", FONT_HEADER);
        UIManager.put("ScrollPane.background", new ColorUIResource(BG_DARK));
        UIManager.put("ScrollBar.background", new ColorUIResource(BG_DARK));
        UIManager.put("ScrollBar.thumb", new ColorUIResource(CARD_BORDER));
        UIManager.put("ToolTip.background", new ColorUIResource(POPUP_BG));
        UIManager.put("ToolTip.foreground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(POPUP_BORDER, 1));
        UIManager.put("ToolTip.font", FONT_SMALL_BOLD);
    }
}
