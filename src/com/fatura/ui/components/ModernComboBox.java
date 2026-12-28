package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * macOS-styled elevated dark ComboBox with 12px rounded popup, zero Windows blue selection,
 * soft hover highlight, and Graphics2D checkmark for the selected item.
 */
public class ModernComboBox<E> extends JComboBox<E> {
    private static final int CORNER_RADIUS = 10;
    private static final int POPUP_RADIUS = 12;
    private boolean hovered = false;

    public ModernComboBox() {
        super();
        init();
    }

    public ModernComboBox(E[] items) {
        super(items);
        init();
    }

    public ModernComboBox(ComboBoxModel<E> model) {
        super(model);
        init();
    }

    private void init() {
        setOpaque(false);
        setBackground(Theme.INPUT_BG);
        setForeground(Theme.TEXT_PRIMARY);
        setFont(Theme.FONT_BODY);
        setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 10));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }
        });

        setRenderer(new ListCellRenderer<E>() {
            @Override
            public Component getListCellRendererComponent(JList<? extends E> list, E value, int index, boolean isSelected, boolean cellHasFocus) {
                if (index == -1) {
                    // Closed combo box display value
                    JLabel lbl = new JLabel(value != null ? value.toString() : "");
                    lbl.setFont(Theme.FONT_BODY);
                    lbl.setForeground(Theme.TEXT_PRIMARY);
                    lbl.setOpaque(false);
                    return lbl;
                }

                // Popup menu item row
                Object selectedVal = ModernComboBox.this.getSelectedItem();
                boolean isCurrentChosen = (value != null && value.equals(selectedVal));

                JPanel row = new JPanel(new BorderLayout(8, 0)) {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Theme.setupAntiAliasing(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        if (isSelected) {
                            g2.setColor(Theme.POPUP_HOVER);
                            g2.fillRoundRect(4, 1, getWidth() - 8, getHeight() - 2, 8, 8);
                        }
                        g2.dispose();
                    }
                };
                row.setOpaque(false);
                row.setBorder(BorderFactory.createEmptyBorder(7, 12, 7, 12));

                // Left checkmark icon if this item is the active selection
                JPanel checkSlot = new JPanel() {
                    @Override
                    protected void paintComponent(Graphics g) {
                        if (isCurrentChosen) {
                            Theme.setupAntiAliasing(g);
                            Graphics2D g2 = (Graphics2D) g.create();
                            g2.setColor(Theme.PRIMARY_BLUE);
                            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                            int cy = getHeight() / 2;
                            g2.drawLine(2, cy, 5, cy + 3);
                            g2.drawLine(5, cy + 3, 11, cy - 4);
                            g2.dispose();
                        }
                    }
                };
                checkSlot.setOpaque(false);
                checkSlot.setPreferredSize(new Dimension(14, 16));
                row.add(checkSlot, BorderLayout.WEST);

                JLabel label = new JLabel(value != null ? value.toString() : "");
                label.setFont(isCurrentChosen ? Theme.FONT_BODY_BOLD : Theme.FONT_BODY);
                label.setForeground(isCurrentChosen ? Theme.PRIMARY_BLUE : Theme.TEXT_PRIMARY);
                row.add(label, BorderLayout.CENTER);

                return row;
            }
        });

        setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton button = new JButton() {
                    @Override
                    public void paint(Graphics g) {
                        Theme.setupAntiAliasing(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        int cx = getWidth() / 2;
                        int cy = getHeight() / 2;
                        g2.setColor(Theme.TEXT_SECONDARY);
                        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        // Crisp chevron down
                        g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                        g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
                        g2.dispose();
                    }
                };
                button.setBorder(BorderFactory.createEmptyBorder());
                button.setContentAreaFilled(false);
                button.setFocusPainted(false);
                button.setOpaque(false);
                return button;
            }

            @Override
            protected ComboPopup createPopup() {
                BasicComboPopup popup = new BasicComboPopup(comboBox) {
                    @Override
                    protected void configureList() {
                        super.configureList();
                        list.setOpaque(false);
                        list.setBackground(Theme.POPUP_BG);
                        list.setSelectionBackground(Theme.POPUP_HOVER);
                        list.setSelectionForeground(Theme.TEXT_PRIMARY);
                    }

                    @Override
                    protected JScrollPane createScroller() {
                        JScrollPane scroller = super.createScroller();
                        scroller.setOpaque(false);
                        scroller.getViewport().setOpaque(false);
                        scroller.getVerticalScrollBar().setUI(new ModernScrollBarUI());
                        scroller.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
                        return scroller;
                    }

                    @Override
                    public void paintComponent(Graphics g) {
                        Theme.setupAntiAliasing(g);
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setColor(Theme.POPUP_BG);
                        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, POPUP_RADIUS, POPUP_RADIUS);
                        g2.setColor(Theme.POPUP_BORDER);
                        g2.setStroke(new BasicStroke(1.0f));
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, POPUP_RADIUS, POPUP_RADIUS);
                        g2.dispose();
                    }

                    @Override
                    public void show() {
                        // Make popup window transparent so rounded corners show cleanly
                        super.show();
                        Window win = SwingUtilities.getWindowAncestor(this);
                        if (win != null && win.getType() == Window.Type.POPUP) {
                            try {
                                win.setBackground(new Color(0, 0, 0, 0));
                            } catch (Exception ignored) {}
                        }
                    }
                };
                popup.setOpaque(false);
                popup.setBorder(BorderFactory.createEmptyBorder(2, 2, 2, 2));
                return popup;
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
                // Suppress default blue selection rectangle completely
            }

            @Override
            public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
                Theme.setupAntiAliasing(g);
                ListCellRenderer<? super Object> renderer = comboBox.getRenderer();
                Component c = renderer.getListCellRendererComponent(listBox, comboBox.getSelectedItem(), -1, false, false);
                c.setFont(comboBox.getFont());
                c.setForeground(Theme.TEXT_PRIMARY);
                currentValuePane.paintComponent(g, c, comboBox, bounds.x, bounds.y, bounds.width, bounds.height, false);
            }
        });
    }

    @Override
    protected void paintComponent(Graphics g) {
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        int width = getWidth();
        int height = getHeight();

        g2.setColor(Theme.INPUT_BG);
        g2.fillRoundRect(0, 0, width - 1, height - 1, CORNER_RADIUS, CORNER_RADIUS);

        g2.setColor((hovered || hasFocus()) ? VisualKit.withAlpha(Theme.PRIMARY_BLUE, 125) : Theme.INPUT_BORDER);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(0, 0, width - 1, height - 1, CORNER_RADIUS, CORNER_RADIUS);

        g2.dispose();
        super.paintComponent(g);
    }
}
