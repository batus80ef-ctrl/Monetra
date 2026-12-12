package com.fatura.ui.dialog;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;

/**
 * Semi-transparent dark backdrop glass pane shown over MainFrame while a modal sheet is open.
 */
public class DimmingGlassPane extends JComponent {
    private int depth = 0;

    public DimmingGlassPane() {
        setOpaque(false);
        setVisible(false);
        // Absorb mouse clicks behind modal
        addMouseListener(new MouseAdapter() {});
    }

    public void acquire() {
        depth++;
        if (depth > 0 && !isVisible()) {
            setVisible(true);
            repaint();
        }
    }

    public void release() {
        depth = Math.max(0, depth - 1);
        if (depth == 0 && isVisible()) {
            setVisible(false);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(Theme.DIM_OVERLAY);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
    }
}
