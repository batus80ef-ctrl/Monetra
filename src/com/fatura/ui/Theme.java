package com.fatura.ui;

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

public class Theme {
    // --- COLOR PALETTE (Dark Fintech + macOS Glass) ---
    public static final Color BG_DARK = new Color(0x0F, 0x17, 0x2A);          // #0F172A
    public static final Color TITLEBAR_BG = new Color(0x0A, 0x0E, 0x17);      // #0A0E17
    public static final Color CARD_BG = new Color(0x1E, 0x29, 0x3B);          // #1E293B
    public static final Color CARD_BORDER = new Color(0x33, 0x41, 0x55);      // #334155
    public static final Color GLASS_BORDER = new Color(0x26, 0x32, 0x48);     // #263248
    public static final Color CARD_HOVER = new Color(0x27, 0x37, 0x4E);       // #27374E
    public static final Color SIDEBAR_BG = new Color(0x09, 0x0D, 0x16);       // #090D16
    public static final Color SIDEBAR_HOVER = new Color(0x16, 0x1F, 0x30);    // #161F30
    public static final Color SIDEBAR_ACTIVE = new Color(0x1E, 0x29, 0x3B);   // #1E293B

    // macOS Elevated Popup / Dropdown Surfaces
    public static final Color POPUP_BG = new Color(0x16, 0x1E, 0x2E);         // #161E2E
    public static final Color POPUP_BORDER = new Color(0x2A, 0x36, 0x4F);     // #2A364F
    public static final Color POPUP_HOVER = new Color(0x22, 0x2D, 0x42);      // #222D42
    public static final Color MODAL_BG = new Color(0x14, 0x1C, 0x2B);         // #141C2B
    public static final Color DIM_OVERLAY = new Color(4, 7, 14, 173);         // rgba(4, 7, 14, 0.68)

    public static final Color PRIMARY_BLUE = new Color(0x38, 0xBD, 0xF8);     // #38BDF8
    public static final Color PRIMARY_BLUE_HOVER = new Color(0x02, 0x84, 0xC7);// #0284C7
    public static final Color ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);     // #10B981
    public static final Color ACCENT_WARNING = new Color(0xF5, 0x9E, 0x0B);   // #F59E0B
    public static final Color ACCENT_DANGER = new Color(0xEF, 0x44, 0x44);    // #EF4444
    public static final Color ACCENT_PURPLE = new Color(0x8B, 0x5C, 0xF6);    // #8B5CF6

    public static final Color TEXT_PRIMARY = new Color(0xF8, 0xFA, 0xFC);     // #F8FAFC
    public static final Color TEXT_SECONDARY = new Color(0x94, 0xA3, 0xB8);   // #94A3B8
    public static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);       // #64748B
    public static final Color INPUT_BG = new Color(0x0B, 0x13, 0x22);         // #0B1322
    public static final Color INPUT_BORDER = new Color(0x33, 0x41, 0x55);     // #334155

    // Badge backgrounds
    public static final Color BADGE_GREEN_BG = new Color(0x06, 0x4E, 0x3B);
    public static final Color BADGE_GREEN_FG = new Color(0x34, 0xD3, 0x99);
    public static final Color BADGE_BLUE_BG = new Color(0x0C, 0x32, 0x4D);
    public static final Color BADGE_BLUE_FG = new Color(0x38, 0xBD, 0xF8);
    public static final Color BADGE_AMBER_BG = new Color(0x45, 0x2A, 0x10);
    public static final Color BADGE_AMBER_FG = new Color(0xFB, 0xBF, 0x24);
    public static final Color BADGE_RED_BG = new Color(0x45, 0x1A, 0x1A);
    public static final Color BADGE_RED_FG = new Color(0xF8, 0x71, 0x71);

    // --- FONTS (Segoe UI -> Inter -> SansSerif fallback) ---
    public static final String FONT_FAMILY = resolveFontFamily();
    public static final Font FONT_TITLE = new Font(FONT_FAMILY, Font.BOLD, 24);
    public static final Font FONT_SUBTITLE = new Font(FONT_FAMILY, Font.BOLD, 16);
    public static final Font FONT_HEADER = new Font(FONT_FAMILY, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(FONT_FAMILY, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(FONT_FAMILY, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(FONT_FAMILY, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(FONT_FAMILY, Font.BOLD, 12);
    public static final Font FONT_KPI_NUMBER = new Font(FONT_FAMILY, Font.BOLD, 26);

    private static String resolveFontFamily() {
        try {
            String[] available = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
            Set<String> set = new HashSet<>(Arrays.asList(available));
            if (set.contains("Segoe UI")) return "Segoe UI";
            if (set.contains("Inter")) return "Inter";
        } catch (Throwable ignored) {}
        return Font.SANS_SERIF;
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
        UIManager.put("Table.selectionBackground", new ColorUIResource(new Color(0x1E, 0x3A, 0x5F)));
        UIManager.put("Table.selectionForeground", new ColorUIResource(TEXT_PRIMARY));
        UIManager.put("TableHeader.background", new ColorUIResource(BG_DARK));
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
