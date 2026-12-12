package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * macOS Sonoma / Sequoia Glass Card surface:
 * - Vertical dark glass gradient (#141D32 -> #0D1424)
 * - 16px rounded corners
 * - Soft multi-pass outer shadow
 * - 1px top specular light reflection highlight
 * - Optional interactive hover transition to icy blue (rgba(56, 189, 248, 0.45))
 */
public class GlassCard extends JPanel {
    private int cornerRadius = 16;
    private Color customBackground = null;
    private Color borderColor = new Color(0x22, 0x30, 0x4A);
    private int borderWidth = 1;
    private boolean hoverEnabled = false;
    private double hoverProgress = 0.0;
    private Timer hoverTimer;

    public GlassCard() {
        this(16);
    }

    public GlassCard(LayoutManager layout) {
        setOpaque(false);
        setLayout(layout);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
    }

    public GlassCard(int padding) {
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    public void setCardBackground(Color color) {
        this.customBackground = color;
        repaint();
    }

    public void setCardBorderColor(Color color) {
        this.borderColor = color;
        repaint();
    }

    public void setBorderWidth(int width) {
        this.borderWidth = width;
        repaint();
    }

    public void setCornerRadius(int radius) {
        this.cornerRadius = radius;
        repaint();
    }

    public void setHoverEnabled(boolean enabled) {
        if (this.hoverEnabled == enabled) return;
        this.hoverEnabled = enabled;
        if (enabled) {
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    animateHover(1.0);
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    Point pt = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), GlassCard.this);
                    if (!GlassCard.this.contains(pt)) {
                        animateHover(0.0);
                    }
                }
            });
        }
    }

    private void animateHover(double target) {
        if (!hoverEnabled) return;
        final double start = hoverProgress;
        if (Math.abs(target - start) < 0.01) {
            hoverProgress = target;
            repaint();
            return;
        }
        if (hoverTimer != null && hoverTimer.isRunning()) {
            hoverTimer.stop();
        }
        hoverTimer = VisualKit.animateEaseOutCubic(160, p -> {
            hoverProgress = start + (target - start) * p;
            repaint();
        }, null);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        if (w <= 4 || h <= 4) {
            g2.dispose();
            super.paintComponent(g);
            return;
        }

        int inset = 2;
        int cardX = inset;
        int cardY = 1;
        int cardW = w - inset * 2 - 1;
        int cardH = h - 4;
        int arc = Math.min(cornerRadius, Math.min(cardW, cardH));

        // 1. Multi-layer soft drop shadow
        for (int s = 3; s >= 1; s--) {
            g2.setColor(new Color(2, 6, 16, 26 - s * 5));
            g2.fillRoundRect(cardX - s / 2, cardY + s, cardW + s, cardH + 1, arc + s, arc + s);
        }

        // 2. Vertical dark glass gradient fill (#141D32 -> #0D1424) or custom tinted surface
        RoundRectangle2D cardShape = new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, arc, arc);
        if (customBackground != null) {
            Color topTint = VisualKit.interpolate(customBackground, new Color(0x1E, 0x29, 0x3B), 0.25);
            Color botTint = VisualKit.interpolate(customBackground, new Color(0x0B, 0x11, 0x20), 0.35);
            g2.setPaint(new GradientPaint(0, cardY, topTint, 0, cardY + cardH, botTint));
        } else {
            Color glassTop = new Color(0x14, 0x1D, 0x32);
            Color glassBottom = new Color(0x0D, 0x14, 0x24);
            if (hoverProgress > 0.0) {
                glassTop = VisualKit.interpolate(glassTop, new Color(0x19, 0x25, 0x3F), hoverProgress);
            }
            g2.setPaint(new GradientPaint(0, cardY, glassTop, 0, cardY + cardH, glassBottom));
        }
        g2.fill(cardShape);

        // 3. Top specular glass reflection (1px highlight along upper edge fading down)
        Shape prevClip = g2.getClip();
        g2.clip(cardShape);
        GradientPaint specSide = new GradientPaint(
                0, cardY, new Color(255, 255, 255, 36),
                0, cardY + 24, new Color(255, 255, 255, 5)
        );
        g2.setPaint(specSide);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(cardX, cardY, cardW, cardH, arc, arc);

        // Crisp 1px bright specular top hairline
        GradientPaint topHairline = new GradientPaint(
                cardX + 12f, cardY + 1, new Color(255, 255, 255, 10),
                cardX + cardW * 0.5f, cardY + 1, new Color(255, 255, 255, 42)
        );
        g2.setPaint(topHairline);
        g2.drawLine(cardX + arc / 2, cardY + 1, cardX + cardW - arc / 2, cardY + 1);
        g2.setClip(prevClip);

        // 4. Outer subtle rim (#22304A -> rgba(56, 189, 248, 0.45) on hover)
        Color baseRim = (borderColor != null) ? borderColor : new Color(0x22, 0x30, 0x4A);
        Color hoverRim = new Color(56, 189, 248, 115); // rgba(56,189,248,0.45)
        Color activeRim = (hoverProgress > 0.0) ? VisualKit.interpolate(baseRim, hoverRim, hoverProgress) : baseRim;
        if (borderWidth > 0) {
            g2.setColor(activeRim);
            g2.setStroke(new BasicStroke(borderWidth));
            g2.drawRoundRect(cardX, cardY, cardW, cardH, arc, arc);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
