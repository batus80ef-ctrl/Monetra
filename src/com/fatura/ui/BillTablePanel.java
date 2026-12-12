package com.fatura.ui;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.CsvCodec;
import com.fatura.model.Subscription;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.StatementExporter;
import com.fatura.ui.components.*;
import com.fatura.ui.dialog.BankImportDialog;
import com.fatura.ui.dialog.BillDialog;
import com.fatura.ui.dialog.DebtLedgerDialog;
import com.fatura.ui.dialog.ModernConfirmDialog;
import com.fatura.ui.dialog.ModernMessageDialog;
import com.fatura.ui.dialog.SubscriptionManagerDialog;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

public class BillTablePanel extends JPanel {
    private final CsvRepository repository;
    private final Frame ownerFrame;

    private ModernTable table;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> rowSorter;

    private ModernTextField txtSearch;
    private ModernComboBox<String> cmbPeriodFilter;
    private final List<YearMonth> periodList = new ArrayList<>();
    private YearMonth selectedPeriod = null;
    private boolean updatingPeriods = false;

    private ModernComboBox<String> cmbCategoryFilter;
    private ModernComboBox<String> cmbStatusFilter;
    private JLabel lblFooterStats;

    // Contextual action buttons (enabled only when a row is selected)
    private ModernButton btnMarkPaid;
    private ModernButton btnEdit;
    private ModernButton btnDelete;

    private CardLayout tableAreaLayout;
    private JPanel tableAreaHost;

    private CardLayout modeSwitchLayout;
    private JPanel modeSwitchHost;
    private PaymentCalendarPanel calendarPanel;
    private ModernButton btnTabTable;
    private ModernButton btnTabCalendar;

    private final String[] COLUMN_NAMES = {
            "ID", "Kategori", "Fatura / Kurum", "Tutar", "Son Ödeme Tarihi", "Durum", "Açıklama"
    };

    public BillTablePanel(CsvRepository repository, Frame ownerFrame) {
        this.repository = repository;
        this.ownerFrame = ownerFrame;

        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        initUI();
        initPeriods(null);
        refresh();
    }

