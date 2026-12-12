package com.fatura.ui.components;

import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.util.*;
import java.util.List;

public class DonutChartPanel extends ModernCard {
    private Map<Category, Double> data = new EnumMap<>(Category.class);
    private Map<Category, Double> budgetLimits = new EnumMap<>(Category.class);
    private double totalAmount = 0.0;
    private Category hoveredCategory = null;
    private Point hoverPoint = null;

    private final JPanel chartCanvas;
    private final JPanel legendPanel;

    public DonutChartPanel() {
        super(18);
        setLayout(new BorderLayout(10, 0));
        setMinimumSize(new Dimension(0, 280));

        // Header Title with Icon
        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        titlePanel.setOpaque(false);
        titlePanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        titlePanel.add(new VectorIcon(VectorIcon.Type.DASHBOARD, 18, Theme.PRIMARY_BLUE));

        JLabel titleLabel = new JLabel("Kategori Dağılımı");
        titleLabel.setFont(Theme.FONT_SUBTITLE);
        titleLabel.setForeground(Theme.TEXT_PRIMARY);
        titlePanel.add(titleLabel);

        add(titlePanel, BorderLayout.NORTH);

        // Content split: Left is canvas (44%), Right is legend (56%) - zero scrollbars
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
        chartCanvas.setPreferredSize(new Dimension(210, 230));
        chartCanvas.setMinimumSize(new Dimension(160, 180));

        chartCanvas.addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverPoint = e.getPoint();
                checkHover(e.getPoint());
            }
        });
        chartCanvas.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoveredCategory = null;
                hoverPoint = null;
                chartCanvas.repaint();
                updateLegendHighlight();
            }
        });

        gbc.gridx = 0;
        gbc.weightx = 0.44;
        contentPanel.add(chartCanvas, gbc);

        legendPanel = new JPanel();
        legendPanel.setOpaque(false);
        legendPanel.setLayout(new BoxLayout(legendPanel, BoxLayout.Y_AXIS));
        legendPanel.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 2));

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

    public void setData(Map<Category, Double> categoryAmounts) {
        this.data = (categoryAmounts != null) ? new EnumMap<>(categoryAmounts) : new EnumMap<>(Category.class);
        this.totalAmount = data.values().stream().mapToDouble(Double::doubleValue).sum();

        updateLegend();
        repaint();
    }

    public void setBudgetLimits(Map<Category, Double> limits) {
        this.budgetLimits = (limits != null) ? new EnumMap<>(limits) : new EnumMap<>(Category.class);
        repaint();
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

        List<Map.Entry<Category, Double>> sorted = new ArrayList<>(data.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        for (Map.Entry<Category, Double> entry : sorted) {
            if (entry.getValue() <= 0) continue;

            Category cat = entry.getKey();
            double amt = entry.getValue();
            double pct = (amt / totalAmount) * 100.0;

            JPanel itemRow = new JPanel(new BorderLayout(6, 0)) {
                @Override
                protected void paintComponent(Graphics g) {
                    if (cat == hoveredCategory) {
                        Theme.setupAntiAliasing(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setColor(new Color(0x22, 0x2D, 0x42));
                        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                        g2.dispose();
                    }
                    super.paintComponent(g);
                }
            };
            itemRow.setOpaque(false);
            itemRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
            itemRow.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            itemRow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Theme.setupAntiAliasing(g);
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setColor(cat.getColor());
                    g2.fillOval(1, 5, 10, 10);
                }
            };
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(12, 20));

            JLabel nameLabel = new JLabel(cat.getDisplayName() + " (" + Theme.formatPercent(pct) + ")");
            nameLabel.setFont(Theme.FONT_SMALL_BOLD);
            nameLabel.setForeground(cat == hoveredCategory ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);

            JLabel amtLabel = new JLabel(Theme.formatCurrency(amt));
            amtLabel.setFont(Theme.FONT_SMALL_BOLD);
            amtLabel.setForeground(cat == hoveredCategory ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);

            itemRow.add(dot, BorderLayout.WEST);
            itemRow.add(nameLabel, BorderLayout.CENTER);
            itemRow.add(amtLabel, BorderLayout.EAST);

            itemRow.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hoveredCategory = cat;
                    chartCanvas.repaint();
                    updateLegendHighlight();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredCategory = null;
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
        for (Component comp : legendPanel.getComponents()) {
            if (comp instanceof JPanel) {
                JPanel row = (JPanel) comp;
                row.repaint();
                Component[] children = row.getComponents();
                if (children.length >= 3 && children[1] instanceof JLabel && children[2] instanceof JLabel) {
                    JLabel nameLbl = (JLabel) children[1];
                    JLabel amtLbl = (JLabel) children[2];
                    boolean matches = (hoveredCategory != null && nameLbl.getText().startsWith(hoveredCategory.getDisplayName()));
                    nameLbl.setForeground(matches ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
                    amtLbl.setForeground(matches ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
                }
            }
        }
    }

    private void paintDonut(Graphics g) {
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        int w = chartCanvas.getWidth();
        int h = chartCanvas.getHeight();

        int size = Math.min(w, h) - 22;
        if (size <= 24) {
            g2.dispose();
            return;
        }

        int cx = w / 2;
        int cy = h / 2;
        int radius = size / 2;
        int holeRadius = (int) (radius * 0.62);

        if (totalAmount <= 0) {
            g2.setColor(Theme.CARD_BORDER);
            g2.setStroke(new BasicStroke(16));
            g2.drawOval(cx - (radius - 8), cy - (radius - 8), (radius - 8) * 2, (radius - 8) * 2);

            g2.setColor(Theme.TEXT_MUTED);
            g2.setFont(Theme.FONT_SMALL_BOLD);
            String emptyText = "Veri Yok";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(emptyText, cx - fm.stringWidth(emptyText) / 2, cy + fm.getAscent() / 2);
            g2.dispose();
            return;
        }

        double currentAngle = 90.0;
        Shape innerCircle = new Ellipse2D.Double(cx - holeRadius, cy - holeRadius, holeRadius * 2, holeRadius * 2);

        for (Map.Entry<Category, Double> entry : data.entrySet()) {
            double amt = entry.getValue();
            if (amt <= 0) continue;

            double sweepAngle = (amt / totalAmount) * 360.0;
            Category cat = entry.getKey();
            boolean isHovered = (cat == hoveredCategory);

            long activeSlices = data.values().stream().filter(v -> v > 0).count();
            double gap = (activeSlices > 1) ? 2.0 : 0.0;
            double effectiveSweep = Math.max(0.5, sweepAngle - gap);

            int expand = isHovered ? 7 : 0;
            Shape sliceOuter = new Ellipse2D.Double(cx - radius - expand, cy - radius - expand, (radius + expand) * 2, (radius + expand) * 2);
            Shape sliceInner = new Ellipse2D.Double(cx - holeRadius, cy - holeRadius, holeRadius * 2, holeRadius * 2);

            Arc2D.Double arc = new Arc2D.Double(
                    cx - radius - expand, cy - radius - expand,
                    (radius + expand) * 2, (radius + expand) * 2,
                    currentAngle - (gap / 2.0), -effectiveSweep,
                    Arc2D.PIE
            );

            Area sliceArea = new Area(arc);
            sliceArea.intersect(new Area(sliceOuter));
            sliceArea.subtract(new Area(sliceInner));

            // Soft outer glow for hovered slice
            if (isHovered) {
                g2.setColor(new Color(cat.getColor().getRed(), cat.getColor().getGreen(), cat.getColor().getBlue(), 75));
                g2.setStroke(new BasicStroke(4f));
                g2.draw(sliceArea);
            }

            g2.setColor(isHovered ? cat.getColor().brighter() : cat.getColor());
            g2.fill(sliceArea);

            currentAngle -= sweepAngle;
        }

        // Center hole
        g2.setColor(Theme.CARD_BG);
        g2.fill(innerCircle);

        g2.setColor(hoveredCategory != null ? hoveredCategory.getColor() : Theme.CARD_BORDER);
        g2.setStroke(new BasicStroke(1.3f));
        g2.draw(innerCircle);

        // Center text: Category Name + Amount + Percentage (when hovered) or Total
        if (hoveredCategory != null) {
            double hAmt = data.getOrDefault(hoveredCategory, 0.0);
            double hPct = (totalAmount > 0) ? (hAmt / totalAmount) * 100.0 : 0.0;

            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(hoveredCategory.getColor());
            FontMetrics fmTitle = g2.getFontMetrics();
            String cTitle = hoveredCategory.getDisplayName();
            g2.drawString(cTitle, cx - fmTitle.stringWidth(cTitle) / 2, cy - 12);

            g2.setFont(Theme.FONT_HEADER);
            g2.setColor(Theme.TEXT_PRIMARY);
            FontMetrics fmAmt = g2.getFontMetrics();
            String cAmt = Theme.formatCurrency(hAmt);
            g2.drawString(cAmt, cx - fmAmt.stringWidth(cAmt) / 2, cy + 6);

            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(Theme.TEXT_SECONDARY);
            FontMetrics fmPct = g2.getFontMetrics();
            String cPct = Theme.formatPercent(hPct);
            g2.drawString(cPct, cx - fmPct.stringWidth(cPct) / 2, cy + 23);
        } else {
            g2.setFont(Theme.FONT_SMALL_BOLD);
            g2.setColor(Theme.TEXT_MUTED);
            FontMetrics fmTitle = g2.getFontMetrics();
            String cTitle = "Toplam";
            g2.drawString(cTitle, cx - fmTitle.stringWidth(cTitle) / 2, cy - 4);

            g2.setFont(Theme.FONT_HEADER);
            g2.setColor(Theme.TEXT_PRIMARY);
            FontMetrics fmAmt = g2.getFontMetrics();
            String cAmt = Theme.formatCurrency(totalAmount);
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
        String line2 = "Tutar: " + Theme.formatCurrency(amount);
        String line3 = "Pay: " + Theme.formatPercent(pct);

        String line4 = "";
        Color line4Color = Theme.TEXT_MUTED;
        if (limit > 0) {
            double usage = (amount / limit) * 100.0;
            if (amount > limit) {
                line4 = "Bütçe: " + Theme.formatPercent(usage) + " (+" + Theme.formatCurrency(amount - limit) + ")";
                line4Color = Theme.ACCENT_DANGER;
            } else {
                line4 = "Bütçe: " + Theme.formatPercent(usage) + " (Kalan: " + Theme.formatCurrency(limit - amount) + ")";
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

        g2.setColor(new Color(0x09, 0x0D, 0x16, 242));
        g2.fillRoundRect(tipX, tipY, tipW, tipH, 10, 10);

        g2.setColor(cat.getColor());
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(tipX, tipY, tipW, tipH, 10, 10);

        g2.setColor(cat.getColor());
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

    private void checkHover(Point p) {
        if (totalAmount <= 0) return;

        int w = chartCanvas.getWidth();
        int h = chartCanvas.getHeight();
        int cx = w / 2;
        int cy = h / 2;
        int size = Math.min(w, h) - 22;
        int radius = size / 2;
        int holeRadius = (int) (radius * 0.62);

        double dist = p.distance(cx, cy);
        if (dist < holeRadius || dist > radius + 10) {
            if (hoveredCategory != null) {
                hoveredCategory = null;
                chartCanvas.repaint();
                updateLegendHighlight();
            }
            return;
        }

        double dx = p.x - cx;
        double dy = p.y - cy;
        double rad = Math.atan2(dy, dx);
        double deg = Math.toDegrees(rad);
        if (deg < 0) deg += 360;

        double clockwiseFromTop = (deg + 90) % 360;

        double currentAngle = 0.0;
        Category found = null;
        for (Map.Entry<Category, Double> entry : data.entrySet()) {
            if (entry.getValue() <= 0) continue;
            double sweep = (entry.getValue() / totalAmount) * 360.0;
            if (clockwiseFromTop >= currentAngle && clockwiseFromTop < currentAngle + sweep) {
                found = entry.getKey();
                break;
            }
            currentAngle += sweep;
        }

        if (found != hoveredCategory) {
            hoveredCategory = found;
            chartCanvas.repaint();
            updateLegendHighlight();
        }
    }
}
