package com.fatura.model;

import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Regex-based Smart Paste parser for Turkish bank / utility SMS & e-invoice texts.
 */
public final class SmartBillParser {
    private static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");

    public static class ParseResult {
        public Category category;
        public String title;
        public Double amount;
        public LocalDate dueDate;
        public Double consumption;
        public String paymentMethod;
        public String note;

        public boolean hasAnyMatch() {
            return amount != null || dueDate != null || (title != null && !title.isEmpty()) || consumption != null;
        }
    }

    private SmartBillParser() {}

    public static ParseResult parse(String rawText) {
        ParseResult res = new ParseResult();
        if (rawText == null || rawText.trim().isEmpty()) {
            return res;
        }

        String text = rawText.trim();
        String lower = text.toLowerCase(TR_LOCALE);

        // 1. Extract Amount (e.g. "1.450,75 TL", "599,90₺", "Tutar: 2350 TL")
        Pattern pCurrency = Pattern.compile("(?i)(\\d{1,3}(?:[.,]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(?:TL|₺)");
        Matcher mCur = pCurrency.matcher(text);
        if (mCur.find()) {
            try {
                res.amount = Bill.parseFlexibleAmount(mCur.group(1));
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

        // 2. Extract Due Date (dd.MM.yyyy, dd/MM/yyyy, yyyy-MM-dd)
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
}
