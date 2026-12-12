package com.fatura.analytics;

import com.fatura.model.Category;
import java.awt.Color;

public class Insight {
    public enum Severity {
        DANGER(new Color(0xEF, 0x44, 0x44), new Color(0x45, 0x1A, 0x1A)),     // Red
        WARNING(new Color(0xF5, 0x9E, 0x0B), new Color(0x45, 0x2A, 0x10)),    // Orange/Amber
        INFO(new Color(0x38, 0xBD, 0xF8), new Color(0x0C, 0x32, 0x4D)),       // Blue
        SUCCESS(new Color(0x10, 0xB9, 0x81), new Color(0x0F, 0x3B, 0x28));    // Green

        private final Color accentColor;
        private final Color bgTint;

        Severity(Color accentColor, Color bgTint) {
            this.accentColor = accentColor;
            this.bgTint = bgTint;
        }

        public Color getAccentColor() {
            return accentColor;
        }

        public Color getBgTint() {
            return bgTint;
        }
    }

    public enum Type {
        ANOMALY("Anomali Tespiti"),
        BUDGET_EXCEEDED("Bütçe Aşımı"),
        BUDGET_WARNING("Bütçe Uyarısı"),
        SAVINGS_TIP("Tasarruf Fırsatı"),
        FORECAST("Gelecek Tahmini");

        private final String label;

        Type(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private final Type type;
    private final Severity severity;
    private final String title;
    private final String message;
    private final Category category;

    public Insight(Type type, Severity severity, String title, String message, Category category) {
        this.type = type;
        this.severity = severity;
        this.title = title;
        this.message = message;
        this.category = category;
    }

    public Type getType() {
        return type;
    }

    public Severity getSeverity() {
        return severity;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public Category getCategory() {
        return category;
    }
}
