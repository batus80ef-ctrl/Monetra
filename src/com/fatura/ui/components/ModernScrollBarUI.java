package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

/**
 * macOS-inspired 6px dark semi-transparent capsule scrollbar with zero arrows.
 */
public class ModernScrollBarUI extends BasicScrollBarUI {
    private static final int THUMB_WIDTH = 6;

    public static ComponentUI createUI(JComponent c) {
        return new ModernScrollBarUI();
    }

    @Override
    protected void configureScrollBarColors() {
        this.thumbColor = new Color(148, 163, 184, 90);
        this.thumbHighlightColor = new Color(56, 189, 248, 165);
        this.trackColor = Theme.BG_DARK;
    }

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return createZeroButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return createZeroButton();
    }

    private JButton createZeroButton() {
        JButton button = new JButton();
        button.setPreferredSize(new Dimension(0, 0));
        button.setMinimumSize(new Dimension(0, 0));
        button.setMaximumSize(new Dimension(0, 0));
        button.setVisible(false);
        return button;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        // Transparent/subtle dark track without harsh lines
        if (c != null && c.isOpaque()) {
            g.setColor(Theme.BG_DARK);
            g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        }
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }

        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        Color fill = isDragging
                ? new Color(56, 189, 248, 210)
                : (isThumbRollover() ? new Color(148, 163, 184, 175) : new Color(148, 163, 184, 90));
        g2.setColor(fill);

        if (scrollbar.getOrientation() == Adjustable.VERTICAL) {
            int x = thumbBounds.x + Math.max(0, (thumbBounds.width - THUMB_WIDTH) / 2);
            int y = thumbBounds.y + 2;
            int w = THUMB_WIDTH;
            int h = Math.max(thumbBounds.height - 4, 16);
            g2.fillRoundRect(x, y, w, h, THUMB_WIDTH, THUMB_WIDTH);
        } else {
            int x = thumbBounds.x + 2;
            int y = thumbBounds.y + Math.max(0, (thumbBounds.height - THUMB_WIDTH) / 2);
            int w = Math.max(thumbBounds.width - 4, 16);
            int h = THUMB_WIDTH;
            g2.fillRoundRect(x, y, w, h, THUMB_WIDTH, THUMB_WIDTH);
        }
        g2.dispose();
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return (scrollbar.getOrientation() == Adjustable.VERTICAL)
                ? new Dimension(10, super.getPreferredSize(c).height)
                : new Dimension(super.getPreferredSize(c).width, 10);
    }
}
