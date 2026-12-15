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
    private Color borderColor = null;
    private Color bottomGlowColor = null;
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

    public void setBottomGlowColor(Color glowColor) {
        this.bottomGlowColor = glowColor;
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

        boolean light = Theme.isLightMode();

        // 1. Multi-layer soft drop shadow
        for (int s = 3; s >= 1; s--) {
            int alpha = light ? (10 - s * 2) : (26 - s * 5);
            Color sc = light ? new Color(15, 23, 42, Math.max(2, alpha)) : new Color(2, 6, 16, Math.max(4, alpha));
            g2.setColor(sc);
            g2.fillRoundRect(cardX - s / 2, cardY + s, cardW + s, cardH + 1, arc + s, arc + s);
        }

        // 2. Vertical frosted glass gradient fill or custom tinted surface
        RoundRectangle2D cardShape = new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, arc, arc);
        if (customBackground != null) {
            Color topTint = VisualKit.interpolate(customBackground, Theme.GLASS_TOP, light ? 0.35 : 0.25);
            Color botTint = VisualKit.interpolate(customBackground, Theme.GLASS_BOTTOM, light ? 0.15 : 0.35);
            g2.setPaint(new GradientPaint(0, cardY, topTint, 0, cardY + cardH, botTint));
        } else {
            Color glassTop = Theme.GLASS_TOP;
            Color glassBottom = Theme.GLASS_BOTTOM;
            if (hoverProgress > 0.0) {
                glassTop = VisualKit.interpolate(glassTop, Theme.GLASS_HOVER_TOP, hoverProgress);
            }
            g2.setPaint(new GradientPaint(0, cardY, glassTop, 0, cardY + cardH, glassBottom));
        }
        g2.fill(cardShape);

        // 3. Subtle bottom gradient glow & top specular reflection
        Shape prevClip = g2.getClip();
        g2.clip(cardShape);
        if (bottomGlowColor != null) {
            g2.setPaint(new GradientPaint(
                    0, cardY + cardH * 0.52f, VisualKit.withAlpha(bottomGlowColor, 0),
                    0, cardY + cardH, VisualKit.withAlpha(bottomGlowColor, light ? 20 : 28)
            ));
            g2.fillRect(cardX, cardY, cardW, cardH);
        }

        GradientPaint specSide = new GradientPaint(
                0, cardY, new Color(255, 255, 255, light ? 180 : 36),
                0, cardY + 24, new Color(255, 255, 255, light ? 10 : 5)
        );
        g2.setPaint(specSide);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(cardX, cardY, cardW, cardH, arc, arc);

        GradientPaint topHairline = new GradientPaint(
                cardX + 12f, cardY + 1, new Color(255, 255, 255, light ? 90 : 10),
                cardX + cardW * 0.5f, cardY + 1, new Color(255, 255, 255, light ? 220 : 42)
        );
        g2.setPaint(topHairline);
        g2.drawLine(cardX + arc / 2, cardY + 1, cardX + cardW - arc / 2, cardY + 1);
        g2.setClip(prevClip);

        // 4. Outer subtle rim -> electric blue on hover
        Color baseRim = (borderColor != null) ? borderColor : Theme.CARD_BORDER;
        Color hoverRim = VisualKit.withAlpha(Theme.PRIMARY_BLUE, light ? 145 : 115);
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
