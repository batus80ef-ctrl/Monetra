package com.fatura.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * Savings goal persisted in hedefler.csv (ID;HedefAdi;HedefTutar;BirikenTutar;HedefTarih).
 */
public class SavingsGoal {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private String name;
    private double targetAmount;
    private double savedAmount;
    private LocalDate targetDate;

    public SavingsGoal(String id, String name, double targetAmount, double savedAmount, LocalDate targetDate) {
        this.id = (id == null || id.trim().isEmpty())
                ? "HDF-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.name = (name != null) ? name.trim() : "Birikim Hedefi";
        this.targetAmount = Math.max(1.0, targetAmount);
        this.savedAmount = Math.max(0.0, savedAmount);
        this.targetDate = (targetDate != null) ? targetDate : LocalDate.now().plusMonths(6);
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name != null ? name.trim() : this.name; }
    public double getTargetAmount() { return targetAmount; }
    public void setTargetAmount(double targetAmount) { this.targetAmount = Math.max(1.0, targetAmount); }
    public double getSavedAmount() { return savedAmount; }
    public void setSavedAmount(double savedAmount) { this.savedAmount = Math.max(0.0, savedAmount); }
    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }

    public double getRemainingAmount() {
        return Math.max(0.0, targetAmount - savedAmount);
    }

    public double getCompletionPercent() {
        return targetAmount > 0 ? Math.min(100.0, (savedAmount / targetAmount) * 100.0) : 0.0;
    }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(name),
                String.format(TR_LOCALE, "%.2f", targetAmount),
                String.format(TR_LOCALE, "%.2f", savedAmount),
                CsvCodec.escape(targetDate.format(Bill.DATE_FORMATTER))
        );
    }

    public static SavingsGoal fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 4) return null;
        try {
            String id = parts[0].trim();
            String name = parts[1].trim();
            double target = Bill.parseFlexibleAmount(parts[2]);
            double saved = Bill.parseFlexibleAmount(parts[3]);
            LocalDate dt = (parts.length > 4 && !parts[4].trim().isEmpty())
                    ? Bill.parseFlexibleDate(parts[4])
                    : LocalDate.now().plusMonths(6);
            return new SavingsGoal(id, name, target, saved, dt);
        } catch (Exception e) {
            return null;
        }
    }
}
