package com.fatura.ui;

import com.fatura.analytics.DebtPayoffOptimizer;
import com.fatura.analytics.Insight;
import com.fatura.analytics.KnapsackBudgetOptimizer;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.model.SavingsGoal;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.components.*;
import com.fatura.ui.dialog.ModalSheetHelper;
import com.fatura.ui.dialog.ModernMessageDialog;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.GeneralPath;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

public class SmartInsightsPanel extends JPanel {
    private final SmartAnalyzer analyzer;
    private final ViewportWidthPanel contentList;
    private final JScrollPane scrollPane;
    private int gridRow = 0;
    private String selectedGoalId = null;

    public SmartInsightsPanel(SmartAnalyzer analyzer) {
        this.analyzer = analyzer;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // Header Title
        JPanel headerPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        headerPanel.setOpaque(false);

        JLabel lblTitle = new JLabel("Akıllı Analiz & Finansal Zeka Merkezi");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Finansal sağlık skoru, kategori tabanlı ay sonu projeksiyonu, etkileşimli tasarruf simülasyonu ve dinamik içgörüler.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);

        headerPanel.add(lblTitle);
        headerPanel.add(lblSub);
        add(headerPanel, BorderLayout.NORTH);

        // Content Area inside ViewportWidthPanel (strictly tracks viewport width -> zero horizontal overflow)
        contentList = new ViewportWidthPanel(new GridBagLayout());

        ViewportWidthPanel scrollWrapper = new ViewportWidthPanel(new BorderLayout());
        scrollWrapper.add(contentList, BorderLayout.NORTH);

        scrollPane = new JScrollPane(
                scrollWrapper,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);

