package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.Map;

public class SavingsSimulatorPanel extends ModernCard {
    private final SmartAnalyzer analyzer;
    private YearMonth currentPeriod;

    private final Map<Category, JSlider> sliderMap = new EnumMap<>(Category.class);
    private final Map<Category, JLabel> valueLabelMap = new EnumMap<>(Category.class);
    private final Map<Category, JLabel> savingLabelMap = new EnumMap<>(Category.class);

    private JLabel lblMonthlySavingsValue;
    private JLabel lblAnnualSavingsValue;
    private JLabel lblNewMonthlyTotal;

    public SavingsSimulatorPanel(SmartAnalyzer analyzer) {
        super(18);
        this.analyzer = analyzer;
        this.currentPeriod = analyzer.getCurrentYearMonth();

        setLayout(new BorderLayout(0, 12));
        initUI();
        recalculate();
    }

    private void initUI() {
        // Header Row
        JPanel headerRow = new JPanel(new BorderLayout(8, 0));
        headerRow.setOpaque(false);

        JPanel titleBlock = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleBlock.setOpaque(false);
        titleBlock.add(new VectorIcon(VectorIcon.Type.SAVINGS, 20, Theme.ACCENT_GREEN));

        JPanel textBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        textBlock.setOpaque(false);
        JLabel title = new JLabel("Tasarruf Simülatörü");
        title.setFont(Theme.FONT_SUBTITLE);
        title.setForeground(Theme.TEXT_PRIMARY);

        JLabel sub = new JLabel("Aylık ve 12 aylık tasarrufu test edin (%0–%40).");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);

        textBlock.add(title);
        textBlock.add(sub);
        titleBlock.add(textBlock);
        headerRow.add(titleBlock, BorderLayout.CENTER);

        JPanel presetBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        presetBox.setOpaque(false);

        ModernButton btnPreset = new ModernButton("%15 Uygula", ModernButton.Style.SECONDARY);
        btnPreset.addActionListener(e -> applyPreset(15));

        ModernButton btnReset = new ModernButton("Sıfırla", ModernButton.Style.GHOST);
        btnReset.addActionListener(e -> applyPreset(0));

        presetBox.add(btnPreset);
        presetBox.add(btnReset);
        headerRow.add(presetBox, BorderLayout.EAST);

        add(headerRow, BorderLayout.NORTH);

        // Center: 5 Sliders (Elektrik, Doğalgaz, Su, İnternet, Telefon)
        JPanel slidersPanel = new JPanel();
        slidersPanel.setOpaque(false);
        slidersPanel.setLayout(new BoxLayout(slidersPanel, BoxLayout.Y_AXIS));

        Category[] simCategories = {
                Category.ELEKTRIK,
                Category.DOGALGAZ,
                Category.SU,
                Category.INTERNET,
                Category.TELEFON
        };

        for (Category cat : simCategories) {
            slidersPanel.add(createCategorySliderRow(cat));
            slidersPanel.add(Box.createVerticalStrut(4));
        }

        add(slidersPanel, BorderLayout.CENTER);

        // Bottom: Live Output Summary Strip (Aylık Tasarruf + 12 Aylık Kümülatif Tasarruf + Yeni Toplam)
        ModernCard outputStrip = new ModernCard(12);
        outputStrip.setCornerRadius(14);
        outputStrip.setCardBackground(Theme.BG_DARK);
        outputStrip.setCardBorderColor(Theme.ACCENT_GREEN);
        outputStrip.setBorderWidth(1);
        outputStrip.setLayout(new GridLayout(1, 3, 12, 0));

        // 1. Aylık Tasarruf
        JPanel col1 = new JPanel(new GridLayout(2, 1, 0, 2));
        col1.setOpaque(false);
        JLabel l1 = new JLabel("Aylık Tasarruf");
        l1.setFont(Theme.FONT_SMALL_BOLD);
        l1.setForeground(Theme.TEXT_SECONDARY);
        lblMonthlySavingsValue = new JLabel(Theme.formatCurrency(0.0));
        lblMonthlySavingsValue.setFont(Theme.FONT_HEADER);
        lblMonthlySavingsValue.setForeground(Theme.ACCENT_GREEN);
        col1.add(l1);
        col1.add(lblMonthlySavingsValue);

        // 2. 12 Aylık Kümülatif Tasarruf
        JPanel col2 = new JPanel(new GridLayout(2, 1, 0, 2));
        col2.setOpaque(false);
        JLabel l2 = new JLabel("12 Aylık Kümülatif Tasarruf");
        l2.setFont(Theme.FONT_SMALL_BOLD);
        l2.setForeground(Theme.TEXT_SECONDARY);
        lblAnnualSavingsValue = new JLabel(Theme.formatCurrency(0.0));
        lblAnnualSavingsValue.setFont(Theme.FONT_HEADER);
        lblAnnualSavingsValue.setForeground(Theme.PRIMARY_BLUE);
        col2.add(l2);
        col2.add(lblAnnualSavingsValue);

        // 3. Yeni Aylık Toplam Gider
        JPanel col3 = new JPanel(new GridLayout(2, 1, 0, 2));
        col3.setOpaque(false);
        JLabel l3 = new JLabel("Simüle Edilen Aylık Gider");
        l3.setFont(Theme.FONT_SMALL_BOLD);
        l3.setForeground(Theme.TEXT_SECONDARY);
        lblNewMonthlyTotal = new JLabel(Theme.formatCurrency(0.0));
        lblNewMonthlyTotal.setFont(Theme.FONT_HEADER);
        lblNewMonthlyTotal.setForeground(Theme.TEXT_PRIMARY);
        col3.add(l3);
        col3.add(lblNewMonthlyTotal);

