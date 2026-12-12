package com.fatura.ui.components;

import javax.swing.*;
import java.awt.*;

/**
 * Scrollable JPanel that strictly constrains its width to the parent JViewport,
 * preventing unwanted horizontal scrollbars on responsive layouts.
 */
public class ViewportWidthPanel extends JPanel implements Scrollable {
    public ViewportWidthPanel() {
        setOpaque(false);
    }

    public ViewportWidthPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 64;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
