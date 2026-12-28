package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.SmartBillParser;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.CategoryStyle;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * macOS-styled undecorated Modal Sheet for adding/editing bills:
 * - Multi-line duplicate-guarded Smart Paste (SMS / bank statement / e-invoice)
 * - Quick vendor chips & date shortcuts
 * - Multi-currency (TRY, USD, EUR) live conversion via ExchangeRateService
 * - Linked WalletAccount selector (hesaplar.csv)
 * - Receipt attachment (dekontlar/) supporting PDF, JPG, PNG
 */
public class BillDialog extends JDialog {
    private final CsvRepository repository;

    private final JTextArea txtSmartPaste;
    private final JLabel lblParseStatus;

    private final ModernComboBox<Category> cmbCategory;
    private final ModernTextField txtTitle;
    private final ModernTextField txtAmount;
    private final ModernComboBox<String> cmbCurrency;
    private final ModernTextField txtDueDate;
    private final ModernComboBox<String> cmbStatus;
    private final ModernComboBox<String> cmbPaymentMethod;
    private final ModernComboBox<String> cmbAccount;
    private final ModernComboBox<String> cmbSplitCount;
    private final ModernTextField txtSharedPerson;
    private final JLabel lblMySharePreview;
    private final List<WalletAccount> accountChoices = new ArrayList<>();
    private final JLabel lblConsumption;
    private final ModernTextField txtConsumption;
    private final JLabel lblReceiptFile;
    private String currentReceiptPath = "";
    private final ModernTextField txtDescription;

    private boolean confirmed = false;
    private Bill resultBill;

    public BillDialog(Frame owner, Bill existingBill) {
        this(owner, existingBill, null);
    }

