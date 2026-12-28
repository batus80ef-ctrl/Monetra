package com.fatura.storage;

import com.fatura.analytics.TelemetryRegistry;
import com.fatura.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a realistic 12-Month Seasonal Historical Dataset (e.g., Aralık 2025 – Kasım 2026)
 * featuring authentic winter gas peaks, summer cooling electricity spikes, occasional irregular
 * expenses, and steady salary growth for both Presentation Demo Mode and Sample Loading.
 */
public final class DemoDataFactory {
    private DemoDataFactory() {}

    public static class SeasonalDataset {
        public final List<Bill> bills = new ArrayList<>();
        public final List<Income> incomes = new ArrayList<>();
    }

    public static SeasonalDataset build12MonthSeasonalDataset(YearMonth anchorMonth) {
        YearMonth anchor = (anchorMonth != null) ? anchorMonth : YearMonth.of(2026, 11);
        SeasonalDataset ds = new SeasonalDataset();

        // Seasonal electricity (kWh) & natural gas (m3) curves across 12 months (index 0 = oldest, 11 = anchor)
        double[] gasConsCurve = { 265, 310, 275, 165, 95, 48, 32, 28, 30, 42, 115, 275 };
        double[] elecConsCurve = { 320, 345, 310, 265, 240, 255, 365, 435, 455, 330, 320, 460 };
        double[] waterConsCurve = { 14, 14, 15, 15, 16, 17, 18, 19, 18, 16, 17, 18 };

        for (int idx = 0; idx < 12; idx++) {
            int offset = 11 - idx;
            YearMonth ym = anchor.minusMonths(offset);
            String ymCode = String.format("%04d%02d", ym.getYear(), ym.getMonthValue());
            boolean isAnchor = (offset == 0);

            // 1. Steady salary growth + seasonal bonuses
            double baseSalary = (idx < 3) ? 38000.0 : (idx < 6) ? 40500.0 : (idx < 10) ? 42500.0 : 43500.0;
            ds.incomes.add(new Income("GLR-" + ymCode + "-1", ym, "Maaş Geliri", baseSalary, Income.STATUS_RECEIVED));
            if (idx == 3 || idx == 9) {
                ds.incomes.add(new Income("GLR-" + ymCode + "-2", ym, "Performans Primi", 3500.0, Income.STATUS_RECEIVED));
            } else if (isAnchor) {
                ds.incomes.add(new Income("GLR-" + ymCode + "-2", ym, "Danışmanlık / Ek Gelir", 4000.0, Income.STATUS_RECEIVED));
            }

            // 2. Fixed Housing & Telecom (slight mid-year rent contract adjustment)
            double rentAmt = (idx < 5) ? 17500.0 : 18500.0;
            ds.bills.add(new Bill("KIRA-" + ymCode, Category.KIRA, "Konut Kirası",
                    rentAmt, ym.atDay(1), Bill.STATUS_PAID, "Banka otomatik kira transferi", Bill.PAYMENT_BANK, 0));

            ds.bills.add(new Bill("TNET-" + ymCode, Category.INTERNET, "TurkNet GigaFiber 1000",
                    599.90, ym.atDay(5), Bill.STATUS_PAID, "Sabit fiber ev interneti", Bill.PAYMENT_AUTO, 0));

            double phoneAmt = (idx >= 8) ? 480.00 : 430.00;
            ds.bills.add(new Bill("TCEL-" + ymCode, Category.TELEFON, "Turkcell Platinum 30GB",
                    phoneAmt, ym.atDay(8), Bill.STATUS_PAID, "Mobil iletişim hattı", Bill.PAYMENT_AUTO, 0));

            ds.bills.add(new Bill("AIDAT-" + ymCode, Category.DIGER, "Site Yönetim Aidatı",
                    1250.00, ym.atDay(3), Bill.STATUS_PAID, "Site ortak gider ve güvenlik", Bill.PAYMENT_AUTO, 0));

            // 3. Electricity (Summer cooling & Winter peak)
            double eCons = elecConsCurve[idx];
            double eAmt = isAnchor ? 1450.00 : Math.round((eCons * 2.95 + (idx >= 7 && idx <= 8 ? 115.0 : 0.0)) * 100.0) / 100.0;
            ds.bills.add(new Bill("CK-" + ymCode, Category.ELEKTRIK, "CK Boğaziçi Elektrik",
                    eAmt, ym.atDay(15), isAnchor ? Bill.STATUS_PENDING : Bill.STATUS_PAID,
                    isAnchor ? "Yüksek kademeli kış tüketimi" : (idx >= 7 && idx <= 8 ? "Yaz klima yoğun tüketim" : "Dönem elektrik faturası"),
                    isAnchor ? Bill.PAYMENT_CARD : Bill.PAYMENT_AUTO, eCons));

            // 4. Natural Gas (Winter heating peak & low summer baseline)
            double gCons = gasConsCurve[idx];
            double gAmt = isAnchor ? 2350.00 : (offset == 1 ? 750.00 : Math.round((gCons * 7.85 + 65.0) * 100.0) / 100.0);
            ds.bills.add(new Bill("IGDAS-" + ymCode, Category.DOGALGAZ, "İGDAŞ Doğalgaz",
                    gAmt, ym.atDay(24), isAnchor ? Bill.STATUS_PENDING : Bill.STATUS_PAID,
                    isAnchor ? "Kış kombi yoğun tüketimi" : (gCons > 150 ? "Kış ısınma tüketimi" : "Sıcak su ve ocak kullanımı"),
                    isAnchor ? Bill.PAYMENT_CARD : Bill.PAYMENT_AUTO, gCons));

            // 5. Water
            double wCons = waterConsCurve[idx];
            double wAmt = isAnchor ? 420.00 : Math.round((wCons * 23.2) * 100.0) / 100.0;
            ds.bills.add(new Bill("ISKI-" + ymCode, Category.SU, "İSKİ Su Faturası",
                    wAmt, ym.atDay(19), Bill.STATUS_PAID,
                    "Belediye şebeke su kullanımı", Bill.PAYMENT_AUTO, wCons));

            // 6. Occasional irregular expenses across the 12-month timeline
            if (idx == 0) {
                ds.bills.add(new Bill("DGR-" + ymCode + "-BAKIM", Category.DIGER, "Kombi & Petek Kış Bakımı",
                        1150.00, ym.atDay(12), Bill.STATUS_PAID, "Yıllık periyodik bakım gideri", Bill.PAYMENT_CARD, 0));
            } else if (idx == 3) {
                ds.bills.add(new Bill("DGR-" + ymCode + "-SIG", Category.DIGER, "Yıllık Konut & DASK Poliçesi",
                        2150.00, ym.atDay(21), Bill.STATUS_PAID, "Tek seferlik yıllık sigorta", Bill.PAYMENT_CARD, 0));
            } else if (idx == 6) {
                ds.bills.add(new Bill("DGR-" + ymCode + "-SAG", Category.DIGER, "Diş & Sağlık Kontrolü",
                        1680.00, ym.atDay(14), Bill.STATUS_PAID, "Dönemsel sağlık harcaması", Bill.PAYMENT_CARD, 0));
            } else if (idx == 9) {
                ds.bills.add(new Bill("DGR-" + ymCode + "-TEK", Category.DIGER, "Ev Ofis Donanım Bakımı",
                        1420.00, ym.atDay(17), Bill.STATUS_PAID, "Arızi donanım yenileme", Bill.PAYMENT_CARD, 0));
            }
        }
        return ds;
    }

    public static CsvRepository createIsolated12MonthDemoRepo(File tempDir) throws IOException {
        if (tempDir == null) {
            tempDir = Files.createTempDirectory("monetra_demo_v9_").toFile();
        } else if (!tempDir.exists()) {
            tempDir.mkdirs();
        }

        CsvRepository demo = new CsvRepository(tempDir);
        demo.replaceWithSeasonalSampleDataset(YearMonth.of(2026, 11), false);

        // Measure AES-256 PBKDF2 telemetry micro-benchmark on demo start without locking demo files
        VaultCrypto.deriveKey("4040", "bW9uZXRyYV9kZW1vX3NhbHQ=");
        TelemetryRegistry.setLastTrigger("12 Aylık Mevsimsel Sunum Verisi (Ara 2025 – Kas 2026)");
        return demo;
    }

    public static void deleteTempDirQuietly(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] children = dir.listFiles();
        if (children != null) {
            for (File c : children) deleteTempDirQuietly(c);
        }
        dir.delete();
    }
}
