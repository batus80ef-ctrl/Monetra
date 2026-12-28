package com.fatura.storage;

import com.fatura.model.*;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Startup & on-demand Data Integrity Auditor.
 * Checks column counts, numeric validity, orphan references, and duplicate IDs across all data files.
 */
public final class DataIntegrityAuditor {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss");

    public static class AuditIssue {
        public final String file;
        public final String severity; // ERROR or WARNING
        public final String recordId;
        public final String message;

        public AuditIssue(String file, String severity, String recordId, String message) {
            this.file = file;
            this.severity = severity;
            this.recordId = recordId != null ? recordId : "";
            this.message = message;
        }
    }

    public static class AuditReport {
        public final boolean healthy;
        public final int errorCount;
        public final int warningCount;
        public final int checkedRecords;
        public final String checkedAt;
        public final String badgeText;
        public final List<AuditIssue> issues;

        public AuditReport(int errorCount, int warningCount, int checkedRecords, List<AuditIssue> issues) {
            this.errorCount = errorCount;
            this.warningCount = warningCount;
            this.checkedRecords = checkedRecords;
            this.checkedAt = LocalDateTime.now().format(TS_FMT);
            this.issues = Collections.unmodifiableList(new ArrayList<>(issues));
            this.healthy = (errorCount == 0 && warningCount == 0);
            if (this.healthy) {
                this.badgeText = "Bütünlük Doğrulandı • 0 Hata";
            } else {
                this.badgeText = String.format("Bütünlük Uyarısı • %d Hata, %d Uyarı", errorCount, warningCount);
            }
        }
    }

    private DataIntegrityAuditor() {}

