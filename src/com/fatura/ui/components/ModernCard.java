package com.fatura.ui.components;

import java.awt.*;

/**
 * Legacy compatibility card delegating to macOS GlassCard.
 */
public class ModernCard extends GlassCard {
    public ModernCard() {
        super();
    }

    public ModernCard(LayoutManager layout) {
        super(layout);
    }

    public ModernCard(int padding) {
        super(padding);
    }
}
