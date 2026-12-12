package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

public class ModernTextField extends JTextField {
    private String placeholder = "";
    private boolean isFocused = false;
    private int cornerRadius = 10;

    public ModernTextField() {
        this("");
    }

    public ModernTextField(String placeholder) {
        this.placeholder = placeholder;
        setOpaque(false);
        setBackground(Theme.INPUT_BG);
        setForeground(Theme.TEXT_PRIMARY);
        setCaretColor(Theme.PRIMARY_BLUE);
        setFont(Theme.FONT_BODY);
        setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                isFocused = true;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                isFocused = false;
                repaint();
            }
        });
    }

    public String getPlaceholder() {
        return placeholder;
    }

    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g;

        int width = getWidth();
        int height = getHeight();

        // Background
        g2.setColor(Theme.INPUT_BG);
        g2.fillRoundRect(0, 0, width - 1, height - 1, cornerRadius, cornerRadius);

        // Border
        if (isFocused) {
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.setStroke(new BasicStroke(1.8f));
        } else {
            g2.setColor(Theme.INPUT_BORDER);
            g2.setStroke(new BasicStroke(1f));
        }
        g2.drawRoundRect(1, 1, width - 3, height - 3, cornerRadius, cornerRadius);

        super.paintComponent(g);

        // Paint placeholder if text is empty
        if ((getText() == null || getText().isEmpty()) && !isFocused && placeholder != null && !placeholder.isEmpty()) {
            g2.setColor(Theme.TEXT_MUTED);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int y = (height - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(placeholder, 14, y);
        }
    }
}