    public static AuditReport audit(CsvRepository repo) {
        List<AuditIssue> issues = new ArrayList<>();
        int checked = 0;

        if (repo == null) {
            issues.add(new AuditIssue("system", "ERROR", "", "Repository referansı bulunamadı."));
            return new AuditReport(1, 0, 0, issues);
        }

        if (repo.isVaultLocked()) {
            return new AuditReport(0, 0, 0, issues);
        }

        // 1. Account ID index + duplicate check
        Set<String> accountIds = new HashSet<>();
        for (WalletAccount acc : repo.getAccounts()) {
            checked++;
            if (acc.getId() == null || acc.getId().trim().isEmpty()) {
                issues.add(new AuditIssue("hesaplar.csv", "ERROR", "", "Boş hesap ID kaydı tespit edildi."));
            } else if (!accountIds.add(acc.getId())) {
                issues.add(new AuditIssue("hesaplar.csv", "ERROR", acc.getId(), "Mükerrer hesap ID: " + acc.getId()));
            }
            if (Double.isNaN(acc.getBalance()) || Double.isInfinite(acc.getBalance())) {
                issues.add(new AuditIssue("hesaplar.csv", "ERROR", acc.getId(), "Geçersiz bakiye değeri."));
            }
        }

        // 2. Bills: duplicate IDs, numeric bounds, orphan account references
        Set<String> billIds = new HashSet<>();
        for (Bill b : repo.getBills()) {
            checked++;
            if (b.getId() == null || b.getId().trim().isEmpty()) {
                issues.add(new AuditIssue("faturalar.csv", "ERROR", "", "Boş fatura ID kaydı."));
            } else if (!billIds.add(b.getId())) {
                issues.add(new AuditIssue("faturalar.csv", "ERROR", b.getId(), "Mükerrer fatura ID: " + b.getId()));
            }
            if (Double.isNaN(b.getAmount()) || Double.isInfinite(b.getAmount()) || b.getAmount() < 0) {
                issues.add(new AuditIssue("faturalar.csv", "ERROR", b.getId(), "Geçersiz fatura tutarı: " + b.getAmount()));
            }
            if (b.getAccountId() != null && !b.getAccountId().isEmpty() && !accountIds.contains(b.getAccountId())) {
                issues.add(new AuditIssue("faturalar.csv", "WARNING", b.getId(),
                        "Kayıtsız hesap referansı: " + b.getAccountId()));
            }
        }

        // 3. Budget Limits: non-negative check
        for (BudgetLimit lim : repo.getBudgetLimits().values()) {
            checked++;
            if (Double.isNaN(lim.getMonthlyLimit()) || Double.isInfinite(lim.getMonthlyLimit()) || lim.getMonthlyLimit() < 0) {
                issues.add(new AuditIssue("butce_limitleri.csv", "ERROR", lim.getCategory().name(),
                        "Geçersiz bütçe limiti."));
            }
        }

        // 4. Incomes: duplicate IDs & valid amounts
        Set<String> incomeIds = new HashSet<>();
        for (Income inc : repo.getIncomes()) {
            checked++;
            if (!incomeIds.add(inc.getId())) {
                issues.add(new AuditIssue("gelirler.csv", "ERROR", inc.getId(), "Mükerrer gelir ID: " + inc.getId()));
            }
            if (Double.isNaN(inc.getAmount()) || Double.isInfinite(inc.getAmount()) || inc.getAmount() < 0) {
                issues.add(new AuditIssue("gelirler.csv", "ERROR", inc.getId(), "Geçersiz gelir tutarı."));
            }
        }

        // 5. Goals & Automation Rule target references
        Set<String> goalIds = new HashSet<>();
        for (SavingsGoal g : repo.getGoals()) {
            checked++;
            if (!goalIds.add(g.getId())) {
                issues.add(new AuditIssue("hedefler.csv", "ERROR", g.getId(), "Mükerrer hedef ID: " + g.getId()));
            }
            if (Double.isNaN(g.getTargetAmount()) || g.getTargetAmount() <= 0) {
                issues.add(new AuditIssue("hedefler.csv", "ERROR", g.getId(), "Geçersiz hedef tutarı."));
            }
        }

        Set<String> ruleIds = new HashSet<>();
        for (AutomationRule r : repo.getAutomationRules()) {
            checked++;
            if (!ruleIds.add(r.getId())) {
                issues.add(new AuditIssue("otomasyon_kurallari.csv", "ERROR", r.getId(), "Mükerrer kural ID: " + r.getId()));
            }
            if (AutomationRule.ACT_ALLOCATE_GOAL_PCT.equals(r.getActionType())
                    && r.getTargetId() != null && !r.getTargetId().isEmpty()
                    && !goalIds.isEmpty() && !goalIds.contains(r.getTargetId())) {
                issues.add(new AuditIssue("otomasyon_kurallari.csv", "WARNING", r.getId(),
                        "Kural hedefi hedefler.csv içinde bulunamadı: " + r.getTargetId()));
            }
        }

        // 6. Subscriptions & Debts column/ID checks
        Set<String> subIds = new HashSet<>();
        for (Subscription s : repo.getSubscriptions()) {
            checked++;
            if (!subIds.add(s.getId())) {
                issues.add(new AuditIssue("abonelikler.csv", "ERROR", s.getId(), "Mükerrer abonelik ID: " + s.getId()));
            }
        }

        // 7. Validate physical CSV column shapes when readable plaintext
        validateCsvFileColumns(repo, "faturalar.csv", 6, issues);
        validateCsvFileColumns(repo, "butce_limitleri.csv", 2, issues);
        validateCsvFileColumns(repo, "gelirler.csv", 5, issues);
        validateCsvFileColumns(repo, "hesaplar.csv", 4, issues);
        validateCsvFileColumns(repo, "hedefler.csv", 5, issues);

        int errors = 0;
        int warnings = 0;
        for (AuditIssue issue : issues) {
            if ("ERROR".equals(issue.severity)) errors++;
            else warnings++;
        }
        return new AuditReport(errors, warnings, checked, issues);
    }

    private static void validateCsvFileColumns(CsvRepository repo, String fileName, int minCols, List<AuditIssue> issues) {
        File f = new File(repo.getBaseDir(), fileName);
        if (!f.exists()) return;
        try {
            List<String> lines = repo.readLogicalCsvLinesPublic(f);
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i);
                if (line.startsWith("#")) continue;
                String[] cols = CsvCodec.parseLine(line, ';');
                if (cols.length < minCols) {
                    issues.add(new AuditIssue(fileName, "ERROR", "Satır " + (i + 1),
                            "Eksik sütun sayısı (" + cols.length + " < " + minCols + ")"));
                }
            }
        } catch (Exception ex) {
            issues.add(new AuditIssue(fileName, "ERROR", "", "Dosya doğrulama hatası: " + ex.getMessage()));
        }
    }
}
