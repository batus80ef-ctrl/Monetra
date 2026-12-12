package com.fatura.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Multi-account wallet entry persisted in hesaplar.csv:
 * ID;HesapAdi;Tur;Bakiye;Limit;HesapKesimGunu;SonOdemeGunu
 */
public class WalletAccount {
    public static final String TYPE_BANK = "Banka Hesabı";
    public static final String TYPE_CARD = "Kredi Kartı";
    public static final String TYPE_CASH = "Nakit / Birikim";
    public static final String[] ACCOUNT_TYPES = {TYPE_BANK, TYPE_CARD, TYPE_CASH};

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private String name;
    private String type;
    private double balance;        // Available balance (or remaining card limit for credit cards)
    private double limit;          // Credit limit (>0 for credit cards)
    private int statementDay;      // 1-31 Hesap Kesim Günü (for Credit Cards)
    private int paymentDueDay;     // 1-31 Son Ödeme Günü (for Credit Cards)

    public WalletAccount(String id, String name, String type, double balance, double limit) {
        this(id, name, type, balance, limit, 15, 25);
    }

    public WalletAccount(String id, String name, String type, double balance, double limit, int statementDay, int paymentDueDay) {
        this.id = (id == null || id.trim().isEmpty())
                ? "HSP-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.name = (name != null) ? name.trim() : "Hesap";
        this.type = normalizeType(type);
        this.balance = balance;
        this.limit = Math.max(0.0, limit);
        this.statementDay = Math.max(1, Math.min(31, statementDay));
        this.paymentDueDay = Math.max(1, Math.min(31, paymentDueDay));
    }

    public WalletAccount copy() {
        return new WalletAccount(id, name, type, balance, limit, statementDay, paymentDueDay);
    }

    public static String normalizeType(String raw) {
        if (raw == null) return TYPE_BANK;
        String lower = raw.trim().toLowerCase(TR_LOCALE);
        if (lower.contains("kredi") || lower.contains("kart")) return TYPE_CARD;
        if (lower.contains("nakit") || lower.contains("birikim") || lower.contains("cüzdan")) return TYPE_CASH;
        return TYPE_BANK;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name != null ? name.trim() : this.name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = normalizeType(type); }
    public double getBalance() { return balance; }
    public void setBalance(double balance) { this.balance = balance; }
    public double getLimit() { return limit; }
    public void setLimit(double limit) { this.limit = Math.max(0.0, limit); }
    public int getStatementDay() { return statementDay; }
    public void setStatementDay(int day) { this.statementDay = Math.max(1, Math.min(31, day)); }
    public int getPaymentDueDay() { return paymentDueDay; }
    public void setPaymentDueDay(int day) { this.paymentDueDay = Math.max(1, Math.min(31, day)); }

    public boolean isCreditCard() { return TYPE_CARD.equals(type); }

    /**
     * Current cycle debt (Güncel Dönem Borcu) = Limit - Kullanılabilir Limit.
     */
    public double getCardUsedAmount() {
        if (!isCreditCard() || limit <= 0) return 0.0;
        return Math.max(0.0, limit - balance);
    }

    public long getDaysUntilStatementCutoff(LocalDate today) {
        LocalDate ref = (today != null) ? today : LocalDate.now();
        int clampedDay = Math.min(statementDay, ref.lengthOfMonth());
        LocalDate nextCutoff = ref.withDayOfMonth(clampedDay);
        if (!nextCutoff.isAfter(ref) && nextCutoff.isBefore(ref)) {
            LocalDate nextMonth = ref.plusMonths(1);
            nextCutoff = nextMonth.withDayOfMonth(Math.min(statementDay, nextMonth.lengthOfMonth()));
        } else if (nextCutoff.equals(ref)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(ref, nextCutoff);
    }

    @Override
    public String toString() {
        return name + " (" + type + ")";
    }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(name),
                CsvCodec.escape(type),
                String.format(TR_LOCALE, "%.2f", balance),
                String.format(TR_LOCALE, "%.2f", limit),
                String.valueOf(statementDay),
                String.valueOf(paymentDueDay)
        );
    }

    public static WalletAccount fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 4) return null;
        try {
            String id = parts[0].trim();
            String name = parts[1].trim();
            String type = parts[2].trim();
            double bal = Bill.parseFlexibleAmount(parts[3]);
            double lim = (parts.length > 4 && !parts[4].trim().isEmpty()) ? Bill.parseFlexibleAmount(parts[4]) : 0.0;
            int cutDay = (parts.length > 5 && !parts[5].trim().isEmpty()) ? Integer.parseInt(parts[5].trim()) : 15;
            int dueDay = (parts.length > 6 && !parts[6].trim().isEmpty()) ? Integer.parseInt(parts[6].trim()) : 25;
            return new WalletAccount(id, name, type, bal, lim, cutDay, dueDay);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WalletAccount that = (WalletAccount) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
