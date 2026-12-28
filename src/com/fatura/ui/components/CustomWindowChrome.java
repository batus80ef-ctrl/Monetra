package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class CustomWindowChrome extends JPanel {
    public static final int HEIGHT = 38;

    private static final Color CLOSE_COLOR = new Color(0xFF, 0x5F, 0x56);
    private static final Color MIN_COLOR = new Color(0xFF, 0xBD, 0x2E);
    private static final Color MAX_COLOR = new Color(0x27, 0xC9, 0x3F);

    private final JFrame targetFrame;
    private final Runnable onSpotlightRequested;
    private Runnable onPrivacyToggled;
    private Runnable onThemeToggled;
    private Runnable onBellClicked;
    private Runnable onHudToggled;
    private Runnable onDemoToggled;
    private int alertBadgeCount = 0;

    private boolean isMaximized = false;
    private Rectangle restoredBounds = null;
    private Point dragOffset = null;

    private boolean lightsHovered = false;
    private boolean spotlightHovered = false;
    private boolean privacyHovered = false;
    private boolean themeHovered = false;
    private boolean bellHovered = false;
    private boolean hudHovered = false;
    private boolean demoHovered = false;
    private boolean demoActive = false;
    private JPanel demoPill;
    private JLabel lblDemoPill;
    private JComponent privacyEyeIcon;
    private JPanel privacyPill;
    private JComponent bellIconComp;
    private JPanel bellPill;

    public CustomWindowChrome(JFrame targetFrame, String titleText, Runnable onSpotlightRequested) {
        this.targetFrame = targetFrame;
        this.onSpotlightRequested = onSpotlightRequested;

        setPreferredSize(new Dimension(0, HEIGHT));
        setMinimumSize(new Dimension(0, HEIGHT));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, HEIGHT));
        setBackground(Theme.TITLEBAR_BG);
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.CARD_BORDER));

        // Left: Traffic Light Buttons
        JPanel trafficLights = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g.create();

                int d = 12;
                int y = (getHeight() - d) / 2;
                int x1 = 16;
                int x2 = x1 + d + 8;
                int x3 = x2 + d + 8;

                // Circles
                paintDot(g2, x1, y, d, CLOSE_COLOR);
                paintDot(g2, x2, y, d, MIN_COLOR);
                paintDot(g2, x3, y, d, MAX_COLOR);

                // Symbols on hover
                if (lightsHovered) {
                    g2.setColor(new Color(0x3B, 0x0A, 0x0A));
                    g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                    // Close '×'
                    g2.drawLine(x1 + 3, y + 3, x1 + d - 4, y + d - 4);
                    g2.drawLine(x1 + d - 4, y + 3, x1 + 3, y + d - 4);

                    // Minimize '−'
                    g2.setColor(new Color(0x45, 0x28, 0x00));
                    g2.drawLine(x2 + 3, y + d / 2, x2 + d - 4, y + d / 2);

                    // Maximize '+'
                    g2.setColor(new Color(0x0A, 0x3B, 0x14));
                    g2.drawLine(x3 + d / 2, y + 3, x3 + d / 2, y + d - 4);
                    g2.drawLine(x3 + 3, y + d / 2, x3 + d - 4, y + d / 2);
                }

                g2.dispose();
            }

            private void paintDot(Graphics2D g2, int x, int y, int d, Color color) {
                g2.setColor(color);
                g2.fillOval(x, y, d, d);
                g2.setColor(new Color(0, 0, 0, 50));
                g2.setStroke(new BasicStroke(0.8f));
                g2.drawOval(x, y, d, d);
            }
        };
        trafficLights.setOpaque(false);
        trafficLights.setPreferredSize(new Dimension(90, HEIGHT));
        trafficLights.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        trafficLights.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                lightsHovered = true;
                trafficLights.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                lightsHovered = false;
                trafficLights.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                int x = e.getX();
                if (x >= 12 && x <= 32) {
                    targetFrame.dispose();
                    System.exit(0);
                } else if (x > 32 && x <= 52) {
                    targetFrame.setState(Frame.ICONIFIED);
                } else if (x > 52 && x <= 74) {
                    toggleMaximize();
                }
            }
        });
        add(trafficLights, BorderLayout.WEST);

        // Center: Thin macOS-style title
        JLabel lblTitle = new JLabel(titleText, SwingConstants.CENTER);
        lblTitle.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 12));
        lblTitle.setForeground(Theme.TEXT_SECONDARY);
        add(lblTitle, BorderLayout.CENTER);

        // Right: Search Pill + Unified Compact Utility Pill Group (F11 Demo, HUD, Theme, Stealth Eye, Bell) + Avatar
        JPanel rightBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        rightBox.setOpaque(false);
        rightBox.setPreferredSize(new Dimension(380, HEIGHT));

        // 1. Minimalist Spotlight Command Pill (Ctrl+K)
        JPanel spotlightPill = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 3)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(spotlightHovered ? Theme.POPUP_HOVER : Theme.CHROME_PILL_BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(spotlightHovered ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, 95) : Theme.GLASS_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        spotlightPill.setOpaque(false);
        spotlightPill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        spotlightPill.setToolTipText("Komut Paleti & Hızlı Giriş (Ctrl+K)");
        spotlightPill.add(new VectorIcon(VectorIcon.Type.SEARCH, 12, Theme.TEXT_SECONDARY));

        JLabel lblCmd = new JLabel("Ctrl+K");
        lblCmd.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 11));
        lblCmd.setForeground(Theme.TEXT_MUTED);
        spotlightPill.add(lblCmd);

        spotlightPill.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { spotlightHovered = true; spotlightPill.repaint(); }
            @Override public void mouseExited(MouseEvent e) { spotlightHovered = false; spotlightPill.repaint(); }
            @Override public void mouseClicked(MouseEvent e) {
                if (onSpotlightRequested != null) onSpotlightRequested.run();
            }
        });
        rightBox.add(spotlightPill);

        // 2. Unified Compact Utility Pill Group (Icon-only buttons with hover tooltips)
        JPanel utilityGroup = new JPanel(new FlowLayout(FlowLayout.CENTER, 2, 2)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(Theme.CHROME_PILL_BG);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 13, 13);
                g2.setColor(Theme.GLASS_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 13, 13);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        utilityGroup.setOpaque(false);

        // 2a. F11 Demo Mode icon button
        demoPill = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                if (demoActive) {
                    g2.setColor(VisualKit.withAlpha(Theme.ACCENT_PURPLE, 42));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                } else if (demoHovered) {
                    g2.setColor(Theme.POPUP_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        demoPill.setOpaque(false);
        demoPill.setPreferredSize(new Dimension(26, 22));
        demoPill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        demoPill.setToolTipText("F11 Demo & Telemetri Modu (F11)");
        JComponent demoIcon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate((getWidth() - 13) / 2, (getHeight() - 13) / 2);
                Color c = demoActive ? Theme.ACCENT_GREEN : (demoHovered ? Theme.ACCENT_PURPLE : Theme.TEXT_SECONDARY);
                VectorIcons.paintIcon(g2, VectorIcon.Type.ANALYTICS, 13, 13, c);
                g2.dispose();
            }
        };
        demoPill.add(demoIcon, BorderLayout.CENTER);
        demoPill.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { demoHovered = true; demoPill.repaint(); }
            @Override public void mouseExited(MouseEvent e) { demoHovered = false; demoPill.repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onDemoToggled != null) onDemoToggled.run(); }
        });
        utilityGroup.add(demoPill);

        // 2b. Mini-HUD icon button
        JPanel hudBtn = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                if (hudHovered) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(Theme.POPUP_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        hudBtn.setOpaque(false);
        hudBtn.setPreferredSize(new Dimension(26, 22));
        hudBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        hudBtn.setToolTipText("Mini-HUD Yüzen Masaüstü Özeti (Ctrl+M)");
        JComponent hudIcon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate((getWidth() - 13) / 2, (getHeight() - 13) / 2);
                VectorIcons.paintIcon(g2, VectorIcon.Type.DASHBOARD, 13, 13, hudHovered ? Theme.PRIMARY_BLUE : Theme.TEXT_SECONDARY);
                g2.dispose();
            }
        };
        hudBtn.add(hudIcon, BorderLayout.CENTER);
        hudBtn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hudHovered = true; hudBtn.repaint(); }
            @Override public void mouseExited(MouseEvent e) { hudHovered = false; hudBtn.repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onHudToggled != null) onHudToggled.run(); }
        });
        utilityGroup.add(hudBtn);

        // 2c. Theme Toggle icon button
        JPanel themeBtn = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                if (themeHovered) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(Theme.POPUP_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        themeBtn.setOpaque(false);
        themeBtn.setPreferredSize(new Dimension(26, 22));
        themeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        themeBtn.setToolTipText(Theme.isLightMode() ? "Koyu Temaya Geç (Ctrl+L)" : "Açık Temaya Geç (Ctrl+L)");
        JComponent themeIcon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate((getWidth() - 13) / 2, (getHeight() - 13) / 2);
                VectorIcon.Type iconType = Theme.isLightMode() ? VectorIcon.Type.MOON : VectorIcon.Type.SUN;
                Color c = Theme.isLightMode() ? Theme.PRIMARY_BLUE : Theme.ACCENT_WARNING;
                VectorIcons.paintIcon(g2, iconType, 13, 13, c);
                g2.dispose();
            }
        };
        themeBtn.add(themeIcon, BorderLayout.CENTER);
        themeBtn.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { themeHovered = true; themeBtn.repaint(); }
            @Override public void mouseExited(MouseEvent e) { themeHovered = false; themeBtn.repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onThemeToggled != null) onThemeToggled.run(); }
        });
        utilityGroup.add(themeBtn);

        // 2d. Stealth Eye icon button (Ctrl+H)
        privacyPill = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                if (Theme.isPrivacyMode()) {
                    g2.setColor(VisualKit.withAlpha(Theme.ACCENT_WARNING, 42));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                } else if (privacyHovered) {
                    g2.setColor(Theme.POPUP_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        privacyPill.setOpaque(false);
        privacyPill.setPreferredSize(new Dimension(26, 22));
        privacyPill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        privacyPill.setToolTipText("Gizlilik Modu (Tutarları Maskele • Ctrl+H)");
        privacyEyeIcon = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate((getWidth() - 14) / 2, (getHeight() - 14) / 2);
                VectorIcon.Type t = Theme.isPrivacyMode() ? VectorIcon.Type.EYE_OFF : VectorIcon.Type.EYE;
                Color c = Theme.isPrivacyMode() ? Theme.ACCENT_WARNING : (privacyHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
                VectorIcons.paintIcon(g2, t, 14, 14, c);
                g2.dispose();
            }
        };
        privacyPill.add(privacyEyeIcon, BorderLayout.CENTER);
        privacyPill.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { privacyHovered = true; privacyPill.repaint(); }
            @Override public void mouseExited(MouseEvent e) { privacyHovered = false; privacyPill.repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onPrivacyToggled != null) onPrivacyToggled.run(); }
        });
        utilityGroup.add(privacyPill);

        // 2e. Notification Bell icon button
        bellPill = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                if (bellHovered) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(Theme.POPUP_HOVER);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        bellPill.setOpaque(false);
        bellPill.setPreferredSize(new Dimension(26, 22));
        bellPill.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        bellPill.setToolTipText("Bildirimler ve Akıllı Uyarılar");
        bellIconComp = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                int ox = (getWidth() - 14) / 2;
                int oy = (getHeight() - 14) / 2;
                g2.translate(ox, oy);
                VectorIcons.paintIcon(g2, VectorIcon.Type.BELL, 14, 14, bellHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
                if (alertBadgeCount > 0) {
                    g2.setColor(Theme.ACCENT_DANGER);
                    g2.fillOval(9, 0, 5, 5);
                }
                g2.dispose();
            }
        };
        bellPill.add(bellIconComp, BorderLayout.CENTER);
        bellPill.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { bellHovered = true; bellPill.repaint(); }
            @Override public void mouseExited(MouseEvent e) { bellHovered = false; bellPill.repaint(); }
            @Override public void mouseClicked(MouseEvent e) { if (onBellClicked != null) onBellClicked.run(); }
        });
        utilityGroup.add(bellPill);

        rightBox.add(utilityGroup);

        // 5. Crisp User Profile Avatar Pill
        JComponent avatarBadge = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                int s = 24;
                g2.setPaint(new GradientPaint(0, 0, Theme.PRIMARY_BLUE, s, s, new Color(0x06, 0xB6, 0xD4)));
                g2.fillOval(0, 0, s, s);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
                FontMetrics fm = g2.getFontMetrics();
                String ini = "M";
                g2.drawString(ini, (s - fm.stringWidth(ini)) / 2, (s - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        };
        avatarBadge.setPreferredSize(new Dimension(24, 24));
        avatarBadge.setToolTipText("Monetra Yerel Profil");
        rightBox.add(avatarBadge);

        rightBox.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        add(rightBox, BorderLayout.EAST);

        // Dragging & Double-click maximize on title bar
        MouseAdapter dragAdapter = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    dragOffset = e.getPoint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dragOffset = null;
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    toggleMaximize();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (dragOffset != null && SwingUtilities.isLeftMouseButton(e)) {
                    Point screen = e.getLocationOnScreen();
                    if (isMaximized && restoredBounds != null) {
                        // Smoothly restore when dragging out of maximized state
                        double relX = (double) dragOffset.x / Math.max(1, getWidth());
                        isMaximized = false;
                        int newW = restoredBounds.width;
                        int newH = restoredBounds.height;
                        int newDragX = (int) (relX * newW);
                        dragOffset = new Point(newDragX, dragOffset.y);
                        targetFrame.setBounds(screen.x - newDragX, screen.y - dragOffset.y, newW, newH);
                    } else {
                        targetFrame.setLocation(screen.x - dragOffset.x, screen.y - dragOffset.y);
                    }
                }
            }
        };
        addMouseListener(dragAdapter);
        addMouseMotionListener(dragAdapter);
    }

    public void toggleMaximize() {
        Rectangle maxBounds = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        if (!isMaximized) {
            restoredBounds = targetFrame.getBounds();
            targetFrame.setBounds(maxBounds);
            isMaximized = true;
        } else {
            if (restoredBounds != null) {
                targetFrame.setBounds(restoredBounds);
            } else {
                targetFrame.setSize(1366, 768);
                targetFrame.setLocationRelativeTo(null);
            }
            isMaximized = false;
        }
    }

    public void setOnPrivacyToggled(Runnable onPrivacyToggled) {
        this.onPrivacyToggled = onPrivacyToggled;
    }

    public void setOnThemeToggled(Runnable onThemeToggled) {
        this.onThemeToggled = onThemeToggled;
    }

    public void setOnBellClicked(Runnable onBellClicked) {
        this.onBellClicked = onBellClicked;
    }

    public void setOnHudToggled(Runnable onHudToggled) {
        this.onHudToggled = onHudToggled;
    }

    public void setOnDemoToggled(Runnable onDemoToggled) {
        this.onDemoToggled = onDemoToggled;
    }

    public void setDemoActive(boolean active) {
        this.demoActive = active;
        if (lblDemoPill != null) {
            lblDemoPill.setText(active ? "DEMO AKTİF" : "F11 Demo");
            lblDemoPill.setForeground(active ? Theme.ACCENT_GREEN : Theme.ACCENT_PURPLE);
        }
        if (demoPill != null) demoPill.repaint();
    }

    public void setAlertBadgeCount(int count) {
        this.alertBadgeCount = Math.max(0, count);
        if (bellIconComp != null) bellIconComp.repaint();
    }

    public void refreshPrivacyState() {
        if (privacyPill != null) privacyPill.repaint();
        if (privacyEyeIcon != null) privacyEyeIcon.repaint();
    }

    public boolean isMaximized() {
        return isMaximized;
    }
}
