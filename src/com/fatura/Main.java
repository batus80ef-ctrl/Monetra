package com.fatura;

import com.fatura.ui.MainFrame;
import com.fatura.ui.Theme;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        // High DPI and text anti-aliasing configurations
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        System.setProperty("sun.java2d.uiScale.enabled", "true");

        // Apply dark fintech theme defaults
        Theme.applyGlobalTheme();

        // Launch application on Event Dispatch Thread
        SwingUtilities.invokeLater(() -> {
            try {
                MainFrame frame = new MainFrame();
                frame.setVisible(true);
            } catch (Exception e) {
                e.printStackTrace();
                com.fatura.ui.dialog.ModernMessageDialog.show(
                        null,
                        "Başlatma Hatası",
                        "Uygulama başlatılırken bir hata oluştu:\n" + e.getMessage(),
                        com.fatura.ui.dialog.ModernMessageDialog.Type.ERROR
                );
            }
        });
    }
}
