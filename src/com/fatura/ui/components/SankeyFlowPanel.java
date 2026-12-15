package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Graphics2D Bezier Sankey Cash-Flow Diagram showing how Monthly Income
 * flows through Fixed Bills, Expense Categories, Planned Savings, and Remaining Cash.
 */
public class SankeyFlowPanel extends GlassCard {
    private static class FlowRibbon {
        final String label;
        final double amount;
        final double shareOfSourcePct;
        final Color color;
        final Shape shape;
        final Rectangle labelBounds;

        FlowRibbon(String label, double amount, double shareOfSourcePct, Color color, Shape shape, Rectangle labelBounds) {
            this.label = label;
            this.amount = amount;
            this.shareOfSourcePct = shareOfSourcePct;
            this.color = color;
            this.shape = shape;
            this.labelBounds = labelBounds;
        }
    }

    private final SmartAnalyzer analyzer;
    private YearMonth activePeriod;
    private final List<FlowRibbon> activeRibbons = new ArrayList<>();
    private int hoveredIdx = -1;
    private Point hoverPt = null;

    public SankeyFlowPanel(SmartAnalyzer analyzer) {
        super(16);
        this.analyzer = analyzer;
        this.activePeriod = analyzer != null ? analyzer.getCurrentYearMonth() : YearMonth.now();
        setCornerRadius(16);
        setPreferredSize(new Dimension(0, 312));
        setMinimumSize(new Dimension(320, 285));

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPt = e.getPoint();
                int nextHover = -1;
                for (int i = 0; i < activeRibbons.size(); i++) {
                    FlowRibbon r = activeRibbons.get(i);
                    if ((r.shape != null && r.shape.contains(e.getPoint()))
                            || (r.labelBounds != null && r.labelBounds.contains(e.getPoint()))) {
                        nextHover = i;
                        break;
                    }
                }
                if (nextHover != hoveredIdx) {
                    hoveredIdx = nextHover;
                    setCursor(Cursor.getPredefinedCursor(hoveredIdx >= 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredIdx = -1;
                hoverPt = null;
                setCursor(Cursor.getDefaultCursor());
                repaint();
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    public void setActivePeriod(YearMonth period) {
        this.activePeriod = period;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (analyzer == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int padX = 18;
        int topY = 16;

        // Title Row
        g2.setFont(Theme.FONT_SUBTITLE);
        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString("Nakit Akışı & Sankey Dağılım Diyagramı", padX, topY + 14);

        g2.setFont(Theme.FONT_SMALL);
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString("Aylık gelirin sabit faturalar, değişken giderler ve net nakit rezervine akışı", padX, topY + 32);

        YearMonth ym = (activePeriod != null) ? activePeriod : analyzer.getCurrentYearMonth();
        double income = analyzer.getIncomeForPeriod(ym);
        Map<Category, Double> catSpent = analyzer.getCategorySpendingForPeriod(ym);
        double totalSpent = 0.0;
        for (double v : catSpent.values()) totalSpent += v;

        double sourceTotal = Math.max(income, totalSpent);
        if (sourceTotal <= 0.01) {
            g2.setFont(Theme.FONT_BODY);
            g2.setColor(Theme.TEXT_MUTED);
            g2.drawString("Sankey akışı için gelir veya fatura kaydı bulunamadı.", padX, h / 2);
            g2.dispose();
            return;
        }

        // Build target nodes: Expense categories + Savings Goal Reserve + Net Remaining Cash
        Map<String, Double> nodeAmounts = new LinkedHashMap<>();
        Map<String, Color> nodeColors = new LinkedHashMap<>();

        List<Map.Entry<Category, Double>> sortedCats = new ArrayList<>(catSpent.entrySet());
        sortedCats.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        double fixedTotal = 0.0;
        double varTotal = 0.0;
        for (Map.Entry<Category, Double> e : sortedCats) {
            if (e.getValue() <= 0.01) continue;
            Category cat = e.getKey();
            nodeAmounts.put(cat.getDisplayName(), e.getValue());
            nodeColors.put(cat.getDisplayName(), cat.getColor());
            if (cat.isFixedCost()) fixedTotal += e.getValue();
            else varTotal += e.getValue();
        }

        double netSurplus = Math.max(0.0, income - totalSpent);
        double plannedSavings = netSurplus > 0 ? Math.min(netSurplus, netSurplus * 0.45) : 0.0;
        double remainingLiquid = Math.max(0.0, netSurplus - plannedSavings);
        if (plannedSavings > 1.0) {
            nodeAmounts.put("Birikim & Hedef Payı", plannedSavings);
            nodeColors.put("Birikim & Hedef Payı", Theme.ACCENT_GREEN);
        }
        if (remainingLiquid > 1.0) {
            nodeAmounts.put("Kalan Net Nakit", remainingLiquid);
            nodeColors.put("Kalan Net Nakit", Theme.PRIMARY_BLUE);
        }
        if (income > 0 && totalSpent > income) {
            double deficit = totalSpent - income;
            nodeAmounts.put("Nakit Açığı", deficit);
            nodeColors.put("Nakit Açığı", Theme.ACCENT_DANGER);
        }

        // Geometry coordinates
        int diagramTop = topY + 48;
        int diagramBottom = h - 18;
        int usableH = Math.max(120, diagramBottom - diagramTop);

        int srcX = padX + 4;
        int srcW = 16;
        int midX = (int) (w * 0.34);
        int midW = 14;
        int dstX = w - padX - 215;
        int dstW = 14;

        // Draw Source Node (Income / Pool)
        String srcTitle = income > 0 ? "Aylık Gelir" : "Toplam Gider Yükü";
        Color srcColor = income > 0 ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE;
        g2.setColor(srcColor);
        g2.fill(new RoundRectangle2D.Double(srcX, diagramTop, srcW, usableH, 8, 8));

        g2.setFont(Theme.FONT_SMALL_BOLD);
        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(srcTitle, srcX + srcW + 8, diagramTop + 14);
        g2.setFont(Theme.FONT_HEADER);
        g2.setColor(srcColor);
        g2.drawString(Theme.displayCurrency(sourceTotal), srcX + srcW + 8, diagramTop + 32);

        // Middle Stage Nodes: Sabit Faturalar | Değişken Faturalar | Tasarruf & Nakit
        List<String> midKeys = new ArrayList<>();
        List<Double> midVals = new ArrayList<>();
        List<Color> midCols = new ArrayList<>();
        if (fixedTotal > 0.01) {
            midKeys.add("Sabit Giderler");
            midVals.add(fixedTotal);
            midCols.add(new Color(0xEC, 0x48, 0x99));
        }
        if (varTotal > 0.01) {
            midKeys.add("Değişken Faturalar");
            midVals.add(varTotal);
            midCols.add(Theme.ACCENT_WARNING);
        }
        if (netSurplus > 0.01) {
            midKeys.add("Net Nakit Rezervi");
            midVals.add(netSurplus);
            midCols.add(Theme.ACCENT_GREEN);
        }

        double midGap = 10.0;
        double midAvailH = Math.max(40, usableH - midGap * Math.max(0, midKeys.size() - 1));
        double curSrcY = diagramTop;
        double curMidY = diagramTop;
        Map<String, Rectangle> midRects = new LinkedHashMap<>();

        double midSum = 0.0;
        for (double v : midVals) midSum += v;
        if (midSum <= 0) midSum = 1.0;

        activeRibbons.clear();
        for (int i = 0; i < midKeys.size(); i++) {
            double val = midVals.get(i);
            double frac = val / midSum;
            double srcSpan = usableH * frac;
            double midSpan = Math.max(12.0, midAvailH * frac);

            Color col = midCols.get(i);
            Shape rib = buildSankeyRibbon(srcX + srcW, curSrcY, curSrcY + srcSpan, midX, curMidY, curMidY + midSpan);
            g2.setPaint(new GradientPaint(srcX + srcW, 0, VisualKit.withAlpha(srcColor, 78),
                    midX, 0, VisualKit.withAlpha(col, 96)));
            g2.fill(rib);

            g2.setColor(col);
            g2.fill(new RoundRectangle2D.Double(midX, curMidY, midW, midSpan, 6, 6));
            midRects.put(midKeys.get(i), new Rectangle(midX, (int) curMidY, midW, (int) midSpan));

            // Middle label positioned cleanly inside or right above bar
            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(Theme.TEXT_PRIMARY);
            int lblY = (int) (curMidY + midSpan / 2.0) - 1;
            g2.drawString(midKeys.get(i), midX - 115, Math.max(diagramTop + 12, lblY));
            g2.setFont(Theme.FONT_SMALL);
            g2.setColor(Theme.TEXT_SECONDARY);
            g2.drawString(Theme.displayCurrency(val), midX - 115, Math.max(diagramTop + 26, lblY + 13));

            curSrcY += srcSpan;
            curMidY += midSpan + midGap;
        }

        // Right Stage Nodes: Individual Categories + Savings + Remaining Cash
        double dstGap = 4.0;
        int nDst = nodeAmounts.size();
        double dstAvailH = Math.max(40, usableH - dstGap * Math.max(0, nDst - 1));
        double dstSum = 0.0;
        for (double v : nodeAmounts.values()) dstSum += v;
        if (dstSum <= 0) dstSum = 1.0;

        // Compute normalized heights so total never exceeds usableH
        double[] rawSpans = new double[nDst];
        double rawSpanSum = 0.0;
        int si = 0;
        for (double val : nodeAmounts.values()) {
            rawSpans[si] = Math.max(9.0, dstAvailH * (val / dstSum));
            rawSpanSum += rawSpans[si];
            si++;
        }
        double normFactor = rawSpanSum > dstAvailH ? (dstAvailH / rawSpanSum) : 1.0;

        Map<String, Double> midUsedY = new LinkedHashMap<>();
        for (Map.Entry<String, Rectangle> mr : midRects.entrySet()) {
            midUsedY.put(mr.getKey(), (double) mr.getValue().y);
        }

        double curDstY = diagramTop;
        int idx = 0;
        for (Map.Entry<String, Double> entry : nodeAmounts.entrySet()) {
            String label = entry.getKey();
            double val = entry.getValue();
            Color col = nodeColors.get(label);
            double dstSpan = rawSpans[idx] * normFactor;

            // Find originating mid node
            String parentMidKey = resolveParentMidKey(label, midRects);
            Rectangle parentRect = midRects.get(parentMidKey);
            double pTotal = Math.max(1.0, midSumForKey(parentMidKey, fixedTotal, varTotal, netSurplus));
            double pUsed = midUsedY.getOrDefault(parentMidKey, (double) diagramTop);
            double pSpan = parentRect != null ? Math.max(3.0, parentRect.height * (val / pTotal)) : dstSpan;
            midUsedY.put(parentMidKey, pUsed + pSpan);

            Shape ribbon = buildSankeyRibbon(midX + midW, pUsed, pUsed + pSpan, dstX, curDstY, curDstY + dstSpan);
            boolean hovered = (hoveredIdx == idx);
            int alphaLeft = hovered ? 165 : 82;
            int alphaRight = hovered ? 185 : 108;
            g2.setPaint(new GradientPaint(midX + midW, 0, VisualKit.withAlpha(col, alphaLeft),
                    dstX, 0, VisualKit.withAlpha(col, alphaRight)));
            g2.fill(ribbon);
            if (hovered) {
                g2.setColor(col);
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(ribbon);
            }

            g2.setColor(col);
            g2.fill(new RoundRectangle2D.Double(dstX, curDstY, dstW, dstSpan, 4, 4));

            Rectangle lblRect = new Rectangle(dstX + dstW + 8, (int) curDstY - 2, 200, (int) Math.max(15, dstSpan + 4));
            g2.setFont(hovered ? Theme.FONT_SMALL_BOLD : Theme.FONT_SMALL);
            g2.setColor(hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
            String rowText = label + " • " + Theme.displayCurrency(val);
            FontMetrics fmLbl = g2.getFontMetrics();
            int textY = (int) Math.round(curDstY + (dstSpan + fmLbl.getAscent() - fmLbl.getDescent()) / 2.0);
            g2.drawString(rowText, dstX + dstW + 10, textY);

            double pct = (val / sourceTotal) * 100.0;
            activeRibbons.add(new FlowRibbon(label, val, pct, col, ribbon, lblRect));

            curDstY += dstSpan + dstGap;
            idx++;
        }

        // Hover Tooltip
        if (hoveredIdx >= 0 && hoveredIdx < activeRibbons.size() && hoverPt != null) {
            FlowRibbon r = activeRibbons.get(hoveredIdx);
            String line1 = r.label;
            String line2 = Theme.displayCurrency(r.amount) + " (" + Theme.formatPercent(r.shareOfSourcePct) + ")";
            drawFloatingTooltip(g2, w, h, hoverPt, r.color, line1, line2);
        }

        g2.dispose();
    }

    private String resolveParentMidKey(String label, Map<String, Rectangle> midRects) {
        if ("Birikim & Hedef Payı".equals(label) || "Kalan Net Nakit".equals(label)) {
            if (midRects.containsKey("Net Nakit Rezervi")) return "Net Nakit Rezervi";
        }
        for (Category c : Category.values()) {
            if (c.getDisplayName().equals(label)) {
                String k = c.isFixedCost() ? "Sabit Giderler" : "Değişken Faturalar";
                if (midRects.containsKey(k)) return k;
            }
        }
        return midRects.keySet().iterator().next();
    }

    private double midSumForKey(String k, double fixed, double var, double surplus) {
        if ("Sabit Giderler".equals(k)) return fixed;
        if ("Değişken Faturalar".equals(k)) return var;
        return surplus;
    }

    private Shape buildSankeyRibbon(double x1, double y1Top, double y1Bot, double x2, double y2Top, double y2Bot) {
        double cx = x1 + (x2 - x1) * 0.5;
        Path2D p = new Path2D.Double();
        p.moveTo(x1, y1Top);
        p.curveTo(cx, y1Top, cx, y2Top, x2, y2Top);
        p.lineTo(x2, y2Bot);
        p.curveTo(cx, y2Bot, cx, y1Bot, x1, y1Bot);
        p.closePath();
        return p;
    }

    private void drawFloatingTooltip(Graphics2D g2, int w, int h, Point pt, Color accent, String title, String val) {
        g2.setFont(Theme.FONT_SMALL_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        int bw = Math.max(fm.stringWidth(title), fm.stringWidth(val)) + 24;
        int bh = 44;
        int tx = Math.min(w - bw - 8, Math.max(8, pt.x + 12));
        int ty = Math.min(h - bh - 8, Math.max(8, pt.y - bh - 6));

        g2.setColor(Theme.POPUP_BG);
        g2.fillRoundRect(tx, ty, bw, bh, 10, 10);
        g2.setColor(accent);
        g2.drawRoundRect(tx, ty, bw - 1, bh - 1, 10, 10);

        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(title, tx + 10, ty + 17);
        g2.setFont(Theme.FONT_SMALL);
        g2.setColor(accent);
        g2.drawString(val, tx + 10, ty + 34);
    }
}
