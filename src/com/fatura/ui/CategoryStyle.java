package com.fatura.ui;

import com.fatura.model.Category;
import com.fatura.ui.components.VisualKit;

import java.awt.Color;
import java.util.EnumMap;
import java.util.Map;

/**
 * Single authoritative source of truth for fixed Category color tokens
 * shared identically across DonutChartPanel slices/legend, BudgetPanel cards,
 * VectorIcons glass badges, ModernTable cells, and SankeyFlowPanel ribbons.
 */
public final class CategoryStyle {
    private static final Map<Category, Color> FIXED_COLORS = new EnumMap<Category, Color>(Category.class);

    static {
        FIXED_COLORS.put(Category.ELEKTRIK, new Color(0xEA, 0xB3, 0x08)); // #EAB308 Amber Gold
        FIXED_COLORS.put(Category.SU,       new Color(0x06, 0xB6, 0xD4)); // #06B6D4 Cyan
        FIXED_COLORS.put(Category.DOGALGAZ, new Color(0xF9, 0x73, 0x16)); // #F97316 Vivid Orange
        FIXED_COLORS.put(Category.INTERNET, new Color(0x3B, 0x82, 0xF6)); // #3B82F6 Royal Blue
        FIXED_COLORS.put(Category.TELEFON,  new Color(0x8B, 0x5C, 0xF6)); // #8B5CF6 Violet
        FIXED_COLORS.put(Category.KIRA,     new Color(0xEC, 0x48, 0x99)); // #EC4899 Magenta
        FIXED_COLORS.put(Category.DIGER,    new Color(0x10, 0xB9, 0x81)); // #10B981 Emerald
    }

    private CategoryStyle() {
    }

    public static Color colorFor(Category category) {
        if (category == null) {
            return FIXED_COLORS.get(Category.DIGER);
        }
        Color c = FIXED_COLORS.get(category);
        return (c != null) ? c : category.getColor();
    }

    public static Color tintFor(Category category, int alpha) {
        return VisualKit.withAlpha(colorFor(category), alpha);
    }
}
