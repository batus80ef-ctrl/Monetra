package com.fatura.ui.dialog;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.Income;
import com.fatura.model.WalletAccount;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * First-run macOS Onboarding Wizard allowing users to either explore sample data
 * or clear demo records and configure their real monthly income & primary wallet in 30 seconds.
 */
public class WelcomeDialog extends JDialog {
    private final CsvRepository repository;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardHost = new JPanel(cardLayout);

    private ModernTextField txtIncome;
    private ModernTextField txtBankName;
    private ModernTextField txtBankBalance;
    private ModernTextField txtRentAmount;

    public WelcomeDialog(Frame owner, CsvRepository repository) {
        super(owner, "Monetra Kurulum Sihirbazı", true);
        this.repository = repository;

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard shell = new ModernCard(26);
        shell.setCornerRadius(18);
        shell.setCardBackground(Theme.MODAL_BG);
        shell.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 110));
        shell.setBorderWidth(1);
        shell.setLayout(new BorderLayout(0, 14));

        // Top Branding
        JPanel topBrand = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        topBrand.setOpaque(false);
        Image logoImg = AppIconFactory.createAppIcon(48);
        JComponent logoBadge = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                g.drawImage(logoImg, 0, 0, 48, 48, null);
            }
        };
        logoBadge.setPreferredSize(new Dimension(48, 48));
        topBrand.add(logoBadge);

        JPanel titleStack = new JPanel(new GridLayout(2, 1, 0, 2));
        titleStack.setOpaque(false);
        JLabel lblWelcome = new JLabel("Monetra'ya Hoş Geldiniz");
        lblWelcome.setFont(Theme.FONT_TITLE);
        lblWelcome.setForeground(Theme.TEXT_PRIMARY);
        JLabel lblSub = new JLabel("Kişisel Finans & Fatura İstihbaratı • Yerel, Hızlı ve Zero-Dependency");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        titleStack.add(lblWelcome);
        titleStack.add(lblSub);
        topBrand.add(titleStack);
        shell.add(topBrand, BorderLayout.NORTH);

        // Two-step CardHost: STEP_CHOICE and STEP_SETUP
        cardHost.setOpaque(false);
        cardHost.add(buildChoiceStep(), "CHOICE");
        cardHost.add(buildQuickSetupStep(), "SETUP");
        cardLayout.show(cardHost, "CHOICE");
        shell.add(cardHost, BorderLayout.CENTER);

        add(shell);
        setSize(590, 400);
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, this::finishWithDemo);
    }

    private JPanel buildChoiceStep() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setOpaque(false);

        JPanel optionsGrid = new JPanel(new GridLayout(1, 2, 14, 0));
        optionsGrid.setOpaque(false);

        // Option 1: Real Budget
        GlassCard realCard = new GlassCard(16);
        realCard.setCornerRadius(14);
        realCard.setHoverEnabled(true);
        realCard.setCardBorderColor(VisualKit.withAlpha(Theme.ACCENT_GREEN, 130));
        realCard.setLayout(new BorderLayout(0, 10));
        realCard.add(VectorIcons.createAccentBadge(VectorIcon.Type.WALLET, Theme.ACCENT_GREEN, 34), BorderLayout.NORTH);

        JPanel rTxt = new JPanel(new BorderLayout(0, 4));
        rTxt.setOpaque(false);
        JLabel rt = new JLabel("Kendi Gerçek Bütçemle Başla");
        rt.setFont(Theme.FONT_SUBTITLE);
        rt.setForeground(Theme.TEXT_PRIMARY);
        WrappedTextArea rd = new WrappedTextArea("Örnek demo verilerini temizler; 30 saniyede aylık gelirinizi, hesabınızı ve sabit giderinizi tanımlar.", 240);
        rd.setFont(Theme.FONT_SMALL);
        rd.setForeground(Theme.TEXT_SECONDARY);
        rTxt.add(rt, BorderLayout.NORTH);
        rTxt.add(rd, BorderLayout.CENTER);
        realCard.add(rTxt, BorderLayout.CENTER);

        ModernButton btnReal = new ModernButton("Kuruluma Başla", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnReal.addActionListener(e -> cardLayout.show(cardHost, "SETUP"));
        realCard.add(btnReal, BorderLayout.SOUTH);

        // Option 2: Explore Sample
        GlassCard demoCard = new GlassCard(16);
        demoCard.setCornerRadius(14);
        demoCard.setHoverEnabled(true);
        demoCard.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 130));
        demoCard.setLayout(new BorderLayout(0, 10));
        demoCard.add(VectorIcons.createAccentBadge(VectorIcon.Type.ANALYTICS, Theme.PRIMARY_BLUE, 34), BorderLayout.NORTH);

        JPanel dTxt = new JPanel(new BorderLayout(0, 4));
        dTxt.setOpaque(false);
        JLabel dt = new JLabel("Örnek Verilerle Keşfet");
        dt.setFont(Theme.FONT_SUBTITLE);
        dt.setForeground(Theme.TEXT_PRIMARY);
        WrappedTextArea dd = new WrappedTextArea("Hazır 5 aylık faturalar, gelir akışı, kWh/m³ anomalileri ve taksitlerle sistemi hemen test edin.", 240);
        dd.setFont(Theme.FONT_SMALL);
        dd.setForeground(Theme.TEXT_SECONDARY);
        dTxt.add(dt, BorderLayout.NORTH);
        dTxt.add(dd, BorderLayout.CENTER);
        demoCard.add(dTxt, BorderLayout.CENTER);

        ModernButton btnDemo = new ModernButton("Demo ile Aç", ModernButton.Style.PRIMARY, VectorIcon.Type.DASHBOARD);
        btnDemo.addActionListener(e -> finishWithDemo());
        demoCard.add(btnDemo, BorderLayout.SOUTH);

        optionsGrid.add(realCard);
        optionsGrid.add(demoCard);
        p.add(optionsGrid, BorderLayout.CENTER);

        JLabel hint = new JLabel("İstediğiniz zaman sol alttaki Ayarlar menüsünden tüm verileri sıfırlayabilir veya yedekten dönebilirsiniz.");
        hint.setFont(Theme.FONT_SMALL);
        hint.setForeground(Theme.TEXT_MUTED);
        p.add(hint, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildQuickSetupStep() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(5, 0, 5, 10);
        g.fill = GridBagConstraints.HORIZONTAL;

        txtIncome = new ModernTextField("Örn: 45000");
        txtBankName = new ModernTextField("Örn: Maaş Hesabım");
        txtBankName.setText("Ana Banka Hesabı");
        txtBankBalance = new ModernTextField("Örn: 25000");
        txtRentAmount = new ModernTextField("İsteğe bağlı (Örn: 15000)");

        addRow(grid, g, 0, "Aylık Net Gelir (₺):", txtIncome);
        addRow(grid, g, 1, "Ana Hesap Adı:", txtBankName);
        addRow(grid, g, 2, "Mevcut Hesap Bakiyesi (₺):", txtBankBalance);
        addRow(grid, g, 3, "Sabit Kira / Yurt Gideri (₺):", txtRentAmount);
        p.add(grid, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        ModernButton btnBack = new ModernButton("< Geri", ModernButton.Style.GHOST);
        btnBack.addActionListener(e -> cardLayout.show(cardHost, "CHOICE"));
        ModernButton btnFinish = new ModernButton("Temiz Çalışma Alanı Oluştur", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnFinish.addActionListener(e -> finishWithRealBudget());
        bottom.add(btnBack, BorderLayout.WEST);
        bottom.add(btnFinish, BorderLayout.EAST);
        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private void addRow(JPanel grid, GridBagConstraints g, int row, String label, JComponent comp) {
        g.gridy = row;
        g.gridx = 0; g.weightx = 0.44;
        JLabel l = new JLabel(label);
        l.setFont(Theme.FONT_BODY_BOLD);
        l.setForeground(Theme.TEXT_SECONDARY);
        grid.add(l, g);
        g.gridx = 1; g.weightx = 0.56;
        grid.add(comp, g);
    }

    private void finishWithDemo() {
        if (repository != null && repository.getConfig() != null) {
            repository.getConfig().setOnboardingDone(true);
        }
        dispose();
    }

    private void finishWithRealBudget() {
        double incomeVal = 0;
        double bankBalVal = 0;
        double rentVal = 0;
        try {
            if (!txtIncome.getText().trim().isEmpty()) incomeVal = Bill.parseFlexibleAmount(txtIncome.getText());
            if (!txtBankBalance.getText().trim().isEmpty()) bankBalVal = Bill.parseFlexibleAmount(txtBankBalance.getText());
            if (!txtRentAmount.getText().trim().isEmpty()) rentVal = Bill.parseFlexibleAmount(txtRentAmount.getText());
        } catch (Exception ex) {
            ModernMessageDialog.show((Frame) getOwner(), "Geçersiz Sayı", "Lütfen tutar alanlarına geçerli sayılar giriniz.", ModernMessageDialog.Type.WARNING);
            return;
        }

        if (repository != null) {
            repository.clearWorkspaceForFreshStart();
            // Clear initial sample accounts & set primary account
            for (WalletAccount acc : repository.getAccounts()) {
                repository.deleteAccount(acc.getId());
            }
            String bName = txtBankName.getText().trim().isEmpty() ? "Ana Banka Hesabı" : txtBankName.getText().trim();
            repository.saveAccount(new WalletAccount("HSP-ANA", bName, WalletAccount.TYPE_BANK, bankBalVal, 0));

            if (incomeVal > 0) {
                repository.saveIncome(new Income(null, YearMonth.now(), "Aylık Net Gelir", incomeVal, Income.STATUS_RECEIVED));
            }
            if (rentVal > 0) {
                repository.saveBill(new Bill(null, Category.KIRA, "Konut Kirası / Sabit Gider", rentVal,
                        LocalDate.now(), Bill.STATUS_PENDING, "İlk kurulumda tanımlanan sabit gider"));
            }
            if (repository.getConfig() != null) {
                repository.getConfig().setOnboardingDone(true);
            }
        }
        dispose();
    }

    public void showModal() {
        ModalSheetHelper.showDimmed(getOwner(), this);
    }
}
