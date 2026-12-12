package com.fatura.model;

import com.fatura.storage.ExchangeRateService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Multi-line & single-line Smart Paste parser for Turkish bank / utility SMS & e-invoice texts,
 * with currency detection (TRY/USD/EUR) and duplicate detection against existing bills.
 */
public final class SmartBillParser {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    public static class ParseResult {
        public Category category;
        public String title;
        public Double amount;
        public String currency = ExchangeRateService.CURRENCY_TRY;
        public LocalDate dueDate;
        public Double consumption;
        public String paymentMethod;
        public String note;
        public boolean duplicateDetected = false;

        public boolean hasAnyMatch() {
            return amount != null || dueDate != null || (title != null && !title.isEmpty()) || consumption != null;
        }
    }

    private SmartBillParser() {}

    public static List<ParseResult> parseMultiple(String rawText, List<Bill> existingBills, ExchangeRateService fx) {
        List<ParseResult> results = new ArrayList<>();
        if (rawText == null || rawText.trim().isEmpty()) return results;

        String[] lines = rawText.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            ParseResult item = parse(trimmed);
            if (item.hasAnyMatch() && item.amount != null) {
                if (item.category == null) item.category = Category.DIGER;
                if (item.title == null || item.title.isEmpty()) item.title = item.category.getDisplayName();
                if (item.dueDate == null) item.dueDate = LocalDate.now();
                double amtTry = (fx != null) ? fx.convertToTry(item.amount, item.currency) : item.amount;
                item.duplicateDetected = isDuplicate(item.dueDate, item.title, amtTry, item.amount, existingBills);
                results.add(item);
            }
        }
        return results;
    }

    public static boolean isDuplicate(LocalDate date, String title, double amountTry, double rawAmount, List<Bill> existingBills) {
        if (existingBills == null || date == null || title == null) return false;
        String normTitle = title.trim().toLowerCase(TR_LOCALE);
        for (Bill b : existingBills) {
            if (!date.equals(b.getDueDate())) continue;
            String bTitle = b.getTitle().trim().toLowerCase(TR_LOCALE);
            boolean sameTitle = bTitle.equals(normTitle) || bTitle.contains(normTitle) || normTitle.contains(bTitle);
            boolean sameAmt = Math.abs(b.getAmount() - amountTry) < 0.05
                    || Math.abs(b.getOriginalAmount() - rawAmount) < 0.05;
            if (sameTitle && sameAmt) {
                return true;
            }
        }
        return false;
    }

    public static ParseResult parse(String rawText) {
        ParseResult res = new ParseResult();
        if (rawText == null || rawText.trim().isEmpty()) {
            return res;
        }

        String text = rawText.trim();
        String lower = text.toLowerCase(TR_LOCALE);

        // 1. Extract Amount & Currency ($20, 10 EUR, 1.450,75 TL, 599,90₺)
        Pattern pDollarPrefix = Pattern.compile("\\$\\s*(\\d+(?:[.,]\\d{1,2})?)");
        Matcher mDollar = pDollarPrefix.matcher(text);
        if (mDollar.find()) {
            try {
                res.amount = Bill.parseFlexibleAmount(mDollar.group(1));
                res.currency = ExchangeRateService.CURRENCY_USD;
            } catch (Exception ignored) {}
        }

        if (res.amount == null) {
            Pattern pEuroPrefix = Pattern.compile("€\\s*(\\d+(?:[.,]\\d{1,2})?)");
            Matcher mEuro = pEuroPrefix.matcher(text);
            if (mEuro.find()) {
                try {
                    res.amount = Bill.parseFlexibleAmount(mEuro.group(1));
                    res.currency = ExchangeRateService.CURRENCY_EUR;
                } catch (Exception ignored) {}
            }
        }

        if (res.amount == null) {
            Pattern pCurrency = Pattern.compile("(?i)(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(TL|₺|USD|\\$|EUR|€)");
            Matcher mCur = pCurrency.matcher(text);
            if (mCur.find()) {
                try {
                    res.amount = Bill.parseFlexibleAmount(mCur.group(1));
                    res.currency = ExchangeRateService.normalizeCurrency(mCur.group(2));
                } catch (Exception ignored) {}
            } else {
                Pattern pLabelAmt = Pattern.compile("(?i)(?:tutar[ıi]?|bedel[i]?|ödenecek|fatura)\\s*[:=]?\\s*(\\d+(?:[.,]\\d+)*)");
                Matcher mLab = pLabelAmt.matcher(text);
                if (mLab.find()) {
                    try {
                        res.amount = Bill.parseFlexibleAmount(mLab.group(1));
                    } catch (Exception ignored) {}
                }
            }
        }

        // 2. Extract Due Date (yyyy-MM-dd, dd.MM.yyyy, dd/MM/yyyy)
        Pattern pIsoDate = Pattern.compile("\\b(\\d{4}-\\d{1,2}-\\d{1,2})\\b");
        Matcher mIso = pIsoDate.matcher(text);
        if (mIso.find()) {
            try {
                res.dueDate = Bill.parseFlexibleDate(mIso.group(1));
            } catch (Exception ignored) {}
        }
        if (res.dueDate == null) {
            Pattern pTrDate = Pattern.compile("\\b(\\d{1,2}[./]\\d{1,2}[./]\\d{4})\\b");
            Matcher mTr = pTrDate.matcher(text);
            while (mTr.find()) {
                try {
                    res.dueDate = Bill.parseFlexibleDate(mTr.group(1));
                    break;
                } catch (Exception ignored) {}
            }
        }

        // 3. Extract Consumption (kWh / m3 / m³)
        Pattern pCons = Pattern.compile("(?i)(\\d+(?:[.,]\\d+)?)\\s*(?:kwh|m3|m³)");
        Matcher mCons = pCons.matcher(text);
        if (mCons.find()) {
            try {
                res.consumption = Bill.parseFlexibleAmount(mCons.group(1));
            } catch (Exception ignored) {}
        }

        // 4. Detect Vendor & Category
        if (lower.contains("boğaziçi") || lower.contains("bogazici") || lower.contains("ck ")) {
            res.category = Category.ELEKTRIK;
            res.title = "CK Boğaziçi Elektrik";
        } else if (lower.contains("enerjisa")) {
            res.category = Category.ELEKTRIK;
            res.title = "Enerjisa Elektrik";
        } else if (lower.contains("bedaş") || lower.contains("bedas") || lower.contains("ayedaş") || lower.contains("elektrik")) {
            res.category = Category.ELEKTRIK;
            res.title = "Elektrik Faturası";
        } else if (lower.contains("igdaş") || lower.contains("igdas")) {
            res.category = Category.DOGALGAZ;
            res.title = "İGDAŞ Doğalgaz";
        } else if (lower.contains("başkentgaz") || lower.contains("baskentgaz") || lower.contains("doğalgaz") || lower.contains("dogalgaz")) {
            res.category = Category.DOGALGAZ;
            res.title = "Doğalgaz Faturası";
        } else if (lower.contains("iski") || lower.contains("İSKİ".toLowerCase(TR_LOCALE))) {
            res.category = Category.SU;
            res.title = "İSKİ Su Faturası";
        } else if (lower.contains("aski") || lower.contains("izsu") || lower.contains("su fatura") || lower.contains("su tüketim")) {
            res.category = Category.SU;
            res.title = "Su Faturası";
        } else if (lower.contains("turknet") || lower.contains("türknet")) {
            res.category = Category.INTERNET;
            res.title = "TurkNet GigaFiber";
        } else if (lower.contains("superonline") || lower.contains("ttnet") || lower.contains("fiber") || lower.contains("internet")) {
            res.category = Category.INTERNET;
            res.title = "Ev İnterneti";
        } else if (lower.contains("turkcell")) {
            res.category = Category.TELEFON;
            res.title = "Turkcell Mobil";
        } else if (lower.contains("vodafone")) {
            res.category = Category.TELEFON;
            res.title = "Vodafone Mobil";
        } else if (lower.contains("türk telekom") || lower.contains("turk telekom") || lower.contains("mobil hat")) {
            res.category = Category.TELEFON;
            res.title = "Mobil Hat Faturası";
        } else if (lower.contains("kira")) {
            res.category = Category.KIRA;
            res.title = "Konut Kirası";
        } else if (lower.contains("aidat") || lower.contains("site yönetim")) {
            res.category = Category.DIGER;
            res.title = "Site Yönetim Aidatı";
        } else if (lower.contains("google") || lower.contains("chatgpt") || lower.contains("openai") || lower.contains("spotify") || lower.contains("netflix")) {
            res.category = Category.DIGER;
            res.title = extractShortVendor(text);
        }

        // 5. Payment method hint
        if (lower.contains("otomatik") || lower.contains("talimat")) {
            res.paymentMethod = Bill.PAYMENT_AUTO;
        } else if (lower.contains("kredi kart")) {
            res.paymentMethod = Bill.PAYMENT_CARD;
        } else if (lower.contains("havale") || lower.contains("eft")) {
            res.paymentMethod = Bill.PAYMENT_BANK;
        }

        res.note = "SMS/E-Fatura metninden otomatik ayrıştırıldı";
        return res;
    }

    private static String extractShortVendor(String raw) {
        String[] words = raw.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(3, words.length); i++) {
            if (words[i].matches(".*\\d.*")) break;
            if (sb.length() > 0) sb.append(" ");
            sb.append(words[i]);
        }
        return sb.length() > 0 ? sb.toString() : "Dijital Abonelik";
    }
}
