package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

public class VectorIcon extends JComponent {
    public enum Type {
        DASHBOARD,
        BILLS,
        ANALYTICS,
        BUDGET,
        WARNING,
        DANGER,
        LIGHTBULB,
        FORECAST,
        CALENDAR,
        EXPORT,
        CHECK,
        HEALTH,
        SAVINGS,
        WALLET,
        TRASH,
        EDIT,
        SEARCH
    }

    private final Type type;
    private final int size;
    private Color color;

    public VectorIcon(Type type, int size, Color color) {
        this.type = type;
        this.size = size;
        this.color = color;
        setPreferredSize(new Dimension(size, size));
        setMinimumSize(new Dimension(size, size));
        setMaximumSize(new Dimension(size, size));
        setOpaque(false);
    }

    public void setColor(Color color) {
        this.color = color;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

        int w = getWidth();
        int h = getHeight();
        int pad = 2;
        int drawW = w - pad * 2;
        int drawH = h - pad * 2;

        g2.translate(pad, pad);
        paintIcon(g2, type, drawW, drawH, color != null ? color : Theme.TEXT_PRIMARY);
        g2.dispose();
    }

    public static void paintIcon(Graphics2D g2, Type type, int w, int h, Color color) {
        g2.setColor(color);
        Theme.setupAntiAliasing(g2);

        switch (type) {
            case DASHBOARD: {
                // 4 modern tiles
                int gap = 3;
                int tileW = (w - gap) / 2;
                int tileH = (h - gap) / 2;
                int arc = 4;
                g2.fillRoundRect(0, 0, tileW, tileH, arc, arc);
                g2.fillRoundRect(tileW + gap, 0, tileW, tileH, arc, arc);
                g2.fillRoundRect(0, tileH + gap, tileW, tileH, arc, arc);
                g2.fillRoundRect(tileW + gap, tileH + gap, tileW, tileH, arc, arc);
                break;
            }
            case BILLS: {
                // Document page with lines
                int arc = 4;
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawRoundRect(2, 1, w - 5, h - 3, arc, arc);
                // Lines inside document
                g2.drawLine(5, 6, w - 7, 6);
                g2.drawLine(5, 10, w - 7, 10);
                g2.drawLine(5, 14, w - 10, 14);
                break;
            }
            case ANALYTICS: {
                // Ascending trend line with nodes
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D path = new Path2D.Double();
                path.moveTo(2, h - 3);
                path.lineTo(w * 0.35, h * 0.55);
                path.lineTo(w * 0.65, h * 0.70);
                path.lineTo(w - 3, 3);
                g2.draw(path);

                // Small arrow head at top right
                g2.drawLine(w - 7, 3, w - 3, 3);
                g2.drawLine(w - 3, 7, w - 3, 3);
                break;
            }
            case BUDGET: {
                // Bullseye target
                int cx = w / 2;
                int cy = h / 2;
                int r1 = Math.min(w, h) / 2 - 1;
                int r2 = r1 / 2;
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawOval(cx - r1, cy - r1, r1 * 2, r1 * 2);
                g2.drawOval(cx - r2, cy - r2, r2 * 2, r2 * 2);
                g2.fillOval(cx - 2, cy - 2, 4, 4);
                break;
            }
            case WARNING: {
                // Warning triangle with exclamation
                Path2D tri = new Path2D.Double();
                tri.moveTo(w / 2.0, 1);
                tri.lineTo(w - 1, h - 2);
                tri.lineTo(1, h - 2);
                tri.closePath();
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(tri);

                // Exclamation mark
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(w / 2, 6, w / 2, h - 7);
                g2.fillOval(w / 2 - 1, h - 5, 2, 2);
                break;
            }
            case DANGER: {
                // Octagon shield / alert
                int r = Math.min(w, h) / 2 - 1;
                int cx = w / 2;
                int cy = h / 2;
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawOval(cx - r, cy - r, r * 2, r * 2);
                g2.drawLine(cx, cy - r + 4, cx, cy + 1);
                g2.fillOval(cx - 1, cy + 4, 2, 2);
                break;
            }
            case LIGHTBULB: {
                // Lightbulb outline + base
                int r = (int) (w * 0.35);
                int cx = w / 2;
                int cy = (int) (h * 0.4);
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawOval(cx - r, cy - r, r * 2, r * 2);
                g2.drawLine(cx - 3, h - 3, cx + 3, h - 3);
                g2.drawLine(cx - 2, h - 1, cx + 2, h - 1);
                break;
            }
            case FORECAST: {
                // Upward trend arrow
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(2, h - 3, w - 3, 3);
                g2.drawLine(w - 8, 3, w - 3, 3);
                g2.drawLine(w - 3, 8, w - 3, 3);
                break;
            }
            case CALENDAR: {
                int arc = 3;
                g2.setStroke(new BasicStroke(1.6f));
                g2.drawRoundRect(2, 3, w - 4, h - 5, arc, arc);
                g2.drawLine(2, 7, w - 2, 7);
                g2.drawLine(5, 1, 5, 3);
                g2.drawLine(w - 5, 1, w - 5, 3);
                break;
            }
            case EXPORT: {
                // Down arrow into tray
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(w / 2, 2, w / 2, h - 6);
                g2.drawLine(w / 2 - 4, h - 9, w / 2, h - 5);
                g2.drawLine(w / 2 + 4, h - 9, w / 2, h - 5);
                // Tray
                g2.drawLine(2, h - 4, 2, h - 1);
                g2.drawLine(2, h - 1, w - 2, h - 1);
                g2.drawLine(w - 2, h - 1, w - 2, h - 4);
                break;
            }
            case CHECK: {
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int midX = (int) (w * 0.4);
                g2.drawLine(2, h / 2, midX, h - 3);
                g2.drawLine(midX, h - 3, w - 2, 3);
                break;
            }
            case HEALTH: {
                // Heartbeat ECG line
                g2.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                Path2D ecg = new Path2D.Double();
                ecg.moveTo(1, h / 2.0);
                ecg.lineTo(w * 0.28, h / 2.0);
                ecg.lineTo(w * 0.42, 2);
                ecg.lineTo(w * 0.60, h - 2);
                ecg.lineTo(w * 0.72, h / 2.0);
                ecg.lineTo(w - 1, h / 2.0);
                g2.draw(ecg);
                break;
            }
            case SAVINGS:
            case WALLET: {
                // Wallet shape
                int arc = 4;
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawRoundRect(1, 2, w - 2, h - 4, arc, arc);
                g2.drawLine(1, 6, w - 1, 6);
                g2.fillOval(w - 6, h / 2, 3, 3);
                break;
            }
            case TRASH: {
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(2, 4, w - 2, 4);
                g2.drawRoundRect(4, 4, w - 8, h - 6, 2, 2);
                g2.drawLine(w / 2, 7, w / 2, h - 4);
                g2.drawLine(w / 2 - 3, 2, w / 2 + 3, 2);
                break;
            }
            case EDIT: {
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(2, h - 2, 6, h - 2);
                g2.drawLine(2, h - 2, 2, h - 6);
                g2.drawLine(4, h - 4, w - 3, 3);
                g2.drawLine(w - 6, 2, w - 2, 6);
                break;
            }
            case SEARCH: {
                g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int r = (int) (Math.min(w, h) * 0.36);
                int cx = r + 1;
                int cy = r + 1;
                g2.drawOval(cx - r, cy - r, r * 2, r * 2);
                int hx = (int) (cx + r * 0.72);
                int hy = (int) (cy + r * 0.72);
                g2.drawLine(hx, hy, w - 2, h - 2);
                break;
            }
        }
    }
}
