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
    public static final String VIEW_AUTOMATION = "AUTOMATION";

    private final Consumer<String> onNavigate;
    private Runnable onOpenSettings;
    private String activeView = VIEW_DASHBOARD;
    private final List<NavButton> navButtons = new ArrayList<>();

    public SidebarPanel(Consumer<String> onNavigate) {
        this.onNavigate = onNavigate;
        setPreferredSize(new Dimension(260, 0));
        setMinimumSize(new Dimension(240, 0));
        setOpaque(true);
        setBackground(Theme.SIDEBAR_BG);
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.SIDEBAR_BORDER));
        setLayout(new BorderLayout());

        initUI();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);
        int w = getWidth();
        int h = getHeight();
        boolean light = Theme.isLightMode();

        Color topC = light ? new Color(0xFF, 0xFF, 0xFF) : new Color(0x0B, 0x11, 0x22);
        Color botC = light ? new Color(0xF1, 0xF5, 0xF9) : new Color(0x07, 0x0B, 0x15);
        g2.setPaint(new GradientPaint(0, 0, topC, 0, h, botC));
        g2.fillRect(0, 0, w, h);

        // Subtle atmospheric radial glow behind Monetra brand logo
        Color glowC = light ? new Color(37, 99, 235, 18) : new Color(56, 189, 248, 22);
        g2.setPaint(new RadialGradientPaint(w * 0.35f, 52f, Math.max(80f, w * 0.85f),
                new float[]{0f, 1f}, new Color[]{glowC, VisualKit.withAlpha(glowC, 0)}));
        g2.fillRect(0, 0, w, 160);

        g2.dispose();
    }

    public void setOnOpenSettings(Runnable onOpenSettings) {
        this.onOpenSettings = onOpenSettings;
    }

    private void initUI() {
        // TOP: Branding & Logo
        JPanel brandPanel = new JPanel();
        brandPanel.setOpaque(false);
        brandPanel.setLayout(new BorderLayout());
        brandPanel.setBorder(BorderFactory.createEmptyBorder(22, 18, 22, 14));

        JPanel logoRow = new JPanel(new BorderLayout(10, 0));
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
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrap.setOpaque(false);
        badgeWrap.add(logoBadge);
        logoRow.add(badgeWrap, BorderLayout.WEST);

        JPanel titleBlock = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBlock.setOpaque(false);

        JLabel lblBrand = new JLabel("Monetra");
        lblBrand.setFont(Theme.FONT_SUBTITLE);
        lblBrand.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblTag = new JLabel("v4.0 Ultra • Komuta Merkezi");
        lblTag.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 11));
        lblTag.setForeground(Theme.PRIMARY_BLUE);

        titleBlock.add(lblBrand);
        titleBlock.add(lblTag);
        logoRow.add(titleBlock, BorderLayout.CENTER);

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
        addNavButton(menuPanel, "Otomasyon Kuralları", VectorIcon.Type.COPY, VIEW_AUTOMATION);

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
                    // Soft ambient shadow under active frosted blue pill
                    g2.setColor(new Color(37, 99, 235, 22));
                    g2.fillRoundRect(2, 3, w - 3, h - 1, 13, 13);

                    g2.setPaint(new GradientPaint(0, 0, new Color(0xDB, 0xEA, 0xFE), w, h, new Color(0xEF, 0xF6, 0xFF)));
                    g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);

                    g2.setPaint(new GradientPaint(0, 0, new Color(0x93, 0xC5, 0xFD), w, h, new Color(0xBF, 0xDB, 0xFE)));
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);

                    // Glowing Royal Blue left accent bar
                    g2.setColor(new Color(37, 99, 235, 58));
                    g2.fillRoundRect(1, 7, 7, h - 14, 5, 5);
                    g2.setColor(Theme.PRIMARY_BLUE);
                    g2.fillRoundRect(3, 9, 4, h - 18, 4, 4);
                } else {
                    // Luminous cyan-royal glass gradient pill (#1D4ED8 -> #0284C7 tint)
                    g2.setColor(new Color(2, 132, 199, 32));
                    g2.fillRoundRect(1, 2, w - 2, h - 1, 13, 13);

                    g2.setPaint(new GradientPaint(
                            0, 0, new Color(0x1D, 0x4E, 0xD8, 135),
                            w, h, new Color(0x02, 0x84, 0xC7, 68)
                    ));
                    g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);

                    // Specular upper glass edge
                    g2.setColor(new Color(255, 255, 255, 48));
                    g2.drawLine(10, 1, w - 10, 1);

                    // Gradient border
                    g2.setPaint(new GradientPaint(0, 0, new Color(56, 189, 248, 155), w, h, new Color(59, 130, 246, 55)));
                    g2.setStroke(new BasicStroke(1.1f));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);

                    // Glowing electric cyan left accent bar
                    g2.setColor(new Color(0, 242, 254, 75));
                    g2.fillRoundRect(1, 7, 7, h - 14, 6, 6);
                    g2.setPaint(new GradientPaint(0, 9, new Color(0x00, 0xF2, 0xFE), 0, h - 9, Theme.PRIMARY_BLUE));
                    g2.fillRoundRect(2, 9, 4, h - 18, 4, 4);
                }
            } else if (isHovered) {
                g2.setColor(Theme.SIDEBAR_HOVER);
                g2.fillRoundRect(0, 0, w - 1, h - 1, 12, 12);
            }

            // Crisp 1.8px Vector Icon
            Color iconColor = isActive ? (light ? Theme.PRIMARY_BLUE : new Color(0x7D, 0xD3, 0xFC))
                    : (isHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
            Graphics2D gIcon = (Graphics2D) g2.create(16, (h - 18) / 2, 18, 18);
            VectorIcons.paintIcon(gIcon, iconType, 18, 18, iconColor);
            gIcon.dispose();

            // Draw Text
            g2.setFont(isActive ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);
            Color activeTxt = light ? new Color(0x1E, 0x3A, 0x8A) : Color.WHITE;
            g2.setColor(isActive ? activeTxt : (isHovered ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY));
            FontMetrics fmText = g2.getFontMetrics();
            int textY = (h - fmText.getHeight()) / 2 + fmText.getAscent();
            g2.drawString(text, 48, textY);
            g2.dispose();
        }
    }
}
