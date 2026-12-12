package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.Subscription;
import com.fatura.storage.CsvRepository;
import com.fatura.storage.ExchangeRateService;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.List;

/**
 * macOS Modal Sheet for managing recurring subscriptions & installment trackers (3/6)
 * with multi-currency (TRY / USD / EUR) support.
 */
public class SubscriptionManagerDialog extends JDialog {
    private final CsvRepository repository;
    private final ModernTextField txtTargetMonth;
    private final JPanel subListPanel;

    private final ModernComboBox<Category> cmbCat;
    private final ModernTextField txtTitle;
    private final ModernTextField txtAmount;
    private final ModernComboBox<String> cmbCurrency;
    private final ModernTextField txtDay;
    private final ModernTextField txtInstallments;

    private int generatedCount = 0;

    public SubscriptionManagerDialog(Frame owner, CsvRepository repository, YearMonth suggestedMonth) {
        super(owner, "Abonelik & Sabit Ödeme Yöneticisi", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(22);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 12));

        // Header
        JPanel header = new JPanel(new BorderLayout(0, 3));
        header.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(new VectorIcon(VectorIcon.Type.COPY, 22, Theme.PRIMARY_BLUE));
        JLabel lblTitle = new JLabel("Abonelik & Sabit Ödeme Yöneticisi");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(lblTitle);

        JLabel lblSub = new JLabel("TL / USD / EUR abonelikleri ve taksit sayaçlarını (Örn: 3/6) yönetin, hedef aya aktarın.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);
        header.add(titleRow, BorderLayout.NORTH);
        header.add(lblSub, BorderLayout.SOUTH);
        card.add(header, BorderLayout.NORTH);

        // Center
        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);

        // Quick Add Subscription Strip
        GlassCard addStrip = new GlassCard(10);
        addStrip.setCornerRadius(12);
        addStrip.setCardBackground(new Color(0x0B, 0x13, 0x24));
        addStrip.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        cmbCat = new ModernComboBox<>(Category.values());
        cmbCat.setPreferredSize(new Dimension(108, 32));
        txtTitle = new ModernTextField("Abonelik Adı");
        txtAmount = new ModernTextField("Tutar");
        cmbCurrency = new ModernComboBox<>(ExchangeRateService.SUPPORTED_CURRENCIES);
        cmbCurrency.setPreferredSize(new Dimension(76, 32));
        txtDay = new ModernTextField("Gün");
        txtDay.setText("15");
        txtInstallments = new ModernTextField("Taksit (0)");
        txtInstallments.setText("0");
        ModernButton btnAddSub = new ModernButton("Ekle", ModernButton.Style.SECONDARY, VectorIcon.Type.ADD);
        btnAddSub.addActionListener(e -> onAddSubscription());

        g.gridx = 0; g.gridy = 0; g.weightx = 0.16; addStrip.add(cmbCat, g);
        g.gridx = 1; g.weightx = 0.28; addStrip.add(txtTitle, g);
        g.gridx = 2; g.weightx = 0.14; addStrip.add(txtAmount, g);
        g.gridx = 3; g.weightx = 0.10; addStrip.add(cmbCurrency, g);
        g.gridx = 4; g.weightx = 0.09; addStrip.add(txtDay, g);
        g.gridx = 5; g.weightx = 0.13; addStrip.add(txtInstallments, g);
        g.gridx = 6; g.weightx = 0.0;  addStrip.add(btnAddSub, g);

        center.add(addStrip, BorderLayout.NORTH);

        subListPanel = new JPanel();
        subListPanel.setOpaque(false);
        subListPanel.setLayout(new BoxLayout(subListPanel, BoxLayout.Y_AXIS));

        JScrollPane scroll = new JScrollPane(subListPanel);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        center.add(scroll, BorderLayout.CENTER);

        card.add(center, BorderLayout.CENTER);

