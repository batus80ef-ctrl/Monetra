package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;

/**
 * macOS Frosted Glass overlay displayed on JLayeredPane.DRAG_LAYER while dragging
 * a .pdf, .png, or .jpg receipt over the Monetra window.
 */
public class FileDropOverlay extends JPanel {
    public FileDropOverlay() {
        setOpaque(false);
        setLayout(new GridBagLayout());

        GlassCard centerCard = new GlassCard(28);
        centerCard.setCornerRadius(18);
        centerCard.setCardBackground(Theme.MODAL_BG);
        centerCard.setCardBorderColor(Theme.PRIMARY_BLUE);
        centerCard.setLayout(new BoxLayout(centerCard, BoxLayout.Y_AXIS));
        centerCard.setPreferredSize(new Dimension(420, 210));

        JComponent badge = VectorIcons.createAccentBadge(VectorIcon.Type.UPLOAD, Theme.PRIMARY_BLUE, 52);
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel("Fatura veya Dekontu Buraya Bırakın");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel sub = new JLabel(".pdf, .png, .jpg dosyalarından metin ayrıştırılıp otomatik doldurulur");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_SECONDARY);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);

        centerCard.add(badge);
        centerCard.add(Box.createVerticalStrut(14));
        centerCard.add(title);
        centerCard.add(Box.createVerticalStrut(6));
        centerCard.add(sub);
        add(centerCard);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        g2.setColor(Theme.isLightMode() ? new Color(241, 245, 249, 215) : new Color(6, 11, 22, 208));
        g2.fillRect(0, 0, getWidth(), getHeight());

        // Dashed icy-blue drop zone frame
        g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 185));
        g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[]{10f, 8f}, 0f));
        g2.drawRoundRect(22, 22, getWidth() - 44, getHeight() - 44, 20, 20);

        g2.dispose();
        super.paintComponent(g);
    }
}
