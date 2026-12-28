package com.fatura.ui.components;

import com.fatura.model.Category;
import com.fatura.ui.CategoryStyle;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;

/**
 * macOS Storage / Apple Fitness styled Donut Chart:
 * - RadialGradientPaint light depth per slice
 * - 2px crisp dark separator gap (#11192B) between slices
 * - Hover or click expands slice outward (+6px) with soft glow and center category vector badge
 * - Interactive legend with category VectorIcons, proportional slim progress bars, and right-aligned amounts
 */
public class DonutChartPanel extends ModernCard {
    private Map<Category, Double> data = new EnumMap<>(Category.class);
    private Map<Category, Double> budgetLimits = new EnumMap<>(Category.class);
    private Map<Category, Double> prevMonthData = null;
    private boolean diffMode = false;
    private double totalAmount = 0.0;
    private Category hoveredCategory = null;
    private Category selectedCategory = null;
    private Point hoverPoint = null;
    private final Map<Category, Double> sliceExpandFactor = new EnumMap<>(Category.class);
    private javax.swing.Timer expandTimer;

    private final JPanel chartCanvas;
    private final JPanel legendPanel;

    public DonutChartPanel() {
        super(20);
        setCornerRadius(16);
        setHoverEnabled(true);
        setLayout(new BorderLayout(12, 0));
        setMinimumSize(new Dimension(0, 300));

        // Header Title (13px muted Slate card header)
        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titlePanel.setOpaque(false);
        titlePanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 10, 0));

        titlePanel.add(new VectorIcon(VectorIcon.Type.DASHBOARD, 16, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel("Kategori Dağılımı");
        titleLabel.setFont(Theme.FONT_HEADER);
        titleLabel.setForeground(Theme.TEXT_SECONDARY);
        titlePanel.add(titleLabel);

        add(titlePanel, BorderLayout.NORTH);

        // Content split: Left canvas (44%), Right legend (56%) - zero scrollbars
        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        chartCanvas = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintDonut(g);
            }
        };
        chartCanvas.setOpaque(false);
        chartCanvas.setPreferredSize(new Dimension(215, 235));
        chartCanvas.setMinimumSize(new Dimension(160, 185));
        chartCanvas.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        chartCanvas.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPoint = e.getPoint();
                checkHover(e.getPoint());
            }
        });
        chartCanvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                Category hit = findSliceAt(e.getPoint());
                selectedCategory = (hit == selectedCategory) ? null : hit;
                chartCanvas.repaint();
                triggerHoverAnimation();
                updateLegendHighlight();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredCategory = null;
                hoverPoint = null;
                chartCanvas.repaint();
                triggerHoverAnimation();
                updateLegendHighlight();
            }
        });

        gbc.gridx = 0;
        gbc.weightx = 0.44;
        contentPanel.add(chartCanvas, gbc);

        legendPanel = new JPanel();
        legendPanel.setOpaque(false);
        legendPanel.setLayout(new BoxLayout(legendPanel, BoxLayout.Y_AXIS));
        legendPanel.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 2));

        JPanel legendWrapper = new JPanel(new GridBagLayout());
        legendWrapper.setOpaque(false);
        GridBagConstraints lGbc = new GridBagConstraints();
        lGbc.gridx = 0;
        lGbc.gridy = 0;
        lGbc.weightx = 1.0;
        lGbc.fill = GridBagConstraints.HORIZONTAL;
        legendWrapper.add(legendPanel, lGbc);

        gbc.gridx = 1;
        gbc.weightx = 0.56;
        contentPanel.add(legendWrapper, gbc);

        add(contentPanel, BorderLayout.CENTER);
    }

    private Category getActiveCategory() {
        return (hoveredCategory != null) ? hoveredCategory : selectedCategory;
    }

    public void setData(Map<Category, Double> categoryAmounts) {
        this.data = (categoryAmounts != null) ? new EnumMap<>(categoryAmounts) : new EnumMap<>(Category.class);
        this.totalAmount = data.values().stream().mapToDouble(Double::doubleValue).sum();
        if (selectedCategory != null && data.getOrDefault(selectedCategory, 0.0) <= 0) {
            selectedCategory = null;
        }
        updateLegend();
        repaint();
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public boolean containsCategory(Category cat) {
        return cat != null && data.getOrDefault(cat, 0.0) > 0;
    }

    public void setBudgetLimits(Map<Category, Double> limits) {
        this.budgetLimits = (limits != null) ? new EnumMap<>(limits) : new EnumMap<>(Category.class);
        repaint();
    }

    public void setDiffData(boolean diffEnabled, Map<Category, Double> previousMonthAmounts) {
        this.diffMode = diffEnabled;
        this.prevMonthData = (previousMonthAmounts != null) ? new EnumMap<>(previousMonthAmounts) : null;
        updateLegend();
        repaint();
    }

    private List<Map.Entry<Category, Double>> getSortedPositiveEntries() {
        List<Map.Entry<Category, Double>> sorted = new ArrayList<>();
        for (Map.Entry<Category, Double> e : data.entrySet()) {
            if (e.getValue() > 0) sorted.add(e);
        }
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return sorted;
    }

    private void updateLegend() {
        legendPanel.removeAll();

        if (totalAmount <= 0) {
            JLabel emptyLabel = new JLabel("Henüz harcama kaydı yok");
            emptyLabel.setFont(Theme.FONT_BODY);
            emptyLabel.setForeground(Theme.TEXT_MUTED);
            legendPanel.add(emptyLabel);
            legendPanel.revalidate();
            return;
        }

        List<Map.Entry<Category, Double>> sorted = getSortedPositiveEntries();

        for (Map.Entry<Category, Double> entry : sorted) {
            Category cat = entry.getKey();
            double amt = entry.getValue();
            double pct = (amt / totalAmount) * 100.0;

            JPanel itemRow = new JPanel(new BorderLayout(8, 2)) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (cat == getActiveCategory()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        VisualKit.applyQualityHints(g2);
                        Color catCol = CategoryStyle.colorFor(cat);
                        g2.setColor(VisualKit.withAlpha(catCol, 26));
                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                        g2.setColor(VisualKit.withAlpha(catCol, 95));
                        g2.setStroke(new BasicStroke(1.0f));
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                        g2.dispose();
                    }
                    super.paintComponent(g);
                }
            };
            itemRow.setName(cat.name());
            itemRow.setOpaque(false);
            itemRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 33));
            itemRow.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            itemRow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            // Left: 22x22 category VectorIcon glass badge
            itemRow.add(VectorIcons.createCategoryBadge(cat, 22), BorderLayout.WEST);

            // Right-side Stack: Top labels (name + pct | currency) + bottom slim proportional bar
            JPanel rightStack = new JPanel(new BorderLayout(0, 2));
            rightStack.setOpaque(false);

            JPanel textLine = new JPanel(new BorderLayout(4, 0));
            textLine.setOpaque(false);

            JLabel nameLabel = new JLabel(cat.getDisplayName() + " (" + Theme.formatPercent(pct) + ")");
            nameLabel.setFont(Theme.FONT_SMALL_BOLD);
            nameLabel.setForeground(cat == getActiveCategory() ? Theme.TEXT_PRIMARY : Theme.TEXT_PRIMARY);

            String amtDisplay = Theme.displayCurrency(amt);
            Color amtCol = cat == getActiveCategory() ? CategoryStyle.colorFor(cat) : Theme.TEXT_SECONDARY;
            if (diffMode && prevMonthData != null) {
                double prevVal = prevMonthData.getOrDefault(cat, 0.0);
                double diffVal = amt - prevVal;
                if (Math.abs(diffVal) >= 1.0) {
                    String sign = diffVal > 0 ? "+" : "-";
                    amtDisplay = amtDisplay + " (" + sign + Theme.displayCurrency(Math.abs(diffVal)).replace(" ₺", "₺") + ")";
                    if (cat != getActiveCategory()) {
                        amtCol = diffVal > 0 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN;
                    }
                }
            }
            JLabel amtLabel = new JLabel(amtDisplay);
            amtLabel.setFont(Theme.FONT_SMALL_BOLD);
            amtLabel.setForeground(amtCol);

            textLine.add(nameLabel, BorderLayout.WEST);
            textLine.add(amtLabel, BorderLayout.EAST);
            rightStack.add(textLine, BorderLayout.CENTER);

            JComponent slimBar = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    int bw = getWidth();
                    int bh = 3;
                    g2.setColor(Theme.TRACK_BG);
                    g2.fillRoundRect(0, 0, bw, bh, bh, bh);

                    int fillW = Math.max(4, (int) Math.round((pct / 100.0) * bw));
                    Color barCol = CategoryStyle.colorFor(cat);
                    g2.setPaint(new GradientPaint(0, 0, barCol.brighter(), fillW, 0, barCol));
                    g2.fillRoundRect(0, 0, fillW, bh, bh, bh);
                    g2.dispose();
                }
            };
            slimBar.setOpaque(false);
            slimBar.setPreferredSize(new Dimension(0, 4));
            rightStack.add(slimBar, BorderLayout.SOUTH);

            itemRow.add(rightStack, BorderLayout.CENTER);

            itemRow.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hoveredCategory = cat;
                    triggerHoverAnimation();
                    chartCanvas.repaint();
                    updateLegendHighlight();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    selectedCategory = (selectedCategory == cat) ? null : cat;
                    triggerHoverAnimation();
                    chartCanvas.repaint();
                    updateLegendHighlight();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredCategory = null;
                    triggerHoverAnimation();
                    chartCanvas.repaint();
                    updateLegendHighlight();
                }
            });

            legendPanel.add(itemRow);
            legendPanel.add(Box.createVerticalStrut(2));
        }

        legendPanel.revalidate();
        legendPanel.repaint();
    }

    private void updateLegendHighlight() {
        Category active = getActiveCategory();
        for (Component comp : legendPanel.getComponents()) {
            if (comp instanceof JPanel) {
                JPanel row = (JPanel) comp;
                row.repaint();
                String name = row.getName();
                boolean matches = (active != null && active.name().equals(name));
                if (row.getComponentCount() >= 2 && row.getComponent(1) instanceof JPanel) {
                    JPanel rightStack = (JPanel) row.getComponent(1);
                    if (rightStack.getComponentCount() >= 1 && rightStack.getComponent(0) instanceof JPanel) {
                        JPanel textLine = (JPanel) rightStack.getComponent(0);
                        if (textLine.getComponentCount() >= 2) {
                            JLabel nameLbl = (JLabel) textLine.getComponent(0);
                            JLabel amtLbl = (JLabel) textLine.getComponent(1);
                            nameLbl.setForeground(matches ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
                            amtLbl.setForeground(matches ? CategoryStyle.colorFor(active) : Theme.TEXT_SECONDARY);
                        }
                    }
                }
            }
        }
    }

    private void paintDonut(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = chartCanvas.getWidth();
        int h = chartCanvas.getHeight();
        if (w <= 20 || h <= 20) {
            g2.dispose();
            return;
        }

        int size = Math.min(w, h) - 24;
        if (size <= 44) {
            g2.dispose();
            return;
        }

        float strokeW = 22.0f;
        int cx = w / 2;
        int cy = h / 2;
        double ringR = Math.max(24.0, (size - strokeW) / 2.0);
        int holeRadius = (int) Math.max(18.0, ringR - strokeW * 0.5);

        if (totalAmount <= 0) {
            g2.setColor(Theme.CARD_BORDER);
            g2.setStroke(new BasicStroke(strokeW));
            g2.drawOval((int) Math.round(cx - ringR), (int) Math.round(cy - ringR),
                    (int) Math.round(ringR * 2), (int) Math.round(ringR * 2));

            g2.setColor(Theme.TEXT_MUTED);
            g2.setFont(Theme.FONT_SMALL_BOLD);
            String emptyText = "Veri Yok";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(emptyText, cx - fm.stringWidth(emptyText) / 2, cy + fm.getAscent() / 2);
            g2.dispose();
            return;
        }

        List<Map.Entry<Category, Double>> sorted = getSortedPositiveEntries();
        Category active = getActiveCategory();
        boolean light = Theme.isLightMode();

        // 1. Subtle inner ambient glow inside the ring hole
        Color innerGlowCol = (active != null) ? CategoryStyle.colorFor(active) : Theme.PRIMARY_BLUE;
        RadialGradientPaint innerAmbient = new RadialGradientPaint(
                new Point2D.Float(cx, cy),
                Math.max(16f, holeRadius + 10f),
                new float[]{0.0f, 0.72f, 1.0f},
                new Color[]{
                        VisualKit.withAlpha(innerGlowCol, light ? 22 : 34),
                        VisualKit.withAlpha(innerGlowCol, light ? 8 : 12),
                        VisualKit.withAlpha(innerGlowCol, 0)
                }
        );
        g2.setPaint(innerAmbient);
        g2.fill(new Ellipse2D.Double(cx - holeRadius - 8, cy - holeRadius - 8,
                (holeRadius + 8) * 2.0, (holeRadius + 8) * 2.0));

        // 2. Render slim 22px ring onto transparent ARGB buffer so 3px rounded gaps erase cleanly with zero dark borders
        java.awt.image.BufferedImage ringImg = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D rg = ringImg.createGraphics();
        VisualKit.applyQualityHints(rg);

        List<Double> boundaryAngles = new ArrayList<>();
        double currentAngle = 90.0;
        for (Map.Entry<Category, Double> entry : sorted) {
            boundaryAngles.add(currentAngle);
            double amt = entry.getValue();
            double sweepAngle = (amt / totalAmount) * 360.0;
            Category cat = entry.getKey();
            boolean isActive = (cat == active);
            double animFrac = sliceExpandFactor.getOrDefault(cat, isActive ? 1.0 : 0.0);

            double rMid = ringR + (5.0 * animFrac);
            Color base = CategoryStyle.colorFor(cat);
            Color highlight = VisualKit.interpolate(base, Color.WHITE, isActive ? 0.30 : 0.14);

            if (isActive) {
                rg.setColor(VisualKit.withAlpha(base, light ? 60 : 75));
                rg.setStroke(new BasicStroke(strokeW + 6.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (sorted.size() == 1) {
                    rg.draw(new Ellipse2D.Double(cx - rMid, cy - rMid, rMid * 2.0, rMid * 2.0));
                } else {
                    rg.draw(new Arc2D.Double(cx - rMid, cy - rMid, rMid * 2.0, rMid * 2.0, currentAngle, -sweepAngle, Arc2D.OPEN));
                }
            }

            rg.setPaint(new GradientPaint(
                    (float) (cx - rMid), (float) (cy - rMid), highlight,
                    (float) (cx + rMid), (float) (cy + rMid), base
            ));
            rg.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            if (sorted.size() == 1) {
                rg.draw(new Ellipse2D.Double(cx - rMid, cy - rMid, rMid * 2.0, rMid * 2.0));
            } else {
                rg.draw(new Arc2D.Double(cx - rMid, cy - rMid, rMid * 2.0, rMid * 2.0, currentAngle, -sweepAngle, Arc2D.OPEN));
            }

            currentAngle -= sweepAngle;
        }

        // Smooth 3px rounded gaps between adjacent slices (zero harsh black outline!)
        if (sorted.size() > 1) {
            rg.setComposite(AlphaComposite.Clear);
            rg.setStroke(new BasicStroke(3.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double rIn = Math.max(4.0, ringR - strokeW * 0.5 - 2.0);
            double rOut = ringR + strokeW * 0.5 + 8.0;
            for (double deg : boundaryAngles) {
                double rad = Math.toRadians(deg);
                double cos = Math.cos(rad);
                double sin = -Math.sin(rad);
                rg.draw(new java.awt.geom.Line2D.Double(
                        cx + rIn * cos, cy + rIn * sin,
                        cx + rOut * cos, cy + rOut * sin
                ));
            }
        }
        rg.dispose();

        // Draw subtle ambient drop shadow beneath ring + composite crisp slim ring
        g2.setColor(light ? new Color(15, 23, 42, 16) : new Color(0, 0, 0, 48));
        g2.setStroke(new BasicStroke(strokeW));
        g2.draw(new Ellipse2D.Double(cx - ringR, cy - ringR + 3, ringR * 2.0, ringR * 2.0));
        g2.drawImage(ringImg, 0, 0, null);

        // Minimalist center readout: Category icon + name + amount + % OR Total
        if (active != null) {
            double hAmt = data.getOrDefault(active, 0.0);
            double hPct = (totalAmount > 0) ? (hAmt / totalAmount) * 100.0 : 0.0;

            int badgeSize = (holeRadius >= 46) ? 24 : 18;
            VectorIcons.paintCategoryBadge(g2, active, cx - badgeSize / 2, cy - badgeSize - 10, badgeSize);

            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(CategoryStyle.colorFor(active));
            FontMetrics fmTitle = g2.getFontMetrics();
            String cTitle = active.getDisplayName();
            g2.drawString(cTitle, cx - fmTitle.stringWidth(cTitle) / 2, cy + 4);

            g2.setFont(Theme.FONT_HEADER);
            g2.setColor(Theme.TEXT_PRIMARY);
            FontMetrics fmAmt = g2.getFontMetrics();
            String cAmt = Theme.displayCurrency(hAmt);
            g2.drawString(cAmt, cx - fmAmt.stringWidth(cAmt) / 2, cy + 21);

            g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
            g2.setColor(Theme.TEXT_SECONDARY);
            FontMetrics fmPct = g2.getFontMetrics();
            String cPct = Theme.formatPercent(hPct);
            g2.drawString(cPct, cx - fmPct.stringWidth(cPct) / 2, cy + 35);
        } else {
            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(Theme.TEXT_MUTED);
            FontMetrics fmTitle = g2.getFontMetrics();
            String cTitle = "Toplam";
            g2.drawString(cTitle, cx - fmTitle.stringWidth(cTitle) / 2, cy - 5);

            g2.setFont(Theme.FONT_HEADER);
            g2.setColor(Theme.TEXT_PRIMARY);
            FontMetrics fmAmt = g2.getFontMetrics();
            String cAmt = Theme.displayCurrency(totalAmount);
            g2.drawString(cAmt, cx - fmAmt.stringWidth(cAmt) / 2, cy + fmAmt.getAscent() + 2);
        }

        // Hover tooltip
        if (hoveredCategory != null && hoverPoint != null) {
            double amt = data.getOrDefault(hoveredCategory, 0.0);
            double pct = totalAmount > 0 ? (amt / totalAmount) * 100.0 : 0.0;
            double limit = budgetLimits.getOrDefault(hoveredCategory, 0.0);
            paintEnhancedTooltip(g2, hoveredCategory, amt, pct, limit, hoverPoint.x, hoverPoint.y, w, h);
        }
        g2.dispose();
    }

    private void paintEnhancedTooltip(Graphics2D g2, Category cat, double amount, double pct, double limit, int mouseX, int mouseY, int w, int h) {
        String line1 = cat.getDisplayName();
        String line2 = "Tutar: " + Theme.displayCurrency(amount);
        String line3 = "Pay: " + Theme.formatPercent(pct);

        String line4 = "";
        Color line4Color = Theme.TEXT_MUTED;
        if (limit > 0) {
            double usage = (amount / limit) * 100.0;
            if (amount > limit) {
                line4 = "Bütçe: " + Theme.formatPercent(usage) + " (+" + Theme.displayCurrency(amount - limit) + ")";
                line4Color = Theme.ACCENT_DANGER;
            } else {
                line4 = "Bütçe: " + Theme.formatPercent(usage) + " (Kalan: " + Theme.displayCurrency(limit - amount) + ")";
                line4Color = Theme.ACCENT_GREEN;
            }
        }

        g2.setFont(Theme.FONT_SMALL_BOLD);
        FontMetrics fm = g2.getFontMetrics();
        int maxTextW = Math.max(fm.stringWidth(line1), Math.max(fm.stringWidth(line2), fm.stringWidth(line3)));
        if (!line4.isEmpty()) {
            maxTextW = Math.max(maxTextW, fm.stringWidth(line4));
        }

        int tipW = maxTextW + 24;
        int tipH = line4.isEmpty() ? 58 : 74;

        int tipX = mouseX + 12;
        int tipY = mouseY - 25;

        if (tipX + tipW > w - 6) tipX = Math.max(6, mouseX - tipW - 10);
        if (tipY + tipH > h - 6) tipY = h - tipH - 6;
        if (tipY < 6) tipY = 6;

        g2.setColor(VisualKit.withAlpha(Theme.POPUP_BG, 246));
        g2.fillRoundRect(tipX, tipY, tipW, tipH, 11, 11);

        g2.setColor(Theme.POPUP_BORDER);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(tipX, tipY, tipW, tipH, 11, 11);

        g2.setColor(CategoryStyle.colorFor(cat));
        g2.drawString(line1, tipX + 12, tipY + 16);

        g2.setColor(Theme.TEXT_PRIMARY);
        g2.drawString(line2, tipX + 12, tipY + 34);

        g2.setColor(Theme.TEXT_SECONDARY);
        g2.drawString(line3, tipX + 12, tipY + 50);

        if (!line4.isEmpty()) {
            g2.setColor(line4Color);
            g2.drawString(line4, tipX + 12, tipY + 66);
        }
    }

    private Category findSliceAt(Point p) {
        if (totalAmount <= 0) return null;

        int w = chartCanvas.getWidth();
        int h = chartCanvas.getHeight();
        int cx = w / 2;
        int cy = h / 2;
        int size = Math.min(w, h) - 24;
        double strokeW = 22.0;
        double ringR = Math.max(24.0, (size - strokeW) / 2.0);
        double dist = p.distance(cx, cy);
        if (dist < (ringR - strokeW * 0.5 - 6) || dist > (ringR + strokeW * 0.5 + 10)) {
            return null;
        }

        double dx = p.x - cx;
        double dy = p.y - cy;
        double deg = Math.toDegrees(Math.atan2(dy, dx));
        if (deg < 0) deg += 360;

        double clockwiseFromTop = (deg + 90) % 360;
        double currentAngle = 0.0;
        for (Map.Entry<Category, Double> entry : getSortedPositiveEntries()) {
            double sweep = (entry.getValue() / totalAmount) * 360.0;
            if (clockwiseFromTop >= currentAngle && clockwiseFromTop < currentAngle + sweep) {
                return entry.getKey();
            }
            currentAngle += sweep;
        }
        return null;
    }

    private void triggerHoverAnimation() {
        Category targetActive = getActiveCategory();
        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("monetra.testMode")) {
            for (Category c : Category.values()) {
                sliceExpandFactor.put(c, c == targetActive ? 1.0 : 0.0);
            }
            chartCanvas.repaint();
            return;
        }
        if (expandTimer != null && expandTimer.isRunning()) {
            expandTimer.stop();
        }
        final Map<Category, Double> startMap = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            startMap.put(c, sliceExpandFactor.getOrDefault(c, 0.0));
        }
        expandTimer = VisualKit.animateEaseOutCubic(180, prog -> {
            Category act = getActiveCategory();
            for (Category c : Category.values()) {
                double from = startMap.getOrDefault(c, 0.0);
                double to = (c == act) ? 1.0 : 0.0;
                sliceExpandFactor.put(c, from + (to - from) * prog);
            }
            chartCanvas.repaint();
        }, () -> {
            Category act = getActiveCategory();
            for (Category c : Category.values()) {
                sliceExpandFactor.put(c, c == act ? 1.0 : 0.0);
            }
            chartCanvas.repaint();
        });
    }

    private void checkHover(Point p) {
        Category found = findSliceAt(p);
        if (found != hoveredCategory) {
            hoveredCategory = found;
            triggerHoverAnimation();
            updateLegendHighlight();
        } else if (found != null) {
            chartCanvas.repaint();
        }
    }
}
