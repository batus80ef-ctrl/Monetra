package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.time.YearMonth;

/**
 * Custom Graphics2D Cash-Flow Bottleneck Radar charting day-by-day liquidity curve
 * across days 1..daysInMonth, marking mid-month liquidity dips below the 2.500 TL safety buffer.
 */
public class CashFlowBottleneckPanel extends GlassCard {
    private final SmartAnalyzer analyzer;
    private SmartAnalyzer.BottleneckReport report;
    private int hoveredDay = -1;
    private Point hoverPt = null;
    private final JPanel canvas;
    private final JLabel lblSummaryBadge;

    public CashFlowBottleneckPanel(SmartAnalyzer analyzer) {
        super(16);
        this.analyzer = analyzer;
        setCornerRadius(16);
        setHoverEnabled(true);
        setLayout(new BorderLayout(0, 8));
        setPreferredSize(new Dimension(0, 265));
        setMinimumSize(new Dimension(320, 240));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(VectorIcons.createAccentBadge(VectorIcon.Type.WARNING, Theme.ACCENT_WARNING, 26));
        JPanel txt = new JPanel(new GridLayout(2, 1, 0, 1));
        txt.setOpaque(false);
        JLabel title = new JLabel("Nakit Akışı Darboğaz Radarı (Gün Bazlı Likidite Taraması)");
        title.setFont(Theme.FONT_SUBTITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Ay içi fatura yığılmalarını ve maaş öncesi likit dip günlerini tespit eder (O(B + D)).");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);
        txt.add(title);
        txt.add(sub);
        left.add(txt);
        top.add(left, BorderLayout.WEST);

        lblSummaryBadge = new JLabel("-");
        lblSummaryBadge.setFont(Theme.FONT_SMALL_BOLD);
        top.add(lblSummaryBadge, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintRadar(g);
            }
        };
        canvas.setOpaque(false);
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPt = e.getPoint();
                updateHoveredDay(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredDay = -1;
                hoverPt = null;
                canvas.repaint();
            }
        };
        canvas.addMouseMotionListener(ma);
        canvas.addMouseListener(ma);
        add(canvas, BorderLayout.CENTER);

