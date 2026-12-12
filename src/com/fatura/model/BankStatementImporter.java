package com.fatura.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses bank CSV exports or copy-pasted internet banking table rows (GG.AA.YYYY, -1.450,00 TL, merchant),
 * auto-categorizing Turkish vendors and detecting duplicates against existing bills/incomes.
 */
public final class BankStatementImporter {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    public static class StatementRow {
        public boolean selected = true;
        public LocalDate date;
        public String title;
        public Category category;
        public double amount;
        public boolean isIncome;
        public boolean duplicate;
        public String rawLine;
    }

    private BankStatementImporter() {}

    public static List<StatementRow> parseRawRows(String rawText, List<Bill> existingBills, List<Income> existingIncomes) {
        List<StatementRow> rows = new ArrayList<>();
        if (rawText == null || rawText.trim().isEmpty()) return rows;

        String[] lines = rawText.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            if (trimmed.toLowerCase(TR_LOCALE).contains("tarih") && trimmed.toLowerCase(TR_LOCALE).contains("tutar")) {
                continue;
            }

            StatementRow row = parseSingleRow(trimmed);
            if (row == null || row.amount <= 0) continue;

            if (!row.isIncome) {
                row.duplicate = SmartBillParser.isDuplicate(row.date, row.title, row.amount, row.amount, existingBills);
            } else if (existingIncomes != null) {
                for (Income inc : existingIncomes) {
                    if (inc.getMonth().getYear() == row.date.getYear()
                            && inc.getMonth().getMonthValue() == row.date.getMonthValue()
                            && Math.abs(inc.getAmount() - row.amount) < 0.05) {
                        row.duplicate = true;
                        break;
                    }
                }
            }
            if (row.duplicate) row.selected = false;
            rows.add(row);
        }
        return rows;
    }

    private static StatementRow parseSingleRow(String line) {
        LocalDate date = extractDate(line);
        if (date == null) return null;

        // Extract signed amount (-1.450,00 TL or +46.500,00 or plain decimal at column/token)
        Matcher mAmt = Pattern.compile("([+-]?\\s*(?:\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})|\\d+(?:[.,]\\d{1,2})?))\\s*(?:TL|₺)?").matcher(line);
        Double signedVal = null;
        while (mAmt.find()) {
            String candidate = mAmt.group(1).replaceAll("\\s+", "");
            // Skip dates matched as decimals (dd.MM.yyyy already handled)
            if (candidate.matches("\\d{1,2}\\.\\d{1,2}\\.\\d{4}") || candidate.matches("\\d{4}-\\d{1,2}-\\d{1,2}")) {
                continue;
            }
            // Prefer numbers containing comma/decimal or trailing TL or explicit +/-
            boolean hasSepOrSign = candidate.contains(",") || candidate.contains(".") || candidate.startsWith("-") || candidate.startsWith("+")
                    || mAmt.group(0).toUpperCase().contains("TL") || mAmt.group(0).contains("₺");
            if (!hasSepOrSign) continue;
            try {
                boolean neg = candidate.startsWith("-");
                boolean pos = candidate.startsWith("+");
                String cleanNum = candidate.replace("+", "").replace("-", "");
                double parsed = Bill.parseFlexibleAmount(cleanNum);
                if (parsed > 0 && parsed < 10_000_000) {
                    signedVal = neg ? -parsed : (pos ? parsed : -parsed); // default bank debit = expense unless '+'
                    break;
                }
            } catch (Exception ignored) {}
        }

        if (signedVal == null) return null;

        StatementRow row = new StatementRow();
        row.date = date;
        row.isIncome = signedVal > 0 && (line.contains("+") || line.toLowerCase(TR_LOCALE).contains("maaş")
                || line.toLowerCase(TR_LOCALE).contains("gelen havale") || line.toLowerCase(TR_LOCALE).contains("yatırılan"));
        row.amount = Math.abs(signedVal);
        row.rawLine = line;

        SmartBillParser.ParseResult parsed = SmartBillParser.parse(line);
        if (parsed.category != null) {
            row.category = parsed.category;
            row.title = parsed.title;
        } else {
            row.category = detectExtendedCategory(line);
            row.title = extractMerchantDescription(line);
        }
        return row;
    }

    private static LocalDate extractDate(String line) {
        Matcher mIso = Pattern.compile("\\b(\\d{4}-\\d{1,2}-\\d{1,2})\\b").matcher(line);
        if (mIso.find()) {
            try { return Bill.parseFlexibleDate(mIso.group(1)); } catch (Exception ignored) {}
        }
        Matcher mTr = Pattern.compile("\\b(\\d{1,2}[./]\\d{1,2}[./]\\d{4})\\b").matcher(line);
        if (mTr.find()) {
            try { return Bill.parseFlexibleDate(mTr.group(1)); } catch (Exception ignored) {}
        }
        return null;
    }

    private static Category detectExtendedCategory(String line) {
        String lower = line.toLowerCase(TR_LOCALE);
        if (lower.contains("migros") || lower.contains("carrefour") || lower.contains("bim")
                || lower.contains("a101") || lower.contains("netflix") || lower.contains("spotify")
                || lower.contains("aidat") || lower.contains("market")) {
            return Category.DIGER;
        }
        if (lower.contains("kira")) return Category.KIRA;
        if (lower.contains("turkcell") || lower.contains("vodafone")) return Category.TELEFON;
        if (lower.contains("turknet") || lower.contains("fiber")) return Category.INTERNET;
        if (lower.contains("igdaş") || lower.contains("doğalgaz")) return Category.DOGALGAZ;
        if (lower.contains("iski") || lower.contains("su")) return Category.SU;
        if (lower.contains("ck") || lower.contains("enerjisa") || lower.contains("elektrik")) return Category.ELEKTRIK;
        return Category.DIGER;
    }

    private static String extractMerchantDescription(String line) {
        String[] cols = line.split("[;\\t|]+");
        if (cols.length >= 2) {
            for (String col : cols) {
                String c = col.trim();
                if (c.length() >= 3 && !c.matches("\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}")
                        && !c.matches("[+-]?[\\d.,\\s]+(?:TL|₺)?")) {
                    return c.length() > 38 ? c.substring(0, 38) : c;
                }
            }
        }
        String stripped = line.replaceAll("\\b\\d{1,4}[./-]\\d{1,2}[./-]\\d{1,4}\\b", "")
                .replaceAll("[+-]?[\\d.,]+\\s*(?:TL|₺)", "")
                .replaceAll("[;\\t|]+", " ")
                .trim();
        if (stripped.isEmpty()) return "Banka İşlemi";
        return stripped.length() > 38 ? stripped.substring(0, 38) : stripped;
    }
}
