package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer.MonthlyBarStats;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;

/**
 * macOS Glass Monthly Trend Bar Chart:
 * - 10px rounded top vertical ocean-glass gradient bars (#38BDF8 -> #1D4ED8)
 * - 2px bright top glass highlight strip + soft outer glow on peak / hovered bar
 * - Dashed horizontal average reference line with dark glass right-end pill badge
 * - Interactive hover tooltip with % change vs previous month & bill count
 * - Smooth easeOutCubic transition when toggling 'Sabit Kirayı Gizle'
 */
public class MonthlyTrendBarChartPanel extends ModernCard {
    private List<MonthlyBarStats> barStats = new ArrayList<>();
    private double[] startTotals = new double[0];
    private double[] displayTotals = new double[0];
    private double[] targetTotals = new double[0];
    private javax.swing.Timer animTimer;
    private boolean animateNextUpdate = false;

    private int hoveredBarIndex = -1;
    private Point hoverPoint = null;

    private final JPanel canvas;
    private final MacToggleSwitch toggleHideRent;
    private Consumer<Boolean> onHideRentChanged;

    public MonthlyTrendBarChartPanel() {
        super(18);
        setCornerRadius(16);
        setHoverEnabled(true);
        setLayout(new BorderLayout());
        setMinimumSize(new Dimension(0, 290));

        // Header Row: Left Title + Right macOS Toggle Switch
        JPanel headerRow = new JPanel(new BorderLayout(8, 0));
        headerRow.setOpaque(false);
        headerRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titlePanel.setOpaque(false);
        titlePanel.add(new VectorIcon(VectorIcon.Type.ANALYTICS, 18, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel("Aylık Harcama Trendi");
        titleLabel.setFont(Theme.FONT_SUBTITLE);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);
        titlePanel.add(titleLabel);

        headerRow.add(titlePanel, BorderLayout.WEST);

        toggleHideRent = new MacToggleSwitch("Sabit Kirayı Gizle");
        toggleHideRent.addActionListener(e -> {
            animateNextUpdate = true;
            if (onHideRentChanged != null) {
                onHideRentChanged.accept(toggleHideRent.isSelected());
            }
        });
        headerRow.add(toggleHideRent, BorderLayout.EAST);

        add(headerRow, BorderLayout.NORTH);

        canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintChart(g);
            }
        };
        canvas.setOpaque(false);
        canvas.setPreferredSize(new Dimension(300, 240));

