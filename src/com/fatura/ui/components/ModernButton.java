package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class ModernButton extends JButton {
    public enum Style {
        PRIMARY,
        SUCCESS,
        DANGER,
        SECONDARY,
        GHOST
    }

    private final Style style;
    private boolean isHovered = false;
    private boolean isPressed = false;
    private final int cornerRadius = 10;

    public ModernButton(String text, Style style) {
        super(text);
        this.style = style;
        init();
    }

    public ModernButton(String text) {
        this(text, Style.PRIMARY);
    }

    private void init() {
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setFont(Theme.FONT_BODY_BOLD);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));

        updateColors();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    isHovered = true;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                isHovered = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    isPressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                isPressed = false;
                repaint();
            }
        });
    }

    @Override
    public void setEnabled(boolean b) {
        super.setEnabled(b);
        setCursor(b ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        if (!b) {
            isHovered = false;
            isPressed = false;
        }
        updateColors();
        repaint();
    }

    private void updateColors() {
        if (!isEnabled()) {
            setForeground(Theme.TEXT_MUTED);
            return;
        }
        switch (style) {
            case PRIMARY:
                setForeground(new Color(0x0F, 0x17, 0x2A));
                break;
            case SUCCESS:
            case DANGER:
            case SECONDARY:
            case GHOST:
            default:
                setForeground(Theme.TEXT_PRIMARY);
                break;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        Color bg;
        Color border = null;

        if (!isEnabled()) {
            bg = new Color(0x1E, 0x29, 0x3B, 140);
            border = new Color(0x33, 0x41, 0x55, 110);
        } else {
            switch (style) {
                case PRIMARY:
                    if (isPressed) bg = Theme.PRIMARY_BLUE_HOVER.darker();
                    else if (isHovered) bg = Theme.PRIMARY_BLUE_HOVER;
                    else bg = Theme.PRIMARY_BLUE;
                    break;
                case SUCCESS:
                    if (isPressed) bg = new Color(0x05, 0x96, 0x69).darker();
                    else if (isHovered) bg = new Color(0x05, 0x96, 0x69);
                    else bg = Theme.ACCENT_GREEN;
                    break;
                case DANGER:
                    if (isPressed) bg = new Color(0xDC, 0x26, 0x26).darker();
                    else if (isHovered) bg = new Color(0xDC, 0x26, 0x26);
                    else bg = Theme.ACCENT_DANGER;
                    break;
                case SECONDARY:
                    if (isPressed) bg = new Color(0x47, 0x55, 0x69);
                    else if (isHovered) bg = new Color(0x3B, 0x47, 0x58);
                    else bg = Theme.CARD_BORDER;
                    break;
                case GHOST:
                default:
                    if (isPressed) bg = new Color(0x33, 0x41, 0x55, 120);
                    else if (isHovered) bg = new Color(0x33, 0x41, 0x55, 80);
                    else bg = new Color(0, 0, 0, 0);
                    border = Theme.CARD_BORDER;
                    break;
            }
        }

        int width = getWidth();
        int height = getHeight();

        g2.setColor(bg);
        g2.fillRoundRect(0, 0, width - 1, height - 1, cornerRadius, cornerRadius);

        if (border != null) {
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1));
            g2.drawRoundRect(0, 0, width - 1, height - 1, cornerRadius, cornerRadius);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
