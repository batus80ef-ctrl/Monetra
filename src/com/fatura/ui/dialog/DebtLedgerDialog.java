package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.DebtEntry;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * macOS Modal Sheet for Person-Level Receivables / Payables Ledger (borc_alacak.csv):
 * - Track who owes what from shared bills or personal IOUs
 * - Settle entries directly into/from a chosen bank/cash account (updating hesap_hareketleri.csv & Undo)
 */
public class DebtLedgerDialog extends JDialog {
    private final CsvRepository repository;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JLabel lblReceivableSum = new JLabel();
    private final JLabel lblPayableSum = new JLabel();
    private final JLabel lblNetSum = new JLabel();
    private final ModernButton btnSettle;
    private final ModernButton btnDelete;

    private final ModernTextField txtPerson = new ModernTextField("Kişi Adı (Örn: Ahmet)");
    private final ModernComboBox<String> cmbType = new ModernComboBox<>(new String[]{DebtEntry.TYPE_RECEIVABLE, DebtEntry.TYPE_PAYABLE});
    private final ModernTextField txtDesc = new ModernTextField("Açıklama (Örn: Ortak Elektrik Payı)");
    private final ModernTextField txtAmount = new ModernTextField("Tutar (₺)");
    private final List<DebtEntry> displayedEntries = new ArrayList<>();

