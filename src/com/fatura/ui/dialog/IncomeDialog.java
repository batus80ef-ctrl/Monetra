package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Income;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.List;

/**
 * macOS Modal Sheet to define monthly incomes & view/remove existing incomes for a period.
 */
public class IncomeDialog extends JDialog {
    private final CsvRepository repository;
    private final ModernTextField txtMonth;
    private final ModernTextField txtSource;
    private final ModernTextField txtAmount;
    private final ModernComboBox<String> cmbStatus;
    private final JPanel incomeListPanel;

    private boolean changed = false;

    public IncomeDialog(Frame owner, CsvRepository repository, YearMonth defaultMonth) {
        super(owner, "Aylık Gelir & Nakit Akışı", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(22);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 14));

        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(0, 3));
        headerPanel.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(new VectorIcon(VectorIcon.Type.WALLET, 22, Theme.ACCENT_GREEN));
        JLabel title = new JLabel("Aylık Gelir Tanımla");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(title);

        JLabel sub = new JLabel("Aylık gelirlerinizi ekleyerek net nakit akışını ve tasarruf oranını hesaplayın.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);
        headerPanel.add(titleRow, BorderLayout.NORTH);
        headerPanel.add(sub, BorderLayout.SOUTH);
        card.add(headerPanel, BorderLayout.NORTH);

        // Center: Form + Existing list
        JPanel center = new JPanel(new BorderLayout(0, 12));
        center.setOpaque(false);

        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 0, 4, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        YearMonth initYm = (defaultMonth != null) ? defaultMonth : YearMonth.now();
        txtMonth = new ModernTextField("YYYY-AA");
        txtMonth.setText(initYm.toString());
        txtSource = new ModernTextField("Örn: Maaş Geliri, Serbest Proje");
        txtAmount = new ModernTextField("Örn: 42500,00");
        cmbStatus = new ModernComboBox<>(new String[]{Income.STATUS_RECEIVED, Income.STATUS_EXPECTED});

        addRow(formGrid, gbc, 0, "Dönem (YYYY-AA):", txtMonth);
        addRow(formGrid, gbc, 1, "Gelir Kaynağı:", txtSource);
        addRow(formGrid, gbc, 2, "Tutar (₺):", txtAmount);
        addRow(formGrid, gbc, 3, "Durum:", cmbStatus);

        ModernButton btnAddIncome = new ModernButton("Gelir Ekle", ModernButton.Style.SUCCESS, VectorIcon.Type.ADD);
        btnAddIncome.addActionListener(e -> onAddIncome());
        gbc.gridy = 4;
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.EAST;
        formGrid.add(btnAddIncome, gbc);

        center.add(formGrid, BorderLayout.NORTH);

        incomeListPanel = new JPanel();
        incomeListPanel.setOpaque(false);
        incomeListPanel.setLayout(new BoxLayout(incomeListPanel, BoxLayout.Y_AXIS));

        JScrollPane scroll = new JScrollPane(incomeListPanel);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER));
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        center.add(scroll, BorderLayout.CENTER);

        card.add(center, BorderLayout.CENTER);

        // Bottom
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        JLabel escHint = new JLabel("ESC ile kapat");
        escHint.setFont(Theme.FONT_SMALL);
        escHint.setForeground(Theme.TEXT_MUTED);
        bottom.add(escHint, BorderLayout.WEST);

        ModernButton btnClose = new ModernButton("Kapat", ModernButton.Style.SECONDARY);
        btnClose.addActionListener(e -> dispose());
        bottom.add(btnClose, BorderLayout.EAST);
        card.add(bottom, BorderLayout.SOUTH);

        add(card);
        setSize(560, 480);
        setLocationRelativeTo(owner);

        refreshIncomeList();
        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    private void addRow(JPanel grid, GridBagConstraints gbc, int row, String lbl, JComponent comp) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0.38;
        JLabel l = new JLabel(lbl);
        l.setFont(Theme.FONT_BODY_BOLD);
        l.setForeground(Theme.TEXT_SECONDARY);
        grid.add(l, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.62;
        grid.add(comp, gbc);
    }

    private void onAddIncome() {
        YearMonth ym;
        try {
            ym = YearMonth.parse(txtMonth.getText().trim());
        } catch (Exception e) {
            ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Dönem", "Dönemi 'YYYY-AA' olarak giriniz (Örn: 2026-11).", ModernMessageDialog.Type.WARNING);
            return;
        }
        String src = txtSource.getText().trim();
        if (src.isEmpty()) {
            ModernMessageDialog.show((Frame) getOwner(), "Eksik Bilgi", "Lütfen gelir kaynağını giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }
        double amt;
        try {
            amt = Bill.parseFlexibleAmount(txtAmount.getText());
            if (amt <= 0) throw new NumberFormatException();
        } catch (Exception e) {
            ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Tutar", "Lütfen sıfırdan büyük geçerli bir tutar giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }

        Income inc = new Income(null, ym, src, amt, (String) cmbStatus.getSelectedItem());
        repository.saveIncome(inc);
        changed = true;
        txtSource.setText("");
        txtAmount.setText("");
        refreshIncomeList();
        if (getOwner() != null) {
            ToastManager.show(getOwner(), "Gelir Eklendi", src + ": " + Theme.formatCurrency(amt), ToastManager.ToastType.SUCCESS);
        }
    }

    private void refreshIncomeList() {
        incomeListPanel.removeAll();
        incomeListPanel.add(Box.createVerticalStrut(8));
        List<Income> all = repository.getIncomes();
        if (all.isEmpty()) {
            JLabel empty = new JLabel("Henüz gelir kaydı bulunmuyor.");
            empty.setFont(Theme.FONT_SMALL);
            empty.setForeground(Theme.TEXT_MUTED);
            incomeListPanel.add(empty);
        } else {
            for (Income inc : all) {
                JPanel row = new JPanel(new BorderLayout(8, 0));
                row.setOpaque(false);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
                row.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

                JLabel left = new JLabel(inc.getMonth() + "  •  " + inc.getSource() + " (" + inc.getStatus() + ")");
                left.setFont(Theme.FONT_SMALL_BOLD);
                left.setForeground(Theme.TEXT_PRIMARY);

                JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
                right.setOpaque(false);
                JLabel amtLbl = new JLabel(Theme.formatCurrency(inc.getAmount()));
                amtLbl.setFont(Theme.FONT_BODY_BOLD);
                amtLbl.setForeground(Theme.ACCENT_GREEN);

                ModernButton btnDel = new ModernButton("Sil", ModernButton.Style.GHOST, VectorIcon.Type.TRASH);
                btnDel.setFont(Theme.FONT_SMALL_BOLD);
                btnDel.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
                btnDel.addActionListener(e -> {
                    repository.deleteIncome(inc.getId());
                    changed = true;
                    refreshIncomeList();
                });

                right.add(amtLbl);
                right.add(btnDel);
                row.add(left, BorderLayout.WEST);
                row.add(right, BorderLayout.EAST);
                incomeListPanel.add(row);
            }
        }
        incomeListPanel.revalidate();
        incomeListPanel.repaint();
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    public boolean isChanged() {
        return changed;
    }
}
