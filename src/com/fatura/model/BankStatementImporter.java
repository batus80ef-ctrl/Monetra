package com.fatura.model;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Smart Turkish Bank Statement CSV/TSV Importer & Auto-Categorizer.
 * - Supports comma (,), semicolon (;), and tab (\t) delimiters
 * - Auto-detects UTF-8 vs Windows-1254 (Cp1254) file encoding
 * - Detects dynamic column order from header row (Date, Description, Amount / Debit+Credit)
 * - Auto-categorizes Turkish utilities & merchants and detects duplicate transactions
 */
public final class BankStatementImporter {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private static final Charset WIN_1254 = Charset.forName("Windows-1254");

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

    private static class ColumnMapping {
        int dateIdx = -1;
        int descIdx = -1;
        int amountIdx = -1;
        int debitIdx = -1;
        int creditIdx = -1;
        char delimiter = '\0';

        boolean hasMapping() {
            return dateIdx >= 0 || descIdx >= 0 || amountIdx >= 0 || debitIdx >= 0 || creditIdx >= 0;
        }
    }

    private BankStatementImporter() {}

    public static String readFileAutoEncoding(File file) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        String decoded = decodeAuto(bytes);
        if (decoded.startsWith("\uFEFF")) {
            decoded = decoded.substring(1);
        }
        return decoded;
    }

    public static String decodeAuto(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return "";
        // Skip UTF-8 BOM if present
        int offset = (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) ? 3 : 0;
        CharsetDecoder utf8 = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            return utf8.decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset)).toString();
        } catch (CharacterCodingException ex) {
            return new String(bytes, offset, bytes.length - offset, WIN_1254);
        }
    }

    public static List<StatementRow> parseRawRows(String rawText, List<Bill> existingBills, List<Income> existingIncomes) {
        List<StatementRow> rows = new ArrayList<>();
        if (rawText == null || rawText.trim().isEmpty()) return rows;

        String[] lines = rawText.split("\\r?\\n");
        ColumnMapping headerMapping = null;
        char detectedDelimiter = detectDominantDelimiter(lines);

        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;

            if (headerMapping == null && isHeaderLine(trimmed)) {
                headerMapping = detectColumnMapping(trimmed, detectedDelimiter);
                continue;
            }

            StatementRow row = parseSingleRow(trimmed, headerMapping, detectedDelimiter);
            if (row == null || row.amount <= 0) continue;

            if (!row.isIncome) {
                row.duplicate = SmartBillParser.isDuplicate(row.date, row.title, row.amount, row.amount, existingBills)
                        || isSimilarDuplicate(row.date, row.title, row.amount, existingBills);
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

    private static boolean isSimilarDuplicate(LocalDate date, String title, double amount, List<Bill> existingBills) {
        if (date == null || title == null || existingBills == null) return false;
        String cleanNew = normalizeWords(title);
        for (Bill b : existingBills) {
            if (b.getDueDate() == null) continue;
            long dayDiff = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(date, b.getDueDate()));
            if (dayDiff <= 1 && Math.abs(b.getAmount() - amount) < 0.05) {
                String cleanOld = normalizeWords(b.getTitle());
                if (cleanOld.contains(cleanNew) || cleanNew.contains(cleanOld) || tokenOverlap(cleanNew, cleanOld) >= 0.5) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String normalizeWords(String s) {
        return s.toLowerCase(TR_LOCALE).replaceAll("[^a-zçğıöşü0-9 ]", " ").replaceAll("\\s+", " ").trim();
    }

    private static double tokenOverlap(String a, String b) {
        String[] ta = a.split(" ");
        String[] tb = b.split(" ");
        if (ta.length == 0 || tb.length == 0) return 0;
        int hit = 0;
        for (String w : ta) {
            if (w.length() < 3) continue;
            for (String w2 : tb) {
                if (w.equals(w2)) {
                    hit++;
                    break;
                }
            }
        }
        return (double) hit / Math.max(1, Math.min(ta.length, tb.length));
    }

    private static char detectDominantDelimiter(String[] lines) {
        int tabs = 0, semis = 0, commas = 0;
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;
            tabs += countCharOutsideQuotes(t, '\t');
            semis += countCharOutsideQuotes(t, ';');
            commas += countCharOutsideQuotes(t, ',');
            if (tabs + semis + commas >= 6) break;
        }
        if (tabs >= semis && tabs >= commas && tabs > 0) return '\t';
        if (semis >= commas && semis > 0) return ';';
        if (commas > 0) return ',';
        return ';';
    }

    private static int countCharOutsideQuotes(String line, char target) {
        boolean inQ = false;
        int c = 0;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') inQ = !inQ;
            else if (!inQ && ch == target) c++;
        }
        return c;
    }

    private static boolean isHeaderLine(String trimmed) {
        String low = trimmed.toLowerCase(TR_LOCALE);
        boolean hasDateHdr = low.contains("tarih") || low.contains("valör") || low.contains("date");
        boolean hasAmtHdr = low.contains("tutar") || low.contains("miktar") || low.contains("borç")
                || low.contains("alacak") || low.contains("amount") || low.contains("açıklama");
        return hasDateHdr && hasAmtHdr && extractDate(trimmed) == null;
    }

    private static ColumnMapping detectColumnMapping(String headerLine, char delim) {
        ColumnMapping map = new ColumnMapping();
        map.delimiter = delim;
        List<String> cols = splitDelimitedLine(headerLine, delim);
        for (int i = 0; i < cols.size(); i++) {
            String h = cols.get(i).toLowerCase(TR_LOCALE).trim();
            if (map.dateIdx < 0 && (h.contains("tarih") || h.contains("valör") || h.contains("date"))) {
                map.dateIdx = i;
            } else if (map.descIdx < 0 && (h.contains("açıklama") || h.contains("detay") || h.contains("kurum")
                    || h.contains("işlem") || h.contains("description"))) {
                map.descIdx = i;
            } else if (map.debitIdx < 0 && (h.contains("borç") || h.contains("giden") || h.contains("çekilen") || h.contains("debit"))) {
                map.debitIdx = i;
            } else if (map.creditIdx < 0 && (h.contains("alacak") || h.contains("gelen") || h.contains("yatırılan") || h.contains("credit"))) {
                map.creditIdx = i;
            } else if (map.amountIdx < 0 && (h.contains("tutar") || h.contains("miktar") || h.contains("amount") || h.contains("bakiye"))) {
                if (!h.contains("bakiye") || map.amountIdx < 0) map.amountIdx = i;
            }
        }
        return map;
    }

    public static List<String> splitDelimitedLine(String line, char delim) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQ = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQ && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQ = !inQ;
                }
            } else if (!inQ && ch == delim) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    private static StatementRow parseSingleRow(String line, ColumnMapping map, char fallbackDelimiter) {
        if (map != null && map.hasMapping()) {
            List<String> cols = splitDelimitedLine(line, map.delimiter != '\0' ? map.delimiter : fallbackDelimiter);
            LocalDate date = (map.dateIdx >= 0 && map.dateIdx < cols.size())
                    ? extractDate(cols.get(map.dateIdx))
                    : extractDate(line);
            if (date == null) return null;

            String descCol = (map.descIdx >= 0 && map.descIdx < cols.size()) ? cols.get(map.descIdx) : "";
            Double signedVal = null;
            boolean explicitIncome = false;

            if (map.debitIdx >= 0 || map.creditIdx >= 0) {
                Double debit = (map.debitIdx >= 0 && map.debitIdx < cols.size()) ? parseAmountToken(cols.get(map.debitIdx)) : null;
                Double credit = (map.creditIdx >= 0 && map.creditIdx < cols.size()) ? parseAmountToken(cols.get(map.creditIdx)) : null;
                if (credit != null && credit > 0) {
                    signedVal = credit;
                    explicitIncome = true;
                } else if (debit != null && Math.abs(debit) > 0) {
                    signedVal = -Math.abs(debit);
                }
            }
            if (signedVal == null && map.amountIdx >= 0 && map.amountIdx < cols.size()) {
                signedVal = parseSignedAmountToken(cols.get(map.amountIdx));
            }

            if (signedVal != null) {
                StatementRow row = new StatementRow();
                row.date = date;
                row.isIncome = explicitIncome || (signedVal > 0 && (isExplicitPositiveText(line) || containsPositiveCol(cols, map.amountIdx)));
                row.amount = Math.abs(signedVal);
                row.rawLine = line;
                String basis = !descCol.isEmpty() ? descCol : line;
                SmartBillParser.ParseResult parsed = SmartBillParser.parse(basis);
                if (parsed.category != null) {
                    row.category = parsed.category;
                    row.title = !descCol.isEmpty() ? cleanTitle(descCol) : parsed.title;
                } else {
                    row.category = detectExtendedCategory(basis);
                    row.title = !descCol.isEmpty() ? cleanTitle(descCol) : extractMerchantDescription(line);
                }
                return row;
            }
        }

        // Unmapped / free-form copy-paste or delimiter fallback
        LocalDate date = extractDate(line);
        if (date == null) return null;

        Matcher mAmt = Pattern.compile("([+-]?\\s*(?:\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})|\\d+(?:[.,]\\d{1,2})?))\\s*(?:TL|₺)?").matcher(line);
        Double signedVal = null;
        while (mAmt.find()) {
            String candidate = mAmt.group(1).replaceAll("\\s+", "");
            if (candidate.matches("\\d{1,2}[./]\\d{1,2}[./]\\d{4}") || candidate.matches("\\d{4}-\\d{1,2}-\\d{1,2}")) {
                continue;
            }
            boolean hasSepOrSign = candidate.contains(",") || candidate.contains(".") || candidate.startsWith("-") || candidate.startsWith("+")
                    || mAmt.group(0).toUpperCase().contains("TL") || mAmt.group(0).contains("₺");
            if (!hasSepOrSign) continue;
            try {
                boolean neg = candidate.startsWith("-");
                boolean pos = candidate.startsWith("+");
                String cleanNum = candidate.replace("+", "").replace("-", "");
                double parsed = Bill.parseFlexibleAmount(cleanNum);
                if (parsed > 0 && parsed < 10_000_000) {
                    signedVal = neg ? -parsed : (pos ? parsed : -parsed);
                    break;
                }
            } catch (Exception ignored) {}
        }

        if (signedVal == null) return null;

        StatementRow row = new StatementRow();
        row.date = date;
        row.isIncome = signedVal > 0 && isExplicitPositiveText(line);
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

    private static boolean containsPositiveCol(List<String> cols, int idx) {
        if (idx < 0 || idx >= cols.size()) return false;
        return cols.get(idx).trim().startsWith("+");
    }

    private static boolean isExplicitPositiveText(String line) {
        String low = line.toLowerCase(TR_LOCALE);
        return line.contains("+") || low.contains("maaş") || low.contains("gelen havale")
                || low.contains("yatırılan") || low.contains("alacak");
    }

    private static Double parseAmountToken(String raw) {
        Double v = parseSignedAmountToken(raw);
        return v != null ? Math.abs(v) : null;
    }

    private static Double parseSignedAmountToken(String raw) {
        if (raw == null) return null;
        String clean = raw.replaceAll("(?i)(TL|₺|\\s+)", "").trim();
        if (clean.isEmpty()) return null;
        boolean neg = clean.startsWith("-");
        boolean pos = clean.startsWith("+");
        clean = clean.replace("+", "").replace("-", "");
        if (clean.isEmpty()) return null;
        try {
            double v = Bill.parseFlexibleAmount(clean);
            if (v <= 0) return null;
            return neg ? -v : (pos ? v : -v);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String cleanTitle(String raw) {
        String s = raw.replaceAll("\\s+", " ").trim();
        return s.length() > 42 ? s.substring(0, 42) : s;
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

    public static Category detectExtendedCategory(String line) {
        String lower = line.toLowerCase(TR_LOCALE);
        if (lower.contains("migros") || lower.contains("carrefour") || lower.contains("bim")
                || lower.contains("a101") || lower.contains("netflix") || lower.contains("spotify")
                || lower.contains("aidat") || lower.contains("market") || lower.contains("şok")) {
            return Category.DIGER;
        }
        if (lower.contains("kira")) return Category.KIRA;
        if (lower.contains("turkcell") || lower.contains("vodafone") || lower.contains("türk telekom")) return Category.TELEFON;
        if (lower.contains("turknet") || lower.contains("türknet") || lower.contains("superonline") || lower.contains("fiber")) return Category.INTERNET;
        if (lower.contains("igdaş") || lower.contains("igdas") || lower.contains("doğalgaz") || lower.contains("başkentgaz")) return Category.DOGALGAZ;
        if (lower.contains("iski") || lower.contains("aski") || lower.contains("izsu") || lower.contains("su faturası")) return Category.SU;
        if (lower.contains("ck") || lower.contains("enerjisa") || lower.contains("elektrik") || lower.contains("boğaziçi")) return Category.ELEKTRIK;
        return Category.DIGER;
    }

    private static String extractMerchantDescription(String line) {
        char delim = line.indexOf(';') >= 0 ? ';' : (line.indexOf('\t') >= 0 ? '\t' : ',');
        String[] cols = CsvCodec.parseLine(line, delim);
        if (cols.length >= 2) {
            for (String col : cols) {
                String c = col.trim();
                if (c.length() >= 3 && !c.matches("\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}")
                        && !c.matches("[+-]?[\\d.,\\s]+(?:TL|₺)?")) {
                    return c.length() > 42 ? c.substring(0, 42) : c;
                }
            }
        }
        String stripped = line.replaceAll("\\b\\d{1,4}[./-]\\d{1,2}[./-]\\d{1,4}\\b", "")
                .replaceAll("[+-]?[\\d.,]+\\s*(?:TL|₺)", "")
                .replaceAll("[,;\\t|]+", " ")
                .trim();
        if (stripped.isEmpty()) return "Banka İşlemi";
        return stripped.length() > 42 ? stripped.substring(0, 42) : stripped;
    }
}