    public DebtLedgerDialog(Window owner, CsvRepository repository) {
        super(owner, "Kişi Bazlı Borç & Alacak Defteri", ModalityType.APPLICATION_MODAL);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard shell = new ModernCard(20);
        shell.setCornerRadius(16);
        shell.setCardBackground(Theme.MODAL_BG);
        shell.setCardBorderColor(Theme.GLASS_BORDER);
        shell.setBorderWidth(1);
        shell.setLayout(new BorderLayout(0, 12));

        // Header + KPI Summary Strip
        JPanel topStack = new JPanel(new BorderLayout(0, 10));
        topStack.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout(10, 0));
        titleRow.setOpaque(false);
        JPanel tLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tLeft.setOpaque(false);
        tLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.WALLET, Theme.ACCENT_GREEN, 30));
        JPanel tText = new JPanel(new GridLayout(2, 1, 0, 2));
        tText.setOpaque(false);
        JLabel lTitle = new JLabel("Kişi Bazlı Borç & Alacak Defteri (borc_alacak.csv)");
        lTitle.setFont(Theme.FONT_TITLE);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lSub = new JLabel("Ortak faturalardan doğan alacakları ve kişisel borçları takip edip tek tıkla hesabınıza tahsil edin.");
        lSub.setFont(Theme.FONT_SMALL);
        lSub.setForeground(Theme.TEXT_MUTED);
        tText.add(lTitle);
        tText.add(lSub);
        tLeft.add(tText);
        titleRow.add(tLeft, BorderLayout.WEST);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.add(buildMiniKpi("Bekleyen Alacak", lblReceivableSum, Theme.ACCENT_GREEN));
        kpiGrid.add(buildMiniKpi("Bekleyen Borç", lblPayableSum, Theme.ACCENT_DANGER));
        kpiGrid.add(buildMiniKpi("Net Pozisyon", lblNetSum, Theme.PRIMARY_BLUE));

        topStack.add(titleRow, BorderLayout.NORTH);
        topStack.add(kpiGrid, BorderLayout.CENTER);

        // Quick add bar
        GlassCard addBar = new GlassCard(10);
        addBar.setCornerRadius(12);
        addBar.setCardBackground(new Color(0x0B, 0x13, 0x24));
        addBar.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(2, 4, 2, 4);
        g.fill = GridBagConstraints.HORIZONTAL;
        ModernButton btnAdd = new ModernButton("Kayıt Ekle", ModernButton.Style.PRIMARY, VectorIcon.Type.ADD);
        btnAdd.addActionListener(e -> onAddEntry());

        g.gridx = 0; g.weightx = 0.22; addBar.add(txtPerson, g);
        g.gridx = 1; g.weightx = 0.14; addBar.add(cmbType, g);
        g.gridx = 2; g.weightx = 0.34; addBar.add(txtDesc, g);
        g.gridx = 3; g.weightx = 0.16; addBar.add(txtAmount, g);
        g.gridx = 4; g.weightx = 0.0;  addBar.add(btnAdd, g);
        topStack.add(addBar, BorderLayout.SOUTH);

        shell.add(topStack, BorderLayout.NORTH);

        // Table
        String[] cols = {"Kişi", "Tür", "Açıklama", "Tutar", "Vade", "Durum"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
        table = new JTable(tableModel);
        table.setBackground(Theme.CARD_BG);
        table.setForeground(Theme.TEXT_PRIMARY);
        table.setGridColor(Theme.CARD_BORDER);
        table.setRowHeight(34);
        table.setFont(Theme.FONT_SMALL);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(0x1E, 0x3A, 0x5F));
        table.setSelectionForeground(Theme.TEXT_PRIMARY);
        table.getTableHeader().setBackground(Theme.POPUP_BG);
        table.getTableHeader().setForeground(Theme.TEXT_SECONDARY);
        table.getTableHeader().setFont(Theme.FONT_SMALL_BOLD);
        table.getTableHeader().setPreferredSize(new Dimension(0, 34));
        table.getTableHeader().setReorderingAllowed(false);

        table.getColumnModel().getColumn(0).setPreferredWidth(160);
        table.getColumnModel().getColumn(1).setPreferredWidth(85);
        table.getColumnModel().getColumn(2).setPreferredWidth(250);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setPreferredWidth(95);
        table.getColumnModel().getColumn(5).setPreferredWidth(100);

        table.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
            { setHorizontalAlignment(SwingConstants.RIGHT); }
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, val, sel, foc, row, col);
                String type = String.valueOf(t.getModel().getValueAt(row, 1));
                setBackground(sel ? t.getSelectionBackground() : (row % 2 == 0 ? Theme.CARD_BG : new Color(0x18, 0x22, 0x34)));
                setForeground(DebtEntry.TYPE_RECEIVABLE.equals(type) ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);
                setFont(Theme.FONT_SMALL_BOLD);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 10));
                return this;
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER, 1));
        scroll.getViewport().setBackground(Theme.CARD_BG);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        shell.add(scroll, BorderLayout.CENTER);

        // Footer Actions
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftActions.setOpaque(false);
        btnSettle = new ModernButton("Tahsil Et / Öde (Hesaba İşle)", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnSettle.setEnabled(false);
        btnSettle.addActionListener(e -> onSettleSelected());
        btnDelete = new ModernButton("Sil", ModernButton.Style.DANGER, VectorIcon.Type.TRASH);
        btnDelete.setEnabled(false);
        btnDelete.addActionListener(e -> onDeleteSelected());
        leftActions.add(btnSettle);
        leftActions.add(btnDelete);

        ModernButton btnClose = new ModernButton("Kapat", ModernButton.Style.GHOST);
        btnClose.addActionListener(e -> dispose());

        footer.add(leftActions, BorderLayout.WEST);
        footer.add(btnClose, BorderLayout.EAST);
        shell.add(footer, BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());

        add(shell);
        setSize(860, 520);
        setLocationRelativeTo(owner);
        refresh();
        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    private GlassCard buildMiniKpi(String title, JLabel valLabel, Color accent) {
        GlassCard c = new GlassCard(10);
        c.setCornerRadius(12);
        c.setLayout(new GridLayout(2, 1, 0, 2));
        JLabel l1 = new JLabel(title);
        l1.setFont(Theme.FONT_SMALL_BOLD);
        l1.setForeground(Theme.TEXT_MUTED);
        valLabel.setFont(Theme.FONT_HEADER);
        valLabel.setForeground(accent);
        c.add(l1);
        c.add(valLabel);
        return c;
    }

    private void onAddEntry() {
        String person = txtPerson.getText().trim();
        if (person.isEmpty()) {
            ModernMessageDialog.show((Frame) getOwner(), "Eksik Bilgi", "Lütfen kişi adını giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }
        try {
            double amt = Bill.parseFlexibleAmount(txtAmount.getText());
            if (amt <= 0) {
                ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Tutar", "Tutar pozitif olmalıdır.", ModernMessageDialog.Type.WARNING);
                return;
            }
            DebtEntry entry = new DebtEntry(
                    null, person, (String) cmbType.getSelectedItem(),
                    txtDesc.getText().trim().isEmpty() ? "Kişisel kayıt" : txtDesc.getText().trim(),
                    amt, LocalDate.now().plusDays(7), DebtEntry.STATUS_PENDING, ""
            );
            repository.saveDebtEntry(entry);
            txtPerson.setText("");
            txtDesc.setText("");
            txtAmount.setText("");
            refresh();
            ToastManager.show(getOwner(), "Kayıt Eklendi", person + " deftere eklendi.", ToastManager.ToastType.SUCCESS);
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Format Hatası", "Geçerli sayısal tutar giriniz.", ModernMessageDialog.Type.ERROR);
        }
    }

    private void onSettleSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedEntries.size()) return;
        DebtEntry entry = displayedEntries.get(row);
        if (entry.isSettled()) return;

        List<WalletAccount> bankChoices = new ArrayList<>();
        for (WalletAccount a : repository.getAccounts()) {
            if (!a.isCreditCard()) bankChoices.add(a);
        }
        WalletAccount chosen = bankChoices.isEmpty() ? null : bankChoices.get(0);
        String accId = (chosen != null) ? chosen.getId() : "";
        String accName = (chosen != null) ? chosen.getName() : "Varsayılan Hesap";

        if (ModernConfirmDialog.show((Frame) getOwner(), "Tahsilat / Ödeme Onayı",
                String.format("'%s' (%s) kaydını %s üzerinden '%s' olarak işaretlemek istiyor musunuz?",
                        entry.getPersonName(), Theme.displayCurrency(entry.getAmount()), accName, DebtEntry.STATUS_SETTLED),
                "Onayla", ModernButton.Style.SUCCESS)) {
            if (repository.settleDebtEntry(entry.getId(), accId)) {
                refresh();
                ToastManager.show(getOwner(), "İşlem Tamamlandı",
                        entry.getPersonName() + " kaydı hesaba işlendi (Ctrl+Z ile geri alınabilir).",
                        ToastManager.ToastType.SUCCESS);
            }
        }
    }

    private void onDeleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedEntries.size()) return;
        DebtEntry entry = displayedEntries.get(row);
        repository.deleteDebtEntry(entry.getId());
        refresh();
        ToastManager.show(getOwner(), "Kayıt Silindi", entry.getPersonName() + " kaldırıldı.", ToastManager.ToastType.INFO);
    }

    private void refresh() {
        displayedEntries.clear();
        tableModel.setRowCount(0);
        double recSum = 0.0;
        double paySum = 0.0;

        for (DebtEntry d : repository.getDebtEntries()) {
            displayedEntries.add(d);
            if (!d.isSettled()) {
                if (d.isReceivable()) recSum += d.getAmount();
                else paySum += d.getAmount();
            }
            tableModel.addRow(new Object[]{
                    d.getPersonName(),
                    d.getType(),
                    d.getDescription(),
                    Theme.displayCurrency(d.getAmount()),
                    d.getFormattedDueDate(),
                    d.getStatus()
            });
        }
        lblReceivableSum.setText(Theme.displayCurrency(recSum));
        lblPayableSum.setText(Theme.displayCurrency(paySum));
        double net = recSum - paySum;
        lblNetSum.setText((net >= 0 && !Theme.isPrivacyMode() ? "+" : "") + Theme.displayCurrency(net));
        lblNetSum.setForeground(net >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);
        updateButtonStates();
    }

    private void updateButtonStates() {
        int row = table.getSelectedRow();
        boolean valid = row >= 0 && row < displayedEntries.size();
        btnDelete.setEnabled(valid);
        btnSettle.setEnabled(valid && !displayedEntries.get(row).isSettled());
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }
}
