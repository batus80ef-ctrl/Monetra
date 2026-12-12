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

/**
 * macOS styled dark table with VectorIcons category badges, frosted glass status pills,
 * and a crisp 3px left blue accent indicator bar on the active/selected row.
 */
public class ModernTable extends JTable {
    private int hoveredRow = -1;

    public ModernTable() {
        super();
        init();
    }

    private void init() {
        setOpaque(true);
        setBackground(new Color(0x10, 0x18, 0x2A));
        setForeground(Theme.TEXT_PRIMARY);
        setGridColor(new Color(0x23, 0x30, 0x4A, 120));
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setRowHeight(46);
        setFont(Theme.FONT_BODY);
        setSelectionBackground(new Color(56, 189, 248, 36));
        setSelectionForeground(Theme.TEXT_PRIMARY);
        setIntercellSpacing(new Dimension(0, 1));
        setFillsViewportHeight(true);
        setBorder(BorderFactory.createEmptyBorder());

        // Header Styling
        JTableHeader header = getTableHeader();
        header.setOpaque(true);
        header.setBackground(new Color(0x0B, 0x11, 0x20));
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
                label.setBackground(new Color(0x0B, 0x11, 0x20));
                label.setForeground(Theme.TEXT_SECONDARY);
                label.setFont(Theme.FONT_HEADER);
                label.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(0x26, 0x33, 0x4E)),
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
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        // 3px vibrant sky-blue left accent bar on selected row
        int selectedRow = getSelectedRow();
        if (selectedRow >= 0 && selectedRow < getRowCount()) {
            Rectangle rowRect = getCellRect(selectedRow, 0, true);
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);
            g2.setColor(Theme.PRIMARY_BLUE);
            g2.fillRoundRect(1, rowRect.y + 4, 3, Math.max(8, rowRect.height - 8), 3, 3);
            g2.dispose();
        }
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
            return new Color(0x16, 0x2B, 0x48);
        }
        if (row == hoveredRow) {
            return new Color(0x19, 0x25, 0x3D);
        }
        return (row % 2 == 0) ? new Color(0x11, 0x19, 0x2B) : new Color(0x0E, 0x15, 0x25);
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component c = super.prepareRenderer(renderer, row, column);
        boolean selected = isRowSelected(row);
        c.setBackground(getRowBackgroundColor(row, selected));
        return c;
    }

    // --- CUSTOM RENDERERS ---

    public static class BillTitleItem {
        public final String title;
        public final boolean automaticPayment;
        public final String paymentMethod;
        public final boolean hasReceipt;
        public final String foreignTag;

        public BillTitleItem(String title, boolean automaticPayment, String paymentMethod, boolean hasReceipt, String foreignTag) {
            this.title = title != null ? title : "";
            this.automaticPayment = automaticPayment;
            this.paymentMethod = paymentMethod != null ? paymentMethod : "";
            this.hasReceipt = hasReceipt;
            this.foreignTag = foreignTag != null ? foreignTag : "";
        }

        @Override
        public String toString() {
            return title;
        }
    }

    public static class TitlePaymentCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JPanel panel = new JPanel(new BorderLayout(6, 0));
            panel.setOpaque(true);
            panel.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 8));

            String titleText = (value != null) ? value.toString() : "";
            BillTitleItem item = (value instanceof BillTitleItem) ? (BillTitleItem) value : null;

            JLabel lbl = new JLabel(titleText);
            lbl.setFont(Theme.FONT_BODY);
            lbl.setForeground(Theme.TEXT_PRIMARY);
            panel.add(lbl, BorderLayout.CENTER);

            if (item != null && (item.automaticPayment || item.hasReceipt || !item.foreignTag.isEmpty())) {
                JPanel pills = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 12));
                pills.setOpaque(false);

                if (item.hasReceipt) {
                    JLabel rec = createMiniPill("Dekont", Theme.ACCENT_GREEN);
                    rec.setIconTextGap(4);
                    rec.setIcon(new Icon() {
                        @Override
                        public void paintIcon(Component c, Graphics g, int x, int y) {
                            Graphics2D g2 = (Graphics2D) g.create();
                            g2.translate(x, y);
                            VectorIcons.paintIcon(g2, VectorIcon.Type.BILLS, 10, 10, Theme.ACCENT_GREEN);
                            g2.dispose();
                        }
                        @Override public int getIconWidth() { return 10; }
                        @Override public int getIconHeight() { return 10; }
                    });
                    pills.add(rec);
                }
                if (!item.foreignTag.isEmpty()) {
                    pills.add(createMiniPill(item.foreignTag, Theme.ACCENT_WARNING));
                }
                if (item.automaticPayment) {
                    pills.add(createMiniPill("Otomatik Talimat", Theme.PRIMARY_BLUE));
                }
                panel.add(pills, BorderLayout.EAST);
            }

            return panel;
        }

        private JLabel createMiniPill(String text, Color color) {
            JLabel pill = new JLabel(text) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(VisualKit.withAlpha(color, 28));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                    g2.setColor(VisualKit.withAlpha(color, 110));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                    g2.dispose();
                    super.paintComponent(g);
                }
            };
            pill.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
            pill.setForeground(color);
            pill.setOpaque(false);
            pill.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));
            return pill;
        }
    }

    public static class CategoryCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 11));
            panel.setOpaque(true);

            Category cat = (value instanceof Category) ? (Category) value : Category.fromString(String.valueOf(value));
            panel.add(VectorIcons.createCategoryBadge(cat, 22));

            JLabel label = new JLabel(cat.getDisplayName());
            label.setFont(Theme.FONT_BODY_BOLD);
            label.setForeground(Theme.TEXT_PRIMARY);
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
                label.setText(Theme.displayCurrency(((Number) value).doubleValue()));
            } else if (value != null) {
                try {
                    double v = Double.parseDouble(value.toString());
                    label.setText(Theme.displayCurrency(v));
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
            JPanel container = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 10));
            container.setOpaque(true);

            String status = (value != null) ? value.toString() : Bill.STATUS_PENDING;
            boolean isPaid = Bill.STATUS_PAID.equalsIgnoreCase(status);
            boolean isOverdue = Bill.STATUS_OVERDUE.equalsIgnoreCase(status);

            Color fg = isPaid ? Theme.BADGE_GREEN_FG : (isOverdue ? Theme.BADGE_RED_FG : Theme.BADGE_BLUE_FG);

            JPanel pill = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 3)) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    int w = getWidth();
                    int h = getHeight();
                    g2.setColor(VisualKit.withAlpha(fg, 30));
                    g2.fillRoundRect(0, 0, w, h, h, h);
                    g2.setColor(VisualKit.withAlpha(fg, 115));
                    g2.setStroke(new BasicStroke(1.0f));
                    g2.drawRoundRect(0, 0, w - 1, h - 1, h, h);
                    g2.dispose();
                }
            };
            pill.setOpaque(false);
            pill.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 5));

            JComponent statusDot = new JComponent() {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(VisualKit.withAlpha(fg, 90));
                    g2.fillOval(0, 0, 8, 8);
                    g2.setColor(fg);
                    g2.fillOval(1, 1, 6, 6);
                    g2.dispose();
                }
            };
            statusDot.setOpaque(false);
            statusDot.setPreferredSize(new Dimension(8, 8));

            JLabel label = new JLabel(status);
            label.setFont(Theme.FONT_SMALL_BOLD);
            label.setForeground(fg);

            pill.add(statusDot);
            pill.add(label);
            container.add(pill);
            return container;
        }
    }
}
