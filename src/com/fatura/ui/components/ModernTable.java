package com.fatura.ui.components;

import com.fatura.model.Bill;
import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class ModernTable extends JTable {
    private int hoveredRow = -1;

    public ModernTable() {
        super();
        init();
    }

    private void init() {
        setOpaque(true);
        setBackground(Theme.CARD_BG);
        setForeground(Theme.TEXT_PRIMARY);
        setGridColor(new Color(0x33, 0x41, 0x55, 100));
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setRowHeight(44);
        setFont(Theme.FONT_BODY);
        setSelectionBackground(new Color(0x38, 0xBD, 0xF8, 55));
        setSelectionForeground(Theme.TEXT_PRIMARY);
        setIntercellSpacing(new Dimension(0, 1));
        setFillsViewportHeight(true);
        setBorder(BorderFactory.createEmptyBorder());

        // Header Styling
        JTableHeader header = getTableHeader();
        header.setOpaque(true);
        header.setBackground(Theme.BG_DARK);
        header.setForeground(Theme.TEXT_SECONDARY);
        header.setFont(Theme.FONT_HEADER);
        header.setPreferredSize(new Dimension(header.getWidth(), 42));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createEmptyBorder());
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                label.setOpaque(true);
                label.setBackground(Theme.BG_DARK);
                label.setForeground(Theme.TEXT_SECONDARY);
                label.setFont(Theme.FONT_HEADER);
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 2, 0, Theme.CARD_BORDER),
                        BorderFactory.createEmptyBorder(8, 12, 8, 12)
                ));
                if (column == 3) {
                    label.setHorizontalAlignment(SwingConstants.RIGHT);
                } else if (column == 5) {
                    label.setHorizontalAlignment(SwingConstants.CENTER);
                } else {
                    label.setHorizontalAlignment(SwingConstants.LEFT);
                }
                return label;
            }
        });

        // Default text cell padding
        setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                label.setFont(Theme.FONT_BODY);
                label.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                label.setForeground(Theme.TEXT_PRIMARY);
                return label;
            }
        });

        // Hover effect
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = rowAtPoint(e.getPoint());
                if (row != hoveredRow) {
                    hoveredRow = row;
                    repaint();
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoveredRow = -1;
                repaint();
            }
        });
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        Point p = e.getPoint();
        int row = rowAtPoint(p);
        int col = columnAtPoint(p);
        if (row < 0 || col < 0) return null;

        Object val = getValueAt(row, col);
        if (val == null) return null;

        if (val instanceof Category) {
            return ((Category) val).getDisplayName();
        }
        if (val instanceof Number && col == 3) {
            return Theme.formatCurrency(((Number) val).doubleValue());
        }
        String text = val.toString().trim();
        return text.isEmpty() ? null : text;
    }

    public Color getRowBackgroundColor(int row, boolean isSelected) {
        if (isSelected) {
            return new Color(0x1E, 0x3A, 0x5F);
        }
        if (row == hoveredRow) {
            return Theme.CARD_HOVER;
        }
        return (row % 2 == 0) ? Theme.CARD_BG : new Color(0x18, 0x22, 0x34);
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component c = super.prepareRenderer(renderer, row, column);
        boolean selected = isRowSelected(row);
        c.setBackground(getRowBackgroundColor(row, selected));
        return c;
    }

    // --- CUSTOM RENDERERS ---

    public static class CategoryCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 11));
            panel.setOpaque(true);

            Category cat = (value instanceof Category) ? (Category) value : Category.fromString(String.valueOf(value));

            JPanel dot = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    Theme.setupAntiAliasing(g);
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setColor(cat.getColor());
                    g2.fillOval(0, 3, 10, 10);
                }
            };
            dot.setOpaque(false);
            dot.setPreferredSize(new Dimension(10, 16));

            JLabel label = new JLabel(cat.getDisplayName());
            label.setFont(Theme.FONT_BODY_BOLD);
            label.setForeground(Theme.TEXT_PRIMARY);

            panel.add(dot);
            panel.add(label);
            return panel;
        }
    }

    public static class AmountCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JLabel label = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            label.setOpaque(true);
            label.setHorizontalAlignment(SwingConstants.RIGHT);
            label.setFont(Theme.FONT_BODY_BOLD);
            label.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 14));

            if (value instanceof Number) {
                label.setText(Theme.formatCurrency(((Number) value).doubleValue()));
            } else if (value != null) {
                try {
                    double v = Double.parseDouble(value.toString());
                    label.setText(Theme.formatCurrency(v));
                } catch (Exception e) {
                    label.setText(value.toString());
                }
            }
            label.setForeground(Theme.PRIMARY_BLUE);
            return label;
        }
    }

    public static class StatusBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JPanel container = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 9));
            container.setOpaque(true);

            String status = (value != null) ? value.toString() : Bill.STATUS_PENDING;
            boolean isPaid = Bill.STATUS_PAID.equalsIgnoreCase(status);
            boolean isOverdue = Bill.STATUS_OVERDUE.equalsIgnoreCase(status);

            Color bg;
            Color fg;
            if (isPaid) {
                bg = Theme.BADGE_GREEN_BG;
                fg = Theme.BADGE_GREEN_FG;
            } else if (isOverdue) {
                bg = Theme.BADGE_RED_BG;
                fg = Theme.BADGE_RED_FG;
            } else {
                // Pending (not overdue) -> Blue badge
                bg = Theme.BADGE_BLUE_BG;
                fg = Theme.BADGE_BLUE_FG;
            }

            JPanel pill = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 2)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Theme.setupAntiAliasing(g);
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setColor(bg);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                    g2.setColor(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 90));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                }
            };
            pill.setOpaque(false);

            JLabel label = new JLabel(status);
            label.setFont(Theme.FONT_SMALL_BOLD);
            label.setForeground(fg);
            pill.add(label);

            container.add(pill);
            return container;
        }
    }
}