        refreshForPeriod(analyzer != null ? analyzer.getCurrentYearMonth() : YearMonth.now());
    }

    public void refreshForPeriod(YearMonth period) {
        if (analyzer == null) return;
        this.report = analyzer.analyzeCashFlowBottlenecks(period);
        lblSummaryBadge.setText(report.hasBottleneck
                ? ("Dip: " + report.minCashDay + ". gün (" + Theme.displayCurrency(report.minProjectedCash) + ")")
                : ("Tampon Güvende (Min: " + Theme.displayCurrency(report.minProjectedCash) + ")"));
        lblSummaryBadge.setForeground(report.minProjectedCash < 0 ? Theme.ACCENT_DANGER
                : (report.hasBottleneck ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN));
        canvas.repaint();
    }

    public SmartAnalyzer.BottleneckReport getReport() {
        return report;
    }

    private void updateHoveredDay(Point p) {
        if (report == null || p == null) return;
        int w = canvas.getWidth();
        int leftPad = 62;
        int rightPad = 20;
        int plotW = Math.max(40, w - leftPad - rightPad);
        if (p.x < leftPad - 8 || p.x > leftPad + plotW + 8) {
            hoveredDay = -1;
        } else {
            double frac = (p.x - leftPad) / (double) plotW;
            int day = 1 + (int) Math.round(frac * (report.daysInMonth - 1));
            hoveredDay = Math.max(1, Math.min(report.daysInMonth, day));
        }
        canvas.repaint();
    }

    private void paintRadar(Graphics g) {
        if (report == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = canvas.getWidth();
        int h = canvas.getHeight();
        int leftPad = 62;
        int rightPad = 20;
        int topPad = 14;
        int botPad = 36;
        int plotW = w - leftPad - rightPad;
        int plotH = h - topPad - botPad;
        if (plotW < 60 || plotH < 50) {
            g2.dispose();
            return;
        }

        double minV = 0.0;
        double maxV = report.safeBufferThreshold * 2.0;
        double maxOut = 100.0;
        for (int d = 1; d <= report.daysInMonth; d++) {
            minV = Math.min(minV, report.dailyCashCurve[d]);
            maxV = Math.max(maxV, report.dailyCashCurve[d]);
            maxOut = Math.max(maxOut, report.dailyOutflows[d]);
        }
        double pad = (maxV - minV) * 0.14;
        minV -= pad * 0.35;
        maxV += pad;
        double span = Math.max(100.0, maxV - minV);

        // Safe buffer zone shading (< 2.500 TL)
        int bufY = topPad + plotH - (int) Math.round(((report.safeBufferThreshold - minV) / span) * plotH);
        int zeroY = topPad + plotH - (int) Math.round(((0.0 - minV) / span) * plotH);
        if (bufY < topPad + plotH) {
            int zoneTop = Math.max(topPad, bufY);
            g2.setColor(VisualKit.withAlpha(Theme.ACCENT_DANGER, Theme.isLightMode() ? 22 : 34));
            g2.fillRect(leftPad, zoneTop, plotW, (topPad + plotH) - zoneTop);
            g2.setColor(VisualKit.withAlpha(Theme.ACCENT_WARNING, 150));
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 6f, new float[]{4f, 4f}, 0f));
            g2.drawLine(leftPad, zoneTop, leftPad + plotW, zoneTop);
        }

        // Y grid labels
        g2.setFont(Theme.FONT_SMALL);
        FontMetrics fm = g2.getFontMetrics();
        for (int i = 0; i <= 2; i++) {
            double val = minV + (span * i) / 2.0;
            int y = topPad + plotH - (int) Math.round(((val - minV) / span) * plotH);
            g2.setColor(VisualKit.withAlpha(Theme.CARD_BORDER, Theme.isLightMode() ? 160 : 95));
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawLine(leftPad, y, leftPad + plotW, y);
            g2.setColor(Theme.TEXT_MUTED);
            String lbl = String.format(Theme.TR_LOCALE, "%.0fk ₺", val / 1000.0);
            g2.drawString(lbl, leftPad - fm.stringWidth(lbl) - 6, y + 4);
        }

        // Compute coordinates & draw daily outflow spikes along bottom
        double[] xs = new double[report.daysInMonth + 1];
        double[] ys = new double[report.daysInMonth + 1];
        for (int d = 1; d <= report.daysInMonth; d++) {
            xs[d] = leftPad + (plotW * (d - 1)) / (double) Math.max(1, report.daysInMonth - 1);
            ys[d] = topPad + plotH - ((report.dailyCashCurve[d] - minV) / span) * plotH;

            if (report.dailyOutflows[d] > 0) {
                int barH = Math.max(4, (int) Math.round((report.dailyOutflows[d] / maxOut) * (plotH * 0.34)));
                Color barC = report.bottleneckDays.contains(d) ? Theme.ACCENT_DANGER : Theme.ACCENT_WARNING;
                g2.setColor(VisualKit.withAlpha(barC, 125));
                g2.fillRoundRect((int) Math.round(xs[d]) - 3, topPad + plotH - barH, 6, barH, 3, 3);
            }
        }

        // Shaded area + line curve
        Path2D area = new Path2D.Double();
        Path2D line = new Path2D.Double();
        area.moveTo(xs[1], topPad + plotH);
        area.lineTo(xs[1], ys[1]);
        line.moveTo(xs[1], ys[1]);
        for (int d = 2; d <= report.daysInMonth; d++) {
            area.lineTo(xs[d], ys[d]);
            line.lineTo(xs[d], ys[d]);
        }
        area.lineTo(xs[report.daysInMonth], topPad + plotH);
        area.closePath();

        g2.setPaint(new GradientPaint(leftPad, topPad, VisualKit.withAlpha(Theme.PRIMARY_BLUE, 55),
                leftPad, topPad + plotH, VisualKit.withAlpha(Theme.PRIMARY_BLUE, 0)));
        g2.fill(area);

        g2.setColor(Theme.PRIMARY_BLUE);
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(line);

        // Bottleneck day alert markers + Peak outflow dot
        for (int bd : report.bottleneckDays) {
            g2.setColor(Theme.ACCENT_DANGER);
            g2.fill(new Ellipse2D.Double(xs[bd] - 3.5, ys[bd] - 3.5, 7, 7));
        }

        // Bottom advice strip & X ticks
        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        g2.setColor(Theme.TEXT_MUTED);
        for (int d = 1; d <= report.daysInMonth; d += 5) {
            String t = d + ".";
            g2.drawString(t, (int) Math.round(xs[d]) - 5, topPad + plotH + 14);
        }
        g2.setColor(report.hasBottleneck ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN);
        g2.drawString(report.summaryAdvice, leftPad, h - 4);

        // Hover crosshair + tooltip
        if (hoveredDay >= 1 && hoveredDay <= report.daysInMonth && hoverPt != null) {
            int hx = (int) Math.round(xs[hoveredDay]);
            g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 150));
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 6f, new float[]{4f, 4f}, 0f));
            g2.drawLine(hx, topPad, hx, topPad + plotH);

            g2.setColor(Theme.PRIMARY_BLUE);
            g2.fill(new Ellipse2D.Double(xs[hoveredDay] - 4.5, ys[hoveredDay] - 4.5, 9, 9));

            String l1 = "Ayın " + hoveredDay + ". Günü";
            String l2 = "Nakit Pozisyonu: " + Theme.displayCurrency(report.dailyCashCurve[hoveredDay]);
            String l3 = "Günlük Çıkış: " + Theme.displayCurrency(report.dailyOutflows[hoveredDay]);
            g2.setFont(Theme.FONT_SMALL_BOLD);
            FontMetrics fmT = g2.getFontMetrics();
            int bw = Math.max(fmT.stringWidth(l1), Math.max(fmT.stringWidth(l2), fmT.stringWidth(l3))) + 22;
            int bh = 62;
            int tx = (hx + bw + 14 < w) ? (hx + 10) : Math.max(8, hx - bw - 10);
            int ty = Math.max(6, Math.min(h - bh - 18, hoverPt.y - 24));
            g2.setColor(VisualKit.withAlpha(Theme.POPUP_BG, 245));
            g2.fillRoundRect(tx, ty, bw, bh, 10, 10);
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.drawRoundRect(tx, ty, bw - 1, bh - 1, 10, 10);
            g2.setColor(Theme.TEXT_PRIMARY);
            g2.drawString(l1, tx + 10, ty + 16);
            g2.setColor(Theme.ACCENT_GREEN);
            g2.drawString(l2, tx + 10, ty + 34);
            g2.setColor(report.dailyOutflows[hoveredDay] > 0 ? Theme.ACCENT_WARNING : Theme.TEXT_MUTED);
            g2.drawString(l3, tx + 10, ty + 52);
        }

        g2.dispose();
    }
}
