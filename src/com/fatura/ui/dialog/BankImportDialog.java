package com.fatura.ui.dialog;

import com.fatura.model.BankStatementImporter;
import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.Income;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultCaret;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Bank Statement Smart Import Wizard (Ctrl+I / CSV İçe Aktar):
 * - Supports selecting a bank CSV/TXT file OR pasting internet banking table lines
 * - Auto-categorizes Turkish merchants, detects incomes/expenses, and flags duplicates ("Zaten Kayıtlı")
 * - Batch imports selected rows cleanly with Undo snapshot support
 */
public class BankImportDialog extends JDialog {
    private final CsvRepository repository;
    private final JTextArea txtInput;
    private final JLabel lblStatus;
    private final DefaultTableModel previewModel;
    private final JTable previewTable;
    private final ModernButton btnImport;
    private final ModernButton btnImportAll;

    private List<BankStatementImporter.StatementRow> parsedRows = new ArrayList<>();
    private File directMonetraCsvFile = null;
    private int importedCount = 0;

    public BankImportDialog(Frame owner, CsvRepository repository) {
        this(owner, repository, null);
    }

    public BankImportDialog(Frame owner, CsvRepository repository, File preloadedFile) {
        super(owner, "Banka Ekstresi Akıllı İçe Aktarım Sihirbazı", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 12));

        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(0, 4));
        headerPanel.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout(10, 0));
        titleRow.setOpaque(false);

        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.IMPORT, Theme.PRIMARY_BLUE, 32));

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        JLabel lblTitle = new JLabel("Banka Ekstresi & CSV İçe Aktarım Sihirbazı (Ctrl+I)");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lblSub = new JLabel("Banka CSV dosyanızı seçin veya internet bankacılığından kopyaladığınız satırları aşağıya yapıştırın.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);
        titleStack.add(lblTitle);
        titleStack.add(lblSub);
        titleLeft.add(titleStack);
        titleRow.add(titleLeft, BorderLayout.WEST);

        ModernButton btnChooseFile = new ModernButton("CSV / TSV / TXT Seç", ModernButton.Style.SECONDARY, VectorIcon.Type.UPLOAD);
        btnChooseFile.addActionListener(e -> onSelectFile());
        titleRow.add(btnChooseFile, BorderLayout.EAST);

        headerPanel.add(titleRow, BorderLayout.NORTH);
        card.add(headerPanel, BorderLayout.NORTH);

        // Center split: Input Box (top) + Preview Table (bottom)
        JPanel centerPanel = new JPanel(new BorderLayout(0, 10));
        centerPanel.setOpaque(false);

        GlassCard inputCard = new GlassCard(12);
        inputCard.setCornerRadius(12);
        inputCard.setCardBackground(Theme.SURFACE_SUB);
        inputCard.setLayout(new BorderLayout(8, 8));

        JPanel inputTop = new JPanel(new BorderLayout());
        inputTop.setOpaque(false);
        JLabel lblHint = new JLabel("Örnek: 18.11.2026  CK Boğaziçi Elektrik  -1.450,00 TL   |   15.11.2026  Maaş Ödemesi  +46.500,00 TL");
        lblHint.setFont(Theme.FONT_SMALL);
        lblHint.setForeground(Theme.TEXT_MUTED);
        lblStatus = new JLabel("Hazır");
        lblStatus.setFont(Theme.FONT_SMALL_BOLD);
        lblStatus.setForeground(Theme.PRIMARY_BLUE);
        inputTop.add(lblHint, BorderLayout.WEST);
        inputTop.add(lblStatus, BorderLayout.EAST);
        inputCard.add(inputTop, BorderLayout.NORTH);

        txtInput = new JTextArea(4, 40);
        txtInput.setFont(Theme.FONT_SMALL);
        txtInput.setForeground(Theme.TEXT_PRIMARY);
        txtInput.setCaretColor(Theme.PRIMARY_BLUE);
        txtInput.setBackground(Theme.INPUT_BG);
        txtInput.setLineWrap(true);
        txtInput.setWrapStyleWord(true);
        txtInput.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.INPUT_BORDER, 1),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        if (txtInput.getCaret() instanceof DefaultCaret) {
            ((DefaultCaret) txtInput.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        }

        JScrollPane inputScroll = new JScrollPane(txtInput);
        inputScroll.setBorder(null);
        inputScroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        inputScroll.setPreferredSize(new Dimension(0, 88));
        inputCard.add(inputScroll, BorderLayout.CENTER);

        JPanel parseActionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        parseActionRow.setOpaque(false);
        ModernButton btnSelectAll = new ModernButton("Tüm Yenileri Seç", ModernButton.Style.GHOST);
        btnSelectAll.addActionListener(e -> toggleSelectAllNonDuplicates());
        ModernButton btnAnalyze = new ModernButton("Satırları Analiz Et", ModernButton.Style.PRIMARY, VectorIcon.Type.ANALYTICS);
        btnAnalyze.addActionListener(e -> analyzeInputText());
        parseActionRow.add(btnSelectAll);
        parseActionRow.add(btnAnalyze);
        inputCard.add(parseActionRow, BorderLayout.SOUTH);

        centerPanel.add(inputCard, BorderLayout.NORTH);

        // Preview Table
        String[] cols = {"Seç", "Tarih", "Kurum / Açıklama", "Kategori", "Tür", "Tutar", "Durum"};
        previewModel = new DefaultTableModel(cols, 0) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == 0) return Boolean.class;
                return String.class;
            }

            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 0;
            }
        };

        previewTable = new JTable(previewModel);
        previewTable.setBackground(Theme.CARD_BG);
        previewTable.setForeground(Theme.TEXT_PRIMARY);
        previewTable.setGridColor(Theme.CARD_BORDER);
        previewTable.setRowHeight(34);
        previewTable.setFont(Theme.FONT_SMALL);
        previewTable.setSelectionBackground(Theme.TABLE_SELECT_BG);
        previewTable.setSelectionForeground(Theme.TEXT_PRIMARY);
        previewTable.setShowVerticalLines(false);
        previewTable.getTableHeader().setBackground(Theme.POPUP_BG);
        previewTable.getTableHeader().setForeground(Theme.TEXT_SECONDARY);
        previewTable.getTableHeader().setFont(Theme.FONT_SMALL_BOLD);
        previewTable.getTableHeader().setReorderingAllowed(false);
        previewTable.getTableHeader().setPreferredSize(new Dimension(0, 34));

        previewTable.getColumnModel().getColumn(0).setPreferredWidth(46);
        previewTable.getColumnModel().getColumn(0).setMaxWidth(54);
        previewTable.getColumnModel().getColumn(1).setPreferredWidth(92);
        previewTable.getColumnModel().getColumn(2).setPreferredWidth(250);
        previewTable.getColumnModel().getColumn(3).setPreferredWidth(100);
        previewTable.getColumnModel().getColumn(4).setPreferredWidth(70);
        previewTable.getColumnModel().getColumn(5).setPreferredWidth(105);
        previewTable.getColumnModel().getColumn(6).setPreferredWidth(115);

        previewTable.getColumnModel().getColumn(6).setCellRenderer(new StatusBadgeRenderer());
        previewTable.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            {
                setHorizontalAlignment(SwingConstants.RIGHT);
            }
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setBackground(isSelected ? table.getSelectionBackground() : (row % 2 == 0 ? Theme.CARD_BG : Theme.TABLE_ALT_ROW));
                String type = String.valueOf(table.getModel().getValueAt(row, 4));
                setForeground("Gelir".equals(type) ? Theme.ACCENT_GREEN : Theme.TEXT_PRIMARY);
                setFont(Theme.FONT_SMALL_BOLD);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 10));
                return this;
            }
        });

        previewModel.addTableModelListener(e -> {
            if (e.getColumn() == 0 && e.getFirstRow() >= 0 && e.getFirstRow() < parsedRows.size()) {
                Object val = previewModel.getValueAt(e.getFirstRow(), 0);
                parsedRows.get(e.getFirstRow()).selected = Boolean.TRUE.equals(val);
                updateImportButtonState();
            }
        });

        JScrollPane tableScroll = new JScrollPane(previewTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER, 1));
        tableScroll.getViewport().setBackground(Theme.CARD_BG);
        tableScroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        centerPanel.add(tableScroll, BorderLayout.CENTER);

        card.add(centerPanel, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JLabel escHint = new JLabel("ESC ile kapat • Mükerrer kayıtlar otomatik işaretlenir");
        escHint.setFont(Theme.FONT_SMALL);
        escHint.setForeground(Theme.TEXT_MUTED);
        footer.add(escHint, BorderLayout.WEST);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> dispose());

        btnImport = new ModernButton("Seçilenleri İçe Aktar", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
        btnImport.setEnabled(false);
        btnImport.addActionListener(e -> importSelectedRows());

        btnImportAll = new ModernButton("Tümünü İçe Aktar", ModernButton.Style.SUCCESS, VectorIcon.Type.IMPORT);
        btnImportAll.setEnabled(false);
        btnImportAll.addActionListener(e -> importAllNonDuplicateRows());

        actions.add(btnCancel);
        actions.add(btnImport);
        actions.add(btnImportAll);
        footer.add(actions, BorderLayout.EAST);

        card.add(footer, BorderLayout.SOUTH);
        add(card);
        setSize(860, 560);
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, this::dispose);
        if (preloadedFile != null) {
            SwingUtilities.invokeLater(() -> loadStatementFile(preloadedFile));
        }
    }

    private void onSelectFile() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Banka Ekstresi / CSV / TSV Seçin");
        fc.setFileFilter(new FileNameExtensionFilter("CSV / TSV / Metin Dosyaları (*.csv, *.tsv, *.txt)", "csv", "tsv", "txt"));
        if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        loadStatementFile(fc.getSelectedFile());
    }

    private void loadStatementFile(File f) {
        if (f == null || !f.exists()) return;
        try {
            String content = BankStatementImporter.readFileAutoEncoding(f);

            // Detect Monetra native semicolon CSV
            if ((content.contains("ID;Kategori;") || content.contains("# MONETRA")) && f.getName().toLowerCase().endsWith(".csv")) {
                directMonetraCsvFile = f;
                int count = repository.importBillsFromCsv(f);
                importedCount += count;
                ToastManager.show(getOwner(), "Monetra CSV İçe Aktarıldı",
                        count + " fatura kaydı içe aktarıldı.", ToastManager.ToastType.SUCCESS);
                dispose();
                return;
            }

            directMonetraCsvFile = null;
            txtInput.setText(content);
            analyzeInputText();
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Okuma Hatası",
                    "Dosya okunurken hata oluştu:\n" + ex.getMessage(),
                    ModernMessageDialog.Type.ERROR);
        }
    }

    private void analyzeInputText() {
        String raw = txtInput.getText().trim();
        previewModel.setRowCount(0);
        parsedRows.clear();

        if (raw.isEmpty()) {
            lblStatus.setForeground(Theme.ACCENT_WARNING);
            lblStatus.setText("Metin boş");
            updateImportButtonState();
            return;
        }

        parsedRows = BankStatementImporter.parseRawRows(raw, repository.getBills(), repository.getIncomes());
        int dupCount = 0;
        for (BankStatementImporter.StatementRow r : parsedRows) {
            if (r.duplicate) dupCount++;
            previewModel.addRow(new Object[]{
                    r.selected,
                    r.date != null ? r.date.format(Bill.DATE_FORMATTER) : "-",
                    r.title,
                    r.isIncome ? "Gelir" : (r.category != null ? r.category.getDisplayName() : Category.DIGER.getDisplayName()),
                    r.isIncome ? "Gelir" : "Gider",
                    Theme.displayCurrency(r.amount),
                    r.duplicate ? "Zaten Kayıtlı" : "Yeni"
            });
        }

        lblStatus.setForeground(parsedRows.isEmpty() ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        lblStatus.setText(String.format("%d satır analiz edildi (%d mükerrer)", parsedRows.size(), dupCount));
        updateImportButtonState();
    }

    private void toggleSelectAllNonDuplicates() {
        for (int i = 0; i < parsedRows.size(); i++) {
            boolean val = !parsedRows.get(i).duplicate;
            parsedRows.get(i).selected = val;
            previewModel.setValueAt(val, i, 0);
        }
        updateImportButtonState();
    }

    private void updateImportButtonState() {
        int sel = 0;
        int newRows = 0;
        for (BankStatementImporter.StatementRow r : parsedRows) {
            if (r.selected) sel++;
            if (!r.duplicate) newRows++;
        }
        btnImport.setEnabled(sel > 0);
        btnImport.setText(sel > 0 ? "Seçilenleri İçe Aktar (" + sel + ")" : "Seçilenleri İçe Aktar");
        btnImportAll.setEnabled(newRows > 0);
        btnImportAll.setText(newRows > 0 ? "Tümünü İçe Aktar (" + newRows + ")" : "Tümünü İçe Aktar");
    }

    private void importAllNonDuplicateRows() {
        toggleSelectAllNonDuplicates();
        importSelectedRows();
    }

    private void importSelectedRows() {
        int addedBills = 0;
        int addedIncomes = 0;
        for (BankStatementImporter.StatementRow r : parsedRows) {
            if (!r.selected) continue;
            if (r.isIncome) {
                YearMonth ym = YearMonth.from(r.date);
                repository.saveIncome(new Income(null, ym, r.title, r.amount, Income.STATUS_RECEIVED));
                addedIncomes++;
            } else {
                Bill b = new Bill(null, r.category != null ? r.category : Category.DIGER,
                        r.title, r.amount, r.date, Bill.STATUS_PAID,
                        "Banka ekstresinden içe aktarıldı", Bill.PAYMENT_BANK, 0.0,
                        "TRY", r.amount, "", "", 1);
                repository.saveBill(b);
                addedBills++;
            }
        }
        importedCount = addedBills + addedIncomes;
        if (importedCount > 0 && getOwner() != null) {
            ToastManager.show(getOwner(), "Ekstre İçe Aktarıldı",
                    addedBills + " fatura ve " + addedIncomes + " gelir kaydı eklendi.",
                    ToastManager.ToastType.SUCCESS);
        }
        dispose();
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    public int getImportedCount() {
        return importedCount;
    }

    private static class StatusBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            String text = String.valueOf(value);
            boolean dup = "Zaten Kayıtlı".equals(text);
            Color fg = dup ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN;
            JLabel lbl = new JLabel(text, SwingConstants.CENTER) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(VisualKit.withAlpha(fg, 30));
                    g2.fillRoundRect(8, 5, getWidth() - 16, getHeight() - 10, 10, 10);
                    g2.setColor(VisualKit.withAlpha(fg, 125));
                    g2.setStroke(new BasicStroke(1f));
                    g2.drawRoundRect(8, 5, getWidth() - 17, getHeight() - 11, 10, 10);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            lbl.setOpaque(true);
            lbl.setBackground(isSelected ? table.getSelectionBackground() : (row % 2 == 0 ? Theme.CARD_BG : Theme.TABLE_ALT_ROW));
            lbl.setForeground(fg);
            lbl.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
            return lbl;
        }
    }
}
