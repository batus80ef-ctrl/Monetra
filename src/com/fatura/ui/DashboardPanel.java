package com.fatura.ui;

import com.fatura.analytics.Insight;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.components.*;
import com.fatura.ui.dialog.BillDialog;
import com.fatura.ui.dialog.IncomeDialog;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DashboardPanel extends JPanel {
    private final SmartAnalyzer analyzer;
    private final CsvRepository repository;
    private final Frame ownerFrame;

    private ModernComboBox<String> cmbPeriod;
    private final List<YearMonth> periodList = new ArrayList<>();
    private YearMonth selectedPeriod = null;
    private boolean updatingPeriods = false;

    private KpiCard kpiTotalSpent;
    private KpiCard kpiHighestCategory;
    private KpiCard kpiBudgetUsage;
    private KpiCard kpiPendingBills;

    private JLabel lblMonthlyIncomeVal;
    private JLabel lblNetCashVal;
    private JLabel lblSafeDailyVal;
    private JLabel lblRunwayVal;
    private JLabel lblTotalAssetsVal;
    private JLabel lblCardUsageVal;
    private ModernButton btnFxRates;
    private MacToggleSwitch toggleDiff;
    private Runnable onNavigateToInsights;

    private CustomChartPanel chartPanel;
    private JPanel alertBannerPanel;

    public DashboardPanel(SmartAnalyzer analyzer, CsvRepository repository, Frame ownerFrame) {
        this.analyzer = analyzer;
        this.repository = repository;
        this.ownerFrame = ownerFrame;

        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        initUI();
        initPeriods(null);
        refresh();
    }

    private void initUI() {
        // TOP: Header with Title, Period Selector, and Quick Add Button
        JPanel headerPanel = new JPanel(new BorderLayout(12, 0));
        headerPanel.setOpaque(false);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);

        JLabel lblTitle = new JLabel("Genel Bakış & Finansal Özet");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Aylık harcama grafikleri, KPI metrikleri ve anlık bütçe performansı.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);

        titleBlock.add(lblTitle);
        titleBlock.add(lblSub);
        headerPanel.add(titleBlock, BorderLayout.WEST);

        JPanel actionBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actionBox.setOpaque(false);

        cmbPeriod = new ModernComboBox<>();
        cmbPeriod.setPreferredSize(new Dimension(138, 36));
        cmbPeriod.setMinimumSize(new Dimension(130, 36));
        cmbPeriod.addActionListener(e -> onPeriodSelected());
        actionBox.add(cmbPeriod);

        ModernButton btnAddIncome = new ModernButton("+ Gelir", ModernButton.Style.SECONDARY, VectorIcon.Type.WALLET);
        btnAddIncome.addActionListener(e -> openIncomeDialog());
        actionBox.add(btnAddIncome);

        ModernButton btnQuickAdd = new ModernButton("Yeni Fatura", ModernButton.Style.PRIMARY, VectorIcon.Type.ADD);
        btnQuickAdd.addActionListener(e -> {
            BillDialog dialog = new BillDialog(ownerFrame, null, repository);
            dialog.showModal();
            if (dialog.isConfirmed() && dialog.getResultBill() != null) {
                BillDialog.persistBillAndSplit(repository, dialog);
                ToastManager.show(this, "Fatura Kaydedildi",
                        "'" + dialog.getResultBill().getTitle() + "' eklendi.",
                        ToastManager.ToastType.SUCCESS);
            }
        });
        actionBox.add(btnQuickAdd);

        headerPanel.add(actionBox, BorderLayout.EAST);
        add(headerPanel, BorderLayout.NORTH);

        // CENTER: ViewportWidthPanel guarantees zero horizontal overflow at any resolution
        ViewportWidthPanel contentContainer = new ViewportWidthPanel();
        contentContainer.setLayout(new BoxLayout(contentContainer, BoxLayout.Y_AXIS));

        // 1. KPI Cards Row (4 equal columns with generous 16px gaps)
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, 16, 0));
        kpiRow.setOpaque(false);
        kpiRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpiRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        kpiRow.setPreferredSize(new Dimension(0, 158));

        kpiTotalSpent = new KpiCard("Toplam Harcama", Theme.formatCurrency(0.0), "Seçili dönem toplamı", Theme.PRIMARY_BLUE, VectorIcon.Type.WALLET);
        kpiHighestCategory = new KpiCard("En Yüksek Kategori", "-", "En fazla harcanan kalem", Theme.ACCENT_PURPLE, VectorIcon.Type.ANALYTICS);
        kpiBudgetUsage = new KpiCard("Bütçe Kullanımı", Theme.formatPercent(0.0), "Aylık limit durumu", Theme.ACCENT_GREEN, VectorIcon.Type.BUDGET);
        kpiPendingBills = new KpiCard("Ödenmemiş Faturalar", "0 Fatura", "Bekleyen ödemeler", Theme.ACCENT_WARNING, VectorIcon.Type.CALENDAR);

        kpiRow.add(kpiTotalSpent);
        kpiRow.add(kpiHighestCategory);
        kpiRow.add(kpiBudgetUsage);
        kpiRow.add(kpiPendingBills);

        contentContainer.add(kpiRow);
        contentContainer.add(Box.createVerticalStrut(16));

        // 1b. Income, Net Cash Flow, Safe-to-Spend Daily, Runway, Wallet Assets & Credit Card 6 Elevated Pills
        JPanel cashflowStrip = new JPanel(new GridLayout(1, 6, 12, 0));
        cashflowStrip.setOpaque(false);
        cashflowStrip.setAlignmentX(Component.LEFT_ALIGNMENT);
        cashflowStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        cashflowStrip.setPreferredSize(new Dimension(0, 60));

        lblMonthlyIncomeVal = new JLabel(Theme.displayCurrency(0.0));
        lblNetCashVal = new JLabel(Theme.displayCurrency(0.0));
        lblSafeDailyVal = new JLabel(Theme.displayCurrency(0.0));
        lblRunwayVal = new JLabel("0,0 Ay");
        lblTotalAssetsVal = new JLabel(Theme.displayCurrency(0.0));
        lblCardUsageVal = new JLabel(Theme.displayCurrency(0.0));

        cashflowStrip.add(buildCashflowCell("Gelir", lblMonthlyIncomeVal, Theme.PRIMARY_BLUE, VectorIcon.Type.WALLET));
        cashflowStrip.add(buildCashflowCell("Net (%0,0)", lblNetCashVal, Theme.ACCENT_GREEN, VectorIcon.Type.SAVINGS));
        cashflowStrip.add(buildCashflowCell("Günlük Limit", lblSafeDailyVal, Theme.PRIMARY_BLUE, VectorIcon.Type.FORECAST));
        cashflowStrip.add(buildCashflowCell("Dayanma (Runway)", lblRunwayVal, Theme.ACCENT_GREEN, VectorIcon.Type.HEALTH));
        cashflowStrip.add(buildCashflowCell("Hesap Varlığı", lblTotalAssetsVal, Theme.ACCENT_GREEN, VectorIcon.Type.WALLET));
        cashflowStrip.add(buildCashflowCell("Kart Borcu", lblCardUsageVal, Theme.ACCENT_WARNING, VectorIcon.Type.CARD));

        contentContainer.add(cashflowStrip);
        contentContainer.add(Box.createVerticalStrut(16));

        // 2. Alert & Anomaly Notification Banner
        alertBannerPanel = new JPanel(new BorderLayout());
        alertBannerPanel.setOpaque(false);
        alertBannerPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        contentContainer.add(alertBannerPanel);
        contentContainer.add(Box.createVerticalStrut(16));

        // 2b. Subtle Charts Utility Strip (FX Ticker left + Karşılaştır toggle right, keeping main header minimal)
        JPanel subStrip = new JPanel(new BorderLayout());
        subStrip.setOpaque(false);
        subStrip.setAlignmentX(Component.LEFT_ALIGNMENT);
        subStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));

        btnFxRates = new ModernButton("USD ₺34,80 • EUR ₺37,40", ModernButton.Style.GHOST);
        btnFxRates.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
        btnFxRates.setForeground(Theme.TEXT_MUTED);
        btnFxRates.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));
        btnFxRates.addActionListener(e -> {
            btnFxRates.setText("Kur Güncelleniyor...");
            repository.getExchangeRateService().refreshAsync(() -> {
                repository.recalculateForeignCurrencyBills();
                refresh();
                ToastManager.show(this, "Kurlar Güncellendi",
                        repository.getExchangeRateService().getStatusLabel(),
                        ToastManager.ToastType.INFO);
            });
        });
        subStrip.add(btnFxRates, BorderLayout.WEST);

        toggleDiff = new MacToggleSwitch("Önceki Ayla Karşılaştır");
        toggleDiff.setToolTipText("Seçili dönemi bir önceki ayla (Diff Mode) karşılaştır (D)");
        toggleDiff.addActionListener(e -> {
            chartPanel.setDiffMode(toggleDiff.isSelected());
            refresh();
        });
        subStrip.add(toggleDiff, BorderLayout.EAST);

        contentContainer.add(subStrip);
        contentContainer.add(Box.createVerticalStrut(10));

        // 3. Charts Area (Donut Chart + Monthly Trend Bar Chart)
        chartPanel = new CustomChartPanel(analyzer);
        chartPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 330));
        chartPanel.setPreferredSize(new Dimension(0, 310));
        contentContainer.add(chartPanel);

        JScrollPane scrollPane = new JScrollPane(
                contentContainer,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);
    }

    private void initPeriods(YearMonth preferredSelection) {
        updatingPeriods = true;
        try {
            periodList.clear();
            cmbPeriod.removeAllItems();

            List<YearMonth> available = analyzer.getAvailableYearMonths();
            periodList.add(null);
            cmbPeriod.addItem("Tüm Aylar");

            for (YearMonth ym : available) {
                periodList.add(ym);
                String label = ym.format(SmartAnalyzer.MONTH_FULL_FORMATTER);
                cmbPeriod.addItem(label.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + label.substring(1));
            }

            if (preferredSelection != null && periodList.contains(preferredSelection)) {
                cmbPeriod.setSelectedIndex(periodList.indexOf(preferredSelection));
                selectedPeriod = preferredSelection;
            } else if (periodList.size() > 1) {
                cmbPeriod.setSelectedIndex(1);
                selectedPeriod = periodList.get(1);
            } else {
                cmbPeriod.setSelectedIndex(0);
                selectedPeriod = null;
            }
        } finally {
            updatingPeriods = false;
        }
    }

    private void onPeriodSelected() {
        if (updatingPeriods) return;
        int idx = cmbPeriod.getSelectedIndex();
        if (idx >= 0 && idx < periodList.size()) {
            selectedPeriod = periodList.get(idx);
            refresh();
        }
    }

    public void refresh() {
        if (analyzer == null) return;

        List<YearMonth> available = analyzer.getAvailableYearMonths();
        if (available.size() != periodList.size() - 1) {
            initPeriods(selectedPeriod);
        }

        // 1. KPI: Total Spending + Sparkline
        double totalSpent = analyzer.getSpendingForPeriod(selectedPeriod);
        kpiTotalSpent.setAnimatedCurrency(totalSpent);

        String periodSubtitle = (selectedPeriod != null)
                ? selectedPeriod.format(SmartAnalyzer.MONTH_FULL_FORMATTER) + " toplamı"
                : "Tüm ayların toplamı";
        kpiTotalSpent.setSubtitle(periodSubtitle);

        List<SmartAnalyzer.MonthlyBarStats> barStats = analyzer.getMonthlyBarStats(5, false);
        double[] totalSeries = new double[barStats.size()];
        for (int i = 0; i < barStats.size(); i++) {
            totalSeries[i] = barStats.get(i).total;
        }
        kpiTotalSpent.setSparkline(totalSeries, Theme.PRIMARY_BLUE);

        // 2. KPI: Highest Category + Category Vector Badge + Category Sparkline
        Map.Entry<Category, Double> highest = analyzer.getHighestExpenseCategoryForPeriod(selectedPeriod);
        if (highest.getValue() > 0) {
            Category topCat = highest.getKey();
            kpiHighestCategory.setValue(topCat.getDisplayName());
            kpiHighestCategory.setSubtitle(Theme.displayCurrency(highest.getValue()) + " harcandı");
            kpiHighestCategory.setCategoryBadge(topCat);

            YearMonth baseYm = analyzer.getCurrentYearMonth();
            double[] catSeries = new double[5];
            for (int i = 0; i < 5; i++) {
                YearMonth ym = baseYm.minusMonths(4 - i);
                catSeries[i] = analyzer.getCategorySpendingForPeriod(ym).getOrDefault(topCat, 0.0);
            }
            kpiHighestCategory.setSparkline(catSeries, CategoryStyle.colorFor(topCat));
        } else {
            kpiHighestCategory.setValue("Veri Yok");
            kpiHighestCategory.setSubtitle("Henüz harcama yok");
            kpiHighestCategory.setIconType(VectorIcon.Type.ANALYTICS);
            kpiHighestCategory.setSparkline(new double[]{0, 0, 0, 0, 0}, Theme.ACCENT_PURPLE);
        }

        // 3. KPI: Budget Usage (glowing multi-stop capsule + 80% tick)
        double usagePct = analyzer.getBudgetUsagePercentage(selectedPeriod);
        kpiBudgetUsage.setAnimatedPercent(usagePct);
        kpiBudgetUsage.setSubtitle("Toplam Limit: " + Theme.displayCurrency(analyzer.getTotalMonthlyBudget()));
        Color barColor = (usagePct > 100) ? Theme.ACCENT_DANGER : (usagePct >= 80 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        kpiBudgetUsage.setProgress(usagePct, barColor);

        // 4. KPI: Pending Bills + Pending Sparkline
        int pendingCount = analyzer.getPendingBillsCountForPeriod(selectedPeriod);
        double pendingTotal = analyzer.getPendingBillsTotalForPeriod(selectedPeriod);
        kpiPendingBills.setAnimatedCount(pendingCount, " Fatura");
        kpiPendingBills.setSubtitle("Bekleyen: " + Theme.displayCurrency(pendingTotal));
        YearMonth baseYm = analyzer.getCurrentYearMonth();
        double[] pendingSeries = new double[5];
        for (int i = 0; i < 5; i++) {
            YearMonth ym = baseYm.minusMonths(4 - i);
            pendingSeries[i] = analyzer.getPendingBillsTotalForPeriod(ym);
        }
        kpiPendingBills.setSparkline(pendingSeries, Theme.ACCENT_WARNING);

        // 5. Update Income / Net Cash Flow / Safe-to-Spend / Wallet Assets / Credit Card Strip & FX Capsule
        double income = analyzer.getIncomeForPeriod(selectedPeriod);
        double netCash = analyzer.getNetCashFlowForPeriod(selectedPeriod);
        double savingsRate = analyzer.getSavingsRateForPeriod(selectedPeriod);
        double safeDaily = analyzer.getSafeToSpendDaily(selectedPeriod);
        double bankAssets = analyzer.getTotalBankAndCashBalance();
        double cardUsed = analyzer.getTotalCreditCardUsed();
        double cardLimit = analyzer.getTotalCreditCardLimit();

        lblMonthlyIncomeVal.setText(Theme.displayCurrency(income));
        lblMonthlyIncomeVal.setForeground(Theme.PRIMARY_BLUE);

        lblNetCashVal.setText((netCash >= 0 && !Theme.isPrivacyMode() ? "+" : "") + Theme.displayCurrency(netCash));
        lblNetCashVal.setForeground(netCash >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);
        updateCashflowCellTitle(lblNetCashVal, "Net (" + Theme.formatPercent(savingsRate) + ")");

        lblSafeDailyVal.setText(Theme.displayCurrency(safeDaily));
        lblSafeDailyVal.setForeground(safeDaily > 0 ? Theme.PRIMARY_BLUE : Theme.ACCENT_DANGER);

        double runwayMonths = analyzer.getFinancialRunwayMonths(selectedPeriod);
        int runwayDays = analyzer.getFinancialRunwayDays(selectedPeriod);
        SmartAnalyzer.BudgetRuleBreakdown rule = analyzer.getBudgetRuleBreakdown(selectedPeriod);
        lblRunwayVal.setText(String.format(Theme.TR_LOCALE, "%.1f Ay (%d g)", runwayMonths, runwayDays));
        if (netCash >= 0) {
            updateCashflowCellTitle(lblRunwayVal, "Acil Rezerv (Runway)");
            lblRunwayVal.setForeground(runwayMonths >= 1.5 ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE);
            lblRunwayVal.setToolTipText(String.format(Theme.TR_LOCALE,
                    "Pozitif nakit akışı (+%s) mevcut. Hesap Varlığı / Aylık Gider = %.1f Ay (%d g) Acil Rezerv • 50/30/20 Dengesi: İhtiyaç %%%.0f | İstek %%%.0f | Tasarruf %%%.0f",
                    Theme.formatCurrency(netCash), runwayMonths, runwayDays, rule.needsPct, rule.wantsPct, rule.savingsPct));
        } else {
            updateCashflowCellTitle(lblRunwayVal, "Nakit Dayanma (Runway)");
            lblRunwayVal.setForeground(runwayMonths >= 2.0 ? Theme.ACCENT_WARNING : Theme.ACCENT_DANGER);
            lblRunwayVal.setToolTipText(String.format(Theme.TR_LOCALE,
                    "Negatif nakit akışı uyarısı: Hesap Varlığı mevcut gider hızında %.1f Ay (%d g) dayanır • 50/30/20 Dengesi: İhtiyaç %%%.0f | İstek %%%.0f | Tasarruf %%%.0f",
                    runwayMonths, runwayDays, rule.needsPct, rule.wantsPct, rule.savingsPct));
        }

        lblTotalAssetsVal.setText(Theme.displayCurrency(bankAssets));
        lblTotalAssetsVal.setForeground(bankAssets >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);

        lblCardUsageVal.setText(Theme.displayCurrency(cardUsed));
        lblCardUsageVal.setForeground(analyzer.getCreditCardUsagePercent() >= 80 ? Theme.ACCENT_DANGER : Theme.ACCENT_WARNING);
        if (cardLimit > 0) {
            updateCashflowCellTitle(lblCardUsageVal, "Kart (" + Theme.formatPercent(analyzer.getCreditCardUsagePercent()) + ")");
        }

        if (btnFxRates != null && repository.getExchangeRateService() != null) {
            com.fatura.storage.ExchangeRateService fx = repository.getExchangeRateService();
            btnFxRates.setText(String.format(Theme.TR_LOCALE, "USD ₺%.2f • EUR ₺%.2f",
                    fx.getUsdToTry(), fx.getEurToTry()));
            btnFxRates.setToolTipText(String.format(Theme.TR_LOCALE,
                    "Kur durumu: %s | Gram Altın: %.2f ₺ (Yenilemek için tıklayın)", fx.getStatusLabel(), fx.getGoldGramTry()));
        }

        // 6. Apply Karşılaştır (Diff Mode) KPI Delta Badges + Update Charts
        applyKpiDiffBadges(totalSpent, highest, usagePct, pendingCount);

        chartPanel.setDiffMode(toggleDiff != null && toggleDiff.isSelected());
        chartPanel.refreshForPeriod(selectedPeriod);

        // 7. Update Alert Banner
        updateAlertBanner();
    }

    public void setDiffMode(boolean enabled) {
        if (toggleDiff != null) {
            toggleDiff.setSelected(enabled);
        }
        chartPanel.setDiffMode(enabled);
        refresh();
    }

    public boolean isDiffMode() {
        return toggleDiff != null && toggleDiff.isSelected();
    }

    private void applyKpiDiffBadges(double totalSpent, Map.Entry<Category, Double> highest,
                                    double usagePct, int pendingCount) {
        if (!isDiffMode()) {
            kpiTotalSpent.setDiffBadge(null, null);
            kpiHighestCategory.setDiffBadge(null, null);
            kpiBudgetUsage.setDiffBadge(null, null);
            kpiPendingBills.setDiffBadge(null, null);
            return;
        }
        YearMonth activeYm = (selectedPeriod != null) ? selectedPeriod : analyzer.getCurrentYearMonth();
        YearMonth prevYm = activeYm.minusMonths(1);

        double prevTotal = analyzer.getSpendingForPeriod(prevYm);
        double dTotal = totalSpent - prevTotal;
        String tSign = dTotal >= 0 ? "+" : "-";
        String pctStr = prevTotal > 0 ? (" / " + Theme.formatSignedPercent((dTotal / prevTotal) * 100.0)) : "";
        kpiTotalSpent.setDiffBadge(tSign + Theme.displayCurrency(Math.abs(dTotal)).replace(" ₺", "₺") + pctStr,
                dTotal > 0 ? Theme.ACCENT_DANGER : Theme.ACCENT_GREEN);

        if (highest != null && highest.getValue() > 0) {
            double prevCat = analyzer.getCategorySpendingForPeriod(prevYm).getOrDefault(highest.getKey(), 0.0);
            double dCat = highest.getValue() - prevCat;
            kpiHighestCategory.setDiffBadge((dCat >= 0 ? "+" : "-") + Theme.displayCurrency(Math.abs(dCat)).replace(" ₺", "₺"),
                    dCat > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        } else {
            kpiHighestCategory.setDiffBadge(null, null);
        }

        double prevUsage = analyzer.getBudgetUsagePercentage(prevYm);
        double dUsage = usagePct - prevUsage;
        kpiBudgetUsage.setDiffBadge(Theme.formatSignedPercent(dUsage),
                dUsage > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);

        int prevPending = analyzer.getPendingBillsCountForPeriod(prevYm);
        int dPend = pendingCount - prevPending;
        kpiPendingBills.setDiffBadge((dPend >= 0 ? "+" : "") + dPend + " fatura",
                dPend > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
    }

    public void setOnNavigateToInsights(Runnable onNavigateToInsights) {
        this.onNavigateToInsights = onNavigateToInsights;
    }

    public CustomChartPanel getChartPanel() {
        return chartPanel;
    }

    public void openIncomeDialog() {
        IncomeDialog dlg = new IncomeDialog(ownerFrame, repository, selectedPeriod != null ? selectedPeriod : analyzer.getCurrentYearMonth());
        dlg.showModal();
    }

    private void updateCashflowCellTitle(JLabel valLabel, String newTitle) {
        Container p = valLabel.getParent();
        if (p != null && p.getComponentCount() > 0 && p.getComponent(0) instanceof JLabel) {
            ((JLabel) p.getComponent(0)).setText(newTitle);
        }
    }

    private JPanel buildCashflowCell(String title, JLabel valLabel, Color accent, VectorIcon.Type iconType) {
        GlassCard cell = new GlassCard(8);
        cell.setCornerRadius(12);
        cell.setHoverEnabled(true);
        cell.setBottomGlowColor(accent);
        cell.setLayout(new BorderLayout(8, 0));
        cell.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));

        JPanel iconWrap = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 5));
        iconWrap.setOpaque(false);
        iconWrap.add(VectorIcons.createAccentBadge(iconType, accent, 24));
        cell.add(iconWrap, BorderLayout.WEST);

        JPanel mid = new JPanel(new GridLayout(2, 1, 0, 1));
        mid.setOpaque(false);
        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        lblTitle.setForeground(Theme.TEXT_SECONDARY);
        valLabel.setFont(Theme.FONT_BODY_BOLD);
        valLabel.setHorizontalAlignment(SwingConstants.LEFT);
        mid.add(lblTitle);
        mid.add(valLabel);
        cell.add(mid, BorderLayout.CENTER);
        return cell;
    }

    private void updateAlertBanner() {
        alertBannerPanel.removeAll();
        List<Insight> insights = analyzer.generateInsightsForPeriod(selectedPeriod);

        List<Insight> alertQueue = new ArrayList<>();
        for (Insight ins : insights) {
            if (ins.getSeverity() == Insight.Severity.DANGER || ins.getSeverity() == Insight.Severity.WARNING) {
                alertQueue.add(ins);
            }
        }
        double shortfall = analyzer.getCashShortfallForPeriod(selectedPeriod);
        if (shortfall > 0.01) {
            alertQueue.add(0, new Insight(
                    Insight.Type.BUDGET_EXCEEDED,
                    Insight.Severity.DANGER,
                    "Nakit Açığı Uyarısı (Cash-Flow Runway): " + Theme.displayCurrency(shortfall) + " Eksik",
                    "Yaklaşan ödenmemiş faturalar için vadesiz banka ve nakit hesaplarınızda "
                            + Theme.displayCurrency(shortfall) + " eksik kalıyor. Vade çakışmalarını önlemek için ek gelir aktarın veya kredi kartı planlaması yapın.",
                    null
            ));
        }

        Insight critical = alertQueue.isEmpty() ? null : alertQueue.get(0);

        if (critical != null) {
            ModernCard banner = new ModernCard(12);
            banner.setCornerRadius(16);
            banner.setHoverEnabled(true);
            banner.setCardBorderColor(Theme.getSeverityBorder(critical.getSeverity()));
            banner.setBorderWidth(1);
            banner.setCardBackground(Theme.getSeverityBgTint(critical.getSeverity()));
            banner.setBottomGlowColor(critical.getSeverity().getAccentColor());
            banner.setLayout(new BorderLayout(12, 0));

            VectorIcon.Type iconType = (critical.getSeverity() == Insight.Severity.DANGER) ? VectorIcon.Type.DANGER : VectorIcon.Type.WARNING;
            JPanel iconBox = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 2));
            iconBox.setOpaque(false);
            iconBox.add(VectorIcons.createAccentBadge(iconType, critical.getSeverity().getAccentColor(), 28));
            banner.add(iconBox, BorderLayout.WEST);

            JPanel textBlock = new JPanel(new BorderLayout(0, 4));
            textBlock.setOpaque(false);

            JPanel headerRow = new JPanel(new BorderLayout(8, 0));
            headerRow.setOpaque(false);

            JLabel title = new JLabel(critical.getTitle());
            title.setFont(Theme.FONT_BODY_BOLD);
            title.setForeground(critical.getSeverity().getAccentColor());
            headerRow.add(title, BorderLayout.WEST);

            int extraAlerts = Math.max(0, alertQueue.size() - 1);
            if (extraAlerts > 0) {
                ModernButton btnMore = new ModernButton("+" + extraAlerts + " uyarı daha → Akıllı Analiz", ModernButton.Style.GHOST);
                btnMore.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
                btnMore.setForeground(Theme.PRIMARY_BLUE);
                btnMore.setBorder(BorderFactory.createEmptyBorder(2, 10, 2, 10));
                btnMore.addActionListener(e -> {
                    if (onNavigateToInsights != null) {
                        onNavigateToInsights.run();
                    }
                });
                headerRow.add(btnMore, BorderLayout.EAST);
            }
            textBlock.add(headerRow, BorderLayout.NORTH);

            WrappedTextArea msgArea = new WrappedTextArea(critical.getMessage(), 920);
            msgArea.setFont(Theme.FONT_SMALL);
            msgArea.setForeground(Theme.TEXT_PRIMARY);
            textBlock.add(msgArea, BorderLayout.CENTER);

            banner.add(textBlock, BorderLayout.CENTER);

            alertBannerPanel.add(banner, BorderLayout.CENTER);
            alertBannerPanel.setVisible(true);
        } else {
            alertBannerPanel.setVisible(false);
        }
        alertBannerPanel.revalidate();
        alertBannerPanel.repaint();
    }
}
