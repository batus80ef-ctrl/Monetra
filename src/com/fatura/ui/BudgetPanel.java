package com.fatura.ui;

import com.fatura.analytics.CategoryBudgetStatus;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Bill;
import com.fatura.model.BudgetLimit;
import com.fatura.model.Category;
import com.fatura.storage.CsvRepository;
import com.fatura.ui.components.*;
import com.fatura.ui.dialog.BudgetLimitDialog;
import com.fatura.ui.dialog.ModernInputDialog;
import com.fatura.ui.dialog.ModernMessageDialog;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class BudgetPanel extends JPanel {
    private final SmartAnalyzer analyzer;
    private final CsvRepository repository;
    private final Frame ownerFrame;

    private ModernComboBox<String> cmbPeriod;
    private final List<YearMonth> periodList = new ArrayList<>();
    private YearMonth selectedPeriod = null;
    private boolean updatingPeriods = false;

    private final ViewportWidthPanel cardsGrid;
    private JLabel lblTotalSummary;
    private Runnable onNavigateToInsights;

    public BudgetPanel(SmartAnalyzer analyzer, CsvRepository repository, Frame ownerFrame) {
        this.analyzer = analyzer;
        this.repository = repository;
        this.ownerFrame = ownerFrame;

        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 24, 20, 24));

        // TOP: Header Title + Period Selector + "+ Yeni Kategori Limiti" Button
        JPanel headerPanel = new JPanel(new BorderLayout(12, 0));
        headerPanel.setOpaque(false);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);

        JLabel lblTitle = new JLabel("Bütçe Limitleri & Akıllı Uyarılar");
        lblTitle.setFont(Theme.FONT_TITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Sabit giderlerde aşım olmadıkça normal görünüm; değişken giderlerde %80 ve %100 eşik uyarısı.");
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.TEXT_MUTED);

        titleBlock.add(lblTitle);
        titleBlock.add(lblSub);
        headerPanel.add(titleBlock, BorderLayout.WEST);

        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightBox.setOpaque(false);

        JLabel lblPeriodIcon = new JLabel();
        lblPeriodIcon.setIcon(new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                VectorIcons.paintIcon((Graphics2D) g, VectorIcon.Type.CALENDAR, 16, 16, Theme.PRIMARY_BLUE);
            }
            @Override
            public int getIconWidth() { return 16; }
            @Override
            public int getIconHeight() { return 16; }
        });
        rightBox.add(lblPeriodIcon);

        cmbPeriod = new ModernComboBox<>();
        cmbPeriod.setPreferredSize(new Dimension(170, 36));
        cmbPeriod.setMinimumSize(new Dimension(165, 36));
        cmbPeriod.addActionListener(e -> onPeriodSelected());
        rightBox.add(cmbPeriod);

        ModernButton btnNewLimit = new ModernButton("Yeni Kategori Limiti", ModernButton.Style.PRIMARY, VectorIcon.Type.ADD);
        btnNewLimit.addActionListener(e -> openNewLimitDialog());
        rightBox.add(btnNewLimit);

        headerPanel.add(rightBox, BorderLayout.EAST);
        add(headerPanel, BorderLayout.NORTH);

        // Center container
        JPanel centerContainer = new JPanel(new BorderLayout(0, 16));
        centerContainer.setOpaque(false);

        ModernCard summaryCard = new ModernCard(20);
        summaryCard.setCornerRadius(16);
        summaryCard.setLayout(new BorderLayout(12, 0));
        summaryCard.setPreferredSize(new Dimension(0, 62));

        lblTotalSummary = new JLabel("Toplam Bütçe Özeti Yükleniyor...");
        lblTotalSummary.setFont(Theme.FONT_BODY_BOLD);
        lblTotalSummary.setForeground(Theme.TEXT_PRIMARY);
        summaryCard.add(lblTotalSummary, BorderLayout.CENTER);

        centerContainer.add(summaryCard, BorderLayout.NORTH);

        // 2-Column Minimalist Bento Grid (16px gaps)
        cardsGrid = new ViewportWidthPanel(new GridLayout(0, 2, 16, 16));

        ViewportWidthPanel scrollContentWrapper = new ViewportWidthPanel(new BorderLayout());
        scrollContentWrapper.add(cardsGrid, BorderLayout.NORTH);

        JScrollPane scrollPane = new JScrollPane(
                scrollContentWrapper,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(null);
        scrollPane.getVerticalScrollBar().setUI(new ModernScrollBarUI());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        centerContainer.add(scrollPane, BorderLayout.CENTER);
        add(centerContainer, BorderLayout.CENTER);

        initPeriods(null);
        refresh();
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
        if (analyzer == null || repository == null) return;
        cardsGrid.removeAll();

        List<YearMonth> available = analyzer.getAvailableYearMonths();
        if (available.size() != periodList.size() - 1) {
            initPeriods(selectedPeriod);
        }

        double totalSpent = analyzer.getSpendingForPeriod(selectedPeriod);
        double totalBudget = analyzer.getTotalMonthlyBudget();
        double totalPct = totalBudget > 0 ? (totalSpent / totalBudget) * 100.0 : 0.0;

        String periodLabel = (selectedPeriod != null)
                ? selectedPeriod.format(SmartAnalyzer.MONTH_FULL_FORMATTER)
                : "Tüm Dönemler";

        lblTotalSummary.setText(String.format(
                "Dönem (%s) — Toplam Harcama: %s  |  Tanımlı Aylık Limit: %s  |  Bütçe Kullanımı: %s",
                periodLabel,
                Theme.displayCurrency(totalSpent),
                Theme.displayCurrency(totalBudget),
                Theme.formatPercent(totalPct)
        ));

        List<CategoryBudgetStatus> statuses = analyzer.getCategoryBudgetStatusesForPeriod(selectedPeriod);
        for (CategoryBudgetStatus st : statuses) {
            cardsGrid.add(createCompactBudgetCard(st));
        }

        // 8th slot -> Symmetric 4x2 macOS Bento Summary Card: Bütçe & Nakit Koruma Özeti
        cardsGrid.add(createCashProtectionSummaryCard(statuses, totalBudget));

        cardsGrid.revalidate();
        cardsGrid.repaint();
    }

    public void setOnNavigateToInsights(Runnable onNavigateToInsights) {
        this.onNavigateToInsights = onNavigateToInsights;
    }

    private ModernCard createCashProtectionSummaryCard(List<CategoryBudgetStatus> statuses, double totalBudget) {
        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setBottomGlowColor(Theme.PRIMARY_BLUE);
        card.setPreferredSize(new Dimension(0, 130));
        card.setMinimumSize(new Dimension(0, 126));
        card.setLayout(new BorderLayout(0, 8));

        double totalIncome = analyzer.getIncomeForPeriod(selectedPeriod);
        double unallocatedCash = totalIncome - totalBudget;

        JPanel topRow = new JPanel(new BorderLayout(6, 0));
        topRow.setOpaque(false);

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        leftTitle.setOpaque(false);
        leftTitle.add(VectorIcons.createAccentBadge(VectorIcon.Type.WALLET, Theme.PRIMARY_BLUE, 26));
        JLabel lblTitle = new JLabel("Bütçe & Nakit Koruma Özeti");
        lblTitle.setFont(Theme.FONT_HEADER);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        leftTitle.add(lblTitle);
        topRow.add(leftTitle, BorderLayout.WEST);

        ModernButton btnDetails = new ModernButton("Akıllı Analiz", ModernButton.Style.GHOST, VectorIcon.Type.ANALYTICS);
        btnDetails.setFont(Theme.FONT_SMALL_BOLD);
        btnDetails.setForeground(Theme.PRIMARY_BLUE);
        btnDetails.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        btnDetails.addActionListener(e -> {
            if (onNavigateToInsights != null) onNavigateToInsights.run();
        });
        topRow.add(btnDetails, BorderLayout.EAST);
        card.add(topRow, BorderLayout.NORTH);

        JPanel midGrid = new JPanel(new GridLayout(1, 3, 10, 0));
        midGrid.setOpaque(false);
        midGrid.add(buildCompactStat("Toplam Gelir", Theme.displayCurrency(totalIncome), Theme.PRIMARY_BLUE));
        midGrid.add(buildCompactStat("Bütçe Tavanı", Theme.displayCurrency(totalBudget), Theme.TEXT_PRIMARY));
        midGrid.add(buildCompactStat("Bütçe Dışı Pay", Theme.displayCurrency(unallocatedCash),
                unallocatedCash >= 0 ? Theme.ACCENT_GREEN : Theme.ACCENT_DANGER));
        card.add(midGrid, BorderLayout.CENTER);

        StringBuilder critText = new StringBuilder("Kritik Takip: ");
        int shown = 0;
        for (CategoryBudgetStatus st : statuses) {
            if (st.getLevel() == CategoryBudgetStatus.Level.DANGER || st.getLevel() == CategoryBudgetStatus.Level.WARNING) {
                if (shown > 0) critText.append(" • ");
                critText.append(st.getCategory().getDisplayName())
                        .append(" (").append(Theme.formatPercent(st.getPercentage())).append(")");
                shown++;
                if (shown >= 2) break;
            }
        }
        if (shown == 0) critText.append("Tüm kategoriler güvenli bölgede");

        JLabel lblCrit = new JLabel(critText.toString());
        lblCrit.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        lblCrit.setForeground(shown > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        card.add(lblCrit, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildCompactStat(String title, String val, Color color) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        JLabel l1 = new JLabel(title);
        l1.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
        l1.setForeground(Theme.TEXT_MUTED);
        JLabel l2 = new JLabel(val);
        l2.setFont(Theme.FONT_SMALL_BOLD);
        l2.setForeground(color);
        p.add(l1, BorderLayout.NORTH);
        p.add(l2, BorderLayout.CENTER);
        return p;
    }

    private ModernCard createCompactBudgetCard(CategoryBudgetStatus st) {
        ModernCard card = new ModernCard(20);
        card.setCornerRadius(16);
        card.setHoverEnabled(true);
        card.setPreferredSize(new Dimension(0, 130));
        card.setMinimumSize(new Dimension(0, 126));

        Color statusColor;
        String statusText;
        String pctStr = Theme.formatPercent(st.getPercentage());

        if (st.getLevel() == CategoryBudgetStatus.Level.DANGER) {
            statusColor = Theme.ACCENT_DANGER;
            statusText = "AŞILDI (" + pctStr + ")";
            card.setCardBorderColor(VisualKit.withAlpha(Theme.ACCENT_DANGER, 64));
            card.setBottomGlowColor(Theme.ACCENT_DANGER);
            card.setBorderWidth(1);
        } else if (st.getLevel() == CategoryBudgetStatus.Level.WARNING) {
            statusColor = Theme.ACCENT_WARNING;
            statusText = "UYARI (" + pctStr + ")";
            card.setCardBorderColor(VisualKit.withAlpha(Theme.ACCENT_WARNING, 56));
            card.setBottomGlowColor(Theme.ACCENT_WARNING);
            card.setBorderWidth(1);
        } else {
            statusColor = Theme.ACCENT_GREEN;
            statusText = st.isFixedCategory()
                    ? "Sabit / Normal (" + pctStr + ")"
                    : "Normal (" + pctStr + ")";
        }

        card.setLayout(new BorderLayout(0, 6));

        // Top Row: 28x28 Category VectorIcons Badge + Name + Frosted Status Pill | Edit Icon Button
        JPanel topRow = new JPanel(new BorderLayout(6, 0));
        topRow.setOpaque(false);

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        leftTitle.setOpaque(false);
        leftTitle.add(VectorIcons.createCategoryBadge(st.getCategory(), 26));

        JLabel lblCat = new JLabel(st.getCategory().getDisplayName());
        lblCat.setFont(Theme.FONT_HEADER);
        lblCat.setForeground(Theme.TEXT_PRIMARY);
        leftTitle.add(lblCat);

        JLabel badge = new JLabel(statusText) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(VisualKit.withAlpha(statusColor, 32));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(VisualKit.withAlpha(statusColor, 130));
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        badge.setForeground(statusColor);
        badge.setOpaque(false);
        badge.setBorder(BorderFactory.createEmptyBorder(2, 7, 2, 7));
        leftTitle.add(badge);

        topRow.add(leftTitle, BorderLayout.WEST);

        ModernButton btnEdit = new ModernButton("Düzenle", ModernButton.Style.GHOST, VectorIcon.Type.EDIT);
        btnEdit.setFont(Theme.FONT_SMALL_BOLD);
        btnEdit.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        btnEdit.addActionListener(e -> promptEditLimit(st.getCategory(), st.getLimit()));
        topRow.add(btnEdit, BorderLayout.EAST);

        card.add(topRow, BorderLayout.NORTH);

        // Center: Inner-shadowed capsule progress bar + glowing fill + 80% warning threshold notch
        JPanel progressBar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);

                int w = getWidth();
                int h = 8;
                int y = (getHeight() - h) / 2;
                int arc = h;
                if (w <= 8) {
                    g2.dispose();
                    return;
                }

                // Inner-shadowed track
                g2.setColor(Theme.TRACK_BG);
                g2.fillRoundRect(0, y, w, h, arc, arc);
                g2.setColor(Theme.TRACK_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, y, w - 1, h - 1, arc, arc);

                double clamped = Math.min(Math.max(st.getPercentage(), 0.0), 100.0);
                int fillW = (int) Math.round((clamped / 100.0) * w);

                if (fillW > 2) {
                    g2.setColor(VisualKit.withAlpha(statusColor, 55));
                    g2.fillRoundRect(0, y - 2, fillW, h + 4, arc + 4, arc + 4);

                    Shape oldClip = g2.getClip();
                    g2.clip(new RoundRectangle2D.Double(0, y, fillW, h, arc, arc));
                    g2.setPaint(new GradientPaint(0, y, statusColor.darker(), fillW, y, statusColor.brighter()));
                    g2.fillRect(0, y, fillW, h);
                    g2.setColor(new Color(255, 255, 255, 70));
                    g2.fillRect(2, y + 1, Math.max(0, fillW - 4), 2);
                    g2.setClip(oldClip);
                }

                // 80% warning threshold notch
                int x80 = (int) Math.round(w * 0.80);
                g2.setColor(Theme.isLightMode() ? new Color(15, 23, 42, 165) : new Color(248, 250, 252, 185));
                g2.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x80, y - 2, x80, y + h + 2);

                g2.dispose();
            }
        };
        progressBar.setOpaque(false);
        progressBar.setPreferredSize(new Dimension(0, 14));
        progressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 14));
        card.add(progressBar, BorderLayout.CENTER);

        JPanel bottomRow = new JPanel(new BorderLayout());
        bottomRow.setOpaque(false);

        JLabel lblAmounts = new JLabel(Theme.displayCurrency(st.getSpent()) + " / " + Theme.displayCurrency(st.getLimit()));
        lblAmounts.setFont(Theme.FONT_SMALL);
        lblAmounts.setForeground(Theme.TEXT_SECONDARY);
        bottomRow.add(lblAmounts, BorderLayout.WEST);

        String diffText = (st.getLevel() == CategoryBudgetStatus.Level.DANGER)
                ? "Aşım: +" + Theme.displayCurrency(st.getOverrun())
                : "Kalan: " + Theme.displayCurrency(st.getRemaining());

        JLabel lblDiff = new JLabel(diffText);
        lblDiff.setFont(Theme.FONT_SMALL_BOLD);
        lblDiff.setForeground(statusColor);
        bottomRow.add(lblDiff, BorderLayout.EAST);

        card.add(bottomRow, BorderLayout.SOUTH);
        return card;
    }

    private void openNewLimitDialog() {
        Map<Category, Double> currentMap = new EnumMap<>(Category.class);
        for (Map.Entry<Category, BudgetLimit> e : repository.getBudgetLimits().entrySet()) {
            currentMap.put(e.getKey(), e.getValue().getMonthlyLimit());
        }

        BudgetLimitDialog dlg = new BudgetLimitDialog(ownerFrame, currentMap);
        dlg.showModal();
        if (dlg.isConfirmed() && dlg.getSelectedCategory() != null) {
            repository.setBudgetLimit(dlg.getSelectedCategory(), dlg.getSelectedLimit());
            ToastManager.show(this, "Bütçe Limiti Kaydedildi",
                    dlg.getSelectedCategory().getDisplayName() + ": " + Theme.formatCurrency(dlg.getSelectedLimit()),
                    ToastManager.ToastType.SUCCESS);
        }
    }

    private void promptEditLimit(Category category, double currentLimit) {
        String input = ModernInputDialog.show(
                ownerFrame,
                "Bütçe Limitini Güncelle",
                category.getDisplayName() + " kategorisi için yeni aylık limiti giriniz (₺):",
                String.format(Theme.TR_LOCALE, "%.2f", currentLimit)
        );

        if (input != null && !input.trim().isEmpty()) {
            try {
                double newLimit = Bill.parseFlexibleAmount(input);
                if (newLimit < 0) {
                    ModernMessageDialog.show(ownerFrame, "Geçersiz Tutar", "Bütçe limiti sıfır veya pozitif bir sayı olmalıdır.", ModernMessageDialog.Type.WARNING);
                    return;
                }
                repository.setBudgetLimit(category, newLimit);
                ToastManager.show(this, "Bütçe Güncellendi",
                        category.getDisplayName() + " limiti " + Theme.formatCurrency(newLimit) + " yapıldı.",
                        ToastManager.ToastType.SUCCESS);
            } catch (NumberFormatException ex) {
                ModernMessageDialog.show(ownerFrame, "Format Hatası", "Lütfen geçerli bir sayı giriniz (Örn: 1500,00).", ModernMessageDialog.Type.ERROR);
            }
        }
    }
}
