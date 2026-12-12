package com.fatura.ui;

import com.fatura.analytics.Insight;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.time.YearMonth;
import java.util.List;

public class SmartInsightsPanel extends JPanel {
    private final SmartAnalyzer analyzer;
    private final ViewportWidthPanel contentList;
    private final JScrollPane scrollPane;
    private int gridRow = 0;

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
        healthCard.setMinimumSize(new Dimension(0, 275));

        JPanel healthHeader = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        healthHeader.setOpaque(false);
        healthHeader.add(new VectorIcon(VectorIcon.Type.HEALTH, 18, health.color));
        JLabel lblHealthTitle = new JLabel("Finansal Sağlık Skoru (0–100)");
        lblHealthTitle.setFont(Theme.FONT_SUBTITLE);
        lblHealthTitle.setForeground(Theme.TEXT_PRIMARY);
        healthHeader.add(lblHealthTitle);
        healthCard.add(healthHeader, BorderLayout.NORTH);

        HealthScoreGauge healthGauge = new HealthScoreGauge();
        healthGauge.setPreferredSize(new Dimension(190, 148));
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
        simulatorPanel.setMinimumSize(new Dimension(0, 275));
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
                ? "Bütçe Dahilinde (" + Theme.formatCurrency(netBudgetDiff) + " pay)"
                : "Bütçe Aşımı Riski (+" + Theme.formatCurrency(-netBudgetDiff) + ")");
        pBadge.setFont(Theme.FONT_SMALL_BOLD);
        pBadge.setForeground(netBudgetDiff >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_WARNING);
        projTop.add(pBadge, BorderLayout.EAST);
        projStrip.add(projTop, BorderLayout.NORTH);

        JPanel projGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        projGrid.setOpaque(false);
        projGrid.add(buildProjMetric("Gerçekleşen (" + proj.actualCategories.size() + " kat.)", Theme.formatCurrency(proj.actualSpent), Theme.TEXT_PRIMARY));
        projGrid.add(buildProjMetric("Eksik Aktif Tahmin (3 Ay)", "+" + Theme.formatCurrency(proj.estimatedRemaining), Theme.ACCENT_WARNING));
        projGrid.add(buildProjMetric("Ay Sonu Tahmini", Theme.formatCurrency(proj.projectedTotal), Theme.PRIMARY_BLUE));
        projGrid.add(buildProjMetric("Net Bütçe Farkı",
                (netBudgetDiff >= 0 ? "+" + Theme.formatCurrency(netBudgetDiff) : "-" + Theme.formatCurrency(-netBudgetDiff)),
                netBudgetDiff >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER));
        projStrip.add(projGrid, BorderLayout.CENTER);
        addRowComponent(projStrip, 12);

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
            safeCard.setCardBorderColor(Theme.ACCENT_GREEN);
            safeCard.setCardBackground(new Color(0x06, 0x4E, 0x3B, 100));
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
        card.setCardBackground(insight.getSeverity().getBgTint());
        card.setCardBorderColor(insight.getSeverity().getAccentColor());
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
        msgArea.setForeground(new Color(0xE2, 0xE8, 0xF0));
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
}
