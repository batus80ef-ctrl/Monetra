package com.fatura.model;

import java.util.Locale;
import java.util.Objects;

public class BudgetLimit {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private Category category;
    private double monthlyLimit;

    public BudgetLimit() {
        this.category = Category.DIGER;
        this.monthlyLimit = 0.0;
    }

    public BudgetLimit(Category category, double monthlyLimit) {
        this.category = (category != null) ? category : Category.DIGER;
        this.monthlyLimit = Math.max(0.0, monthlyLimit);
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public double getMonthlyLimit() {
        return monthlyLimit;
    }

    public void setMonthlyLimit(double monthlyLimit) {
        this.monthlyLimit = Math.max(0.0, monthlyLimit);
    }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(category.getDisplayName()),
                String.format(TR_LOCALE, "%.2f", monthlyLimit)
        );
    }

    public static BudgetLimit fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 2) {
            return null;
        }
        try {
            Category cat = Category.fromString(parts[0].trim());
            double limit = Bill.parseFlexibleAmount(parts[1]);
            return new BudgetLimit(cat, limit);
        } catch (Exception e) {
            System.err.println("Bütçe satırı ayrıştırılamadı: " + line + " -> " + e.getMessage());
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BudgetLimit that = (BudgetLimit) o;
        return category == that.category;
    }

    @Override
    public int hashCode() {
        return Objects.hash(category);
    }
}
