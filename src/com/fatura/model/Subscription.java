package com.fatura.model;

import java.util.Locale;
import java.util.UUID;

/**
 * Recurring subscription & installment tracker persisted in abonelikler.csv.
 */
public class Subscription {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private Category category;
    private String title;
    private double amount;
    private int dayOfMonth;
    private String paymentMethod;
    private boolean active;
    private int paidInstallments;
    private int totalInstallments; // 0 = ongoing subscription

    public Subscription(String id, Category category, String title, double amount, int dayOfMonth,
                        String paymentMethod, boolean active, int paidInstallments, int totalInstallments) {
        this.id = (id == null || id.trim().isEmpty())
                ? "ABN-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.category = (category != null) ? category : Category.DIGER;
        this.title = (title != null) ? title.trim() : "";
        this.amount = Math.max(0.0, amount);
        this.dayOfMonth = Math.max(1, Math.min(31, dayOfMonth));
        this.paymentMethod = Bill.normalizePaymentMethod(paymentMethod);
        this.active = active;
        this.totalInstallments = Math.max(0, totalInstallments);
        this.paidInstallments = (this.totalInstallments > 0)
                ? Math.max(0, Math.min(this.totalInstallments, paidInstallments))
                : 0;
    }

    public String getId() { return id; }
    public Category getCategory() { return category; }
    public String getTitle() { return title; }
    public double getAmount() { return amount; }
    public int getDayOfMonth() { return dayOfMonth; }
    public String getPaymentMethod() { return paymentMethod; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getPaidInstallments() { return paidInstallments; }
    public void setPaidInstallments(int paid) {
        this.paidInstallments = (totalInstallments > 0) ? Math.max(0, Math.min(totalInstallments, paid)) : 0;
    }
    public int getTotalInstallments() { return totalInstallments; }

    public boolean isInstallmentFinished() {
        return totalInstallments > 0 && paidInstallments >= totalInstallments;
    }

    public String getInstallmentLabel() {
        if (totalInstallments <= 0) return "Süresiz";
        return paidInstallments + "/" + totalInstallments + " Taksit";
    }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(category.getDisplayName()),
                CsvCodec.escape(title),
                String.format(TR_LOCALE, "%.2f", amount),
                String.valueOf(dayOfMonth),
                CsvCodec.escape(paymentMethod),
                active ? "Aktif" : "Pasif",
                String.valueOf(paidInstallments),
                String.valueOf(totalInstallments)
        );
    }

    public static Subscription fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 5) return null;
        try {
            String id = parts[0].trim();
            Category cat = Category.fromString(parts[1]);
            String title = parts[2].trim();
            double amt = Bill.parseFlexibleAmount(parts[3]);
            int day = Integer.parseInt(parts[4].trim());
            String pm = parts.length > 5 ? parts[5].trim() : Bill.PAYMENT_AUTO;
            boolean active = parts.length <= 6 || !parts[6].trim().equalsIgnoreCase("Pasif");
            int paid = parts.length > 7 ? Integer.parseInt(parts[7].trim()) : 0;
            int total = parts.length > 8 ? Integer.parseInt(parts[8].trim()) : 0;
            return new Subscription(id, cat, title, amt, day, pm, active, paid, total);
        } catch (Exception e) {
            return null;
        }
    }
}
