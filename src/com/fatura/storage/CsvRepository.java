package com.fatura.storage;

import com.fatura.model.Bill;
import com.fatura.model.BudgetLimit;
import com.fatura.model.Category;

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
import java.util.concurrent.CopyOnWriteArrayList;

public class CsvRepository {
    private static final String BILLS_FILE_NAME = "faturalar.csv";
    private static final String BUDGET_FILE_NAME = "butce_limitleri.csv";
    private static final String BACKUP_DIR_NAME = "backups";
    private static final int MAX_BACKUPS_PER_TYPE = 5;

    private static final String BILLS_HEADER = "ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama";
    private static final String BUDGET_HEADER = "Kategori;AylikLimit";
    private static final DateTimeFormatter BACKUP_TS = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    private final File baseDir;
    private final File billsFile;
    private final File budgetFile;
    private final File backupDir;

    private final List<Bill> bills = new ArrayList<>();
    private final Map<Category, BudgetLimit> budgetLimits = new EnumMap<>(Category.class);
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
        this.backupDir = new File(this.baseDir, BACKUP_DIR_NAME);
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
    }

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

    public File getBackupDir() {
        return backupDir;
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

                // Count unescaped quotes to check if record spans multiple lines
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

    // --- BILLS OPERATIONS ---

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
        int index = -1;
        for (int i = 0; i < bills.size(); i++) {
            if (bills.get(i).getId().equals(bill.getId())) {
                index = i;
                break;
            }
        }
        if (index >= 0) {
            bills.set(index, bill);
        } else {
            bills.add(0, bill);
        }
        persistBills();
        notifyListeners();
    }

    public synchronized boolean deleteBill(String id) {
        boolean removed = bills.removeIf(b -> b.getId().equals(id));
        if (removed) {
            persistBills();
            notifyListeners();
        }
        return removed;
    }

    public synchronized void clearAllBills() {
        bills.clear();
        persistBills();
        notifyListeners();
    }

    public synchronized void loadSampleBills() {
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
        int importedCount = 0;

        for (String line : lines) {
            if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Tutar")) || line.startsWith("OZET;")) {
                continue;
            }
            Bill bill = Bill.fromCsvLine(line);
            if (bill != null) {
                // Upsert by ID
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
                importedCount++;
            }
        }

        if (importedCount > 0) {
            persistBills();
            notifyListeners();
        }
        return importedCount;
    }

    public synchronized int copyFixedBillsToMonth(YearMonth targetMonth) {
        if (targetMonth == null) return 0;

        // Find the latest bill per (Category + normalized title) that is a fixed recurring bill
        Map<String, Bill> fixedTemplates = new LinkedHashMap<>();
        List<Bill> sorted = new ArrayList<>(bills);
        sorted.sort(Comparator.comparing(Bill::getDueDate));

        for (Bill b : sorted) {
            boolean isFixed = b.getCategory().isFixedCost()
                    || b.getTitle().toLowerCase(Locale.forLanguageTag("tr")).contains("aidat");
            if (isFixed) {
                String key = b.getCategory().name() + "|" + b.getTitle().toLowerCase(Locale.forLanguageTag("tr"));
                fixedTemplates.put(key, b); // keeps latest
            }
        }

        int copiedCount = 0;
        for (Bill template : fixedTemplates.values()) {
            // Check if already exists in targetMonth
            boolean existsInTarget = bills.stream().anyMatch(existing ->
                    existing.getDueDate() != null
                            && YearMonth.from(existing.getDueDate()).equals(targetMonth)
                            && existing.getCategory() == template.getCategory()
                            && existing.getTitle().equalsIgnoreCase(template.getTitle())
            );
            if (existsInTarget) {
                continue;
            }

            int day = Math.min(template.getDueDate().getDayOfMonth(), targetMonth.lengthOfMonth());
            LocalDate newDue = targetMonth.atDay(day);
            String newId = buildMonthlyBillId(template, targetMonth);

            // Ensure unique ID
            while (getBillById(newId) != null) {
                newId = newId + "-" + (copiedCount + 1);
            }

            String monthName = targetMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("tr")));
            Bill copy = new Bill(
                    newId,
                    template.getCategory(),
                    template.getTitle(),
                    template.getAmount(),
                    newDue,
                    Bill.STATUS_PENDING,
                    monthName + " dönemi (sabit fatura kopyası)"
            );
            bills.add(0, copy);
            copiedCount++;
        }

        if (copiedCount > 0) {
            persistBills();
            notifyListeners();
        }
        return copiedCount;
    }

    private String buildMonthlyBillId(Bill template, YearMonth ym) {
        String prefix;
        switch (template.getCategory()) {
            case KIRA: prefix = "KIRA"; break;
            case INTERNET: prefix = "TNET"; break;
            case TELEFON: prefix = "TCEL"; break;
            case DIGER: prefix = template.getTitle().toLowerCase(Locale.forLanguageTag("tr")).contains("aidat") ? "AIDAT" : "DGR"; break;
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
        int year = now.getYear();
        int month = now.getMonthValue();
        YearMonth ymCurr = YearMonth.of(year, month);
        YearMonth ymPrev1 = ymCurr.minusMonths(1);
        YearMonth ymPrev2 = ymCurr.minusMonths(2);

        String c0 = String.format("%04d%02d", ymCurr.getYear(), ymCurr.getMonthValue());
        String c1 = String.format("%04d%02d", ymPrev1.getYear(), ymPrev1.getMonthValue());
        String c2 = String.format("%04d%02d", ymPrev2.getYear(), ymPrev2.getMonthValue());

        bills.add(new Bill("CK-" + c0, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 1450.00, ymCurr.atDay(15), Bill.STATUS_PENDING, "Yüksek klima ve ısıtıcı kullanımı"));
        bills.add(new Bill("CK-" + c1, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 920.00, ymPrev1.atDay(16), Bill.STATUS_PAID, "Geçmiş dönem elektrik faturası"));
        bills.add(new Bill("CK-" + c2, Category.ELEKTRIK, "CK Boğaziçi Elektrik", 880.00, ymPrev2.atDay(15), Bill.STATUS_PAID, "Önceki dönem elektrik faturası"));

        bills.add(new Bill("ISKI-" + c0, Category.SU, "İSKİ Su Faturası", 420.00, ymCurr.atDay(20), Bill.STATUS_PENDING, "Güncel dönem su kullanımı"));
        bills.add(new Bill("ISKI-" + c1, Category.SU, "İSKİ Su Faturası", 390.00, ymPrev1.atDay(19), Bill.STATUS_PAID, "Geçmiş dönem su kullanımı"));

        bills.add(new Bill("IGDAS-" + c0, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 2350.00, ymCurr.atDay(25), Bill.STATUS_PENDING, "Kış başlangıcı kombi tüketimi"));
        bills.add(new Bill("IGDAS-" + c1, Category.DOGALGAZ, "İGDAŞ Doğalgaz", 750.00, ymPrev1.atDay(24), Bill.STATUS_PAID, "Geçmiş dönem sıcak su ve ocak"));

        bills.add(new Bill("TNET-" + c0, Category.INTERNET, "TurkNet GigaFiber 1000", 599.90, ymCurr.atDay(5), Bill.STATUS_PAID, "Sabit ev interneti"));
        bills.add(new Bill("TCEL-" + c0, Category.TELEFON, "Turkcell Platinum 30GB", 480.00, ymCurr.atDay(8), Bill.STATUS_PAID, "Mobil hat faturası"));
        bills.add(new Bill("KIRA-" + c0, Category.KIRA, "Konut Kirası", 18500.00, ymCurr.atDay(1), Bill.STATUS_PAID, "Banka havalesi ile ödendi"));
        bills.add(new Bill("AIDAT-" + c0, Category.DIGER, "Site Yönetim Aidatı", 1250.00, ymCurr.atDay(3), Bill.STATUS_PAID, "Site aidatı ve güvenlik"));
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

        try {
            List<String> lines = readLogicalCsvLines(budgetFile);
            for (String line : lines) {
                if (line.startsWith("#") || (line.contains("Kategori") && line.contains("Limit"))) {
                    continue;
                }
                BudgetLimit limit = BudgetLimit.fromCsvLine(line);
                if (limit != null) {
                    budgetLimits.put(limit.getCategory(), limit);
                }
            }
        } catch (IOException e) {
            System.err.println("Bütçe limitleri yüklenirken hata oluştu: " + e.getMessage());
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
            case DOGALGAZ: return 2500.00;
            case INTERNET: return 650.00;
            case TELEFON: return 550.00;
            case KIRA: return 20000.00;
            case DIGER: return 2500.00;
            default: return 1000.00;
        }
    }
}
