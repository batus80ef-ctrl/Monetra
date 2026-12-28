package com.fatura.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Strict RFC-4180 CSV parser/serializer with configurable delimiters (';', ',', '\t')
 * and Excel formula-injection protection on exported string cells.
 */
public final class CsvCodec {
    private CsvCodec() {}

    public static String escape(String field) {
        if (field == null) {
            return "";
        }
        boolean needsQuotes = field.indexOf(';') >= 0
                || field.indexOf(',') >= 0
                || field.indexOf('"') >= 0
                || field.indexOf('\n') >= 0
                || field.indexOf('\r') >= 0;

        if (!needsQuotes) {
            return field;
        }
        return "\"" + field.replace("\"", "\"\"") + "\"";
    }

    /**
     * Neutralizes spreadsheet formula injection (CWE-1236) before escaping for Excel CSV exports.
     */
    public static String sanitizeFormulaCell(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }

    public static String escapeSafeExport(String field) {
        return escape(sanitizeFormulaCell(field));
    }

    public static String[] parseLine(String line) {
        return parseLine(line, ';');
    }

    public static String[] parseLine(String line, char delimiter) {
        if (line == null) {
            return new String[0];
        }
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    if (current.length() == 0) {
                        inQuotes = true;
                    } else {
                        current.append(ch);
                    }
                } else if (ch == delimiter) {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }
        fields.add(current.toString());
        return fields.toArray(new String[0]);
    }

    /**
     * Full RFC-4180 multi-line record state-machine parser.
     */
    public static List<String[]> parseRecords(String rawText, char delimiter) {
        List<String[]> records = new ArrayList<>();
        if (rawText == null || rawText.isEmpty()) {
            return records;
        }
        String clean = rawText.startsWith("\uFEFF") ? rawText.substring(1) : rawText;

        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < clean.length() && clean.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else {
                if (ch == '"') {
                    if (field.length() == 0) {
                        inQuotes = true;
                    } else {
                        field.append(ch);
                    }
                } else if (ch == delimiter) {
                    currentRow.add(field.toString());
                    field.setLength(0);
                } else if (ch == '\r') {
                    if (i + 1 < clean.length() && clean.charAt(i + 1) == '\n') {
                        i++;
                    }
                    currentRow.add(field.toString());
                    field.setLength(0);
                    records.add(currentRow.toArray(new String[0]));
                    currentRow.clear();
                } else if (ch == '\n') {
                    currentRow.add(field.toString());
                    field.setLength(0);
                    records.add(currentRow.toArray(new String[0]));
                    currentRow.clear();
                } else {
                    field.append(ch);
                }
            }
        }

        if (field.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(field.toString());
            records.add(currentRow.toArray(new String[0]));
        }
        return records;
    }
}
