package com.fatura.ui.dialog;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.SavingsGoal;
import com.fatura.model.WalletAccount;
import com.fatura.storage.AppConfig;
import com.fatura.storage.BackupArchiveManager;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.storage.VaultCrypto;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Settings & Data Management Center Modal:
 * 1. Hesaplar & Cüzdan (hesaplar.csv)
 * 2. Yedekleme & Veri Sıfırlama (backups/ restore & clean workspace)
 * 3. Güvenlik (4-6 haneli macOS PIN Kilidi)
 * 4. Canlı Döviz Kuru (USD / EUR)
 */
public class SettingsDialog extends JDialog {
    private final CsvRepository repository;
    private final CardLayout tabLayout = new CardLayout();
    private final JPanel tabHost = new JPanel(tabLayout);

    private JPanel accountsListPanel;
    private ModernTextField txtAccName;
    private ModernComboBox<String> cmbAccType;
    private ModernTextField txtAccBalance;
    private ModernTextField txtAccLimit;
    private ModernTextField txtStatementDay;
    private ModernTextField txtDueDay;

    private JPanel backupsListPanel;
    private JLabel lblPinStatus;
    private JPasswordField txtPinInput;
    private JLabel lblFxStatus;

    public SettingsDialog(Frame owner, CsvRepository repository) {
        super(owner, "Ayarlar & Veri Yönetimi Merkezi", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard shell = new ModernCard(22);
        shell.setCornerRadius(16);
        shell.setCardBackground(Theme.MODAL_BG);
        shell.setCardBorderColor(Theme.GLASS_BORDER);
        shell.setBorderWidth(1);
        shell.setLayout(new BorderLayout(0, 12));

        // Header
        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(new VectorIcon(VectorIcon.Type.BUDGET, 22, Theme.PRIMARY_BLUE));
        JLabel title = new JLabel("Ayarlar & Veri Merkezi");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(title);
        header.add(titleRow, BorderLayout.NORTH);

        JPanel navTabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        navTabs.setOpaque(false);
        ModernButton tAcc = new ModernButton("Hesaplar & Cüzdan", ModernButton.Style.SECONDARY, VectorIcon.Type.WALLET);
        ModernButton tBkp = new ModernButton("Yedek & Sıfırlama", ModernButton.Style.GHOST, VectorIcon.Type.COPY);
        ModernButton tPin = new ModernButton("PIN Kilidi", ModernButton.Style.GHOST, VectorIcon.Type.HEALTH);
        ModernButton tFx = new ModernButton("Döviz Kuru", ModernButton.Style.GHOST, VectorIcon.Type.ANALYTICS);

        tAcc.addActionListener(e -> switchTab("ACCOUNTS", tAcc, tAcc, tBkp, tPin, tFx));
        tBkp.addActionListener(e -> { refreshBackups(); switchTab("BACKUPS", tBkp, tAcc, tBkp, tPin, tFx); });
        tPin.addActionListener(e -> switchTab("PIN", tPin, tAcc, tBkp, tPin, tFx));
        tFx.addActionListener(e -> switchTab("FX", tFx, tAcc, tBkp, tPin, tFx));

        ModernButton btnDebtLedger = new ModernButton("Borç / Alacak", ModernButton.Style.GHOST, VectorIcon.Type.COPY);
        btnDebtLedger.addActionListener(e -> new DebtLedgerDialog(getOwner(), repository).showModal());

        navTabs.add(tAcc);
        navTabs.add(tBkp);
        navTabs.add(tPin);
        navTabs.add(tFx);
        navTabs.add(btnDebtLedger);
        header.add(navTabs, BorderLayout.SOUTH);
        shell.add(header, BorderLayout.NORTH);

        tabHost.setOpaque(false);
        tabHost.add(buildAccountsTab(), "ACCOUNTS");
        tabHost.add(buildBackupsTab(), "BACKUPS");
        tabHost.add(buildPinTab(), "PIN");
        tabHost.add(buildFxTab(), "FX");
        tabLayout.show(tabHost, "ACCOUNTS");
        shell.add(tabHost, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel escHint = new JLabel("ESC ile kapat");
        escHint.setFont(Theme.FONT_SMALL);
        escHint.setForeground(Theme.TEXT_MUTED);
        ModernButton btnClose = new ModernButton("Kapat", ModernButton.Style.PRIMARY);
        btnClose.addActionListener(e -> dispose());
        footer.add(escHint, BorderLayout.WEST);
        footer.add(btnClose, BorderLayout.EAST);
        shell.add(footer, BorderLayout.SOUTH);

        add(shell);
        setSize(860, 560);
        setMinimumSize(new Dimension(780, 520));
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    private void switchTab(String key, ModernButton activeBtn, ModernButton... all) {
        tabLayout.show(tabHost, key);
        for (ModernButton b : all) {
            b.setForeground(b == activeBtn ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
        }
    }

    private JPanel buildAccountsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);

        GlassCard addCard = new GlassCard(10);
        addCard.setCornerRadius(12);
        addCard.setCardBackground(Theme.SURFACE_SUB);
        addCard.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        txtAccName = new ModernTextField("Hesap Adı");
        cmbAccType = new ModernComboBox<>(WalletAccount.ACCOUNT_TYPES);
        txtAccBalance = new ModernTextField("Bakiye (₺)");
        txtAccLimit = new ModernTextField("Limit (Kart ise)");
        txtAccLimit.setText("0");
        txtStatementDay = new ModernTextField("Kesim Günü (15)");
        txtStatementDay.setText("15");
        txtDueDay = new ModernTextField("Son Ödeme (25)");
        txtDueDay.setText("25");
        ModernButton btnAdd = new ModernButton("Hesap Ekle", ModernButton.Style.SUCCESS, VectorIcon.Type.ADD);
        btnAdd.addActionListener(e -> onAddAccount());

        g.gridx = 0; g.gridy = 0; g.weightx = 0.28; addCard.add(txtAccName, g);
        g.gridx = 1; g.weightx = 0.22; addCard.add(cmbAccType, g);
        g.gridx = 2; g.weightx = 0.25; addCard.add(txtAccBalance, g);
        g.gridx = 3; g.weightx = 0.25; addCard.add(txtAccLimit, g);

        JLabel lblStmt = new JLabel("Kart Kesim / Son Ödeme Günü (1-31):");
        lblStmt.setFont(Theme.FONT_SMALL_BOLD);
        lblStmt.setForeground(Theme.TEXT_SECONDARY);
        g.gridx = 0; g.gridy = 1; g.weightx = 0.28; addCard.add(lblStmt, g);
        g.gridx = 1; g.weightx = 0.22; addCard.add(txtStatementDay, g);
        g.gridx = 2; g.weightx = 0.25; addCard.add(txtDueDay, g);
        g.gridx = 3; g.weightx = 0.25; addCard.add(btnAdd, g);
        panel.add(addCard, BorderLayout.NORTH);

        accountsListPanel = new ViewportWidthPanel();
        accountsListPanel.setLayout(new BoxLayout(accountsListPanel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(
                accountsListPanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(buildDoubleEntryTransferStrip(), BorderLayout.SOUTH);

        refreshAccounts();
        return panel;
    }

    private GlassCard buildDoubleEntryTransferStrip() {
        GlassCard strip = new GlassCard(10);
        strip.setCornerRadius(12);
        strip.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridy = 0;

        ModernComboBox<String> cmbFrom = new ModernComboBox<>();
        ModernComboBox<String> cmbTo = new ModernComboBox<>();
        ModernTextField txtAmt = new ModernTextField("Tutar (₺)");
        ModernButton btnTransfer = new ModernButton("Çift Taraflı Transfer", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);

        Runnable reloadTargets = () -> {
            cmbFrom.removeAllItems();
            cmbTo.removeAllItems();
            for (WalletAccount a : repository.getAccounts()) {
                if (!a.isCreditCard()) {
                    cmbFrom.addItem(a.getId() + " | " + a.getName());
                }
                cmbTo.addItem("ACC:" + a.getId() + " | " + a.getName());
            }
            for (SavingsGoal goal : repository.getGoals()) {
                cmbTo.addItem("GOAL:" + goal.getId() + " | Kumbara: " + goal.getName());
            }
        };
        reloadTargets.run();

        btnTransfer.addActionListener(e -> {
            String fromSel = (String) cmbFrom.getSelectedItem();
            String toSel = (String) cmbTo.getSelectedItem();
            if (fromSel == null || toSel == null) return;
            try {
                double amt = Bill.parseFlexibleAmount(txtAmt.getText());
                if (amt <= 0) throw new IllegalArgumentException();
                String fromId = fromSel.split("\\|")[0].trim();
                boolean ok;
                if (toSel.startsWith("GOAL:")) {
                    String goalId = toSel.substring(5).split("\\|")[0].trim();
                    ok = repository.transferToSavingsGoal(fromId, goalId, amt, "Çift taraflı kumbara aktarımı");
                } else {
                    String toId = toSel.substring(4).split("\\|")[0].trim();
                    ok = repository.transferBetweenAccounts(fromId, toId, amt, "Çift taraflı iç transfer");
                }
                if (ok) {
                    txtAmt.setText("");
                    refreshAccounts();
                    if (getOwner() != null) {
                        ToastManager.show(getOwner(), "Çift Taraflı Transfer Tamamlandı",
                                Theme.displayCurrency(amt) + " harcama KPI'larını bozmadan aktarıldı.",
                                ToastManager.ToastType.SUCCESS);
                    }
                } else {
                    ModernMessageDialog.show((Frame) getOwner(), "Transfer Yapılamadı",
                            "Kaynak ve hedef aynı olamaz veya geçersiz hesap seçildi.", ModernMessageDialog.Type.WARNING);
                }
            } catch (Exception ex) {
                ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Tutar", "Geçerli bir transfer tutarı girin.", ModernMessageDialog.Type.WARNING);
            }
        });

        cmbFrom.setMinimumSize(new Dimension(90, 32));
        cmbTo.setMinimumSize(new Dimension(110, 32));
        txtAmt.setMinimumSize(new Dimension(80, 32));

        g.gridx = 0; g.weightx = 0.25; strip.add(cmbFrom, g);
        g.gridx = 1; g.weightx = 0.31; strip.add(cmbTo, g);
        g.gridx = 2; g.weightx = 0.16; strip.add(txtAmt, g);
        g.gridx = 3; g.weightx = 0.28; strip.add(btnTransfer, g);
        return strip;
    }

    private void onAddAccount() {
        String name = txtAccName.getText().trim();
        if (name.isEmpty()) return;
        try {
            double bal = Bill.parseFlexibleAmount(txtAccBalance.getText());
            double lim = txtAccLimit.getText().trim().isEmpty() ? 0.0 : Bill.parseFlexibleAmount(txtAccLimit.getText());
            int stmtDay = parseDayOrDefault(txtStatementDay.getText(), 15);
            int dueDay = parseDayOrDefault(txtDueDay.getText(), 25);
            repository.saveAccount(new WalletAccount(null, name, (String) cmbAccType.getSelectedItem(), bal, lim, stmtDay, dueDay));
            txtAccName.setText("");
            txtAccBalance.setText("");
            txtAccLimit.setText("0");
            txtStatementDay.setText("15");
            txtDueDay.setText("25");
            refreshAccounts();
            if (getOwner() != null) ToastManager.show(getOwner(), "Hesap Eklendi", name + " kaydedildi.", ToastManager.ToastType.SUCCESS);
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Hatalı Değer", "Bakiye ve limit geçerli sayı olmalıdır.", ModernMessageDialog.Type.WARNING);
        }
    }

    private int parseDayOrDefault(String text, int def) {
        try {
            int d = Integer.parseInt(text.trim());
            return Math.max(1, Math.min(31, d));
        } catch (Exception e) {
            return def;
        }
    }

    private void refreshAccounts() {
        accountsListPanel.removeAll();
        SmartAnalyzer analyzer = new SmartAnalyzer(repository);
        double nextInstallmentLoad = analyzer.getNextMonthInstallmentLoad();
        LocalDate today = LocalDate.now();

        for (WalletAccount acc : repository.getAccounts()) {
            GlassCard row = new GlassCard(10);
            row.setCornerRadius(12);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, acc.isCreditCard() ? 70 : 54));
            row.setLayout(new GridBagLayout());

            JPanel leftStack = new JPanel(new GridLayout(acc.isCreditCard() ? 2 : 1, 1, 0, 2));
            leftStack.setOpaque(false);
            leftStack.setMinimumSize(new Dimension(0, 32));

            JLabel lLeft = new JLabel(acc.getName() + " • " + acc.getType()
                    + (acc.isCreditCard() ? " • Kesime " + acc.getDaysUntilStatementCutoff(today) + "g" : ""));
            lLeft.setFont(Theme.FONT_BODY_BOLD);
            lLeft.setForeground(Theme.TEXT_PRIMARY);
            leftStack.add(lLeft);

            if (acc.isCreditCard()) {
                JLabel lSub = new JLabel(String.format(
                        "Borç: %s / Limit: %s • Taksit Yükü: %s",
                        Theme.displayCurrency(acc.getCardUsedAmount()),
                        Theme.displayCurrency(acc.getLimit()),
                        Theme.displayCurrency(nextInstallmentLoad)
                ));
                lSub.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
                lSub.setForeground(acc.getCardUsedAmount() > 0 ? Theme.ACCENT_WARNING : Theme.TEXT_MUTED);
                leftStack.add(lSub);
            }

            leftStack.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            leftStack.setToolTipText("Hesap hareketlerini görüntülemek için tıklayın");
            leftStack.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    new AccountLedgerDialog(getOwner(), acc, repository).showModal();
                }
            });

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);

            JLabel lBal = new JLabel(Theme.displayCurrency(acc.getBalance()));
            lBal.setFont(Theme.FONT_HEADER);
            lBal.setForeground(acc.getBalance() >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);
            right.add(lBal);

            ModernButton btnLedger = new ModernButton("Hareketler", ModernButton.Style.GHOST, VectorIcon.Type.BILLS);
            btnLedger.setFont(Theme.FONT_SMALL_BOLD);
            btnLedger.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
            btnLedger.addActionListener(e -> new AccountLedgerDialog(getOwner(), acc, repository).showModal());
            right.add(btnLedger);

            if (acc.isCreditCard() && acc.getCardUsedAmount() > 0.01) {
                ModernButton btnPayStmt = new ModernButton("Kart Ekstresi", ModernButton.Style.PRIMARY, VectorIcon.Type.CARD);
                btnPayStmt.setFont(Theme.FONT_SMALL_BOLD);
                btnPayStmt.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
                btnPayStmt.setToolTipText("Kredi Kartı Ekstresini Öde");
                btnPayStmt.addActionListener(e -> onPayCreditCardStatement(acc));
                right.add(btnPayStmt);
            }

            ModernButton btnDel = new ModernButton("Sil", ModernButton.Style.GHOST, VectorIcon.Type.TRASH);
            btnDel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            btnDel.addActionListener(e -> {
                repository.deleteAccount(acc.getId());
                refreshAccounts();
            });
            right.add(btnDel);

            GridBagConstraints rg = new GridBagConstraints();
            rg.gridy = 0;
            rg.gridx = 0;
            rg.weightx = 1.0;
            rg.fill = GridBagConstraints.HORIZONTAL;
            rg.anchor = GridBagConstraints.WEST;
            rg.insets = new Insets(0, 0, 0, 8);
            row.add(leftStack, rg);

            rg.gridx = 1;
            rg.weightx = 0.0;
            rg.fill = GridBagConstraints.NONE;
            rg.anchor = GridBagConstraints.EAST;
            rg.insets = new Insets(0, 0, 0, 0);
            row.add(right, rg);

            accountsListPanel.add(row);
            accountsListPanel.add(Box.createVerticalStrut(6));
        }
        accountsListPanel.revalidate();
        accountsListPanel.repaint();
    }

    private void onPayCreditCardStatement(WalletAccount cardAcc) {
        boolean hasBank = false;
        for (WalletAccount a : repository.getAccounts()) {
            if (!a.isCreditCard()) {
                hasBank = true;
                break;
            }
        }
        if (!hasBank) {
            ModernMessageDialog.show((Frame) getOwner(), "Kaynak Hesap Yok",
                    "Kredi kartı ekstresini ödemek için önce vadesiz banka veya nakit hesabı tanımlayın.",
                    ModernMessageDialog.Type.WARNING);
            return;
        }
        CreditCardPayDialog payDlg = new CreditCardPayDialog(getOwner(), cardAcc, repository);
        payDlg.showModal();
        refreshAccounts();
        double paid = payDlg.getPaidAmountResult();
        if (getOwner() != null && paid > 0) {
            ToastManager.show(getOwner(), "Ekstre Ödendi",
                    cardAcc.getName() + " için " + Theme.displayCurrency(paid) + " ödendi (Hareket defterine işlendi).",
                    ToastManager.ToastType.SUCCESS);
        }
    }

    private JPanel buildBackupsTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);

        JPanel topBackupStack = new JPanel();
        topBackupStack.setOpaque(false);
        topBackupStack.setLayout(new BoxLayout(topBackupStack, BoxLayout.Y_AXIS));

        // Portable .monetra Full Archive Pack
        GlassCard portableCard = new GlassCard(12);
        portableCard.setCornerRadius(12);
        portableCard.setCardBackground(Theme.SURFACE_SUB);
        portableCard.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 130));
        portableCard.setLayout(new BorderLayout(10, 0));

        JPanel pText = new JPanel(new GridLayout(2, 1, 0, 2));
        pText.setOpaque(false);
        JLabel pTitle = new JLabel("Taşınabilir Tam Yedek Paketi (.monetra)");
        pTitle.setFont(Theme.FONT_BODY_BOLD);
        pTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel pSub = new JLabel("Tüm CSV verileri, ayarlar ve dekontlar/ belgelerini tek şifresiz ZIP paketinde dışa veya içe aktarın.");
        pSub.setFont(Theme.FONT_SMALL);
        pSub.setForeground(Theme.TEXT_MUTED);
        pText.add(pTitle);
        pText.add(pSub);
        portableCard.add(pText, BorderLayout.CENTER);

        JPanel pBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pBtns.setOpaque(false);
        ModernButton btnExportPack = new ModernButton("Tam Yedek Paketi Al", ModernButton.Style.PRIMARY, VectorIcon.Type.EXPORT);
        btnExportPack.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnExportPack.addActionListener(e -> onExportMonetraArchive());

        ModernButton btnImportPack = new ModernButton("Paketten Yükle (.monetra)", ModernButton.Style.SECONDARY, VectorIcon.Type.IMPORT);
        btnImportPack.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnImportPack.addActionListener(e -> onImportMonetraArchive());
        pBtns.add(btnExportPack);
        pBtns.add(btnImportPack);
        portableCard.add(pBtns, BorderLayout.EAST);

        topBackupStack.add(portableCard);
        topBackupStack.add(Box.createVerticalStrut(8));

        GlassCard dangerCard = new GlassCard(12);
        dangerCard.setCornerRadius(12);
        dangerCard.setCardBackground(Theme.getSeverityBgTint(com.fatura.analytics.Insight.Severity.DANGER));
        dangerCard.setCardBorderColor(VisualKit.withAlpha(Theme.ACCENT_DANGER, 130));
        dangerCard.setLayout(new BorderLayout(10, 0));

        JLabel lWarn = new JLabel("Tüm örnek faturaları arşivleyip tertemiz sıfır çalışma alanı başlatabilirsiniz.");
        lWarn.setFont(Theme.FONT_BODY);
        lWarn.setForeground(Theme.TEXT_PRIMARY);
        ModernButton btnReset = new ModernButton("Örnek Verileri Temizle / Sıfırla", ModernButton.Style.DANGER, VectorIcon.Type.TRASH);
        btnReset.addActionListener(e -> {
            if (ModernConfirmDialog.show((Frame) getOwner(), "Çalışma Alanını Sıfırla",
                    "Mevcut tüm faturalar, gelirler ve abonelikler temizlenmeden önce backups/ klasörüne yedeklenecek. Devam edilsin mi?",
                    "Evet, Sıfırla", ModernButton.Style.DANGER)) {
                repository.clearWorkspaceForFreshStart();
                refreshBackups();
                if (getOwner() != null) ToastManager.show(getOwner(), "Veriler Temizlendi", "Tüm kayıtlar yedeklenip sıfırlandı.", ToastManager.ToastType.INFO);
            }
        });
        dangerCard.add(lWarn, BorderLayout.CENTER);
        dangerCard.add(btnReset, BorderLayout.EAST);
        topBackupStack.add(dangerCard);

        panel.add(topBackupStack, BorderLayout.NORTH);

        backupsListPanel = new ViewportWidthPanel();
        backupsListPanel.setLayout(new BoxLayout(backupsListPanel, BoxLayout.Y_AXIS));
        JScrollPane scroll = new JScrollPane(
                backupsListPanel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        panel.add(scroll, BorderLayout.CENTER);

        refreshBackups();
        return panel;
    }

    private void refreshBackups() {
        backupsListPanel.removeAll();
        List<File> backups = repository.listBillBackupFiles();
        if (backups.isEmpty()) {
            JLabel empty = new JLabel("backups/ klasöründe henüz yedek bulunmuyor.");
            empty.setFont(Theme.FONT_SMALL);
            empty.setForeground(Theme.TEXT_MUTED);
            backupsListPanel.add(empty);
        } else {
            for (File f : backups) {
                GlassCard row = new GlassCard(10);
                row.setCornerRadius(12);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
                row.setLayout(new BorderLayout(10, 0));

                JLabel lName = new JLabel(f.getName() + " (" + (f.length() / 1024 + 1) + " KB)");
                lName.setFont(Theme.FONT_BODY_BOLD);
                lName.setForeground(Theme.TEXT_PRIMARY);

                ModernButton btnRestore = new ModernButton("Geri Yükle", ModernButton.Style.SECONDARY, VectorIcon.Type.IMPORT);
                btnRestore.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
                btnRestore.addActionListener(e -> {
                    if (repository.restoreBillsFromBackup(f)) {
                        if (getOwner() != null) ToastManager.show(getOwner(), "Yedek Yüklendi", f.getName() + " geri yüklendi.", ToastManager.ToastType.SUCCESS);
                    }
                });
                row.add(lName, BorderLayout.WEST);
                row.add(btnRestore, BorderLayout.EAST);
                backupsListPanel.add(row);
                backupsListPanel.add(Box.createVerticalStrut(6));
            }
        }
        backupsListPanel.revalidate();
        backupsListPanel.repaint();
    }

    private JPanel buildPinTab() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        GlassCard card = new GlassCard(18);
        card.setCornerRadius(14);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        AppConfig cfg = repository.getConfig();
        lblPinStatus = new JLabel(cfg.hasPin() ? "Durum: PIN Kilidi & AES-256 Kasa Aktif" : "Durum: PIN Kilidi Devre Dışı (Düz UTF-8 CSV)");
        lblPinStatus.setFont(Theme.FONT_SUBTITLE);
        lblPinStatus.setForeground(cfg.hasPin() ? Theme.ACCENT_GREEN : Theme.TEXT_SECONDARY);
        lblPinStatus.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblHint = new JLabel("PIN etkinleştirildiğinde tüm CSV verileri PBKDF2 + AES-256-GCM ile yerel olarak şifrelenir (4–6 rakam):");
        lblHint.setFont(Theme.FONT_SMALL);
        lblHint.setForeground(Theme.TEXT_MUTED);
        lblHint.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtPinInput = new JPasswordField();
        txtPinInput.setMaximumSize(new Dimension(240, 38));
        txtPinInput.setPreferredSize(new Dimension(240, 38));
        txtPinInput.setBackground(Theme.INPUT_BG);
        txtPinInput.setForeground(Theme.TEXT_PRIMARY);
        txtPinInput.setCaretColor(Theme.PRIMARY_BLUE);
        txtPinInput.setFont(Theme.FONT_HEADER);
        txtPinInput.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.INPUT_BORDER, 1),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)
        ));
        txtPinInput.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        ModernButton btnSavePin = new ModernButton("PIN Kaydet / Etkinleştir", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
        btnSavePin.addActionListener(e -> {
            String pin = new String(txtPinInput.getPassword()).trim();
            if (!pin.matches("\\d{4,6}")) {
                ModernMessageDialog.show((Frame) getOwner(), "Geçersiz PIN", "PIN kodu 4 ile 6 hane arasında rakamlardan oluşmalıdır.", ModernMessageDialog.Type.WARNING);
                return;
            }
            cfg.setPin(pin);
            VaultCrypto.unlockSession(pin, cfg.getPinSalt());
            repository.persistAllDataFiles();
            txtPinInput.setText("");
            lblPinStatus.setText("Durum: PIN Kilidi & AES-256 Kasa Aktif");
            lblPinStatus.setForeground(Theme.ACCENT_GREEN);
            if (getOwner() != null) ToastManager.show(getOwner(), "AES-256 Kasa Şifrelendi", "Tüm CSV verileri PBKDF2 + AES-256 ile koruma altına alındı.", ToastManager.ToastType.SUCCESS);
        });

        ModernButton btnDisablePin = new ModernButton("Kilidi Kaldır", ModernButton.Style.DANGER);
        btnDisablePin.addActionListener(e -> {
            cfg.setPin(null);
            VaultCrypto.lockSession();
            repository.persistAllDataFiles();
            txtPinInput.setText("");
            lblPinStatus.setText("Durum: PIN Kilidi Devre Dışı (Düz UTF-8 CSV)");
            lblPinStatus.setForeground(Theme.TEXT_SECONDARY);
            if (getOwner() != null) ToastManager.show(getOwner(), "PIN Kaldırıldı", "Kasa şifrelemesi kaldırıldı ve veriler düz CSV olarak kaydedildi.", ToastManager.ToastType.INFO);
        });

        btnRow.add(btnSavePin);
        btnRow.add(btnDisablePin);

        JCheckBox chkTray = new JCheckBox("Küçültüldüğünde sistem tepsisine gizle (48 saat vade hatırlatıcısı aktif)");
        chkTray.setOpaque(false);
        chkTray.setForeground(Theme.TEXT_PRIMARY);
        chkTray.setFont(Theme.FONT_BODY);
        chkTray.setSelected(cfg.isMinimizeToTray());
        chkTray.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkTray.addActionListener(e -> cfg.setMinimizeToTray(chkTray.isSelected()));

        card.add(lblPinStatus);
        card.add(Box.createVerticalStrut(6));
        card.add(lblHint);
        card.add(Box.createVerticalStrut(12));
        card.add(txtPinInput);
        card.add(Box.createVerticalStrut(14));
        card.add(btnRow);
        card.add(Box.createVerticalStrut(16));
        card.add(chkTray);

        p.add(card, BorderLayout.NORTH);
        return p;
    }

    private JPanel buildFxTab() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);

        GlassCard card = new GlassCard(18);
        card.setCornerRadius(14);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        ExchangeRateService fx = repository.getExchangeRateService();
        lblFxStatus = new JLabel(String.format(Theme.TR_LOCALE,
                "USD: %.2f ₺  •  EUR: %.2f ₺  •  Gram Altın: %.2f ₺  (%s)",
                fx.getUsdToTry(), fx.getEurToTry(), fx.getGoldGramTry(), fx.getStatusLabel()));
        lblFxStatus.setFont(Theme.FONT_SUBTITLE);
        lblFxStatus.setForeground(Theme.PRIMARY_BLUE);
        lblFxStatus.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel info = new JLabel("İnternet erişimi olduğunda açık API üzerinden güncel kurlar çekilir; yoksa son önbellek kuru kullanılır.");
        info.setFont(Theme.FONT_SMALL);
        info.setForeground(Theme.TEXT_MUTED);
        info.setAlignmentX(Component.LEFT_ALIGNMENT);

        ModernButton btnRefresh = new ModernButton("Kurları Şimdi Güncelle", ModernButton.Style.PRIMARY, VectorIcon.Type.ANALYTICS);
        btnRefresh.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRefresh.addActionListener(e -> {
            btnRefresh.setText("Bağlanılıyor...");
            fx.refreshAsync(() -> {
                repository.recalculateForeignCurrencyBills();
                btnRefresh.setText("Kurları Şimdi Güncelle");
                lblFxStatus.setText(String.format(Theme.TR_LOCALE,
                        "USD: %.2f ₺  •  EUR: %.2f ₺  •  Gram Altın: %.2f ₺  (%s)",
                        fx.getUsdToTry(), fx.getEurToTry(), fx.getGoldGramTry(), fx.getStatusLabel()));
                if (getOwner() != null) ToastManager.show(getOwner(), "Döviz Kurları Güncellendi", fx.getStatusLabel(), ToastManager.ToastType.SUCCESS);
            }).thenAccept(ok -> {
                if (!ok) {
                    SwingUtilities.invokeLater(() -> {
                        btnRefresh.setText("Kurları Şimdi Güncelle");
                        lblFxStatus.setText(String.format(Theme.TR_LOCALE,
                                "USD: %.2f ₺  •  EUR: %.2f ₺  •  Gram Altın: %.2f ₺  (%s)",
                                fx.getUsdToTry(), fx.getEurToTry(), fx.getGoldGramTry(), fx.getStatusLabel()));
                    });
                }
            });
        });

        card.add(lblFxStatus);
        card.add(Box.createVerticalStrut(6));
        card.add(info);
        card.add(Box.createVerticalStrut(14));
        card.add(btnRefresh);

        p.add(card, BorderLayout.NORTH);
        return p;
    }

    private void onExportMonetraArchive() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Monetra Tam Yedek Paketi Kaydet (.monetra)");
        fc.setSelectedFile(new File("Monetra_Yedek_" + LocalDate.now() + ".monetra"));
        fc.setFileFilter(new FileNameExtensionFilter("Monetra Yedek Paketi (*.monetra)", "monetra"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File out = fc.getSelectedFile();
        if (!out.getName().toLowerCase().endsWith(".monetra")) {
            out = new File(out.getParentFile(), out.getName() + ".monetra");
        }
        try {
            BackupArchiveManager.exportArchive(repository, out);
            if (getOwner() != null) {
                ToastManager.show(getOwner(), "Yedek Paketi Oluşturuldu",
                        out.getName() + " başarıyla paketlendi.",
                        ToastManager.ToastType.SUCCESS);
            }
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Yedekleme Hatası",
                    "Yedek paketi oluşturulamadı:\n" + ex.getMessage(),
                    ModernMessageDialog.Type.ERROR);
        }
    }

    private void onImportMonetraArchive() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Monetra Yedek Paketinden Geri Yükle (.monetra)");
        fc.setFileFilter(new FileNameExtensionFilter("Monetra Yedek Paketi (*.monetra)", "monetra"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File archive = fc.getSelectedFile();
        if (!ModernConfirmDialog.show((Frame) getOwner(), "Paketten Geri Yükle",
                archive.getName() + " paketindeki tüm veriler mevcut kayıtların yerine yüklenecek. Devam edilsin mi?",
                "Evet, Yükle", ModernButton.Style.PRIMARY)) {
            return;
        }
        try {
            int count = BackupArchiveManager.importArchive(repository, archive);
            refreshAccounts();
            refreshBackups();
            if (getOwner() != null) {
                ToastManager.show(getOwner(), "Yedek Paketi Yüklendi",
                        count + " dosya başarıyla geri yüklendi.",
                        ToastManager.ToastType.SUCCESS);
            }
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Geri Yükleme Hatası",
                    "Yedek paketi okunurken hata oluştu:\n" + ex.getMessage(),
                    ModernMessageDialog.Type.ERROR);
        }
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }
}
