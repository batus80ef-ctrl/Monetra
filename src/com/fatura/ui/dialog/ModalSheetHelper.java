package com.fatura.ui.dialog;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

public final class ModalSheetHelper {
    private ModalSheetHelper() {}

    public static void installEscapeClose(JDialog dialog, Runnable onCancel) {
        JRootPane root = dialog.getRootPane();
        InputMap im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = root.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "modalEscapeClose");
        am.put("modalEscapeClose", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (onCancel != null) {
                    onCancel.run();
                } else {
                    dialog.dispose();
                }
            }
        });
    }

    public static void showDimmed(Window owner, JDialog dialog) {
        DimmingGlassPane glass = resolveDimmingGlassPane(owner != null ? owner : dialog.getOwner());
        if (glass != null) {
            glass.acquire();
        }
        try {
            dialog.setVisible(true);
        } finally {
            if (glass != null) {
                glass.release();
            }
        }
    }

    private static DimmingGlassPane resolveDimmingGlassPane(Window owner) {
        if (owner instanceof JFrame) {
            Component gp = ((JFrame) owner).getGlassPane();
            if (gp instanceof DimmingGlassPane) {
                return (DimmingGlassPane) gp;
            }
        }
        for (Frame f : Frame.getFrames()) {
            if (f.isVisible() && f instanceof JFrame) {
                Component gp = ((JFrame) f).getGlassPane();
                if (gp instanceof DimmingGlassPane) {
                    return (DimmingGlassPane) gp;
                }
            }
        }
        return null;
    }
}
