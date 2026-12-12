package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Interactive Savings & 12-Month Cumulative Projection Simulator:
 * - macOS MacSliderUI (8px inner-shadowed glass track, glowing category fill, 18px bright white knob)
 * - Category VectorIcons badges + fixed-width right-aligned numbers (zero horizontal jitter)
 * - Live Current vs. Simulated Monthly Expense comparison bar
 */
public class SavingsSimulatorPanel extends ModernCard {
    private final SmartAnalyzer analyzer;
    private final Map<Category, JSlider> sliderMap = new EnumMap<>(Category.class);
    private final Map<Category, JLabel> valueLabelMap = new EnumMap<>(Category.class);
    private final Map<Category, JLabel> savingLabelMap = new EnumMap<>(Category.class);

    private JLabel lblMonthlySavingsValue;
    private JLabel lblAnnualSavingsValue;
    private JLabel lblNewMonthlyTotal;
    private JLabel lblComparisonCaption;
    private double currentBaseTotal = 0.0;
    private double simulatedNewTotal = 0.0;
    private JComponent comparisonBar;
    private YearMonth currentPeriod;
    private Consumer<Double> onSimulatorChanged;

    public SavingsSimulatorPanel(SmartAnalyzer analyzer) {
        super(18);
        this.analyzer = analyzer;
        this.currentPeriod = (analyzer != null) ? analyzer.getCurrentYearMonth() : YearMonth.now();
        setCornerRadius(16);
        setHoverEnabled(true);
        setMinimumSize(new Dimension(0, 352));
        setPreferredSize(new Dimension(0, 358));

        setLayout(new BorderLayout(0, 8));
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
            slidersPanel.add(Box.createVerticalStrut(2));
        }
        slidersPanel.setMinimumSize(new Dimension(0, 152));
        slidersPanel.setPreferredSize(new Dimension(0, 154));

        add(slidersPanel, BorderLayout.CENTER);

        // Bottom: Live Output Summary Strip + Current vs. Simulated Comparison Bar
        ModernCard outputStrip = new ModernCard(12);
        outputStrip.setCornerRadius(14);
        outputStrip.setCardBackground(new Color(0x0B, 0x11, 0x20));
        outputStrip.setCardBorderColor(VisualKit.withAlpha(Theme.ACCENT_GREEN, 130));
        outputStrip.setBorderWidth(1);
        outputStrip.setLayout(new BorderLayout(0, 8));

        JPanel metricsGrid = new JPanel(new GridLayout(1, 3, 12, 0));
        metricsGrid.setOpaque(false);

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

        metricsGrid.add(col1);
        metricsGrid.add(col2);
        metricsGrid.add(col3);
        outputStrip.add(metricsGrid, BorderLayout.CENTER);

        // Live Current vs. Simulated Comparison Bar
        JPanel compareBlock = new JPanel(new BorderLayout(0, 4));
        compareBlock.setOpaque(false);

        lblComparisonCaption = new JLabel("Mevcut vs. Simüle Edilen Gider (%0,0 azaltım)");
        lblComparisonCaption.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
        lblComparisonCaption.setForeground(Theme.TEXT_MUTED);
        compareBlock.add(lblComparisonCaption, BorderLayout.NORTH);

