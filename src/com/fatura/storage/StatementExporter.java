package com.fatura.storage;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.ui.Theme;

import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Generates @media print PDF/print-ready monthly financial statements (backups/Monetra_Ekstre_<Ay>.html).
 */
public final class StatementExporter {
    private StatementExporter() {}

    public static File exportMonthlyHtmlStatement(CsvRepository repository, SmartAnalyzer analyzer, YearMonth period) throws IOException {
        YearMonth target = (period != null) ? period : analyzer.getCurrentYearMonth();
        File backupDir = repository.getBackupDir();
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }

        String fileName = String.format("Monetra_Ekstre_%04d-%02d.html", target.getYear(), target.getMonthValue());
        File outFile = new File(backupDir, fileName);

        double totalSpent = analyzer.getSpendingForPeriod(target);
        double totalIncome = analyzer.getIncomeForPeriod(target);
        double netCash = totalIncome - totalSpent;
        double savingsRate = analyzer.getSavingsRateForPeriod(target);
        List<Bill> bills = analyzer.getBillsForPeriod(target);
        Map<Category, Double> catMap = analyzer.getCategorySpendingForPeriod(target);

        String periodTitle = target.format(SmartAnalyzer.MONTH_FULL_FORMATTER);
        periodTitle = periodTitle.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + periodTitle.substring(1);

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html lang=\"tr\"><head><meta charset=\"UTF-8\">");
        html.append("<title>Monetra Aylık Ekstre - ").append(escapeHtml(periodTitle)).append("</title>");
        html.append("<style>");
        html.append("body{font-family:'Segoe UI',Inter,Arial,sans-serif;background:#f8fafc;color:#0f172a;margin:0;padding:32px;}");
        html.append(".sheet{max-width:860px;margin:0 auto;background:#fff;border:1px solid #e2e8f0;border-radius:14px;padding:32px;box-shadow:0 8px 24px rgba(15,23,42,.06);}");
        html.append(".head{display:flex;justify-content:space-between;align-items:flex-end;border-bottom:2px solid #0f172a;padding-bottom:14px;margin-bottom:22px;}");
        html.append(".brand{font-size:24px;font-weight:800;color:#0f172a;} .sub{color:#475569;font-size:13px;}");
        html.append(".grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px;margin-bottom:24px;}");
        html.append(".kpi{background:#f1f5f9;border:1px solid #cbd5e1;border-radius:10px;padding:12px 14px;}");
        html.append(".kpi-lbl{font-size:11px;font-weight:700;color:#475569;text-transform:uppercase;} .kpi-val{font-size:18px;font-weight:800;margin-top:4px;}");
        html.append("table{width:100%;border-collapse:collapse;margin-top:10px;font-size:13px;}");
        html.append("th,td{padding:9px 10px;border-bottom:1px solid #e2e8f0;text-align:left;}");
        html.append("th{background:#f8fafc;font-weight:700;color:#334155;} .num{text-align:right;font-variant-numeric:tabular-nums;}");
        html.append(".pill{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;}");
        html.append(".paid{background:#dcfce7;color:#166534;} .overdue{background:#fee2e2;color:#991b1b;} .pending{background:#e0f2fe;color:#075985;}");
        html.append(".print-btn{background:#0284c7;color:#fff;border:none;border-radius:8px;padding:8px 14px;font-weight:700;cursor:pointer;}");
        html.append("@media print{body{background:#fff;padding:0;}.sheet{border:none;box-shadow:none;padding:0;}.no-print{display:none;}}");
        html.append("</style></head><body><div class=\"sheet\">");

        html.append("<div class=\"head\"><div><div class=\"brand\">Monetra Aylık Finansal Ekstre</div>");
        html.append("<div class=\"sub\">Dönem: <strong>").append(escapeHtml(periodTitle)).append("</strong> • Oluşturma: ")
                .append(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(LocalDateTime.now())).append("</div></div>");
        html.append("<button class=\"print-btn no-print\" onclick=\"window.print()\">PDF Olarak Yazdır / Kaydet</button></div>");

        html.append("<div class=\"grid\">");
        html.append("<div class=\"kpi\"><div class=\"kpi-lbl\">Aylık Gelir</div><div class=\"kpi-val\">").append(escapeHtml(Theme.formatCurrency(totalIncome))).append("</div></div>");
        html.append("<div class=\"kpi\"><div class=\"kpi-lbl\">Toplam Gider</div><div class=\"kpi-val\">").append(escapeHtml(Theme.formatCurrency(totalSpent))).append("</div></div>");
        html.append("<div class=\"kpi\"><div class=\"kpi-lbl\">Net Kalan Nakit</div><div class=\"kpi-val\">").append(escapeHtml(Theme.formatCurrency(netCash))).append("</div></div>");
        html.append("<div class=\"kpi\"><div class=\"kpi-lbl\">Tasarruf Oranı</div><div class=\"kpi-val\">").append(escapeHtml(Theme.formatPercent(savingsRate))).append("</div></div>");
        html.append("</div>");

        html.append("<h3>Kategori Dağılımı</h3><table><thead><tr><th>Kategori</th><th class=\"num\">Tutar</th><th class=\"num\">Pay</th></tr></thead><tbody>");
        for (Map.Entry<Category, Double> e : catMap.entrySet()) {
            if (e.getValue() <= 0) continue;
            double pct = totalSpent > 0 ? (e.getValue() / totalSpent) * 100.0 : 0.0;
            html.append("<tr><td>").append(escapeHtml(e.getKey().getDisplayName()))
                    .append("</td><td class=\"num\">").append(escapeHtml(Theme.formatCurrency(e.getValue())))
                    .append("</td><td class=\"num\">").append(escapeHtml(Theme.formatPercent(pct))).append("</td></tr>");
        }
        html.append("</tbody></table>");

        html.append("<h3 style=\"margin-top:24px;\">Fatura Dökümü</h3><table><thead><tr><th>ID</th><th>Kategori</th><th>Kurum / Başlık</th><th>Vade</th><th>Ödeme Yöntemi</th><th>Durum</th><th class=\"num\">Tutar</th></tr></thead><tbody>");
        for (Bill b : bills) {
            String st = b.getEffectiveStatus();
            String cls = Bill.STATUS_PAID.equals(st) ? "paid" : (Bill.STATUS_OVERDUE.equals(st) ? "overdue" : "pending");
            html.append("<tr><td>").append(escapeHtml(b.getId())).append("</td><td>")
                    .append(escapeHtml(b.getCategory().getDisplayName())).append("</td><td>")
                    .append(escapeHtml(b.getTitle())).append("</td><td>")
                    .append(escapeHtml(b.getFormattedDueDate())).append("</td><td>")
                    .append(escapeHtml(b.getPaymentMethod())).append("</td><td><span class=\"pill ").append(cls).append("\">")
                    .append(escapeHtml(st)).append("</span></td><td class=\"num\">")
                    .append(escapeHtml(Theme.formatCurrency(b.getAmount()))).append("</td></tr>");
        }
        html.append("</tbody></table></div></body></html>");

        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(outFile), StandardCharsets.UTF_8))) {
            writer.write("\uFEFF");
            writer.write(html.toString());
        }
        return outFile;
    }

    public static void openInBrowser(File htmlFile) {
        if (htmlFile == null || !htmlFile.exists() || GraphicsEnvironment.isHeadless()) return;
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(htmlFile.toURI());
            }
        } catch (Exception ignored) {}
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
