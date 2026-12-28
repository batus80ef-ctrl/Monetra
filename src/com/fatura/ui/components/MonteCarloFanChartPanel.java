package com.fatura.ui.components;

import com.fatura.analytics.MonteCarloSimulator;
import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.SavingsGoal;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.util.List;

/**
 * Custom Graphics2D Probability Fan Chart visualizing a 12-Month Monte Carlo Financial Digital Twin
 * (10th Stress, 50th Expected Median, and 90th Optimistic percentile cones + Goal probability).
 */
public class MonteCarloFanChartPanel extends GlassCard {
    private final SmartAnalyzer analyzer;
    private MonteCarloSimulator.SimulationResult result;
    private long seedCounter = 202611L;
    private int hoveredMonth = -1;
    private Point hoverPt = null;

    private final JPanel canvas;
    private final JLabel lblGoalBadge;
    private final JLabel lblP50End;

    public MonteCarloFanChartPanel(SmartAnalyzer analyzer) {
        super(20);
        this.analyzer = analyzer;
        setCornerRadius(16);
        setHoverEnabled(true);
        setLayout(new BorderLayout(0, 10));
        setPreferredSize(new Dimension(0, 336));
        setMinimumSize(new Dimension(320, 310));

        // Header (2 clean tiers so title never collides with stats at 1366px)
        JPanel topRow = new JPanel(new BorderLayout(10, 4));
        topRow.setOpaque(false);

        JPanel row1 = new JPanel(new BorderLayout(10, 0));
        row1.setOpaque(false);
        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(VectorIcons.createAccentBadge(VectorIcon.Type.FORECAST, Theme.PRIMARY_BLUE, 26));
        JLabel lTitle = new JLabel("Monte Carlo Finansal İkiz (12 Aylık Olasılık Konisi)");
        lTitle.setFont(Theme.FONT_SUBTITLE);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        titleLeft.add(lTitle);
        row1.add(titleLeft, BorderLayout.WEST);

        ModernButton btnResim = new ModernButton("Yeniden Simüle Et", ModernButton.Style.SECONDARY, VectorIcon.Type.ANALYTICS);
        btnResim.setFont(Theme.FONT_SMALL_BOLD);
        btnResim.addActionListener(e -> {
            seedCounter += 7919L;
            runSimulation();
        });
        row1.add(btnResim, BorderLayout.EAST);

        JPanel row2 = new JPanel(new BorderLayout(10, 0));
        row2.setOpaque(false);
        JLabel lSub = new JLabel("1.000 stokastik senaryo • kategori varyansı & gelir oynaklığı");
        lSub.setFont(Theme.FONT_SMALL);
        lSub.setForeground(Theme.TEXT_MUTED);
        row2.add(lSub, BorderLayout.WEST);

        JPanel rightCtrl = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightCtrl.setOpaque(false);
        lblP50End = new JLabel("12 Ay Medyan: -");
        lblP50End.setFont(Theme.FONT_SMALL_BOLD);
        lblP50End.setForeground(Theme.PRIMARY_BLUE);

        lblGoalBadge = new JLabel("Hedef Olasılığı: -");
        lblGoalBadge.setFont(Theme.FONT_SMALL_BOLD);
        lblGoalBadge.setForeground(Theme.ACCENT_GREEN);

        rightCtrl.add(lblP50End);
        rightCtrl.add(new JLabel("•") {{ setForeground(Theme.TEXT_MUTED); }});
        rightCtrl.add(lblGoalBadge);
        row2.add(rightCtrl, BorderLayout.EAST);

        topRow.add(row1, BorderLayout.NORTH);
        topRow.add(row2, BorderLayout.SOUTH);
        add(topRow, BorderLayout.NORTH);

        canvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintFanChart(g);
            }
        };
        canvas.setOpaque(false);
        canvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPt = e.getPoint();
                updateHoveredMonth(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredMonth = -1;
                hoverPt = null;
                canvas.repaint();
            }
        };
        canvas.addMouseMotionListener(mouse);
        canvas.addMouseListener(mouse);
        add(canvas, BorderLayout.CENTER);

        runSimulation();
    }

    public void runSimulation() {
        if (analyzer == null) return;
        List<SavingsGoal> goals = analyzer.getRepository().getGoals();
        SavingsGoal activeGoal = goals.isEmpty() ? null : goals.get(0);
        this.result = MonteCarloSimulator.runFromRepository(analyzer, activeGoal, MonteCarloSimulator.DEFAULT_ITERATIONS, seedCounter);

        lblP50End.setText("12 Ay Beklenen (P50): " + Theme.displayCurrency(result.p50[MonteCarloSimulator.HORIZON_MONTHS]));
        if (activeGoal != null) {
            Color gc = result.goalHitProbabilityPct >= 75.0 ? Theme.ACCENT_GREEN
                    : (result.goalHitProbabilityPct >= 45.0 ? Theme.ACCENT_WARNING : Theme.ACCENT_DANGER);
            lblGoalBadge.setForeground(gc);
            lblGoalBadge.setText(String.format(Theme.TR_LOCALE, "%s Olasılığı: %%%.1f",
                    shortName(activeGoal.getName(), 18), result.goalHitProbabilityPct));
        } else {
            lblGoalBadge.setForeground(Theme.TEXT_MUTED);
            lblGoalBadge.setText("Aktif Hedef Yok");
        }
        canvas.repaint();
    }

    public MonteCarloSimulator.SimulationResult getLastResult() {
        return result;
    }

    private String shortName(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "..." : s;
    }

    private void updateHoveredMonth(Point p) {
        if (result == null || p == null) return;
        int w = canvas.getWidth();
        int leftPad = 68;
        int rightPad = 24;
        int plotW = Math.max(40, w - leftPad - rightPad);
        int idx = (int) Math.round(((p.x - leftPad) / (double) plotW) * MonteCarloSimulator.HORIZON_MONTHS);
        int clamped = (p.x >= leftPad - 12 && p.x <= leftPad + plotW + 12)
                ? Math.max(0, Math.min(MonteCarloSimulator.HORIZON_MONTHS, idx))
                : -1;
        if (clamped != hoveredMonth) {
            hoveredMonth = clamped;
        }
        canvas.repaint();
    }

    private void paintFanChart(Graphics g) {
        if (result == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = canvas.getWidth();
        int h = canvas.getHeight();
        int leftPad = 68;
        int rightPad = 24;
        int topPad = 22;
        int botPad = 32;
        int plotW = w - leftPad - rightPad;
        int plotH = h - topPad - botPad;
        if (plotW < 60 || plotH < 60) {
            g2.dispose();
            return;
        }

        double minV = Double.MAX_VALUE;
        double maxV = -Double.MAX_VALUE;
        for (int m = 0; m <= MonteCarloSimulator.HORIZON_MONTHS; m++) {
            minV = Math.min(minV, result.p10[m]);
            maxV = Math.max(maxV, result.p90[m]);
        }
        if (Math.abs(maxV - minV) < 100.0) {
            maxV = minV + 10000.0;
        }
        double padRange = (maxV - minV) * 0.12;
        minV -= padRange * 0.4;
        maxV += padRange;
        double span = Math.max(1.0, maxV - minV);

        // Y grid & labels
        g2.setFont(Theme.FONT_SMALL);
        FontMetrics fm = g2.getFontMetrics();
        for (int i = 0; i <= 3; i++) {
            double val = minV + (span * i) / 3.0;
            int y = topPad + plotH - (int) Math.round(((val - minV) / span) * plotH);
            g2.setColor(VisualKit.withAlpha(Theme.CARD_BORDER, Theme.isLightMode() ? 180 : 105));
            g2.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 6f, new float[]{4f, 4f}, 0f));
            g2.drawLine(leftPad, y, leftPad + plotW, y);
            g2.setColor(Theme.TEXT_MUTED);
            String yLbl = formatCompactK(val);
            g2.drawString(yLbl, leftPad - fm.stringWidth(yLbl) - 8, y + 4);
        }

        // Compute X/Y coordinates for m=0..12
        double[] xs = new double[MonteCarloSimulator.HORIZON_MONTHS + 1];
        double[] y10 = new double[MonteCarloSimulator.HORIZON_MONTHS + 1];
        double[] y50 = new double[MonteCarloSimulator.HORIZON_MONTHS + 1];
        double[] y90 = new double[MonteCarloSimulator.HORIZON_MONTHS + 1];

        for (int m = 0; m <= MonteCarloSimulator.HORIZON_MONTHS; m++) {
            xs[m] = leftPad + (plotW * m) / (double) MonteCarloSimulator.HORIZON_MONTHS;
            y10[m] = topPad + plotH - ((result.p10[m] - minV) / span) * plotH;
            y50[m] = topPad + plotH - ((result.p50[m] - minV) / span) * plotH;
            y90[m] = topPad + plotH - ((result.p90[m] - minV) / span) * plotH;
        }

        // Smooth Anti-Aliased Bezier Confidence Cone Polygon (P90 -> P10)
        Path2D cone = buildSmoothConePath(xs, y90, y10);

        g2.setPaint(new GradientPaint(
                leftPad, topPad, new Color(56, 189, 248, Theme.isLightMode() ? 46 : 36),
                leftPad, topPad + plotH, new Color(56, 189, 248, Theme.isLightMode() ? 10 : 8)
        ));
        g2.fill(cone);

        // Draw smooth Bezier P90 Optimistic (dashed emerald), P10 Stress (dashed coral), P50 Expected (glowing blue)
        drawSmoothBezierCurve(g2, xs, y90, Theme.ACCENT_GREEN, 1.8f, new float[]{5f, 4f});
        drawSmoothBezierCurve(g2, xs, y10, Theme.ACCENT_DANGER, 1.8f, new float[]{4f, 4f});

        // Subtle ambient glow under P50
        drawSmoothBezierCurve(g2, xs, y50, VisualKit.withAlpha(Theme.PRIMARY_BLUE, 48), 5.5f, null);
        drawSmoothBezierCurve(g2, xs, y50, Theme.PRIMARY_BLUE, 2.4f, null);

        // Legend pills top-left inside chart
        drawLegendPill(g2, leftPad + 10, topPad - 2, "P90 İyimser", Theme.ACCENT_GREEN);
        drawLegendPill(g2, leftPad + 108, topPad - 2, "P50 Beklenen", Theme.PRIMARY_BLUE);
        drawLegendPill(g2, leftPad + 218, topPad - 2, "P10 Stres Riski", Theme.ACCENT_DANGER);

        // X Axis month ticks
        g2.setFont(Theme.FONT_SMALL_BOLD);
        g2.setColor(Theme.TEXT_SECONDARY);
        for (int m = 0; m <= 12; m += 3) {
            String lbl = (m == 0) ? "Bugün" : ("+" + m + " Ay");
            int tw = g2.getFontMetrics().stringWidth(lbl);
            g2.drawString(lbl, (int) Math.round(xs[m] - tw / 2.0), topPad + plotH + 18);
        }

        // Hover Crosshair + Floating Multi-Percentile Tooltip
        if (hoveredMonth >= 0 && hoverPt != null) {
            int hx = (int) Math.round(xs[hoveredMonth]);
            g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 150));
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 6f, new float[]{4f, 4f}, 0f));
            g2.drawLine(hx, topPad, hx, topPad + plotH);

            paintDot(g2, xs[hoveredMonth], y90[hoveredMonth], Theme.ACCENT_GREEN);
            paintDot(g2, xs[hoveredMonth], y50[hoveredMonth], Theme.PRIMARY_BLUE);
            paintDot(g2, xs[hoveredMonth], y10[hoveredMonth], Theme.ACCENT_DANGER);

            String tHead = (hoveredMonth == 0 ? "Başlangıç (Bugün)" : (hoveredMonth + ". Ay Projeksiyonu"));
            String t90 = "P90 İyimser: " + Theme.displayCurrency(result.p90[hoveredMonth]);
            String t50 = "P50 Medyan: " + Theme.displayCurrency(result.p50[hoveredMonth]);
            String t10 = "P10 Stres: " + Theme.displayCurrency(result.p10[hoveredMonth]);

            g2.setFont(Theme.FONT_SMALL_BOLD);
            FontMetrics fmT = g2.getFontMetrics();
            int bw = Math.max(Math.max(fmT.stringWidth(tHead), fmT.stringWidth(t90)),
                    Math.max(fmT.stringWidth(t50), fmT.stringWidth(t10))) + 24;
            int bh = 80;
            int tx = (hx + bw + 16 < w) ? (hx + 12) : Math.max(8, hx - bw - 12);
            int ty = Math.max(8, Math.min(h - bh - 8, hoverPt.y - 30));

            g2.setColor(VisualKit.withAlpha(Theme.POPUP_BG, 245));
            g2.fillRoundRect(tx, ty, bw, bh, 11, 11);
            g2.setColor(Theme.POPUP_BORDER);
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawRoundRect(tx, ty, bw - 1, bh - 1, 11, 11);

            g2.setColor(Theme.TEXT_PRIMARY);
            g2.drawString(tHead, tx + 11, ty + 17);
            g2.setColor(Theme.ACCENT_GREEN);
            g2.drawString(t90, tx + 11, ty + 35);
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.drawString(t50, tx + 11, ty + 52);
            g2.setColor(Theme.ACCENT_DANGER);
            g2.drawString(t10, tx + 11, ty + 69);
        }

        g2.dispose();
    }

    private Path2D buildSmoothConePath(double[] xs, double[] yTop, double[] yBot) {
        int n = xs.length;
        Path2D cone = new Path2D.Double();
        cone.moveTo(xs[0], yTop[0]);
        for (int i = 0; i < n - 1; i++) {
            int i0 = Math.max(0, i - 1);
            int i2 = Math.min(n - 1, i + 2);
            double cp1x = xs[i] + (xs[i + 1] - xs[i0]) / 6.0;
            double cp1y = yTop[i] + (yTop[i + 1] - yTop[i0]) / 6.0;
            double cp2x = xs[i + 1] - (xs[i2] - xs[i]) / 6.0;
            double cp2y = yTop[i + 1] - (yTop[i2] - yTop[i]) / 6.0;
            cone.curveTo(cp1x, cp1y, cp2x, cp2y, xs[i + 1], yTop[i + 1]);
        }
        cone.lineTo(xs[n - 1], yBot[n - 1]);
        for (int i = n - 1; i > 0; i--) {
            int i0 = Math.min(n - 1, i + 1);
            int i2 = Math.max(0, i - 2);
            double cp1x = xs[i] + (xs[i - 1] - xs[i0]) / 6.0;
            double cp1y = yBot[i] + (yBot[i - 1] - yBot[i0]) / 6.0;
            double cp2x = xs[i - 1] - (xs[i2] - xs[i]) / 6.0;
            double cp2y = yBot[i - 1] - (yBot[i2] - yBot[i]) / 6.0;
            cone.curveTo(cp1x, cp1y, cp2x, cp2y, xs[i - 1], yBot[i - 1]);
        }
        cone.closePath();
        return cone;
    }

    private void drawSmoothBezierCurve(Graphics2D g2, double[] xs, double[] ys, Color color, float strokeW, float[] dash) {
        int n = xs.length;
        Path2D p = new Path2D.Double();
        p.moveTo(xs[0], ys[0]);
        for (int i = 0; i < n - 1; i++) {
            int i0 = Math.max(0, i - 1);
            int i2 = Math.min(n - 1, i + 2);
            double cp1x = xs[i] + (xs[i + 1] - xs[i0]) / 6.0;
            double cp1y = ys[i] + (ys[i + 1] - ys[i0]) / 6.0;
            double cp2x = xs[i + 1] - (xs[i2] - xs[i]) / 6.0;
            double cp2y = ys[i + 1] - (ys[i2] - ys[i]) / 6.0;
            p.curveTo(cp1x, cp1y, cp2x, cp2y, xs[i + 1], ys[i + 1]);
        }
        g2.setColor(color);
        if (dash != null) {
            g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f));
        } else {
            g2.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        }
        g2.draw(p);
    }

    private void drawLegendPill(Graphics2D g2, int x, int y, String text, Color col) {
        g2.setColor(col);
        g2.fillOval(x, y - 8, 8, 8);
        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(text, x + 12, y - 1);
    }

    private void paintDot(Graphics2D g2, double x, double y, Color col) {
        g2.setColor(col);
        g2.fill(new Ellipse2D.Double(x - 4.5, y - 4.5, 9, 9));
        g2.setColor(Color.WHITE);
        g2.fill(new Ellipse2D.Double(x - 2, y - 2, 4, 4));
    }

    private String formatCompactK(double val) {
        if (Theme.isPrivacyMode()) return "•••";
        double abs = Math.abs(val);
        String sign = val < 0 ? "-" : "";
        if (abs >= 1_000_000) return String.format(Theme.TR_LOCALE, "%s%.1fM ₺", sign, abs / 1_000_000.0);
        if (abs >= 1000) return String.format(Theme.TR_LOCALE, "%s%.0fk ₺", sign, abs / 1000.0);
        return String.format(Theme.TR_LOCALE, "%s%.0f ₺", sign, abs);
    }
}
