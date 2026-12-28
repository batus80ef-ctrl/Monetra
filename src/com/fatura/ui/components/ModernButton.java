package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * macOS Sonoma / Sequoia button with specular top highlight and optional 1.8px VectorIcon.
 */
public class ModernButton extends JButton {
    public enum Style {
        PRIMARY,
        SUCCESS,
        DANGER,
        SECONDARY,
        GHOST
    }

    private final Style style;
    private boolean isHovered = false;
    private boolean isPressed = false;
    private final int cornerRadius = 10;

    public ModernButton(String text, Style style) {
        super(text);
        this.style = style;
        init();
    }

    public ModernButton(String text) {
        this(text, Style.PRIMARY);
    }

    public ModernButton(String text, Style style, VectorIcon.Type iconType) {
        this(text, style);
        setLeadingIcon(iconType);
    }

    public void setLeadingIcon(VectorIcon.Type iconType) {
        if (iconType == null) {
            setIcon(null);
            return;
        }
        setIconTextGap(7);
        setIcon(new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(x, y);
                VectorIcons.paintIcon(g2, iconType, 14, 14, c.getForeground());
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 14;
            }

            @Override
            public int getIconHeight() {
                return 14;
            }
        });
    }

    private void init() {
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setFont(Theme.FONT_BODY_BOLD);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));

        updateColors();

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (isEnabled()) {
                    isHovered = true;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                isHovered = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (isEnabled()) {
                    isPressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                isPressed = false;
                repaint();
            }
        });
    }

    @Override
    public void setEnabled(boolean b) {
        super.setEnabled(b);
        setCursor(b ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
        if (!b) {
            isHovered = false;
            isPressed = false;
        }
        updateColors();
        repaint();
    }

    private void updateColors() {
        if (!isEnabled()) {
            setForeground(Theme.TEXT_MUTED);
            return;
        }
        switch (style) {
            case PRIMARY:
                setForeground(Theme.isLightMode() ? Color.WHITE : new Color(0x09, 0x11, 0x20));
                break;
            case SUCCESS:
            case DANGER:
                setForeground(Color.WHITE);
                break;
            case SECONDARY:
            case GHOST:
            default:
                setForeground(Theme.TEXT_PRIMARY);
                break;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        boolean light = Theme.isLightMode();
        Color topColor;
        Color botColor;
        Color border = null;

        if (!isEnabled()) {
            topColor = light ? new Color(0xF1, 0xF5, 0xF9) : new Color(0x1E, 0x29, 0x3B, 140);
            botColor = light ? new Color(0xE2, 0xE8, 0xF0) : new Color(0x16, 0x20, 0x32, 140);
            border = light ? Theme.CARD_BORDER : new Color(0x33, 0x41, 0x55, 110);
        } else {
            switch (style) {
                case PRIMARY:
                    if (light) {
                        if (isPressed) {
                            topColor = new Color(0x1D, 0x4E, 0xD8);
                            botColor = new Color(0x0E, 0x74, 0x90);
                        } else if (isHovered) {
                            topColor = new Color(0x3B, 0x82, 0xF6);
                            botColor = new Color(0x06, 0xB6, 0xD4);
                        } else {
                            topColor = new Color(0x25, 0x63, 0xEB);
                            botColor = new Color(0x08, 0x91, 0xB2);
                        }
                        border = new Color(255, 255, 255, 65);
                    } else {
                        if (isPressed) {
                            topColor = new Color(0x02, 0x84, 0xC7);
                            botColor = new Color(0x03, 0x69, 0xA1);
                        } else if (isHovered) {
                            topColor = new Color(0x7D, 0xD3, 0xFC);
                            botColor = Theme.PRIMARY_BLUE;
                        } else {
                            topColor = new Color(0x56, 0xCC, 0xFA);
                            botColor = new Color(0x0E, 0xA5, 0xE9);
                        }
                        border = new Color(255, 255, 255, 45);
                    }
                    break;
                case SUCCESS:
                    if (isPressed) {
                        topColor = new Color(0x04, 0x78, 0x57);
                        botColor = new Color(0x06, 0x5F, 0x46);
                    } else if (isHovered) {
                        topColor = new Color(0x34, 0xD3, 0x99);
                        botColor = Theme.ACCENT_GREEN;
                    } else {
                        topColor = Theme.ACCENT_GREEN;
                        botColor = new Color(0x05, 0x96, 0x69);
                    }
                    border = new Color(255, 255, 255, 32);
                    break;
                case DANGER:
                    if (isPressed) {
                        topColor = new Color(0xB9, 0x1C, 0x1C);
                        botColor = new Color(0x99, 0x1B, 0x1B);
                    } else if (isHovered) {
                        topColor = new Color(0xF8, 0x71, 0x71);
                        botColor = Theme.ACCENT_DANGER;
                    } else {
                        topColor = Theme.ACCENT_DANGER;
                        botColor = new Color(0xDC, 0x26, 0x26);
                    }
                    border = new Color(255, 255, 255, 28);
                    break;
                case SECONDARY:
                    if (light) {
                        if (isPressed) {
                            topColor = new Color(0xE2, 0xE8, 0xF0);
                            botColor = new Color(0xCB, 0xD5, 0xE1);
                        } else if (isHovered) {
                            topColor = new Color(0xEF, 0xF6, 0xFF);
                            botColor = new Color(0xDB, 0xEA, 0xFE);
                        } else {
                            topColor = Color.WHITE;
                            botColor = new Color(0xF8, 0xFA, 0xFC);
                        }
                        border = isHovered ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, 120) : Theme.INPUT_BORDER;
                    } else {
                        if (isPressed) {
                            topColor = new Color(0x28, 0x35, 0x4B);
                            botColor = new Color(0x1E, 0x29, 0x3B);
                        } else if (isHovered) {
                            topColor = new Color(0x22, 0x2E, 0x45);
                            botColor = new Color(0x1A, 0x24, 0x38);
                        } else {
                            topColor = new Color(0x1B, 0x24, 0x36);
                            botColor = new Color(0x15, 0x1D, 0x2C);
                        }
                        border = isHovered ? new Color(255, 255, 255, 42) : new Color(255, 255, 255, 18);
                    }
                    break;
                case GHOST:
                default:
                    if (light) {
                        if (isPressed) {
                            topColor = new Color(0xE2, 0xE8, 0xF0);
                            botColor = new Color(0xE2, 0xE8, 0xF0);
                        } else if (isHovered) {
                            topColor = new Color(0xEF, 0xF6, 0xFF);
                            botColor = new Color(0xEB, 0xF2, 0xFE);
                        } else {
                            topColor = new Color(0xFF, 0xFF, 0xFF, 200);
                            botColor = new Color(0xF8, 0xFA, 0xFC, 200);
                        }
                        border = isHovered ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, 100) : Theme.CARD_BORDER;
                    } else {
                        if (isPressed) {
                            topColor = new Color(0x22, 0x2E, 0x44, 190);
                            botColor = new Color(0x18, 0x22, 0x34, 190);
                        } else if (isHovered) {
                            topColor = new Color(255, 255, 255, 22);
                            botColor = new Color(255, 255, 255, 14);
                        } else {
                            topColor = new Color(255, 255, 255, 8);
                            botColor = new Color(255, 255, 255, 4);
                        }
                        border = isHovered ? new Color(255, 255, 255, 34) : new Color(255, 255, 255, 15);
                    }
                    break;
            }
        }

        int width = getWidth();
        int height = getHeight();
        int rad = (style == Style.PRIMARY) ? Math.min(height - 1, 22) : cornerRadius;
        RoundRectangle2D rect = new RoundRectangle2D.Double(0, 0, width - 1, height - 1, rad, rad);

        if (isEnabled() && style == Style.PRIMARY) {
            Color glowC = light ? new Color(37, 99, 235, isHovered ? 52 : 34) : new Color(56, 189, 248, isHovered ? 56 : 36);
            g2.setColor(glowC);
            g2.fillRoundRect(1, 2, width - 2, height, rad + 2, rad + 2);
        } else if (light && isEnabled() && style == Style.SECONDARY) {
            g2.setColor(new Color(15, 23, 42, 10));
            g2.fillRoundRect(1, 2, width - 2, height - 1, rad, rad);
        }

        g2.setPaint(new GradientPaint(0, 0, topColor, 0, height, botColor));
        g2.fill(rect);

        if (isEnabled() && style != Style.GHOST) {
            g2.setColor(new Color(255, 255, 255, light ? 75 : 28));
            g2.drawLine(rad / 2 + 2, 1, width - rad / 2 - 3, 1);
        }

        if (border != null) {
            g2.setColor(border);
            g2.setStroke(new BasicStroke(1.0f));
            g2.draw(rect);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
