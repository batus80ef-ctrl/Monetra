package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * macOS-styled undecorated Modal Sheet for adding/editing bills,
 * complete with 16px rounded corners, 1px glass border, ESC close,
 * quick vendor chips, and date shortcut buttons.
 */
public class BillDialog extends JDialog {
    private final ModernComboBox<Category> cmbCategory;
    private final ModernTextField txtTitle;
    private final ModernTextField txtAmount;
    private final ModernTextField txtDueDate;
    private final ModernComboBox<String> cmbStatus;
    private final ModernTextField txtDescription;

    private boolean confirmed = false;
    private Bill resultBill;

    public BillDialog(Frame owner, Bill existingBill) {
        super(owner, existingBill == null ? "Yeni Fatura Ekle" : "Fatura Bilgilerini Düzenle", true);
        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(24);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 14));

        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(0, 4));
        headerPanel.setOpaque(false);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(new VectorIcon(existingBill == null ? VectorIcon.Type.BILLS : VectorIcon.Type.EDIT, 22, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel(existingBill == null ? "Yeni Fatura Kaydı" : "Faturayı Güncelle");
        titleLabel.setFont(Theme.FONT_TITLE);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(titleLabel);

        JLabel subtitleLabel = new JLabel("Sık kullanılan kurum çiplerinden birini seçebilir veya tüm bilgileri elle doldurabilirsiniz.");
        subtitleLabel.setFont(Theme.FONT_SMALL);
        subtitleLabel.setForeground(Theme.TEXT_MUTED);

        headerPanel.add(titleRow, BorderLayout.NORTH);
        headerPanel.add(subtitleLabel, BorderLayout.SOUTH);
        card.add(headerPanel, BorderLayout.NORTH);

        // Center Wrapper: Quick Vendor Chips + Form Fields + Date Shortcuts
        JPanel centerStack = new JPanel();
        centerStack.setOpaque(false);
        centerStack.setLayout(new BoxLayout(centerStack, BoxLayout.Y_AXIS));

        // Quick Vendor Chips
        JPanel chipsContainer = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        chipsContainer.setOpaque(false);
        chipsContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chipsContainer.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));

        // Form Fields (created first so chips can fill them)
        cmbCategory = new ModernComboBox<>(Category.values());
        txtTitle = new ModernTextField("Örn: CK Boğaziçi Elektrik");
        txtAmount = new ModernTextField("Örn: 1250,50");
        txtDueDate = new ModernTextField("Örn: " + LocalDate.now().format(Bill.DATE_FORMATTER));
        cmbStatus = new ModernComboBox<>(new String[]{Bill.STATUS_PENDING, Bill.STATUS_PAID});
        txtDescription = new ModernTextField("Örn: Kasım ayı klima tüketimi");

        chipsContainer.add(createVendorChip("CK Boğaziçi Elektrik", Category.ELEKTRIK));
        chipsContainer.add(createVendorChip("İSKİ", Category.SU));
        chipsContainer.add(createVendorChip("İGDAŞ", Category.DOGALGAZ));
        chipsContainer.add(createVendorChip("TurkNet", Category.INTERNET));
        chipsContainer.add(createVendorChip("Turkcell", Category.TELEFON));
        chipsContainer.add(createVendorChip("Konut Kirası", Category.KIRA));

        centerStack.add(chipsContainer);

        // Form Grid
        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setOpaque(false);
        formGrid.setAlignmentX(Component.LEFT_ALIGNMENT);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 0, 5, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        addFormRow(formGrid, gbc, 0, "Kategori:", cmbCategory);
        addFormRow(formGrid, gbc, 1, "Fatura Başlığı / Kurum:", txtTitle);
        addFormRow(formGrid, gbc, 2, "Fatura Tutarı (₺):", txtAmount);

        // Date field + shortcut buttons stacked neatly
        JPanel dateCol = new JPanel(new BorderLayout(0, 6));
        dateCol.setOpaque(false);
        dateCol.add(txtDueDate, BorderLayout.CENTER);

        JPanel dateShortcuts = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        dateShortcuts.setOpaque(false);
        dateShortcuts.add(createDateShortcutChip("Bugün", () -> LocalDate.now()));
        dateShortcuts.add(createDateShortcutChip("Ayın 15'i", () -> {
            LocalDate now = LocalDate.now();
            return LocalDate.of(now.getYear(), now.getMonth(), 15);
        }));
        dateShortcuts.add(createDateShortcutChip("Ay Sonu", () -> YearMonth.now().atEndOfMonth()));
        dateCol.add(dateShortcuts, BorderLayout.SOUTH);

        addFormRow(formGrid, gbc, 3, "Son Ödeme Tarihi (YYYY-AA-GG):", dateCol);
        addFormRow(formGrid, gbc, 4, "Ödeme Durumu:", cmbStatus);
        addFormRow(formGrid, gbc, 5, "Açıklama / Not:", txtDescription);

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

        ModernButton btnSave = new ModernButton("Kaydet", ModernButton.Style.PRIMARY);
        btnSave.addActionListener(e -> validateAndSave(existingBill));

        actions.add(btnCancel);
        actions.add(btnSave);
        buttonRow.add(actions, BorderLayout.EAST);
        card.add(buttonRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(580, 520);
        setLocationRelativeTo(owner);

        // Fill existing data if editing
        if (existingBill != null) {
            cmbCategory.setSelectedItem(existingBill.getCategory());
            txtTitle.setText(existingBill.getTitle());
            txtAmount.setText(String.format(Theme.TR_LOCALE, "%.2f", existingBill.getAmount()));
            txtDueDate.setText(existingBill.getFormattedDueDate());
            cmbStatus.setSelectedItem(existingBill.getStatus());
            txtDescription.setText(existingBill.getDescription());
        } else {
            txtDueDate.setText(LocalDate.now().format(Bill.DATE_FORMATTER));
        }

        ModalSheetHelper.installEscapeClose(this, () -> {
            confirmed = false;
            dispose();
        });
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    private void addFormRow(JPanel grid, GridBagConstraints gbc, int row, String labelText, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        gbc.weightx = 0.42;
        JLabel label = new JLabel(labelText);
        label.setFont(Theme.FONT_BODY_BOLD);
        label.setForeground(Theme.TEXT_SECONDARY);
        grid.add(label, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.58;
        grid.add(field, gbc);
    }

    private JPanel createVendorChip(String vendorName, Category category) {
        return createClickableChip(vendorName, category.getColor(), () -> {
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
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g.create();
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

        double amount;
        try {
            amount = Bill.parseFlexibleAmount(txtAmount.getText());
            if (amount <= 0) {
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
            showError("Lütfen tarihi 'YYYY-AA-GG' biçiminde giriniz (Örn: 2026-11-25).");
            txtDueDate.requestFocus();
            return;
        }

        Category category = (Category) cmbCategory.getSelectedItem();
        String status = (String) cmbStatus.getSelectedItem();
        String desc = txtDescription.getText().trim();

        String id = (existingBill != null) ? existingBill.getId() : null;
        resultBill = new Bill(id, category, title, amount, dueDate, status, desc);
        confirmed = true;
        dispose();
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
}
