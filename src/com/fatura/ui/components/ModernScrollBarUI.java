package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;

/**
 * macOS-inspired 8px dark capsule scrollbar with clear #475569 / #64748B visibility on #0F172A track.
 */
public class ModernScrollBarUI extends BasicScrollBarUI {
    private static final int THUMB_WIDTH = 8;
    private static final Color THUMB_NORMAL = new Color(0x47, 0x55, 0x69);
    private static final Color THUMB_HOVER = new Color(0x64, 0x74, 0x8B);
    private static final Color THUMB_DRAG = new Color(0x94, 0xA3, 0xB8);

    public static ComponentUI createUI(JComponent c) {
        return new ModernScrollBarUI();
    }

    @Override
    protected void configureScrollBarColors() {
        this.thumbColor = Theme.isLightMode() ? new Color(0xCB, 0xD5, 0xE1) : THUMB_NORMAL;
        this.thumbHighlightColor = Theme.isLightMode() ? new Color(0x94, 0xA3, 0xB8) : THUMB_HOVER;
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
        g.setColor(Theme.BG_DARK);
        g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        boolean light = Theme.isLightMode();
        Color norm = light ? new Color(0xCB, 0xD5, 0xE1) : THUMB_NORMAL;
        Color hov = light ? new Color(0x94, 0xA3, 0xB8) : THUMB_HOVER;
        Color drg = light ? new Color(0x64, 0x74, 0x8B) : THUMB_DRAG;
        Color fill = isDragging ? drg : (isThumbRollover() ? hov : norm);
        g2.setColor(fill);

        if (scrollbar.getOrientation() == Adjustable.VERTICAL) {
            int x = thumbBounds.x + Math.max(0, (thumbBounds.width - THUMB_WIDTH) / 2);
            int y = thumbBounds.y + 2;
            int w = THUMB_WIDTH;
            int h = Math.max(thumbBounds.height - 4, 24);
            g2.fillRoundRect(x, y, w, h, THUMB_WIDTH, THUMB_WIDTH);
        } else {
            int x = thumbBounds.x + 2;
            int y = thumbBounds.y + Math.max(0, (thumbBounds.height - THUMB_WIDTH) / 2);
            int w = Math.max(thumbBounds.width - 4, 24);
            int h = THUMB_WIDTH;
            g2.fillRoundRect(x, y, w, h, THUMB_WIDTH, THUMB_WIDTH);
        }
        g2.dispose();
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return (scrollbar.getOrientation() == Adjustable.VERTICAL)
                ? new Dimension(12, super.getPreferredSize(c).height)
                : new Dimension(super.getPreferredSize(c).width, 12);
    }
}