        canvas.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPoint = e.getPoint();
                checkHover(e.getPoint());
            }
        });
        canvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoveredBarIndex = -1;
                hoverPoint = null;
                canvas.repaint();
            }
        });

        add(canvas, BorderLayout.CENTER);
    }

    public void setOnHideRentChanged(Consumer<Boolean> listener) {
        this.onHideRentChanged = listener;
    }

    public boolean isHideRentSelected() {
        return toggleHideRent.isSelected();
    }

    public void setBarStats(List<MonthlyBarStats> stats) {
        this.barStats = (stats != null) ? new ArrayList<>(stats) : new ArrayList<>();
        int n = barStats.size();
        double[] nextTargets = new double[n];
        for (int i = 0; i < n; i++) {
            nextTargets[i] = barStats.get(i).total;
        }

        if (animateNextUpdate && displayTotals.length == n && !GraphicsEnvironment.isHeadless()) {
            animateNextUpdate = false;
            startTotals = Arrays.copyOf(displayTotals, n);
            targetTotals = nextTargets;
            if (animTimer != null && animTimer.isRunning()) {
                animTimer.stop();
            }
            animTimer = VisualKit.animateEaseOutCubic(280, p -> {
                for (int i = 0; i < n; i++) {
                    displayTotals[i] = startTotals[i] + (targetTotals[i] - startTotals[i]) * p;
                }
                canvas.repaint();
            }, () -> {
                displayTotals = Arrays.copyOf(targetTotals, n);
                canvas.repaint();
            });
        } else {
            animateNextUpdate = false;
            if (animTimer != null && animTimer.isRunning()) {
                animTimer.stop();
            }
            targetTotals = nextTargets;
            displayTotals = Arrays.copyOf(nextTargets, n);
            repaint();
        }
    }

    public void setData(Map<String, Double> data) {
        List<MonthlyBarStats> converted = new ArrayList<>();
        if (data != null) {
            for (Map.Entry<String, Double> e : data.entrySet()) {
                converted.add(new MonthlyBarStats(e.getKey(), e.getValue(), 0, "-", 0.0));
            }
        }
        setBarStats(converted);
    }

    private void paintChart(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int width = canvas.getWidth();
        int height = canvas.getHeight();

        int leftMargin = 48;
        int rightMargin = 16;
        int topMargin = 34;
        int bottomMargin = 44;

        int chartW = width - leftMargin - rightMargin;
        int chartH = height - topMargin - bottomMargin;

        if (chartW <= 0 || chartH <= 0) {
            g2.dispose();
            return;
        }

        double maxVal = 0.0;
        int peakIndex = -1;
        double peakVal = -1.0;
        double sumDisplayed = 0.0;
        int nonZeroCount = 0;

        for (int i = 0; i < displayTotals.length; i++) {
            double v = displayTotals[i];
            if (v > maxVal) maxVal = v;
            if (v > peakVal) {
                peakVal = v;
                peakIndex = i;
            }
            if (v > 0) {
                sumDisplayed += v;
                nonZeroCount++;
            }
        }
        if (maxVal <= 0) maxVal = 1000.0;
        maxVal = Math.ceil(maxVal * 1.18);

        g2.setFont(Theme.FONT_SMALL);
        FontMetrics fm = g2.getFontMetrics();

        // Grid lines
        for (int i = 0; i <= 3; i++) {
            double lineVal = (maxVal / 3.0) * i;
            int y = topMargin + chartH - (int) ((lineVal / maxVal) * chartH);

            g2.setColor(VisualKit.withAlpha(Theme.CARD_BORDER, Theme.isLightMode() ? 185 : 105));
            g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, new float[]{4.0f, 4.0f}, 0.0f));
            g2.drawLine(leftMargin, y, leftMargin + chartW, y);

            g2.setColor(Theme.TEXT_MUTED);
            String label = (lineVal >= 1000) ? String.format(Theme.TR_LOCALE, "%.0fk", lineVal / 1000.0)
                    : String.format(Theme.TR_LOCALE, "%.0f", lineVal);
            g2.drawString(label, leftMargin - fm.stringWidth(label) - 8, y + 4);
        }

        int barCount = barStats.size();
        if (barCount == 0) {
            g2.setColor(Theme.TEXT_MUTED);
            String noData = "Trend verisi bulunamadı";
            g2.drawString(noData, leftMargin + (chartW - fm.stringWidth(noData)) / 2, topMargin + chartH / 2);
            g2.dispose();
            return;
        }

        int slotWidth = chartW / barCount;
        int barWidth = Math.min(Math.max(slotWidth - 24, 22), 48);

        MonthlyBarStats hoveredStats = null;
        Double prevAmount = null;

        for (int i = 0; i < barStats.size(); i++) {
            MonthlyBarStats st = barStats.get(i);
            double amt = (i < displayTotals.length) ? displayTotals[i] : st.total;
            int barHeight = (int) ((amt / maxVal) * chartH);
            if (barHeight < 4 && amt > 0) barHeight = 4;

            int x = leftMargin + (i * slotWidth) + (slotWidth - barWidth) / 2;
            int y = topMargin + chartH - barHeight;

            boolean isHovered = (i == hoveredBarIndex);
            boolean isPeak = (i == peakIndex && amt > 0);
            if (isHovered) {
                hoveredStats = st;
                if (i > 0) {
                    prevAmount = barStats.get(i - 1).total;
                }
            }

            // Soft outer glow on hovered or peak bar
            if ((isHovered || isPeak) && barHeight > 4) {
                g2.setColor(new Color(56, 189, 248, isHovered ? 52 : 28));
                g2.fillRoundRect(x - 3, y - 2, barWidth + 6, barHeight + 4, 14, 14);
            }

            // 10px rounded top vertical ocean-glass gradient
            boolean light = Theme.isLightMode();
            Color colorTop = light
                    ? (isHovered ? new Color(0x06, 0xB6, 0xD4) : new Color(0x3B, 0x82, 0xF6))
                    : (isHovered ? new Color(0x7D, 0xD3, 0xFC) : new Color(0x38, 0xBD, 0xF8));
            Color colorBottom = light
                    ? (isHovered ? new Color(0x25, 0x63, 0xEB) : new Color(0x1D, 0x4E, 0xD8))
                    : (isHovered ? new Color(0x25, 0x63, 0xEB) : new Color(0x1D, 0x4E, 0xD8));

            GradientPaint gradient = new GradientPaint(x, y, colorTop, x, topMargin + chartH, colorBottom);
            g2.setPaint(gradient);

            RoundRectangle2D.Double roundBar = new RoundRectangle2D.Double(x, y, barWidth, barHeight + 10, 10, 10);
            Shape oldClip = g2.getClip();
            g2.clipRect(leftMargin, topMargin - 20, chartW, chartH + 20);
            g2.fill(roundBar);
            g2.setClip(oldClip);

            // 2px crisp bright glass highlight along top edge of bar
            if (amt > 0) {
                g2.setColor(isHovered ? Color.WHITE : new Color(0xE0, 0xF2, 0xFE, 215));
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 4, y + 1, x + barWidth - 4, y + 1);
            }

            // Value label above bar
            g2.setFont(Theme.FONT_SMALL_BOLD);
            FontMetrics fmBold = g2.getFontMetrics();
            g2.setColor(isHovered ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
            String valStr = Theme.displayCurrency(amt);
            int valW = fmBold.stringWidth(valStr);
            g2.drawString(valStr, x + (barWidth - valW) / 2, Math.max(y - 8, topMargin - 4));

            // Month label below axis
            g2.setColor(isHovered ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
            String monthName = st.label;
            int monthW = fmBold.stringWidth(monthName);
            g2.drawString(monthName, x + (barWidth - monthW) / 2, topMargin + chartH + 24);
        }

        // Horizontal dashed average reference line across chart + right-aligned dark glass badge
        if (nonZeroCount > 0) {
            double avg = sumDisplayed / barCount;
            int avgY = topMargin + chartH - (int) ((avg / maxVal) * chartH);
            if (avgY >= topMargin && avgY <= topMargin + chartH - 4) {
                g2.setColor(new Color(0x38, 0xBD, 0xF8, 130));
                g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{5f, 5f}, 0f));
                g2.drawLine(leftMargin, avgY, leftMargin + chartW, avgY);

                g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
                FontMetrics fmAvg = g2.getFontMetrics();
                String avgText = "Ort: " + Theme.displayCurrency(avg);
                int pillW = fmAvg.stringWidth(avgText) + 14;
                int pillH = 18;
                int pillX = leftMargin + chartW - pillW - 2;
                int pillY = avgY - pillH - 3;
                if (pillY < topMargin - 2) pillY = avgY + 3;

                g2.setColor(VisualKit.withAlpha(Theme.POPUP_BG, 236));
                g2.fillRoundRect(pillX, pillY, pillW, pillH, 8, 8);
                g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 135));
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(pillX, pillY, pillW, pillH, 8, 8);

                g2.setColor(Theme.PRIMARY_BLUE);
                g2.drawString(avgText, pillX + 7, pillY + 13);
            }
        }

        // Floating glass tooltip
        if (hoveredBarIndex >= 0 && hoveredStats != null && hoverPoint != null) {
            paintGlassTooltip(g2, hoveredStats, prevAmount, hoverPoint.x, hoverPoint.y, width, height);
        }
        g2.dispose();
    }

    private void paintGlassTooltip(Graphics2D g2, MonthlyBarStats st, Double prevAmt, int mouseX, int mouseY, int w, int h) {
        String line1 = st.label + (toggleHideRent.isSelected() ? " (Kira Hariç)" : "");
        String line2 = "Toplam: " + Theme.displayCurrency(st.total);
        String line3 = "Fatura Sayısı: " + st.billCount + " adet";
        String line4 = (st.topCategoryAmount > 0)
                ? "En Yüksek: " + st.topCategoryName + " (" + Theme.displayCurrency(st.topCategoryAmount) + ")"
                : "En Yüksek: -";

        String line5 = null;
        Color diffColor = Theme.TEXT_MUTED;
        if (prevAmt != null && prevAmt > 0) {
            double diff = st.total - prevAmt;
            double pct = (diff / prevAmt) * 100.0;
            line5 = "Önceki Aya Göre: " + Theme.formatSignedPercent(pct);
            diffColor = (diff > 0) ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN;
        }

        g2.setFont(Theme.FONT_SMALL_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        int maxW = Math.max(fm.stringWidth(line1), Math.max(fm.stringWidth(line2),
                Math.max(fm.stringWidth(line3), fm.stringWidth(line4))));
        if (line5 != null) {
            maxW = Math.max(maxW, fm.stringWidth(line5));
        }

        int tipW = maxW + 24;
        int tipH = (line5 != null) ? 94 : 78;

        int tipX = mouseX + 14;
        int tipY = mouseY - 25;

        if (tipX + tipW > w - 8) tipX = Math.max(8, mouseX - tipW - 10);
        if (tipY + tipH > h - 8) tipY = h - tipH - 8;
        if (tipY < 8) tipY = 8;

        g2.setColor(VisualKit.withAlpha(Theme.POPUP_BG, 245));
        g2.fillRoundRect(tipX, tipY, tipW, tipH, 12, 12);

        g2.setColor(Theme.POPUP_BORDER);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(tipX, tipY, tipW, tipH, 12, 12);

        g2.setColor(Theme.PRIMARY_BLUE);
        g2.drawString(line1, tipX + 12, tipY + 18);

        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(line2, tipX + 12, tipY + 36);

        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(line3, tipX + 12, tipY + 53);

        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(line4, tipX + 12, tipY + 70);

        if (line5 != null) {
            g2.setColor(diffColor);
            g2.drawString(line5, tipX + 12, tipY + 86);
        }
    }

    private void checkHover(Point p) {
        int width = canvas.getWidth();
        int height = canvas.getHeight();
        int leftMargin = 48;
        int rightMargin = 16;
        int topMargin = 34;
        int bottomMargin = 44;

        int chartW = width - leftMargin - rightMargin;
        int chartH = height - topMargin - bottomMargin;
        int barCount = barStats.size();

        if (barCount == 0 || chartW <= 0 || chartH <= 0) return;

        int slotWidth = chartW / barCount;
        int found = -1;

        if (p.x >= leftMargin && p.x <= leftMargin + chartW && p.y >= topMargin - 10 && p.y <= topMargin + chartH + 20) {
            int idx = (p.x - leftMargin) / slotWidth;
            if (idx >= 0 && idx < barCount) {
                found = idx;
            }
        }

        if (found != hoveredBarIndex) {
            hoveredBarIndex = found;
        }
        canvas.repaint();
    }
}