    private void initUI() {
        JPanel topContainer = new JPanel();
        topContainer.setOpaque(false);
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));

        // 1. Header Title + Primary CTA Buttons
        JPanel titleRow = new JPanel(new BorderLayout(12, 0));
        titleRow.setOpaque(false);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);

        JLabel lblTitle = new JLabel("Fatura Yönetimi");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Faturalarınızı arayın, sıralayın, içe/dışa aktarın veya sabit kalemleri yeni aya kopyalayın.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);

        titleBlock.add(lblTitle);
        titleBlock.add(lblSub);
        titleRow.add(titleBlock, BorderLayout.WEST);

        JPanel primaryBtnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        primaryBtnRow.setOpaque(false);

        btnTabTable = new ModernButton("Tablo Görünümü", ModernButton.Style.SECONDARY, VectorIcon.Type.BILLS);
        btnTabTable.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btnTabTable.setForeground(Theme.PRIMARY_BLUE);
        btnTabTable.addActionListener(e -> switchViewMode(false));

        btnTabCalendar = new ModernButton("Ödeme Takvimi", ModernButton.Style.GHOST, VectorIcon.Type.CALENDAR);
        btnTabCalendar.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btnTabCalendar.addActionListener(e -> switchViewMode(true));

        ModernButton btnCopyFixed = new ModernButton("Abonelik / Sabit", ModernButton.Style.SECONDARY, VectorIcon.Type.COPY);
        btnCopyFixed.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btnCopyFixed.addActionListener(e -> triggerCopyFixedBills());

        ModernButton btnAdd = new ModernButton("Yeni Fatura", ModernButton.Style.PRIMARY, VectorIcon.Type.ADD);
        btnAdd.addActionListener(e -> openNewBillDialog());

        primaryBtnRow.add(btnTabTable);
        primaryBtnRow.add(btnTabCalendar);
        primaryBtnRow.add(btnCopyFixed);
        primaryBtnRow.add(btnAdd);
        titleRow.add(primaryBtnRow, BorderLayout.EAST);

        topContainer.add(titleRow);
        topContainer.add(Box.createVerticalStrut(12));

        // 2. Contextual Action Toolbar + Import/Export
        JPanel actionBar = new JPanel(new BorderLayout());
        actionBar.setOpaque(false);

        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        rowActions.setOpaque(false);

        btnMarkPaid = new ModernButton("Ödendi İşaretle", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnMarkPaid.addActionListener(e -> onMarkAsPaid());
        btnMarkPaid.setEnabled(false);

        btnEdit = new ModernButton("Düzenle", ModernButton.Style.SECONDARY, VectorIcon.Type.EDIT);
        btnEdit.addActionListener(e -> onEditBill());
        btnEdit.setEnabled(false);

        btnDelete = new ModernButton("Sil", ModernButton.Style.DANGER, VectorIcon.Type.TRASH);
        btnDelete.addActionListener(e -> onDeleteBill());
        btnDelete.setEnabled(false);

        rowActions.add(btnMarkPaid);
        rowActions.add(btnEdit);
        rowActions.add(btnDelete);

        ModernButton btnDebtLedger = new ModernButton("Borç / Alacak", ModernButton.Style.SECONDARY, VectorIcon.Type.WALLET);
        btnDebtLedger.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));
        btnDebtLedger.addActionListener(e -> triggerOpenDebtLedger());
        rowActions.add(btnDebtLedger);

        actionBar.add(rowActions, BorderLayout.WEST);

        JPanel fileActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        fileActions.setOpaque(false);

        ModernButton btnImport = new ModernButton("CSV İçe Aktar", ModernButton.Style.GHOST, VectorIcon.Type.IMPORT);
        btnImport.addActionListener(e -> triggerImportCsv());

        ModernButton btnExport = new ModernButton("Rapor / CSV Al", ModernButton.Style.SECONDARY, VectorIcon.Type.EXPORT);
        btnExport.addActionListener(e -> triggerExportReport());

        ModernButton btnHtmlStatement = new ModernButton("Aylık Ekstre (PDF / HTML)", ModernButton.Style.SECONDARY, VectorIcon.Type.BILLS);
        btnHtmlStatement.addActionListener(e -> triggerExportHtmlStatement());

        fileActions.add(btnImport);
        fileActions.add(btnExport);
        fileActions.add(btnHtmlStatement);
        actionBar.add(fileActions, BorderLayout.EAST);

        topContainer.add(actionBar);
        topContainer.add(Box.createVerticalStrut(10));

        // 3. Filters Card (Search, Dönem, Kategori, Durum)
        ModernCard filterCard = new ModernCard(10);
        filterCard.setCornerRadius(14);
        filterCard.setLayout(new BorderLayout(8, 0));

        JPanel filterLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterLeft.setOpaque(false);

        txtSearch = new ModernTextField("Fatura, ID veya açıklama ara...");
        txtSearch.setPreferredSize(new Dimension(200, 36));
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilters(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilters(); }
        });
        filterLeft.add(txtSearch);

        cmbPeriodFilter = new ModernComboBox<>();
        cmbPeriodFilter.setPreferredSize(new Dimension(170, 36));
        cmbPeriodFilter.setMinimumSize(new Dimension(165, 36));
        cmbPeriodFilter.addActionListener(e -> onPeriodFilterChanged());
        filterLeft.add(cmbPeriodFilter);

        List<String> catOptions = new ArrayList<>();
        catOptions.add("Tüm Kategoriler");
        for (Category c : Category.values()) {
            catOptions.add(c.getDisplayName());
        }
        cmbCategoryFilter = new ModernComboBox<>(catOptions.toArray(new String[0]));
        cmbCategoryFilter.setPreferredSize(new Dimension(170, 36));
        cmbCategoryFilter.setMinimumSize(new Dimension(165, 36));
        cmbCategoryFilter.addActionListener(e -> applyFilters());
        filterLeft.add(cmbCategoryFilter);

        cmbStatusFilter = new ModernComboBox<>(new String[]{
                "Tüm Durumlar",
                Bill.STATUS_PENDING,
                Bill.STATUS_PAID,
                Bill.STATUS_OVERDUE
        });
        cmbStatusFilter.setPreferredSize(new Dimension(165, 36));
        cmbStatusFilter.setMinimumSize(new Dimension(165, 36));
        cmbStatusFilter.addActionListener(e -> applyFilters());
        filterLeft.add(cmbStatusFilter);

        filterCard.add(filterLeft, BorderLayout.CENTER);

        ModernButton btnClearFilters = new ModernButton("Temizle", ModernButton.Style.GHOST);
        btnClearFilters.addActionListener(e -> {
            txtSearch.setText("");
            cmbPeriodFilter.setSelectedIndex(0);
            cmbCategoryFilter.setSelectedIndex(0);
            cmbStatusFilter.setSelectedIndex(0);
        });
        filterCard.add(btnClearFilters, BorderLayout.EAST);

        topContainer.add(filterCard);
        add(topContainer, BorderLayout.NORTH);

        // CENTER: Table inside ModernCard
        ModernCard tableCard = new ModernCard(6);
        tableCard.setCornerRadius(16);
        tableCard.setLayout(new BorderLayout());

        tableModel = new DefaultTableModel(COLUMN_NAMES, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == 3) return Double.class;
                if (columnIndex == 1) return Category.class;
                return String.class;
            }
        };

        table = new ModernTable();
        table.setModel(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Contextual button enable/disable listener
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateContextualButtons();
            }
        });

        rowSorter = new TableRowSorter<>(tableModel);
        rowSorter.setComparator(1, Comparator.comparing(c -> ((Category) c).getDisplayName(), String::compareToIgnoreCase));
        rowSorter.setComparator(3, Comparator.comparingDouble(d -> ((Number) d).doubleValue()));
        table.setRowSorter(rowSorter);

        table.getColumnModel().getColumn(1).setCellRenderer(new ModernTable.CategoryCellRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(new ModernTable.TitlePaymentCellRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(new ModernTable.AmountCellRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(new ModernTable.StatusBadgeRenderer());

        table.getColumnModel().getColumn(0).setPreferredWidth(115);
        table.getColumnModel().getColumn(0).setMinWidth(112);
        table.getColumnModel().getColumn(1).setPreferredWidth(118);
        table.getColumnModel().getColumn(1).setMinWidth(110);
        table.getColumnModel().getColumn(2).setPreferredWidth(270);
        table.getColumnModel().getColumn(2).setMinWidth(245);
        table.getColumnModel().getColumn(3).setPreferredWidth(105);
        table.getColumnModel().getColumn(3).setMinWidth(98);
        table.getColumnModel().getColumn(4).setPreferredWidth(164);
        table.getColumnModel().getColumn(4).setMinWidth(158);
        table.getColumnModel().getColumn(5).setPreferredWidth(108);
        table.getColumnModel().getColumn(5).setMinWidth(100);
        table.getColumnModel().getColumn(6).setPreferredWidth(175);

        // Styled macOS Right-Click Context Menu
        JPopupMenu popupMenu = createStyledPopupMenu();

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.isPopupTrigger()) showPopup(e);
            }
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.isPopupTrigger()) showPopup(e);
            }
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    onEditBill();
                }
            }
            private void showPopup(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0 && row < table.getRowCount()) {
                    table.setRowSelectionInterval(row, row);
                    popupMenu.show(e.getComponent(), e.getX(), e.getY());
                }
            }
        });

        InputMap im = table.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap am = table.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteBillRow");
        am.put("deleteBillRow", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                onDeleteBill();
            }
        });

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(true);
        scrollPane.getViewport().setBackground(new Color(0x10, 0x18, 0x2A));
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.setViewportBorder(null);
        scrollPane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scrollPane.getHorizontalScrollBar().setUI(new ModernScrollBarUI());

        tableAreaLayout = new CardLayout();
        tableAreaHost = new JPanel(tableAreaLayout);
        tableAreaHost.setOpaque(false);
        tableAreaHost.add(scrollPane, "TABLE");
        tableAreaHost.add(createEmptyStatePanel(), "EMPTY");
        tableAreaLayout.show(tableAreaHost, "TABLE");

        tableCard.add(tableAreaHost, BorderLayout.CENTER);

        calendarPanel = new PaymentCalendarPanel(repository, b -> {
            if (b != null) {
                BillDialog dialog = new BillDialog(ownerFrame, b);
                dialog.showModal();
                if (dialog.isConfirmed() && dialog.getResultBill() != null) {
                    repository.saveBill(dialog.getResultBill());
                    ToastManager.show(this, "Fatura Güncellendi",
                            "'" + dialog.getResultBill().getTitle() + "' kaydedildi.",
                            ToastManager.ToastType.SUCCESS);
                }
            }
        });

        modeSwitchLayout = new CardLayout();
        modeSwitchHost = new JPanel(modeSwitchLayout);
        modeSwitchHost.setOpaque(false);
        modeSwitchHost.add(tableCard, "TABLE_MODE");
        modeSwitchHost.add(calendarPanel, "CALENDAR_MODE");
        modeSwitchLayout.show(modeSwitchHost, "TABLE_MODE");

        add(modeSwitchHost, BorderLayout.CENTER);

        // SOUTH: Footer Stats
        JPanel footerPanel = new JPanel(new BorderLayout());
        footerPanel.setOpaque(false);
        footerPanel.setBorder(BorderFactory.createEmptyBorder(2, 4, 0, 4));

        lblFooterStats = new JLabel("Gösterilen: 0 fatura");
        lblFooterStats.setFont(Theme.FONT_BODY_BOLD);
        lblFooterStats.setForeground(Theme.TEXT_SECONDARY);

        JLabel lblShortcutHint = new JLabel("Çift tık: Düzenle • Del: Sil • Ctrl+Z: Geri Al • Ctrl+K: Hızlı Ara");
        lblShortcutHint.setFont(Theme.FONT_SMALL);
        lblShortcutHint.setForeground(Theme.TEXT_MUTED);

        footerPanel.add(lblFooterStats, BorderLayout.WEST);
        footerPanel.add(lblShortcutHint, BorderLayout.EAST);
        add(footerPanel, BorderLayout.SOUTH);
    }

    private JPopupMenu createStyledPopupMenu() {
        JPopupMenu popupMenu = new JPopupMenu() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(Theme.POPUP_BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(Theme.POPUP_BORDER);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
            }
        };
        popupMenu.setOpaque(false);
        popupMenu.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));

        JMenuItem miPay = createStyledMenuItem("Ödendi / Bekliyor Değiştir", Theme.TEXT_PRIMARY, Theme.FONT_BODY_BOLD);
        miPay.addActionListener(e -> onMarkAsPaid());

        JMenuItem miEdit = createStyledMenuItem("Düzenle", Theme.TEXT_PRIMARY, Theme.FONT_BODY);
        miEdit.addActionListener(e -> onEditBill());

        JMenuItem miReceipt = createStyledMenuItem("Dekont Ekle / Dekontu Aç", Theme.ACCENT_GREEN, Theme.FONT_BODY_BOLD);
        miReceipt.addActionListener(e -> onAttachOrOpenReceipt());

        JMenuItem miCopyShare = createStyledMenuItem("Paylaşım Özetini Kopyala", Theme.PRIMARY_BLUE, Theme.FONT_BODY);
        miCopyShare.addActionListener(e -> onCopyShareSummary());

        JMenuItem miClone = createStyledMenuItem("Benzer Fatura Oluştur", Theme.TEXT_PRIMARY, Theme.FONT_BODY);
        miClone.addActionListener(e -> onCloneBillNextMonth());

        JMenuItem miToSub = createStyledMenuItem("Aboneliğe Dönüştür", Theme.TEXT_SECONDARY, Theme.FONT_BODY);
        miToSub.addActionListener(e -> onConvertToSubscription());

        JMenuItem miDelete = createStyledMenuItem("Sil", Theme.ACCENT_DANGER, Theme.FONT_BODY_BOLD);
        miDelete.addActionListener(e -> onDeleteBill());

        popupMenu.add(miPay);
        popupMenu.add(miEdit);
        popupMenu.add(miReceipt);
        popupMenu.addSeparator();
        popupMenu.add(miCopyShare);
        popupMenu.add(miClone);
        popupMenu.add(miToSub);
        popupMenu.addSeparator();
        popupMenu.add(miDelete);
        return popupMenu;
    }

    private JMenuItem createStyledMenuItem(String text, Color fg, Font font) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(font);
        item.setForeground(fg);
        item.setBackground(Theme.POPUP_BG);
        item.setOpaque(false);
        item.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 14));
        return item;
    }

    private void updateContextualButtons() {
        boolean hasSelection = table.getSelectedRow() >= 0;
        btnMarkPaid.setEnabled(hasSelection);
        btnEdit.setEnabled(hasSelection);
        btnDelete.setEnabled(hasSelection);
    }

    private List<YearMonth> extractAvailableMonths() {
        Set<YearMonth> set = new HashSet<>();
        for (Bill b : repository.getBills()) {
            if (b.getDueDate() != null) {
                set.add(YearMonth.from(b.getDueDate()));
            }
        }
        List<YearMonth> list = new ArrayList<>(set);
        list.sort(Comparator.reverseOrder());
        return list;
    }

    private void initPeriods(YearMonth preferredSelection) {
        updatingPeriods = true;
        try {
            periodList.clear();
            cmbPeriodFilter.removeAllItems();

            periodList.add(null);
            cmbPeriodFilter.addItem("Tüm Aylar");

            for (YearMonth ym : extractAvailableMonths()) {
                periodList.add(ym);
                String label = ym.format(SmartAnalyzer.MONTH_FULL_FORMATTER);
                cmbPeriodFilter.addItem(label.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + label.substring(1));
            }

            if (preferredSelection != null && periodList.contains(preferredSelection)) {
                cmbPeriodFilter.setSelectedIndex(periodList.indexOf(preferredSelection));
                selectedPeriod = preferredSelection;
            } else if (periodList.size() > 1) {
                cmbPeriodFilter.setSelectedIndex(1);
                selectedPeriod = periodList.get(1);
            } else {
                cmbPeriodFilter.setSelectedIndex(0);
                selectedPeriod = null;
            }
        } finally {
            updatingPeriods = false;
        }
    }

    private void onPeriodFilterChanged() {
        if (updatingPeriods) return;
        int idx = cmbPeriodFilter.getSelectedIndex();
        if (idx >= 0 && idx < periodList.size()) {
            selectedPeriod = periodList.get(idx);
            applyFilters();
        }
    }

    public void refresh() {
        if (tableModel == null || repository == null) return;

        List<YearMonth> available = extractAvailableMonths();
        if (available.size() != periodList.size() - 1) {
            initPeriods(selectedPeriod);
        }

        int selectedRow = table.getSelectedRow();
        String selectedId = null;
        if (selectedRow >= 0) {
            int modelRow = table.convertRowIndexToModel(selectedRow);
            selectedId = (String) tableModel.getValueAt(modelRow, 0);
        }

        tableModel.setRowCount(0);
        List<Bill> bills = repository.getBills();

        for (Bill b : bills) {
            String fTag = b.isForeignCurrency()
                    ? String.format(Theme.TR_LOCALE, "%s%.2f",
                    com.fatura.storage.ExchangeRateService.getSymbol(b.getCurrency()), b.getOriginalAmount())
                    : "";
            tableModel.addRow(new Object[]{
                    b.getId(),
                    b.getCategory(),
                    new ModernTable.BillTitleItem(b.getTitle(), b.isAutomaticPayment(), b.getPaymentMethod(), b.hasReceipt(), fTag),
                    b.getAmount(),
                    b.getFormattedDueDate(),
                    b.getEffectiveStatus(),
                    b.getDescription()
            });
        }

        if (selectedId != null) {
            for (int i = 0; i < table.getRowCount(); i++) {
                int modelIdx = table.convertRowIndexToModel(i);
                if (selectedId.equals(tableModel.getValueAt(modelIdx, 0))) {
                    table.setRowSelectionInterval(i, i);
                    break;
                }
            }
        }

        applyFilters();
        updateContextualButtons();
        if (calendarPanel != null) {
            if (selectedPeriod != null) {
                calendarPanel.setMonth(selectedPeriod);
            } else {
                calendarPanel.refresh();
            }
        }
    }

    public void switchViewMode(boolean showCalendar) {
        if (modeSwitchLayout == null || modeSwitchHost == null) return;
        modeSwitchLayout.show(modeSwitchHost, showCalendar ? "CALENDAR_MODE" : "TABLE_MODE");
        if (showCalendar && calendarPanel != null) {
            if (selectedPeriod != null) {
                calendarPanel.setMonth(selectedPeriod);
            } else {
                calendarPanel.refresh();
            }
        }
        if (btnTabTable != null && btnTabCalendar != null) {
            btnTabTable.setForeground(showCalendar ? Theme.TEXT_SECONDARY : Theme.PRIMARY_BLUE);
            btnTabCalendar.setForeground(showCalendar ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
        }
    }

    public void triggerExportHtmlStatement() {
        try {
            SmartAnalyzer tempAnalyzer = new SmartAnalyzer(repository);
            YearMonth ym = (selectedPeriod != null) ? selectedPeriod : tempAnalyzer.getCurrentYearMonth();
            File htmlFile = StatementExporter.exportMonthlyHtmlStatement(repository, tempAnalyzer, ym);
            StatementExporter.openInBrowser(htmlFile);
            ToastManager.show(this, "Aylık Ekstre Hazır",
                    htmlFile.getName() + " tarayıcıda açıldı (PDF için Yazdır).",
                    ToastManager.ToastType.SUCCESS);
        } catch (Exception ex) {
            ModernMessageDialog.show(ownerFrame, "Ekstre Hatası",
                    "HTML ekstre oluşturulurken hata oluştu:\n" + ex.getMessage(),
                    ModernMessageDialog.Type.ERROR);
        }
    }

    private void applyFilters() {
        if (rowSorter == null) return;

        String query = txtSearch.getText().trim().toLowerCase(Theme.TR_LOCALE);
        String selectedCategory = (String) cmbCategoryFilter.getSelectedItem();
        String selectedStatus = (String) cmbStatusFilter.getSelectedItem();
        String targetPrefix = (selectedPeriod != null) ? selectedPeriod.toString() : null;

        RowFilter<DefaultTableModel, Object> filter = new RowFilter<DefaultTableModel, Object>() {
            @Override
            public boolean include(Entry<? extends DefaultTableModel, ?> entry) {
                if (targetPrefix != null) {
                    String dateStr = String.valueOf(entry.getValue(4));
                    if (!dateStr.startsWith(targetPrefix)) {
                        return false;
                    }
                }

                if (selectedCategory != null && !selectedCategory.equals("Tüm Kategoriler")) {
                    Object catObj = entry.getValue(1);
                    String catStr = (catObj instanceof Category) ? ((Category) catObj).getDisplayName() : String.valueOf(catObj);
                    if (!catStr.equalsIgnoreCase(selectedCategory)) {
                        return false;
                    }
                }

                if (selectedStatus != null && !selectedStatus.equals("Tüm Durumlar")) {
                    String status = String.valueOf(entry.getValue(5));
                    if (!status.equalsIgnoreCase(selectedStatus)) {
                        return false;
                    }
                }

                if (!query.isEmpty()) {
                    if (query.startsWith(">")) {
                        try {
                            double minAmt = Bill.parseFlexibleAmount(query.substring(1).trim());
                            Object amtObj = entry.getValue(3);
                            double val = (amtObj instanceof Number) ? ((Number) amtObj).doubleValue() : 0.0;
                            if (val <= minAmt) return false;
                            return true;
                        } catch (NumberFormatException ignored) {}
                    }
                    String id = String.valueOf(entry.getValue(0)).toLowerCase(Theme.TR_LOCALE);
                    String title = String.valueOf(entry.getValue(2)).toLowerCase(Theme.TR_LOCALE);
                    String desc = String.valueOf(entry.getValue(6)).toLowerCase(Theme.TR_LOCALE);
                    String date = String.valueOf(entry.getValue(4)).toLowerCase(Theme.TR_LOCALE);
                    String status = String.valueOf(entry.getValue(5)).toLowerCase(Theme.TR_LOCALE);
                    Bill billObj = repository.getBillById(String.valueOf(entry.getValue(0)));
                    String payMethod = (billObj != null && billObj.getPaymentMethod() != null)
                            ? billObj.getPaymentMethod().toLowerCase(Theme.TR_LOCALE) : "";

                    if (!title.contains(query) && !desc.contains(query) && !date.contains(query)
                            && !id.contains(query) && !status.contains(query) && !payMethod.contains(query)) {
                        return false;
                    }
                }

                return true;
            }
        };

        rowSorter.setRowFilter(filter);
        updateFooterStats();
        updateContextualButtons();
    }

    public void applySpotlightFilter(String mode) {
        if (mode == null) return;
        switchViewMode(false);
        cmbPeriodFilter.setSelectedIndex(0);
        cmbCategoryFilter.setSelectedIndex(0);
        String normalized = mode.trim().toLowerCase(Theme.TR_LOCALE);
        if ("geciken".equals(normalized) || "gecikmiş".equals(normalized)) {
            txtSearch.setText("");
            cmbStatusFilter.setSelectedItem(Bill.STATUS_OVERDUE);
        } else if ("bekleyen".equals(normalized)) {
            txtSearch.setText("");
            cmbStatusFilter.setSelectedItem(Bill.STATUS_PENDING);
        } else if ("kart".equals(normalized) || "kredi kartı".equals(normalized)) {
            cmbStatusFilter.setSelectedIndex(0);
            txtSearch.setText("kredi kartı");
        } else {
            cmbStatusFilter.setSelectedIndex(0);
            txtSearch.setText(mode.trim());
        }
        applyFilters();
    }

    private void updateFooterStats() {
        int visibleRows = table.getRowCount();
        double sum = 0.0;
        int overdueCount = 0;

        for (int i = 0; i < visibleRows; i++) {
            int modelIdx = table.convertRowIndexToModel(i);
            Object amtObj = tableModel.getValueAt(modelIdx, 3);
            if (amtObj instanceof Number) {
                sum += ((Number) amtObj).doubleValue();
            }
            Object stObj = tableModel.getValueAt(modelIdx, 5);
            if (Bill.STATUS_OVERDUE.equals(stObj)) {
                overdueCount++;
            }
        }

        if (tableAreaLayout != null && tableAreaHost != null) {
            tableAreaLayout.show(tableAreaHost, visibleRows == 0 ? "EMPTY" : "TABLE");
        }

        String overdueNote = (overdueCount > 0) ? String.format(" | %d Fatura Gecikmiş", overdueCount) : "";
        lblFooterStats.setText(String.format("Gösterilen: %d fatura | Filtrelenen Toplam: %s%s",
                visibleRows, Theme.displayCurrency(sum), overdueNote));
        if (lblFooterStats.getParent() != null) {
            lblFooterStats.getParent().revalidate();
            lblFooterStats.getParent().repaint();
        }
    }

    private JPanel createEmptyStatePanel() {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setOpaque(false);

        GlassCard card = new GlassCard(26);
        card.setCornerRadius(16);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setPreferredSize(new Dimension(420, 220));

        JComponent iconBadge = VectorIcons.createAccentBadge(VectorIcon.Type.EMPTY_DOC, Theme.PRIMARY_BLUE, 48);
        iconBadge.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(iconBadge);
        card.add(Box.createVerticalStrut(14));

        JLabel title = new JLabel("Eşleşen Fatura Bulunamadı");
        title.setFont(Theme.FONT_SUBTITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(6));

        JLabel sub = new JLabel("Arama terimini veya filtreleri temizleyerek tüm faturaları görüntüleyebilirsiniz.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_SECONDARY);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);
        card.add(sub);
        card.add(Box.createVerticalStrut(16));

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.CENTER_ALIGNMENT);

        ModernButton btnResetFilters = new ModernButton("Filtreleri Temizle", ModernButton.Style.SECONDARY);
        btnResetFilters.addActionListener(e -> {
            txtSearch.setText("");
            cmbPeriodFilter.setSelectedIndex(0);
            cmbCategoryFilter.setSelectedIndex(0);
            cmbStatusFilter.setSelectedIndex(0);
        });
        ModernButton btnNewEmpty = new ModernButton("Yeni Fatura", ModernButton.Style.PRIMARY, VectorIcon.Type.ADD);
        btnNewEmpty.addActionListener(e -> openNewBillDialog());

        btnRow.add(btnResetFilters);
        btnRow.add(btnNewEmpty);
        card.add(btnRow);

        wrapper.add(card);
        return wrapper;
    }

    public void openNewBillDialog() {
        BillDialog dialog = new BillDialog(ownerFrame, null, repository);
        dialog.showModal();
        if (dialog.isConfirmed() && dialog.getResultBill() != null) {
            BillDialog.persistBillAndSplit(repository, dialog);
            String extra = dialog.getResultBill().isSharedSplit() ? " (Alacak borc_alacak.csv defterine eklendi)" : "";
            ToastManager.show(this, "Fatura Eklendi",
                    "'" + dialog.getResultBill().getTitle() + "' kaydedildi" + extra + ".",
                    ToastManager.ToastType.SUCCESS);
        }
    }

    public void triggerOpenDebtLedger() {
        new DebtLedgerDialog(ownerFrame, repository).showModal();
    }

    public void selectAndOpenBill(String billId) {
        if (billId == null) return;
        // Clear filters so the bill is visible
        txtSearch.setText("");
        cmbPeriodFilter.setSelectedIndex(0);
        cmbCategoryFilter.setSelectedIndex(0);
        cmbStatusFilter.setSelectedIndex(0);

        for (int i = 0; i < table.getRowCount(); i++) {
            int modelIdx = table.convertRowIndexToModel(i);
            if (billId.equals(tableModel.getValueAt(modelIdx, 0))) {
                table.setRowSelectionInterval(i, i);
                table.scrollRectToVisible(table.getCellRect(i, 0, true));
                break;
            }
        }
        Bill bill = repository.getBillById(billId);
        if (bill != null) {
            BillDialog dialog = new BillDialog(ownerFrame, bill, repository);
            dialog.showModal();
            if (dialog.isConfirmed() && dialog.getResultBill() != null) {
                BillDialog.persistBillAndSplit(repository, dialog);
                ToastManager.show(this, "Fatura Güncellendi",
                        "'" + dialog.getResultBill().getTitle() + "' değişiklikleri kaydedildi.",
                        ToastManager.ToastType.SUCCESS);
            }
        }
    }

    private void onEditBill() {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int modelRow = table.convertRowIndexToModel(row);
        String id = (String) tableModel.getValueAt(modelRow, 0);
        Bill bill = repository.getBillById(id);
        if (bill != null) {
            BillDialog dialog = new BillDialog(ownerFrame, bill, repository);
            dialog.showModal();
            if (dialog.isConfirmed() && dialog.getResultBill() != null) {
                BillDialog.persistBillAndSplit(repository, dialog);
                ToastManager.show(this, "Fatura Güncellendi",
                        "'" + dialog.getResultBill().getTitle() + "' değişiklikleri kaydedildi.",
                        ToastManager.ToastType.SUCCESS);
            }
        }
    }

    private Bill getSelectedBill() {
        int row = table.getSelectedRow();
        if (row < 0) return null;
        int modelRow = table.convertRowIndexToModel(row);
        String id = (String) tableModel.getValueAt(modelRow, 0);
        return repository.getBillById(id);
    }

    private void onAttachOrOpenReceipt() {
        Bill bill = getSelectedBill();
        if (bill == null) return;
        if (bill.hasReceipt()) {
            if (!repository.openReceipt(bill.getReceiptPath())) {
                ToastManager.show(this, "Dosya Açılamadı",
                        "Dekont dosyası bulunamadı: " + bill.getReceiptPath(),
                        ToastManager.ToastType.ERROR);
            }
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("'" + bill.getTitle() + "' İçin Dekont / Fatura Ekle");
        fc.setFileFilter(new FileNameExtensionFilter("Belgeler (PDF, JPG, PNG)", "pdf", "jpg", "jpeg", "png"));
        if (fc.showOpenDialog(ownerFrame) == JFileChooser.APPROVE_OPTION) {
            try {
                String path = repository.copyReceiptFile(fc.getSelectedFile(), bill.getId());
                bill.setReceiptPath(path);
                repository.saveBill(bill);
                ToastManager.show(this, "Dekont Eklendi",
                        fc.getSelectedFile().getName() + " faturaya bağlandı.",
                        ToastManager.ToastType.SUCCESS);
            } catch (Exception ex) {
                ToastManager.show(this, "Dekont Hatası", ex.getMessage(), ToastManager.ToastType.ERROR);
            }
        }
    }

    private void onCopyShareSummary() {
        Bill bill = getSelectedBill();
        if (bill == null) return;
        String summary = bill.buildShareSummaryText();
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(summary), null);
        ToastManager.show(this, "Paylaşım Özeti Kopyalandı", summary, ToastManager.ToastType.SUCCESS);
    }

    private void onCloneBillNextMonth() {
        Bill source = getSelectedBill();
        if (source == null) return;
        Bill cloned = new Bill(
                null,
                source.getCategory(),
                source.getTitle(),
                source.getAmount(),
                source.getDueDate() != null ? source.getDueDate().plusMonths(1) : LocalDate.now().plusMonths(1),
                Bill.STATUS_PENDING,
                source.getDescription(),
                source.getPaymentMethod(),
                source.getConsumptionAmount(),
                source.getCurrency(),
                source.getOriginalAmount(),
                source.getAccountId(),
                "",
                source.getSplitCount()
        );
        BillDialog dialog = new BillDialog(ownerFrame, cloned, repository);
        dialog.showModal();
        if (dialog.isConfirmed() && dialog.getResultBill() != null) {
            Bill saved = dialog.getResultBill();
            repository.saveBill(saved);
            ToastManager.show(this, "Benzer Fatura Oluşturuldu",
                    "'" + saved.getTitle() + "' bir sonraki dönem için kaydedildi.",
                    ToastManager.ToastType.SUCCESS);
        }
    }

    private void onConvertToSubscription() {
        Bill bill = getSelectedBill();
        if (bill == null) return;
        Subscription tpl = new Subscription(
                null,
                bill.getCategory(),
                bill.getTitle(),
                bill.getOriginalAmount() > 0 ? bill.getOriginalAmount() : bill.getAmount(),
                bill.getDueDate() != null ? bill.getDueDate().getDayOfMonth() : 15,
                bill.getPaymentMethod(),
                true,
                0,
                0,
                bill.getCurrency()
        );
        repository.saveSubscription(tpl);
        ToastManager.show(this, "Aboneliğe Dönüştürüldü",
                "'" + bill.getTitle() + "' düzenli abonelikler listesine eklendi.",
                ToastManager.ToastType.SUCCESS);
    }

    private void onMarkAsPaid() {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int modelRow = table.convertRowIndexToModel(row);
        String id = (String) tableModel.getValueAt(modelRow, 0);
        Bill bill = repository.getBillById(id);
        if (bill != null) {
            if (!bill.isPaid()) {
                if (bill.getAccountId().isEmpty()) {
                    List<com.fatura.model.WalletAccount> accs = repository.getAccounts();
                    if (accs.size() > 1) {
                        String chosenId = promptAccountSelection(bill, accs);
                        if (chosenId == null) return; // cancelled
                        bill.setAccountId(chosenId);
                    } else if (!accs.isEmpty()) {
                        bill.setAccountId(accs.get(0).getId());
                    }
                }
                bill.setStatus(Bill.STATUS_PAID);
                repository.saveBill(bill);
                com.fatura.model.WalletAccount linked = repository.getAccountById(bill.getAccountId());
                String accNote = (linked != null) ? " (" + linked.getName() + " bakiyesinden düşüldü)" : "";
                ToastManager.show(this, "Ödeme Kaydedildi",
                        "'" + bill.getTitle() + "' ödendi işaretlendi" + accNote + ".",
                        ToastManager.ToastType.SUCCESS);
            } else {
                bill.setStatus(Bill.STATUS_PENDING);
                repository.saveBill(bill);
                ToastManager.show(this, "Durum Güncellendi",
                        "'" + bill.getTitle() + "' bekliyor durumuna alındı.",
                        ToastManager.ToastType.INFO);
            }
        }
    }

    private String promptAccountSelection(Bill bill, List<com.fatura.model.WalletAccount> accounts) {
        final String[] resultId = {null};
        JDialog dlg = new JDialog(ownerFrame, "Ödeme Hesabı Seçin", true);
        dlg.setUndecorated(true);
        dlg.setBackground(new Color(0, 0, 0, 0));

        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setLayout(new BorderLayout(0, 12));

        JLabel title = new JLabel("'" + bill.getTitle() + "' Ödemesi — Hesap Seçin");
        title.setFont(Theme.FONT_SUBTITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        card.add(title, BorderLayout.NORTH);

        ModernComboBox<String> cmb = new ModernComboBox<>();
        for (com.fatura.model.WalletAccount a : accounts) {
            cmb.addItem(a.getName() + " (" + Theme.formatCurrency(a.getBalance()) + ")");
        }
        card.add(cmb, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> dlg.dispose());
        ModernButton btnOk = new ModernButton("Öde ve Düş (" + Theme.formatCurrency(bill.getAmount()) + ")", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnOk.addActionListener(e -> {
            int idx = cmb.getSelectedIndex();
            if (idx >= 0 && idx < accounts.size()) {
                resultId[0] = accounts.get(idx).getId();
            }
            dlg.dispose();
        });
        btns.add(btnCancel);
        btns.add(btnOk);
        card.add(btns, BorderLayout.SOUTH);

        dlg.add(card);
        dlg.setSize(450, 175);
        dlg.setLocationRelativeTo(ownerFrame);
        com.fatura.ui.dialog.ModalSheetHelper.installEscapeClose(dlg, dlg::dispose);
        com.fatura.ui.dialog.ModalSheetHelper.showDimmed(ownerFrame, dlg);
        return resultId[0];
    }

    private void onDeleteBill() {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int modelRow = table.convertRowIndexToModel(row);
        String id = (String) tableModel.getValueAt(modelRow, 0);
        String title = (String) tableModel.getValueAt(modelRow, 2);

        boolean confirmed = ModernConfirmDialog.show(
                ownerFrame,
                "Faturayı Sil",
                "'" + title + "' başlıklı faturayı kalıcı olarak silmek istediğinize emin misiniz?",
                "Evet, Sil",
                ModernButton.Style.DANGER
        );

        if (confirmed) {
            repository.deleteBill(id);
            ToastManager.show(this, "Fatura Silindi",
                    "'" + title + "' kalıcı olarak kaldırıldı.",
                    ToastManager.ToastType.INFO);
        }
    }

    public void triggerCopyFixedBills() {
        List<YearMonth> months = extractAvailableMonths();
        YearMonth suggested = months.isEmpty() ? YearMonth.now().plusMonths(1) : months.get(0).plusMonths(1);

        SubscriptionManagerDialog dlg = new SubscriptionManagerDialog(ownerFrame, repository, suggested);
        dlg.showModal();
    }

    public void triggerImportCsv() {
        BankImportDialog dlg = new BankImportDialog(ownerFrame, repository);
        dlg.showModal();
    }

    public void triggerExportReport() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Finansal Raporu / CSV Kaydet");
        fileChooser.setSelectedFile(new File("monetra_raporu_" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmm").format(LocalDateTime.now()) + ".csv"));
        fileChooser.setFileFilter(new FileNameExtensionFilter("CSV Dosyası (*.csv)", "csv"));

        int userSelection = fileChooser.showSaveDialog(ownerFrame);
        if (userSelection == JFileChooser.APPROVE_OPTION) {
            File targetFile = fileChooser.getSelectedFile();
            if (!targetFile.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
                targetFile = new File(targetFile.getParentFile(), targetFile.getName() + ".csv");
            }

            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {
                writer.write("\uFEFF");

                writer.write("# ========================================================");
                writer.newLine();
                writer.write("# MONETRA FİNANSAL RAPOR");
                writer.newLine();
                writer.write("# Rapor Tarihi: " + DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(LocalDateTime.now()));
                writer.newLine();
                writer.write("# ========================================================");
                writer.newLine();
                writer.newLine();

                List<Bill> all = repository.getBills();
                double total = all.stream().mapToDouble(Bill::getAmount).sum();
                double paid = all.stream().filter(Bill::isPaid).mapToDouble(Bill::getAmount).sum();
                double pending = all.stream().filter(b -> !b.isPaid()).mapToDouble(Bill::getAmount).sum();
                long overdueCount = all.stream().filter(Bill::isOverdue).count();

                writer.write(String.format(Theme.TR_LOCALE,
                        "OZET;Toplam Fatura: %d;Toplam Tutar: %.2f TL;Odenen: %.2f TL;Bekleyen: %.2f TL;Gecikmis Adet: %d",
                        all.size(), total, paid, pending, overdueCount));
                writer.newLine();
                writer.newLine();

                writer.write("ID;Kategori;Baslik;Tutar;SonOdemeTarihi;Durum;Aciklama");
                writer.newLine();

                for (Bill b : all) {
                    writer.write(String.join(";",
                            CsvCodec.escape(b.getId()),
                            CsvCodec.escape(b.getCategory().getDisplayName()),
                            CsvCodec.escape(b.getTitle()),
                            String.format(Theme.TR_LOCALE, "%.2f", b.getAmount()),
                            CsvCodec.escape(b.getFormattedDueDate()),
                            CsvCodec.escape(b.getEffectiveStatus()),
                            CsvCodec.escape(b.getDescription())
                    ));
                    writer.newLine();
                }

                ToastManager.show(this, "Rapor Kaydedildi",
                        targetFile.getName() + " başarıyla oluşturuldu.",
                        ToastManager.ToastType.SUCCESS);

            } catch (Exception ex) {
                ModernMessageDialog.show(ownerFrame, "Kayıt Hatası",
                        "Dosya yazılırken bir hata oluştu: " + ex.getMessage(),
                        ModernMessageDialog.Type.ERROR);
            }
        }
    }
}
