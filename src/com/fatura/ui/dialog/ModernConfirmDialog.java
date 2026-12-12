package com.fatura.ui.dialog;

import com.fatura.ui.Theme;
import com.fatura.ui.components.ModernButton;
import com.fatura.ui.components.ModernCard;
import com.fatura.ui.components.VectorIcon;

import javax.swing.*;
import java.awt.*;

public class ModernConfirmDialog extends JDialog {
    private boolean confirmed = false;

    public ModernConfirmDialog(Frame owner, String title, String message, String confirmButtonText, ModernButton.Style confirmStyle) {
        super(owner, title, true);
        init(title, message, confirmButtonText, confirmStyle);
    }

    private void init(String title, String message, String confirmButtonText, ModernButton.Style confirmStyle) {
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
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        topRow.setOpaque(false);

        VectorIcon.Type iconType = (confirmStyle == ModernButton.Style.DANGER) ? VectorIcon.Type.TRASH : VectorIcon.Type.WARNING;
        Color iconColor = (confirmStyle == ModernButton.Style.DANGER) ? Theme.ACCENT_DANGER : Theme.ACCENT_WARNING;
        topRow.add(new VectorIcon(iconType, 22, iconColor));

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

        // Bottom Buttons Row
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnRow.setOpaque(false);

        ModernButton btnCancel = new ModernButton("Vazgeç", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        ModernButton btnConfirm = new ModernButton(confirmButtonText, confirmStyle);
        btnConfirm.addActionListener(e -> {
            confirmed = true;
            dispose();
        });

        btnRow.add(btnCancel);
        btnRow.add(btnConfirm);
        card.add(btnRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(Math.max(getWidth(), 430), 195);
        setLocationRelativeTo(getOwner());

        ModalSheetHelper.installEscapeClose(this, () -> {
            confirmed = false;
            dispose();
        });
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public static boolean show(Frame owner, String title, String message, String confirmBtnText, ModernButton.Style style) {
        ModernConfirmDialog dlg = new ModernConfirmDialog(owner, title, message, confirmBtnText, style);
        ModalSheetHelper.showDimmed(owner, dlg);
        return dlg.isConfirmed();
    }
}
