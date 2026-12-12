package com.fatura.model;

import java.time.YearMonth;
import java.util.Locale;
import java.util.UUID;

/**
 * Monthly income entry persisted in gelirler.csv (ID;Ay;Kaynak;Tutar;Durum).
 */
public class Income {
    public static final String STATUS_RECEIVED = "Alındı";
    public static final String STATUS_EXPECTED = "Bekleniyor";
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private YearMonth month;
    private String source;
    private double amount;
    private String status;

    public Income(String id, YearMonth month, String source, double amount, String status) {
        this.id = (id == null || id.trim().isEmpty())
                ? "GLR-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.month = (month != null) ? month : YearMonth.now();
        this.source = (source != null) ? source.trim() : "Aylık Gelir";
        this.amount = Math.max(0.0, amount);
        this.status = (status != null && status.equalsIgnoreCase(STATUS_EXPECTED)) ? STATUS_EXPECTED : STATUS_RECEIVED;
    }

    public String getId() { return id; }
    public YearMonth getMonth() { return month; }
    public String getSource() { return source; }
    public double getAmount() { return amount; }
    public String getStatus() { return status; }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(month.toString()),
                CsvCodec.escape(source),
                String.format(TR_LOCALE, "%.2f", amount),
                CsvCodec.escape(status)
        );
    }

    public static Income fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 4) return null;
        try {
            String id = parts[0].trim();
            YearMonth ym = YearMonth.parse(parts[1].trim());
            String source = parts[2].trim();
            double amt = Bill.parseFlexibleAmount(parts[3]);
            String st = (parts.length > 4 && !parts[4].trim().isEmpty()) ? parts[4].trim() : STATUS_RECEIVED;
            return new Income(id, ym, source, amt, st);
        } catch (Exception e) {
            return null;
        }
    }
}