        outputStrip.add(col1);
        outputStrip.add(col2);
        outputStrip.add(col3);

        add(outputStrip, BorderLayout.SOUTH);
    }

    private JPanel createCategorySliderRow(Category cat) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        // Left: Dot + Name
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(115, 30));

        JPanel dot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(cat.getColor());
                g2.fillOval(0, 3, 10, 10);
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(10, 16));
        left.add(dot);

        JLabel lblName = new JLabel(cat.getDisplayName());
        lblName.setFont(Theme.FONT_BODY_BOLD);
        lblName.setForeground(Theme.TEXT_PRIMARY);
        left.add(lblName);
        row.add(left, BorderLayout.WEST);

        // Center: Slider (0% - 40%)
        JSlider slider = new JSlider(0, 40, 0);
        slider.setOpaque(false);
        slider.setFocusable(false);
        slider.setUI(new CustomSliderUI(slider, cat.getColor()));
        slider.addChangeListener(e -> recalculate());
        sliderMap.put(cat, slider);
        row.add(slider, BorderLayout.CENTER);

        // Right: % and TL saving
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(150, 30));

        JLabel lblPct = new JLabel(Theme.formatPercent(0.0));
        lblPct.setFont(Theme.FONT_SMALL_BOLD);
        lblPct.setForeground(Theme.TEXT_MUTED);
        valueLabelMap.put(cat, lblPct);
        right.add(lblPct);

        JLabel lblSaving = new JLabel("(" + Theme.formatCurrency(0.0) + ")");
        lblSaving.setFont(Theme.FONT_SMALL);
        lblSaving.setForeground(Theme.TEXT_MUTED);
        savingLabelMap.put(cat, lblSaving);
        right.add(lblSaving);

        row.add(right, BorderLayout.EAST);
        return row;
    }

    public void setPeriod(YearMonth period) {
        this.currentPeriod = period;
        recalculate();
    }

    public void recalculate() {
        if (analyzer == null) return;

        Map<Category, Double> currentSpent = analyzer.getCategorySpendingForPeriod(currentPeriod);
        Map<Category, Double> reductions = new EnumMap<>(Category.class);

        for (Map.Entry<Category, JSlider> entry : sliderMap.entrySet()) {
            Category cat = entry.getKey();
            int pct = entry.getValue().getValue();
            reductions.put(cat, (double) pct);

            double catAmt = currentSpent.getOrDefault(cat, 0.0);
            double catSaving = catAmt * (pct / 100.0);

            JLabel lblPct = valueLabelMap.get(cat);
            if (lblPct != null) {
                lblPct.setText(pct > 0 ? "-" + Theme.formatPercent(pct) : Theme.formatPercent(0));
                lblPct.setForeground(pct > 0 ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
            }

            JLabel lblSaving = savingLabelMap.get(cat);
            if (lblSaving != null) {
                lblSaving.setText("(" + Theme.formatCurrency(catSaving) + ")");
                lblSaving.setForeground(pct > 0 ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
            }
        }

        double monthlySavings = analyzer.calculateSimulatedSavings(currentPeriod, reductions);
        double annualSavings = monthlySavings * 12.0;
        double newTotal = analyzer.calculateSimulatedSpending(currentPeriod, reductions);

        lblMonthlySavingsValue.setText("+" + Theme.formatCurrency(monthlySavings));
        lblAnnualSavingsValue.setText("+" + Theme.formatCurrency(annualSavings));
        lblNewMonthlyTotal.setText(Theme.formatCurrency(newTotal));
    }

    private void applyPreset(int pct) {
        for (JSlider slider : sliderMap.values()) {
            slider.setValue(pct);
        }
        recalculate();
    }

    private static class CustomSliderUI extends BasicSliderUI {
        private final Color trackAccent;

        public CustomSliderUI(JSlider b, Color accent) {
            super(b);
            this.trackAccent = (accent != null) ? accent : Theme.PRIMARY_BLUE;
        }

        @Override
        public void paintTrack(Graphics g) {
            Theme.setupAntiAliasing(g);
            Graphics2D g2 = (Graphics2D) g;
            Rectangle track = trackRect;
            int cy = track.y + track.height / 2;

            g2.setColor(new Color(0x33, 0x41, 0x55));
            g2.fillRoundRect(track.x, cy - 3, track.width, 6, 4, 4);

            int thumbX = thumbRect.x + thumbRect.width / 2;
            int activeW = Math.max(0, thumbX - track.x);
            g2.setColor(trackAccent);
            g2.fillRoundRect(track.x, cy - 3, activeW, 6, 4, 4);
        }

        @Override
        public void paintThumb(Graphics g) {
            Theme.setupAntiAliasing(g);
            Graphics2D g2 = (Graphics2D) g;
            Rectangle thumb = thumbRect;

            int cx = thumb.x + thumb.width / 2;
            int cy = thumb.y + thumb.height / 2;
            int r = 7;

            g2.setColor(trackAccent);
            g2.fillOval(cx - r, cy - r, r * 2, r * 2);

            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        }

        @Override
        public Dimension getThumbSize() {
            return new Dimension(16, 16);
        }
    }
}