        comparisonBar = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);

                int w = getWidth();
                int h = 8;
                int y = (getHeight() - h) / 2;
                int arc = h;
                if (w < 10) {
                    g2.dispose();
                    return;
                }

                // 100% Current Base Track
                g2.setColor(new Color(0x1E, 0x29, 0x3B));
                g2.fillRoundRect(0, y, w, h, arc, arc);
                g2.setColor(new Color(0x33, 0x41, 0x55, 160));
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, y, w - 1, h - 1, arc, arc);

                double ratio = (currentBaseTotal > 0) ? Math.max(0.0, Math.min(1.0, simulatedNewTotal / currentBaseTotal)) : 1.0;
                int simW = (int) Math.round(ratio * w);

                if (simW > 2) {
                    boolean hasSaving = (currentBaseTotal - simulatedNewTotal) > 0.01;
                    Color leftC = hasSaving ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE;
                    Color rightC = hasSaving ? Theme.PRIMARY_BLUE : new Color(0x25, 0x63, 0xEB);
                    g2.setPaint(new GradientPaint(0, y, leftC, simW, y, rightC));
                    g2.fillRoundRect(0, y, simW, h, arc, arc);

                    g2.setColor(new Color(255, 255, 255, 65));
                    g2.fillRect(2, y + 1, Math.max(0, simW - 4), 2);
                }

                g2.dispose();
            }
        };
        comparisonBar.setOpaque(false);
        comparisonBar.setPreferredSize(new Dimension(0, 12));
        compareBlock.add(comparisonBar, BorderLayout.SOUTH);

        outputStrip.add(compareBlock, BorderLayout.SOUTH);
        add(outputStrip, BorderLayout.SOUTH);
    }

    private JPanel createCategorySliderRow(Category cat) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setPreferredSize(new Dimension(0, 28));
        row.setMinimumSize(new Dimension(0, 26));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));

        // Left: 22x22 VectorIcons badge + Category Name
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(122, 30));
        left.add(VectorIcons.createCategoryBadge(cat, 22));

        JLabel lblName = new JLabel(cat.getDisplayName());
        lblName.setFont(Theme.FONT_BODY_BOLD);
        lblName.setForeground(Theme.TEXT_PRIMARY);
        left.add(lblName);
        row.add(left, BorderLayout.WEST);

        // Center: MacSliderUI (0% - 40%)
        JSlider slider = new JSlider(0, 40, 0);
        slider.setOpaque(false);
        slider.setFocusable(false);
        slider.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        slider.setUI(new MacSliderUI(slider, cat.getColor()));
        slider.addChangeListener(e -> recalculate());
        sliderMap.put(cat, slider);
        row.add(slider, BorderLayout.CENTER);

        // Right: Fixed-width right-aligned % and TL labels (zero horizontal jitter)
        JPanel right = new JPanel(new BorderLayout(6, 0));
        right.setOpaque(false);
        right.setPreferredSize(new Dimension(162, 30));

        JLabel lblPct = new JLabel(Theme.formatPercent(0.0), SwingConstants.RIGHT);
        lblPct.setFont(Theme.FONT_SMALL_BOLD);
        lblPct.setForeground(Theme.TEXT_MUTED);
        lblPct.setPreferredSize(new Dimension(54, 24));
        valueLabelMap.put(cat, lblPct);
        right.add(lblPct, BorderLayout.WEST);

        JLabel lblSaving = new JLabel("(" + Theme.formatCurrency(0.0) + ")", SwingConstants.RIGHT);
        lblSaving.setFont(Theme.FONT_SMALL);
        lblSaving.setForeground(Theme.TEXT_MUTED);
        lblSaving.setPreferredSize(new Dimension(100, 24));
        savingLabelMap.put(cat, lblSaving);
        right.add(lblSaving, BorderLayout.CENTER);

        row.add(right, BorderLayout.EAST);
        return row;
    }

    public void setOnSimulatorChanged(Consumer<Double> onSimulatorChanged) {
        this.onSimulatorChanged = onSimulatorChanged;
    }

    public double getLastMonthlySavings() {
        return Math.max(0.0, currentBaseTotal - simulatedNewTotal);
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
                lblSaving.setText("(" + Theme.displayCurrency(catSaving) + ")");
                lblSaving.setForeground(pct > 0 ? Theme.ACCENT_GREEN : Theme.TEXT_MUTED);
            }
        }

        double monthlySavings = analyzer.calculateSimulatedSavings(currentPeriod, reductions);
        double annualSavings = monthlySavings * 12.0;
        double newTotal = analyzer.calculateSimulatedSpending(currentPeriod, reductions);
        double baseTotal = analyzer.getSpendingForPeriod(currentPeriod);

        this.currentBaseTotal = baseTotal;
        this.simulatedNewTotal = newTotal;

        lblMonthlySavingsValue.setText("+" + Theme.displayCurrency(monthlySavings));
        lblAnnualSavingsValue.setText("+" + Theme.displayCurrency(annualSavings));
        lblNewMonthlyTotal.setText(Theme.displayCurrency(newTotal));

        double totalReductionPct = (baseTotal > 0) ? (monthlySavings / baseTotal) * 100.0 : 0.0;
        lblComparisonCaption.setText(String.format("Mevcut (%s) vs. Simüle (%s) • Toplam Azaltım: %s",
                Theme.displayCurrency(baseTotal),
                Theme.displayCurrency(newTotal),
                Theme.formatPercent(totalReductionPct)));
        if (comparisonBar != null) {
            comparisonBar.repaint();
        }
        if (onSimulatorChanged != null) {
            onSimulatorChanged.accept(monthlySavings);
        }
    }

    private void applyPreset(int pct) {
        for (JSlider slider : sliderMap.values()) {
            slider.setValue(pct);
        }
        recalculate();
    }

    /**
     * macOS Sonoma / Sequoia custom slider UI:
     * 8px inner-shadowed dark glass track + vibrant category gradient fill + 18px white thumb with drop shadow.
     */
    public static class MacSliderUI extends BasicSliderUI {
        private final Color trackAccent;

        public MacSliderUI(JSlider b, Color accent) {
            super(b);
            this.trackAccent = (accent != null) ? accent : Theme.PRIMARY_BLUE;
        }

        @Override
        public void paintFocus(Graphics g) {
            // Suppress dotted Swing focus rectangle
        }

        @Override
        public void paintTrack(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            Rectangle track = trackRect;
            int trackH = 8;
            int y = track.y + (track.height - trackH) / 2;
            int arc = trackH;

            // Inner-shadowed dark glass track groove
            RoundRectangle2D groove = new RoundRectangle2D.Double(track.x, y, track.width, trackH, arc, arc);
            g2.setColor(new Color(0x09, 0x0E, 0x1A));
            g2.fill(groove);

            g2.setColor(new Color(0x23, 0x31, 0x4C));
            g2.setStroke(new BasicStroke(1.0f));
            g2.draw(new RoundRectangle2D.Double(track.x + 0.5, y + 0.5, track.width - 1, trackH - 1, arc, arc));

            // Glowing active category gradient fill
            int thumbCenter = thumbRect.x + thumbRect.width / 2;
            int activeW = Math.max(0, Math.min(track.width, thumbCenter - track.x));
            if (activeW > 3) {
                g2.setColor(VisualKit.withAlpha(trackAccent, 50));
                g2.fillRoundRect(track.x, y - 1, activeW, trackH + 2, arc + 2, arc + 2);

                Shape oldClip = g2.getClip();
                g2.clip(new RoundRectangle2D.Double(track.x, y, activeW, trackH, arc, arc));
                g2.setPaint(new GradientPaint(
                        track.x, y, trackAccent.darker(),
                        track.x + Math.max(10, activeW), y, trackAccent.brighter()
                ));
                g2.fillRect(track.x, y, activeW, trackH);

                g2.setColor(new Color(255, 255, 255, 70));
                g2.fillRect(track.x + 2, y + 1, Math.max(0, activeW - 4), 2);
                g2.setClip(oldClip);
            }
            g2.dispose();
        }

        @Override
        public void paintThumb(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            Rectangle thumb = thumbRect;
            double cx = thumb.x + thumb.width / 2.0;
            double cy = thumb.y + thumb.height / 2.0;
            double r = 9.0; // 18px diameter

            // Soft drop shadow beneath macOS thumb
            g2.setColor(new Color(0, 0, 0, 75));
            g2.fill(new Ellipse2D.Double(cx - r, cy - r + 1.5, r * 2, r * 2));
            g2.setColor(VisualKit.withAlpha(trackAccent, 55));
            g2.fill(new Ellipse2D.Double(cx - r - 1, cy - r - 1, r * 2 + 2, r * 2 + 2));

            // Bright white macOS knob gradient
            g2.setPaint(new GradientPaint(
                    (float) cx, (float) (cy - r), Color.WHITE,
                    (float) cx, (float) (cy + r), new Color(0xE2, 0xE8, 0xF0)
            ));
            g2.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

            // Crisp outer edge + tiny category accent dot in center
            g2.setColor(VisualKit.withAlpha(trackAccent, 180));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(new Ellipse2D.Double(cx - r + 0.5, cy - r + 0.5, r * 2 - 1, r * 2 - 1));

            g2.setColor(trackAccent);
            g2.fill(new Ellipse2D.Double(cx - 2.6, cy - 2.6, 5.2, 5.2));

            g2.dispose();
        }

        @Override
        public Dimension getThumbSize() {
            return new Dimension(20, 20);
        }
    }
}
