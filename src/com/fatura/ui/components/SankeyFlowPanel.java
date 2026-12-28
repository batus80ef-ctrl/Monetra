package com.fatura.ui.components;

import com.fatura.analytics.SmartAnalyzer;
import com.fatura.model.Category;
import com.fatura.ui.CategoryStyle;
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
        super(20);
        this.analyzer = analyzer;
        this.activePeriod = analyzer != null ? analyzer.getCurrentYearMonth() : YearMonth.now();
        setCornerRadius(16);
        setHoverEnabled(true);
        setPreferredSize(new Dimension(0, 336));
        setMinimumSize(new Dimension(320, 300));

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
        int padX = 22;
        int topY = 20;

        // Title Row (clean 13px muted card header + subtitle)
        g2.setFont(Theme.FONT_HEADER);
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString("Nakit Akışı & Sankey Dağılım Diyagramı", padX, topY + 12);

        g2.setFont(Theme.FONT_SMALL);
        g2.setColor(Theme.TEXT_MUTED);
        g2.drawString("Aylık gelirin kira, faturalar, tasarruf ve kalan nakite kıvrımlı akış dağılımı", padX, topY + 30);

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

        // Group outflows cleanly into Kira, Faturalar (utilities/subscriptions), Tasarruf, and Net Kalan
        double kiraAmt = catSpent.getOrDefault(Category.KIRA, 0.0);
        double faturalarAmt = Math.max(0.0, totalSpent - kiraAmt);
        double netSurplus = Math.max(0.0, income - totalSpent);
        double plannedSavings = netSurplus > 0 ? netSurplus * 0.45 : 0.0;
        double remainingLiquid = Math.max(0.0, netSurplus - plannedSavings);

        Map<String, Double> nodeAmounts = new LinkedHashMap<>();
        Map<String, Color> nodeColors = new LinkedHashMap<>();
        Map<String, String> nodeSubtitles = new LinkedHashMap<>();

        if (kiraAmt > 0.01) {
            nodeAmounts.put("Kira", kiraAmt);
            nodeColors.put("Kira", CategoryStyle.colorFor(Category.KIRA));
            nodeSubtitles.put("Kira", "Sabit konut kirası");
        }
        if (faturalarAmt > 0.01) {
            nodeAmounts.put("Faturalar", faturalarAmt);
            nodeColors.put("Faturalar", CategoryStyle.colorFor(Category.DOGALGAZ));
            int catCount = 0;
            for (Map.Entry<Category, Double> e : catSpent.entrySet()) {
                if (e.getKey() != Category.KIRA && e.getValue() > 0.01) catCount++;
            }
            nodeSubtitles.put("Faturalar", catCount + " aktif kategori (Elektrik, Doğalgaz, Su, İnternet...)");
        }
        if (plannedSavings > 1.0) {
            nodeAmounts.put("Tasarruf", plannedSavings);
            nodeColors.put("Tasarruf", Theme.ACCENT_GREEN);
            nodeSubtitles.put("Tasarruf", "Hedef & acil fon ayrılan pay");
        }
        if (remainingLiquid > 1.0) {
            nodeAmounts.put("Net Kalan", remainingLiquid);
            nodeColors.put("Net Kalan", Theme.PRIMARY_BLUE);
            nodeSubtitles.put("Net Kalan", "Serbest harcanabilir nakit fazlası");
        }
        if (income > 0 && totalSpent > income) {
            double deficit = totalSpent - income;
            nodeAmounts.put("Nakit Açığı", deficit);
            nodeColors.put("Nakit Açığı", Theme.ACCENT_DANGER);
            nodeSubtitles.put("Nakit Açığı", "Geliri aşan harcama açığı");
        }

        // Spacious horizontal Sankey geometry: centered left Income column -> widely spaced curved right nodes
        int diagramTop = topY + 48;
        int diagramBottom = h - 22;
        double usableH = Math.max(140, diagramBottom - diagramTop);

        int srcBarX = padX + 128;
        int srcBarW = 14;
        int dstBarX = w - padX - 240;
        int dstBarW = 14;

        double dstGap = 20.0;
        int nDst = Math.max(1, nodeAmounts.size());
        double dstAvailH = Math.max(60, usableH - dstGap * (nDst - 1));

        double dstSum = 0.0;
        for (double v : nodeAmounts.values()) dstSum += v;
        if (dstSum <= 0) dstSum = 1.0;

        // Compact centered Left Income node (62% of vertical canvas -> dramatic S-curve arcs above & below)
        double srcSpanH = usableH * 0.62;
        double srcTopY = diagramTop + (usableH - srcSpanH) / 2.0;
        String srcTitle = income > 0 ? "Aylık Gelir" : "Toplam Gider";
        Color srcColor = income > 0 ? Theme.ACCENT_GREEN : Theme.PRIMARY_BLUE;

        g2.setColor(VisualKit.withAlpha(srcColor, 36));
        g2.fill(new RoundRectangle2D.Double(srcBarX - 3, srcTopY - 2, srcBarW + 6, srcSpanH + 4, 10, 10));
        g2.setPaint(new GradientPaint(srcBarX, (float) srcTopY, srcColor.brighter(), srcBarX, (float) (srcTopY + srcSpanH), srcColor));
        g2.fill(new RoundRectangle2D.Double(srcBarX, srcTopY, srcBarW, srcSpanH, 8, 8));

        g2.setFont(Theme.FONT_SMALL_BOLD);
        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(srcTitle, padX, (int) Math.round(srcTopY + srcSpanH / 2.0) - 6);
        g2.setFont(Theme.FONT_HEADER);
        g2.setColor(srcColor);
        g2.drawString(Theme.displayCurrency(sourceTotal), padX, (int) Math.round(srcTopY + srcSpanH / 2.0) + 13);

        // Compute balanced target node heights with generous vertical gaps
        double[] dstHeights = new double[nDst];
        double rawSum = 0.0;
        int si = 0;
        for (double v : nodeAmounts.values()) {
            dstHeights[si] = Math.max(20.0, dstAvailH * (v / dstSum));
            rawSum += dstHeights[si];
            si++;
        }
        double norm = rawSum > dstAvailH ? (dstAvailH / rawSum) : 1.0;

        activeRibbons.clear();
        double curSrcY = srcTopY;
        double curDstY = diagramTop;
        int idx = 0;

        for (Map.Entry<String, Double> entry : nodeAmounts.entrySet()) {
            String label = entry.getKey();
            double val = entry.getValue();
            Color col = nodeColors.get(label);
            double pct = (val / dstSum) * 100.0;

            double sliceSrcH = srcSpanH * (val / dstSum);
            double sliceDstH = dstHeights[idx] * norm;

            Shape ribbon = buildSankeyRibbon(
                    srcBarX + srcBarW + 2, curSrcY, curSrcY + sliceSrcH,
                    dstBarX - 2, curDstY, curDstY + sliceDstH
            );

            boolean hovered = (hoveredIdx == idx);
            int aL = hovered ? 120 : 54;
            int aR = hovered ? 168 : 92;
            g2.setPaint(new GradientPaint(srcBarX + srcBarW, 0, VisualKit.withAlpha(srcColor, aL),
                    dstBarX, 0, VisualKit.withAlpha(col, aR)));
            g2.fill(ribbon);

            if (hovered) {
                g2.setColor(VisualKit.withAlpha(col, 175));
                g2.setStroke(new BasicStroke(1.2f));
                g2.draw(ribbon);
            }

            // Target Node rounded pill bar
            g2.setPaint(new GradientPaint(dstBarX, (float) curDstY, col.brighter(), dstBarX, (float) (curDstY + sliceDstH), col));
            g2.fill(new RoundRectangle2D.Double(dstBarX, curDstY, dstBarW, sliceDstH, 7, 7));

            // Right label + value + share %
            int textCenterY = (int) Math.round(curDstY + sliceDstH / 2.0);
            Rectangle lblRect = new Rectangle(dstBarX + dstBarW + 10, (int) curDstY - 4, 225, (int) Math.max(22, sliceDstH + 8));

            g2.setFont(hovered ? Theme.FONT_BODY_BOLD : Theme.FONT_SMALL_BOLD);
            g2.setColor(hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_PRIMARY);
            String titleStr = label + " (" + Theme.formatPercent(pct) + ")";
            g2.drawString(titleStr, dstBarX + dstBarW + 12, textCenterY - 1);

            g2.setFont(Theme.FONT_SMALL);
            g2.setColor(hovered ? col : Theme.TEXT_SECONDARY);
            g2.drawString(Theme.displayCurrency(val), dstBarX + dstBarW + 12, textCenterY + 14);

            activeRibbons.add(new FlowRibbon(label, val, pct, col, ribbon, lblRect));

            curSrcY += sliceSrcH;
            curDstY += sliceDstH + dstGap;
            idx++;
        }

        // Hover Tooltip
        if (hoveredIdx >= 0 && hoveredIdx < activeRibbons.size() && hoverPt != null) {
            FlowRibbon r = activeRibbons.get(hoveredIdx);
            String line1 = r.label + " • " + Theme.formatPercent(r.shareOfSourcePct);
            String sub = nodeSubtitles.getOrDefault(r.label, "");
            String line2 = Theme.displayCurrency(r.amount) + (sub.isEmpty() ? "" : " — " + sub);
            drawFloatingTooltip(g2, w, h, hoverPt, r.color, line1, line2);
        }

        g2.dispose();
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
        g2.setColor(Theme.POPUP_BORDER);
        g2.drawRoundRect(tx, ty, bw - 1, bh - 1, 10, 10);

        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(title, tx + 10, ty + 17);
        g2.setFont(Theme.FONT_SMALL);
        g2.setColor(accent);
        g2.drawString(val, tx + 10, ty + 34);
    }
}
