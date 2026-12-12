package com.fatura.ui.dialog;

import com.fatura.ui.Theme;
import com.fatura.ui.components.ModernButton;
import com.fatura.ui.components.ModernCard;
import com.fatura.ui.components.VectorIcon;

import javax.swing.*;
import java.awt.*;

public class ModernMessageDialog extends JDialog {
    public enum Type {
        INFO(VectorIcon.Type.CHECK, Theme.PRIMARY_BLUE),
        SUCCESS(VectorIcon.Type.CHECK, Theme.ACCENT_GREEN),
        WARNING(VectorIcon.Type.WARNING, Theme.ACCENT_WARNING),
        ERROR(VectorIcon.Type.DANGER, Theme.ACCENT_DANGER);

        final VectorIcon.Type iconType;
        final Color color;

        Type(VectorIcon.Type iconType, Color color) {
            this.iconType = iconType;
            this.color = color;
        }
    }

    public ModernMessageDialog(Frame owner, String title, String message, Type type) {
        super(owner, title, true);

        setUndecorated(true);
        setBackground(new Color(0, 0, 0, 0));
        setLayout(new BorderLayout());

        ModernCard card = new ModernCard(22);
        card.setCornerRadius(16);
        card.setCardBackground(Theme.MODAL_BG);
        card.setCardBorderColor(Theme.GLASS_BORDER);
        card.setBorderWidth(1);
        card.setLayout(new BorderLayout(0, 14));

        // Top Row
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        topRow.setOpaque(false);
        topRow.add(new VectorIcon(type.iconType, 22, type.color));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_SUBTITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        topRow.add(lblTitle);
        card.add(topRow, BorderLayout.NORTH);

        // Center Message
        JTextArea txtMsg = new JTextArea(message);
        txtMsg.setFont(Theme.FONT_BODY);
        txtMsg.setForeground(Theme.TEXT_SECONDARY);
        txtMsg.setOpaque(false);
        txtMsg.setEditable(false);
        txtMsg.setFocusable(false);
        txtMsg.setLineWrap(true);
        txtMsg.setWrapStyleWord(true);
        txtMsg.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        card.add(txtMsg, BorderLayout.CENTER);

        // Bottom Button
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnRow.setOpaque(false);

        ModernButton btnOk = new ModernButton("Tamam", ModernButton.Style.PRIMARY);
        btnOk.addActionListener(e -> dispose());
        btnRow.add(btnOk);
        card.add(btnRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(Math.max(getWidth(), 420), 190);
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, this::dispose);
    }

    public static void show(Frame owner, String title, String message, Type type) {
        ModernMessageDialog dlg = new ModernMessageDialog(owner, title, message, type);
        ModalSheetHelper.showDimmed(owner, dlg);
    }
}
