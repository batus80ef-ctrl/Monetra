package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

/**
 * macOS Sonoma / Sequoia Toast notification system layered cleanly onto JLayeredPane.POPUP_LAYER
 * so it never interferes with JFrame.glassPane (DimmingGlassPane or Ctrl+K Spotlight).
 */
public final class ToastManager {
    public enum ToastType {
        SUCCESS(Theme.ACCENT_GREEN, VectorIcon.Type.CHECK),
        INFO(Theme.PRIMARY_BLUE, VectorIcon.Type.LIGHTBULB),
        WARNING(Theme.ACCENT_WARNING, VectorIcon.Type.WARNING),
        ERROR(Theme.ACCENT_DANGER, VectorIcon.Type.DANGER);

        final Color accent;
        final VectorIcon.Type icon;

        ToastType(Color accent, VectorIcon.Type icon) {
            this.accent = accent;
            this.icon = icon;
        }
    }

    private ToastManager() {}

    public static void show(Component context, String title, String message, ToastType type) {
        if (context == null) return;
        Window win = (context instanceof Window) ? (Window) context : SwingUtilities.getWindowAncestor(context);
        if (!(win instanceof JFrame)) return;

        JFrame frame = (JFrame) win;
        JLayeredPane layered = frame.getLayeredPane();
        if (layered == null) return;

        SwingUtilities.invokeLater(() -> {
            // Remove any previous toast cleanly
            for (Component c : layered.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
                if (c instanceof ToastBanner) {
                    ((ToastBanner) c).dismissImmediately();
                }
            }
            ToastBanner banner = new ToastBanner(layered, title, message, type != null ? type : ToastType.INFO);
            layered.add(banner, JLayeredPane.POPUP_LAYER);
            banner.present();
        });
    }

    private static final class ToastBanner extends JPanel {
        private final JLayeredPane layered;
        private final Color accent;
        private float alpha = 0f;
        private int slideOffset = 22;
        private Timer animTimer;
        private Timer autoHideTimer;

        ToastBanner(JLayeredPane layered, String title, String message, ToastType type) {
            this.layered = layered;
            this.accent = type.accent;

            setOpaque(false);
            setLayout(new BorderLayout(12, 0));
            setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 16));

            add(VectorIcons.createAccentBadge(type.icon, accent, 30), BorderLayout.WEST);

            JPanel textPanel = new JPanel(new GridLayout(2, 1, 0, 2));
            textPanel.setOpaque(false);

            JLabel lblTitle = new JLabel(title != null ? title : "");
            lblTitle.setFont(Theme.FONT_BODY_BOLD);
            lblTitle.setForeground(Theme.TEXT_PRIMARY);

            JLabel lblMsg = new JLabel(message != null ? message : "");
            lblMsg.setFont(Theme.FONT_SMALL);
            lblMsg.setForeground(Theme.TEXT_SECONDARY);

            textPanel.add(lblTitle);
            textPanel.add(lblMsg);
            add(textPanel, BorderLayout.CENTER);

            Dimension pref = getPreferredSize();
            int w = Math.min(Math.max(300, pref.width + 12), Math.max(300, layered.getWidth() - 48));
            int h = Math.max(58, pref.height);
            int targetX = Math.max(16, layered.getWidth() - w - 22);
            int targetY = 52; // Below 38px macOS CustomWindowChrome
            setBounds(targetX + slideOffset, targetY, w, h);
        }

        void present() {
            final int endX = Math.max(16, layered.getWidth() - getWidth() - 22);
            final int startX = endX + 24;
            final int y = 52;

            animTimer = VisualKit.animateEaseOutCubic(220, p -> {
                alpha = (float) p;
                slideOffset = (int) Math.round(24 * (1.0 - p));
                setLocation((int) Math.round(startX + (endX - startX) * p), y);
                repaint();
            }, () -> {
                autoHideTimer = new Timer(2900, e -> dismissSmoothly());
                autoHideTimer.setRepeats(false);
                autoHideTimer.start();
            });
        }

        void dismissSmoothly() {
            if (autoHideTimer != null) autoHideTimer.stop();
            if (animTimer != null) animTimer.stop();
            final int startX = getX();
            final int y = getY();
            animTimer = VisualKit.animateEaseOutCubic(200, p -> {
                alpha = (float) (1.0 - p);
                setLocation(startX + (int) Math.round(18 * p), y);
                repaint();
            }, this::dismissImmediately);
        }

        void dismissImmediately() {
            if (autoHideTimer != null) autoHideTimer.stop();
            if (animTimer != null) animTimer.stop();
            Container parent = getParent();
            if (parent != null) {
                parent.remove(this);
                parent.repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));

            int w = getWidth();
            int h = getHeight();
            int arc = 14;

            // Soft shadow
            for (int s = 3; s >= 1; s--) {
                g2.setColor(new Color(0, 0, 0, 32 - s * 7));
                g2.fillRoundRect(0, s, w, h - 1, arc + s, arc + s);
            }

            // Frosted glass fill
            RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, w - 1, h - 2, arc, arc);
            g2.setPaint(new GradientPaint(
                    0, 0, VisualKit.withAlpha(Theme.GLASS_TOP, 248),
                    0, h, VisualKit.withAlpha(Theme.POPUP_BG, 250)
            ));
            g2.fill(shape);

            // Top specular highlight
            g2.setColor(new Color(255, 255, 255, Theme.isLightMode() ? 180 : 36));
            g2.drawLine(10, 1, w - 12, 1);

            // Accent-tinted glass border
            g2.setColor(VisualKit.withAlpha(accent, 145));
            g2.setStroke(new BasicStroke(1.1f));
            g2.draw(shape);

            g2.dispose();
            super.paintComponent(g);
        }
    }
}
