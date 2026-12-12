package com.fatura.ui.dialog;

import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * macOS Modal Sheet for Credit Card statement payments with Full (100%) vs Minimum/Partial (20%-99%)
 * payment simulator showing estimated monthly contractual interest + KKDF/BSMV tax burden.
 */
public class CreditCardPayDialog extends JDialog {
    private static final double MONTHLY_EFFECTIVE_INTEREST_RATE = 0.05525; // %4,25 akdi faiz + %30 KKDF/BSMV

    private final WalletAccount cardAccount;
    private final CsvRepository repository;
    private final List<WalletAccount> sourceAccounts = new ArrayList<>();
    private final ModernComboBox<String> cmbSource = new ModernComboBox<>();
    private final JSlider sldPayPct;
    private final JLabel lblPctBadge = new JLabel("%100");
    private final JLabel lblPayAmt = new JLabel();
    private final JLabel lblRemainDebt = new JLabel();
    private final JLabel lblInterestCost = new JLabel();

    private double paidAmountResult = 0.0;

    public CreditCardPayDialog(Window owner, WalletAccount cardAccount, CsvRepository repository) {
        super(owner, "Kart Ekstresi Ödeme & Asgari Simülatör", ModalityType.APPLICATION_MODAL);
        this.cardAccount = cardAccount;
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

        // Header
        JPanel header = new JPanel(new BorderLayout(0, 3));
        header.setOpaque(false);
        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.add(VectorIcons.createAccentBadge(VectorIcon.Type.CARD, Theme.ACCENT_WARNING, 28));
        JLabel lblTitle = new JLabel(cardAccount.getName() + " — Ekstre Ödeme");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        titleRow.add(lblTitle);

        JLabel lblSub = new JLabel("Güncel Dönem Borcu: " + Theme.displayCurrency(cardAccount.getCardUsedAmount())
                + " • Kesime " + cardAccount.getDaysUntilStatementCutoff(java.time.LocalDate.now()) + " gün kaldı");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        header.add(titleRow, BorderLayout.NORTH);
        header.add(lblSub, BorderLayout.SOUTH);
        shell.add(header, BorderLayout.NORTH);

        // Body
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));

        for (WalletAccount acc : repository.getAccounts()) {
            if (!acc.isCreditCard()) {
                sourceAccounts.add(acc);
                cmbSource.addItem(acc.getName() + " (" + Theme.displayCurrency(acc.getBalance()) + ")");
            }
        }

        JPanel srcRow = new JPanel(new BorderLayout(10, 0));
        srcRow.setOpaque(false);
        srcRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lSrc = new JLabel("Ödeme Yapılacak Hesap:");
        lSrc.setFont(Theme.FONT_BODY_BOLD);
        lSrc.setForeground(Theme.TEXT_SECONDARY);
        srcRow.add(lSrc, BorderLayout.WEST);
        srcRow.add(cmbSource, BorderLayout.CENTER);
        body.add(srcRow);
        body.add(Box.createVerticalStrut(12));

        // Preset ratio pills
        JPanel presetRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        presetRow.setOpaque(false);
        presetRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        sldPayPct = new JSlider(20, 100, 100);
        sldPayPct.setOpaque(false);
        sldPayPct.setFocusable(false);
        sldPayPct.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sldPayPct.setUI(new SavingsSimulatorPanel.MacSliderUI(sldPayPct, Theme.ACCENT_WARNING));
        sldPayPct.addChangeListener(e -> recalculate());

        int[] presets = {20, 30, 40, 100};
        String[] presetLabels = {"%20 Asgari", "%30 Kısmi", "%40 Kısmi", "%100 Tamamı"};
        for (int i = 0; i < presets.length; i++) {
            final int pct = presets[i];
            ModernButton b = new ModernButton(presetLabels[i],
                    pct == 100 ? ModernButton.Style.SUCCESS : ModernButton.Style.SECONDARY);
            b.setFont(Theme.FONT_SMALL_BOLD);
            b.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
            b.addActionListener(e -> sldPayPct.setValue(pct));
            presetRow.add(b);
        }
        body.add(presetRow);
        body.add(Box.createVerticalStrut(10));

        JPanel sliderRow = new JPanel(new BorderLayout(10, 0));
        sliderRow.setOpaque(false);
        sliderRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblPctBadge.setFont(Theme.FONT_HEADER);
        lblPctBadge.setForeground(Theme.PRIMARY_BLUE);
        lblPctBadge.setPreferredSize(new Dimension(56, 28));
        sliderRow.add(sldPayPct, BorderLayout.CENTER);
        sliderRow.add(lblPctBadge, BorderLayout.EAST);
        body.add(sliderRow);
        body.add(Box.createVerticalStrut(12));

        // Live Simulation Output Card
        GlassCard simCard = new GlassCard(12);
        simCard.setCornerRadius(14);
        simCard.setCardBackground(new Color(0x0B, 0x11, 0x20));
        simCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        simCard.setLayout(new GridLayout(1, 3, 10, 0));

        lblPayAmt.setFont(Theme.FONT_HEADER);
        lblPayAmt.setForeground(Theme.ACCENT_GREEN);
        lblRemainDebt.setFont(Theme.FONT_HEADER);
        lblRemainDebt.setForeground(Theme.TEXT_PRIMARY);
        lblInterestCost.setFont(Theme.FONT_HEADER);
        lblInterestCost.setForeground(Theme.ACCENT_WARNING);

        simCard.add(buildMetricBox("Ödenecek Tutar", lblPayAmt));
        simCard.add(buildMetricBox("Kalan Devreden Borç", lblRemainDebt));
        simCard.add(buildMetricBox("Aylık Faiz + Vergi Yükü", lblInterestCost));
        body.add(simCard);

        shell.add(body, BorderLayout.CENTER);

        // Footer
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel lHint = new JLabel("Tam ödeme yapıldığında 0 ₺ faiz yansır • Ctrl+Z ile geri alınabilir");
        lHint.setFont(Theme.FONT_SMALL);
        lHint.setForeground(Theme.TEXT_MUTED);
        footer.add(lHint, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> dispose());
        ModernButton btnConfirm = new ModernButton("Ödemeyi Onayla", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnConfirm.setEnabled(!sourceAccounts.isEmpty());
        btnConfirm.addActionListener(e -> confirmPayment());
        btns.add(btnCancel);
        btns.add(btnConfirm);
        footer.add(btns, BorderLayout.EAST);
        shell.add(footer, BorderLayout.SOUTH);

        add(shell);
        setSize(620, 360);
        setLocationRelativeTo(owner);
        recalculate();
        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    private JPanel buildMetricBox(String label, JLabel valueLabel) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 2));
        p.setOpaque(false);
        JLabel l1 = new JLabel(label);
        l1.setFont(Theme.FONT_SMALL_BOLD);
        l1.setForeground(Theme.TEXT_MUTED);
        p.add(l1);
        p.add(valueLabel);
        return p;
    }

    private void recalculate() {
        double totalDebt = cardAccount.getCardUsedAmount();
        int pct = sldPayPct.getValue();
        double pay = (pct == 100) ? totalDebt : Math.round(totalDebt * (pct / 100.0) * 100.0) / 100.0;
        double remaining = Math.max(0.0, totalDebt - pay);
        double interestCost = (pct == 100 || remaining < 0.01) ? 0.0 : remaining * MONTHLY_EFFECTIVE_INTEREST_RATE;

        lblPctBadge.setText("%" + pct);
        lblPctBadge.setForeground(pct == 100 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
        lblPayAmt.setText(Theme.displayCurrency(pay));
        lblRemainDebt.setText(Theme.displayCurrency(remaining));
        lblRemainDebt.setForeground(remaining > 0.01 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        lblInterestCost.setText(Theme.displayCurrency(interestCost));
        lblInterestCost.setForeground(interestCost > 0.01 ? Theme.ACCENT_DANGER : Theme.ACCENT_GREEN);
    }

    private void confirmPayment() {
        int idx = cmbSource.getSelectedIndex();
        if (idx < 0 || idx >= sourceAccounts.size()) return;
        WalletAccount bank = sourceAccounts.get(idx);

        double totalDebt = cardAccount.getCardUsedAmount();
        int pct = sldPayPct.getValue();
        double pay = (pct == 100) ? totalDebt : Math.round(totalDebt * (pct / 100.0) * 100.0) / 100.0;

        paidAmountResult = repository.payCreditCardStatement(cardAccount.getId(), bank.getId(), pay);
        dispose();
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }

    public double getPaidAmountResult() {
        return paidAmountResult;
    }
}
