package com.fatura.model;

import com.fatura.storage.ExchangeRateService;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class Bill {
    public static final String STATUS_PAID = "Ödendi";
    public static final String STATUS_PENDING = "Bekliyor";
    public static final String STATUS_OVERDUE = "Gecikti";

    public static final String PAYMENT_AUTO = "Otomatik Talimat";
    public static final String PAYMENT_CARD = "Kredi Kartı";
    public static final String PAYMENT_BANK = "Banka Havalesi";
    public static final String PAYMENT_CASH = "Nakit";
    public static final String[] PAYMENT_METHODS = {
            PAYMENT_AUTO, PAYMENT_CARD, PAYMENT_BANK, PAYMENT_CASH
    };

    public static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FLEXIBLE_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-M-d");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private Category category;
    private String title;
    private double amount;          // User's own effective TRY (₺) share
    private LocalDate dueDate;
    private String status;
    private String description;
    private String paymentMethod;
    private double consumptionAmount; // kWh (Elektrik) or m3 (Dogalgaz / Su)
    private String currency;          // TRY, USD, EUR
    private double originalAmount;    // Native currency total before currency conversion
    private String accountId;         // Linked WalletAccount ID (empty if unassigned)
    private String receiptPath;       // Relative path under dekontlar/ (empty if none)
    private int splitCount;           // 1..4 shared bill divider

    public Bill() {
        this.id = generateShortId();
        this.category = Category.DIGER;
        this.title = "";
        this.amount = 0.0;
        this.dueDate = LocalDate.now();
        this.status = STATUS_PENDING;
        this.description = "";
        this.paymentMethod = PAYMENT_CARD;
        this.consumptionAmount = 0.0;
        this.currency = ExchangeRateService.CURRENCY_TRY;
        this.originalAmount = 0.0;
        this.accountId = "";
        this.receiptPath = "";
        this.splitCount = 1;
    }

    public Bill(String id, Category category, String title, double amount, LocalDate dueDate, String status, String description) {
        this(id, category, title, amount, dueDate, status, description, PAYMENT_BANK, 0.0);
    }

    public Bill(String id, Category category, String title, double amount, LocalDate dueDate,
                String status, String description, String paymentMethod, double consumptionAmount) {
        this(id, category, title, amount, dueDate, status, description, paymentMethod, consumptionAmount,
                ExchangeRateService.CURRENCY_TRY, amount, "", "", 1);
    }

    public Bill(String id, Category category, String title, double amountTry, LocalDate dueDate,
                String status, String description, String paymentMethod, double consumptionAmount,
                String currency, double originalAmount, String accountId, String receiptPath) {
        this(id, category, title, amountTry, dueDate, status, description, paymentMethod, consumptionAmount,
                currency, originalAmount, accountId, receiptPath, 1);
    }

    public Bill(String id, Category category, String title, double amountTry, LocalDate dueDate,
                String status, String description, String paymentMethod, double consumptionAmount,
                String currency, double originalAmount, String accountId, String receiptPath, int splitCount) {
        this.id = (id == null || id.trim().isEmpty()) ? generateShortId() : id.trim();
        this.category = (category != null) ? category : Category.DIGER;
        this.title = (title != null) ? title.trim() : "";
        this.amount = amountTry;
        this.dueDate = (dueDate != null) ? dueDate : LocalDate.now();
        this.status = (status != null && status.equalsIgnoreCase(STATUS_PAID)) ? STATUS_PAID : STATUS_PENDING;
        this.description = (description != null) ? description.trim() : "";
        this.paymentMethod = normalizePaymentMethod(paymentMethod);
        this.consumptionAmount = Math.max(0.0, consumptionAmount);
        this.currency = ExchangeRateService.normalizeCurrency(currency);
        this.originalAmount = (originalAmount > 0) ? originalAmount : amountTry;
        this.accountId = (accountId != null) ? accountId.trim() : "";
        this.receiptPath = (receiptPath != null) ? receiptPath.trim() : "";
        this.splitCount = Math.max(1, Math.min(4, splitCount));
    }

    public Bill copy() {
        return new Bill(id, category, title, amount, dueDate, status, description,
                paymentMethod, consumptionAmount, currency, originalAmount, accountId, receiptPath, splitCount);
    }

    public static String normalizePaymentMethod(String method) {
        if (method == null || method.trim().isEmpty()) {
            return PAYMENT_BANK;
        }
        String clean = method.trim();
        for (String pm : PAYMENT_METHODS) {
            if (pm.equalsIgnoreCase(clean)) {
                return pm;
            }
        }
        String lower = clean.toLowerCase(TR_LOCALE);
        if (lower.contains("otomatik") || lower.contains("talimat")) return PAYMENT_AUTO;
        if (lower.contains("kart") || lower.contains("kredi")) return PAYMENT_CARD;
        if (lower.contains("nakit")) return PAYMENT_CASH;
        return PAYMENT_BANK;
    }

    public static String getConsumptionUnit(Category cat) {
        if (cat == Category.ELEKTRIK) return "kWh";
        if (cat == Category.DOGALGAZ || cat == Category.SU) return "m³";
        return "";
    }

    public static boolean supportsConsumption(Category cat) {
        return cat == Category.ELEKTRIK || cat == Category.DOGALGAZ || cat == Category.SU;
    }

    private static String generateShortId() {
        return "FTR-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) {
        this.status = (status != null && status.equalsIgnoreCase(STATUS_PAID)) ? STATUS_PAID : STATUS_PENDING;
    }

    public boolean isPaid() { return STATUS_PAID.equalsIgnoreCase(status); }

    public boolean isOverdue() {
        return !isPaid() && dueDate != null && dueDate.isBefore(LocalDate.now());
    }

    public String getEffectiveStatus() {
        return isOverdue() ? STATUS_OVERDUE : (isPaid() ? STATUS_PAID : STATUS_PENDING);
    }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = normalizePaymentMethod(paymentMethod); }

    public boolean isAutomaticPayment() {
        return PAYMENT_AUTO.equalsIgnoreCase(paymentMethod);
    }

    public double getConsumptionAmount() { return consumptionAmount; }
    public void setConsumptionAmount(double consumptionAmount) {
        this.consumptionAmount = Math.max(0.0, consumptionAmount);
    }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = ExchangeRateService.normalizeCurrency(currency); }

    public double getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(double originalAmount) { this.originalAmount = originalAmount; }

    public boolean isForeignCurrency() {
        return currency != null && !ExchangeRateService.CURRENCY_TRY.equals(currency);
    }

    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId != null ? accountId.trim() : ""; }

    public String getReceiptPath() { return receiptPath; }
    public void setReceiptPath(String receiptPath) { this.receiptPath = receiptPath != null ? receiptPath.trim() : ""; }
    public boolean hasReceipt() { return receiptPath != null && !receiptPath.isEmpty(); }

    public int getSplitCount() { return splitCount; }
    public void setSplitCount(int splitCount) { this.splitCount = Math.max(1, Math.min(4, splitCount)); }
    public boolean isSharedSplit() { return splitCount > 1; }
    public double getTotalBeforeSplit() { return amount * splitCount; }

    public String buildShareSummaryText() {
        DecimalFormatSymbols sym = new DecimalFormatSymbols(TR_LOCALE);
        sym.setGroupingSeparator('.');
        sym.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.00 ₺", sym);
        double total = getTotalBeforeSplit();
        if (splitCount > 1) {
            return String.format("%s (%s) — Toplam Tutar: %s | Kişi Sayısı: %d | Kişi Başı Pay: %s | Durum: %s",
                    title, getFormattedDueDate(), df.format(total), splitCount, df.format(amount), getEffectiveStatus());
        }
        return String.format("%s (%s) — Tutar: %s | Son Ödeme: %s | Durum: %s",
                title, category.getDisplayName(), df.format(amount), getFormattedDueDate(), getEffectiveStatus());
    }

    public String getFormattedDueDate() {
        return dueDate != null ? dueDate.format(DATE_FORMATTER) : "";
    }

    /**
     * Shifts automatic payments falling on Saturday/Sunday to the next Monday business day.
     */
    public LocalDate getEffectiveBusinessDueDate() {
        if (dueDate == null) return null;
        if (!isAutomaticPayment()) return dueDate;
        java.time.DayOfWeek dow = dueDate.getDayOfWeek();
        if (dow == java.time.DayOfWeek.SATURDAY) return dueDate.plusDays(2);
        if (dow == java.time.DayOfWeek.SUNDAY) return dueDate.plusDays(1);
        return dueDate;
    }

    public boolean isShiftedToBusinessDay() {
        LocalDate eff = getEffectiveBusinessDueDate();
        return eff != null && dueDate != null && !eff.equals(dueDate);
    }

    public String toCsvLine() {
        // ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama;OdemeYontemi;TuketimMiktari;ParaBirimi;OrijinalTutar;HesapID;DekontYolu;KisiSayisi
        String consStr = (consumptionAmount > 0)
                ? String.format(TR_LOCALE, "%.1f", consumptionAmount).replace(",0", "")
                : "0";
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(category.getDisplayName()),
                CsvCodec.escape(title),
                String.format(TR_LOCALE, "%.2f", amount),
                CsvCodec.escape(getFormattedDueDate()),
                CsvCodec.escape(status),
                CsvCodec.escape(description),
                CsvCodec.escape(paymentMethod),
                CsvCodec.escape(consStr),
                CsvCodec.escape(currency),
                String.format(TR_LOCALE, "%.2f", originalAmount > 0 ? originalAmount : amount),
                CsvCodec.escape(accountId),
                CsvCodec.escape(receiptPath),
                String.valueOf(splitCount)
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
        String s = raw.trim().replace("₺", "").replace("TL", "").replace("$", "").replace("€", "").replace(" ", "");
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
            String paymentMethod = parts.length > 7 ? parts[7].trim() : PAYMENT_BANK;
            double consumption = 0.0;
            if (parts.length > 8 && !parts[8].trim().isEmpty()) {
                try {
                    consumption = parseFlexibleAmount(parts[8]);
                } catch (Exception ignored) {}
            }
            String currency = parts.length > 9 ? ExchangeRateService.normalizeCurrency(parts[9]) : ExchangeRateService.CURRENCY_TRY;
            double origAmt = amount;
            if (parts.length > 10 && !parts[10].trim().isEmpty()) {
                try {
                    origAmt = parseFlexibleAmount(parts[10]);
                } catch (Exception ignored) {}
            }
            String accountId = parts.length > 11 ? parts[11].trim() : "";
            String receiptPath = parts.length > 12 ? parts[12].trim() : "";
            int split = 1;
            if (parts.length > 13 && !parts[13].trim().isEmpty()) {
                try {
                    split = Integer.parseInt(parts[13].trim());
                } catch (Exception ignored) {}
            }

            return new Bill(id, cat, title, amount, date, status, desc,
                    paymentMethod, consumption, currency, origAmt, accountId, receiptPath, split);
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
