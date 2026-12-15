package com.fatura.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Immutable-style ledger entry persisted in hesap_hareketleri.csv:
 * ID;TarihSaat;HesapID;HesapAdi;IslemTuru;Aciklama;Tutar;YeniBakiye
 */
public class AccountTransaction {
    public static final String TYPE_BILL = "Fatura Ödemesi";
    public static final String TYPE_INCOME = "Gelir Girişi";
    public static final String TYPE_CARD_PAY = "Ekstre Ödemesi";
    public static final String TYPE_TRANSFER = "Hesaplar Arası Transfer";
    public static final String TYPE_GOAL = "Hedef Kumbara Aktarımı";
    public static final String TYPE_DEBT_IN = "Alacak Tahsilatı";
    public static final String TYPE_DEBT_OUT = "Borç Ödemesi";
    public static final String TYPE_ADJUST = "Bakiye Ayarı";

    public static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private LocalDateTime timestamp;
    private String accountId;
    private String accountName;
    private String type;
    private String description;
    private double amount;     // positive for inflows, negative for outflows
    private double balanceAfter;

    public AccountTransaction(String id, LocalDateTime timestamp, String accountId, String accountName,
                              String type, String description, double amount, double balanceAfter) {
        this.id = (id == null || id.trim().isEmpty())
                ? "HRK-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.timestamp = (timestamp != null) ? timestamp : LocalDateTime.now();
        this.accountId = (accountId != null) ? accountId.trim() : "";
        this.accountName = (accountName != null) ? accountName.trim() : "";
        this.type = (type != null && !type.trim().isEmpty()) ? type.trim() : TYPE_ADJUST;
        this.description = (description != null) ? description.trim() : "";
        this.amount = amount;
        this.balanceAfter = balanceAfter;
    }

    public AccountTransaction copy() {
        return new AccountTransaction(id, timestamp, accountId, accountName, type, description, amount, balanceAfter);
    }

    public String getId() { return id; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getFormattedTimestamp() { return timestamp != null ? timestamp.format(TS_FMT) : ""; }
    public String getAccountId() { return accountId; }
    public String getAccountName() { return accountName; }
    public String getType() { return type; }
    public String getDescription() { return description; }
    public double getAmount() { return amount; }
    public double getBalanceAfter() { return balanceAfter; }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(getFormattedTimestamp()),
                CsvCodec.escape(accountId),
                CsvCodec.escape(accountName),
                CsvCodec.escape(type),
                CsvCodec.escape(description),
                String.format(TR_LOCALE, "%.2f", amount),
                String.format(TR_LOCALE, "%.2f", balanceAfter)
        );
    }

    public static AccountTransaction fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 7) return null;
        try {
            String id = parts[0].trim();
            LocalDateTime ts;
            try {
                ts = LocalDateTime.parse(parts[1].trim(), TS_FMT);
            } catch (Exception ex) {
                ts = LocalDateTime.now();
            }
            String accId = parts[2].trim();
            String accName = parts[3].trim();
            String type = parts[4].trim();
            String desc = parts[5].trim();
            double amt = Bill.parseFlexibleAmount(parts[6]);
            double bal = (parts.length > 7) ? Bill.parseFlexibleAmount(parts[7]) : 0.0;
            return new AccountTransaction(id, ts, accId, accName, type, desc, amt, bal);
        } catch (Exception e) {
            return null;
        }
    }
}
