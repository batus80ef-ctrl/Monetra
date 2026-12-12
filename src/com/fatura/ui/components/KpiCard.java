package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;

public class KpiCard extends ModernCard {
    private final JLabel lblTitle;
    private final JLabel lblValue;
    private final JLabel lblSubtitle;
    private final JPanel bottomPanel;
    private Color accentColor = Theme.PRIMARY_BLUE;
    private Double progressValue = null; // if non-null, renders custom progress bar

    public KpiCard(String title, String initialValue, String subtitle, Color accentColor) {
        super(16);
        this.accentColor = accentColor;
        setLayout(new BorderLayout(0, 8));
        setMinimumSize(new Dimension(0, 110));

        // Top Header with indicator dot and title
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        topRow.setOpaque(false);

        // Accent indicator dot
        JPanel dot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(accentColor);
                g2.fillOval(0, 4, 10, 10);
            }
        };
        dot.setOpaque(false);
        dot.setPreferredSize(new Dimension(10, 18));
        topRow.add(dot);

        lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_BODY_BOLD);
        lblTitle.setForeground(Theme.TEXT_SECONDARY);
        topRow.add(lblTitle);

        add(topRow, BorderLayout.NORTH);

        // Center: Big value
        lblValue = new JLabel(initialValue);
        lblValue.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 23));
        lblValue.setForeground(Theme.TEXT_PRIMARY);
        add(lblValue, BorderLayout.CENTER);

        // Bottom: subtitle and/or progress bar
        bottomPanel = new JPanel();
        bottomPanel.setOpaque(false);
        bottomPanel.setLayout(new BoxLayout(bottomPanel, BoxLayout.Y_AXIS));

        lblSubtitle = new JLabel(subtitle);
        lblSubtitle.setFont(Theme.FONT_SMALL);
        lblSubtitle.setForeground(Theme.TEXT_MUTED);
        bottomPanel.add(lblSubtitle);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    public void setValue(String value) {
        lblValue.setText(value);
        repaint();
    }

    public void setSubtitle(String subtitle) {
        lblSubtitle.setText(subtitle);
        repaint();
    }

    public void setProgress(Double progressPercentage, Color barColor) {
        this.progressValue = progressPercentage;
        bottomPanel.removeAll();

        // Progress bar component
        JPanel progressBar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                if (progressValue == null) return;
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g;

                int w = getWidth();
                int h = getHeight();
                int arc = 6;

                // Track
                g2.setColor(new Color(0x33, 0x41, 0x55));
                g2.fillRoundRect(0, 0, w, h, arc, arc);

                // Fill
                double clamped = Math.min(Math.max(progressValue, 0.0), 100.0);
                int fillW = (int) ((clamped / 100.0) * w);

                Color fill = (barColor != null) ? barColor : (clamped >= 100 ? Theme.ACCENT_DANGER : (clamped >= 80 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN));
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, fillW, h, arc, arc);
            }
        };
        progressBar.setOpaque(false);
        progressBar.setPreferredSize(new Dimension(100, 8));
        progressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));

        bottomPanel.add(Box.createVerticalStrut(4));
        bottomPanel.add(progressBar);
        bottomPanel.add(Box.createVerticalStrut(4));
        bottomPanel.add(lblSubtitle);

        bottomPanel.revalidate();
        repaint();
    }
}
