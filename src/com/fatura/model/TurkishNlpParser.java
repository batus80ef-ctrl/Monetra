package com.fatura.model;

import com.fatura.storage.ExchangeRateService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modular Regex + Rule-Based Turkish Natural Language Quick-Entry Parser for Spotlight (Ctrl+K).
 * Parses expressions such as:
 * - "dün doğalgaza 2350 tl ödedim otomatik talimat"
 * - "market 420,50 karttan"
 * - "yarın su faturası 450 tl"
 */
public final class TurkishNlpParser {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    private static final Pattern EXPLICIT_DATE = Pattern.compile("\\b(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})\\b|\\b(\\d{4})[./-](\\d{1,2})[./-](\\d{1,2})\\b");
    private static final Pattern AMOUNT_CURRENCY = Pattern.compile(
            "(?:\\$\\s*(\\d+(?:[.,]\\d{1,2})?))|" +
            "(?:€\\s*(\\d+(?:[.,]\\d{1,2})?))|" +
            "(\\d+(?:\\.\\d{3})*(?:,\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(?:tl|₺|lira|usd|dolar|eur|euro)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BARE_NUMBER = Pattern.compile("(?<![\\d./-])(\\d{1,3}(?:\\.\\d{3})*(?:,\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)(?![\\d./-])");

    public static class ParsedCommand {
        public String rawInput = "";
        public Category category = Category.DIGER;
        public boolean categoryExplicit = false;
        public String title = "";
        public Double amount = null;
        public String currency = ExchangeRateService.CURRENCY_TRY;
        public LocalDate date = LocalDate.now();
        public String status = Bill.STATUS_PENDING;
        public String paymentMethod = Bill.PAYMENT_AUTO;
        public boolean accountPreferCard = false;
        public String description = "Spotlight Hızlı Giriş";

        public boolean isValidQuickEntry() {
            return amount != null && amount > 0 && (categoryExplicit || (title != null && !title.isEmpty()));
        }

        public String summaryLine() {
            if (!isValidQuickEntry()) return "";
            String curSym = ExchangeRateService.CURRENCY_USD.equals(currency) ? "$"
                    : (ExchangeRateService.CURRENCY_EUR.equals(currency) ? "€" : "₺");
            return String.format(TR_LOCALE, "%s • %,.2f %s • %s • %s",
                    category.getDisplayName(), amount, curSym,
                    date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                    status);
        }
    }

    private TurkishNlpParser() {
    }

    public static ParsedCommand parse(String rawInput, LocalDate referenceDate) {
        ParsedCommand cmd = new ParsedCommand();
        LocalDate ref = (referenceDate != null) ? referenceDate : LocalDate.now();
        cmd.date = ref;
        if (rawInput == null || rawInput.trim().isEmpty()) {
            return cmd;
        }
        String text = rawInput.trim();
        cmd.rawInput = text;
        String lower = text.toLowerCase(TR_LOCALE);

        // Reject filter-only prefixes like >1000
        if (lower.startsWith(">") || lower.startsWith("<")) {
            return cmd;
        }

        // 1. Date resolution (strips matched explicit date before number search)
        String textForAmount = text;
        Matcher dateMatcher = EXPLICIT_DATE.matcher(text);
        if (dateMatcher.find()) {
            LocalDate parsedDate = parseMatchedDate(dateMatcher);
            if (parsedDate != null) {
                cmd.date = parsedDate;
                textForAmount = textForAmount.substring(0, dateMatcher.start()) + " " + textForAmount.substring(dateMatcher.end());
            }
        } else if (containsWord(lower, "evvelsi gün") || containsWord(lower, "önceki gün")) {
            cmd.date = ref.minusDays(2);
        } else if (containsWord(lower, "dün") || containsWord(lower, "dun")) {
            cmd.date = ref.minusDays(1);
        } else if (containsWord(lower, "öbür gün") || containsWord(lower, "obur gun")) {
            cmd.date = ref.plusDays(2);
        } else if (containsWord(lower, "yarın") || containsWord(lower, "yarin")) {
            cmd.date = ref.plusDays(1);
        } else if (containsWord(lower, "bugün") || containsWord(lower, "bugun")) {
            cmd.date = ref;
        }

        // 2. Category & Merchant/Title extraction
        String customBrand = null;
        if (containsAny(lower, "doğalgaz", "dogalgaz", "igdaş", "igdas", "başkentgaz", "kombi", "gaz")) {
            cmd.category = Category.DOGALGAZ;
            cmd.categoryExplicit = true;
            if (lower.contains("igdaş") || lower.contains("igdas")) customBrand = "İGDAŞ Doğalgaz";
            else if (lower.contains("başkentgaz")) customBrand = "BaşkentGaz Doğalgaz";
        } else if (containsAny(lower, "elektrik", "elektri", "enerjisa", "boğaziçi", "ck ", "tedaş", "gediz", "toroslar")) {
            cmd.category = Category.ELEKTRIK;
            cmd.categoryExplicit = true;
            if (lower.contains("enerjisa")) customBrand = "Enerjisa Elektrik";
            else if (lower.contains("boğaziçi") || lower.contains("ck ")) customBrand = "CK Boğaziçi Elektrik";
        } else if (containsAny(lower, "iski", "aski", "suya", "su ", "suyu", "su faturası", "izsu", "buski") || containsWord(lower, "su")) {
            cmd.category = Category.SU;
            cmd.categoryExplicit = true;
            if (lower.contains("iski") || lower.contains("İski")) customBrand = "İSKİ Su Faturası";
            else if (lower.contains("aski")) customBrand = "ASKİ Su Faturası";
        } else if (containsAny(lower, "internet", "turknet", "türknet", "superonline", "kablonet", "fiber", "modem")) {
            cmd.category = Category.INTERNET;
            cmd.categoryExplicit = true;
            if (lower.contains("turknet") || lower.contains("türknet")) customBrand = "TurkNet İnternet";
            else if (lower.contains("superonline")) customBrand = "Superonline İnternet";
        } else if (containsAny(lower, "telefon", "turkcell", "vodafone", "türk telekom", "avea", "gsm", "mobil")) {
            cmd.category = Category.TELEFON;
            cmd.categoryExplicit = true;
            if (lower.contains("turkcell")) customBrand = "Turkcell Mobil";
            else if (lower.contains("vodafone")) customBrand = "Vodafone Mobil";
        } else if (containsAny(lower, "kira", "ev sahibi", "apartman")) {
            cmd.category = Category.KIRA;
            cmd.categoryExplicit = true;
        } else if (containsAny(lower, "market", "migros", "bim", "a101", "şok", "carrefour", "aidat", "diğer", "diger", "netflix", "spotify", "youtube", "yemek", "kargo")) {
            cmd.category = Category.DIGER;
            cmd.categoryExplicit = true;
            if (lower.contains("migros")) customBrand = "Migros Market";
            else if (lower.contains("market")) customBrand = "Market Harcaması";
            else if (lower.contains("aidat")) customBrand = "Site Aidatı";
            else if (lower.contains("netflix")) customBrand = "Netflix Aboneliği";
            else if (lower.contains("spotify")) customBrand = "Spotify Aboneliği";
            else if (lower.contains("bim")) customBrand = "BİM Market";
            else if (lower.contains("a101")) customBrand = "A101 Market";
        }

        if (customBrand != null) {
            cmd.title = customBrand;
        } else if (cmd.categoryExplicit) {
            cmd.title = cmd.category == Category.KIRA ? "Konut Kirası" : (cmd.category.getDisplayName() + " Faturası");
        }

        // 3. Amount & Currency extraction
        Matcher mCur = AMOUNT_CURRENCY.matcher(textForAmount);
        if (mCur.find()) {
            String numStr = mCur.group(1) != null ? mCur.group(1)
                    : (mCur.group(2) != null ? mCur.group(2) : mCur.group(3));
            String full = mCur.group(0).toLowerCase(TR_LOCALE);
            if (mCur.group(1) != null || full.contains("usd") || full.contains("dolar")) {
                cmd.currency = ExchangeRateService.CURRENCY_USD;
            } else if (mCur.group(2) != null || full.contains("eur") || full.contains("euro")) {
                cmd.currency = ExchangeRateService.CURRENCY_EUR;
            } else {
                cmd.currency = ExchangeRateService.CURRENCY_TRY;
            }
            cmd.amount = parseSafeNumber(numStr);
        } else {
            Matcher mBare = BARE_NUMBER.matcher(textForAmount);
            while (mBare.find()) {
                Double candidate = parseSafeNumber(mBare.group(1));
                if (candidate != null && candidate > 0) {
                    cmd.amount = candidate;
                    break;
                }
            }
        }

        // 4. Payment Method & Tag
        if (containsAny(lower, "otomatik talimat", "otomatik ödeme", "otomatik odeme", "talimat")) {
            cmd.paymentMethod = Bill.PAYMENT_AUTO;
        } else if (containsAny(lower, "karttan", "kredi kartı", "kredi karti", "kartla", "kart")) {
            cmd.paymentMethod = Bill.PAYMENT_CARD;
            cmd.accountPreferCard = true;
        } else if (containsAny(lower, "havale", "eft", "hesaptan", "bankadan", "banka")) {
            cmd.paymentMethod = Bill.PAYMENT_BANK;
        } else if (containsAny(lower, "nakit", "elden")) {
            cmd.paymentMethod = Bill.PAYMENT_CASH;
        } else {
            cmd.paymentMethod = (cmd.category == Category.KIRA) ? Bill.PAYMENT_BANK : Bill.PAYMENT_AUTO;
        }

        // 5. Status detection
        boolean explicitPaid = containsAny(lower, "ödedim", "odedim", "ödendi", "odendi", "yatırdım", "yatirdim", "yapıldı", "ödeme yaptım");
        boolean explicitPending = containsAny(lower, "bekleyen", "bekliyor", "ödenecek", "odenecek", "vade", "vadesi", "son ödeme");
        if (explicitPaid) {
            cmd.status = Bill.STATUS_PAID;
        } else if (explicitPending || cmd.date.isAfter(ref)) {
            cmd.status = Bill.STATUS_PENDING;
        } else if (containsAny(lower, "karttan", "kartla", "hesaptan", "nakit")) {
            cmd.status = Bill.STATUS_PAID;
        } else {
            cmd.status = Bill.STATUS_PENDING;
        }

        if (lower.contains("otomatik talimat")) {
            cmd.description = "Hızlı Giriş • Otomatik Talimat";
        } else if (cmd.accountPreferCard) {
            cmd.description = "Hızlı Giriş • Kredi Kartı Harcaması";
        } else {
            cmd.description = "Hızlı Giriş • Ctrl+K Akıllı Ayrıştırıcı";
        }

        return cmd;
    }

    private static LocalDate parseMatchedDate(Matcher m) {
        try {
            if (m.group(1) != null) {
                int d = Integer.parseInt(m.group(1));
                int mo = Integer.parseInt(m.group(2));
                int y = Integer.parseInt(m.group(3));
                return LocalDate.of(y, mo, d);
            }
            if (m.group(4) != null) {
                int y = Integer.parseInt(m.group(4));
                int mo = Integer.parseInt(m.group(5));
                int d = Integer.parseInt(m.group(6));
                return LocalDate.of(y, mo, d);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Double parseSafeNumber(String raw) {
        try {
            double v = Bill.parseFlexibleAmount(raw);
            return v > 0 ? v : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private static boolean containsWord(String lower, String phrase) {
        return lower.equals(phrase)
                || lower.startsWith(phrase + " ")
                || lower.endsWith(" " + phrase)
                || lower.contains(" " + phrase + " ");
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }
}
