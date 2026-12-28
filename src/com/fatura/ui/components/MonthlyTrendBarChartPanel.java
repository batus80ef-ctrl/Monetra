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
    private boolean animateNextUpdate = true;

    private int hoveredBarIndex = -1;
    private Point hoverPoint = null;

    private final JPanel canvas;
    private final MacToggleSwitch toggleHideRent;
    private Consumer<Boolean> onHideRentChanged;
    private boolean diffMode = false;

    public MonthlyTrendBarChartPanel() {
        super(20);
        setCornerRadius(16);
        setHoverEnabled(true);
        setLayout(new BorderLayout());
        setMinimumSize(new Dimension(0, 300));

        // Header Row: Left 13px muted Header + Right macOS Toggle Switch
        JPanel headerRow = new JPanel(new BorderLayout(8, 0));
        headerRow.setOpaque(false);
        headerRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));

        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titlePanel.setOpaque(false);
        titlePanel.add(new VectorIcon(VectorIcon.Type.ANALYTICS, 16, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel("Aylık Harcama Trendi");
        titleLabel.setFont(Theme.FONT_HEADER);
        titleLabel.setForeground(Theme.TEXT_SECONDARY);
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

    public void setHideRentSelected(boolean selected) {
        if (toggleHideRent.isSelected() != selected) {
            toggleHideRent.doClick();
        }
    }

    public void setDiffMode(boolean enabled) {
        this.diffMode = enabled;
        canvas.repaint();
    }

    public void setBarStats(List<MonthlyBarStats> stats) {
        this.barStats = (stats != null) ? new ArrayList<>(stats) : new ArrayList<>();
        int n = barStats.size();
        double[] nextTargets = new double[n];
        for (int i = 0; i < n; i++) {
            nextTargets[i] = barStats.get(i).total;
        }

        if (animateNextUpdate && !GraphicsEnvironment.isHeadless() && !Boolean.getBoolean("monetra.testMode")) {
            animateNextUpdate = false;
            if (displayTotals.length != n) {
                displayTotals = new double[n];
            }
            startTotals = Arrays.copyOf(displayTotals, n);
            targetTotals = nextTargets;
            if (animTimer != null && animTimer.isRunning()) {
                animTimer.stop();
            }
            animTimer = VisualKit.animateEaseOutCubic(380, p -> {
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
        int topMargin = 38;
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

            boolean light = Theme.isLightMode();

            // Ambient outer glow behind bars (stronger on peak/hovered bar)
            if (barHeight > 4) {
                int glowA = isHovered ? 72 : (isPeak ? (light ? 36 : 52) : (light ? 12 : 18));
                g2.setColor(new Color(56, 189, 248, glowA));
                g2.fillRoundRect(x - 3, y - 2, barWidth + 6, barHeight + 4, 14, 14);
            }

            // Illuminated vertical cyan-to-royal-blue 3D-like bar gradient
            Color colorTop = light
                    ? (isHovered ? new Color(0x06, 0xB6, 0xD4) : new Color(0x22, 0xD3, 0xEE))
                    : (isHovered ? new Color(0x67, 0xE8, 0xF9) : new Color(0x00, 0xD2, 0xFF));
            Color colorMid = light ? new Color(0x3B, 0x82, 0xF6) : new Color(0x25, 0x63, 0xEB);
            Color colorBottom = light ? new Color(0x1D, 0x4E, 0xD8) : new Color(0x1E, 0x3A, 0x8A);

            LinearGradientPaint barGrad = new LinearGradientPaint(
                    x, y, x, Math.max(y + 10, topMargin + chartH),
                    new float[]{0.0f, 0.45f, 1.0f},
                    new Color[]{colorTop, colorMid, colorBottom}
            );
            g2.setPaint(barGrad);

            RoundRectangle2D.Double roundBar = new RoundRectangle2D.Double(x, y, barWidth, barHeight + 12, 12, 12);
            Shape oldClip = g2.getClip();
            g2.clipRect(leftMargin, topMargin - 24, chartW, chartH + 24);
            g2.fill(roundBar);

            // Subtle 3D left glass specular highlight strip along inner left edge
            if (barHeight > 6) {
                g2.setPaint(new GradientPaint(x + 2, y, new Color(255, 255, 255, 65), x + 9, y, new Color(255, 255, 255, 0)));
                g2.fillRect(x + 2, y + 4, 7, Math.max(0, barHeight - 4));
            }
            g2.setClip(oldClip);

            // 2px luminous top lip highlight
            if (amt > 0) {
                g2.setColor(isHovered ? Color.WHITE : new Color(0xE0, 0xF2, 0xFE, 225));
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x + 5, y + 1, x + barWidth - 5, y + 1);
            }

            // Floating translucent frosted value pill above bar
            g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
            FontMetrics fmPill = g2.getFontMetrics();
            String valStr = Theme.displayCurrency(amt);
            int valW = fmPill.stringWidth(valStr);
            int pillPadX = 7;
            int pillW = valW + pillPadX * 2;
            int pillH = 18;
            int pillX = x + (barWidth - pillW) / 2;
            pillX = Math.max(leftMargin - 4, Math.min(leftMargin + chartW - pillW + 4, pillX));
            int pillY = Math.max(6, y - pillH - 6);

            g2.setColor(light ? new Color(255, 255, 255, 226) : new Color(15, 27, 51, 215));
            g2.fillRoundRect(pillX, pillY, pillW, pillH, 9, 9);
            g2.setColor(isHovered || isPeak ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, 185) : VisualKit.withAlpha(Theme.POPUP_BORDER, 190));
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawRoundRect(pillX, pillY, pillW - 1, pillH - 1, 9, 9);

            g2.setColor(isHovered ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
            g2.drawString(valStr, pillX + pillPadX, pillY + 13);

            // Diff Mode MoM Delta Badge directly above bar top pill
            if (diffMode && i > 0) {
                double pPrev = barStats.get(i - 1).total;
                if (pPrev > 0.01) {
                    double dPct = ((amt - pPrev) / pPrev) * 100.0;
                    String dTag = Theme.formatSignedPercent(dPct);
                    g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 9));
                    int dw = g2.getFontMetrics().stringWidth(dTag);
                    g2.setColor(dPct > 5.0 ? Theme.ACCENT_DANGER : (dPct < -1.0 ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE));
                    g2.drawString(dTag, x + (barWidth - dw) / 2, Math.max(10, pillY - 3));
                }
            }

            // Month label below axis
            g2.setFont(Theme.FONT_SMALL_BOLD);
            FontMetrics fmBold = g2.getFontMetrics();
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

        // Interactive Hover Crosshair + Floating glass tooltip
        if (hoveredBarIndex >= 0 && hoveredStats != null && hoverPoint != null) {
            int barCenterX = leftMargin + (hoveredBarIndex * slotWidth) + slotWidth / 2;
            double barAmt = (hoveredBarIndex < displayTotals.length) ? displayTotals[hoveredBarIndex] : hoveredStats.total;
            int barTopY = topMargin + chartH - (int) ((barAmt / maxVal) * chartH);

            g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 155));
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 6f, new float[]{4f, 4f}, 0f));
            g2.drawLine(barCenterX, topMargin, barCenterX, topMargin + chartH);
            g2.drawLine(leftMargin, barTopY, leftMargin + chartW, barTopY);

            g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 80));
            g2.fillOval(barCenterX - 6, barTopY - 6, 12, 12);
            g2.setColor(Color.WHITE);
            g2.fillOval(barCenterX - 3, barTopY - 3, 6, 6);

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
        int topMargin = 38;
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
