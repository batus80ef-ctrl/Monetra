package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.ui.Theme;
import com.fatura.ui.components.ModernButton;
import com.fatura.ui.components.ModernCard;
import com.fatura.ui.components.ModernComboBox;
import com.fatura.ui.components.ModernTextField;
import com.fatura.ui.components.VectorIcon;

import javax.swing.*;
import java.awt.*;
import java.util.Map;

public class BudgetLimitDialog extends JDialog {
    private boolean confirmed = false;
    private Category selectedCategory;
    private double selectedLimit;

    private final ModernComboBox<Category> cmbCategory;
    private final ModernTextField txtLimit;

    public BudgetLimitDialog(Frame owner, Map<Category, Double> currentLimits) {
        super(owner, "Kategori Bütçe Limiti Belirle", true);

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(24);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 16));

        // Top Row
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        topRow.setOpaque(false);
        topRow.add(new VectorIcon(VectorIcon.Type.BUDGET, 22, Theme.PRIMARY_BLUE));

        JLabel lblTitle = new JLabel("Kategori Bütçe Limiti Tanımla");
        lblTitle.setFont(Theme.FONT_SUBTITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        topRow.add(lblTitle);
        card.add(topRow, BorderLayout.NORTH);

        // Form Fields
        JPanel formGrid = new JPanel(new GridLayout(2, 2, 12, 12));
        formGrid.setOpaque(false);

        JLabel lblCat = new JLabel("Kategori:");
        lblCat.setFont(Theme.FONT_BODY_BOLD);
        lblCat.setForeground(Theme.TEXT_SECONDARY);
        formGrid.add(lblCat);

        cmbCategory = new ModernComboBox<>(Category.values());
        formGrid.add(cmbCategory);

        JLabel lblLim = new JLabel("Aylık Limit (₺):");
        lblLim.setFont(Theme.FONT_BODY_BOLD);
        lblLim.setForeground(Theme.TEXT_SECONDARY);
        formGrid.add(lblLim);

        txtLimit = new ModernTextField("Örn: 2000,00");
        txtLimit.addActionListener(e -> onSave());
        formGrid.add(txtLimit);

        cmbCategory.addActionListener(e -> {
            Category c = (Category) cmbCategory.getSelectedItem();
            if (c != null && currentLimits != null) {
                double val = currentLimits.getOrDefault(c, 0.0);
                txtLimit.setText(String.format(Theme.TR_LOCALE, "%.2f", val));
            }
        });

        if (currentLimits != null && cmbCategory.getSelectedItem() instanceof Category) {
            Category initCat = (Category) cmbCategory.getSelectedItem();
            txtLimit.setText(String.format(Theme.TR_LOCALE, "%.2f", currentLimits.getOrDefault(initCat, 0.0)));
        }

        card.add(formGrid, BorderLayout.CENTER);

        // Bottom buttons
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnRow.setOpaque(false);

        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        ModernButton btnSave = new ModernButton("Kaydet", ModernButton.Style.PRIMARY);
        btnSave.addActionListener(e -> onSave());

        btnRow.add(btnCancel);
        btnRow.add(btnSave);
        card.add(btnRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(460, 240);
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, () -> {
            confirmed = false;
            dispose();
        });
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    private void onSave() {
        try {
            double val = Bill.parseFlexibleAmount(txtLimit.getText());
            if (val < 0) {
                ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Tutar",
                        "Bütçe limiti sıfır veya pozitif olmalıdır.", ModernMessageDialog.Type.WARNING);
                return;
            }
            this.selectedCategory = (Category) cmbCategory.getSelectedItem();
            this.selectedLimit = val;
            this.confirmed = true;
            dispose();
        } catch (NumberFormatException ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Format Hatası",
                    "Lütfen geçerli bir sayı giriniz (Örn: 1500,00).", ModernMessageDialog.Type.ERROR);
        }
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public Category getSelectedCategory() {
        return selectedCategory;
    }

    public double getSelectedLimit() {
        return selectedLimit;
    }
}
