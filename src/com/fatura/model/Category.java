package com.fatura.model;

import java.awt.Color;

public enum Category {
    ELEKTRIK("Elektrik", new Color(0xEA, 0xB3, 0x08), false),   // #EAB308
    SU("Su", new Color(0x06, 0xB6, 0xD4), false),                // #06B6D4
    DOGALGAZ("Doğalgaz", new Color(0xF9, 0x73, 0x16), false),    // #F97316
    INTERNET("İnternet", new Color(0x3B, 0x82, 0xF6), true),     // #3B82F6
    TELEFON("Telefon", new Color(0x8B, 0x5C, 0xF6), true),       // #8B5CF6
    KIRA("Kira", new Color(0xEC, 0x48, 0x99), true),             // #EC4899
    DIGER("Diğer", new Color(0x10, 0xB9, 0x81), false);          // #10B981

    private final String displayName;
    private final Color color;
    private final boolean fixedCost;

    Category(String displayName, Color color, boolean fixedCost) {
        this.displayName = displayName;
        this.color = color;
        this.fixedCost = fixedCost;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Color getColor() {
        return color;
    }

    public boolean isFixedCost() {
        return fixedCost;
    }

    @Override
    public String toString() {
        return displayName;
    }

    public static Category fromString(String text) {
        if (text == null || text.trim().isEmpty()) {
            return DIGER;
        }
        String clean = text.trim();
        for (Category c : values()) {
            if (c.displayName.equalsIgnoreCase(clean) || c.name().equalsIgnoreCase(clean)) {
                return c;
            }
        }
        String lower = clean.toLowerCase(java.util.Locale.forLanguageTag("tr"));
        if (lower.contains("elektrik")) return ELEKTRIK;
        if (lower.contains("su")) return SU;
        if (lower.contains("doğal") || lower.contains("dogal") || lower.contains("gaz")) return DOGALGAZ;
        if (lower.contains("internet")) return INTERNET;
        if (lower.contains("telefon") || lower.contains("tel") || lower.contains("gsm")) return TELEFON;
        if (lower.contains("kira")) return KIRA;
        return DIGER;
    }
}
