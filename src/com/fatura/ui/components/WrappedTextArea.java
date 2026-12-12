package com.fatura.ui.components;

import javax.swing.*;
import javax.swing.text.View;
import java.awt.*;

/**
 * Multi-line read-only JTextArea that dynamically measures its wrapped preferred
 * height from its allocated container width so wrapped text never clips vertically.
 */
public class WrappedTextArea extends JTextArea {

    private int defaultWrapWidth = 520;
    private int lastMeasuredWidth = -1;

    public WrappedTextArea(String text) {
        this(text, 520);
    }

    public WrappedTextArea(String text, int defaultWrapWidth) {
        super(text != null ? text : "");
        this.defaultWrapWidth = Math.max(120, defaultWrapWidth);
        setLineWrap(true);
        setWrapStyleWord(true);
        setEditable(false);
        setOpaque(false);
        setFocusable(false);
        setBorder(BorderFactory.createEmptyBorder());
        if (getCaret() instanceof javax.swing.text.DefaultCaret) {
            ((javax.swing.text.DefaultCaret) getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        }
    }

    public void setDefaultWrapWidth(int defaultWrapWidth) {
        this.defaultWrapWidth = Math.max(120, defaultWrapWidth);
    }

    private int resolveAvailableWidth() {
        int w = getWidth();
        if (w > 20) {
            return w;
        }
        Container parent = getParent();
        if (parent != null && parent.getWidth() > 20) {
            Insets pIns = parent.getInsets();
            int pw = parent.getWidth() - pIns.left - pIns.right;
            if (pw > 20) {
                return pw;
            }
        }
        return defaultWrapWidth;
    }

    @Override
    public Dimension getPreferredSize() {
        int availW = resolveAvailableWidth();
        Insets ins = getInsets();
        int textW = Math.max(80, availW - ins.left - ins.right);

        View root = getUI().getRootView(this);
        root.setSize(textW, Float.MAX_VALUE);
        float spanY = root.getPreferredSpan(View.Y_AXIS);
        int prefH = (int) Math.ceil(spanY) + ins.top + ins.bottom + 2;

        return new Dimension(availW, Math.max(prefH, getFontMetrics(getFont()).getHeight()));
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension pref = getPreferredSize();
        return new Dimension(60, pref.height);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        if (width > 20 && width != lastMeasuredWidth) {
            lastMeasuredWidth = width;
            SwingUtilities.invokeLater(() -> {
                revalidate();
                Container p = getParent();
                if (p != null) {
                    p.revalidate();
                }
            });
        }
    }
}
