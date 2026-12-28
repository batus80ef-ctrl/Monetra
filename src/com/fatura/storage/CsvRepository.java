package com.fatura.storage;

import com.fatura.model.*;

import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class CsvRepository {
    private static final String BILLS_FILE_NAME = "faturalar.csv";
    private static final String BUDGET_FILE_NAME = "butce_limitleri.csv";
    private static final String INCOME_FILE_NAME = "gelirler.csv";
    private static final String SUBSCRIPTION_FILE_NAME = "abonelikler.csv";
    private static final String ACCOUNTS_FILE_NAME = "hesaplar.csv";
    private static final String GOALS_FILE_NAME = "hedefler.csv";
    private static final String TRANSACTIONS_FILE_NAME = "hesap_hareketleri.csv";
    private static final String DEBTS_FILE_NAME = "borc_alacak.csv";
    private static final String AUTOMATION_FILE_NAME = "otomasyon_kurallari.csv";
    private static final String BACKUP_DIR_NAME = "backups";
    private static final String RECEIPTS_DIR_NAME = "dekontlar";
    private static final String VAULT_FILE_NAME = "monetra.vault";
    private static final int MAX_BACKUPS_PER_TYPE = 10;
    private static final int MAX_UNDO_HISTORY = 25;

    private static final String BILLS_HEADER = "ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama;OdemeYontemi;TuketimMiktari;ParaBirimi;OrijinalTutar;HesapID;DekontYolu;KisiSayisi";
    private static final String BUDGET_HEADER = "Kategori;AylikLimit";
    private static final String INCOME_HEADER = "ID;Ay;Kaynak;Tutar;Durum";
    private static final String SUBSCRIPTION_HEADER = "ID;Kategori;Baslik;Tutar;Gun;OdemeYontemi;Aktif;OdenenTaksit;ToplamTaksit;ParaBirimi";
    private static final String ACCOUNTS_HEADER = "ID;HesapAdi;Tur;Bakiye;Limit;HesapKesimGunu;SonOdemeGunu";
    private static final String GOALS_HEADER = "ID;HedefAdi;HedefTutar;BirikenTutar;HedefTarih";
    private static final String TRANSACTIONS_HEADER = "ID;TarihSaat;HesapID;HesapAdi;IslemTuru;Aciklama;Tutar;YeniBakiye";
    private static final String DEBTS_HEADER = "ID;KisiAdi;Tur;Aciklama;Tutar;VadeTarihi;Durum;IlgiliFaturaID";
    private static final String AUTOMATION_HEADER = "ID;KuralAdi;Tetikleyici;EsikDeger;Aksiyon;HedefId;OranVeyaTutar;Aktif;TetikSayisi;SonCalisma";
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private static final class UndoSnapshot {
        final String actionDescription;
        final List<Bill> billsCopy;
        final List<WalletAccount> accountsCopy;
        final List<AccountTransaction> transactionsCopy;
        final List<DebtEntry> debtsCopy;
        final List<SavingsGoal> goalsCopy;

        UndoSnapshot(String actionDescription, List<Bill> srcBills, List<WalletAccount> srcAccounts,
                     List<AccountTransaction> srcTx, List<DebtEntry> srcDebts, List<SavingsGoal> srcGoals) {
            this.actionDescription = actionDescription;
            this.billsCopy = new ArrayList<>(srcBills.size());
            for (Bill b : srcBills) this.billsCopy.add(b.copy());
            this.accountsCopy = new ArrayList<>(srcAccounts.size());
            for (WalletAccount a : srcAccounts) this.accountsCopy.add(a.copy());
            this.transactionsCopy = new ArrayList<>(srcTx.size());
            for (AccountTransaction t : srcTx) this.transactionsCopy.add(t.copy());
            this.debtsCopy = new ArrayList<>(srcDebts.size());
            for (DebtEntry d : srcDebts) this.debtsCopy.add(d.copy());
            this.goalsCopy = new ArrayList<>(srcGoals.size());
            for (SavingsGoal g : srcGoals) this.goalsCopy.add(new SavingsGoal(g.getId(), g.getName(), g.getTargetAmount(), g.getSavedAmount(), g.getTargetDate()));
        }
    }

    private final File baseDir;
    private final File billsFile;
    private final File budgetFile;
    private final File incomeFile;
    private final File subscriptionFile;
    private final File accountsFile;
    private final File goalsFile;
    private final File transactionsFile;
    private final File debtsFile;
    private final File automationFile;
    private final File backupDir;
    private final File receiptsDir;
    private final File vaultFile;

    private final StorageEngine storageEngine = new StorageEngine();
    private volatile DataIntegrityAuditor.AuditReport lastAuditReport;
    private volatile long lastAutoBackupMs = 0L;

    private final AppConfig config;
    private final ExchangeRateService exchangeRates;

    private final List<Bill> bills = new ArrayList<>();
    private final Map<Category, BudgetLimit> budgetLimits = new EnumMap<>(Category.class);
    private final List<Income> incomes = new ArrayList<>();
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<WalletAccount> accounts = new ArrayList<>();
    private final List<SavingsGoal> goals = new ArrayList<>();
    private final List<AccountTransaction> transactions = new ArrayList<>();
    private final List<DebtEntry> debtEntries = new ArrayList<>();
    private final List<AutomationRule> automationRules = new ArrayList<>();
    private String lastAutomationExecutionNote = "";
    private final Deque<UndoSnapshot> undoStack = new ArrayDeque<>();
    private final List<DataChangeListener> listeners = new CopyOnWriteArrayList<>();

    public CsvRepository() {
        this(resolveDefaultDataDir());
    }

    /**
     * Resolves the dedicated data/ directory, transparently migrating legacy
     * root-level CSV files into data/ for backward compatibility.
     */
    public static File resolveDefaultDataDir() {
        String customProp = System.getProperty("monetra.dataDir");
        if (customProp != null && !customProp.trim().isEmpty()) {
            File customDir = new File(customProp.trim());
            if (!customDir.exists()) customDir.mkdirs();
            return customDir;
        }
        File dataDir = new File("data");
        if (!dataDir.exists()) {
            File parentData = new File("../data");
            File grandParentData = new File("../../data");
            if (grandParentData.isDirectory()) {
                dataDir = grandParentData;
            } else if (parentData.isDirectory()) {
                dataDir = parentData;
            } else {
                dataDir.mkdirs();
            }
        }
        String[] legacyFiles = {
                BILLS_FILE_NAME, BUDGET_FILE_NAME, INCOME_FILE_NAME, SUBSCRIPTION_FILE_NAME,
                ACCOUNTS_FILE_NAME, GOALS_FILE_NAME, TRANSACTIONS_FILE_NAME, DEBTS_FILE_NAME,
                AUTOMATION_FILE_NAME, "config.properties"
        };
        for (String name : legacyFiles) {
            File legacy = new File(name);
            File target = new File(dataDir, name);
            if (legacy.exists() && legacy.isFile() && !target.exists()) {
                try {
                    Files.copy(legacy.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {}
            }
        }
        File legacyAboneler = new File("aboneler.csv");
        File targetSubs = new File(dataDir, SUBSCRIPTION_FILE_NAME);
        if (legacyAboneler.exists() && legacyAboneler.isFile() && !targetSubs.exists()) {
            try {
                Files.copy(legacyAboneler.toPath(), targetSubs.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {}
        }
        String[] legacyDirs = { BACKUP_DIR_NAME, RECEIPTS_DIR_NAME };
        for (String dirName : legacyDirs) {
            File legacyDir = new File(dirName);
            File targetDir = new File(dataDir, dirName);
            if (legacyDir.exists() && legacyDir.isDirectory() && !targetDir.exists()) {
                targetDir.mkdirs();
                File[] items = legacyDir.listFiles();
                if (items != null) {
                    for (File item : items) {
                        if (item.isFile()) {
                            try {
                                Files.copy(item.toPath(), new File(targetDir, item.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
                            } catch (IOException ignored) {}
                        }
                    }
                }
            }
        }
        return dataDir;
    }

    public CsvRepository(File baseDir) {
        this.baseDir = (baseDir != null) ? baseDir : new File(".");
        if (!this.baseDir.exists()) {
            this.baseDir.mkdirs();
        }
        this.billsFile = new File(this.baseDir, BILLS_FILE_NAME);
        this.budgetFile = new File(this.baseDir, BUDGET_FILE_NAME);
        this.incomeFile = new File(this.baseDir, INCOME_FILE_NAME);
        this.subscriptionFile = new File(this.baseDir, SUBSCRIPTION_FILE_NAME);
        this.accountsFile = new File(this.baseDir, ACCOUNTS_FILE_NAME);
        this.goalsFile = new File(this.baseDir, GOALS_FILE_NAME);
        this.transactionsFile = new File(this.baseDir, TRANSACTIONS_FILE_NAME);
        this.debtsFile = new File(this.baseDir, DEBTS_FILE_NAME);
        this.automationFile = new File(this.baseDir, AUTOMATION_FILE_NAME);
        this.backupDir = new File(this.baseDir, BACKUP_DIR_NAME);
        this.receiptsDir = new File(this.baseDir, RECEIPTS_DIR_NAME);
        this.vaultFile = new File(this.baseDir, VAULT_FILE_NAME);

        this.config = new AppConfig(this.baseDir);
        this.exchangeRates = new ExchangeRateService(this.config);
        initialize();
    }

    private void initialize() {
        createStartupBackups();

        if (!budgetFile.exists()) {
            createDefaultBudgetFile();
        }
        loadBudgetLimits();

        if (!billsFile.exists()) {
            createDefaultBillsFile();
        }
        loadBills();

        if (!incomeFile.exists()) {
            createDefaultIncomesFile();
        }
        loadIncomes();

        if (!subscriptionFile.exists()) {
            createDefaultSubscriptionsFile();
        }
        loadSubscriptions();

        if (!accountsFile.exists()) {
            createDefaultAccountsFile();
        }
        loadAccounts();

        if (!goalsFile.exists()) {
            createDefaultGoalsFile();
        }
        loadGoals();

        if (!transactionsFile.exists()) {
            createDefaultTransactionsFile();
        }
        loadTransactions();

        if (!debtsFile.exists()) {
            createDefaultDebtEntriesFile();
        }
        loadDebtEntries();

        if (!automationFile.exists()) {
            createDefaultAutomationRulesFile();
        }
        loadAutomationRules();
        runDataIntegrityAudit();
    }

    public synchronized void reloadAllData() {
        config.load();
        loadBudgetLimits();
        loadBills();
        loadIncomes();
        loadSubscriptions();
        loadAccounts();
        loadGoals();
        loadTransactions();
        loadDebtEntries();
        loadAutomationRules();
        runDataIntegrityAudit();
        notifyListeners();
    }

    public synchronized void persistAllDataFiles() {
        persistBudgetLimits();
        persistBills();
        persistIncomes();
        persistSubscriptions();
        persistAccounts();
        persistGoals();
        persistTransactions();
        persistDebtEntries();
        persistAutomationRules();
        syncVaultBundle();
    }

    public synchronized DataIntegrityAuditor.AuditReport runDataIntegrityAudit() {
        this.lastAuditReport = DataIntegrityAuditor.audit(this);
        return this.lastAuditReport;
    }

    public DataIntegrityAuditor.AuditReport getLastAuditReport() {
        if (lastAuditReport == null) {
            return runDataIntegrityAudit();
        }
        return lastAuditReport;
    }

    public StorageEngine getStorageEngine() {
        return storageEngine;
    }

    public File getVaultFile() {
        return vaultFile;
    }

    public synchronized void syncVaultBundle() {
        try {
            if (config.hasPin() && VaultCrypto.isUnlocked()) {
                StringBuilder sb = new StringBuilder();
                sb.append("# MONETRA_VAULT_V1\n");
                sb.append("## BILLS\n").append(BILLS_HEADER).append("\n");
                for (Bill b : bills) sb.append(b.toCsvLine()).append("\n");
                sb.append("## BUDGETS\n").append(BUDGET_HEADER).append("\n");
                for (BudgetLimit bl : budgetLimits.values()) sb.append(bl.toCsvLine()).append("\n");
                sb.append("## INCOMES\n").append(INCOME_HEADER).append("\n");
                for (Income inc : incomes) sb.append(inc.toCsvLine()).append("\n");
                sb.append("## ACCOUNTS\n").append(ACCOUNTS_HEADER).append("\n");
                for (WalletAccount a : accounts) sb.append(a.toCsvLine()).append("\n");
                sb.append("## GOALS\n").append(GOALS_HEADER).append("\n");
                for (SavingsGoal g : goals) sb.append(g.toCsvLine()).append("\n");
                sb.append("## SUBSCRIPTIONS\n").append(SUBSCRIPTION_HEADER).append("\n");
                for (Subscription s : subscriptions) sb.append(s.toCsvLine()).append("\n");
                String encrypted = VaultCrypto.encryptText(sb.toString());
                storageEngine.writeAtomicUtf8(vaultFile, encrypted);
            } else if (!config.hasPin() && vaultFile.exists()) {
                vaultFile.delete();
            }
        } catch (Exception e) {
            System.err.println("Şifreli kasa (monetra.vault) senkronizasyon hatası: " + e.getMessage());
        }
    }

    public synchronized void flushAndBackupOnShutdown() {
        storageEngine.runUnderWriteLock(() -> {
            if (!isVaultLocked()) {
                persistAllDataFiles();
                createBackupSnapshotNow("shutdown");
            }
        });
    }

    public synchronized void createBackupSnapshotNow(String tag) {
        if (!billsFile.exists() && !budgetFile.exists()) return;
        if (!backupDir.exists() && !backupDir.mkdirs()) return;
        String suffix = (tag != null && !tag.trim().isEmpty()) ? ("_" + tag.trim()) : "";
        String ts = LocalDateTime.now().format(BACKUP_TS) + suffix;
        if (billsFile.exists()) {
            backupSingleFile(billsFile, "faturalar_" + ts + ".csv", "faturalar_");
        }
        if (budgetFile.exists()) {
            backupSingleFile(budgetFile, "butce_limitleri_" + ts + ".csv", "butce_limitleri_");
        }
        lastAutoBackupMs = System.currentTimeMillis();
    }

    private void recordWriteBackupThrottled() {
        long now = System.currentTimeMillis();
        if (now - lastAutoBackupMs >= 15000L && billsFile.exists()) {
            createBackupSnapshotNow("auto");
        }
    }

    public boolean isVaultLocked() {
        return config.hasPin() && !VaultCrypto.isUnlocked();
    }

    public AppConfig getConfig() { return config; }
    public ExchangeRateService getExchangeRateService() { return exchangeRates; }

    // --- BACKUP MANAGEMENT (Keep last 5 per file type) ---

    private void createStartupBackups() {
        if (!billsFile.exists() && !budgetFile.exists()) {
            return;
        }
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            return;
        }

        String ts = LocalDateTime.now().format(BACKUP_TS);
        if (billsFile.exists()) {
            backupSingleFile(billsFile, "faturalar_" + ts + ".csv", "faturalar_");
        }
        if (budgetFile.exists()) {
            backupSingleFile(budgetFile, "butce_limitleri_" + ts + ".csv", "butce_limitleri_");
        }
    }

    private void backupSingleFile(File source, String backupName, String prefix) {
        try {
            Path target = new File(backupDir, backupName).toPath();
            Files.copy(source.toPath(), target, StandardCopyOption.REPLACE_EXISTING);
            pruneOldBackups(prefix);
        } catch (IOException e) {
            System.err.println("Yedekleme başarısız (" + source.getName() + "): " + e.getMessage());
        }
    }

    private void pruneOldBackups(String prefix) {
        File[] files = backupDir.listFiles((dir, name) -> name.startsWith(prefix) && name.endsWith(".csv"));
        if (files == null || files.length <= MAX_BACKUPS_PER_TYPE) {
            return;
        }
        Arrays.sort(files, Comparator.comparing(File::getName));
        int toDelete = files.length - MAX_BACKUPS_PER_TYPE;
        for (int i = 0; i < toDelete; i++) {
            files[i].delete();
        }
    }

    public List<File> listBillBackupFiles() {
        if (!backupDir.exists()) return Collections.emptyList();
        File[] files = backupDir.listFiles((dir, name) -> name.startsWith("faturalar_") && name.endsWith(".csv"));
        if (files == null || files.length == 0) return Collections.emptyList();
        Arrays.sort(files, Comparator.comparing(File::getName).reversed());
        return Arrays.asList(files);
    }

    public synchronized boolean restoreBillsFromBackup(File backupFile) {
        if (backupFile == null || !backupFile.exists()) return false;
        try {
            pushUndoSnapshot("Yedekten geri yükleme (" + backupFile.getName() + ") geri alındı");
            byte[] snapBytes = storageEngine.readAtomicBytes(backupFile);
            storageEngine.writeAtomicBytes(billsFile, snapBytes);
            loadBills();
            runDataIntegrityAudit();
            syncVaultBundle();
            notifyListeners();
            return true;
        } catch (IOException e) {
            System.err.println("Yedekten geri yükleme hatası: " + e.getMessage());
            return false;
        }
    }

    public synchronized List<Bill> previewBillsFromBackup(File backupFile) {
        if (backupFile == null || !backupFile.exists()) return Collections.emptyList();
        List<Bill> res = new ArrayList<>();
        try {
            List<String> lines = readLogicalCsvLines(backupFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Tutar"))) continue;
                Bill b = Bill.fromCsvLine(line);
                if (b != null) res.add(b);
            }
        } catch (IOException ignored) {}
        return res;
    }

    public synchronized void clearWorkspaceForFreshStart() {
        createStartupBackups();
        pushUndoSnapshot("Çalışma alanı temizliği geri alındı");
        bills.clear();
        incomes.clear();
        subscriptions.clear();
        goals.clear();
        transactions.clear();
        debtEntries.clear();
        persistBills();
        persistIncomes();
        persistSubscriptions();
        persistGoals();
        persistTransactions();
        persistDebtEntries();
        notifyListeners();
    }

    public File getBackupDir() { return backupDir; }
    public File getBaseDir() { return baseDir; }
    public File getReceiptsDir() { return receiptsDir; }

    // --- RECEIPT ATTACHMENTS (dekontlar/) ---

    public String copyReceiptFile(File sourceFile, String billIdHint) throws IOException {
        if (sourceFile == null || !sourceFile.exists()) return "";
        if (!receiptsDir.exists()) {
            receiptsDir.mkdirs();
        }
        String safeHint = (billIdHint != null && !billIdHint.trim().isEmpty())
                ? billIdHint.trim().replaceAll("[^a-zA-Z0-9_-]", "_")
                : "FTR_" + System.currentTimeMillis();
        String origName = sourceFile.getName().replaceAll("[^a-zA-Z0-9._-]", "_");
        String targetName = safeHint + "_" + origName;
        File dest = new File(receiptsDir, targetName);
        Files.copy(sourceFile.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return RECEIPTS_DIR_NAME + "/" + targetName;
    }

    public boolean openReceipt(String relativePath) {
        if (relativePath == null || relativePath.trim().isEmpty()) return false;
        File target = new File(baseDir, relativePath);
        if (!target.exists() || GraphicsEnvironment.isHeadless()) return false;
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(target);
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    // --- LISTENERS ---

    public synchronized void addListener(DataChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public synchronized void removeListener(DataChangeListener listener) {
        listeners.remove(listener);
    }

    public void notifyListeners() {
        for (DataChangeListener listener : listeners) {
            try {
                listener.onDataChanged();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    // --- ATOMIC FILE WRITE (Guarded by StorageEngine ReentrantReadWriteLock + FileDescriptor.sync) ---

    private void writeLinesAtomically(File targetFile, String header, List<String> lines) throws IOException {
        StringBuilder plain = new StringBuilder();
        plain.append(header).append(System.lineSeparator());
        for (String line : lines) {
            plain.append(line).append(System.lineSeparator());
        }

        String contentToWrite = (config.hasPin() && VaultCrypto.isUnlocked())
                ? VaultCrypto.encryptText(plain.toString())
                : plain.toString();

        storageEngine.writeAtomicUtf8WithBom(targetFile, contentToWrite);
    }

    // --- RFC-4180 MULTI-LINE RECORD READER ---

    public List<String> readLogicalCsvLinesPublic(File file) throws IOException {
        return readLogicalCsvLines(file);
    }

    private List<String> readLogicalCsvLines(File file) throws IOException {
        List<String> records = new ArrayList<>();
        if (file == null || !file.exists()) {
            return records;
        }
        byte[] rawBytes = storageEngine.readAtomicBytes(file);
        String rawText = new String(rawBytes, StandardCharsets.UTF_8);
        if (rawText.startsWith("\uFEFF")) {
            rawText = rawText.substring(1);
        }
        if (VaultCrypto.isEncryptedPayload(rawText)) {
            if (!VaultCrypto.isUnlocked()) {
                return records;
            }
            rawText = VaultCrypto.decryptText(rawText);
            if (rawText.startsWith("\uFEFF")) {
                rawText = rawText.substring(1);
            }
        }

        try (BufferedReader reader = new BufferedReader(new StringReader(rawText))) {
            String line;
            StringBuilder recordBuffer = new StringBuilder();
            boolean inQuotes = false;

            while ((line = reader.readLine()) != null) {
                if (inQuotes) {
                    recordBuffer.append("\n").append(line);
                } else {
                    recordBuffer.setLength(0);
                    recordBuffer.append(line);
                }

                int quoteCount = 0;
                for (int i = 0; i < line.length(); i++) {
                    if (line.charAt(i) == '"') {
                        quoteCount++;
                    }
                }
                if (quoteCount % 2 != 0) {
                    inQuotes = !inQuotes;
                }

                if (!inQuotes) {
                    String record = recordBuffer.toString().trim();
                    if (!record.isEmpty()) {
                        records.add(record);
                    }
                }
            }

            if (inQuotes && recordBuffer.length() > 0) {
                records.add(recordBuffer.toString().trim());
            }
        }
        return records;
    }

    // --- UNDO STACK (Ctrl+Z) ---

    private void pushUndoSnapshot(String description) {
        if (undoStack.size() >= MAX_UNDO_HISTORY) {
            undoStack.removeLast();
        }
        undoStack.push(new UndoSnapshot(description, bills, accounts, transactions, debtEntries, goals));
    }

    public synchronized boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public synchronized String undoLastBillAction() {
        if (undoStack.isEmpty()) {
            return null;
        }
        UndoSnapshot snap = undoStack.pop();
        bills.clear();
        for (Bill b : snap.billsCopy) bills.add(b.copy());
        accounts.clear();
        for (WalletAccount a : snap.accountsCopy) accounts.add(a.copy());
        transactions.clear();
        for (AccountTransaction t : snap.transactionsCopy) transactions.add(t.copy());
        debtEntries.clear();
        for (DebtEntry d : snap.debtsCopy) debtEntries.add(d.copy());
        if (snap.goalsCopy != null) {
            goals.clear();
            for (SavingsGoal g : snap.goalsCopy) {
                goals.add(new SavingsGoal(g.getId(), g.getName(), g.getTargetAmount(), g.getSavedAmount(), g.getTargetDate()));
            }
            persistGoals();
        }
        persistBills();
        persistAccounts();
        persistTransactions();
        persistDebtEntries();
        notifyListeners();
        return snap.actionDescription;
    }

    // --- FX CONVERSION REFRESH ---

    public synchronized void recalculateForeignCurrencyBills() {
        boolean changed = false;
        for (Bill b : bills) {
            if (b.isForeignCurrency()) {
                double tryVal = exchangeRates.convertToTry(b.getOriginalAmount(), b.getCurrency());
                if (Math.abs(tryVal - b.getAmount()) >= 0.01) {
                    b.setAmount(tryVal);
                    changed = true;
                }
            }
        }
        if (changed) {
            persistBills();
            notifyListeners();
        }
    }

    // --- BILLS + WALLET BALANCE TRANSITIONS ---

    public synchronized List<Bill> getBills() {
        return new ArrayList<>(bills);
    }

    public synchronized Bill getBillById(String id) {
        for (Bill b : bills) {
            if (b.getId().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public synchronized void saveBill(Bill bill) {
        if (bill == null) return;
        if (bill.isForeignCurrency()) {
            bill.setAmount(exchangeRates.convertToTry(bill.getOriginalAmount(), bill.getCurrency()));
        } else {
            bill.setOriginalAmount(bill.getAmount());
        }

        int index = -1;
        Bill oldBill = null;
        for (int i = 0; i < bills.size(); i++) {
            if (bills.get(i).getId().equals(bill.getId())) {
                index = i;
                oldBill = bills.get(i);
                break;
            }
        }

        pushUndoSnapshot(index >= 0
                ? "'" + bill.getTitle() + "' güncellemesi geri alındı"
                : "'" + bill.getTitle() + "' eklemesi geri alındı");

        boolean accountsChanged = applyWalletBalanceTransition(oldBill, bill);

        if (index >= 0) {
            bills.set(index, bill);
        } else {
            bills.add(0, bill);
        }
        persistBills();
        if (accountsChanged) {
            persistAccounts();
            persistTransactions();
        }
        notifyListeners();
    }

    private boolean applyWalletBalanceTransition(Bill oldBill, Bill newBill) {
        boolean changed = false;
        // Refund old payment if oldBill was paid from a linked account
        if (oldBill != null && oldBill.isPaid() && !oldBill.getAccountId().isEmpty()) {
            WalletAccount oldAcc = getAccountById(oldBill.getAccountId());
            if (oldAcc != null) {
                oldAcc.setBalance(oldAcc.getBalance() + oldBill.getAmount());
                recordLedgerEntry(oldAcc, AccountTransaction.TYPE_ADJUST,
                        "İptal / Değişiklik İadesi: " + oldBill.getTitle(), oldBill.getAmount());
                changed = true;
            }
        }
        // Deduct new payment if newBill is paid from a linked account
        if (newBill != null && newBill.isPaid() && !newBill.getAccountId().isEmpty()) {
            WalletAccount newAcc = getAccountById(newBill.getAccountId());
            if (newAcc != null) {
                newAcc.setBalance(newAcc.getBalance() - newBill.getAmount());
                recordLedgerEntry(newAcc, AccountTransaction.TYPE_BILL,
                        newBill.getTitle() + " (" + newBill.getCategory().getDisplayName() + ")", -newBill.getAmount());
                changed = true;
            }
        }
        return changed;
    }

    public synchronized boolean deleteBill(String id) {
        Bill existing = getBillById(id);
        if (existing == null) return false;
        pushUndoSnapshot("'" + existing.getTitle() + "' silme işlemi geri alındı");
        boolean accChanged = false;
        if (existing.isPaid() && !existing.getAccountId().isEmpty()) {
            WalletAccount acc = getAccountById(existing.getAccountId());
            if (acc != null) {
                acc.setBalance(acc.getBalance() + existing.getAmount());
                recordLedgerEntry(acc, AccountTransaction.TYPE_ADJUST,
                        "Silinen Fatura İadesi: " + existing.getTitle(), existing.getAmount());
                accChanged = true;
            }
        }
        boolean removed = bills.removeIf(b -> b.getId().equals(id));
        if (removed) {
            persistBills();
            if (accChanged) {
                persistAccounts();
                persistTransactions();
            }
            notifyListeners();
        }
        return removed;
    }

    public synchronized void clearAllBills() {
        pushUndoSnapshot("Tüm faturaları temizleme işlemi geri alındı");
        bills.clear();
        persistBills();
        notifyListeners();
    }

    public synchronized void loadSampleBills() {
        replaceWithSeasonalSampleDataset(YearMonth.of(2026, 11), true);
    }

    public synchronized void replaceWithSeasonalSampleDataset(YearMonth anchorMonth, boolean recordUndo) {
        if (recordUndo) {
            pushUndoSnapshot("12 aylık örnek veri yüklemesi geri alındı");
        }
        createBackupSnapshotNow("sample");
        DemoDataFactory.SeasonalDataset ds = DemoDataFactory.build12MonthSeasonalDataset(anchorMonth);
        bills.clear();
        bills.addAll(ds.bills);
        incomes.clear();
        incomes.addAll(ds.incomes);
        persistBills();
        persistIncomes();
        runDataIntegrityAudit();
        notifyListeners();
    }

    public synchronized int importBillsFromCsv(File externalCsv) throws IOException {
        if (externalCsv == null || !externalCsv.exists()) {
            throw new FileNotFoundException("CSV dosyası bulunamadı.");
        }
        List<String> lines = readLogicalCsvLines(externalCsv);
        List<Bill> parsed = new ArrayList<>();

        for (String line : lines) {
            if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Tutar")) || line.startsWith("OZET;")) {
                continue;
            }
            Bill bill = Bill.fromCsvLine(line);
            if (bill != null) {
                parsed.add(bill);
            }
        }

        if (parsed.isEmpty()) {
            return 0;
        }

        pushUndoSnapshot("CSV içe aktarma (" + parsed.size() + " fatura) geri alındı");
        for (Bill bill : parsed) {
            int existingIdx = -1;
            for (int i = 0; i < bills.size(); i++) {
                if (bills.get(i).getId().equals(bill.getId())) {
                    existingIdx = i;
                    break;
                }
            }
            if (existingIdx >= 0) {
                bills.set(existingIdx, bill);
            } else {
                bills.add(0, bill);
            }
        }
        persistBills();
        notifyListeners();
        return parsed.size();
    }

    public synchronized int copyFixedBillsToMonth(YearMonth targetMonth) {
        if (targetMonth == null) return 0;

        Map<String, Bill> fixedTemplates = new LinkedHashMap<>();
        List<Bill> sorted = new ArrayList<>(bills);
        sorted.sort(Comparator.comparing(Bill::getDueDate));

        for (Bill b : sorted) {
            boolean isFixed = b.getCategory().isFixedCost()
                    || b.getTitle().toLowerCase(Locale.forLanguageTag("tr")).contains("aidat");
            if (isFixed) {
                String key = b.getCategory().name() + "|" + b.getTitle().toLowerCase(Locale.forLanguageTag("tr"));
                fixedTemplates.put(key, b);
            }
        }

        List<Bill> newCopies = new ArrayList<>();
        for (Bill template : fixedTemplates.values()) {
            boolean existsInTarget = bills.stream().anyMatch(existing ->
                    existing.getDueDate() != null
                            && YearMonth.from(existing.getDueDate()).equals(targetMonth)
                            && existing.getCategory() == template.getCategory()
                            && existing.getTitle().equalsIgnoreCase(template.getTitle())
            );
            if (existsInTarget) continue;

            int day = Math.min(template.getDueDate().getDayOfMonth(), targetMonth.lengthOfMonth());
            LocalDate newDue = targetMonth.atDay(day);
            String newId = buildMonthlyBillId(template.getCategory(), template.getTitle(), targetMonth);

            while (getBillById(newId) != null || containsId(newCopies, newId)) {
                newId = newId + "-" + (newCopies.size() + 1);
            }

            String monthName = targetMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("tr")));
            Bill copy = new Bill(
                    newId,
                    template.getCategory(),
                    template.getTitle(),
                    template.getAmount(),
                    newDue,
                    Bill.STATUS_PENDING,
                    monthName + " dönemi (sabit fatura kopyası)",
                    template.getPaymentMethod(),
                    template.getConsumptionAmount(),
                    template.getCurrency(),
                    template.getOriginalAmount(),
                    template.getAccountId(),
                    ""
            );
            newCopies.add(copy);
        }

        if (!newCopies.isEmpty()) {
            pushUndoSnapshot(targetMonth + " sabit fatura kopyalaması geri alındı");
            for (Bill c : newCopies) {
                bills.add(0, c);
            }
            persistBills();
            notifyListeners();
        }
        return newCopies.size();
    }

    private boolean containsId(List<Bill> list, String id) {
        for (Bill b : list) {
            if (id.equals(b.getId())) return true;
        }
        return false;
    }

    private String buildMonthlyBillId(Category cat, String title, YearMonth ym) {
        String prefix;
        switch (cat) {
            case KIRA: prefix = "KIRA"; break;
            case INTERNET: prefix = "TNET"; break;
            case TELEFON: prefix = "TCEL"; break;
            case DIGER: prefix = title.toLowerCase(Locale.forLanguageTag("tr")).contains("aidat") ? "AIDAT" : "DGR"; break;
            default: prefix = "FTR"; break;
        }
        return String.format("%s-%04d%02d", prefix, ym.getYear(), ym.getMonthValue());
    }

    public synchronized void loadBills() {
        bills.clear();
        if (!billsFile.exists()) return;

        try {
            List<String> lines = readLogicalCsvLines(billsFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Tutar"))) {
                    continue;
                }
                Bill bill = Bill.fromCsvLine(line);
                if (bill != null) {
                    if (bill.isForeignCurrency()) {
                        bill.setAmount(exchangeRates.convertToTry(bill.getOriginalAmount(), bill.getCurrency()));
                    }
                    bills.add(bill);
                }
            }
        } catch (IOException e) {
            System.err.println("Faturalar yüklenirken hata oluştu: " + e.getMessage());
        }
    }

    public synchronized void persistBills() {
        List<String> lines = new ArrayList<>(bills.size());
        for (Bill bill : bills) {
            lines.add(bill.toCsvLine());
        }
        try {
            writeLinesAtomically(billsFile, BILLS_HEADER, lines);
            recordWriteBackupThrottled();
            syncVaultBundle();
        } catch (IOException e) {
            System.err.println("Faturalar atomik olarak kaydedilirken hata oluştu: " + e.getMessage());
        }
    }

    private void createDefaultBillsFile() {
        bills.clear();
        populateSampleData();
        persistBills();
    }

    private void populateSampleData() {
        LocalDate now = LocalDate.now();
        YearMonth ymCurr = YearMonth.of(now.getYear(), now.getMonthValue());
        YearMonth ymPrev1 = ymCurr.minusMonths(1);
        YearMonth ymPrev2 = ymCurr.minusMonths(2);
        YearMonth ymPrev3 = ymCurr.minusMonths(3);
        YearMonth ymPrev4 = ymCurr.minusMonths(4);

        String c0 = fmtYm(ymCurr);
        String c1 = fmtYm(ymPrev1);
        String c2 = fmtYm(ymPrev2);
        String c3 = fmtYm(ymPrev3);
        String c4 = fmtYm(ymPrev4);

        bills.add(new Bill("CK-" + c0, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 1450.00, ymCurr.atDay(15), Bill.STATUS_PENDING, "Yüksek klima ve ısıtıcı kullanımı", Bill.PAYMENT_CARD, 460));
        bills.add(new Bill("CK-" + c1, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 920.00, ymPrev1.atDay(16), Bill.STATUS_PAID, "Geçmiş dönem elektrik faturası", Bill.PAYMENT_AUTO, 320));
        bills.add(new Bill("CK-" + c2, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 880.00, ymPrev2.atDay(15), Bill.STATUS_PAID, "Önceki dönem elektrik faturası", Bill.PAYMENT_AUTO, 310));
        bills.add(new Bill("CK-" + c3, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 960.00, ymPrev3.atDay(15), Bill.STATUS_PAID, "Yaz klima tüketimi", Bill.PAYMENT_AUTO, 340));
        bills.add(new Bill("CK-" + c4, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 840.00, ymPrev4.atDay(15), Bill.STATUS_PAID, "Yaz başı elektrik faturası", Bill.PAYMENT_AUTO, 300));

        bills.add(new Bill("ISKI-" + c0, Category.SU, "İSKİ Su Faturası", 420.00, ymCurr.atDay(20), Bill.STATUS_PENDING, "Güncel dönem su kullanımı", Bill.PAYMENT_CARD, 18));
        bills.add(new Bill("ISKI-" + c1, Category.SU, "İSKİ Su Faturası", 390.00, ymPrev1.atDay(19), Bill.STATUS_PAID, "Geçmiş dönem su kullanımı", Bill.PAYMENT_AUTO, 17));
        bills.add(new Bill("ISKI-" + c3, Category.SU, "İSKİ Su Faturası", 410.00, ymPrev3.atDay(18), Bill.STATUS_PAID, "Önceki dönem su faturası", Bill.PAYMENT_AUTO, 18));
        bills.add(new Bill("ISKI-" + c4, Category.SU, "İSKİ Su Faturası", 395.00, ymPrev4.atDay(18), Bill.STATUS_PAID, "Önceki dönem su faturası", Bill.PAYMENT_AUTO, 17));

        bills.add(new Bill("IGDAS-" + c0, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 2350.00, ymCurr.atDay(25), Bill.STATUS_PENDING, "Kış başlangıcı kombi tüketimi", Bill.PAYMENT_CARD, 275));
        bills.add(new Bill("IGDAS-" + c1, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 750.00, ymPrev1.atDay(24), Bill.STATUS_PAID, "Geçmiş dönem sıcak su ve ocak", Bill.PAYMENT_AUTO, 115));
        bills.add(new Bill("IGDAS-" + c3, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 280.00, ymPrev3.atDay(24), Bill.STATUS_PAID, "Sıcak su ve ocak tüketimi", Bill.PAYMENT_AUTO, 45));
        bills.add(new Bill("IGDAS-" + c4, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 260.00, ymPrev4.atDay(24), Bill.STATUS_PAID, "Sıcak su ve ocak tüketimi", Bill.PAYMENT_AUTO, 42));

        bills.add(new Bill("TNET-" + c0, Category.INTERNET, "TurkNet GigaFiber 1000", 599.90, ymCurr.atDay(5), Bill.STATUS_PAID, "Sabit ev interneti", Bill.PAYMENT_AUTO, 0));
        bills.add(new Bill("TCEL-" + c0, Category.TELEFON, "Turkcell Platinum 30GB", 480.00, ymCurr.atDay(8), Bill.STATUS_PAID, "Mobil hat faturası", Bill.PAYMENT_AUTO, 0));
        bills.add(new Bill("KIRA-" + c0, Category.KIRA, "Konut Kirası", 18500.00, ymCurr.atDay(1), Bill.STATUS_PAID, "Banka havalesi ile ödendi", Bill.PAYMENT_BANK, 0));
        bills.add(new Bill("AIDAT-" + c0, Category.DIGER, "Site Yönetim Aidatı", 1250.00, ymCurr.atDay(3), Bill.STATUS_PAID, "Site aidatı ve güvenlik", Bill.PAYMENT_AUTO, 0));
    }

    // --- BUDGET OPERATIONS ---

    public synchronized Map<Category, BudgetLimit> getBudgetLimits() {
        return new EnumMap<>(budgetLimits);
    }

    public synchronized double getBudgetLimit(Category category) {
        BudgetLimit limit = budgetLimits.get(category);
        return limit != null ? limit.getMonthlyLimit() : 0.0;
    }

    public synchronized void setBudgetLimit(Category category, double amount) {
        budgetLimits.put(category, new BudgetLimit(category, amount));
        persistBudgetLimits();
        notifyListeners();
    }

    public synchronized void loadBudgetLimits() {
        budgetLimits.clear();
        for (Category cat : Category.values()) {
            budgetLimits.put(cat, new BudgetLimit(cat, getDefaultLimit(cat)));
        }

        if (!budgetFile.exists()) return;

        boolean healed = false;
        try {
            List<String> lines = readLogicalCsvLines(budgetFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Limit"))) {
                    continue;
                }
                BudgetLimit limit = BudgetLimit.fromCsvLine(line);
                if (limit != null) {
                    if (limit.getCategory() == Category.DOGALGAZ && Math.abs(limit.getMonthlyLimit() - 18000.0) < 0.01) {
                        limit.setMonthlyLimit(2000.00);
                        healed = true;
                    }
                    budgetLimits.put(limit.getCategory(), limit);
                }
            }
        } catch (IOException e) {
            System.err.println("Bütçe limitleri yüklenirken hata oluştu: " + e.getMessage());
        }
        if (healed && (!config.hasPin() || VaultCrypto.isUnlocked())) {
            persistBudgetLimits();
        }
    }

    public synchronized void persistBudgetLimits() {
        List<String> lines = new ArrayList<>(budgetLimits.size());
        for (BudgetLimit limit : budgetLimits.values()) {
            lines.add(limit.toCsvLine());
        }
        try {
            writeLinesAtomically(budgetFile, BUDGET_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Bütçe limitleri atomik olarak kaydedilirken hata oluştu: " + e.getMessage());
        }
    }

    private void createDefaultBudgetFile() {
        budgetLimits.clear();
        for (Category cat : Category.values()) {
            budgetLimits.put(cat, new BudgetLimit(cat, getDefaultLimit(cat)));
        }
        persistBudgetLimits();
    }

    private double getDefaultLimit(Category category) {
        switch (category) {
            case ELEKTRIK: return 1200.00;
            case SU: return 450.00;
            case DOGALGAZ: return 2000.00;
            case INTERNET: return 650.00;
            case TELEFON: return 550.00;
            case KIRA: return 20000.00;
            case DIGER: return 2500.00;
            default: return 1000.00;
        }
    }

    // --- INCOME OPERATIONS (gelirler.csv) ---

    public synchronized List<Income> getIncomes() {
        return new ArrayList<>(incomes);
    }

    public synchronized List<Income> getIncomesForPeriod(YearMonth period) {
        if (period == null) return new ArrayList<>(incomes);
        List<Income> res = new ArrayList<>();
        for (Income inc : incomes) {
            if (period.equals(inc.getMonth())) {
                res.add(inc);
            }
        }
        return res;
    }

    public synchronized void saveIncome(Income income) {
        if (income == null) return;
        int idx = -1;
        for (int i = 0; i < incomes.size(); i++) {
            if (incomes.get(i).getId().equals(income.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) {
            incomes.set(idx, income);
        } else {
            incomes.add(0, income);
            applyIncomeAutomationRules(income);
        }
        persistIncomes();
        notifyListeners();
    }

    public synchronized boolean deleteIncome(String id) {
        boolean removed = incomes.removeIf(i -> i.getId().equals(id));
        if (removed) {
            persistIncomes();
            notifyListeners();
        }
        return removed;
    }

    public synchronized void loadIncomes() {
        incomes.clear();
        if (!incomeFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(incomeFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kaynak") && line.contains("Tutar"))) continue;
                Income inc = Income.fromCsvLine(line);
                if (inc != null) incomes.add(inc);
            }
        } catch (IOException e) {
            System.err.println("Gelirler yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistIncomes() {
        List<String> lines = new ArrayList<>(incomes.size());
        for (Income inc : incomes) lines.add(inc.toCsvLine());
        try {
            writeLinesAtomically(incomeFile, INCOME_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Gelirler kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultIncomesFile() {
        incomes.clear();
        YearMonth anchor = findAnchorMonth();
        incomes.add(new Income("GLR-" + fmtYm(anchor) + "-1", anchor, "Maaş Geliri", 42500.00, Income.STATUS_RECEIVED));
        incomes.add(new Income("GLR-" + fmtYm(anchor) + "-2", anchor, "Danışmanlık / Ek Gelir", 4000.00, Income.STATUS_RECEIVED));
        for (int i = 1; i <= 4; i++) {
            YearMonth ym = anchor.minusMonths(i);
            incomes.add(new Income("GLR-" + fmtYm(ym) + "-1", ym, "Maaş Geliri", 42500.00, Income.STATUS_RECEIVED));
        }
        persistIncomes();
    }

    private YearMonth findAnchorMonth() {
        YearMonth best = null;
        for (Bill b : bills) {
            if (b.getDueDate() != null) {
                YearMonth ym = YearMonth.from(b.getDueDate());
                if (best == null || ym.isAfter(best)) best = ym;
            }
        }
        return (best != null) ? best : YearMonth.now();
    }

    private String fmtYm(YearMonth ym) {
        return String.format("%04d%02d", ym.getYear(), ym.getMonthValue());
    }

    // --- SUBSCRIPTIONS & INSTALLMENTS (abonelikler.csv) ---

    public synchronized List<Subscription> getSubscriptions() {
        return new ArrayList<>(subscriptions);
    }

    public synchronized void saveSubscription(Subscription sub) {
        if (sub == null) return;
        int idx = -1;
        for (int i = 0; i < subscriptions.size(); i++) {
            if (subscriptions.get(i).getId().equals(sub.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) subscriptions.set(idx, sub);
        else subscriptions.add(0, sub);
        persistSubscriptions();
        notifyListeners();
    }

    public synchronized boolean deleteSubscription(String id) {
        boolean removed = subscriptions.removeIf(s -> s.getId().equals(id));
        if (removed) {
            persistSubscriptions();
            notifyListeners();
        }
        return removed;
    }

    public synchronized int applySubscriptionsToMonth(YearMonth targetMonth) {
        if (targetMonth == null) return 0;
        List<Bill> created = new ArrayList<>();
        boolean subUpdated = false;

        for (Subscription sub : subscriptions) {
            if (!sub.isActive() || sub.isInstallmentFinished()) {
                continue;
            }
            boolean alreadyExists = bills.stream().anyMatch(b ->
                    b.getDueDate() != null
                            && YearMonth.from(b.getDueDate()).equals(targetMonth)
                            && b.getCategory() == sub.getCategory()
                            && b.getTitle().equalsIgnoreCase(sub.getTitle())
            );
            if (alreadyExists) continue;

            int day = Math.min(sub.getDayOfMonth(), targetMonth.lengthOfMonth());
            LocalDate dueDate = targetMonth.atDay(day);
            String newId = buildMonthlyBillId(sub.getCategory(), sub.getTitle(), targetMonth);
            while (getBillById(newId) != null || containsId(created, newId)) {
                newId = newId + "-" + (created.size() + 1);
            }

            if (sub.getTotalInstallments() > 0) {
                sub.setPaidInstallments(sub.getPaidInstallments() + 1);
                subUpdated = true;
            }

            double tryAmount = sub.getTryAmount(exchangeRates);
            String desc = sub.getTotalInstallments() > 0
                    ? String.format("Abonelik / Taksit (%s)", sub.getInstallmentLabel())
                    : "Otomatik düzenli abonelik";
            created.add(new Bill(
                    newId,
                    sub.getCategory(),
                    sub.getTitle(),
                    tryAmount,
                    dueDate,
                    Bill.STATUS_PENDING,
                    desc,
                    sub.getPaymentMethod(),
                    0.0,
                    sub.getCurrency(),
                    sub.getAmount(),
                    "",
                    ""
            ));
        }

        if (!created.isEmpty()) {
            pushUndoSnapshot(targetMonth + " abonelik oluşturması geri alındı");
            for (Bill b : created) bills.add(0, b);
            persistBills();
            if (subUpdated) persistSubscriptions();
            notifyListeners();
        }
        return created.size();
    }

    public synchronized void loadSubscriptions() {
        subscriptions.clear();
        if (!subscriptionFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(subscriptionFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Tutar"))) continue;
                Subscription sub = Subscription.fromCsvLine(line);
                if (sub != null) subscriptions.add(sub);
            }
        } catch (IOException e) {
            System.err.println("Abonelikler yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistSubscriptions() {
        List<String> lines = new ArrayList<>(subscriptions.size());
        for (Subscription sub : subscriptions) lines.add(sub.toCsvLine());
        try {
            writeLinesAtomically(subscriptionFile, SUBSCRIPTION_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Abonelikler kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultSubscriptionsFile() {
        subscriptions.clear();
        subscriptions.add(new Subscription("ABN-KIRA", Category.KIRA, "Konut Kirası", 18500.00, 1, Bill.PAYMENT_BANK, true, 0, 0, ExchangeRateService.CURRENCY_TRY));
        subscriptions.add(new Subscription("ABN-TNET", Category.INTERNET, "TurkNet GigaFiber 1000", 599.90, 5, Bill.PAYMENT_AUTO, true, 0, 0, ExchangeRateService.CURRENCY_TRY));
        subscriptions.add(new Subscription("ABN-TCEL", Category.TELEFON, "Turkcell Platinum 30GB", 480.00, 8, Bill.PAYMENT_AUTO, true, 0, 0, ExchangeRateService.CURRENCY_TRY));
        subscriptions.add(new Subscription("ABN-AIDAT", Category.DIGER, "Site Yönetim Aidatı", 1250.00, 3, Bill.PAYMENT_AUTO, true, 0, 0, ExchangeRateService.CURRENCY_TRY));
        subscriptions.add(new Subscription("ABN-CIHAZ", Category.TELEFON, "Akıllı Saat Taksidi", 950.00, 12, Bill.PAYMENT_CARD, true, 3, 6, ExchangeRateService.CURRENCY_TRY));
        subscriptions.add(new Subscription("ABN-GAI", Category.DIGER, "Google AI Pro", 20.00, 18, Bill.PAYMENT_CARD, true, 0, 0, ExchangeRateService.CURRENCY_USD));
        persistSubscriptions();
    }

    // --- MULTI-ACCOUNT WALLET OPERATIONS (hesaplar.csv) ---

    public synchronized List<WalletAccount> getAccounts() {
        return new ArrayList<>(accounts);
    }

    public synchronized WalletAccount getAccountById(String id) {
        if (id == null || id.trim().isEmpty()) return null;
        for (WalletAccount acc : accounts) {
            if (acc.getId().equals(id)) return acc;
        }
        return null;
    }

    public synchronized WalletAccount getDefaultBankAccount() {
        for (WalletAccount acc : accounts) {
            if (!acc.isCreditCard()) return acc;
        }
        return accounts.isEmpty() ? null : accounts.get(0);
    }

    public synchronized void saveAccount(WalletAccount account) {
        if (account == null) return;
        int idx = -1;
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).getId().equals(account.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) accounts.set(idx, account);
        else accounts.add(account);
        persistAccounts();
        notifyListeners();
    }

    public synchronized boolean deleteAccount(String id) {
        boolean removed = accounts.removeIf(a -> a.getId().equals(id));
        if (removed) {
            persistAccounts();
            notifyListeners();
        }
        return removed;
    }

    public synchronized void loadAccounts() {
        accounts.clear();
        if (!accountsFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(accountsFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("HesapAdi") && line.contains("Bakiye"))) continue;
                WalletAccount acc = WalletAccount.fromCsvLine(line);
                if (acc != null) accounts.add(acc);
            }
        } catch (IOException e) {
            System.err.println("Hesaplar yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistAccounts() {
        List<String> lines = new ArrayList<>(accounts.size());
        for (WalletAccount acc : accounts) lines.add(acc.toCsvLine());
        try {
            writeLinesAtomically(accountsFile, ACCOUNTS_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Hesaplar kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultAccountsFile() {
        accounts.clear();
        accounts.add(new WalletAccount("HSP-MAAS", "Maaş Hesabı (Vadesiz)", WalletAccount.TYPE_BANK, 28500.00, 0.00, 1, 1));
        accounts.add(new WalletAccount("HSP-KART", "Bonus / Kredi Kartı", WalletAccount.TYPE_CARD, 42500.00, 50000.00, 15, 25));
        accounts.add(new WalletAccount("HSP-NAKIT", "Nakit & Birikim", WalletAccount.TYPE_CASH, 15000.00, 0.00, 1, 1));
        persistAccounts();
    }

    public synchronized double payCreditCardStatement(String cardAccountId, String sourceBankAccountId) {
        WalletAccount card = getAccountById(cardAccountId);
        if (card == null || !card.isCreditCard()) return 0.0;
        return payCreditCardStatement(cardAccountId, sourceBankAccountId, card.getCardUsedAmount());
    }

    public synchronized double payCreditCardStatement(String cardAccountId, String sourceBankAccountId, double payAmount) {
        WalletAccount card = getAccountById(cardAccountId);
        WalletAccount bank = getAccountById(sourceBankAccountId);
        if (card == null || !card.isCreditCard() || bank == null || bank.isCreditCard()) {
            return 0.0;
        }
        double debt = card.getCardUsedAmount();
        double actualPay = Math.min(debt, Math.max(0.0, payAmount));
        if (actualPay <= 0.01) return 0.0;

        pushUndoSnapshot("Kredi kartı ekstresi ödemesi (" + card.getName() + ") geri alındı");
        bank.setBalance(bank.getBalance() - actualPay);
        card.setBalance(Math.min(card.getLimit(), card.getBalance() + actualPay));

        String modeTag = (actualPay + 0.05 >= debt) ? "Tam Ekstre Ödemesi" : "Kısmi / Asgari Ekstre Ödemesi";
        recordLedgerEntry(bank, AccountTransaction.TYPE_CARD_PAY,
                card.getName() + " — " + modeTag, -actualPay);
        recordLedgerEntry(card, AccountTransaction.TYPE_CARD_PAY,
                bank.getName() + " hesabından " + modeTag, actualPay);

        persistAccounts();
        persistTransactions();
        notifyListeners();
        return actualPay;
    }

    /**
     * Double-Entry Graph Ledger transfer between two internal accounts (e.g. Bank -> Credit Card or Bank -> Cash).
     * Updates balances cleanly and writes dual offsetting entries without distorting expense KPIs.
     */
    public synchronized boolean transferBetweenAccounts(String fromAccountId, String toAccountId, double amount, String note) {
        if (amount <= 0.01) return false;
        WalletAccount from = getAccountById(fromAccountId);
        WalletAccount to = getAccountById(toAccountId);
        if (from == null || to == null || from.getId().equals(to.getId())) return false;

        if (!from.isCreditCard() && to.isCreditCard()) {
            double paid = payCreditCardStatement(to.getId(), from.getId(), amount);
            return paid > 0.01;
        }

        pushUndoSnapshot("Hesap transferi (" + from.getName() + " → " + to.getName() + ") geri alındı");
        from.setBalance(from.getBalance() - amount);
        to.setBalance(to.getBalance() + amount);

        String cleanNote = (note != null && !note.trim().isEmpty()) ? (" — " + note.trim()) : "";
        recordLedgerEntry(from, AccountTransaction.TYPE_TRANSFER,
                to.getName() + " hesabına giden transfer" + cleanNote, -amount);
        recordLedgerEntry(to, AccountTransaction.TYPE_TRANSFER,
                from.getName() + " hesabından gelen transfer" + cleanNote, amount);

        persistAccounts();
        persistTransactions();
        notifyListeners();
        return true;
    }

    /**
     * Double-Entry transfer from an internal bank/cash account to a SavingsGoal piggybank
     * without counting the internal saving movement as an expense KPI.
     */
    public synchronized boolean transferToSavingsGoal(String fromAccountId, String goalId, double amount, String note) {
        if (amount <= 0.01) return false;
        WalletAccount from = getAccountById(fromAccountId);
        SavingsGoal targetGoal = null;
        for (SavingsGoal g : goals) {
            if (g.getId().equals(goalId)) {
                targetGoal = g;
                break;
            }
        }
        if (from == null || targetGoal == null) return false;

        pushUndoSnapshot("Hedef kumbara aktarımı (" + targetGoal.getName() + ") geri alındı");
        from.setBalance(from.getBalance() - amount);
        targetGoal.setSavedAmount(targetGoal.getSavedAmount() + amount);

        String cleanNote = (note != null && !note.trim().isEmpty()) ? (" — " + note.trim()) : "";
        recordLedgerEntry(from, AccountTransaction.TYPE_GOAL,
                targetGoal.getName() + " kumbarasına aktarım" + cleanNote, -amount);

        persistAccounts();
        persistGoals();
        persistTransactions();
        notifyListeners();
        return true;
    }

    // --- AUTOMATION RULES STUDIO (otomasyon_kurallari.csv) ---

    public synchronized List<AutomationRule> getAutomationRules() {
        return new ArrayList<>(automationRules);
    }

    public synchronized void saveAutomationRule(AutomationRule rule) {
        if (rule == null) return;
        int idx = -1;
        for (int i = 0; i < automationRules.size(); i++) {
            if (automationRules.get(i).getId().equals(rule.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) automationRules.set(idx, rule);
        else automationRules.add(0, rule);
        persistAutomationRules();
        notifyListeners();
    }

    public synchronized boolean deleteAutomationRule(String id) {
        boolean removed = automationRules.removeIf(r -> r.getId().equals(id));
        if (removed) {
            persistAutomationRules();
            notifyListeners();
        }
        return removed;
    }

    public synchronized String getLastAutomationExecutionNote() {
        return lastAutomationExecutionNote;
    }

    private void applyIncomeAutomationRules(Income income) {
        if (income == null || income.getAmount() <= 0 || automationRules.isEmpty()) return;
        boolean rulesChanged = false;
        boolean goalsChanged = false;
        for (AutomationRule r : automationRules) {
            if (!r.isEnabled() || !AutomationRule.TRIG_INCOME_ADDED.equals(r.getTriggerType())) continue;
            if (AutomationRule.ACT_ALLOCATE_GOAL_PCT.equals(r.getActionType()) && !goals.isEmpty()) {
                SavingsGoal target = null;
                if (r.getTargetId() != null && !r.getTargetId().isEmpty()) {
                    for (SavingsGoal g : goals) {
                        if (g.getId().equals(r.getTargetId())) {
                            target = g;
                            break;
                        }
                    }
                }
                if (target == null) target = goals.get(0);
                double alloc = Math.round(income.getAmount() * (r.getActionParam() / 100.0) * 100.0) / 100.0;
                if (alloc > 0) {
                    target.setSavedAmount(target.getSavedAmount() + alloc);
                    r.markFiredNow();
                    rulesChanged = true;
                    goalsChanged = true;
                    lastAutomationExecutionNote = String.format(java.util.Locale.forLanguageTag("tr-TR"),
                            "%s kuralı tetiklendi: '%s' hedefine %,.2f ₺ ayrıldı.",
                            r.getName(), target.getName(), alloc);
                }
            }
        }
        if (goalsChanged) persistGoals();
        if (rulesChanged) persistAutomationRules();
    }

    public synchronized void loadAutomationRules() {
        automationRules.clear();
        if (!automationFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(automationFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("KuralAdi") && line.contains("Tetikleyici"))) continue;
                AutomationRule r = AutomationRule.fromCsvLine(line);
                if (r != null) automationRules.add(r);
            }
        } catch (IOException e) {
            System.err.println("Otomasyon kuralları yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistAutomationRules() {
        List<String> lines = new ArrayList<>(automationRules.size());
        for (AutomationRule r : automationRules) lines.add(r.toCsvLine());
        try {
            writeLinesAtomically(automationFile, AUTOMATION_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Otomasyon kuralları kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultAutomationRulesFile() {
        automationRules.clear();
        automationRules.add(new AutomationRule(
                "OTO-GELIR",
                "Otomatik Hedef Payı (%15)",
                AutomationRule.TRIG_INCOME_ADDED,
                0.0,
                AutomationRule.ACT_ALLOCATE_GOAL_PCT,
                "HDF-MAC",
                15.0,
                true,
                0,
                null
        ));
        automationRules.add(new AutomationRule(
                "OTO-LIMIT",
                "Anomali Harcama Kalkanı (>%30)",
                AutomationRule.TRIG_BILL_SPIKE,
                30.0,
                AutomationRule.ACT_TIGHTEN_DAILY_PCT,
                "",
                15.0,
                true,
                0,
                null
        ));
        automationRules.add(new AutomationRule(
                "OTO-VADE",
                "Geciken Fatura Tepsi Alarmı",
                AutomationRule.TRIG_BILL_OVERDUE,
                1.0,
                AutomationRule.ACT_NOTIFY_URGENT,
                "",
                1.0,
                true,
                0,
                null
        ));
        persistAutomationRules();
    }

    // --- ACCOUNT TRANSACTIONS LEDGER (hesap_hareketleri.csv) ---

    private void recordLedgerEntry(WalletAccount account, String type, String desc, double amount) {
        if (account == null) return;
        AccountTransaction tx = new AccountTransaction(
                null, LocalDateTime.now(), account.getId(), account.getName(),
                type, desc, amount, account.getBalance()
        );
        transactions.add(0, tx);
    }

    public synchronized void recordIncomeToAccount(Income income, String accountId) {
        if (income == null) return;
        saveIncome(income);
        WalletAccount target = (accountId != null && !accountId.isEmpty()) ? getAccountById(accountId) : getDefaultBankAccount();
        if (target != null && !target.isCreditCard() && Income.STATUS_RECEIVED.equals(income.getStatus())) {
            pushUndoSnapshot("Gelir girişi (" + income.getSource() + ") geri alındı");
            target.setBalance(target.getBalance() + income.getAmount());
            recordLedgerEntry(target, AccountTransaction.TYPE_INCOME, income.getSource() + " (" + income.getMonth() + ")", income.getAmount());
            persistAccounts();
            persistTransactions();
            notifyListeners();
        }
    }

    public synchronized List<AccountTransaction> getTransactions() {
        return new ArrayList<>(transactions);
    }

    public synchronized List<AccountTransaction> getTransactionsForAccount(String accountId) {
        List<AccountTransaction> res = new ArrayList<>();
        for (AccountTransaction tx : transactions) {
            if (accountId == null || accountId.equals(tx.getAccountId())) {
                res.add(tx);
            }
        }
        return res;
    }

    public synchronized void loadTransactions() {
        transactions.clear();
        if (!transactionsFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(transactionsFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("HesapID") && line.contains("IslemTuru"))) continue;
                AccountTransaction tx = AccountTransaction.fromCsvLine(line);
                if (tx != null) transactions.add(tx);
            }
        } catch (IOException e) {
            System.err.println("Hesap hareketleri yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistTransactions() {
        List<String> lines = new ArrayList<>(transactions.size());
        for (AccountTransaction tx : transactions) lines.add(tx.toCsvLine());
        try {
            writeLinesAtomically(transactionsFile, TRANSACTIONS_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Hesap hareketleri kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultTransactionsFile() {
        transactions.clear();
        LocalDateTime now = LocalDateTime.now();
        transactions.add(new AccountTransaction("HRK-001", now.minusDays(8), "HSP-MAAS", "Maaş Hesabı (Vadesiz)",
                AccountTransaction.TYPE_INCOME, "Maaş Geliri Girişi", 42500.00, 48850.00));
        transactions.add(new AccountTransaction("HRK-002", now.minusDays(7), "HSP-MAAS", "Maaş Hesabı (Vadesiz)",
                AccountTransaction.TYPE_BILL, "Konut Kirası (Kira)", -18500.00, 30350.00));
        transactions.add(new AccountTransaction("HRK-003", now.minusDays(5), "HSP-MAAS", "Maaş Hesabı (Vadesiz)",
                AccountTransaction.TYPE_BILL, "Site Yönetim Aidatı (Diğer)", -1250.00, 29100.00));
        transactions.add(new AccountTransaction("HRK-004", now.minusDays(3), "HSP-MAAS", "Maaş Hesabı (Vadesiz)",
                AccountTransaction.TYPE_BILL, "TurkNet GigaFiber 1000 (İnternet)", -599.90, 28500.10));
        transactions.add(new AccountTransaction("HRK-005", now.minusDays(2), "HSP-KART", "Bonus / Kredi Kartı",
                AccountTransaction.TYPE_BILL, "Dönem İçi Market & Fatura Harcamaları", -7500.00, 42500.00));
        persistTransactions();
    }

    // --- DEBT & RECEIVABLES LEDGER (borc_alacak.csv) ---

    public synchronized List<DebtEntry> getDebtEntries() {
        return new ArrayList<>(debtEntries);
    }

    public synchronized void saveDebtEntry(DebtEntry entry) {
        if (entry == null) return;
        int idx = -1;
        for (int i = 0; i < debtEntries.size(); i++) {
            if (debtEntries.get(i).getId().equals(entry.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) debtEntries.set(idx, entry);
        else debtEntries.add(0, entry);
        persistDebtEntries();
        notifyListeners();
    }

    public synchronized boolean deleteDebtEntry(String id) {
        boolean removed = debtEntries.removeIf(d -> d.getId().equals(id));
        if (removed) {
            persistDebtEntries();
            notifyListeners();
        }
        return removed;
    }

    public synchronized void recordSharedBillReceivable(Bill bill, String personName) {
        if (bill == null || bill.getSplitCount() <= 1) return;
        String cleanPerson = (personName != null && !personName.trim().isEmpty())
                ? personName.trim()
                : "Ortak Kişi";
        double otherShare = bill.getAmount() * (bill.getSplitCount() - 1);
        DebtEntry existing = null;
        for (DebtEntry d : debtEntries) {
            if (bill.getId().equals(d.getRelatedBillId())) {
                existing = d;
                break;
            }
        }
        if (existing != null) {
            existing.setPersonName(cleanPerson);
            existing.setAmount(otherShare);
            existing.setDueDate(bill.getDueDate());
            existing.setDescription(bill.getTitle() + " (" + bill.getSplitCount() + " kişilik paylaşım)");
        } else {
            debtEntries.add(0, new DebtEntry(null, cleanPerson, DebtEntry.TYPE_RECEIVABLE,
                    bill.getTitle() + " (" + bill.getSplitCount() + " kişilik paylaşım)",
                    otherShare, bill.getDueDate(), DebtEntry.STATUS_PENDING, bill.getId()));
        }
        persistDebtEntries();
        notifyListeners();
    }

    public synchronized boolean settleDebtEntry(String debtId, String accountId) {
        DebtEntry target = null;
        for (DebtEntry d : debtEntries) {
            if (d.getId().equals(debtId)) {
                target = d;
                break;
            }
        }
        if (target == null || target.isSettled()) return false;
        WalletAccount acc = (accountId != null && !accountId.isEmpty()) ? getAccountById(accountId) : getDefaultBankAccount();

        pushUndoSnapshot((target.isReceivable() ? "Alacak tahsilatı (" : "Borç ödemesi (") + target.getPersonName() + ") geri alındı");
        target.setStatus(DebtEntry.STATUS_SETTLED);

        if (acc != null) {
            double delta = target.isReceivable() ? target.getAmount() : -target.getAmount();
            acc.setBalance(acc.getBalance() + delta);
            recordLedgerEntry(acc,
                    target.isReceivable() ? AccountTransaction.TYPE_DEBT_IN : AccountTransaction.TYPE_DEBT_OUT,
                    target.getPersonName() + " — " + target.getDescription(),
                    delta);
            persistAccounts();
            persistTransactions();
        }
        persistDebtEntries();
        notifyListeners();
        return true;
    }

    public synchronized void loadDebtEntries() {
        debtEntries.clear();
        if (!debtsFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(debtsFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("KisiAdi") && line.contains("Tutar"))) continue;
                DebtEntry d = DebtEntry.fromCsvLine(line);
                if (d != null) debtEntries.add(d);
            }
        } catch (IOException e) {
            System.err.println("Borç/Alacak defteri yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistDebtEntries() {
        List<String> lines = new ArrayList<>(debtEntries.size());
        for (DebtEntry d : debtEntries) lines.add(d.toCsvLine());
        try {
            writeLinesAtomically(debtsFile, DEBTS_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Borç/Alacak defteri kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultDebtEntriesFile() {
        debtEntries.clear();
        LocalDate now = LocalDate.now();
        debtEntries.add(new DebtEntry("BRL-001", "Ahmet (Ev Arkadaşı)", DebtEntry.TYPE_RECEIVABLE,
                "TurkNet & Elektrik Ortak Fatura Payı", 725.00, now.plusDays(4), DebtEntry.STATUS_PENDING, ""));
        debtEntries.add(new DebtEntry("BRL-002", "Mehmet", DebtEntry.TYPE_PAYABLE,
                "Ortak Apartman Temizlik Gideri", 300.00, now.plusDays(6), DebtEntry.STATUS_PENDING, ""));
        persistDebtEntries();
    }

    // --- SAVINGS GOALS OPERATIONS (hedefler.csv) ---

    public synchronized List<SavingsGoal> getGoals() {
        return new ArrayList<>(goals);
    }

    public synchronized void saveGoal(SavingsGoal goal) {
        if (goal == null) return;
        int idx = -1;
        for (int i = 0; i < goals.size(); i++) {
            if (goals.get(i).getId().equals(goal.getId())) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) goals.set(idx, goal);
        else goals.add(0, goal);
        persistGoals();
        notifyListeners();
    }

    public synchronized boolean deleteGoal(String id) {
        boolean removed = goals.removeIf(g -> g.getId().equals(id));
        if (removed) {
            persistGoals();
            notifyListeners();
        }
        return removed;
    }

    public synchronized void loadGoals() {
        goals.clear();
        if (!goalsFile.exists()) return;
        try {
            List<String> lines = readLogicalCsvLines(goalsFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("HedefAdi") && line.contains("HedefTutar"))) continue;
                SavingsGoal goal = SavingsGoal.fromCsvLine(line);
                if (goal != null) goals.add(goal);
            }
        } catch (IOException e) {
            System.err.println("Hedefler yüklenirken hata: " + e.getMessage());
        }
    }

    public synchronized void persistGoals() {
        List<String> lines = new ArrayList<>(goals.size());
        for (SavingsGoal g : goals) lines.add(g.toCsvLine());
        try {
            writeLinesAtomically(goalsFile, GOALS_HEADER, lines);
        } catch (IOException e) {
            System.err.println("Hedefler kaydedilirken hata: " + e.getMessage());
        }
    }

    private void createDefaultGoalsFile() {
        goals.clear();
        goals.add(new SavingsGoal("HDF-MAC", "MacBook Pro / Teknoloji Fonu", 65000.00, 22500.00, LocalDate.now().plusMonths(5)));
        goals.add(new SavingsGoal("HDF-ACIL", "6 Aylık Acil Durum Kumbarası", 120000.00, 43500.00, LocalDate.now().plusMonths(8)));
        persistGoals();
    }
}