    public BillDialog(Frame owner, Bill existingBill, CsvRepository repository) {
        super(owner, existingBill == null ? "Yeni Fatura Ekle" : "Fatura Bilgilerini Düzenle", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 10));

        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(0, 2));
        headerPanel.setOpaque(false);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(new VectorIcon(existingBill == null ? VectorIcon.Type.BILLS : VectorIcon.Type.EDIT, 22, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel(existingBill == null ? "Yeni Fatura Kaydı" : "Faturayı Güncelle");
        titleLabel.setFont(Theme.FONT_TITLE);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(titleLabel);

        JLabel subtitleLabel = new JLabel("Tek veya çok satırlı SMS/ekstre yapıştırın, hesap ve dekont (PDF/JPG/PNG) ekleyin.");
        subtitleLabel.setFont(Theme.FONT_SMALL);
        subtitleLabel.setForeground(Theme.TEXT_MUTED);

        headerPanel.add(titleRow, BorderLayout.NORTH);
        headerPanel.add(subtitleLabel, BorderLayout.SOUTH);
        card.add(headerPanel, BorderLayout.NORTH);

        // Center Stack
        JPanel centerStack = new JPanel();
        centerStack.setOpaque(false);
        centerStack.setLayout(new BoxLayout(centerStack, BoxLayout.Y_AXIS));

        // 1. Multi-line Smart Paste Bar
        GlassCard pasteBox = new GlassCard(10);
        pasteBox.setCornerRadius(12);
        pasteBox.setCardBackground(Theme.SURFACE_SUB);
        pasteBox.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 95));
        pasteBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        pasteBox.setLayout(new BorderLayout(8, 4));

        JPanel pasteTop = new JPanel(new BorderLayout(8, 0));
        pasteTop.setOpaque(false);
        JLabel lblPasteHeader = new JLabel("Çoklu SMS / Ekstre Ayrıştırıcı (Tekrar Korumalı Smart Paste)");
        lblPasteHeader.setFont(Theme.FONT_SMALL_BOLD);
        lblPasteHeader.setForeground(Theme.PRIMARY_BLUE);

        lblParseStatus = new JLabel("");
        lblParseStatus.setFont(Theme.FONT_SMALL);
        lblParseStatus.setForeground(Theme.ACCENT_GREEN);
        pasteTop.add(lblPasteHeader, BorderLayout.WEST);
        pasteTop.add(lblParseStatus, BorderLayout.EAST);
        pasteBox.add(pasteTop, BorderLayout.NORTH);

        JPanel pasteRow = new JPanel(new BorderLayout(8, 0));
        pasteRow.setOpaque(false);
        txtSmartPaste = new JTextArea(2, 30);
        txtSmartPaste.setFont(Theme.FONT_SMALL);
        txtSmartPaste.setForeground(Theme.TEXT_PRIMARY);
        txtSmartPaste.setCaretColor(Theme.PRIMARY_BLUE);
        txtSmartPaste.setBackground(Theme.INPUT_BG);
        txtSmartPaste.setLineWrap(true);
        txtSmartPaste.setWrapStyleWord(true);
        txtSmartPaste.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.INPUT_BORDER, 1),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)
        ));
        if (txtSmartPaste.getCaret() instanceof DefaultCaret) {
            ((DefaultCaret) txtSmartPaste.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        }

        JScrollPane pasteScroll = new JScrollPane(txtSmartPaste);
        pasteScroll.setBorder(null);
        pasteScroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        pasteScroll.setPreferredSize(new Dimension(0, 48));

        ModernButton btnParse = new ModernButton("Metni Ayrıştır", ModernButton.Style.SECONDARY, VectorIcon.Type.ANALYTICS);
        btnParse.addActionListener(e -> parseSmartText());

        pasteRow.add(pasteScroll, BorderLayout.CENTER);
        pasteRow.add(btnParse, BorderLayout.EAST);
        pasteBox.add(pasteRow, BorderLayout.CENTER);

        centerStack.add(pasteBox);
        centerStack.add(Box.createVerticalStrut(6));

        // 2. Quick Vendor Chips
        JPanel chipsContainer = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        chipsContainer.setOpaque(false);
        chipsContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chipsContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));

        // Form Fields
        cmbCategory = new ModernComboBox<>(Category.values());
        txtTitle = new ModernTextField("Örn: CK Boğaziçi Elektrik");
        txtAmount = new ModernTextField("Örn: 1250,50");
        cmbCurrency = new ModernComboBox<>(ExchangeRateService.SUPPORTED_CURRENCIES);
        cmbCurrency.setPreferredSize(new Dimension(88, 36));
        txtDueDate = new ModernTextField("Örn: " + LocalDate.now().format(Bill.DATE_FORMATTER));
        cmbStatus = new ModernComboBox<>(new String[]{Bill.STATUS_PENDING, Bill.STATUS_PAID});
        cmbPaymentMethod = new ModernComboBox<>(Bill.PAYMENT_METHODS);

        cmbSplitCount = new ModernComboBox<>(new String[]{
                "1 Kişi — Tamamı Bana Ait",
                "2 Kişi (Eşit Bölüştür)",
                "3 Kişi (Eşit Bölüştür)",
                "4 Kişi (Eşit Bölüştür)"
        });
        txtSharedPerson = new ModernTextField("Ortak kişi adı (Örn: Ahmet)");
        txtSharedPerson.setPreferredSize(new Dimension(165, 34));
        lblMySharePreview = new JLabel("Sizin Payınız: -");
        lblMySharePreview.setFont(Theme.FONT_SMALL_BOLD);
        lblMySharePreview.setForeground(Theme.PRIMARY_BLUE);

        cmbAccount = new ModernComboBox<>();
        accountChoices.add(null);
        cmbAccount.addItem("Otomatik / Seçilmedi");
        if (repository != null) {
            for (WalletAccount acc : repository.getAccounts()) {
                accountChoices.add(acc);
                cmbAccount.addItem(acc.getName() + " (" + Theme.formatCurrency(acc.getBalance()) + ")");
            }
        }

        lblConsumption = new JLabel("Tüketim Miktarı (kWh):");
        lblConsumption.setFont(Theme.FONT_BODY_BOLD);
        lblConsumption.setForeground(Theme.TEXT_SECONDARY);
        txtConsumption = new ModernTextField("Örn: 320");
        txtDescription = new ModernTextField("Örn: Kasım ayı klima tüketimi");

        lblReceiptFile = new JLabel("Ekli dosya yok");
        lblReceiptFile.setFont(Theme.FONT_SMALL);
        lblReceiptFile.setForeground(Theme.TEXT_MUTED);

        chipsContainer.add(createVendorChip("CK Boğaziçi Elektrik", Category.ELEKTRIK));
        chipsContainer.add(createVendorChip("İSKİ", Category.SU));
        chipsContainer.add(createVendorChip("İGDAŞ", Category.DOGALGAZ));
        chipsContainer.add(createVendorChip("TurkNet", Category.INTERNET));
        chipsContainer.add(createVendorChip("Turkcell", Category.TELEFON));
        chipsContainer.add(createVendorChip("Konut Kirası", Category.KIRA));

        centerStack.add(chipsContainer);

        // 3. Form Grid
        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setOpaque(false);
        formGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 0, 3, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        addFormRow(formGrid, gbc, 0, "Kategori:", cmbCategory);
        addFormRow(formGrid, gbc, 1, "Fatura Başlığı / Kurum:", txtTitle);

        // Amount + Currency split row
        JPanel amountRow = new JPanel(new BorderLayout(8, 0));
        amountRow.setOpaque(false);
        amountRow.add(txtAmount, BorderLayout.CENTER);
        amountRow.add(cmbCurrency, BorderLayout.EAST);
        addFormRow(formGrid, gbc, 2, "Toplam Tutar & Birim:", amountRow);

        JPanel dateCol = new JPanel(new BorderLayout(0, 4));
        dateCol.setOpaque(false);
        dateCol.add(txtDueDate, BorderLayout.CENTER);

        JPanel dateShortcuts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        dateShortcuts.setOpaque(false);
        dateShortcuts.add(createDateShortcutChip("Bugün", LocalDate::now));
        dateShortcuts.add(createDateShortcutChip("Ayın 15'i", () -> {
            LocalDate now = LocalDate.now();
            return LocalDate.of(now.getYear(), now.getMonth(), 15);
        }));
        dateShortcuts.add(createDateShortcutChip("Ay Sonu", () -> YearMonth.now().atEndOfMonth()));
        dateCol.add(dateShortcuts, BorderLayout.SOUTH);

        addFormRow(formGrid, gbc, 3, "Son Ödeme Tarihi:", dateCol);

        JPanel statusPayRow = new JPanel(new GridLayout(1, 2, 8, 0));
        statusPayRow.setOpaque(false);
        statusPayRow.add(cmbStatus);
        statusPayRow.add(cmbPaymentMethod);
        addFormRow(formGrid, gbc, 4, "Durum & Ödeme Yöntemi:", statusPayRow);

        addFormRow(formGrid, gbc, 5, "Hesap / Kart Seçimi:", cmbAccount);

        // Split bill divider row (Row 6)
        JPanel splitCol = new JPanel(new BorderLayout(8, 2));
        splitCol.setOpaque(false);
        JPanel splitTop = new JPanel(new BorderLayout(6, 0));
        splitTop.setOpaque(false);
        splitTop.add(cmbSplitCount, BorderLayout.CENTER);

        JPanel splitRight = new JPanel(new BorderLayout(6, 0));
        splitRight.setOpaque(false);
        splitRight.add(txtSharedPerson, BorderLayout.CENTER);
        ModernButton btnCopyShare = new ModernButton("Paylaşım Özeti", ModernButton.Style.GHOST, VectorIcon.Type.COPY);
        btnCopyShare.setFont(Theme.FONT_SMALL_BOLD);
        btnCopyShare.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        btnCopyShare.setToolTipText("Ortak fatura paylaşım özetini panoya kopyala");
        btnCopyShare.addActionListener(e -> copyShareSummaryToClipboard());
        splitRight.add(btnCopyShare, BorderLayout.EAST);

        splitTop.add(splitRight, BorderLayout.EAST);
        splitCol.add(splitTop, BorderLayout.CENTER);
        splitCol.add(lblMySharePreview, BorderLayout.SOUTH);
        addFormRow(formGrid, gbc, 6, "Ortak Fatura / Kişi Sayısı:", splitCol);

        // Conditional Consumption Row (Row 7)
        gbc.gridy = 7;
        gbc.gridx = 0;
        gbc.weightx = 0.40;
        formGrid.add(lblConsumption, gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.60;
        formGrid.add(txtConsumption, gbc);

        // Receipt attachment row (Row 8)
        JPanel receiptRow = new JPanel(new BorderLayout(8, 0));
        receiptRow.setOpaque(false);
        JPanel receiptBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        receiptBtns.setOpaque(false);
        ModernButton btnAttach = new ModernButton("Dekont Ekle (PDF/JPG/PNG)", ModernButton.Style.SECONDARY, VectorIcon.Type.IMPORT);
        btnAttach.setFont(Theme.FONT_SMALL_BOLD);
        btnAttach.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        btnAttach.addActionListener(e -> onAttachReceipt(existingBill));
        ModernButton btnViewRec = new ModernButton("Aç", ModernButton.Style.GHOST, VectorIcon.Type.BILLS);
        btnViewRec.setFont(Theme.FONT_SMALL_BOLD);
        btnViewRec.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        btnViewRec.addActionListener(e -> {
            if (repository != null && !currentReceiptPath.isEmpty()) {
                if (!repository.openReceipt(currentReceiptPath)) {
                    showError("Ekli dekont açılamadı: " + currentReceiptPath);
                }
            } else {
                showError("Henüz ekli bir dekont dosyası yok.");
            }
        });
        receiptBtns.add(btnAttach);
        receiptBtns.add(btnViewRec);
        receiptRow.add(receiptBtns, BorderLayout.WEST);
        receiptRow.add(lblReceiptFile, BorderLayout.CENTER);
        addFormRow(formGrid, gbc, 8, "Fatura / Dekont Belgesi:", receiptRow);

        addFormRow(formGrid, gbc, 9, "Açıklama / Not:", txtDescription);

        cmbCategory.addActionListener(e -> updateConsumptionFieldVisibility());
        cmbSplitCount.addActionListener(e -> updateSharePreview());
        cmbCurrency.addActionListener(e -> updateSharePreview());
        txtAmount.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateSharePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updateSharePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updateSharePreview(); }
        });

        centerStack.add(formGrid);
        card.add(centerStack, BorderLayout.CENTER);

        // Bottom Buttons
        JPanel buttonRow = new JPanel(new BorderLayout());
        buttonRow.setOpaque(false);

        JLabel escHint = new JLabel("ESC ile kapat");
        escHint.setFont(Theme.FONT_SMALL);
        escHint.setForeground(Theme.TEXT_MUTED);
        buttonRow.add(escHint, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);

        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        ModernButton btnSave = new ModernButton("Kaydet", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
        btnSave.addActionListener(e -> validateAndSave(existingBill));

        actions.add(btnCancel);
        actions.add(btnSave);
        buttonRow.add(actions, BorderLayout.EAST);
        card.add(buttonRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(680, 706);
        setLocationRelativeTo(owner);

        // Fill existing data if editing
        if (existingBill != null) {
            cmbCategory.setSelectedItem(existingBill.getCategory());
            txtTitle.setText(existingBill.getTitle());
            cmbCurrency.setSelectedItem(existingBill.getCurrency());
            int sc = existingBill.getSplitCount();
            cmbSplitCount.setSelectedIndex(Math.max(0, Math.min(3, sc - 1)));
            double dispAmt = (existingBill.getOriginalAmount() > 0 ? existingBill.getOriginalAmount() : existingBill.getAmount()) * sc;
            txtAmount.setText(String.format(Theme.TR_LOCALE, "%.2f", dispAmt));
            txtDueDate.setText(existingBill.getFormattedDueDate());
            cmbStatus.setSelectedItem(existingBill.getStatus());
            cmbPaymentMethod.setSelectedItem(existingBill.getPaymentMethod());
            if (!existingBill.getAccountId().isEmpty()) {
                for (int i = 1; i < accountChoices.size(); i++) {
                    if (accountChoices.get(i).getId().equals(existingBill.getAccountId())) {
                        cmbAccount.setSelectedIndex(i);
                        break;
                    }
                }
            }
            if (existingBill.getConsumptionAmount() > 0) {
                txtConsumption.setText(String.format(Theme.TR_LOCALE, "%.1f", existingBill.getConsumptionAmount()).replace(",0", ""));
            }
            if (existingBill.hasReceipt()) {
                currentReceiptPath = existingBill.getReceiptPath();
                lblReceiptFile.setText(new File(currentReceiptPath).getName());
                lblReceiptFile.setForeground(Theme.ACCENT_GREEN);
            }
            txtDescription.setText(existingBill.getDescription());
        } else {
            txtDueDate.setText(LocalDate.now().format(Bill.DATE_FORMATTER));
            cmbPaymentMethod.setSelectedItem(Bill.PAYMENT_CARD);
            cmbSplitCount.setSelectedIndex(0);
        }
        updateConsumptionFieldVisibility();
        updateSharePreview();

        ModalSheetHelper.installEscapeClose(this, () -> {
            confirmed = false;
            dispose();
        });
    }

    private void onAttachReceipt(Bill existingBill) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Dekont veya Fatura Dosyası Seçin");
        fc.setFileFilter(new FileNameExtensionFilter("Belgeler (PDF, JPG, PNG)", "pdf", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File src = fc.getSelectedFile();
            if (repository != null) {
                try {
                    String hint = existingBill != null ? existingBill.getId() : "FTR_" + System.currentTimeMillis();
                    currentReceiptPath = repository.copyReceiptFile(src, hint);
                    lblReceiptFile.setText(src.getName() + " (Eklendi)");
                    lblReceiptFile.setForeground(Theme.ACCENT_GREEN);
                } catch (Exception ex) {
                    showError("Dosya kopyalanamadı: " + ex.getMessage());
                }
            } else {
                currentReceiptPath = src.getName();
                lblReceiptFile.setText(src.getName());
            }
        }
    }

    private void updateConsumptionFieldVisibility() {
        Category cat = (Category) cmbCategory.getSelectedItem();
        boolean visible = Bill.supportsConsumption(cat);
        lblConsumption.setVisible(visible);
        txtConsumption.setVisible(visible);
        if (visible) {
            String unit = Bill.getConsumptionUnit(cat);
            lblConsumption.setText("Tüketim Miktarı (" + unit + "):");
        }
        revalidate();
        repaint();
    }

    private void parseSmartText() {
        String raw = txtSmartPaste.getText().trim();
        if (raw.isEmpty()) {
            lblParseStatus.setForeground(Theme.ACCENT_WARNING);
            lblParseStatus.setText("Lütfen metin yapıştırın");
            return;
        }

        List<Bill> existing = (repository != null) ? repository.getBills() : null;
        ExchangeRateService fx = (repository != null) ? repository.getExchangeRateService() : null;
        List<SmartBillParser.ParseResult> items = SmartBillParser.parseMultiple(raw, existing, fx);

        if (items.size() > 1 && repository != null) {
            int added = 0;
            int skippedDup = 0;
            for (SmartBillParser.ParseResult res : items) {
                if (res.duplicateDetected) {
                    skippedDup++;
                    continue;
                }
                double tryAmt = fx != null ? fx.convertToTry(res.amount, res.currency) : res.amount;
                Bill b = new Bill(null, res.category, res.title, tryAmt, res.dueDate,
                        Bill.STATUS_PENDING, res.note,
                        res.paymentMethod != null ? res.paymentMethod : Bill.PAYMENT_CARD,
                        res.consumption != null ? res.consumption : 0.0,
                        res.currency, res.amount, "", "");
                repository.saveBill(b);
                added++;
            }
            String summary = String.format("%d fatura eklendi%s", added,
                    skippedDup > 0 ? ", " + skippedDup + " mükerrer atlandı" : "");
            lblParseStatus.setForeground(added > 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
            lblParseStatus.setText(summary);
            if (getOwner() != null) {
                ToastManager.show(getOwner(), "Çoklu Ekstre Ayrıştırıldı", summary,
                        added > 0 ? ToastManager.ToastType.SUCCESS : ToastManager.ToastType.WARNING);
            }
            if (added > 0) {
                confirmed = false;
                dispose();
            }
            return;
        }

        SmartBillParser.ParseResult res = items.isEmpty() ? SmartBillParser.parse(raw) : items.get(0);
        if (!res.hasAnyMatch()) {
            lblParseStatus.setForeground(Theme.ACCENT_WARNING);
            lblParseStatus.setText("Tutar veya tarih bulunamadı");
            return;
        }
        if (res.duplicateDetected) {
            lblParseStatus.setForeground(Theme.ACCENT_WARNING);
            lblParseStatus.setText("Uyarı: Benzer kayıt zaten mevcut!");
        } else {
            lblParseStatus.setForeground(Theme.ACCENT_GREEN);
            lblParseStatus.setText("Alanlar otomatik dolduruldu");
        }
        if (res.category != null) cmbCategory.setSelectedItem(res.category);
        if (res.title != null && !res.title.isEmpty()) txtTitle.setText(res.title);
        if (res.currency != null) cmbCurrency.setSelectedItem(res.currency);
        if (res.amount != null) txtAmount.setText(String.format(Theme.TR_LOCALE, "%.2f", res.amount));
        if (res.dueDate != null) txtDueDate.setText(res.dueDate.format(Bill.DATE_FORMATTER));
        if (res.paymentMethod != null) cmbPaymentMethod.setSelectedItem(res.paymentMethod);
        if (res.consumption != null) {
            txtConsumption.setText(String.format(Theme.TR_LOCALE, "%.1f", res.consumption).replace(",0", ""));
        }
        if (txtDescription.getText().trim().isEmpty()) {
            txtDescription.setText(res.note);
        }
        if (getOwner() != null) {
            ToastManager.show(getOwner(),
                    res.duplicateDetected ? "Mükerrer Kayıt Uyarısı" : "Metin Ayrıştırıldı",
                    res.duplicateDetected ? "Aynı tarih/tutarlı kayıt zaten mevcut." : "Fatura alanları dolduruldu.",
                    res.duplicateDetected ? ToastManager.ToastType.WARNING : ToastManager.ToastType.INFO);
        }
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    private void addFormRow(JPanel grid, GridBagConstraints gbc, int row, String labelText, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0.40;
        JLabel label = new JLabel(labelText);
        label.setFont(Theme.FONT_BODY_BOLD);
        label.setForeground(Theme.TEXT_SECONDARY);
        grid.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.60;
        grid.add(field, gbc);
    }

    private JPanel createVendorChip(String vendorName, Category category) {
        return createClickableChip(vendorName, CategoryStyle.colorFor(category), () -> {
            cmbCategory.setSelectedItem(category);
            txtTitle.setText(vendorName);
            txtAmount.requestFocus();
        });
    }

    private JPanel createDateShortcutChip(String label, java.util.function.Supplier<LocalDate> dateSupplier) {
        return createClickableChip(label, Theme.PRIMARY_BLUE, () -> {
            LocalDate d = dateSupplier.get();
            txtDueDate.setText(d.format(Bill.DATE_FORMATTER));
        });
    }

    private JPanel createClickableChip(String text, Color accentColor, Runnable onClick) {
        final boolean[] hover = {false};
        JPanel chip = new JPanel(new FlowLayout(FlowLayout.CENTER, 9, 3)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(hover[0] ? Theme.POPUP_HOVER : Theme.POPUP_BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.setColor(hover[0] ? accentColor : Theme.POPUP_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.dispose();
            }
        };
        chip.setOpaque(false);
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        lbl.setForeground(Theme.TEXT_PRIMARY);
        chip.add(lbl);

        chip.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover[0] = true;
                lbl.setForeground(accentColor);
                chip.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover[0] = false;
                lbl.setForeground(Theme.TEXT_PRIMARY);
                chip.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                onClick.run();
            }
        });
        return chip;
    }

    private void validateAndSave(Bill existingBill) {
        String title = txtTitle.getText().trim();
        if (title.isEmpty()) {
            showError("Lütfen fatura başlığı veya kurum adını giriniz.");
            txtTitle.requestFocus();
            return;
        }

        double rawAmount;
        try {
            rawAmount = Bill.parseFlexibleAmount(txtAmount.getText());
            if (rawAmount <= 0) {
                showError("Fatura tutarı sıfırdan büyük olmalıdır.");
                txtAmount.requestFocus();
                return;
            }
        } catch (NumberFormatException e) {
            showError("Lütfen geçerli bir sayısal tutar giriniz (Örn: 1250,50).");
            txtAmount.requestFocus();
            return;
        }

        String dateStr = txtDueDate.getText().trim();
        LocalDate dueDate;
        try {
            dueDate = Bill.parseFlexibleDate(dateStr);
        } catch (Exception e) {
            showError("Lütfen tarihi 'YYYY-AA-GG' veya 'GG.AA.YYYY' biçiminde giriniz.");
            txtDueDate.requestFocus();
            return;
        }

        Category category = (Category) cmbCategory.getSelectedItem();
        String currency = (String) cmbCurrency.getSelectedItem();
        int splitCount = Math.max(1, cmbSplitCount.getSelectedIndex() + 1);
        double myShareOriginal = rawAmount / splitCount;
        double tryAmount = (repository != null && repository.getExchangeRateService() != null)
                ? repository.getExchangeRateService().convertToTry(myShareOriginal, currency)
                : myShareOriginal;

        String status = (String) cmbStatus.getSelectedItem();
        String paymentMethod = (String) cmbPaymentMethod.getSelectedItem();
        String desc = txtDescription.getText().trim();
        if (splitCount > 1 && !desc.contains("kişi")) {
            String splitNote = String.format(Theme.TR_LOCALE, "Toplam: %s%.2f (%d kişi)",
                    ExchangeRateService.getSymbol(currency), rawAmount, splitCount);
            desc = desc.isEmpty() ? splitNote : desc + " • " + splitNote;
        }

        String accountId = "";
        int accIdx = cmbAccount.getSelectedIndex();
        if (accIdx > 0 && accIdx < accountChoices.size() && accountChoices.get(accIdx) != null) {
            accountId = accountChoices.get(accIdx).getId();
        }

        double consumption = 0.0;
        if (Bill.supportsConsumption(category) && !txtConsumption.getText().trim().isEmpty()) {
            try {
                consumption = Bill.parseFlexibleAmount(txtConsumption.getText());
                if (consumption < 0) {
                    showError("Tüketim miktarı negatif olamaz.");
                    txtConsumption.requestFocus();
                    return;
                }
            } catch (NumberFormatException e) {
                showError("Lütfen geçerli bir tüketim miktarı giriniz (Örn: 320).");
                txtConsumption.requestFocus();
                return;
            }
        }

        String id = (existingBill != null) ? existingBill.getId() : null;
        resultBill = new Bill(id, category, title, tryAmount, dueDate, status, desc,
                paymentMethod, consumption, currency, myShareOriginal, accountId, currentReceiptPath, splitCount);
        confirmed = true;
        dispose();
    }

    public void prefillFromExtractedDocument(SmartBillParser.ParseResult parsed, String savedReceiptPath) {
        if (parsed != null) {
            if (parsed.category != null) cmbCategory.setSelectedItem(parsed.category);
            if (parsed.title != null && !parsed.title.isEmpty()) txtTitle.setText(parsed.title);
            if (parsed.currency != null) cmbCurrency.setSelectedItem(parsed.currency);
            if (parsed.amount != null && parsed.amount > 0) {
                txtAmount.setText(String.format(Theme.TR_LOCALE, "%.2f", parsed.amount));
            }
            if (parsed.dueDate != null) txtDueDate.setText(parsed.dueDate.format(Bill.DATE_FORMATTER));
            if (parsed.paymentMethod != null) cmbPaymentMethod.setSelectedItem(parsed.paymentMethod);
            if (parsed.consumption != null && parsed.consumption > 0) {
                txtConsumption.setText(String.format(Theme.TR_LOCALE, "%.1f", parsed.consumption).replace(",0", ""));
            }
            if (parsed.note != null && !parsed.note.isEmpty() && txtDescription.getText().trim().isEmpty()) {
                txtDescription.setText(parsed.note);
            }
        }
        if (savedReceiptPath != null && !savedReceiptPath.isEmpty()) {
            currentReceiptPath = savedReceiptPath;
            lblReceiptFile.setText(new File(savedReceiptPath).getName() + " (Sürüklenip Eklendi)");
            lblReceiptFile.setForeground(Theme.ACCENT_GREEN);
        }
        lblParseStatus.setForeground(Theme.ACCENT_GREEN);
        lblParseStatus.setText("Belge okundu ve alanlar dolduruldu");
        updateConsumptionFieldVisibility();
        updateSharePreview();
    }

    private void updateSharePreview() {
        if (lblMySharePreview == null) return;
        int splitCount = Math.max(1, cmbSplitCount.getSelectedIndex() + 1);
        txtSharedPerson.setVisible(splitCount > 1);
        String currency = (String) cmbCurrency.getSelectedItem();
        try {
            double raw = Bill.parseFlexibleAmount(txtAmount.getText());
            if (raw <= 0) {
                lblMySharePreview.setText(splitCount > 1 ? splitCount + " kişiye bölünecek" : "Bütçeye tam tutar yansır");
                return;
            }
            double myOrig = raw / splitCount;
            double myTry = (repository != null && repository.getExchangeRateService() != null)
                    ? repository.getExchangeRateService().convertToTry(myOrig, currency)
                    : myOrig;
            if (splitCount > 1) {
                lblMySharePreview.setText(String.format("Sizin Payınız (%d kişi): %s",
                        splitCount, Theme.displayCurrency(myTry)));
                lblMySharePreview.setForeground(Theme.ACCENT_GREEN);
            } else {
                lblMySharePreview.setText("Tamamı bütçeye yansır: " + Theme.displayCurrency(myTry));
                lblMySharePreview.setForeground(Theme.PRIMARY_BLUE);
            }
        } catch (NumberFormatException ex) {
            lblMySharePreview.setText(splitCount > 1 ? splitCount + " kişiye eşit bölünür" : "Bütçeye tam tutar yansır");
            lblMySharePreview.setForeground(Theme.TEXT_MUTED);
        }
    }

    private void copyShareSummaryToClipboard() {
        String title = txtTitle.getText().trim().isEmpty() ? "Fatura" : txtTitle.getText().trim();
        Category cat = (Category) cmbCategory.getSelectedItem();
        String currency = (String) cmbCurrency.getSelectedItem();
        int splitCount = Math.max(1, cmbSplitCount.getSelectedIndex() + 1);
        double raw = 0.0;
        try {
            raw = Bill.parseFlexibleAmount(txtAmount.getText());
        } catch (NumberFormatException ignored) {}
        double tryTotal = (repository != null && repository.getExchangeRateService() != null)
                ? repository.getExchangeRateService().convertToTry(raw, currency)
                : raw;
        double myTry = tryTotal / splitCount;

        Bill previewBill = new Bill("TMP", cat, title, myTry, LocalDate.now(),
                (String) cmbStatus.getSelectedItem(), txtDescription.getText().trim(),
                (String) cmbPaymentMethod.getSelectedItem(), 0.0, currency, raw / splitCount, "", "", splitCount);
        try {
            previewBill.setDueDate(Bill.parseFlexibleDate(txtDueDate.getText().trim()));
        } catch (Exception ignored) {}

        String summary = previewBill.buildShareSummaryText();
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary), null);
        if (getOwner() != null) {
            ToastManager.show(getOwner(), "Paylaşım Özeti Kopyalandı", summary, ToastManager.ToastType.SUCCESS);
        }
    }

    private void showError(String message) {
        ModernMessageDialog.show(
                (Frame) getOwner(),
                "Eksik veya Hatalı Bilgi",
                message,
                ModernMessageDialog.Type.WARNING
        );
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public Bill getResultBill() {
        return resultBill;
    }

    public String getSharedPersonName() {
        return txtSharedPerson != null ? txtSharedPerson.getText().trim() : "";
    }

    public static void persistBillAndSplit(CsvRepository repo, BillDialog dlg) {
        if (repo == null || dlg == null || !dlg.isConfirmed() || dlg.getResultBill() == null) return;
        Bill bill = dlg.getResultBill();
        repo.saveBill(bill);
        if (bill.isSharedSplit()) {
            repo.recordSharedBillReceivable(bill, dlg.getSharedPersonName());
        }
    }
}
