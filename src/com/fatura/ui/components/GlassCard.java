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
        this(20);
    }

    public GlassCard(LayoutManager layout) {
        setOpaque(false);
        setLayout(layout);
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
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

        // 1. Multi-layer soft ambient drop shadow beneath floating card
        for (int s = 5; s >= 1; s--) {
            int alpha = light ? (11 - s * 2) : (32 - s * 5);
            Color sc = light ? new Color(15, 23, 42, Math.max(2, alpha)) : new Color(2, 4, 12, Math.max(4, alpha));
            g2.setColor(sc);
            g2.fillRoundRect(cardX - s / 2, cardY + s + 1, cardW + s, cardH + 1, arc + s, arc + s);
        }

        // 2. Elevated Matte Slate (#111827) in Dark Mode; Pure Frosted White in Light Mode
        RoundRectangle2D cardShape = new RoundRectangle2D.Double(cardX, cardY, cardW, cardH, arc, arc);
        if (customBackground != null) {
            Color topTint = VisualKit.interpolate(customBackground, Theme.CARD_BG, light ? 0.28 : 0.24);
            Color botTint = VisualKit.interpolate(customBackground, Theme.GLASS_BOTTOM, light ? 0.14 : 0.34);
            int aTop = light ? 236 : 228;
            int aBot = light ? 228 : 238;
            g2.setPaint(new GradientPaint(
                    0, cardY, VisualKit.withAlpha(topTint, aTop),
                    0, cardY + cardH, VisualKit.withAlpha(botTint, aBot)
            ));
        } else {
            Color glassTop = light ? new Color(255, 255, 255, 245) : new Color(0x11, 0x18, 0x27, 238);
            Color glassBot = light ? new Color(250, 251, 253, 240) : new Color(0x0E, 0x14, 0x22, 244);
            if (hoverProgress > 0.0) {
                Color hovTop = light ? new Color(255, 255, 255, 252) : new Color(0x15, 0x1E, 0x30, 244);
                glassTop = VisualKit.interpolate(glassTop, hovTop, hoverProgress);
            }
            g2.setPaint(new GradientPaint(0, cardY, glassTop, 0, cardY + cardH, glassBot));
        }
        g2.fill(cardShape);

        // 3. Ultra-subtle bottom ambient tint + faint 1px top-edge highlight
        Shape prevClip = g2.getClip();
        g2.clip(cardShape);
        if (bottomGlowColor != null) {
            g2.setPaint(new GradientPaint(
                    0, cardY + cardH * 0.56f, VisualKit.withAlpha(bottomGlowColor, 0),
                    0, cardY + cardH, VisualKit.withAlpha(bottomGlowColor, light ? 14 : 18)
            ));
            g2.fillRect(cardX, cardY, cardW, cardH);
        }

        // Inner 1px whisper-quiet top specular hairline
        GradientPaint topHairline = new GradientPaint(
                cardX + 12f, cardY + 1, new Color(255, 255, 255, light ? 120 : 8),
                cardX + cardW * 0.5f, cardY + 1, new Color(255, 255, 255, light ? 220 : 20)
        );
        g2.setPaint(topHairline);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawLine(cardX + arc / 2, cardY + 1, cardX + cardW - arc / 2, cardY + 1);
        g2.setClip(prevClip);

        // 4. Nearly invisible hairline border: Dark rgba(255,255,255,0.06) | Light rgba(15,23,42,0.08)
        if (borderWidth > 0) {
            Color rimColor = (borderColor != null)
                    ? VisualKit.withAlpha(borderColor, Math.min(borderColor.getAlpha(), 95))
                    : (light ? new Color(15, 23, 42, 20) : new Color(255, 255, 255, 15));
            if (hoverProgress > 0.0 && borderColor == null) {
                Color hoverRim = light ? new Color(15, 23, 42, 38) : new Color(255, 255, 255, 34);
                rimColor = VisualKit.interpolate(rimColor, hoverRim, hoverProgress);
            }
            g2.setColor(rimColor);
            g2.setStroke(new BasicStroke(borderWidth));
            g2.drawRoundRect(cardX, cardY, cardW, cardH, arc, arc);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
