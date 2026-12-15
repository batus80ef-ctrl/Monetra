package com.fatura.storage;

import com.fatura.analytics.TelemetryRegistry;
import com.fatura.model.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Generates an isolated 12-month rich presentation dataset for F11 Live Demo Mode
 * inside a temporary directory so real user CSV files are never touched.
 */
public final class DemoDataFactory {
    private DemoDataFactory() {}

    public static CsvRepository createIsolated12MonthDemoRepo(File tempDir) throws IOException {
        if (tempDir == null) {
            tempDir = Files.createTempDirectory("monetra_demo_v4_").toFile();
        } else if (!tempDir.exists()) {
            tempDir.mkdirs();
        }

        CsvRepository demo = new CsvRepository(tempDir);
        YearMonth anchor = YearMonth.now();

        // Replace default bills cleanly with 12-month realistic presentation series
        for (Bill existing : demo.getBills()) {
            demo.deleteBill(existing.getId());
        }
        for (Income inc : demo.getIncomes()) {
            demo.deleteIncome(inc.getId());
        }

        for (int offset = 11; offset >= 0; offset--) {
            YearMonth ym = anchor.minusMonths(offset);
            int mVal = ym.getMonthValue();
            boolean isCurrent = (offset == 0);
            boolean isWinter = (mVal >= 11 || mVal <= 3);
            boolean isSummer = (mVal >= 6 && mVal <= 8);

            // Monthly Income (+ quarterly consulting bonus)
            demo.saveIncome(new Income("DEMO-INC-" + offset, ym, "Maaş Geliri", 52000.0 + (offset <= 3 ? 4000.0 : 0.0), Income.STATUS_RECEIVED));
            if (offset % 3 == 0) {
                demo.saveIncome(new Income("DEMO-BON-" + offset, ym, "Danışmanlık / Prim", 8500.0, Income.STATUS_RECEIVED));
            }

            // Rent (Fixed)
            demo.saveBill(new Bill("D-KIRA-" + offset, Category.KIRA, "Konut Kirası",
                    21500.0, ym.atDay(1), Bill.STATUS_PAID, "Banka otomatik havale", Bill.PAYMENT_BANK, 0));
            // Internet & Phone (Fixed)
            demo.saveBill(new Bill("D-NET-" + offset, Category.INTERNET, "TurkNet GigaFiber 1000",
                    699.90, ym.atDay(5), Bill.STATUS_PAID, "Ev fiber internet", Bill.PAYMENT_AUTO, 0));
            demo.saveBill(new Bill("D-TEL-" + offset, Category.TELEFON, "Turkcell Platinum",
                    520.00 + (offset == 0 ? 45.0 : 0.0), ym.atDay(9), Bill.STATUS_PAID, "Mobil iletişim", Bill.PAYMENT_AUTO, 0));
            // Electricity (seasonal AC / winter curve)
            double elecCons = isSummer ? 310 : (isCurrent ? 395 : 215);
            double elecAmt = Math.round((elecCons * 3.1 + (offset == 0 ? 220 : 0)) * 100.0) / 100.0;
            demo.saveBill(new Bill("D-ELK-" + offset, Category.ELEKTRIK, "CK Boğaziçi Elektrik",
                    elecAmt, ym.atDay(15), isCurrent ? Bill.STATUS_PENDING : Bill.STATUS_PAID,
                    isCurrent ? "Yoğun kış tüketimi" : "Dönem elektrik faturası", Bill.PAYMENT_CARD, elecCons));
            // Natural Gas (winter spike!)
            double gasCons = isWinter ? (isCurrent ? 285 : 170) : 32;
            double gasAmt = Math.round((gasCons * 8.4 + (isCurrent ? 410 : 0)) * 100.0) / 100.0;
            demo.saveBill(new Bill("D-GAZ-" + offset, Category.DOGALGAZ, "İGDAŞ Doğalgaz",
                    gasAmt, ym.atDay(22), isCurrent ? Bill.STATUS_PENDING : Bill.STATUS_PAID,
                    isCurrent ? "Kombi yüksek kademe" : "Aylık doğalgaz", Bill.PAYMENT_AUTO, gasCons));
            // Water
            double suCons = isCurrent ? 17 : 13;
            double suAmt = Math.round((suCons * 26.5) * 100.0) / 100.0;
            demo.saveBill(new Bill("D-SU-" + offset, Category.SU, "İSKİ Su Faturası",
                    suAmt, ym.atDay(18), Bill.STATUS_PAID, "Belediye su faturası", Bill.PAYMENT_AUTO, suCons));
            // Aidat / Market
            demo.saveBill(new Bill("D-DGR-" + offset, Category.DIGER, "Site Yönetim Aidatı",
                    1450.0, ym.atDay(3), Bill.STATUS_PAID, "Site ortak gider", Bill.PAYMENT_AUTO, 0));
        }

        // Measure AES-256 PBKDF2 telemetry micro-benchmark on demo start without locking demo files
        VaultCrypto.deriveKey("4040", "bW9uZXRyYV9kZW1vX3NhbHQ=");
        TelemetryRegistry.setLastTrigger("F11 Demo Veri Seti (12 Ay)");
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
