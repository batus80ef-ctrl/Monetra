package com.fatura.model;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Multi-account wallet entry persisted in hesaplar.csv (ID;HesapAdi;Tur;Bakiye;Limit).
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
    private double balance; // Available balance (or remaining card limit for credit cards)
    private double limit;   // Total limit (>0 for credit cards)

    public WalletAccount(String id, String name, String type, double balance, double limit) {
        this.id = (id == null || id.trim().isEmpty())
                ? "HSP-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.name = (name != null) ? name.trim() : "Hesap";
        this.type = normalizeType(type);
        this.balance = balance;
        this.limit = Math.max(0.0, limit);
    }

    public WalletAccount copy() {
        return new WalletAccount(id, name, type, balance, limit);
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

    public boolean isCreditCard() { return TYPE_CARD.equals(type); }

    public double getCardUsedAmount() {
        if (!isCreditCard() || limit <= 0) return 0.0;
        return Math.max(0.0, limit - balance);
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
                String.format(TR_LOCALE, "%.2f", limit)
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
            return new WalletAccount(id, name, type, bal, lim);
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
