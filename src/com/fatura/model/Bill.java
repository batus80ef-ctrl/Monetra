package com.fatura.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class Bill {
    public static final String STATUS_PAID = "Ödendi";
    public static final String STATUS_PENDING = "Bekliyor";
    public static final String STATUS_OVERDUE = "Gecikti";
    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FLEXIBLE_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-M-d");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private Category category;
    private String title;
    private double amount;
    private LocalDate dueDate;
    private String status;
    private String description;

    public Bill() {
        this.id = generateShortId();
        this.category = Category.DIGER;
        this.title = "";
        this.amount = 0.0;
        this.dueDate = LocalDate.now();
        this.status = STATUS_PENDING;
        this.description = "";
    }

    public Bill(String id, Category category, String title, double amount, LocalDate dueDate, String status, String description) {
        this.id = (id == null || id.trim().isEmpty()) ? generateShortId() : id.trim();
        this.category = (category != null) ? category : Category.DIGER;
        this.title = (title != null) ? title.trim() : "";
        this.amount = amount;
        this.dueDate = (dueDate != null) ? dueDate : LocalDate.now();
        this.status = (status != null && status.equalsIgnoreCase(STATUS_PAID)) ? STATUS_PAID : STATUS_PENDING;
        this.description = (description != null) ? description.trim() : "";
    }

    private static String generateShortId() {
        return "FTR-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = (status != null && status.equalsIgnoreCase(STATUS_PAID)) ? STATUS_PAID : STATUS_PENDING;
    }

    public boolean isPaid() {
        return STATUS_PAID.equalsIgnoreCase(status);
    }

    public boolean isOverdue() {
        return !isPaid() && dueDate != null && dueDate.isBefore(LocalDate.now());
    }

    public String getEffectiveStatus() {
        return isOverdue() ? STATUS_OVERDUE : (isPaid() ? STATUS_PAID : STATUS_PENDING);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getFormattedDueDate() {
        return dueDate != null ? dueDate.format(DATE_FORMATTER) : "";
    }

    public String toCsvLine() {
        // ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(category.getDisplayName()),
                CsvCodec.escape(title),
                String.format(TR_LOCALE, "%.2f", amount),
                CsvCodec.escape(getFormattedDueDate()),
                CsvCodec.escape(status),
                CsvCodec.escape(description)
        );
    }

    public static LocalDate parseFlexibleDate(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            throw new IllegalArgumentException("Tarih boş olamaz.");
        }
        String trimmed = dateStr.trim();
        DateTimeFormatter[] formatters = {
                FLEXIBLE_DATE_FORMATTER,
                DateTimeFormatter.ofPattern("d.M.yyyy"),
                DateTimeFormatter.ofPattern("d/M/yyyy")
        };
        for (DateTimeFormatter fmt : formatters) {
            try {
                return LocalDate.parse(trimmed, fmt);
            } catch (Exception ignored) {}
        }
        return LocalDate.parse(trimmed, FLEXIBLE_DATE_FORMATTER);
    }

    public static double parseFlexibleAmount(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new NumberFormatException("Tutar boş");
        }
        String s = raw.trim().replace("₺", "").replace("TL", "").replace(" ", "");
        int lastDot = s.lastIndexOf('.');
        int lastComma = s.lastIndexOf(',');
        if (lastDot >= 0 && lastComma >= 0) {
            if (lastComma > lastDot) {
                s = s.replace(".", "").replace(",", ".");
            } else {
                s = s.replace(",", "");
            }
        } else if (lastComma >= 0) {
            s = s.replace(",", ".");
        }
        return Double.parseDouble(s);
    }

    public static Bill fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 6) {
            return null;
        }

        try {
            String id = parts[0].trim();
            Category cat = Category.fromString(parts[1]);
            String title = parts[2].trim();
            double amount = parseFlexibleAmount(parts[3]);
            LocalDate date = parseFlexibleDate(parts[4]);
            String rawStatus = parts[5].trim();
            String status = rawStatus.equalsIgnoreCase(STATUS_PAID) ? STATUS_PAID : STATUS_PENDING;
            String desc = parts.length > 6 ? parts[6].trim() : "";

            return new Bill(id, cat, title, amount, date, status, desc);
        } catch (Exception e) {
            System.err.println("CSV satırı ayrıştırılamadı: " + line + " -> " + e.getMessage());
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Bill bill = (Bill) o;
        return Objects.equals(id, bill.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
