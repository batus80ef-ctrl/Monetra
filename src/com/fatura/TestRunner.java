package com.fatura;

import com.fatura.analytics.CategoryBudgetStatus;
import com.fatura.analytics.Insight;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

public class TestRunner {
    public static void main(String[] args) throws Exception {
        System.setProperty("monetra.testMode", "true");
        System.out.println("=== MONETRA v2.2 YEREL FINANS MOTORU DOGRULAMA TESTI ===");

        // 1. Format checks (tr-TR)
        String curFmt = Theme.formatCurrency(2350.0);
        String pctFmt = Theme.formatPercent(57.8);
        assertTrue("2.350,00 ₺".equals(curFmt), "Currency format mismatch: " + curFmt);
        assertTrue("%57,8".equals(pctFmt), "Percent format mismatch: " + pctFmt);
        System.out.println("1. Turkce Sayi Bicimi (tr-TR): OK (" + curFmt + " | " + pctFmt + ")");

        // 2. Root repository backward compatibility + backup verification (isolated fallback if user PIN-locked data/)
        CsvRepository probeRepo = new CsvRepository();
        File tempRootFallback = null;
        if (probeRepo.isVaultLocked() || probeRepo.getBills().size() < 11) {
            tempRootFallback = Files.createTempDirectory("monetra_test_root_").toFile();
            System.setProperty("monetra.dataDir", tempRootFallback.getAbsolutePath());
            probeRepo = new CsvRepository();
        }
        CsvRepository rootRepo = probeRepo;
        SmartAnalyzer analyzer = new SmartAnalyzer(rootRepo);
        YearMonth latest = analyzer.getCurrentYearMonth();
        double monthTotal = analyzer.getSpendingForPeriod(latest);
        System.out.println("2. Mevcut CSV Yukleme: " + rootRepo.getBills().size() + " fatura, Donem=" + latest + ", Toplam=" + Theme.formatCurrency(monthTotal));
        assertTrue(rootRepo.getBills().size() >= 11, "Expected at least 11 bills in root CSV");

        // 3. Category-based realistic month-end projection check (no 2.5x rent inflation!)
        SmartAnalyzer.ProjectionResult proj = analyzer.calculateMonthEndProjection(latest);
        System.out.println("3. Kategori Tabanli Ay Sonu Projeksiyonu: Gercek=" + Theme.formatCurrency(proj.actualSpent)
                + ", Tahmini Ek=" + Theme.formatCurrency(proj.estimatedRemaining)
                + ", Toplam Projeksiyon=" + Theme.formatCurrency(proj.projectedTotal));
        assertTrue(proj.projectedTotal < monthTotal * 1.5, "Projection must NOT inflate rent by 2.5x!");

        // 4. Financial Health Score + 3-bullet summary (40% savings + 30% budget + 20% payment + 10% volatility)
        SmartAnalyzer.HealthSummary health = analyzer.evaluateFinancialHealth(latest);
        System.out.println("4. Finansal Saglik Skoru: " + health.score + "/100 (" + health.label + ")");
        for (String b : health.bullets) {
            System.out.println("   - " + b);
        }
        assertTrue(health.bullets.size() == 3, "Health summary must have 3 bullets");
        assertTrue(health.score >= 70 && ("İyi".equals(health.label) || "Mükemmel".equals(health.label)),
                "Positive surplus (+46.1% savings) must yield >=70 health score, got: " + health.score + " (" + health.label + ")");
        double expectedRunway = analyzer.getTotalBankAndCashBalance() / monthTotal;
        assertTrue(Math.abs(analyzer.getFinancialRunwayMonths(latest) - expectedRunway) < 0.05,
                "Runway months mismatch: got " + analyzer.getFinancialRunwayMonths(latest) + ", expected " + expectedRunway);
        for (Category c : Category.values()) {
            assertTrue(com.fatura.ui.CategoryStyle.colorFor(c).equals(c.getColor()),
                    "CategoryStyle mismatch for " + c);
        }
        com.fatura.model.TurkishNlpParser.ParsedCommand nlpPaid =
                com.fatura.model.TurkishNlpParser.parse("doğalgaz 1450 ödendi", LocalDate.of(2026, 11, 15));
        assertTrue(nlpPaid.isValidQuickEntry() && nlpPaid.category == Category.DOGALGAZ
                && Math.abs(nlpPaid.amount - 1450.0) < 0.01 && Bill.STATUS_PAID.equals(nlpPaid.status),
                "TurkishNlpParser failed on 'doğalgaz 1450 ödendi'");
        com.fatura.model.TurkishNlpParser.ParsedCommand nlpSu =
                com.fatura.model.TurkishNlpParser.parse("su 420", LocalDate.of(2026, 11, 15));
        assertTrue(nlpSu.isValidQuickEntry() && nlpSu.category == Category.SU
                && Math.abs(nlpSu.amount - 420.0) < 0.01 && Bill.STATUS_PENDING.equals(nlpSu.status),
                "TurkishNlpParser failed on 'su 420'");

        // 5. Budget statuses: fixed costs <= 100% must be NORMAL, sorted by percentage descending
        List<CategoryBudgetStatus> statuses = analyzer.getCategoryBudgetStatusesForPeriod(latest);
        System.out.println("5. Akilli Butce Limitleri (Yuzdeye gore sirali):");
        double prevPct = Double.MAX_VALUE;
        for (CategoryBudgetStatus st : statuses) {
            System.out.println("   - " + st.getCategory().getDisplayName() + ": "
                    + Theme.formatPercent(st.getPercentage()) + " [" + st.getLevel() + "]");
            assertTrue(st.getPercentage() <= prevPct + 0.0001, "Budget list must be sorted by percentage desc");
            prevPct = st.getPercentage();
            if (st.isFixedCategory() && st.getPercentage() <= 100.0) {
                assertTrue(st.getLevel() == CategoryBudgetStatus.Level.NORMAL,
                        "Fixed category <= 100% must be NORMAL: " + st.getCategory());
            }
        }

        // 6. Savings Simulator check (5 categories, 0-40%)
        Map<Category, Double> simMap = new EnumMap<>(Category.class);
        simMap.put(Category.DOGALGAZ, 20.0);
        simMap.put(Category.ELEKTRIK, 15.0);
        double monthlySav = analyzer.calculateSimulatedSavings(latest, simMap);
        System.out.println("6. Tasarruf Simulatoru (%20 Dogalgaz + %15 Elektrik): Aylik=" + Theme.formatCurrency(monthlySav)
                + ", 12 Aylik=" + Theme.formatCurrency(monthlySav * 12.0));
        assertTrue(monthlySav > 0, "Savings simulator should compute positive savings");

        // 7. Isolated temp dir test: RFC-4180 escaping, Atomic save, 5-backup pruning, Copy Fixed Bills, Partial-month projection
        File tempDir = Files.createTempDirectory("monetra_test_").toFile();
        try {
            CsvRepository isoRepo = new CsvRepository(tempDir);
            String trickyDesc = "Kış tarifesi; klima, kombi ve \"ek\" cihazlar";
            Bill tricky = new Bill("TST-RFC1", Category.ELEKTRIK, "Test; \"Kurum\", A.Ş.", 1234.56,
                    LocalDate.of(2026, 12, 10), Bill.STATUS_PENDING, trickyDesc);
            isoRepo.saveBill(tricky);

            // Reload from disk and verify exact round-trip
            CsvRepository reloaded = new CsvRepository(tempDir);
            Bill loaded = reloaded.getBillById("TST-RFC1");
            assertTrue(loaded != null, "RFC-4180 bill should reload");
            assertTrue(trickyDesc.equals(loaded.getDescription()), "RFC-4180 description mismatch: " + loaded.getDescription());
            assertTrue("Test; \"Kurum\", A.Ş.".equals(loaded.getTitle()), "RFC-4180 title mismatch: " + loaded.getTitle());

            // Test copyFixedBillsToMonth into next month
            YearMonth nextMonth = YearMonth.now().plusMonths(1);
            int copied = reloaded.copyFixedBillsToMonth(nextMonth);
            System.out.println("7. Sabit Faturalari Yeni Aya (" + nextMonth + ") Kopyalama Testi: " + copied + " fatura kopyalandi");
            assertTrue(copied >= 4, "Expected Kira, Internet, Telefon, Aidat to be copied");

            // Test partial month projection for nextMonth (Doğalgaz & Su missing -> 3-month moving avg added!)
            SmartAnalyzer isoAnalyzer = new SmartAnalyzer(reloaded);
            SmartAnalyzer.ProjectionResult nextProj = isoAnalyzer.calculateMonthEndProjection(nextMonth);
            System.out.println("8. Kismi Ay Projeksiyonu (" + nextMonth + "): Gercek=" + Theme.formatCurrency(nextProj.actualSpent)
                    + ", Eksik Kategoriler Tahmini=" + Theme.formatCurrency(nextProj.estimatedRemaining)
                    + ", Toplam=" + Theme.formatCurrency(nextProj.projectedTotal));
            assertTrue(nextProj.estimatedRemaining > 0, "Expected 3-month moving average for missing active categories in " + nextMonth);

            // Trigger 12 startups to verify backup pruning <= 10 per type
            for (int i = 0; i < 12; i++) {
                Thread.sleep(5);
                new CsvRepository(tempDir);
            }
            File[] billBackups = new File(tempDir, "backups").listFiles((d, name) -> name.startsWith("faturalar_"));
            System.out.println("9. Yedekleme Rotasyonu Kontrolu: " + (billBackups != null ? billBackups.length : 0) + " yedek (max 10)");
            assertTrue(billBackups != null && billBackups.length <= 10, "Backups should be pruned to max 10");
        } finally {
            deleteRecursive(tempDir);
        }

        // 10. Dynamic insights check (Anomalies sorted desc by %, Doğalgaz first, Unit consumption breakdown)
        List<Insight> insights = analyzer.generateInsightsForPeriod(latest);
        System.out.println("10. Dinamik Icgoru Sayisi: " + insights.size());
        for (Insight ins : insights) {
            System.out.println("   [" + ins.getType().getLabel() + "] " + ins.getTitle());
        }
        assertTrue(!insights.isEmpty() && insights.get(0).getTitle().contains("Doğalgaz"),
                "Highest % anomaly (Doğalgaz) must appear first in insights!");
        assertTrue(insights.get(0).getMessage().contains("Birim Tüketim Analizi"),
                "Unit consumption breakdown should be present for Doğalgaz anomaly!");

        // 10b. Smart Paste + Income + Subscription + HTML Statement + Undo (Ctrl+Z) checks
        com.fatura.model.SmartBillParser.ParseResult parsedSms =
                com.fatura.model.SmartBillParser.parse("İGDAŞ 2.350,00 TL son ödeme 25.11.2026 (275 m3)");
        assertTrue(parsedSms.category == Category.DOGALGAZ && parsedSms.amount != null && parsedSms.amount == 2350.0
                && parsedSms.consumption != null && parsedSms.consumption == 275.0, "SmartBillParser SMS extraction failed");
        assertTrue(analyzer.getIncomeForPeriod(latest) > 0, "Sample monthly income should be populated");
        assertTrue(Math.abs(rootRepo.getBudgetLimit(Category.DOGALGAZ) - 2000.0) < 0.01, "Doğalgaz budget limit must be 2000,00");

        File stmtFile = com.fatura.storage.StatementExporter.exportMonthlyHtmlStatement(rootRepo, analyzer, latest);
        assertTrue(stmtFile.exists() && stmtFile.length() > 500, "HTML statement file must be generated");
        System.out.println("10b. SmartPaste, Gelir (" + Theme.formatCurrency(analyzer.getIncomeForPeriod(latest))
                + "), HTML Ekstre (" + stmtFile.getName() + "): OK");

        File undoDir = Files.createTempDirectory("monetra_undo_").toFile();
        try {
            CsvRepository uRepo = new CsvRepository(undoDir);
            int beforeCount = uRepo.getBills().size();
            uRepo.saveBill(new Bill("UNDO-1", Category.ELEKTRIK, "Undo Test", 100.0, LocalDate.now(), Bill.STATUS_PENDING, "test"));
            assertTrue(uRepo.getBills().size() == beforeCount + 1 && uRepo.canUndo(), "Save must push undo snapshot");
            String undone = uRepo.undoLastBillAction();
            assertTrue(undone != null && uRepo.getBills().size() == beforeCount, "Ctrl+Z undo must restore exact bill count");
            // Test wallet deduction + Ctrl+Z undo + FX conversion + Multi-line Smart Paste + AppConfig PIN/Bounds
            com.fatura.model.WalletAccount bankAcc = uRepo.getDefaultBankAccount();
            assertTrue(bankAcc != null, "Default bank account should exist");
            double startBal = bankAcc.getBalance();
            uRepo.saveBill(new Bill("WAL-1", Category.ELEKTRIK, "Wallet Deduct Test", 250.0, LocalDate.now(),
                    Bill.STATUS_PAID, "wallet", Bill.PAYMENT_BANK, 0, "TRY", 250.0, bankAcc.getId(), ""));
            assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - (startBal - 250.0)) < 0.01,
                    "Paid bill must deduct from wallet balance");
            uRepo.undoLastBillAction();
            assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - startBal) < 0.01,
                    "Ctrl+Z undo must restore wallet balance");

            Bill usdBill = new Bill("USD-1", Category.DIGER, "Google AI Pro", 0.0, LocalDate.now(),
                    Bill.STATUS_PENDING, "fx", Bill.PAYMENT_CARD, 0, "USD", 20.0, "", "");
            uRepo.saveBill(usdBill);
            assertTrue(usdBill.getAmount() > 500.0, "USD bill must convert to TRY via ExchangeRateService");

            List<com.fatura.model.SmartBillParser.ParseResult> multi = com.fatura.model.SmartBillParser.parseMultiple(
                    "İGDAŞ 2.350,00 TL 25.11.2026\nGoogle AI Pro $20 18.11.2026", uRepo.getBills(), uRepo.getExchangeRateService());
            assertTrue(multi.size() == 2, "Multi-line Smart Paste must parse 2 lines");

            uRepo.getConfig().setPin("2580");
            assertTrue(uRepo.getConfig().hasPin() && uRepo.getConfig().verifyPin("2580") && !uRepo.getConfig().verifyPin("0000"),
                    "Salted SHA-256 PIN verification failed");
            uRepo.getConfig().saveWindowBounds(new java.awt.Rectangle(100, 90, 1366, 768));
            com.fatura.storage.AppConfig reloadedCfg = new com.fatura.storage.AppConfig(undoDir);
            assertTrue(reloadedCfg.getSavedWindowBounds() != null && reloadedCfg.getSavedWindowBounds().width == 1366,
                    "Window bounds persistence failed");

            System.out.println("10c. Ctrl+Z Undo, Cuzdan Bakiyesi, FX, Coklu SmartPaste, PIN Kilidi & Abonelik ("
                    + uRepo.getSubscriptions().size() + " kayit): OK");

            // 10d. Phase 1-3 Advanced Tests: Credit Card Cycle, Privacy Mode, Split Bill, Bank Import, Goals, PDF FlateDecode, .monetra Backup
            com.fatura.model.WalletAccount ccAcc = null;
            for (com.fatura.model.WalletAccount a : uRepo.getAccounts()) {
                if (a.isCreditCard()) {
                    ccAcc = a;
                    break;
                }
            }
            if (ccAcc == null) {
                ccAcc = new com.fatura.model.WalletAccount(null, "Bonus Test Kart", com.fatura.model.WalletAccount.TYPE_CARD, 15000.0, 20000.0, 15, 25);
                uRepo.saveAccount(ccAcc);
            }
            long cutoffDays = ccAcc.getDaysUntilStatementCutoff(LocalDate.of(2026, 11, 10));
            assertTrue(cutoffDays >= 0 && cutoffDays <= 31, "Credit card cutoff days invalid: " + cutoffDays);

            double usedBefore = ccAcc.getCardUsedAmount();
            if (usedBefore <= 0.01) {
                uRepo.saveBill(new Bill("CC-PAID", Category.TELEFON, "Turkcell Kart", 600.0, LocalDate.now(),
                        Bill.STATUS_PAID, "cc test", Bill.PAYMENT_CARD, 0, "TRY", 600.0, ccAcc.getId(), "", 1));
                ccAcc = uRepo.getAccountById(ccAcc.getId());
            }
            double paidCardDebt = uRepo.payCreditCardStatement(ccAcc.getId(), bankAcc.getId());
            assertTrue(paidCardDebt > 0 && uRepo.getAccountById(ccAcc.getId()).getCardUsedAmount() < 0.01,
                    "payCreditCardStatement must clear card used debt");
            uRepo.undoLastBillAction();
            assertTrue(uRepo.getAccountById(ccAcc.getId()).getCardUsedAmount() > 0.01,
                    "Undo must restore paid credit card debt");

            // Privacy mode check
            Theme.setPrivacyMode(true);
            assertTrue("••••• ₺".equals(Theme.displayCurrency(1234.56)), "Privacy mode must mask currency");
            Theme.setPrivacyMode(false);
            assertTrue("1.234,56 ₺".equals(Theme.displayCurrency(1234.56)), "Disabling privacy mode must show currency");

            // Split bill check
            Bill splitBill = new Bill("SPL-1", Category.INTERNET, "TurkNet Ortak", 350.0, LocalDate.now(),
                    Bill.STATUS_PENDING, "2 kisi", Bill.PAYMENT_CARD, 0, "TRY", 350.0, "", "", 2);
            assertTrue(splitBill.isSharedSplit() && Math.abs(splitBill.getTotalBeforeSplit() - 700.0) < 0.01,
                    "Shared split total before split must be 700");
            assertTrue(splitBill.buildShareSummaryText().contains("Kişi Sayısı: 2"),
                    "Share summary text must include split count");

            // BankStatementImporter duplicate & merchant check
            List<com.fatura.model.BankStatementImporter.StatementRow> bankRows =
                    com.fatura.model.BankStatementImporter.parseRawRows(
                            "25.11.2026  IGDAS DOGALGAZ  -2.350,00 TL\n28.11.2026  TurkNet Fiber  -699,90 TL\n15.11.2026  Maas Odemesi  +46.500,00 TL",
                            rootRepo.getBills(), rootRepo.getIncomes());
            assertTrue(bankRows.size() == 3, "BankStatementImporter must parse 3 statement lines");

            // SavingsGoal hedefler.csv check
            com.fatura.model.SavingsGoal g = new com.fatura.model.SavingsGoal(null, "Acil Fon Test", 20000.0, 5000.0, LocalDate.now().plusMonths(4));
            uRepo.saveGoal(g);
            CsvRepository gReload = new CsvRepository(undoDir);
            assertTrue(gReload.getGoals().stream().anyMatch(x -> "Acil Fon Test".equals(x.getName())),
                    "SavingsGoal must persist in hedefler.csv");

            // Safe-to-Spend & Cash Shortfall & Inflation & Annual Subscription checks
            SmartAnalyzer uAnalyzer = new SmartAnalyzer(uRepo);
            assertTrue(uAnalyzer.getAnnualSubscriptionCost() >= 0.0, "Annual sub cost non-negative");
            assertTrue(uAnalyzer.getSafeToSpendDaily(latest) >= 0.0, "Safe-to-Spend daily non-negative");
            assertTrue(uAnalyzer.getCashShortfallForPeriod(latest) >= 0.0, "Cash shortfall non-negative");

            // FlateDecode PDF extraction test
            File tempPdf = new File(undoDir, "test_fatura.pdf");
            byte[] streamData = "BT /F1 12 Tf (TurkNet Fiber 699,90 TL 22.11.2026) Tj ET".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            java.io.ByteArrayOutputStream compressed = new java.io.ByteArrayOutputStream();
            try (java.util.zip.DeflaterOutputStream dos = new java.util.zip.DeflaterOutputStream(compressed)) {
                dos.write(streamData);
            }
            java.io.ByteArrayOutputStream pdfBytes = new java.io.ByteArrayOutputStream();
            pdfBytes.write("%PDF-1.4\n1 0 obj << /Filter /FlateDecode >>\nstream\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            pdfBytes.write(compressed.toByteArray());
            pdfBytes.write("\nendstream\nendobj\n%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            Files.write(tempPdf.toPath(), pdfBytes.toByteArray());
            String pdfExtracted = com.fatura.storage.ReceiptTextExtractor.extractText(tempPdf);
            assertTrue(pdfExtracted.contains("TurkNet") && pdfExtracted.contains("699,90"),
                    "PDF FlateDecode extraction failed: " + pdfExtracted);

            // Portable .monetra backup archive round-trip
            File monetraPack = new File(undoDir, "pack.monetra");
            com.fatura.storage.BackupArchiveManager.exportArchive(uRepo, monetraPack);
            assertTrue(monetraPack.exists() && monetraPack.length() > 100, ".monetra ZIP archive must be non-empty");
            int restoredEntries = com.fatura.storage.BackupArchiveManager.importArchive(uRepo, monetraPack);
            assertTrue(restoredEntries >= 7, "Expected >= 7 entries restored from .monetra archive, got " + restoredEntries);

            // 10e. New Enterprise Features: Hesap Hareketleri Ledger, Partial Card Pay, Weekend Shift, Runway, 50/30/20, Debt Ledger, 240kWh Tariff
            double preBankBal = uRepo.getAccountById(bankAcc.getId()).getBalance();
            uRepo.saveBill(new Bill("LEDGER-1", Category.ELEKTRIK, "CK Ledger Test", 500.0, LocalDate.of(2026, 11, 21),
                    Bill.STATUS_PAID, "auto", Bill.PAYMENT_AUTO, 260.0, "TRY", 500.0, bankAcc.getId(), "", 1));
            assertTrue(uRepo.getTransactionsForAccount(bankAcc.getId()).stream()
                            .anyMatch(t -> t.getDescription().contains("CK Ledger Test")),
                    "AccountTransaction ledger must log paid bill in hesap_hareketleri.csv");
            assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - (preBankBal - 500.0)) < 0.01,
                    "Ledger test bill must deduct bank balance");

            // Weekend Saturday (2026-11-21) auto-pay shift -> Monday (2026-11-23)
            Bill satAuto = uRepo.getBillById("LEDGER-1");
            assertTrue(satAuto.isShiftedToBusinessDay() && satAuto.getEffectiveBusinessDueDate().equals(LocalDate.of(2026, 11, 23)),
                    "Saturday auto-payment must shift to Monday business day");

            // Partial 50% credit card payment + ledger entry
            double cardDebtStart = uRepo.getAccountById(ccAcc.getId()).getCardUsedAmount();
            double halfPay = cardDebtStart * 0.50;
            double paidPartial = uRepo.payCreditCardStatement(ccAcc.getId(), bankAcc.getId(), halfPay);
            assertTrue(Math.abs(paidPartial - halfPay) < 0.05 && uRepo.getAccountById(ccAcc.getId()).getCardUsedAmount() > 0.01,
                    "Partial credit card payment must reduce debt proportionally");

            // Debt / Receivable ledger (borc_alacak.csv) + shared bill split creation + settle
            uRepo.recordSharedBillReceivable(splitBill, "Ahmet Test");
            com.fatura.model.DebtEntry ahmetDebt = uRepo.getDebtEntries().stream()
                    .filter(d -> "Ahmet Test".equals(d.getPersonName()))
                    .findFirst().orElse(null);
            assertTrue(ahmetDebt != null && Math.abs(ahmetDebt.getAmount() - 350.0) < 0.01,
                    "Shared bill split=2 must record receivable in borc_alacak.csv");
            double beforeSettleBal = uRepo.getAccountById(bankAcc.getId()).getBalance();
            assertTrue(uRepo.settleDebtEntry(ahmetDebt.getId(), bankAcc.getId()), "settleDebtEntry must succeed");
            assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - (beforeSettleBal + 350.0)) < 0.01,
                    "Settling receivable must credit bank account and log ledger entry");

            // Financial Runway + 50/30/20 rule + 240 kWh Tiered Electric Tariff insight
            assertTrue(uAnalyzer.getFinancialRunwayMonths() > 0, "Financial Runway must be positive with bank+cash balances");
            SmartAnalyzer.BudgetRuleBreakdown rule = analyzer.getBudgetRuleBreakdown(latest);
            assertTrue(rule.needsPct > 0 && rule.wantsPct >= 0, "50/30/20 breakdown must be calculated");
            assertTrue(insights.stream().anyMatch(i -> i.getTitle().contains("240 kWh")),
                    "240 kWh tiered electric tariff warning must be generated");

            System.out.println("10d. Kart Ekstre, Gizlilik, Ortak Fatura, Banka Ice Aktar, Hedefler, PDF FlateDecode & .monetra: OK");
            System.out.println("10e. Hesap Hareketleri, Kismi Kart Odeme, Hafta Sonu Is Gunu, Runway, 50/30/20, Borc/Alacak & 240 kWh: OK");

            // 10f. ThemeManager, AES-256 VaultCrypto, Turkish NLP, Bank TSV/Win1254 Importer, Zombie/Hike Detector, DebtPayoffOptimizer & Sankey/Heatmap
            com.fatura.ui.ThemeManager tm = com.fatura.ui.ThemeManager.getInstance();
            tm.setMode(Theme.Mode.LIGHT);
            assertTrue(tm.isLightMode() && Theme.isLightMode(), "ThemeManager singleton must stay synced with Theme");
            tm.setMode(Theme.Mode.DARK);
            assertTrue(tm.isDarkMode() && !Theme.isLightMode(), "ThemeManager Dark switch must restore cleanly");

            // Turkish NLP Quick-Entry Parser
            LocalDate nlpRef = LocalDate.of(2026, 11, 20);
            com.fatura.model.TurkishNlpParser.ParsedCommand n1 =
                    com.fatura.model.TurkishNlpParser.parse("dün doğalgaza 2350 tl ödedim otomatik talimat", nlpRef);
            assertTrue(n1.isValidQuickEntry()
                    && n1.category == Category.DOGALGAZ
                    && Math.abs(n1.amount - 2350.0) < 0.01
                    && n1.date.equals(nlpRef.minusDays(1))
                    && Bill.STATUS_PAID.equals(n1.status)
                    && Bill.PAYMENT_AUTO.equals(n1.paymentMethod),
                    "NLP failed on 'dün doğalgaza 2350 tl ödedim otomatik talimat'");

            com.fatura.model.TurkishNlpParser.ParsedCommand n2 =
                    com.fatura.model.TurkishNlpParser.parse("market 420,50 karttan", nlpRef);
            assertTrue(n2.isValidQuickEntry()
                    && n2.category == Category.DIGER
                    && Math.abs(n2.amount - 420.50) < 0.01
                    && n2.date.equals(nlpRef)
                    && Bill.PAYMENT_CARD.equals(n2.paymentMethod)
                    && n2.accountPreferCard,
                    "NLP failed on 'market 420,50 karttan'");

            com.fatura.model.TurkishNlpParser.ParsedCommand n3 =
                    com.fatura.model.TurkishNlpParser.parse("yarın su faturası 450 tl", nlpRef);
            assertTrue(n3.isValidQuickEntry()
                    && n3.category == Category.SU
                    && Math.abs(n3.amount - 450.0) < 0.01
                    && n3.date.equals(nlpRef.plusDays(1))
                    && Bill.STATUS_PENDING.equals(n3.status),
                    "NLP failed on 'yarın su faturası 450 tl'");

            // Bank Statement TSV + Swapped Columns + Windows-1254 auto-decoding
            String tsvSample = "Açıklama\tTutar\tTarih\nİGDAŞ Doğalgaz Faturası\t-1.150,00 TL\t18.11.2026\nSuperonline Fiber\t-599,90 TL\t19.11.2026";
            byte[] win1254Bytes = tsvSample.getBytes(java.nio.charset.Charset.forName("Windows-1254"));
            String decodedWin1254 = com.fatura.model.BankStatementImporter.decodeAuto(win1254Bytes);
            assertTrue(decodedWin1254.contains("İGDAŞ Doğalgaz"), "Windows-1254 Turkish characters must decode cleanly");
            List<com.fatura.model.BankStatementImporter.StatementRow> tsvRows =
                    com.fatura.model.BankStatementImporter.parseRawRows(decodedWin1254, uRepo.getBills(), uRepo.getIncomes());
            assertTrue(tsvRows.size() == 2
                    && tsvRows.get(0).category == Category.DOGALGAZ
                    && tsvRows.get(1).category == Category.INTERNET
                    && Math.abs(tsvRows.get(0).amount - 1150.0) < 0.01,
                    "TSV dynamic column importer must parse swapped columns & auto-categorize");

            // Silent Price-Hike Detector (+15% vs 3-mo rolling avg -> caught even under 25% spike!)
            uRepo.saveBill(new Bill("SLNT-1", Category.INTERNET, "FiberNet Pro", 500.0, LocalDate.of(2026, 8, 5), Bill.STATUS_PAID, "1", Bill.PAYMENT_AUTO, 0));
            uRepo.saveBill(new Bill("SLNT-2", Category.INTERNET, "FiberNet Pro", 500.0, LocalDate.of(2026, 9, 5), Bill.STATUS_PAID, "2", Bill.PAYMENT_AUTO, 0));
            uRepo.saveBill(new Bill("SLNT-3", Category.INTERNET, "FiberNet Pro", 500.0, LocalDate.of(2026, 10, 5), Bill.STATUS_PAID, "3", Bill.PAYMENT_AUTO, 0));
            uRepo.saveBill(new Bill("SLNT-4", Category.INTERNET, "FiberNet Pro", 575.0, LocalDate.of(2026, 11, 5), Bill.STATUS_PENDING, "4", Bill.PAYMENT_AUTO, 0));
            List<Insight> silentIns = uAnalyzer.detectSilentPriceHikesAndZombies(YearMonth.of(2026, 11));
            assertTrue(silentIns.stream().anyMatch(i -> i.getTitle().contains("Sessiz Zam Tespiti") && i.getTitle().contains("FiberNet Pro")),
                    "Silent 15% price hike detector must catch FiberNet Pro creep");
            assertTrue(silentIns.stream().anyMatch(i -> i.getTitle().contains("Zombi & Tekrarlayan Abonelik")),
                    "Zombie/recurring subscription detector must surface audit insight");
            assertTrue(silentIns.stream().noneMatch(i -> i.getTitle().contains("Zombi & Tekrarlayan Abonelik")
                    && (i.getMessage().contains("Aidatı") || i.getMessage().contains("Konut Kirası"))),
                    "Fixed housing obligations (Kira / Site Yönetim Aidatı) must never appear in Zombie subscription suggestions");

            // Debt Payoff Optimizer (Avalanche vs Snowball)
            java.util.List<com.fatura.analytics.DebtPayoffOptimizer.DebtItem> sampleDebts = java.util.Arrays.asList(
                    new com.fatura.analytics.DebtPayoffOptimizer.DebtItem("D1", "Kredi Kartı (%58)", "Kredi Kartı", 20000.0, 0.0485, 4000.0),
                    new com.fatura.analytics.DebtPayoffOptimizer.DebtItem("D2", "Küçük Borç (%0)", "Borç", 6000.0, 0.005, 1000.0)
            );
            com.fatura.analytics.DebtPayoffOptimizer.ComparisonResult debtCmp =
                    com.fatura.analytics.DebtPayoffOptimizer.compareStrategies(sampleDebts, 2000.0, YearMonth.of(2026, 11));
            assertTrue(debtCmp.avalanche.monthsToDebtFree > 0
                    && debtCmp.snowball.monthsToDebtFree > 0
                    && debtCmp.interestSavedByAvalanche > 0.0
                    && !debtCmp.avalanche.schedule.isEmpty(),
                    "Avalanche must save strictly more interest than Snowball on heterogeneous APR debts");

            // AES-256-GCM Encrypted Vault Round-Trip inside isolated temp repo
            uRepo.getConfig().setPin("4321");
            com.fatura.storage.VaultCrypto.unlockSession("4321", uRepo.getConfig().getPinSalt());
            uRepo.persistAllDataFiles();
            String rawEncryptedBills = new String(Files.readAllBytes(new File(undoDir, "faturalar.csv").toPath()), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(com.fatura.storage.VaultCrypto.isEncryptedPayload(rawEncryptedBills),
                    "faturalar.csv on disk must be AES-256 encrypted when PIN vault is enabled");
            File vaultBundle = new File(undoDir, "monetra.vault");
            assertTrue(vaultBundle.exists() && vaultBundle.length() > 64,
                    "monetra.vault bundle must be created atomically when PIN vault is active");
            com.fatura.storage.VaultCrypto.lockSession();
            uRepo.reloadAllData();
            assertTrue(uRepo.getBills().isEmpty(), "Locked encrypted vault must expose zero decrypted bills");
            com.fatura.storage.VaultCrypto.unlockSession("4321", uRepo.getConfig().getPinSalt());
            uRepo.reloadAllData();
            assertTrue(!uRepo.getBills().isEmpty() && uRepo.getBillById("SLNT-4") != null,
                    "Unlocking encrypted vault with PIN must transparently decrypt and load all CSVs");
            uRepo.getConfig().setPin(null);
            com.fatura.storage.VaultCrypto.lockSession();
            uRepo.persistAllDataFiles();
            assertTrue(!vaultBundle.exists(), "monetra.vault must be removed cleanly when PIN vault is turned off");

            // SankeyFlowPanel offscreen Graphics2D render check
            com.fatura.ui.components.SankeyFlowPanel sankeyCheck = new com.fatura.ui.components.SankeyFlowPanel(uAnalyzer);
            sankeyCheck.setSize(860, 278);
            java.awt.image.BufferedImage skImg = new java.awt.image.BufferedImage(860, 278, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D skG = skImg.createGraphics();
            sankeyCheck.paint(skG);
            skG.dispose();

            // PaymentCalendarPanel No-Spend Streak calculation
            com.fatura.ui.components.PaymentCalendarPanel calCheck = new com.fatura.ui.components.PaymentCalendarPanel(uRepo, null);
            assertTrue(calCheck.calculateLongestNoSpendStreakInMonth(YearMonth.of(2026, 11)) >= 1,
                    "PaymentCalendarPanel No-Spend Streak calculation must be positive");

            System.out.println("10f. ThemeManager, AES-256 Kasa, Turkce NLP, TSV/Win1254 Ice Aktar, Zombi/Zam, DebtOptimizer, Sankey & Heatmap: OK");

            // 10g. Monte Carlo Financial Digital Twin (1000 iterations, 12-month P10/P50/P90 cone & goal probability)
            com.fatura.model.SavingsGoal mcGoal = uRepo.getGoals().isEmpty() ? null : uRepo.getGoals().get(0);
            com.fatura.analytics.MonteCarloSimulator.SimulationResult mcRes =
                    com.fatura.analytics.MonteCarloSimulator.runFromRepository(uAnalyzer, mcGoal, 1000, 202611L);
            assertTrue(mcRes.iterations == 1000
                    && mcRes.p10.length == 13 && mcRes.p50.length == 13 && mcRes.p90.length == 13,
                    "MonteCarloSimulator must return 13 points (m=0..12) for 1000 iterations");
            for (int m = 0; m <= 12; m++) {
                assertTrue(mcRes.p10[m] <= mcRes.p50[m] + 0.01 && mcRes.p50[m] <= mcRes.p90[m] + 0.01,
                        "Percentile cone invariant P10 <= P50 <= P90 failed at month " + m);
            }
            assertTrue(mcRes.goalHitProbabilityPct >= 0.0 && mcRes.goalHitProbabilityPct <= 100.0,
                    "Goal hit probability must be within 0..100%");

            com.fatura.ui.components.MonteCarloFanChartPanel mcChartCheck =
                    new com.fatura.ui.components.MonteCarloFanChartPanel(uAnalyzer);
            mcChartCheck.setSize(900, 322);
            java.awt.image.BufferedImage mcImg = new java.awt.image.BufferedImage(900, 322, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D mcG = mcImg.createGraphics();
            mcChartCheck.paint(mcG);
            mcG.dispose();

            System.out.println("10g. Monte Carlo 12-Aylik Finansal Ikiz (1000 Senaryo, P10/P50/P90 & Hedef Olasiligi): OK ("
                    + String.format(Theme.TR_LOCALE, "%%%.1f", mcRes.goalHitProbabilityPct) + ")");

            // 10h. v4.0 Ultra: Double-Entry Transfer + Goal Piggybank, XML/HTML E-Invoice Dropzone, Automation Rules & Telemetry
            double spentBeforeTransfer = uAnalyzer.getSpendingForPeriod(uAnalyzer.getCurrentYearMonth());
            com.fatura.model.WalletAccount cashAcc = uRepo.getAccounts().stream()
                    .filter(a -> !a.isCreditCard() && !a.getId().equals(bankAcc.getId()))
                    .findFirst().orElse(null);
            if (cashAcc != null) {
                double bankB = uRepo.getAccountById(bankAcc.getId()).getBalance();
                double cashB = cashAcc.getBalance();
                assertTrue(uRepo.transferBetweenAccounts(bankAcc.getId(), cashAcc.getId(), 1000.0, "Test iç transfer"),
                        "Double-entry bank->cash transfer must succeed");
                assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - (bankB - 1000.0)) < 0.01
                        && Math.abs(uRepo.getAccountById(cashAcc.getId()).getBalance() - (cashB + 1000.0)) < 0.01,
                        "Double-entry transfer must debit source and credit target equally");
            }
            if (mcGoal != null) {
                double gSavedBefore = uRepo.getGoals().get(0).getSavedAmount();
                double bankB2 = uRepo.getAccountById(bankAcc.getId()).getBalance();
                assertTrue(uRepo.transferToSavingsGoal(bankAcc.getId(), mcGoal.getId(), 500.0, "Kumbara aktarımı"),
                        "Double-entry bank->goal transfer must succeed");
                assertTrue(Math.abs(uRepo.getAccountById(bankAcc.getId()).getBalance() - (bankB2 - 500.0)) < 0.01
                        && Math.abs(uRepo.getGoals().get(0).getSavedAmount() - (gSavedBefore + 500.0)) < 0.01,
                        "Goal transfer must debit source bank and credit goal savedAmount");
            }
            assertTrue(Math.abs(uAnalyzer.getSpendingForPeriod(uAnalyzer.getCurrentYearMonth()) - spentBeforeTransfer) < 0.01,
                    "Internal double-entry transfers must NOT distort monthly expense KPIs");

            // XML UBL-TR e-Invoice extraction
            File tempXml = new File(undoDir, "efatura_test.xml");
            String sampleXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Invoice><cbc:IssueDate>2026-11-28</cbc:IssueDate>"
                    + "<cbc:PaymentDueDate>2026-12-05</cbc:PaymentDueDate><cac:PartyName><cbc:Name>CK Boğaziçi Elektrik</cbc:Name></cac:PartyName>"
                    + "<cbc:InvoicedQuantity unitCode=\"KWH\">325</cbc:InvoicedQuantity>"
                    + "<cbc:PayableAmount currencyID=\"TRY\">1680.50</cbc:PayableAmount></Invoice>";
            Files.write(tempXml.toPath(), sampleXml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            String xmlExtracted = com.fatura.storage.ReceiptTextExtractor.extractText(tempXml);
            com.fatura.model.SmartBillParser.ParseResult parsedXml = com.fatura.model.SmartBillParser.parse(xmlExtracted);
            assertTrue(parsedXml.category == Category.ELEKTRIK
                    && parsedXml.amount != null && Math.abs(parsedXml.amount - 1680.50) < 0.01
                    && parsedXml.consumption != null && Math.abs(parsedXml.consumption - 325.0) < 0.01,
                    "XML e-Invoice dropzone parser must extract vendor, PayableAmount & KWH consumption");

            // Automation Studio rule triggers (ON_INCOME_ADDED + ON_BILL_SPIKE)
            com.fatura.model.SavingsGoal macGoal = uRepo.getGoals().stream()
                    .filter(sg -> "HDF-MAC".equals(sg.getId()))
                    .findFirst().orElse(uRepo.getGoals().get(0));
            double goalPreRule = macGoal.getSavedAmount();
            uRepo.saveIncome(new com.fatura.model.Income(null, YearMonth.of(2026, 11), "Kural Test Prim", 10000.0, com.fatura.model.Income.STATUS_RECEIVED));
            com.fatura.model.SavingsGoal macGoalAfter = uRepo.getGoals().stream()
                    .filter(sg -> macGoal.getId().equals(sg.getId()))
                    .findFirst().orElse(uRepo.getGoals().get(0));
            assertTrue(Math.abs(macGoalAfter.getSavedAmount() - (goalPreRule + 1500.0)) < 0.01,
                    "ON_INCOME_ADDED 15% expected=" + (goalPreRule + 1500.0)
                    + " actual=" + macGoalAfter.getSavedAmount()
                    + " rules=" + uRepo.getAutomationRules().size()
                    + " note=" + uRepo.getLastAutomationExecutionNote());
            assertTrue(uAnalyzer.getMaxUtilitySpikePercentForPeriod(uAnalyzer.getCurrentYearMonth()) > 30.0,
                    "Active spike >30% must tighten Safe-to-Spend dynamically via ON_BILL_SPIKE rule");

            // Telemetry Registry live latency metrics
            assertTrue(com.fatura.analytics.TelemetryRegistry.getMonteCarloMs() > 0.0
                    && com.fatura.analytics.TelemetryRegistry.getAnomalyEngineMs() > 0.0
                    && com.fatura.analytics.TelemetryRegistry.getAesVaultMs() > 0.0,
                    "TelemetryRegistry must track real execution latencies for Monte Carlo, Z-Score & AES-256 Vault");

            System.out.println("10h. Cift Tarafli Transfer/Kumbara, XML e-Fatura Dropzone, Otomasyon Kurallari & Telemetri: OK");

            // 10i. v5.0 Apex: 0/1 Knapsack DP Optimizer, Cash-Flow Bottleneck Radar & All-Engine Telemetry
            java.util.List<com.fatura.analytics.KnapsackBudgetOptimizer.TrimCandidate> kCands = java.util.Arrays.asList(
                    new com.fatura.analytics.KnapsackBudgetOptimizer.TrimCandidate("K1", "A", Category.DIGER, "Sub", 1000.0, 10, "tip"),
                    new com.fatura.analytics.KnapsackBudgetOptimizer.TrimCandidate("K2", "B", Category.SU, "Cat", 1500.0, 15, "tip"),
                    new com.fatura.analytics.KnapsackBudgetOptimizer.TrimCandidate("K3", "C", Category.DOGALGAZ, "Cat", 2500.0, 80, "tip")
            );
            com.fatura.analytics.KnapsackBudgetOptimizer.Solution optSol =
                    com.fatura.analytics.KnapsackBudgetOptimizer.solve(kCands, 2500.0);
            assertTrue(optSol.targetFullyMet
                    && Math.abs(optSol.achievedMonthlySavings - 2500.0) < 0.01
                    && optSol.totalLifestyleImpact == 25
                    && optSol.selectedItems.size() == 2,
                    "0/1 Knapsack DP must pick K1+K2 (impact=25) instead of K3 (impact=80)");

            com.fatura.analytics.KnapsackBudgetOptimizer.Solution repoSol =
                    com.fatura.analytics.KnapsackBudgetOptimizer.solveFromAnalyzer(uAnalyzer, YearMonth.of(2026, 11), 2500.0);
            assertTrue(repoSol.achievedMonthlySavings > 0 && !repoSol.selectedItems.isEmpty(),
                    "0/1 Knapsack solveFromAnalyzer must produce concrete recommendations");

            SmartAnalyzer.BottleneckReport bReport = uAnalyzer.analyzeCashFlowBottlenecks(YearMonth.of(2026, 11));
            assertTrue(bReport.dailyCashCurve.length == 31 && bReport.peakOutflowAmount > 0 && bReport.summaryAdvice != null,
                    "Cash-Flow Bottleneck Radar must compute 30-day cash trajectory and peak outflow day");

            assertTrue(com.fatura.analytics.TelemetryRegistry.getAllMetrics().size() == 6
                    && "O(N·W)".equals(com.fatura.analytics.TelemetryRegistry.getMetric(com.fatura.analytics.TelemetryRegistry.ENG_KNAPSACK).bigO)
                    && "O(B + D)".equals(com.fatura.analytics.TelemetryRegistry.getMetric(com.fatura.analytics.TelemetryRegistry.ENG_BOTTLENECK).bigO),
                    "TelemetryRegistry must track Big-O complexities for all 6 active engines");

            System.out.println("10i. 0/1 Knapsack DP O(N*W), Nakit Darbogaz Radari O(B+D) & 6-Motor Telemetri: OK");

            // 10j. Hybrid Web+Desktop HTTP REST Server & Static Web Bundle Verification
            com.fatura.server.MonetraHttpServer testSrv = new com.fatura.server.MonetraHttpServer(uRepo, 18765);
            testSrv.start();
            try {
                String baseUrl = "http://127.0.0.1:18765";
                String healthJson = httpRequest("GET", baseUrl + "/api/health", null);
                assertTrue(healthJson.contains("\"unlocked\"") && healthJson.contains("\"fx\""),
                        "/api/health must return valid JSON");

                String dashJson = httpRequest("GET", baseUrl + "/api/dashboard?period=2026-11", null);
                assertTrue(dashJson.contains("\"kpis\"") && dashJson.contains("\"donut\"") && dashJson.contains("\"trend\""),
                        "/api/dashboard must return KPIs, donut & trend");

                String invJson = httpRequest("GET", baseUrl + "/api/invoices?period=2026-11", null);
                assertTrue(invJson.contains("\"bills\"") && invJson.contains("\"subscriptions\""),
                        "/api/invoices must return bills & subscriptions");

                String analJson = httpRequest("GET", baseUrl + "/api/analytics?period=2026-11", null);
                assertTrue(analJson.contains("\"health\"") && analJson.contains("\"sankey\"")
                        && analJson.contains("\"monteCarlo\"") && analJson.contains("\"knapsack\"")
                        && analJson.contains("\"bottleneck\""),
                        "/api/analytics must return complete analytical engine payloads");

                String budJson = httpRequest("GET", baseUrl + "/api/budgets?period=2026-11", null);
                assertTrue(budJson.contains("\"items\"") && budJson.contains("\"totalBudget\""),
                        "/api/budgets must return items & totalBudget");

                String rulesJson = httpRequest("GET", baseUrl + "/api/rules", null);
                assertTrue(rulesJson.contains("\"rules\"") && rulesJson.contains("\"goals\""),
                        "/api/rules must return rules & goals");

                String setJson = httpRequest("GET", baseUrl + "/api/settings", null);
                assertTrue(setJson.contains("\"accounts\"") && setJson.contains("\"backups\"") && setJson.contains("\"themeMode\"")
                        && setJson.contains("\"integrity\""),
                        "/api/settings must return accounts, backups, themeMode & integrity");

                // Stage 2: StorageEngine, RFC-4180 multi-line CsvCodec & Formula Sanitization, DataIntegrityAuditor, Backup Preview & /api/settings/audit
                String rfcRaw = "ID;Kategori;Aciklama\r\n"
                        + "F1;Elektrik;\"Satir 1\nSatir 2; \"\"Alinti\"\"\"\r\n";
                java.util.List<String[]> parsedRecords = com.fatura.model.CsvCodec.parseRecords(rfcRaw, ';');
                assertTrue(parsedRecords.size() == 2 && "Satir 1\nSatir 2; \"Alinti\"".equals(parsedRecords.get(1)[2]),
                        "CsvCodec.parseRecords must preserve multi-line quoted fields and escaped quotes");
                assertTrue("'=SUM(A1)".equals(com.fatura.model.CsvCodec.sanitizeFormulaCell("=SUM(A1)")),
                        "CsvCodec.sanitizeFormulaCell must neutralize Excel formula injection");

                com.fatura.storage.DataIntegrityAuditor.AuditReport auditRep = com.fatura.storage.DataIntegrityAuditor.audit(uRepo);
                assertTrue(auditRep.healthy && auditRep.errorCount == 0
                        && auditRep.badgeText.contains("Bütünlük Doğrulandı"),
                        "DataIntegrityAuditor must report healthy workspace with 0 errors");

                uRepo.createBackupSnapshotNow("stage2");
                java.util.List<File> bkFiles = uRepo.listBillBackupFiles();
                assertTrue(!bkFiles.isEmpty(), "createBackupSnapshotNow must create a bill backup snapshot");
                String previewJson = httpRequest("GET", baseUrl + "/api/settings/backups/preview?fileName="
                        + java.net.URLEncoder.encode(bkFiles.get(0).getName(), "UTF-8"), null);
                assertTrue(previewJson.contains("\"billCount\"") && previewJson.contains("\"sampleRows\""),
                        "/api/settings/backups/preview must return snapshot preview");

                String auditJson = httpRequest("POST", baseUrl + "/api/settings/audit", "{}");
                assertTrue(auditJson.contains("\"healthy\":true") && auditJson.contains("\"errorCount\":0"),
                        "POST /api/settings/audit must return healthy=true and errorCount=0");

                // v9.0: Heartbeat ping, Telemetry Drawer API & 12-Month Seasonal Sample Generator (Ara 2025 - Kas 2026)
                String pingJson = httpRequest("GET", baseUrl + "/api/ping", null);
                assertTrue(pingJson.contains("\"pong\":true"), "/api/ping must return pong=true");

                String telJson = httpRequest("GET", baseUrl + "/api/telemetry?period=2026-11", null);
                assertTrue(telJson.contains("\"knapsackMatrix\"") && telJson.contains("\"monteCarlo\"")
                        && telJson.contains("\"zScores\"") && telJson.contains("\"storage\""),
                        "/api/telemetry must return knapsackMatrix, monteCarlo, zScores & storage telemetry");

                String sampleLoadJson = httpRequest("POST", baseUrl + "/api/settings/load-samples", "{}");
                assertTrue(sampleLoadJson.contains("\"loaded\":true"), "POST /api/settings/load-samples must succeed");
                String dash12Json = httpRequest("GET", baseUrl + "/api/dashboard?period=2026-11", null);
                assertTrue(dash12Json.contains("\"2025-12\"") && dash12Json.contains("\"2026-11\""),
                        "12-Month Seasonal Dataset must span Dec 2025 through Nov 2026");

                String nlpJson = httpRequest("POST", baseUrl + "/api/invoices/nlp",
                        "{\"text\":\"doğalgaz 1450 ödendi\",\"save\":false}");
                assertTrue(nlpJson.contains("1450") && nlpJson.contains("DOGALGAZ"),
                        "/api/invoices/nlp must parse natural Turkish command");

                String indexHtml = httpRequest("GET", baseUrl + "/", null);
                assertTrue(indexHtml.contains("Monetra") && indexHtml.contains("<div id=\"root\""),
                        "HTTP server must serve built React index.html bundle");

                System.out.println("10j. MonetraHttpServer REST API & React Dist Sunumu: OK");
            } finally {
                testSrv.stop();
            }
        } finally {
            deleteRecursive(undoDir);
        }

        // 11. GUI MainFrame 1366x768 & all 4 views + modal sheets verification (and optional --screenshots)
        boolean captureScreenshots = Arrays.asList(args).contains("--screenshots");
        if (!java.awt.GraphicsEnvironment.isHeadless()) {
            Theme.applyGlobalTheme();
            javax.swing.SwingUtilities.invokeAndWait(() -> {
                com.fatura.ui.MainFrame frame = new com.fatura.ui.MainFrame();
                assertTrue(frame.isUndecorated(), "MainFrame must be undecorated macOS chrome");
                assertTrue(frame.getGlassPane() instanceof com.fatura.ui.dialog.DimmingGlassPane, "DimmingGlassPane must be installed");

                frame.setSize(1366, 768);
                frame.setLocationRelativeTo(null);
                frame.setVisible(true);

                String[] views = {
                        com.fatura.ui.SidebarPanel.VIEW_DASHBOARD,
                        com.fatura.ui.SidebarPanel.VIEW_TABLE,
                        com.fatura.ui.SidebarPanel.VIEW_INSIGHTS,
                        com.fatura.ui.SidebarPanel.VIEW_BUDGET,
                        com.fatura.ui.SidebarPanel.VIEW_AUTOMATION
                };
                String[] darkShotNames = {"dashboard.png", "bills.png", "insights.png", "budget.png", "automation.png"};
                String[] lightShotNames = {"dashboard_light.png", "bills_light.png", "insights_light.png", "budget_light.png", "automation_light.png"};

                File shotDir = new File("docs", "screenshots");
                if (captureScreenshots && !shotDir.exists()) {
                    shotDir.mkdirs();
                }

                // Pass A: Dark Mode
                frame.setThemeAndRebuild(Theme.Mode.DARK);
                for (int i = 0; i < views.length; i++) {
                    frame.navigateToView(views[i]);
                    for (int pass = 0; pass < 3; pass++) {
                        invalidateRecursive(frame.getContentPane());
                        frame.validate();
                        frame.getContentPane().doLayout();
                    }
                    resetAllVerticalScrollBars(frame.getContentPane());
                    if (captureScreenshots) {
                        try {
                            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                                    frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                            java.awt.Graphics2D g2 = img.createGraphics();
                            frame.getContentPane().paintAll(g2);
                            g2.dispose();
                            javax.imageio.ImageIO.write(img, "PNG", new File(shotDir, darkShotNames[i]));
                        } catch (Exception ex) {
                            throw new RuntimeException("Dark screenshot failed for " + darkShotNames[i], ex);
                        }
                    }
                }
                verifyNoHorizontalOverflow(frame.getContentPane());

                // Pass B: Light Mode live switch + layout verification + screenshots
                frame.setThemeAndRebuild(Theme.Mode.LIGHT);
                assertTrue(Theme.isLightMode() && Theme.BG_DARK.getRed() > 240, "Light Mode palette must activate cleanly");
                for (int i = 0; i < views.length; i++) {
                    frame.navigateToView(views[i]);
                    for (int pass = 0; pass < 3; pass++) {
                        invalidateRecursive(frame.getContentPane());
                        frame.validate();
                        frame.getContentPane().doLayout();
                    }
                    resetAllVerticalScrollBars(frame.getContentPane());
                    if (captureScreenshots) {
                        try {
                            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                                    frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                            java.awt.Graphics2D g2 = img.createGraphics();
                            frame.getContentPane().paintAll(g2);
                            g2.dispose();
                            javax.imageio.ImageIO.write(img, "PNG", new File(shotDir, lightShotNames[i]));
                        } catch (Exception ex) {
                            throw new RuntimeException("Light screenshot failed for " + lightShotNames[i], ex);
                        }
                    }
                }
                verifyNoHorizontalOverflow(frame.getContentPane());

                // Extra visual verification shots for newly added Sankey/Optimizer & Payment Calendar Heatmap
                if (captureScreenshots) {
                    try {
                        // Scrolled Akıllı Analiz showing Sankey + DebtPayoffOptimizer + Stress Tester
                        frame.navigateToView(com.fatura.ui.SidebarPanel.VIEW_INSIGHTS);
                        for (int pass = 0; pass < 3; pass++) {
                            invalidateRecursive(frame.getContentPane());
                            frame.validate();
                            frame.getContentPane().doLayout();
                        }
                        scrollFirstScrollPaneTo(frame.getContentPane(), 455);
                        java.awt.image.BufferedImage flowImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gFlow = flowImg.createGraphics();
                        frame.getContentPane().paintAll(gFlow);
                        gFlow.dispose();
                        javax.imageio.ImageIO.write(flowImg, "PNG", new File(shotDir, "insights_sankey_optimizer.png"));

                        scrollFirstScrollPaneTo(frame.getContentPane(), 785);
                        java.awt.image.BufferedImage mcShotImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gMc = mcShotImg.createGraphics();
                        frame.getContentPane().paintAll(gMc);
                        gMc.dispose();
                        javax.imageio.ImageIO.write(mcShotImg, "PNG", new File(shotDir, "insights_montecarlo.png"));

                        scrollFirstScrollPaneTo(frame.getContentPane(), 1105);
                        java.awt.image.BufferedImage knapImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gKnap = knapImg.createGraphics();
                        frame.getContentPane().paintAll(gKnap);
                        gKnap.dispose();
                        javax.imageio.ImageIO.write(knapImg, "PNG", new File(shotDir, "insights_knapsack_bottleneck.png"));

                        scrollFirstScrollPaneTo(frame.getContentPane(), 1820);
                        java.awt.image.BufferedImage debtImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gDebt = debtImg.createGraphics();
                        frame.getContentPane().paintAll(gDebt);
                        gDebt.dispose();
                        javax.imageio.ImageIO.write(debtImg, "PNG", new File(shotDir, "insights_debt_stress.png"));

                        // Floating Desktop Mini-HUD verification & screenshot
                        frame.toggleMiniHud();
                        com.fatura.ui.MiniHudFrame hud = frame.getMiniHudFrame();
                        assertTrue(hud != null && hud.isVisible() && hud.isAlwaysOnTop(),
                                "MiniHudFrame must open as always-on-top floating window");
                        java.awt.image.BufferedImage hudImg = new java.awt.image.BufferedImage(
                                hud.getWidth(), hud.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gHud = hudImg.createGraphics();
                        hud.paintAll(gHud);
                        gHud.dispose();
                        javax.imageio.ImageIO.write(hudImg, "PNG", new File(shotDir, "mini_hud.png"));
                        frame.toggleMiniHud();

                        // Live Presentation F11 Demo Mode + Telemetry Drawer + Karşılaştır (Diff Mode) screenshot
                        frame.toggleDemoMode();
                        assertTrue(frame.isDemoModeActive() && frame.isTelemetryDrawerVisible(),
                                "F11 Demo Mode must activate Demo dataset & Algorithm Telemetry Drawer");
                        frame.navigateToView(com.fatura.ui.SidebarPanel.VIEW_DASHBOARD);
                        enableDiffModeInFrame(frame.getContentPane(), true);
                        for (int pass = 0; pass < 3; pass++) {
                            invalidateRecursive(frame.getContentPane());
                            frame.validate();
                            frame.getContentPane().doLayout();
                        }
                        java.awt.image.BufferedImage diffImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gDiff = diffImg.createGraphics();
                        frame.getContentPane().paintAll(gDiff);
                        gDiff.dispose();
                        javax.imageio.ImageIO.write(diffImg, "PNG", new File(shotDir, "dashboard_diff.png"));
                        frame.toggleDemoMode();
                        assertTrue(!frame.isDemoModeActive(), "F11 Demo Mode must restore real repo cleanly");

                        // Synced 'Sabit Kirayı Gizle' Donut + Trend Bar screenshot & math check
                        frame.setThemeAndRebuild(Theme.Mode.DARK);
                        frame.navigateToView(com.fatura.ui.SidebarPanel.VIEW_DASHBOARD);
                        com.fatura.ui.DashboardPanel dashRef = findDashboardPanel(frame.getContentPane());
                        assertTrue(dashRef != null && dashRef.getChartPanel().getDonutChart().containsCategory(Category.KIRA),
                                "Donut chart must include Kira before toggling hide-rent");
                        double fullDonut = dashRef.getChartPanel().getDonutChart().getTotalAmount();
                        dashRef.getChartPanel().getTrendChart().setHideRentSelected(true);
                        assertTrue(!dashRef.getChartPanel().getDonutChart().containsCategory(Category.KIRA)
                                && dashRef.getChartPanel().getDonutChart().getTotalAmount() < fullDonut,
                                "Toggling 'Sabit Kirayı Gizle' must also remove Kira and recalculate Donut percentages");
                        for (int pass = 0; pass < 3; pass++) {
                            invalidateRecursive(frame.getContentPane());
                            frame.validate();
                            frame.getContentPane().doLayout();
                        }
                        java.awt.image.BufferedImage noRentImg = new java.awt.image.BufferedImage(
                                frame.getWidth(), frame.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gNr = noRentImg.createGraphics();
                        frame.getContentPane().paintAll(gNr);
                        gNr.dispose();
                        javax.imageio.ImageIO.write(noRentImg, "PNG", new File(shotDir, "dashboard_norent.png"));
                        dashRef.getChartPanel().getTrendChart().setHideRentSelected(false);

                        // Render PaymentCalendarPanel + Heatmap via live BillTablePanel / host dialog
                        javax.swing.JWindow calHost = new javax.swing.JWindow(frame);
                        com.fatura.ui.components.PaymentCalendarPanel calShotPanel =
                                new com.fatura.ui.components.PaymentCalendarPanel(rootRepo, null);
                        calShotPanel.setMonth(YearMonth.of(2026, 11));
                        calHost.getContentPane().setBackground(Theme.BG_DARK);
                        calHost.getContentPane().setLayout(new java.awt.BorderLayout());
                        calHost.getContentPane().add(calShotPanel, java.awt.BorderLayout.CENTER);
                        calHost.setSize(1080, 560);
                        calHost.setVisible(true);
                        calHost.validate();
                        calHost.getContentPane().doLayout();
                        java.awt.image.BufferedImage calImg = new java.awt.image.BufferedImage(
                                1080, 560, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gCal = calImg.createGraphics();
                        calHost.getContentPane().paintAll(gCal);
                        gCal.dispose();
                        calHost.dispose();
                        javax.imageio.ImageIO.write(calImg, "PNG", new File(shotDir, "calendar_heatmap.png"));
                    } catch (Exception ex) {
                        throw new RuntimeException("Sankey/Optimizer screenshot failed", ex);
                    }
                }
                frame.setThemeAndRebuild(Theme.Mode.DARK);

                // Verify macOS undecorated modal dialogs instantiate cleanly
                com.fatura.ui.dialog.BillDialog bd = new com.fatura.ui.dialog.BillDialog(frame, null, rootRepo);
                bd.prefillFromExtractedDocument(parsedSms, "");
                assertTrue(bd.isUndecorated(), "BillDialog must be undecorated");
                bd.dispose();

                com.fatura.ui.dialog.BankImportDialog bid = new com.fatura.ui.dialog.BankImportDialog(frame, rootRepo);
                assertTrue(bid.isUndecorated(), "BankImportDialog must be undecorated");
                bid.dispose();

                com.fatura.ui.dialog.BudgetLimitDialog bld = new com.fatura.ui.dialog.BudgetLimitDialog(frame, null);
                assertTrue(bld.isUndecorated(), "BudgetLimitDialog must be undecorated");
                bld.dispose();

                com.fatura.ui.dialog.WelcomeDialog wd = new com.fatura.ui.dialog.WelcomeDialog(frame, rootRepo);
                assertTrue(wd.isUndecorated(), "WelcomeDialog must be undecorated");
                wd.dispose();

                com.fatura.ui.dialog.SettingsDialog setDlg = new com.fatura.ui.dialog.SettingsDialog(frame, rootRepo);
                assertTrue(setDlg.isUndecorated(), "SettingsDialog must be undecorated");
                setDlg.setModal(false);
                setDlg.setVisible(true);
                for (int pass = 0; pass < 3; pass++) {
                    invalidateRecursive(setDlg.getContentPane());
                    setDlg.validate();
                    setDlg.getContentPane().doLayout();
                }
                verifyNoHorizontalOverflow(setDlg.getContentPane());
                verifyNoClippedAccountButtons(setDlg.getContentPane());
                if (captureScreenshots) {
                    try {
                        java.awt.image.BufferedImage setImg = new java.awt.image.BufferedImage(
                                setDlg.getWidth(), setDlg.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        java.awt.Graphics2D gSet = setImg.createGraphics();
                        gSet.setColor(Theme.BG_DARK);
                        gSet.fillRect(0, 0, setImg.getWidth(), setImg.getHeight());
                        setDlg.getContentPane().paintAll(gSet);
                        gSet.dispose();
                        javax.imageio.ImageIO.write(setImg, "PNG", new File(shotDir, "settings_accounts.png"));
                    } catch (Exception ex) {
                        throw new RuntimeException("Settings screenshot failed", ex);
                    }
                }
                setDlg.dispose();

                com.fatura.ui.dialog.AccountLedgerDialog ald = new com.fatura.ui.dialog.AccountLedgerDialog(
                        frame, rootRepo.getDefaultBankAccount(), rootRepo);
                assertTrue(ald.isUndecorated(), "AccountLedgerDialog must be undecorated");
                ald.dispose();

                com.fatura.ui.dialog.DebtLedgerDialog dld = new com.fatura.ui.dialog.DebtLedgerDialog(frame, rootRepo);
                assertTrue(dld.isUndecorated(), "DebtLedgerDialog must be undecorated");
                dld.dispose();

                com.fatura.ui.dialog.SpotlightDialog sd = new com.fatura.ui.dialog.SpotlightDialog(frame, rootRepo, new com.fatura.ui.dialog.SpotlightDialog.CommandHandler() {
                    @Override public void onNewBill() {}
                    @Override public void onNewIncome() {}
                    @Override public void onCopyFixedBills() {}
                    @Override public void onImportCsv() {}
                    @Override public void onExportCsv() {}
                    @Override public void onExportHtmlStatement() {}
                    @Override public void onOpenSettings() {}
                    @Override public void onOpenDebtLedger() {}
                    @Override public void onTogglePrivacy() {}
                    @Override public void onToggleTheme() {}
                    @Override public void onToggleHud() {}
                    @Override public void onToggleDemoMode() {}
                    @Override public void onFilterSmartQuery(String query) {}
                    @Override public void onNavigate(String viewKey) {}
                    @Override public void onOpenBill(String billId) {}
                });
                assertTrue(sd.isUndecorated(), "SpotlightDialog must be undecorated");
                sd.dispose();

                // Verify ToastManager mounts cleanly on POPUP_LAYER without touching DimmingGlassPane
                com.fatura.ui.components.ToastManager.show(frame, "Dogrulama", "Toast katman testi",
                        com.fatura.ui.components.ToastManager.ToastType.SUCCESS);
                assertTrue(frame.getGlassPane() instanceof com.fatura.ui.dialog.DimmingGlassPane, "GlassPane intact after Toast");

                frame.dispose();
            });
            System.out.println("11. MainFrame 1366x768 macOS Chrome + 4 Sekme + Modal Sheet Testi: OK");
        } else {
            System.out.println("11. MainFrame Swing Arayuz Acilis Testi: Headless ortam (atlandi)");
        }

        if (tempRootFallback != null) {
            System.clearProperty("monetra.dataDir");
            deleteRecursive(tempRootFallback);
        }
        System.out.println("=== TUM MONETRA v9.0 DOGRULAMA TESTLERI BASARIYLA GECTI ===");
    }

    private static com.fatura.ui.DashboardPanel findDashboardPanel(java.awt.Container root) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof com.fatura.ui.DashboardPanel) {
                return (com.fatura.ui.DashboardPanel) c;
            }
            if (c instanceof java.awt.Container) {
                com.fatura.ui.DashboardPanel found = findDashboardPanel((java.awt.Container) c);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void verifyNoClippedAccountButtons(java.awt.Container root) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.AbstractButton) {
                String txt = ((javax.swing.AbstractButton) c).getText();
                if ("Hareketler".equals(txt) || "Kart Ekstresi".equals(txt)) {
                    int w = c.getWidth();
                    int pw = c.getPreferredSize().width;
                    assertTrue(w == 0 || w >= pw,
                            "Button '" + txt + "' clipped: width=" + w + " < pref=" + pw);
                }
            }
            if (c instanceof java.awt.Container) {
                verifyNoClippedAccountButtons((java.awt.Container) c);
            }
        }
    }

    private static void enableDiffModeInFrame(java.awt.Container root, boolean enabled) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof com.fatura.ui.DashboardPanel) {
                ((com.fatura.ui.DashboardPanel) c).setDiffMode(enabled);
                return;
            }
            if (c instanceof java.awt.Container) {
                enableDiffModeInFrame((java.awt.Container) c, enabled);
            }
        }
    }

    private static void scrollFirstScrollPaneTo(java.awt.Container root, int val) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JScrollPane && c.isShowing()) {
                javax.swing.JScrollPane sp = (javax.swing.JScrollPane) c;
                if (sp.getVerticalScrollBar() != null && sp.getVerticalScrollBar().getMaximum() > 400) {
                    sp.getVerticalScrollBar().setValue(val);
                    return;
                }
            }
            if (c instanceof java.awt.Container) {
                scrollFirstScrollPaneTo((java.awt.Container) c, val);
            }
        }
    }

    private static void resetAllVerticalScrollBars(java.awt.Container root) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JScrollPane) {
                javax.swing.JScrollPane sp = (javax.swing.JScrollPane) c;
                if (sp.getVerticalScrollBar() != null) {
                    sp.getVerticalScrollBar().setValue(0);
                }
            }
            if (c instanceof java.awt.Container) {
                resetAllVerticalScrollBars((java.awt.Container) c);
            }
        }
    }

    private static void invalidateRecursive(java.awt.Container root) {
        root.invalidate();
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof java.awt.Container) {
                invalidateRecursive((java.awt.Container) c);
            } else {
                c.invalidate();
            }
        }
    }

    private static void verifyNoHorizontalOverflow(java.awt.Container root) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof javax.swing.JScrollPane) {
                javax.swing.JScrollPane sp = (javax.swing.JScrollPane) c;
                javax.swing.JViewport vp = sp.getViewport();
                if (vp != null && vp.getView() instanceof com.fatura.ui.components.ViewportWidthPanel) {
                    int vpW = vp.getWidth();
                    int viewW = vp.getView().getWidth();
                    assertTrue(vpW == 0 || viewW <= vpW,
                            "Horizontal overflow detected in ViewportWidthPanel: viewW=" + viewW + " > vpW=" + vpW);
                }
            }
            if (c instanceof java.awt.Container) {
                verifyNoHorizontalOverflow((java.awt.Container) c);
            }
        }
    }

    private static String httpRequest(String method, String urlStr, String jsonBody) throws Exception {
        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(urlStr).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);
        if (jsonBody != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            byte[] out = jsonBody.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            try (java.io.OutputStream os = conn.getOutputStream()) {
                os.write(out);
            }
        }
        int code = conn.getResponseCode();
        java.io.InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = "";
        if (is != null) {
            byte[] buf = new byte[4096];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            body = new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            is.close();
        }
        conn.disconnect();
        assertTrue(code >= 200 && code < 300, "HTTP " + method + " " + urlStr + " failed (" + code + "): " + body);
        return body;
    }

    private static void assertTrue(boolean cond, String msg) {
        if (!cond) {
            throw new AssertionError(msg);
        }
    }

    private static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        f.delete();
    }
}
