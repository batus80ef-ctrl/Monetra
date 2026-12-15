package com.fatura.ui.components;

import com.fatura.analytics.TelemetryRegistry;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/**
 * Collapsible Frosted Glass Live Algorithm Telemetry Drawer (F11 / Motor Telemetrisi):
 * Displays real-time execution latency (ms), input size (N), detail specs, and
 * Big-O asymptotic complexity badges for all active Monetra v5.0 Apex engines.
 */
public class AlgorithmTelemetryDrawer extends GlassCard {
    private final JPanel gridHost;
    private final Runnable onClose;

    public AlgorithmTelemetryDrawer(Runnable onClose) {
        super(12);
        this.onClose = onClose;
        setCornerRadius(14);
        setCardBackground(VisualKit.withAlpha(Theme.MODAL_BG, Theme.isLightMode() ? 240 : 235));
        setCardBorderColor(Theme.ACCENT_PURPLE);
        setBottomGlowColor(Theme.ACCENT_PURPLE);
        setLayout(new BorderLayout(0, 8));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(VectorIcons.createAccentBadge(VectorIcon.Type.ANALYTICS, Theme.ACCENT_PURPLE, 22));
        JLabel lTitle = new JLabel("Canlı Algoritma Telemetri Çekmecesi (F11)");
        lTitle.setFont(Theme.FONT_BODY_BOLD);
        lTitle.setForeground(Theme.TEXT_PRIMARY);
        JLabel lSub = new JLabel("•  Tüm aktif finansal ve kriptografik motorların anlık karmaşıklık ve yürütme süresi");
        lSub.setFont(Theme.FONT_SMALL);
        lSub.setForeground(Theme.TEXT_MUTED);
        left.add(lTitle);
        left.add(lSub);
        top.add(left, BorderLayout.WEST);

        ModernButton btnClose = new ModernButton("Gizle", ModernButton.Style.GHOST);
        btnClose.setFont(Theme.FONT_SMALL_BOLD);
        btnClose.addActionListener(e -> {
            setVisible(false);
            if (this.onClose != null) this.onClose.run();
        });
        top.add(btnClose, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        gridHost = new JPanel(new GridLayout(2, 3, 10, 8));
        gridHost.setOpaque(false);
        add(gridHost, BorderLayout.CENTER);

        refresh();
    }

    public void refresh() {
        gridHost.removeAll();
        List<TelemetryRegistry.EngineMetric> list = TelemetryRegistry.getAllMetrics();
        for (TelemetryRegistry.EngineMetric m : list) {
            GlassCard cell = new GlassCard(10);
            cell.setCornerRadius(11);
            cell.setCardBackground(Theme.SURFACE_SUB);
            cell.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 95));
            cell.setLayout(new BorderLayout(6, 4));

            JPanel cTop = new JPanel(new BorderLayout(6, 0));
            cTop.setOpaque(false);
            JLabel lName = new JLabel(m.name);
            lName.setFont(Theme.FONT_SMALL_BOLD);
            lName.setForeground(Theme.TEXT_PRIMARY);

            JLabel lBigO = new JLabel(m.bigO) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(VisualKit.withAlpha(Theme.ACCENT_PURPLE, Theme.isLightMode() ? 24 : 38));
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    g2.setColor(VisualKit.withAlpha(Theme.ACCENT_PURPLE, 120));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            lBigO.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
            lBigO.setForeground(Theme.ACCENT_PURPLE);
            lBigO.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

            cTop.add(lName, BorderLayout.CENTER);
            cTop.add(lBigO, BorderLayout.EAST);

            JPanel cBot = new JPanel(new BorderLayout(6, 0));
            cBot.setOpaque(false);
            JLabel lMs = new JLabel(String.format(Theme.TR_LOCALE, "%.2f ms", m.latencyMs));
            lMs.setFont(Theme.FONT_BODY_BOLD);
            lMs.setForeground(Theme.ACCENT_GREEN);
            JLabel lMeta = new JLabel("N=" + m.inputSizeN + " • " + m.detailSpec);
            lMeta.setFont(new Font(Theme.FONT_FAMILY, Font.PLAIN, 10));
            lMeta.setForeground(Theme.TEXT_MUTED);
            cBot.add(lMs, BorderLayout.WEST);
            cBot.add(lMeta, BorderLayout.EAST);

            cell.add(cTop, BorderLayout.NORTH);
            cell.add(cBot, BorderLayout.SOUTH);
            gridHost.add(cell);
        }
        gridHost.revalidate();
        gridHost.repaint();
    }
}