        // Bottom: Target Month Copy Action + Close
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        ));

        JPanel copyBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        copyBox.setOpaque(false);
        JLabel lblTarget = new JLabel("Hedef Ay (YYYY-AA):");
        lblTarget.setFont(Theme.FONT_BODY_BOLD);
        lblTarget.setForeground(Theme.TEXT_SECONDARY);
        txtTargetMonth = new ModernTextField("YYYY-AA");
        txtTargetMonth.setPreferredSize(new Dimension(110, 34));
        txtTargetMonth.setText((suggestedMonth != null ? suggestedMonth : YearMonth.now().plusMonths(1)).toString());

        ModernButton btnApply = new ModernButton("Seçili Aya Faturaları Üret", ModernButton.Style.PRIMARY, VectorIcon.Type.COPY);
        btnApply.addActionListener(e -> onApplyToMonth());

        copyBox.add(lblTarget);
        copyBox.add(txtTargetMonth);
        copyBox.add(btnApply);
        footer.add(copyBox, BorderLayout.WEST);

        ModernButton btnClose = new ModernButton("Kapat", ModernButton.Style.GHOST);
        btnClose.addActionListener(e -> dispose());
        footer.add(btnClose, BorderLayout.EAST);

        card.add(footer, BorderLayout.SOUTH);

        add(card);
        setSize(760, 520);
        setLocationRelativeTo(owner);

        refreshList();
        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    private void onAddSubscription() {
        String title = txtTitle.getText().trim();
        if (title.isEmpty()) {
            ModernMessageDialog.show((Frame) getOwner(), "Eksik Bilgi", "Lütfen abonelik veya taksit adını giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }
        double amt;
        int day;
        int totalInst;
        try {
            amt = Bill.parseFlexibleAmount(txtAmount.getText());
            day = Integer.parseInt(txtDay.getText().trim());
            totalInst = Integer.parseInt(txtInstallments.getText().trim());
            if (amt <= 0 || day < 1 || day > 31 || totalInst < 0) throw new IllegalArgumentException();
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Hatalı Değer", "Tutar, gün (1-31) ve taksit sayısı geçerli olmalıdır.", ModernMessageDialog.Type.WARNING);
            return;
        }

        String curr = (String) cmbCurrency.getSelectedItem();
        Subscription sub = new Subscription(null, (Category) cmbCat.getSelectedItem(), title, amt, day, Bill.PAYMENT_AUTO, true, 0, totalInst, curr);
        repository.saveSubscription(sub);
        txtTitle.setText("");
        txtAmount.setText("");
        refreshList();
        if (getOwner() != null) {
            ToastManager.show(getOwner(), "Abonelik Kaydedildi", title + " listeye eklendi.", ToastManager.ToastType.SUCCESS);
        }
    }

    private void onApplyToMonth() {
        YearMonth target;
        try {
            target = YearMonth.parse(txtTargetMonth.getText().trim());
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Ay", "Hedef ayı 'YYYY-AA' biçiminde giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }

        int count = repository.applySubscriptionsToMonth(target);
        if (count == 0) {
            count = repository.copyFixedBillsToMonth(target);
        }
        generatedCount = count;
        refreshList();
        if (getOwner() != null) {
            if (count > 0) {
                ToastManager.show(getOwner(), "Faturalar Oluşturuldu", target + " dönemine " + count + " fatura eklendi.", ToastManager.ToastType.SUCCESS);
            } else {
                ToastManager.show(getOwner(), "Kopyalanacak Kayıt Yok", "Seçili dönemde abonelik faturaları zaten mevcut.", ToastManager.ToastType.INFO);
            }
        }
    }

    private void refreshList() {
        subListPanel.removeAll();
        List<Subscription> subs = repository.getSubscriptions();
        ExchangeRateService fx = repository.getExchangeRateService();
        for (Subscription sub : subs) {
            GlassCard rowCard = new GlassCard(10);
            rowCard.setCornerRadius(12);
            rowCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
            rowCard.setLayout(new BorderLayout(10, 0));

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
            left.setOpaque(false);
            left.add(VectorIcons.createCategoryBadge(sub.getCategory(), 24));

            JPanel txt = new JPanel(new GridLayout(2, 1, 0, 1));
            txt.setOpaque(false);
            JLabel lName = new JLabel(sub.getTitle() + "  •  Her ayın " + sub.getDayOfMonth() + ". günü");
            lName.setFont(Theme.FONT_BODY_BOLD);
            lName.setForeground(sub.isActive() ? Theme.TEXT_PRIMARY : Theme.TEXT_MUTED);

            JLabel lMeta = new JLabel(sub.getInstallmentLabel() + "  •  " + sub.getPaymentMethod());
            lMeta.setFont(Theme.FONT_SMALL);
            lMeta.setForeground(Theme.TEXT_SECONDARY);
            txt.add(lName);
            txt.add(lMeta);
            left.add(txt);
            rowCard.add(left, BorderLayout.WEST);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
            right.setOpaque(false);

            String amtText = ExchangeRateService.CURRENCY_TRY.equals(sub.getCurrency())
                    ? Theme.formatCurrency(sub.getAmount())
                    : String.format(Theme.TR_LOCALE, "%s%.2f (%s)",
                    ExchangeRateService.getSymbol(sub.getCurrency()), sub.getAmount(),
                    Theme.formatCurrency(sub.getTryAmount(fx)));
            JLabel lAmt = new JLabel(amtText);
            lAmt.setFont(Theme.FONT_BODY_BOLD);
            lAmt.setForeground(Theme.PRIMARY_BLUE);

            ModernButton btnToggle = new ModernButton(sub.isActive() ? "Aktif" : "Pasif",
                    sub.isActive() ? ModernButton.Style.SUCCESS : ModernButton.Style.GHOST);
            btnToggle.setFont(Theme.FONT_SMALL_BOLD);
            btnToggle.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            btnToggle.addActionListener(e -> {
                sub.setActive(!sub.isActive());
                repository.saveSubscription(sub);
                refreshList();
            });

            ModernButton btnDel = new ModernButton("Sil", ModernButton.Style.GHOST, VectorIcon.Type.TRASH);
            btnDel.setFont(Theme.FONT_SMALL_BOLD);
            btnDel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            btnDel.addActionListener(e -> {
                repository.deleteSubscription(sub.getId());
                refreshList();
            });

            right.add(lAmt);
            right.add(btnToggle);
            right.add(btnDel);
            rowCard.add(right, BorderLayout.EAST);

            subListPanel.add(rowCard);
            subListPanel.add(Box.createVerticalStrut(6));
        }
        subListPanel.revalidate();
        subListPanel.repaint();
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    public int getGeneratedCount() {
        return generatedCount;
    }
}
