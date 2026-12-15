package com.fatura.ui.dialog;

import com.fatura.storage.AppConfig;
import com.fatura.storage.VaultCrypto;
import com.fatura.ui.Theme;
import com.fatura.ui.components.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;

/**
 * macOS Frosted Glass PIN Lock Screen overlaid on JLayeredPane.DRAG_LAYER
 * hiding sensitive financial records until the salted SHA-256 PIN matches.
 */
public class PinLockOverlay extends JPanel {
    private final AppConfig config;
    private final Runnable onUnlocked;
    private final JPasswordField txtPin;
    private final JLabel lblError;

    public PinLockOverlay(AppConfig config, Runnable onUnlocked) {
        this.config = config;
        this.onUnlocked = onUnlocked;

        setOpaque(false);
        setLayout(new GridBagLayout());

        // Block mouse clicks underneath
        addMouseListener(new MouseAdapter() {});

        GlassCard card = new GlassCard(28);
        card.setCornerRadius(18);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 130));
        card.setPreferredSize(new Dimension(360, 290));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        Image iconImg = AppIconFactory.createAppIcon(48);
        JComponent logo = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                g.drawImage(iconImg, 0, 0, 48, 48, null);
            }
        };
        logo.setPreferredSize(new Dimension(48, 48));
        logo.setMaximumSize(new Dimension(48, 48));
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel title = new JLabel("Monetra Kilitli");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel sub = new JLabel("Devam etmek için 4–6 haneli PIN kodunuzu girin");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_SECONDARY);
        sub.setAlignmentX(Component.CENTER_ALIGNMENT);

        txtPin = new JPasswordField();
        txtPin.setHorizontalAlignment(SwingConstants.CENTER);
        txtPin.setMaximumSize(new Dimension(210, 40));
        txtPin.setPreferredSize(new Dimension(210, 40));
        txtPin.setBackground(Theme.INPUT_BG);
        txtPin.setForeground(Theme.TEXT_PRIMARY);
        txtPin.setCaretColor(Theme.PRIMARY_BLUE);
        txtPin.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 18));
        txtPin.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.INPUT_BORDER, 1),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)
        ));
        txtPin.setAlignmentX(Component.CENTER_ALIGNMENT);
        txtPin.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) attemptUnlock();
            }
        });

        lblError = new JLabel(" ");
        lblError.setFont(Theme.FONT_SMALL_BOLD);
        lblError.setForeground(Theme.ACCENT_DANGER);
        lblError.setAlignmentX(Component.CENTER_ALIGNMENT);

        ModernButton btnUnlock = new ModernButton("Kilidi Aç", ModernButton.Style.PRIMARY, VectorIcon.Type.CHECK);
        btnUnlock.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnUnlock.addActionListener(e -> attemptUnlock());

        card.add(logo);
        card.add(Box.createVerticalStrut(12));
        card.add(title);
        card.add(Box.createVerticalStrut(4));
        card.add(sub);
        card.add(Box.createVerticalStrut(16));
        card.add(txtPin);
        card.add(Box.createVerticalStrut(6));
        card.add(lblError);
        card.add(Box.createVerticalStrut(8));
        card.add(btnUnlock);

        add(card);
    }

    private void attemptUnlock() {
        String candidate = new String(txtPin.getPassword());
        if (config.verifyPin(candidate)) {
            VaultCrypto.unlockSession(candidate, config.getPinSalt());
            Container parent = getParent();
            if (parent != null) {
                parent.remove(this);
                parent.repaint();
            }
            if (onUnlocked != null) onUnlocked.run();
        } else {
            lblError.setText("Hatalı PIN kodu, tekrar deneyin.");
            txtPin.setText("");
            txtPin.requestFocusInWindow();
        }
    }

    public void focusPinInput() {
        SwingUtilities.invokeLater(txtPin::requestFocusInWindow);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);
        g2.setColor(new Color(8, 13, 24, 244));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }
}
