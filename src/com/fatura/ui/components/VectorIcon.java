package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;

/**
 * Reusable VectorIcon JComponent wrapper backed by VectorIcons pure Graphics2D engine.
 */
public class VectorIcon extends JComponent {
    public enum Type {
        DASHBOARD,
        BILLS,
        ANALYTICS,
        BUDGET,
        WARNING,
        DANGER,
        LIGHTBULB,
        FORECAST,
        CALENDAR,
        ADD,
        COPY,
        IMPORT,
        EXPORT,
        CHECK,
        HEALTH,
        SAVINGS,
        WALLET,
        TRASH,
        EDIT,
        SEARCH,
        EMPTY_DOC,
        EYE,
        EYE_OFF,
        UPLOAD,
        GOAL,
        CARD,
        SUN,
        MOON,
        BELL
    }

    private final Type type;
    private final int size;
    private Color color;

    public VectorIcon(Type type, int size, Color color) {
        this.type = type;
        this.size = size;
        this.color = color;
        setPreferredSize(new Dimension(size, size));
        setMinimumSize(new Dimension(size, size));
        setMaximumSize(new Dimension(size, size));
        setOpaque(false);
    }

    public void setColor(Color color) {
        this.color = color;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();
        int pad = 2;
        int drawW = Math.max(4, w - pad * 2);
        int drawH = Math.max(4, h - pad * 2);

        g2.translate(pad, pad);
        VectorIcons.paintIcon(g2, type, drawW, drawH, color != null ? color : Theme.TEXT_PRIMARY);
        g2.dispose();
    }

    public static void paintIcon(Graphics2D g2, Type type, int w, int h, Color color) {
        VectorIcons.paintIcon(g2, type, w, h, color);
    }
}
