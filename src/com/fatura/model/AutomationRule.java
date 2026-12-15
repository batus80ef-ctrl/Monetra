package com.fatura.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * If-This-Then-That no-code financial automation rule persisted in otomasyon_kurallari.csv:
 * ID;KuralAdi;Tetikleyici;EsikDeger;Aksiyon;HedefId;OranVeyaTutar;Aktif;TetikSayisi;SonCalisma
 */
public class AutomationRule {
    public static final String TRIG_INCOME_ADDED = "ON_INCOME_ADDED";
    public static final String TRIG_BILL_SPIKE = "ON_BILL_SPIKE";
    public static final String TRIG_BILL_OVERDUE = "ON_BILL_OVERDUE";

    public static final String ACT_ALLOCATE_GOAL_PCT = "ALLOCATE_GOAL_PCT";
    public static final String ACT_TIGHTEN_DAILY_PCT = "TIGHTEN_DAILY_LIMIT_PCT";
    public static final String ACT_NOTIFY_URGENT = "NOTIFY_URGENT";

    public static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    private String id;
    private String name;
    private String triggerType;
    private double thresholdValue;
    private String actionType;
    private String targetId;
    private double actionParam;
    private boolean enabled;
    private int fireCount;
    private LocalDateTime lastFiredAt;

    public AutomationRule(String id, String name, String triggerType, double thresholdValue,
                          String actionType, String targetId, double actionParam,
                          boolean enabled, int fireCount, LocalDateTime lastFiredAt) {
        this.id = (id == null || id.trim().isEmpty())
                ? "OTO-" + UUID.randomUUID().toString().substring(0, 5).toUpperCase(Locale.ROOT)
                : id.trim();
        this.name = (name != null) ? name.trim() : "Otomasyon Kuralı";
        this.triggerType = (triggerType != null) ? triggerType.trim() : TRIG_INCOME_ADDED;
        this.thresholdValue = thresholdValue;
        this.actionType = (actionType != null) ? actionType.trim() : ACT_ALLOCATE_GOAL_PCT;
        this.targetId = (targetId != null) ? targetId.trim() : "";
        this.actionParam = actionParam;
        this.enabled = enabled;
        this.fireCount = Math.max(0, fireCount);
        this.lastFiredAt = lastFiredAt;
    }

    public AutomationRule copy() {
        return new AutomationRule(id, name, triggerType, thresholdValue, actionType, targetId,
                actionParam, enabled, fireCount, lastFiredAt);
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTriggerType() { return triggerType; }
    public void setTriggerType(String triggerType) { this.triggerType = triggerType; }
    public double getThresholdValue() { return thresholdValue; }
    public void setThresholdValue(double thresholdValue) { this.thresholdValue = thresholdValue; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
    public double getActionParam() { return actionParam; }
    public void setActionParam(double actionParam) { this.actionParam = actionParam; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int getFireCount() { return fireCount; }
    public void markFiredNow() {
        this.fireCount++;
        this.lastFiredAt = LocalDateTime.now();
    }
    public LocalDateTime getLastFiredAt() { return lastFiredAt; }

    public String getTriggerDisplay() {
        if (TRIG_INCOME_ADDED.equals(triggerType)) {
            return "EĞER: Yeni Gelir Kaydı Eklenirse";
        } else if (TRIG_BILL_SPIKE.equals(triggerType)) {
            return String.format(TR_LOCALE, "EĞER: Fatura 3 Ay Ortalamasını >%%%d Aşarsa", Math.round(thresholdValue));
        }
        return "EĞER: Vadesi Geçmiş Fatura Oluşursa";
    }

    public String getActionDisplay(String goalTitle) {
        if (ACT_ALLOCATE_GOAL_PCT.equals(actionType)) {
            String gLabel = (goalTitle != null && !goalTitle.isEmpty()) ? goalTitle : "Aktif Hedef Kumbarası";
            return String.format(TR_LOCALE, "OZAMAN: %%%d Payı '%s' Hedefine Aktar", Math.round(actionParam), gLabel);
        } else if (ACT_TIGHTEN_DAILY_PCT.equals(actionType)) {
            return String.format(TR_LOCALE, "OZAMAN: Günlük Limiti %%%d Sıkılaştır", Math.round(actionParam));
        }
        return "OZAMAN: Acil Öncelikli Uyarı & Tepsi Bildirimi Üret";
    }

    public String toCsvLine() {
        return String.join(";",
                CsvCodec.escape(id),
                CsvCodec.escape(name),
                CsvCodec.escape(triggerType),
                String.format(TR_LOCALE, "%.2f", thresholdValue),
                CsvCodec.escape(actionType),
                CsvCodec.escape(targetId),
                String.format(TR_LOCALE, "%.2f", actionParam),
                enabled ? "1" : "0",
                String.valueOf(fireCount),
                CsvCodec.escape(lastFiredAt != null ? lastFiredAt.format(TS_FMT) : "")
        );
    }

    public static AutomationRule fromCsvLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;
        String[] parts = CsvCodec.parseLine(line);
        if (parts.length < 8) return null;
        try {
            String id = parts[0].trim();
            String name = parts[1].trim();
            String trig = parts[2].trim();
            double thresh = parseNonNegative(parts[3]);
            String act = parts[4].trim();
            String target = parts[5].trim();
            double param = parseNonNegative(parts[6]);
            boolean active = "1".equals(parts[7].trim()) || "true".equalsIgnoreCase(parts[7].trim());
            int count = (parts.length >= 9 && !parts[8].trim().isEmpty()) ? Integer.parseInt(parts[8].trim()) : 0;
            LocalDateTime ts = null;
            if (parts.length >= 10 && !parts[9].trim().isEmpty()) {
                try { ts = LocalDateTime.parse(parts[9].trim(), TS_FMT); } catch (Exception ignored) {}
            }
            return new AutomationRule(id, name, trig, thresh, act, target, param, active, count, ts);
        } catch (Exception ex) {
            return null;
        }
    }

    private static double parseNonNegative(String raw) {
        if (raw == null || raw.trim().isEmpty()) return 0.0;
        String clean = raw.trim().replace(" ", "");
        if (clean.contains(",") && clean.contains(".")) {
            clean = clean.replace(".", "").replace(",", ".");
        } else if (clean.contains(",")) {
            clean = clean.replace(",", ".");
        }
        return Math.max(0.0, Double.parseDouble(clean));
    }
}
