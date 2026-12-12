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
    private static final String BACKUP_DIR_NAME = "backups";
    private static final String RECEIPTS_DIR_NAME = "dekontlar";
    private static final int MAX_BACKUPS_PER_TYPE = 5;
    private static final int MAX_UNDO_HISTORY = 25;

    private static final String BILLS_HEADER = "ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama;OdemeYontemi;TuketimMiktari;ParaBirimi;OrijinalTutar;HesapID;DekontYolu;KisiSayisi";
    private static final String BUDGET_HEADER = "Kategori;AylikLimit";
    private static final String INCOME_HEADER = "ID;Ay;Kaynak;Tutar;Durum";
    private static final String SUBSCRIPTION_HEADER = "ID;Kategori;Baslik;Tutar;Gun;OdemeYontemi;Aktif;OdenenTaksit;ToplamTaksit;ParaBirimi";
    private static final String ACCOUNTS_HEADER = "ID;HesapAdi;Tur;Bakiye;Limit;HesapKesimGunu;SonOdemeGunu";
    private static final String GOALS_HEADER = "ID;HedefAdi;HedefTutar;BirikenTutar;HedefTarih";
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private static final class UndoSnapshot {
        final String actionDescription;
        final List<Bill> billsCopy;
        final List<WalletAccount> accountsCopy;

        UndoSnapshot(String actionDescription, List<Bill> srcBills, List<WalletAccount> srcAccounts) {
            this.actionDescription = actionDescription;
            this.billsCopy = new ArrayList<>(srcBills.size());
            for (Bill b : srcBills) this.billsCopy.add(b.copy());
            this.accountsCopy = new ArrayList<>(srcAccounts.size());
            for (WalletAccount a : srcAccounts) this.accountsCopy.add(a.copy());
        }
    }

    private final File baseDir;
    private final File billsFile;
    private final File budgetFile;
    private final File incomeFile;
    private final File subscriptionFile;
    private final File accountsFile;
    private final File goalsFile;
    private final File backupDir;
    private final File receiptsDir;

    private final AppConfig config;
    private final ExchangeRateService exchangeRates;

    private final List<Bill> bills = new ArrayList<>();
    private final Map<Category, BudgetLimit> budgetLimits = new EnumMap<>(Category.class);
    private final List<Income> incomes = new ArrayList<>();
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<WalletAccount> accounts = new ArrayList<>();
    private final List<SavingsGoal> goals = new ArrayList<>();
    private final Deque<UndoSnapshot> undoStack = new ArrayDeque<>();
    private final List<DataChangeListener> listeners = new CopyOnWriteArrayList<>();

    public CsvRepository() {
        this(new File("."));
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
        this.backupDir = new File(this.baseDir, BACKUP_DIR_NAME);
        this.receiptsDir = new File(this.baseDir, RECEIPTS_DIR_NAME);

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
    }

    public synchronized void reloadAllData() {
        config.load();
        loadBudgetLimits();
        loadBills();
        loadIncomes();
        loadSubscriptions();
        loadAccounts();
        loadGoals();
        notifyListeners();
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
            Files.copy(backupFile.toPath(), billsFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            loadBills();
            notifyListeners();
            return true;
        } catch (IOException e) {
            System.err.println("Yedekten geri yükleme hatası: " + e.getMessage());
            return false;
        }
    }

    public synchronized void clearWorkspaceForFreshStart() {
        createStartupBackups();
        pushUndoSnapshot("Çalışma alanı temizliği geri alındı");
        bills.clear();
        incomes.clear();
        subscriptions.clear();
        goals.clear();
        persistBills();
        persistIncomes();
        persistSubscriptions();
        persistGoals();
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

    // --- ATOMIC FILE WRITE ---

    private void writeLinesAtomically(File targetFile, String header, List<String> lines) throws IOException {
        File parent = targetFile.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        File tempFile = new File(parent, targetFile.getName() + ".tmp");

        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8))) {
            writer.write("\uFEFF");
            writer.write(header);
            writer.newLine();

            for (String line : lines) {
                writer.write(line);
                writer.newLine();
            }
            writer.flush();
        }

        Path src = tempFile.toPath();
        Path dest = targetFile.toPath();
        try {
            Files.move(src, dest, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(src, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // --- RFC-4180 MULTI-LINE RECORD READER ---

    private List<String> readLogicalCsvLines(File file) throws IOException {
        List<String> records = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            StringBuilder recordBuffer = new StringBuilder();
            boolean inQuotes = false;
            boolean firstLine = true;

            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    if (line.startsWith("\uFEFF")) {
                        line = line.substring(1);
                    }
                    firstLine = false;
                }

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
        undoStack.push(new UndoSnapshot(description, bills, accounts));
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
        persistBills();
        persistAccounts();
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
                changed = true;
            }
        }
        // Deduct new payment if newBill is paid from a linked account
        if (newBill != null && newBill.isPaid() && !newBill.getAccountId().isEmpty()) {
            WalletAccount newAcc = getAccountById(newBill.getAccountId());
            if (newAcc != null) {
                newAcc.setBalance(newAcc.getBalance() - newBill.getAmount());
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
                accChanged = true;
            }
        }
        boolean removed = bills.removeIf(b -> b.getId().equals(id));
        if (removed) {
            persistBills();
            if (accChanged) persistAccounts();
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
        pushUndoSnapshot("Örnek fatura yüklemesi geri alındı");
        bills.clear();
        populateSampleData();
        persistBills();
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
        if (healed) {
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
        if (idx >= 0) incomes.set(idx, income);
        else incomes.add(0, income);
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
        WalletAccount bank = getAccountById(sourceBankAccountId);
        if (card == null || !card.isCreditCard() || bank == null || bank.isCreditCard()) {
            return 0.0;
        }
        double debt = card.getCardUsedAmount();
        if (debt <= 0.01) return 0.0;

        pushUndoSnapshot("Kredi kartı ekstresi ödemesi (" + card.getName() + ") geri alındı");
        bank.setBalance(bank.getBalance() - debt);
        card.setBalance(card.getLimit());
        persistAccounts();
        notifyListeners();
        return debt;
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