        refresh();
    }

    public void scrollToTop() {
        SwingUtilities.invokeLater(() -> {
            if (scrollPane != null && scrollPane.getVerticalScrollBar() != null) {
                scrollPane.getVerticalScrollBar().setValue(0);
            }
        });
    }

    private void addRowComponent(JComponent comp, int bottomGap) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = gridRow++;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, bottomGap, 0);
        contentList.add(comp, gbc);
    }

    public void refresh() {
        if (analyzer == null) return;
        contentList.removeAll();
        gridRow = 0;

        YearMonth currentMonth = analyzer.getCurrentYearMonth();
        SmartAnalyzer.HealthSummary health = analyzer.evaluateFinancialHealth(currentMonth);
        SmartAnalyzer.ProjectionResult proj = analyzer.calculateMonthEndProjection(currentMonth);

        // 1. TOP 2-COLUMN ANALYTICAL PANEL (Compact Hero so Top 2 Cards + Projection Strip fit in 1366x768!)
        JPanel topTwoCol = new JPanel(new GridBagLayout());
        topTwoCol.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        // Left Card: Finansal Sağlık Skoru (0-100) + 3-bullet summary
        ModernCard healthCard = new ModernCard(20);
        healthCard.setCornerRadius(16);
        healthCard.setHoverEnabled(true);
        healthCard.setLayout(new BorderLayout(0, 8));
        healthCard.setMinimumSize(new Dimension(0, 360));
        healthCard.setPreferredSize(new Dimension(0, 364));

        JPanel healthHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        healthHeader.setOpaque(false);
        healthHeader.add(new VectorIcon(VectorIcon.Type.HEALTH, 18, health.color));
        JLabel lblHealthTitle = new JLabel("Finansal Sağlık Skoru (0–100)");
        lblHealthTitle.setFont(Theme.FONT_SUBTITLE);
        lblHealthTitle.setForeground(Theme.TEXT_PRIMARY);
        healthHeader.add(lblHealthTitle);
        healthCard.add(healthHeader, BorderLayout.NORTH);

        HealthScoreGauge healthGauge = new HealthScoreGauge();
        healthGauge.setPreferredSize(new Dimension(190, 165));
        healthGauge.setScore(health.score, health.label, health.color);
        healthCard.add(healthGauge, BorderLayout.CENTER);

        // 3-bullet status summary (wrapped without caret auto-scroll)
        JPanel bulletsPanel = new JPanel();
        bulletsPanel.setOpaque(false);
        bulletsPanel.setLayout(new BoxLayout(bulletsPanel, BoxLayout.Y_AXIS));
        bulletsPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(6, 2, 0, 2)
        ));

        for (String bullet : health.bullets) {
            JPanel bRow = new JPanel(new BorderLayout(8, 0));
            bRow.setOpaque(false);
            bRow.setBorder(BorderFactory.createEmptyBorder(1, 0, 1, 0));

            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(health.color);
                    g2.fillOval(1, 6, 6, 6);
                    g2.dispose();
                }
            };
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(10, 16));
            bRow.add(dot, BorderLayout.WEST);

            WrappedTextArea txtBullet = new WrappedTextArea(bullet, 380);
            txtBullet.setFont(Theme.FONT_SMALL);
            txtBullet.setForeground(Theme.TEXT_SECONDARY);
            bRow.add(txtBullet, BorderLayout.CENTER);

            bulletsPanel.add(bRow);
        }
        healthCard.add(bulletsPanel, BorderLayout.SOUTH);

        gbc.gridx = 0;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 8);
        topTwoCol.add(healthCard, gbc);

        // Right Card: Interactive Simulator
        SavingsSimulatorPanel simulatorPanel = new SavingsSimulatorPanel(analyzer);
        simulatorPanel.setMinimumSize(new Dimension(0, 352));
        simulatorPanel.setPeriod(currentMonth);

        gbc.gridx = 1;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 8, 0, 0);
        topTwoCol.add(simulatorPanel, gbc);

        addRowComponent(topTwoCol, 16);

        // 2. COMPACT SINGLE-ROW CATEGORY-BASED MONTH-END PROJECTION STRIP (Visible alongside top 2 cards!)
        GlassCard projStrip = new GlassCard(20);
        projStrip.setCornerRadius(16);
        projStrip.setHoverEnabled(true);
        projStrip.setLayout(new BorderLayout(14, 6));

        JPanel projTop = new JPanel(new BorderLayout(8, 0));
        projTop.setOpaque(false);
        JPanel pLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pLeft.setOpaque(false);
        pLeft.add(new VectorIcon(VectorIcon.Type.FORECAST, 16, Theme.PRIMARY_BLUE));
        String monthTitle = currentMonth.format(SmartAnalyzer.MONTH_FULL_FORMATTER);
        monthTitle = monthTitle.substring(0, 1).toUpperCase(Theme.TR_LOCALE) + monthTitle.substring(1);
        JLabel pLbl = new JLabel("Kategori Tabanlı Ay Sonu Projeksiyonu (" + monthTitle + ")");
        pLbl.setFont(Theme.FONT_BODY_BOLD);
        pLbl.setForeground(Theme.TEXT_PRIMARY);
        pLeft.add(pLbl);
        projTop.add(pLeft, BorderLayout.WEST);

        double netBudgetDiff = proj.totalBudget - proj.projectedTotal;
        JLabel pBadge = new JLabel(netBudgetDiff >= 0
                ? "Bütçe Dahilinde (" + Theme.displayCurrency(netBudgetDiff) + " pay)"
                : "Bütçe Aşımı Riski (+" + Theme.displayCurrency(-netBudgetDiff) + ")");
        pBadge.setFont(Theme.FONT_SMALL_BOLD);
        pBadge.setForeground(netBudgetDiff >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
        projTop.add(pBadge, BorderLayout.EAST);
        projStrip.add(projTop, BorderLayout.NORTH);

        JPanel projGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        projGrid.setOpaque(false);
        projGrid.add(buildProjMetric("Gerçekleşen (" + proj.actualCategories.size() + " kat.)", Theme.displayCurrency(proj.actualSpent), Theme.TEXT_PRIMARY));
        projGrid.add(buildProjMetric("Eksik Aktif Tahmin (3 Ay)", "+" + Theme.displayCurrency(proj.estimatedRemaining), Theme.ACCENT_WARNING));
        projGrid.add(buildProjMetric("Ay Sonu Tahmini", Theme.displayCurrency(proj.projectedTotal), Theme.PRIMARY_BLUE));
        projGrid.add(buildProjMetric("Net Bütçe Farkı",
                (netBudgetDiff >= 0 ? "+" + Theme.displayCurrency(netBudgetDiff) : "-" + Theme.displayCurrency(-netBudgetDiff)),
                netBudgetDiff >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER));
        projStrip.add(projGrid, BorderLayout.CENTER);
        addRowComponent(projStrip, 16);

        // 3. GRAPHICS2D SANKEY CASH-FLOW DIAGRAM
        SankeyFlowPanel sankeyPanel = new SankeyFlowPanel(analyzer);
        sankeyPanel.setActivePeriod(currentMonth);
        addRowComponent(sankeyPanel, 16);

        // 3b. MONTE CARLO FINANCIAL DIGITAL TWIN (12-Month Probability Cone)
        MonteCarloFanChartPanel mcPanel = new MonteCarloFanChartPanel(analyzer);
        addRowComponent(mcPanel, 16);

        // 3c. CASH-FLOW BOTTLENECK RADAR & 0/1 KNAPSACK BUDGET OPTIMIZER
        CashFlowBottleneckPanel bottleneckPanel = new CashFlowBottleneckPanel(analyzer);
        bottleneckPanel.refreshForPeriod(currentMonth);
        addRowComponent(bottleneckPanel, 16);

        addRowComponent(createKnapsackOptimizerCard(currentMonth), 16);

        // 4. GOALS TIME MACHINE (hedefler.csv) & SUBSCRIPTION LEAK / PERSONAL INFLATION ROW
        GoalTimeMachineCard goalCard = new GoalTimeMachineCard(currentMonth);
        simulatorPanel.setOnSimulatorChanged(goalCard::updateSimulatedMonthlySavings);

        GlassCard subInflationCard = createSubscriptionAndInflationCard(currentMonth);

        JPanel middleTwoCol = new JPanel(new GridBagLayout());
        middleTwoCol.setOpaque(false);
        GridBagConstraints mg = new GridBagConstraints();
        mg.fill = GridBagConstraints.BOTH;
        mg.weighty = 1.0;

        mg.gridx = 0;
        mg.weightx = 0.58;
        mg.insets = new Insets(0, 0, 0, 8);
        middleTwoCol.add(goalCard, mg);

        mg.gridx = 1;
        mg.weightx = 0.42;
        mg.insets = new Insets(0, 8, 0, 0);
        middleTwoCol.add(subInflationCard, mg);

        addRowComponent(middleTwoCol, 10);

        // 5. DEBT PAYOFF OPTIMIZER (AVALANCHE / ÇIĞ vs SNOWBALL / KAR TOPU)
        addRowComponent(createDebtPayoffOptimizerCard(), 10);

        // 6. EXPANDED MULTI-SHOCK 'WHAT-IF' CRISIS & RUNWAY STRESS TESTER
        addRowComponent(createCrisisAndRuleStrip(currentMonth), 12);

        // 2. DYNAMIC DATA-DRIVEN INSIGHTS
        List<Insight> insights = analyzer.generateInsightsForPeriod(currentMonth);

        addSectionHeader("Kritik Uyarılar & Tüketim Anomali Analizi", VectorIcon.Type.WARNING, Theme.ACCENT_DANGER);
        boolean hasCritical = false;
        for (Insight ins : insights) {
            if (ins.getType() == Insight.Type.ANOMALY
                    || ins.getType() == Insight.Type.BUDGET_EXCEEDED
                    || ins.getType() == Insight.Type.BUDGET_WARNING) {
                hasCritical = true;
                addRowComponent(createInsightCard(ins), 10);
            }
        }

        if (!hasCritical) {
            ModernCard safeCard = new ModernCard(14);
            safeCard.setCardBorderColor(Theme.getSeverityBorder(Insight.Severity.SUCCESS));
            safeCard.setCardBackground(Theme.getSeverityBgTint(Insight.Severity.SUCCESS));
            safeCard.setLayout(new BorderLayout(12, 0));

            JPanel inner = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
            inner.setOpaque(false);
            inner.add(new VectorIcon(VectorIcon.Type.CHECK, 20, Theme.ACCENT_GREEN));

            JLabel lblSafe = new JLabel("Harika! Verilerinizde anormal artış, gecikmiş ödeme veya bütçe aşımı tespit edilmedi.");
            lblSafe.setFont(Theme.FONT_BODY_BOLD);
            lblSafe.setForeground(Theme.ACCENT_GREEN);
            inner.add(lblSafe);

            safeCard.add(inner, BorderLayout.CENTER);
            addRowComponent(safeCard, 12);
        }

        addSectionHeader("Kategori Tabanlı Ay Sonu Projeksiyonu", VectorIcon.Type.FORECAST, Theme.PRIMARY_BLUE);
        for (Insight ins : insights) {
            if (ins.getType() == Insight.Type.FORECAST) {
                addRowComponent(createInsightCard(ins), 10);
            }
        }

        addSectionHeader("Veriye Dayalı Gider Yapısı & Tasarruf Öngörüleri", VectorIcon.Type.LIGHTBULB, Theme.ACCENT_GREEN);
        for (Insight ins : insights) {
            if (ins.getType() == Insight.Type.SAVINGS_TIP) {
                addRowComponent(createInsightCard(ins), 10);
            }
        }

        contentList.revalidate();
        contentList.repaint();
        scrollToTop();
    }

    private void addSectionHeader(String text, VectorIcon.Type iconType, Color iconColor) {
        JPanel headerRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        headerRow.setOpaque(false);
        headerRow.setBorder(BorderFactory.createEmptyBorder(8, 2, 4, 2));

        headerRow.add(new VectorIcon(iconType, 18, iconColor));

        JLabel header = new JLabel(text);
        header.setFont(Theme.FONT_SUBTITLE);
        header.setForeground(Theme.TEXT_PRIMARY);
        headerRow.add(header);

        addRowComponent(headerRow, 6);
    }

    private ModernCard createInsightCard(Insight insight) {
        ModernCard card = new ModernCard(16);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.getSeverityBgTint(insight.getSeverity()));
        card.setCardBorderColor(Theme.getSeverityBorder(insight.getSeverity()));
        card.setBorderWidth(1);

        JPanel inner = new JPanel(new BorderLayout(0, 6));
        inner.setOpaque(false);

        // Header: Badge on WEST, wrapped Title JTextArea on CENTER -> zero clipping of closing ')'
        JPanel topRow = new JPanel(new BorderLayout(10, 0));
        topRow.setOpaque(false);

        JLabel badge = new JLabel(insight.getType().getLabel().toUpperCase(Theme.TR_LOCALE)) {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(insight.getSeverity().getAccentColor());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setFont(Theme.FONT_SMALL_BOLD);
        badge.setOpaque(false);
        badge.setForeground(Theme.BG_DARK);
        badge.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));

        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge);
        topRow.add(badgeWrap, BorderLayout.WEST);

        WrappedTextArea titleArea = new WrappedTextArea(insight.getTitle(), 820);
        titleArea.setFont(Theme.FONT_BODY_BOLD);
        titleArea.setForeground(Theme.TEXT_PRIMARY);
        titleArea.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 4));
        topRow.add(titleArea, BorderLayout.CENTER);

        inner.add(topRow, BorderLayout.NORTH);

        WrappedTextArea msgArea = new WrappedTextArea(insight.getMessage(), 920);
        msgArea.setFont(Theme.FONT_BODY);
        msgArea.setForeground(Theme.isLightMode() ? Theme.TEXT_SECONDARY : new Color(0xE2, 0xE8, 0xF0));
        msgArea.setBorder(BorderFactory.createEmptyBorder(2, 2, 0, 4));

        inner.add(msgArea, BorderLayout.CENTER);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildProjMetric(String label, String value, Color valueColor) {
        JPanel box = new JPanel(new GridLayout(2, 1, 0, 2));
        box.setOpaque(false);

        JLabel l1 = new JLabel(label);
        l1.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        l1.setForeground(Theme.TEXT_SECONDARY);

        JLabel l2 = new JLabel(value);
        l2.setFont(Theme.FONT_HEADER);
        l2.setForeground(valueColor);

        box.add(l1);
        box.add(l2);
        return box;
    }

    private GlassCard createSubscriptionAndInflationCard(YearMonth currentMonth) {
        GlassCard card = new GlassCard(16);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setLayout(new BorderLayout(0, 10));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.add(VectorIcons.createAccentBadge(VectorIcon.Type.ANALYTICS, Theme.ACCENT_WARNING, 26), BorderLayout.WEST);
        JLabel title = new JLabel("Abonelik & Enflasyon Analizi");
        title.setFont(Theme.FONT_HEADER);
        title.setForeground(Theme.TEXT_PRIMARY);
        top.add(title, BorderLayout.CENTER);
        card.add(top, BorderLayout.NORTH);

        double annualSub = analyzer.getAnnualSubscriptionCost();
        double installmentLoad = analyzer.getNextMonthInstallmentLoad();
        double personalInflation = analyzer.getPersonalBillInflationPercent();

        JPanel metricsCol = new JPanel(new GridLayout(3, 1, 0, 8));
        metricsCol.setOpaque(false);

        metricsCol.add(buildSubStatBox(
                "12 Aylık Abonelikler",
                Theme.displayCurrency(annualSub) + " / yıl",
                "Aylık ortalama: " + Theme.displayCurrency(annualSub / 12.0),
                Theme.ACCENT_PURPLE
        ));

        metricsCol.add(buildSubStatBox(
                "Gelecek Ay Taksit Yükü",
                Theme.displayCurrency(installmentLoad),
                installmentLoad > 0 ? "Kayıtlı aktif taksit ve sabit yükler" : "Bekleyen taahhütlü taksit bulunmuyor",
                Theme.PRIMARY_BLUE
        ));

        Color infColor = personalInflation > 5.0 ? Theme.ACCENT_DANGER
                : (personalInflation < 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
        String infSign = personalInflation > 0 ? "+" : "";
        metricsCol.add(buildSubStatBox(
                "Kişisel Fatura Enflasyonu",
                infSign + Theme.formatPercent(personalInflation).replace("%", "") + "%",
                personalInflation > 10.0
                        ? "Sabit dışı faturalar geçmiş ayların üzerinde seyrediyor."
                        : "Fatura maliyet artışınız dengeli aralıkta.",
                infColor
        ));

        card.add(metricsCol, BorderLayout.CENTER);
        return card;
    }

    private GlassCard createKnapsackOptimizerCard(YearMonth currentMonth) {
        GlassCard card = new GlassCard(16);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setBottomGlowColor(Theme.ACCENT_GREEN);
        card.setLayout(new BorderLayout(0, 10));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JPanel hLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        hLeft.setOpaque(false);
        hLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.BUDGET, Theme.ACCENT_GREEN, 26));
        JPanel hTxt = new JPanel(new GridLayout(2, 1, 0, 1));
        hTxt.setOpaque(false);
        JLabel lTitle = new JLabel("0/1 Knapsack Bütçe Kesinti Optimizatörü (Dinamik Programlama)");
        lTitle.setFont(Theme.FONT_SUBTITLE);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lSub = new JLabel("Yaşam kalitesi etkisini en aza indirerek hedef aylık kesintiyi tutturan optimal kalemleri seçer (O(N·W)).");
        lSub.setFont(Theme.FONT_SMALL);
        lSub.setForeground(Theme.TEXT_MUTED);
        hTxt.add(lTitle);
        hTxt.add(lSub);
        hLeft.add(hTxt);
        header.add(hLeft, BorderLayout.WEST);

        JPanel ctrl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        ctrl.setOpaque(false);
        JLabel lTargetName = new JLabel("Hedef Kesinti:");
        lTargetName.setFont(Theme.FONT_SMALL_BOLD);
        lTargetName.setForeground(Theme.TEXT_SECONDARY);
        JSlider sldTarget = new JSlider(500, 6000, 2500);
        sldTarget.setOpaque(false);
        sldTarget.setPreferredSize(new Dimension(165, 26));
        sldTarget.setUI(new SavingsSimulatorPanel.MacSliderUI(sldTarget, Theme.ACCENT_GREEN));
        JLabel lblTargetVal = new JLabel(Theme.displayCurrency(2500.0));
        lblTargetVal.setFont(Theme.FONT_BODY_BOLD);
        lblTargetVal.setForeground(Theme.ACCENT_GREEN);
        ctrl.add(lTargetName);
        ctrl.add(sldTarget);
        ctrl.add(lblTargetVal);
        header.add(ctrl, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        JPanel itemsGrid = new JPanel(new GridLayout(0, 2, 10, 8));
        itemsGrid.setOpaque(false);

        JLabel lblSummary = new JLabel("-");
        lblSummary.setFont(Theme.FONT_SMALL_BOLD);
        lblSummary.setForeground(Theme.PRIMARY_BLUE);
        lblSummary.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER));

        Runnable solveAndRender = () -> {
            double target = Math.round(sldTarget.getValue() / 250.0) * 250.0;
            lblTargetVal.setText(Theme.displayCurrency(target));
            KnapsackBudgetOptimizer.Solution sol = KnapsackBudgetOptimizer.solveFromAnalyzer(analyzer, currentMonth, target);

            itemsGrid.removeAll();
            if (sol.selectedItems.isEmpty()) {
                JLabel empty = new JLabel("Kesinti önerilebilecek değişken gider veya abonelik bulunamadı.");
                empty.setFont(Theme.FONT_BODY);
                empty.setForeground(Theme.TEXT_MUTED);
                itemsGrid.add(empty);
            } else {
                for (KnapsackBudgetOptimizer.TrimCandidate tc : sol.selectedItems) {
                    GlassCard row = new GlassCard(10);
                    row.setCornerRadius(12);
                    row.setCardBackground(Theme.SURFACE_SUB);
                    row.setCardBorderColor(VisualKit.withAlpha(CategoryStyle.colorFor(tc.category), 105));
                    row.setLayout(new BorderLayout(8, 2));

                    JPanel rTop = new JPanel(new BorderLayout(6, 0));
                    rTop.setOpaque(false);
                    JPanel lLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
                    lLeft.setOpaque(false);
                    lLeft.add(new VectorIcon(VectorIcon.Type.CHECK, 13, Theme.ACCENT_GREEN));
                    JLabel lN = new JLabel(tc.title);
                    lN.setFont(Theme.FONT_SMALL_BOLD);
                    lN.setForeground(Theme.TEXT_PRIMARY);
                    lLeft.add(lN);
                    JLabel lCut = new JLabel("-" + Theme.displayCurrency(tc.maxCutAmount));
                    lCut.setFont(Theme.FONT_SMALL_BOLD);
                    lCut.setForeground(Theme.ACCENT_GREEN);
                    rTop.add(lLeft, BorderLayout.WEST);
                    rTop.add(lCut, BorderLayout.EAST);

                    JLabel lMeta = new JLabel(tc.sourceType + " • Yaşam Etkisi: " + tc.lifestyleImpact + "/100  •  " + tc.actionTip);
                    lMeta.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 10));
                    lMeta.setForeground(Theme.TEXT_MUTED);

                    row.add(rTop, BorderLayout.NORTH);
                    row.add(lMeta, BorderLayout.SOUTH);
                    itemsGrid.add(row);
                }
            }
            lblSummary.setText(String.format(Theme.TR_LOCALE,
                    "Elde Edilen Aylık Kesinti: %s (Yıllık %s)  •  Toplam Yaşam Etkisi: %d  •  DP: N=%d, W=%d, %.2f ms [O(N·W)]",
                    Theme.displayCurrency(sol.achievedMonthlySavings),
                    Theme.displayCurrency(sol.getAnnualSavings()),
                    sol.totalLifestyleImpact,
                    sol.candidateCountN,
                    sol.capacityStatesW,
                    sol.elapsedMs));
            itemsGrid.revalidate();
            itemsGrid.repaint();
        };

        sldTarget.addChangeListener(e -> solveAndRender.run());
        solveAndRender.run();

        card.add(itemsGrid, BorderLayout.CENTER);
        card.add(lblSummary, BorderLayout.SOUTH);
        return card;
    }

    private GlassCard createDebtPayoffOptimizerCard() {
        GlassCard card = new GlassCard(16);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setLayout(new BorderLayout(0, 10));

        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);

        JPanel hLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        hLeft.setOpaque(false);
        hLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.CARD, Theme.ACCENT_PURPLE, 26));
        JPanel hTxt = new JPanel(new GridLayout(2, 1, 0, 1));
        hTxt.setOpaque(false);
        JLabel lTitle = new JLabel("Borç & Taksit Optimizatörü (Çığ vs Kar Topu Algoritması)");
        lTitle.setFont(Theme.FONT_SUBTITLE);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lSub = new JLabel("Kredi kartları, aktif taksitler ve borçlar için ek aylık bütçeyle en karlı kapatma planını hesaplar.");
        lSub.setFont(Theme.FONT_SMALL);
        lSub.setForeground(Theme.TEXT_MUTED);
        hTxt.add(lTitle);
        hTxt.add(lSub);
        hLeft.add(hTxt);
        header.add(hLeft, BorderLayout.WEST);

        JPanel extraCtrl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        extraCtrl.setOpaque(false);
        JLabel lblExtraName = new JLabel("Ek Aylık Ödeme:");
        lblExtraName.setFont(Theme.FONT_SMALL_BOLD);
        lblExtraName.setForeground(Theme.TEXT_SECONDARY);
        JSlider sldExtra = new JSlider(0, 15000, 1500);
        sldExtra.setMajorTickSpacing(500);
        sldExtra.setOpaque(false);
        sldExtra.setPreferredSize(new Dimension(170, 26));
        sldExtra.setUI(new SavingsSimulatorPanel.MacSliderUI(sldExtra, Theme.ACCENT_PURPLE));
        JLabel lblExtraVal = new JLabel("+" + Theme.displayCurrency(1500.0));
        lblExtraVal.setFont(Theme.FONT_BODY_BOLD);
        lblExtraVal.setForeground(Theme.ACCENT_GREEN);
        extraCtrl.add(lblExtraName);
        extraCtrl.add(sldExtra);
        extraCtrl.add(lblExtraVal);
        header.add(extraCtrl, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        // Side-by-side comparison boxes + savings badge + schedule table
        JPanel centerStack = new JPanel(new GridBagLayout());
        centerStack.setOpaque(false);
        GridBagConstraints cg = new GridBagConstraints();
        cg.gridx = 0;
        cg.weightx = 1.0;
        cg.fill = GridBagConstraints.HORIZONTAL;

        JPanel compareRow = new JPanel(new GridLayout(1, 2, 12, 0));
        compareRow.setOpaque(false);

        JLabel lblAvTarget = new JLabel("-");
        JLabel lblAvInterest = new JLabel("-");
        JLabel lblAvOrder = new JLabel("-");
        GlassCard avalancheBox = buildStrategyCompareBox(
                "Çığ Yöntemi (Avalanche) — Yüksek Faiz Öncelikli",
                Theme.ACCENT_GREEN, lblAvTarget, lblAvInterest, lblAvOrder);

        JLabel lblSnTarget = new JLabel("-");
        JLabel lblSnInterest = new JLabel("-");
        JLabel lblSnOrder = new JLabel("-");
        GlassCard snowballBox = buildStrategyCompareBox(
                "Kar Topu Yöntemi (Snowball) — Küçük Bakiye Öncelikli",
                Theme.PRIMARY_BLUE, lblSnTarget, lblSnInterest, lblSnOrder);

        compareRow.add(avalancheBox);
        compareRow.add(snowballBox);
        cg.gridy = 0;
        cg.insets = new Insets(0, 0, 10, 0);
        centerStack.add(compareRow, cg);

        String[] cols = {"Ay", "Dönem", "Odak Borç (Çığ)", "Aylık Ödeme", "Ödenen Faiz", "Kalan Borç", "Kapanan Kalem"};
        DefaultTableModel schedModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable schedTable = new JTable(schedModel);
        schedTable.setBackground(Theme.CARD_BG);
        schedTable.setForeground(Theme.TEXT_PRIMARY);
        schedTable.setGridColor(Theme.CARD_BORDER);
        schedTable.setRowHeight(28);
        schedTable.setFont(Theme.FONT_SMALL);
        schedTable.setShowVerticalLines(false);
        schedTable.getTableHeader().setBackground(Theme.TABLE_HEADER_BG);
        schedTable.getTableHeader().setForeground(Theme.TEXT_SECONDARY);
        schedTable.getTableHeader().setFont(Theme.FONT_SMALL_BOLD);
        schedTable.getTableHeader().setReorderingAllowed(false);

        JScrollPane schedScroll = new JScrollPane(schedTable);
        schedScroll.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER, 1));
        schedScroll.getViewport().setBackground(Theme.CARD_BG);
        schedScroll.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        schedScroll.setMinimumSize(new Dimension(0, 134));
        schedScroll.setPreferredSize(new Dimension(0, 134));
        cg.gridy = 1;
        cg.insets = new Insets(0, 0, 8, 0);
        centerStack.add(schedScroll, cg);

        JLabel lblAdvantage = new JLabel(" ");
        lblAdvantage.setFont(Theme.FONT_SMALL_BOLD);
        lblAdvantage.setForeground(Theme.ACCENT_GREEN);
        cg.gridy = 2;
        cg.insets = new Insets(0, 0, 0, 0);
        centerStack.add(lblAdvantage, cg);

        Runnable recompute = () -> {
            double extra = Math.round(sldExtra.getValue() / 250.0) * 250.0;
            lblExtraVal.setText("+" + Theme.displayCurrency(extra));
            DebtPayoffOptimizer.ComparisonResult cmp = DebtPayoffOptimizer.compareFromRepository(analyzer.getRepository(), extra);

            if (cmp.totalDebt <= 0.01) {
                lblAvTarget.setText("Aktif borç / taksit bulunmuyor (0 Ay)");
                lblAvInterest.setText("0,00 ₺");
                lblAvOrder.setText("-");
                lblSnTarget.setText("Aktif borç / taksit bulunmuyor (0 Ay)");
                lblSnInterest.setText("0,00 ₺");
                lblSnOrder.setText("-");
                lblAdvantage.setText("Harika! Kayıtlı kredi kartı borcunuz veya taksitiniz bulunmuyor.");
                schedModel.setRowCount(0);
                return;
            }

            lblAvTarget.setText(cmp.avalanche.monthsToDebtFree + " Ay  •  Hedef: " + cmp.avalanche.getDebtFreeLabel());
            lblAvInterest.setText("Toplam Faiz: " + Theme.displayCurrency(cmp.avalanche.totalInterestPaid));
            lblAvOrder.setText("Sıra: " + (cmp.avalanche.payoffOrder.isEmpty() ? "-" : cmp.avalanche.payoffOrder.get(0)));

            lblSnTarget.setText(cmp.snowball.monthsToDebtFree + " Ay  •  Hedef: " + cmp.snowball.getDebtFreeLabel());
            lblSnInterest.setText("Toplam Faiz: " + Theme.displayCurrency(cmp.snowball.totalInterestPaid));
            lblSnOrder.setText("Sıra: " + (cmp.snowball.payoffOrder.isEmpty() ? "-" : cmp.snowball.payoffOrder.get(0)));

            double saved = cmp.interestSavedByAvalanche;
            lblAdvantage.setText(String.format(Theme.TR_LOCALE,
                    "Toplam Borç Yükü: %s  •  Çığ (Avalanche) Yöntemi Kar Topu'na göre %s daha az faiz ödetir.",
                    Theme.displayCurrency(cmp.totalDebt),
                    Theme.displayCurrency(Math.max(0.0, saved))));

            schedModel.setRowCount(0);
            int maxRows = Math.min(18, cmp.avalanche.schedule.size());
            for (int i = 0; i < maxRows; i++) {
                DebtPayoffOptimizer.MonthlyStep st = cmp.avalanche.schedule.get(i);
                schedModel.addRow(new Object[]{
                        st.monthNumber + ". Ay",
                        st.monthLabel,
                        st.focusTargetName,
                        Theme.displayCurrency(st.monthlyPayment),
                        Theme.displayCurrency(st.interestPaidThisMonth),
                        Theme.displayCurrency(st.totalRemainingDebt),
                        st.clearedNames
                });
            }
        };

        sldExtra.addChangeListener(e -> recompute.run());
        recompute.run();

        card.add(centerStack, BorderLayout.CENTER);
        return card;
    }

    private GlassCard buildStrategyCompareBox(String title, Color accent, JLabel lblTarget, JLabel lblInterest, JLabel lblOrder) {
        GlassCard box = new GlassCard(12);
        box.setCornerRadius(12);
        box.setCardBackground(Theme.SURFACE_SUB);
        box.setCardBorderColor(VisualKit.withAlpha(accent, 110));
        box.setLayout(new GridLayout(4, 1, 0, 3));

        JLabel lHead = new JLabel(title);
        lHead.setFont(Theme.FONT_SMALL_BOLD);
        lHead.setForeground(accent);

        lblTarget.setFont(Theme.FONT_BODY_BOLD);
        lblTarget.setForeground(Theme.TEXT_PRIMARY);

        lblInterest.setFont(Theme.FONT_SMALL_BOLD);
        lblInterest.setForeground(Theme.TEXT_SECONDARY);

        lblOrder.setFont(Theme.FONT_SMALL);
        lblOrder.setForeground(Theme.TEXT_MUTED);

        box.add(lHead);
        box.add(lblTarget);
        box.add(lblInterest);
        box.add(lblOrder);
        return box;
    }

    private GlassCard createCrisisAndRuleStrip(YearMonth currentMonth) {
        GlassCard card = new GlassCard(16);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setLayout(new BorderLayout(0, 10));

        double baseSpent = analyzer.getSpendingForPeriod(currentMonth);
        double rentSpent = analyzer.getCategorySpendingForPeriod(currentMonth).getOrDefault(Category.KIRA, 0.0);
        double nonRentSpent = Math.max(0.0, baseSpent - rentSpent);
        double baseIncome = analyzer.getIncomeForPeriod(currentMonth);
        double liquid = analyzer.getTotalBankAndCashBalance();
        int baseHealth = analyzer.evaluateFinancialHealth(currentMonth).score;
        SmartAnalyzer.BudgetRuleBreakdown rule = analyzer.getBudgetRuleBreakdown(currentMonth);
        List<SavingsGoal> goals = analyzer.getRepository().getGoals();
        SavingsGoal primaryGoal = goals.isEmpty() ? null : goals.get(0);

        JPanel topRow = new JPanel(new BorderLayout(10, 0));
        topRow.setOpaque(false);
        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.WARNING, Theme.ACCENT_DANGER, 24));
        JLabel lTitle = new JLabel("Çoklu Kriz & Dayanıklılık Stres Testi ('What-If' Senaryo Motoru)");
        lTitle.setFont(Theme.FONT_SUBTITLE);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        titleLeft.add(lTitle);
        topRow.add(titleLeft, BorderLayout.WEST);

        JLabel lRule = new JLabel(String.format(Theme.TR_LOCALE,
                "50/30/20 Dengesi  •  İhtiyaç: %%%.0f  •  İstek: %%%.0f  •  Tasarruf: %%%.0f",
                rule.needsPct, rule.wantsPct, rule.savingsPct));
        lRule.setFont(Theme.FONT_SMALL_BOLD);
        lRule.setForeground(Theme.PRIMARY_BLUE);
        topRow.add(lRule, BorderLayout.EAST);
        card.add(topRow, BorderLayout.NORTH);

        // 4 Simultaneous Shock Sliders
        JPanel slidersGrid = new JPanel(new GridLayout(2, 2, 14, 8));
        slidersGrid.setOpaque(false);

        JSlider sldInc = new JSlider(-50, 20, 0);
        sldInc.setUI(new SavingsSimulatorPanel.MacSliderUI(sldInc, Theme.ACCENT_GREEN));
        JLabel lblIncVal = new JLabel("%0");

        JSlider sldRent = new JSlider(0, 60, 0);
        sldRent.setUI(new SavingsSimulatorPanel.MacSliderUI(sldRent, Theme.ACCENT_WARNING));
        JLabel lblRentVal = new JLabel("+%0");

        JSlider sldBills = new JSlider(0, 50, 0);
        sldBills.setUI(new SavingsSimulatorPanel.MacSliderUI(sldBills, Theme.ACCENT_DANGER));
        JLabel lblBillsVal = new JLabel("+%0");

        JSlider sldEmerg = new JSlider(0, 50000, 0);
        sldEmerg.setUI(new SavingsSimulatorPanel.MacSliderUI(sldEmerg, Theme.ACCENT_PURPLE));
        JLabel lblEmergVal = new JLabel("0 ₺");

        slidersGrid.add(buildShockSliderBox("Gelir Şoku (-%50 .. +%20)", sldInc, lblIncVal, Theme.ACCENT_GREEN));
        slidersGrid.add(buildShockSliderBox("Kira Zammı (%0 .. +%60)", sldRent, lblRentVal, Theme.ACCENT_WARNING));
        slidersGrid.add(buildShockSliderBox("Fatura Enflasyonu (%0 .. +%50)", sldBills, lblBillsVal, Theme.ACCENT_DANGER));
        slidersGrid.add(buildShockSliderBox("Acil Tek Seferlik Gider (0–50.000 ₺)", sldEmerg, lblEmergVal, Theme.ACCENT_PURPLE));

        // Output KPI Row (4 cells)
        JPanel metrics = new JPanel(new GridLayout(1, 4, 12, 0));
        metrics.setOpaque(false);
        metrics.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(10, 2, 2, 2)
        ));

        JLabel lblShockedNet = new JLabel("-");
        lblShockedNet.setFont(Theme.FONT_BODY_BOLD);
        JLabel lblShockedRunway = new JLabel("-");
        lblShockedRunway.setFont(Theme.FONT_BODY_BOLD);
        JLabel lblShockedScore = new JLabel("-");
        lblShockedScore.setFont(Theme.FONT_BODY_BOLD);
        JLabel lblGoalDelay = new JLabel("-");
        lblGoalDelay.setFont(Theme.FONT_BODY_BOLD);

        metrics.add(buildCrisisCell("Stresli Net Nakit Akışı", lblShockedNet));
        metrics.add(buildCrisisCell("Yeni Dayanma Süresi (Runway)", lblShockedRunway));
        metrics.add(buildCrisisCell("Stres Altı Sağlık Skoru", lblShockedScore));
        metrics.add(buildCrisisCell("Hedef Kumbarası Etkisi", lblGoalDelay));

        Runnable updateShock = () -> {
            int incPct = sldInc.getValue();
            int rentPct = sldRent.getValue();
            int billPct = sldBills.getValue();
            double emerg = Math.round(sldEmerg.getValue() / 1000.0) * 1000.0;

            lblIncVal.setText((incPct >= 0 ? "+" : "") + "%" + incPct);
            lblRentVal.setText("+%" + rentPct);
            lblBillsVal.setText("+%" + billPct);
            lblEmergVal.setText(Theme.displayCurrency(emerg));

            double shockedIncome = Math.max(0.0, baseIncome * (1.0 + incPct / 100.0));
            double shockedSpent = rentSpent * (1.0 + rentPct / 100.0) + nonRentSpent * (1.0 + billPct / 100.0);
            double shockedNet = shockedIncome - shockedSpent;
            double shockedLiquid = Math.max(0.0, liquid - emerg);
            double shockedRunway = (shockedSpent > 0 && shockedLiquid > 0) ? (shockedLiquid / shockedSpent) : 0.0;

            // Recalculate stressed Financial Health Score (0-100) relative to baseline shocks
            int deltaScore = 0;
            boolean hasAnyShock = (incPct != 0 || rentPct != 0 || billPct != 0 || emerg > 0);
            if (hasAnyShock) {
                if (shockedNet < 0) deltaScore -= 28;
                else if (shockedIncome > 0 && (shockedNet / shockedIncome) < 0.15) deltaScore -= 12;
                if (shockedRunway < 1.0 && liquid > 0) deltaScore -= 14;
                else if (shockedRunway < 2.0 && emerg > 0) deltaScore -= 6;
                deltaScore -= (int) Math.round(rentPct * 0.12 + billPct * 0.15 + Math.max(0, -incPct) * 0.25);
                if (incPct > 0) deltaScore += (int) Math.round(incPct * 0.25);
            }
            int stressedScore = Math.max(5, Math.min(100, baseHealth + deltaScore));

            lblShockedNet.setText((shockedNet >= 0 && !Theme.isPrivacyMode() ? "+" : "") + Theme.displayCurrency(shockedNet)
                    + " (Gider: " + Theme.displayCurrency(shockedSpent) + ")");
            lblShockedNet.setForeground(shockedNet >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);

            lblShockedRunway.setText(String.format(Theme.TR_LOCALE, "%.1f Ay (%d g)", shockedRunway, (int) Math.round(shockedRunway * 30.0)));
            lblShockedRunway.setForeground(shockedRunway >= 2.0 ? Theme.ACCENT_GREEN : (shockedRunway >= 1.0 ? Theme.ACCENT_WARNING : Theme.ACCENT_DANGER));

            lblShockedScore.setText(stressedScore + " / 100 (" + (stressedScore >= 75 ? "Dayanıklı" : (stressedScore >= 50 ? "Hassas" : "Kritik Risk")) + ")");
            lblShockedScore.setForeground(stressedScore >= 75 ? Theme.ACCENT_GREEN : (stressedScore >= 50 ? Theme.ACCENT_WARNING : Theme.ACCENT_DANGER));

            if (primaryGoal != null) {
                double rem = primaryGoal.getRemainingAmount();
                double baseMonthlyAlloc = Math.max(500.0, (baseIncome - baseSpent) * 0.45);
                double shockedMonthlyAlloc = Math.max(0.0, shockedNet * 0.45);
                if (rem <= 0) {
                    lblGoalDelay.setText("Hedef Tamamlandı");
                    lblGoalDelay.setForeground(Theme.ACCENT_GREEN);
                } else if (shockedMonthlyAlloc <= 10.0) {
                    lblGoalDelay.setText(primaryGoal.getName() + ": Birikim Durur");
                    lblGoalDelay.setForeground(Theme.ACCENT_DANGER);
                } else {
                    int baseMo = (int) Math.ceil(rem / baseMonthlyAlloc);
                    int shockMo = (int) Math.ceil((rem + emerg * 0.25) / shockedMonthlyAlloc);
                    int delay = Math.max(0, shockMo - baseMo);
                    lblGoalDelay.setText(delay == 0 ? "Gecikme Yok (" + shockMo + " ay)" : "+" + delay + " ay gecikme (" + shockMo + " ay)");
                    lblGoalDelay.setForeground(delay == 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
                }
            } else {
                lblGoalDelay.setText("Kayıtlı hedef yok");
                lblGoalDelay.setForeground(Theme.TEXT_MUTED);
            }
        };

        sldInc.addChangeListener(e -> updateShock.run());
        sldRent.addChangeListener(e -> updateShock.run());
        sldBills.addChangeListener(e -> updateShock.run());
        sldEmerg.addChangeListener(e -> updateShock.run());
        updateShock.run();

        JPanel bodyWrap = new JPanel(new BorderLayout(0, 10));
        bodyWrap.setOpaque(false);
        bodyWrap.add(slidersGrid, BorderLayout.CENTER);
        bodyWrap.add(metrics, BorderLayout.SOUTH);

        card.add(bodyWrap, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildShockSliderBox(String label, JSlider sld, JLabel lblVal, Color accent) {
        JPanel box = new JPanel(new BorderLayout(6, 2));
        box.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.FONT_SMALL_BOLD);
        l.setForeground(Theme.TEXT_SECONDARY);
        lblVal.setFont(Theme.FONT_SMALL_BOLD);
        lblVal.setForeground(accent);
        top.add(l, BorderLayout.WEST);
        top.add(lblVal, BorderLayout.EAST);
        sld.setOpaque(false);
        sld.setFocusable(false);
        sld.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        box.add(top, BorderLayout.NORTH);
        box.add(sld, BorderLayout.CENTER);
        return box;
    }

    private JPanel buildCrisisCell(String label, JLabel val) {
        JPanel p = new JPanel(new GridLayout(2, 1, 0, 1));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        l.setForeground(Theme.TEXT_MUTED);
        p.add(l);
        p.add(val);
        return p;
    }

    private JPanel buildSubStatBox(String label, String value, String note, Color accent) {
        GlassCard sub = new GlassCard(10);
        sub.setCornerRadius(12);
        sub.setCardBackground(Theme.SURFACE_SUB);
        sub.setCardBorderColor(VisualKit.withAlpha(accent, 95));
        sub.setLayout(new BorderLayout(8, 2));

        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);
        JLabel lTitle = new JLabel(label);
        lTitle.setFont(Theme.FONT_SMALL_BOLD);
        lTitle.setForeground(Theme.TEXT_SECONDARY);
        JLabel lVal = new JLabel(value, SwingConstants.RIGHT);
        lVal.setFont(Theme.FONT_BODY_BOLD);
        lVal.setForeground(accent);
        topRow.add(lTitle, BorderLayout.WEST);
        topRow.add(lVal, BorderLayout.EAST);

        JLabel lNote = new JLabel(note);
        lNote.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
        lNote.setForeground(Theme.TEXT_MUTED);

        sub.add(topRow, BorderLayout.NORTH);
        sub.add(lNote, BorderLayout.SOUTH);
        return sub;
    }

    private void openAddGoalModal() {
        CsvRepository repo = analyzer.getRepository();
        if (repo == null) return;
        Window win = SwingUtilities.getWindowAncestor(this);
        Frame owner = (win instanceof Frame) ? (Frame) win : null;

        JDialog dlg = new JDialog(owner, "Yeni Birikim Hedefi", true);
        dlg.setUndecorated(true);
        dlg.setBackground(new Color(0, 0, 0, 0));

        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setLayout(new BorderLayout(0, 12));

        JLabel title = new JLabel("Yeni Birikim Hedefi Tanımla");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        card.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(3, 2, 10, 8));
        grid.setOpaque(false);
        ModernTextField txtName = new ModernTextField("Örn: Yeni Bilgisayar / Tatil Fonu");
        ModernTextField txtTarget = new ModernTextField("Örn: 35000");
        ModernTextField txtSaved = new ModernTextField("Örn: 8000");

        JLabel l1 = new JLabel("Hedef Adı:"); l1.setFont(Theme.FONT_BODY_BOLD); l1.setForeground(Theme.TEXT_SECONDARY);
        JLabel l2 = new JLabel("Hedef Tutar (₺):"); l2.setFont(Theme.FONT_BODY_BOLD); l2.setForeground(Theme.TEXT_SECONDARY);
        JLabel l3 = new JLabel("Mevcut Birikim (₺):"); l3.setFont(Theme.FONT_BODY_BOLD); l3.setForeground(Theme.TEXT_SECONDARY);

        grid.add(l1); grid.add(txtName);
        grid.add(l2); grid.add(txtTarget);
        grid.add(l3); grid.add(txtSaved);
        card.add(grid, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> dlg.dispose());
        ModernButton btnSave = new ModernButton("Hedefi Kaydet", ModernButton.Style.SUCCESS, VectorIcon.Type.CHECK);
        btnSave.addActionListener(e -> {
            String name = txtName.getText().trim();
            if (name.isEmpty()) {
                ModernMessageDialog.show(owner, "Eksik Bilgi", "Lütfen hedef adını giriniz.", ModernMessageDialog.Type.WARNING);
                return;
            }
            try {
                double target = Bill.parseFlexibleAmount(txtTarget.getText());
                double saved = txtSaved.getText().trim().isEmpty() ? 0.0 : Bill.parseFlexibleAmount(txtSaved.getText());
                if (target <= 0 || saved < 0) {
                    ModernMessageDialog.show(owner, "Geçersiz Tutar", "Hedef tutar pozitif olmalıdır.", ModernMessageDialog.Type.WARNING);
                    return;
                }
                SavingsGoal g = new SavingsGoal(null, name, target, saved, LocalDate.now().plusMonths(6));
                selectedGoalId = g.getId();
                repo.saveGoal(g);
                dlg.dispose();
                ToastManager.show(SmartInsightsPanel.this, "Hedef Eklendi", name + " kaydedildi.", ToastManager.ToastType.SUCCESS);
            } catch (Exception ex) {
                ModernMessageDialog.show(owner, "Format Hatası", "Geçerli sayı giriniz (Örn: 35000).", ModernMessageDialog.Type.ERROR);
            }
        });
        btns.add(btnCancel);
        btns.add(btnSave);
        card.add(btns, BorderLayout.SOUTH);

        dlg.add(card);
        dlg.setSize(460, 235);
        dlg.setLocationRelativeTo(owner);
        ModalSheetHelper.installEscapeClose(dlg, dlg::dispose);
        ModalSheetHelper.showDimmed(owner, dlg);
    }

    private class GoalTimeMachineCard extends GlassCard {
        private final YearMonth period;
        private final ModernComboBox<String> cmbGoals = new ModernComboBox<>();
        private final List<SavingsGoal> goals = new java.util.ArrayList<>();
        private final JLabel lblProgressInfo = new JLabel();
        private final JLabel lblTimeComparison = new JLabel();
        private final JComponent curveCanvas;

        private SavingsGoal activeGoal;
        private double baseMonthlyRate;
        private double simMonthlySavings = 0.0;

        GoalTimeMachineCard(YearMonth period) {
            super(16);
            this.period = period;
            setCornerRadius(16);
            setHoverEnabled(true);
            setLayout(new BorderLayout(0, 8));

            double netFlow = analyzer.getNetCashFlowForPeriod(period);
            this.baseMonthlyRate = Math.max(500.0, netFlow);

            JPanel header = new JPanel(new BorderLayout(8, 0));
            header.setOpaque(false);

            JPanel leftH = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            leftH.setOpaque(false);
            leftH.add(VectorIcons.createAccentBadge(VectorIcon.Type.GOAL, Theme.ACCENT_GREEN, 26));
            JLabel title = new JLabel("Hedef Kumbarası & Gelecek Zaman Makinesi");
            title.setFont(Theme.FONT_SUBTITLE);
            title.setForeground(Theme.TEXT_PRIMARY);
            leftH.add(title);
            header.add(leftH, BorderLayout.WEST);

            JPanel rightH = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            rightH.setOpaque(false);
            cmbGoals.setPreferredSize(new Dimension(175, 30));
            rightH.add(cmbGoals);
            ModernButton btnAddGoal = new ModernButton("Hedef Ekle", ModernButton.Style.GHOST, VectorIcon.Type.ADD);
            btnAddGoal.setFont(Theme.FONT_SMALL_BOLD);
            btnAddGoal.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
            btnAddGoal.addActionListener(e -> openAddGoalModal());
            rightH.add(btnAddGoal);
            header.add(rightH, BorderLayout.EAST);
            add(header, BorderLayout.NORTH);

            JPanel infoBox = new JPanel(new GridLayout(2, 1, 0, 3));
            infoBox.setOpaque(false);
            lblProgressInfo.setFont(Theme.FONT_SMALL_BOLD);
            lblProgressInfo.setForeground(Theme.TEXT_PRIMARY);
            lblTimeComparison.setFont(Theme.FONT_SMALL_BOLD);
            lblTimeComparison.setForeground(Theme.ACCENT_GREEN);
            infoBox.add(lblProgressInfo);
            infoBox.add(lblTimeComparison);

            curveCanvas = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    paintDualSavingsCurve(g);
                }
            };
            curveCanvas.setOpaque(false);
            curveCanvas.setPreferredSize(new Dimension(0, 128));

            JPanel centerWrap = new JPanel(new BorderLayout(0, 6));
            centerWrap.setOpaque(false);
            centerWrap.add(infoBox, BorderLayout.NORTH);
            centerWrap.add(curveCanvas, BorderLayout.CENTER);
            add(centerWrap, BorderLayout.CENTER);

            loadGoals();
            cmbGoals.addActionListener(e -> {
                int idx = cmbGoals.getSelectedIndex();
                if (idx >= 0 && idx < goals.size()) {
                    activeGoal = goals.get(idx);
                    selectedGoalId = activeGoal.getId();
                    updateGoalLabels();
                    curveCanvas.repaint();
                }
            });
        }

        private void loadGoals() {
            goals.clear();
            cmbGoals.removeAllItems();
            CsvRepository repo = analyzer.getRepository();
            if (repo != null) {
                goals.addAll(repo.getGoals());
            }
            if (goals.isEmpty()) {
                cmbGoals.addItem("Hedef Tanımlı Değil");
                activeGoal = null;
            } else {
                int selIdx = 0;
                for (int i = 0; i < goals.size(); i++) {
                    SavingsGoal g = goals.get(i);
                    cmbGoals.addItem(g.getName());
                    if (g.getId().equals(selectedGoalId)) selIdx = i;
                }
                cmbGoals.setSelectedIndex(selIdx);
                activeGoal = goals.get(selIdx);
            }
            updateGoalLabels();
        }

        void updateSimulatedMonthlySavings(double monthlySavings) {
            this.simMonthlySavings = Math.max(0.0, monthlySavings);
            updateGoalLabels();
            curveCanvas.repaint();
        }

        private void updateGoalLabels() {
            if (activeGoal == null) {
                lblProgressInfo.setText("Henüz birikim hedefi eklenmedi.");
                lblTimeComparison.setText("+ Hedef Ekle ile gelecek zaman makinesini başlatın.");
                return;
            }
            lblProgressInfo.setText(String.format("%s — Biriken: %s / %s (%s)",
                    activeGoal.getName(),
                    Theme.displayCurrency(activeGoal.getSavedAmount()),
                    Theme.displayCurrency(activeGoal.getTargetAmount()),
                    Theme.formatPercent(activeGoal.getCompletionPercent())));

            double rem = activeGoal.getRemainingAmount();
            if (rem <= 0.01) {
                lblTimeComparison.setText("Tebrikler! Bu birikim hedefine şimdiden ulaştınız.");
                lblTimeComparison.setForeground(Theme.ACCENT_GREEN);
                return;
            }
            double simRate = baseMonthlyRate + simMonthlySavings;
            int baseDays = (int) Math.ceil((rem / baseMonthlyRate) * 30.0);
            int simDays = (int) Math.ceil((rem / simRate) * 30.0);
            int savedDays = Math.max(0, baseDays - simDays);

            LocalDate baseDate = LocalDate.now().plusDays(baseDays);
            LocalDate simDate = LocalDate.now().plusDays(simDays);
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("d MMM yyyy", Theme.TR_LOCALE);

            if (savedDays > 0) {
                int savedMonths = savedDays / 30;
                String gainLabel = savedMonths >= 1
                        ? String.format("%d ay %d gün daha erken!", savedMonths, savedDays % 30)
                        : savedDays + " gün daha erken!";
                lblTimeComparison.setText(String.format("Mevcut: %s → Simülatörle: %s (%s)",
                        baseDate.format(fmt), simDate.format(fmt), gainLabel));
                lblTimeComparison.setForeground(Theme.ACCENT_GREEN);
            } else {
                long daysLeft = Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), baseDate));
                lblTimeComparison.setText(String.format("Mevcut hızla (%s/ay) tahmini hedef tarihi: %s (~%d gün)",
                        Theme.displayCurrency(baseMonthlyRate), baseDate.format(fmt), daysLeft));
                lblTimeComparison.setForeground(Theme.PRIMARY_BLUE);
            }
        }

        private void paintDualSavingsCurve(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            int w = curveCanvas.getWidth();
            int h = curveCanvas.getHeight();
            if (w < 60 || h < 40 || activeGoal == null) {
                g2.dispose();
                return;
            }

            int padL = 10, padR = 14, padT = 16, padB = 20;
            int cw = w - padL - padR;
            int ch = h - padT - padB;

            double target = activeGoal.getTargetAmount();
            double startSaved = Math.min(target, activeGoal.getSavedAmount());
            double rem = Math.max(0.0, target - startSaved);
            int horizonMonths = Math.max(4, Math.min(24, (int) Math.ceil(rem / Math.max(250.0, baseMonthlyRate)) + 1));

            // Target dashed line at top
            int yTarget = padT + 2;
            g2.setColor(VisualKit.withAlpha(Theme.ACCENT_WARNING, 150));
            g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{4f, 4f}, 0f));
            g2.drawLine(padL, yTarget, padL + cw, yTarget);
            g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
            g2.drawString("Hedef: " + Theme.displayCurrency(target), padL + 2, yTarget - 3);

            // Baseline curve (#38BDF8 dashed)
            GeneralPath basePath = new GeneralPath();
            GeneralPath simPath = new GeneralPath();
            double simRate = baseMonthlyRate + simMonthlySavings;

            for (int m = 0; m <= horizonMonths; m++) {
                double frac = (double) m / horizonMonths;
                double x = padL + frac * cw;

                double baseVal = Math.min(target, startSaved + baseMonthlyRate * m);
                double simVal = Math.min(target, startSaved + simRate * m);

                double yBase = padT + ch - ((baseVal / target) * (ch - 4));
                double ySim = padT + ch - ((simVal / target) * (ch - 4));

                if (m == 0) {
                    basePath.moveTo(x, yBase);
                    simPath.moveTo(x, ySim);
                } else {
                    basePath.lineTo(x, yBase);
                    simPath.lineTo(x, ySim);
                }
            }

            // Fill under simulated curve softly
            if (simMonthlySavings > 0.01) {
                GeneralPath fillSim = (GeneralPath) simPath.clone();
                fillSim.lineTo(padL + cw, padT + ch);
                fillSim.lineTo(padL, padT + ch);
                fillSim.closePath();
                g2.setPaint(new GradientPaint(0, padT, VisualKit.withAlpha(Theme.ACCENT_GREEN, 55),
                        0, padT + ch, VisualKit.withAlpha(Theme.ACCENT_GREEN, 4)));
                g2.fill(fillSim);
            }

            g2.setColor(Theme.PRIMARY_BLUE);
            g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{5f, 4f}, 0f));
            g2.draw(basePath);

            g2.setColor(Theme.ACCENT_GREEN);
            g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(simPath);

            // Legend pills at bottom
            g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.drawString("--- Mevcut Rota", padL, h - 4);
            g2.setColor(Theme.ACCENT_GREEN);
            g2.drawString("— Simüle Edilen", padL + 95, h - 4);

            g2.setColor(Theme.TEXT_MUTED);
            String horizonLbl = horizonMonths + " Ay";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(horizonLbl, w - padR - fm.stringWidth(horizonLbl), h - 4);

            g2.dispose();
        }
    }
}
