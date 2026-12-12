package com.fatura.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * Person-level receivable / payable ledger entry persisted in borc_alacak.csv:
 * ID;KisiAdi;Tur;Aciklama;Tutar;VadeTarihi;Durum;IlgiliFaturaID
 */
public class DebtEntry {
    public static final String TYPE_RECEIVABLE = "Alacak";
    public static final String TYPE_PAYABLE = "Borç";
    public static final String STATUS_PENDING = "Bekliyor";
    public static final String STATUS_SETTLED = "Tamamlandı";

    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private String personName;
    private String type; // Alacak | Borç
    private String description;
    private double amount;
    private LocalDate dueDate;
    private String status;
    private String relatedBillId;

    public DebtEntry(String id, String personName, String type, String description,
                     double amount, LocalDate dueDate, String status, String relatedBillId) {
        this.id = (id == null || id.trim().isEmpty())
                ? "BRL-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT)
                : id.trim();
        this.personName = (personName != null && !personName.trim().isEmpty()) ? personName.trim() : "Ortak Kişi";
        this.type = normalizeType(type);
        this.description = (description != null) ? description.trim() : "";
        this.amount = Math.max(0.0, amount);
        this.dueDate = (dueDate != null) ? dueDate : LocalDate.now().plusDays(7);
        this.status = (status != null && status.equalsIgnoreCase(STATUS_SETTLED)) ? STATUS_SETTLED : STATUS_PENDING;
        this.relatedBillId = (relatedBillId != null) ? relatedBillId.trim() : "";
    }

    public DebtEntry copy() {
        return new DebtEntry(id, personName, type, description, amount, dueDate, status, relatedBillId);
    }

    public static String normalizeType(String raw) {
        if (raw == null) return TYPE_RECEIVABLE;
        String lower = raw.trim().toLowerCase(TR_LOCALE);
        if (lower.contains("borç") || lower.contains("borc")) return TYPE_PAYABLE;
        return TYPE_RECEIVABLE;
    }

    public String getId() { return id; }
    public String getPersonName() { return personName; }
    public void setPersonName(String personName) { this.personName = personName != null ? personName.trim() : this.personName; }
    public String getType() { return type; }
    public void setType(String type) { this.type = normalizeType(type); }
    public boolean isReceivable() { return TYPE_RECEIVABLE.equals(type); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description != null ? description.trim() : ""; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = Math.max(0.0, amount); }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getFormattedDueDate() { return dueDate != null ? dueDate.format(Bill.DATE_FORMATTER) : ""; }
    public String getStatus() { return status; }
    public void setStatus(String status) {
        this.status = (status != null && status.equalsIgnoreCase(STATUS_SETTLED)) ? STATUS_SETTLED : STATUS_PENDING;
    }
    public boolean isSettled() { return STATUS_SETTLED.equals(status); }
    public String getRelatedBillId() { return relatedBillId; }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(personName),
                CsvCodec.escape(type),
                CsvCodec.escape(description),
                String.format(TR_LOCALE, "%.2f", amount),
                CsvCodec.escape(getFormattedDueDate()),
                CsvCodec.escape(status),
                CsvCodec.escape(relatedBillId)
        );
    }

    public static DebtEntry fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 5) return null;
        try {
            String id = parts[0].trim();
            String person = parts[1].trim();
            String type = parts[2].trim();
            String desc = parts[3].trim();
            double amt = Bill.parseFlexibleAmount(parts[4]);
            LocalDate due = (parts.length > 5 && !parts[5].trim().isEmpty())
                    ? Bill.parseFlexibleDate(parts[5])
                    : LocalDate.now();
            String status = (parts.length > 6) ? parts[6].trim() : STATUS_PENDING;
            String relBill = (parts.length > 7) ? parts[7].trim() : "";
            return new DebtEntry(id, person, type, desc, amt, due, status, relBill);
        } catch (Exception e) {
            return null;
        }
    }
}
