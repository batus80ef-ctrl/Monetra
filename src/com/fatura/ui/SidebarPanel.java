package com.fatura.ui;

import com.fatura.ui.components.AppIconFactory;
import com.fatura.ui.components.VectorIcon;
import com.fatura.ui.components.VectorIcons;
import com.fatura.ui.components.VisualKit;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class SidebarPanel extends JPanel {
    public static final String VIEW_DASHBOARD = "DASHBOARD";
    public static final String VIEW_TABLE = "TABLE";
    public static final String VIEW_INSIGHTS = "INSIGHTS";
    public static final String VIEW_BUDGET = "BUDGET";

    private final Consumer<String> onNavigate;
    private Runnable onOpenSettings;
    private String activeView = VIEW_DASHBOARD;
    private final List<NavButton> navButtons = new ArrayList<>();

    public SidebarPanel(Consumer<String> onNavigate) {
        this.onNavigate = onNavigate;
        setPreferredSize(new Dimension(260, 0));
        setMinimumSize(new Dimension(240, 0));
        setBackground(Theme.SIDEBAR_BG);
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.SIDEBAR_BORDER));
        setLayout(new BorderLayout());

        initUI();
    }

    public void setOnOpenSettings(Runnable onOpenSettings) {
        this.onOpenSettings = onOpenSettings;
    }

    private void initUI() {
        // TOP: Branding & Logo
        JPanel brandPanel = new JPanel();
        brandPanel.setOpaque(false);
        brandPanel.setLayout(new BorderLayout());
        brandPanel.setBorder(BorderFactory.createEmptyBorder(28, 22, 28, 22));

        JPanel logoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        logoRow.setOpaque(false);

        // Custom macOS squircle Monetra badge
        final Image badgeImg = AppIconFactory.createAppIcon(38);
        JPanel logoBadge = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                g.drawImage(badgeImg, 0, 0, getWidth(), getHeight(), null);
            }
        };
        logoBadge.setOpaque(false);
        logoBadge.setPreferredSize(new Dimension(38, 38));
        logoRow.add(logoBadge);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);

        JLabel lblBrand = new JLabel("Monetra");
        lblBrand.setFont(Theme.FONT_SUBTITLE);
        lblBrand.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblTag = new JLabel("v2.2 • Yerel Finans Motoru");
        lblTag.setFont(Theme.FONT_SMALL_BOLD);
        lblTag.setForeground(Theme.PRIMARY_BLUE);

        titleBlock.add(lblBrand);
        titleBlock.add(lblTag);
        logoRow.add(titleBlock);

        brandPanel.add(logoRow, BorderLayout.CENTER);
        add(brandPanel, BorderLayout.NORTH);

        // CENTER: Navigation Items List with Vector Icons
        JPanel menuPanel = new JPanel();
        menuPanel.setOpaque(false);
        menuPanel.setLayout(new BoxLayout(menuPanel, BoxLayout.Y_AXIS));
        menuPanel.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));

        addNavButton(menuPanel, "Genel Bakış", VectorIcon.Type.DASHBOARD, VIEW_DASHBOARD);
        addNavButton(menuPanel, "Fatura Yönetimi", VectorIcon.Type.BILLS, VIEW_TABLE);
        addNavButton(menuPanel, "Akıllı Analiz & Tasarruf", VectorIcon.Type.ANALYTICS, VIEW_INSIGHTS);
        addNavButton(menuPanel, "Bütçe Limitleri & Uyarılar", VectorIcon.Type.BUDGET, VIEW_BUDGET);

        add(menuPanel, BorderLayout.CENTER);

        // BOTTOM: Ayarlar & Veri Merkezi + System Status
        JPanel bottomWrapper = new JPanel(new BorderLayout(0, 10));
        bottomWrapper.setOpaque(false);

        JPanel settingsBox = new JPanel(new BorderLayout());
        settingsBox.setOpaque(false);
        settingsBox.setBorder(BorderFactory.createEmptyBorder(0, 16, 4, 16));
        com.fatura.ui.components.ModernButton btnSettings = new com.fatura.ui.components.ModernButton(
                "Ayarlar & Veri Merkezi",
                com.fatura.ui.components.ModernButton.Style.GHOST,
                VectorIcon.Type.WALLET
        );
        btnSettings.setHorizontalAlignment(SwingConstants.LEFT);
        btnSettings.addActionListener(e -> {
            if (onOpenSettings != null) onOpenSettings.run();
        });
        settingsBox.add(btnSettings, BorderLayout.CENTER);
        bottomWrapper.add(settingsBox, BorderLayout.NORTH);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setOpaque(false);
        bottomPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.CARD_BORDER),
                BorderFactory.createEmptyBorder(14, 20, 18, 20)
        ));

        JPanel statusRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        statusRow.setOpaque(false);

        JPanel statusDot = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Theme.setupAntiAliasing(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setColor(Theme.ACCENT_GREEN);
                g2.fillOval(0, 5, 8, 8);
            }
        };
        statusDot.setOpaque(false);
        statusDot.setPreferredSize(new Dimension(8, 18));
        statusRow.add(statusDot);

        JPanel statusText = new JPanel(new GridLayout(2, 1, 0, 1));
        statusText.setOpaque(false);

        JLabel lblStore = new JLabel("CSV Depolama Aktif");
        lblStore.setFont(Theme.FONT_SMALL_BOLD);
        lblStore.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblEnc = new JLabel("UTF-8 BOM (Excel Uyumlu)");
        lblEnc.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 10));
        lblEnc.setForeground(Theme.TEXT_MUTED);

        statusText.add(lblStore);
        statusText.add(lblEnc);
        statusRow.add(statusText);

        bottomPanel.add(statusRow, BorderLayout.CENTER);
        bottomWrapper.add(bottomPanel, BorderLayout.CENTER);
        add(bottomWrapper, BorderLayout.SOUTH);
    }

    private void addNavButton(JPanel container, String text, VectorIcon.Type iconType, String viewKey) {
        NavButton btn = new NavButton(text, iconType, viewKey);
        navButtons.add(btn);
        container.add(btn);
        container.add(Box.createVerticalStrut(8));
    }

    public String getActiveView() {
        return activeView;
    }

    public void setActiveView(String viewKey) {
        this.activeView = viewKey;
        for (NavButton btn : navButtons) {
            btn.setActive(btn.viewKey.equals(viewKey));
        }
        repaint();
    }

    private class NavButton extends JPanel {
        private final String text;
        private final VectorIcon.Type iconType;
        private final String viewKey;
        private boolean isActive = false;
        private boolean isHovered = false;

        public NavButton(String text, VectorIcon.Type iconType, String viewKey) {
            this.text = text;
            this.iconType = iconType;
            this.viewKey = viewKey;

            setOpaque(false);
            setLayout(new BorderLayout(14, 0));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
            setPreferredSize(new Dimension(220, 48));
            setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            this.isActive = viewKey.equals(activeView);

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    isHovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    isHovered = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    setActiveView(viewKey);
                    if (onNavigate != null) {
                        onNavigate.accept(viewKey);
                    }
                }
            });
        }

        public void setActive(boolean active) {
            this.isActive = active;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();

            boolean light = Theme.isLightMode();
            if (isActive) {
                if (light) {
                    g2.setColor(new Color(37, 99, 235, 16));
                    g2.fillRoundRect(1, 2, w - 2, h - 1, 12, 12);
                    g2.setPaint(new GradientPaint(0, 0, new Color(0xEF, 0xF6, 0xFF), w, h, new Color(0xDB, 0xEA, 0xFE)));
                    g2.fillRoundRect(0, 0, w, h, 12, 12);
                    g2.setColor(new Color(0xBF, 0xDB, 0xFE));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
                    g2.setColor(Theme.PRIMARY_BLUE);
                    g2.fillRoundRect(2, 10, 3, h - 20, 3, 3);
                } else {
                    g2.setPaint(new GradientPaint(0, 0, new Color(0x1D, 0x2A, 0x42), 0, h, new Color(0x14, 0x1D, 0x31)));
                    g2.fillRoundRect(0, 0, w, h, 12, 12);

                    g2.setColor(new Color(255, 255, 255, 28));
                    g2.drawLine(8, 1, w - 9, 1);

                    g2.setColor(new Color(56, 189, 248, 85));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);

                    g2.setColor(new Color(56, 189, 248, 70));
                    g2.fillRoundRect(1, 8, 5, h - 16, 4, 4);
                    g2.setColor(Theme.PRIMARY_BLUE);
                    g2.fillRoundRect(2, 10, 3, h - 20, 3, 3);
                }
            } else if (isHovered) {
                g2.setColor(Theme.SIDEBAR_HOVER);
                g2.fillRoundRect(0, 0, w, h, 12, 12);
            }

            // Draw crisp 1.8px Vector Icon
            Color iconColor = isActive ? Theme.PRIMARY_BLUE : (isHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
            Graphics2D gIcon = (Graphics2D) g2.create(16, (h - 18) / 2, 18, 18);
            VectorIcons.paintIcon(gIcon, iconType, 18, 18, iconColor);
            gIcon.dispose();

            // Draw Text
            g2.setFont(isActive ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);
            Color activeTxt = light ? new Color(0x1E, 0x3A, 0x8A) : Theme.TEXT_PRIMARY;
            g2.setColor(isActive ? activeTxt : (isHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY));
            FontMetrics fmText = g2.getFontMetrics();
            int textY = (h - fmText.getHeight()) / 2 + fmText.getAscent();
            g2.drawString(text, 48, textY);
            g2.dispose();
        }
    }
}
