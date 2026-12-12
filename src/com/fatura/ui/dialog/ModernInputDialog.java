package com.fatura.ui.dialog;

import com.fatura.ui.Theme;
import com.fatura.ui.components.ModernButton;
import com.fatura.ui.components.ModernCard;
import com.fatura.ui.components.ModernTextField;
import com.fatura.ui.components.VectorIcon;

import javax.swing.*;
import java.awt.*;

public class ModernInputDialog extends JDialog {
    private boolean confirmed = false;
    private final ModernTextField txtInput;
    private String resultValue = null;

    public ModernInputDialog(Frame owner, String title, String prompt, String initialValue) {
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
        topRow.add(new VectorIcon(VectorIcon.Type.BUDGET, 22, Theme.PRIMARY_BLUE));

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_SUBTITLE);
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        topRow.add(lblTitle);
        card.add(topRow, BorderLayout.NORTH);

        // Center: Prompt + Input
        JPanel centerPanel = new JPanel(new BorderLayout(0, 8));
        centerPanel.setOpaque(false);

        JTextArea lblPrompt = new JTextArea(prompt);
        lblPrompt.setFont(Theme.FONT_BODY);
        lblPrompt.setForeground(Theme.TEXT_SECONDARY);
        lblPrompt.setOpaque(false);
        lblPrompt.setEditable(false);
        lblPrompt.setFocusable(false);
        lblPrompt.setLineWrap(true);
        lblPrompt.setWrapStyleWord(true);
        centerPanel.add(lblPrompt, BorderLayout.NORTH);

        txtInput = new ModernTextField("Değer giriniz...");
        txtInput.setText(initialValue != null ? initialValue : "");
        txtInput.addActionListener(e -> onConfirm());
        centerPanel.add(txtInput, BorderLayout.CENTER);
        card.add(centerPanel, BorderLayout.CENTER);

        // Bottom Buttons
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnRow.setOpaque(false);

        ModernButton btnCancel = new ModernButton("İptal", ModernButton.Style.GHOST);
        btnCancel.addActionListener(e -> {
            confirmed = false;
            dispose();
        });

        ModernButton btnSave = new ModernButton("Kaydet", ModernButton.Style.PRIMARY);
        btnSave.addActionListener(e -> onConfirm());

        btnRow.add(btnCancel);
        btnRow.add(btnSave);
        card.add(btnRow, BorderLayout.SOUTH);

        add(card);
        pack();
        setSize(440, 210);
        setLocationRelativeTo(owner);

        ModalSheetHelper.installEscapeClose(this, () -> {
            confirmed = false;
            dispose();
        });
    }

    private void onConfirm() {
        resultValue = txtInput.getText().trim();
        confirmed = true;
        dispose();
    }

    public boolean isConfirmed() {
        return confirmed;
    }

    public String getResultValue() {
        return resultValue;
    }

    public static String show(Frame owner, String title, String prompt, String initialValue) {
        ModernInputDialog dlg = new ModernInputDialog(owner, title, prompt, initialValue);
        ModalSheetHelper.showDimmed(owner, dlg);
        return dlg.isConfirmed() ? dlg.getResultValue() : null;
    }
}
