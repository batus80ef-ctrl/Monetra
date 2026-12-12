package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * macOS-style pill toggle switch with text label.
 */
public class MacToggleSwitch extends JToggleButton {
    private boolean hovered = false;

    public MacToggleSwitch(String label) {
        super(label);
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setFont(Theme.FONT_SMALL_BOLD);
        setForeground(Theme.TEXT_SECONDARY);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }
        });
        addActionListener(e -> {
            setForeground(isSelected() ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
            repaint();
        });
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        int textW = fm.stringWidth(getText());
        return new Dimension(textW + 52, 26);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        int h = getHeight();
        int trackW = 36;
        int trackH = 20;
        int trackX = 2;
        int trackY = (h - trackH) / 2;

        // Track
        if (isSelected()) {
            g2.setColor(hovered ? Theme.PRIMARY_BLUE.brighter() : Theme.PRIMARY_BLUE);
        } else {
            g2.setColor(hovered ? Theme.CARD_HOVER : Theme.CARD_BORDER);
        }
        g2.fillRoundRect(trackX, trackY, trackW, trackH, trackH, trackH);

        // Subtle border
        g2.setColor(new Color(255, 255, 255, 35));
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(trackX, trackY, trackW - 1, trackH - 1, trackH, trackH);

        // Knob
        int knobD = 14;
        int knobX = isSelected() ? (trackX + trackW - knobD - 3) : (trackX + 3);
        int knobY = trackY + (trackH - knobD) / 2;

        g2.setColor(new Color(0, 0, 0, 60));
        g2.fillOval(knobX, knobY + 1, knobD, knobD);

        g2.setColor(Color.WHITE);
        g2.fillOval(knobX, knobY, knobD, knobD);

        // Label
        g2.setFont(getFont());
        g2.setColor(isSelected() ? Theme.PRIMARY_BLUE : (hovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY));
        FontMetrics fm = g2.getFontMetrics();
        int textY = (h - fm.getHeight()) / 2 + fm.getAscent();
        g2.drawString(getText(), trackX + trackW + 8, textY);

        g2.dispose();
    }
}
