package com.fatura.ui;

import com.fatura.analytics.Insight;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.SavingsGoal;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.components.*;
import com.fatura.ui.dialog.ModalSheetHelper;
import com.fatura.ui.dialog.ModernMessageDialog;

import javax.swing.*;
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
        setLayout(new BorderLayout(0, 14));
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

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
        ModernCard healthCard = new ModernCard(14);
        healthCard.setCornerRadius(16);
        healthCard.setHoverEnabled(true);
        healthCard.setLayout(new BorderLayout(0, 6));
        healthCard.setMinimumSize(new Dimension(0, 352));
        healthCard.setPreferredSize(new Dimension(0, 358));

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

        addRowComponent(topTwoCol, 10);

        // 2. COMPACT SINGLE-ROW CATEGORY-BASED MONTH-END PROJECTION STRIP (Visible alongside top 2 cards!)
        GlassCard projStrip = new GlassCard(12);
        projStrip.setCornerRadius(16);
        projStrip.setHoverEnabled(true);
        projStrip.setLayout(new BorderLayout(12, 4));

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
        addRowComponent(projStrip, 10);

        // 3. GOALS TIME MACHINE (hedefler.csv) & SUBSCRIPTION LEAK / PERSONAL INFLATION ROW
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

        // 4. CRISIS STRESS TEST (%0-%50 INFLATION SHOCK) & 50/30/20 BALANCE BAR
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
        JLabel title = new JLabel("Abonelik & Fatura Enflasyonu");
        title.setFont(Theme.FONT_SUBTITLE);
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

    private GlassCard createCrisisAndRuleStrip(YearMonth currentMonth) {
        GlassCard card = new GlassCard(14);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setLayout(new BorderLayout(0, 8));

        double baseSpent = analyzer.getSpendingForPeriod(currentMonth);
        double income = analyzer.getIncomeForPeriod(currentMonth);
        double liquid = analyzer.getTotalBankAndCashBalance();
        SmartAnalyzer.BudgetRuleBreakdown rule = analyzer.getBudgetRuleBreakdown(currentMonth);

        JPanel topRow = new JPanel(new BorderLayout(10, 0));
        topRow.setOpaque(false);
        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.WARNING, Theme.ACCENT_DANGER, 24));
        JLabel lTitle = new JLabel("Kriz & Enflasyon Stres Testi (%0 – %50 Zam Simülasyonu)");
        lTitle.setFont(Theme.FONT_BODY_BOLD);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        titleLeft.add(lTitle);
        topRow.add(titleLeft, BorderLayout.WEST);

        JLabel lRule = new JLabel(String.format(Theme.TR_LOCALE,
                "50/30/20 Dengesi  •  İhtiyaç: %%%.0f (Hedef %%50)  •  İstek: %%%.0f (Hedef %%30)  •  Tasarruf: %%%.0f (Hedef %%20)",
                rule.needsPct, rule.wantsPct, rule.savingsPct));
        lRule.setFont(Theme.FONT_SMALL_BOLD);
        lRule.setForeground(Theme.PRIMARY_BLUE);
        topRow.add(lRule, BorderLayout.EAST);
        card.add(topRow, BorderLayout.NORTH);

        JPanel bodyGrid = new JPanel(new GridBagLayout());
        bodyGrid.setOpaque(false);
        GridBagConstraints bg = new GridBagConstraints();
        bg.fill = GridBagConstraints.HORIZONTAL;
        bg.gridy = 0;

        JSlider sldShock = new JSlider(0, 50, 0);
        sldShock.setOpaque(false);
        sldShock.setFocusable(false);
        sldShock.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sldShock.setUI(new SavingsSimulatorPanel.MacSliderUI(sldShock, Theme.ACCENT_DANGER));

        JLabel lblShockPct = new JLabel("%0 Zam");
        lblShockPct.setFont(Theme.FONT_BODY_BOLD);
        lblShockPct.setForeground(Theme.ACCENT_WARNING);
        lblShockPct.setPreferredSize(new Dimension(76, 26));

        JLabel lblShockedCost = new JLabel(Theme.displayCurrency(baseSpent));
        lblShockedCost.setFont(Theme.FONT_BODY_BOLD);
        lblShockedCost.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblShockedNet = new JLabel(Theme.displayCurrency(income - baseSpent));
        lblShockedNet.setFont(Theme.FONT_BODY_BOLD);
        lblShockedNet.setForeground((income - baseSpent) >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);

        JLabel lblShockedRunway = new JLabel(String.format(Theme.TR_LOCALE, "%.1f Ay", analyzer.getFinancialRunwayMonths()));
        lblShockedRunway.setFont(Theme.FONT_BODY_BOLD);
        lblShockedRunway.setForeground(Theme.PRIMARY_BLUE);

        sldShock.addChangeListener(e -> {
            int pct = sldShock.getValue();
            double stressedSpent = baseSpent * (1.0 + pct / 100.0);
            double stressedNet = income - stressedSpent;
            double stressedRunway = (stressedSpent > 0 && liquid > 0) ? (liquid / stressedSpent) : 0.0;

            lblShockPct.setText("%" + pct + " Zam");
            lblShockPct.setForeground(pct >= 30 ? Theme.ACCENT_DANGER : (pct > 0 ? Theme.ACCENT_WARNING : Theme.TEXT_MUTED));
            lblShockedCost.setText(Theme.displayCurrency(stressedSpent));
            lblShockedNet.setText((stressedNet >= 0 && !Theme.isPrivacyMode() ? "+" : "") + Theme.displayCurrency(stressedNet));
            lblShockedNet.setForeground(stressedNet >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER);
            lblShockedRunway.setText(String.format(Theme.TR_LOCALE, "%.1f Ay (%d g)", stressedRunway, (int) Math.round(stressedRunway * 30.0)));
            lblShockedRunway.setForeground(stressedRunway >= 2.0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
        });

        bg.gridx = 0; bg.weightx = 0.38; bg.insets = new Insets(0, 0, 0, 8);
        bodyGrid.add(sldShock, bg);
        bg.gridx = 1; bg.weightx = 0.08;
        bodyGrid.add(lblShockPct, bg);

        JPanel metrics = new JPanel(new GridLayout(1, 3, 12, 0));
        metrics.setOpaque(false);
        metrics.add(buildCrisisCell("Zamlı Aylık Gider", lblShockedCost));
        metrics.add(buildCrisisCell("Yeni Aylık Net Nakit", lblShockedNet));
        metrics.add(buildCrisisCell("Dayanma Süresi (Runway)", lblShockedRunway));
        bg.gridx = 2; bg.weightx = 0.54; bg.insets = new Insets(0, 8, 0, 0);
        bodyGrid.add(metrics, bg);

        card.add(bodyGrid, BorderLayout.CENTER);
        return card;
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
