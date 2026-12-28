package com.fatura.server;

import java.util.*;

/**
 * Lightweight zero-dependency UTF-8 JSON serializer and parser for the local Monetra REST API.
 * Strictly Java 8 compatible.
 */
public final class JsonCodec {
    private JsonCodec() {}

    public static String stringify(Object value) {
        StringBuilder sb = new StringBuilder(256);
        appendJson(sb, value);
        return sb.toString();
    }

    private static void appendJson(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("null");
            return;
        }
        if (value instanceof Boolean || value instanceof Integer || value instanceof Long) {
            sb.append(value.toString());
            return;
        }
        if (value instanceof Double || value instanceof Float) {
            double d = ((Number) value).doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                sb.append("0");
            } else if (d == Math.rint(d) && Math.abs(d) < 1e15) {
                sb.append(Long.toString((long) d));
            } else {
                sb.append(Double.toString(Math.round(d * 10000.0) / 10000.0));
            }
            return;
        }
        if (value instanceof Number) {
            sb.append(value.toString());
            return;
        }
        if (value instanceof String) {
            appendEscapedString(sb, (String) value);
            return;
        }
        if (value instanceof Map<?, ?>) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) value).entrySet()) {
                if (e.getKey() == null) continue;
                if (!first) sb.append(',');
                first = false;
                appendEscapedString(sb, String.valueOf(e.getKey()));
                sb.append(':');
                appendJson(sb, e.getValue());
            }
            sb.append('}');
            return;
        }
        if (value instanceof Iterable<?>) {
            sb.append('[');
            boolean first = true;
            for (Object item : (Iterable<?>) value) {
                if (!first) sb.append(',');
                first = false;
                appendJson(sb, item);
            }
            sb.append(']');
            return;
        }
        if (value instanceof double[]) {
            double[] arr = (double[]) value;
            sb.append('[');
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(',');
                appendJson(sb, arr[i]);
            }
            sb.append(']');
            return;
        }
        if (value instanceof int[]) {
            int[] arr = (int[]) value;
            sb.append('[');
            for (int i = 0; i < arr.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(arr[i]);
            }
            sb.append(']');
            return;
        }
        appendEscapedString(sb, String.valueOf(value));
    }

    private static void appendEscapedString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new LinkedHashMap<String, Object>();
        }
        Object parsed = parse(json);
        if (parsed instanceof Map<?, ?>) {
            return (Map<String, Object>) parsed;
        }
        return new LinkedHashMap<String, Object>();
    }

    public static Object parse(String json) {
        if (json == null) return null;
        return new Parser(json).parseValue();
    }

    public static String str(Map<String, Object> map, String key, String def) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return def;
        return String.valueOf(map.get(key));
    }

    public static double num(Map<String, Object> map, String key, double def) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return def;
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).doubleValue();
        try {
            String raw = String.valueOf(v).trim().replace("₺", "").replace(" ", "");
            if (raw.contains(",") && !raw.contains(".")) {
                raw = raw.replace(',', '.');
            } else if (raw.contains(",") && raw.contains(".")) {
                raw = raw.replace(".", "").replace(',', '.');
            }
            return Double.parseDouble(raw);
        } catch (Exception e) {
            return def;
        }
    }

    public static int integer(Map<String, Object> map, String key, int def) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return def;
        Object v = map.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean bool(Map<String, Object> map, String key, boolean def) {
        if (map == null || !map.containsKey(key) || map.get(key) == null) return def;
        Object v = map.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        return "true".equalsIgnoreCase(String.valueOf(v).trim());
    }

    private static final class Parser {
        private final String s;
        private int pos = 0;

        Parser(String s) {
            this.s = s;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= s.length()) return null;
            char c = s.charAt(pos);
            if (c == '{') return parseMap();
            if (c == '[') return parseList();
            if (c == '"') return parseString();
            if (c == 't' || c == 'f') return parseBoolean();
            if (c == 'n') return parseNull();
            return parseNumber();
        }

        Map<String, Object> parseMap() {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            pos++; // '{'
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < s.length()) {
                skipWhitespace();
                String key = (pos < s.length() && s.charAt(pos) == '"') ? parseString() : "";
                skipWhitespace();
                if (pos < s.length() && s.charAt(pos) == ':') pos++;
                Object val = parseValue();
                map.put(key, val);
                skipWhitespace();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else {
                    if (pos < s.length() && s.charAt(pos) == '}') pos++;
                    break;
                }
            }
            return map;
        }

        List<Object> parseList() {
            List<Object> list = new ArrayList<Object>();
            pos++; // '['
            skipWhitespace();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < s.length()) {
                list.add(parseValue());
                skipWhitespace();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else {
                    if (pos < s.length() && s.charAt(pos) == ']') pos++;
                    break;
                }
            }
            return list;
        }

        String parseString() {
            pos++; // '"'
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') break;
                if (c == '\\' && pos < s.length()) {
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            if (pos + 4 <= s.length()) {
                                try {
                                    int cp = Integer.parseInt(s.substring(pos, pos + 4), 16);
                                    sb.append((char) cp);
                                    pos += 4;
                                } catch (Exception ignored) {}
                            }
                            break;
                        default: sb.append(esc); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        Boolean parseBoolean() {
            if (s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            return Boolean.FALSE;
        }

        Object parseNull() {
            if (s.startsWith("null", pos)) {
                pos += 4;
            }
            return null;
        }

        Number parseNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                    pos++;
                } else {
                    break;
                }
            }
            String token = s.substring(start, pos);
            try {
                if (token.indexOf('.') >= 0 || token.indexOf('e') >= 0 || token.indexOf('E') >= 0) {
                    return Double.parseDouble(token);
                }
                long l = Long.parseLong(token);
                if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) {
                    return (int) l;
                }
                return l;
            } catch (Exception e) {
                return 0.0;
            }
        }

        void skipWhitespace() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }
    }
}
