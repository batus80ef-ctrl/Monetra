package com.fatura.ui.components;

import com.fatura.model.Category;
import com.fatura.ui.CategoryStyle;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Pure Graphics2D Vector Icon Engine (macOS Sonoma/Sequoia precision).
 * Zero external assets or Unicode emoji fallbacks: draws crisp Path2D/Arc2D/Ellipse2D
 * strokes and category glass badges at any DPI scale.
 */
public final class VectorIcons {
    private VectorIcons() {}

    /**
     * Draws a 28x28 (or custom-sized) rounded translucent glass badge with colored rim
     * and crisp centered vector icon for the given bill category.
     */
    public static void paintCategoryBadge(Graphics2D g2, Category cat, int x, int y, int size) {
        if (cat == null) cat = Category.DIGER;
        Graphics2D g = (Graphics2D) g2.create();
        VisualKit.applyQualityHints(g);

        Color base = CategoryStyle.colorFor(cat);
        int arc = Math.max(8, Math.round(size * 0.34f));

        // Translucent glass fill
        GradientPaint bgGrad = new GradientPaint(
                x, y, VisualKit.withAlpha(base, 46),
                x, y + size, VisualKit.withAlpha(base, 20)
        );
        g.setPaint(bgGrad);
        g.fillRoundRect(x, y, size, size, arc, arc);

        // Top inner specular highlight + thin colored rim
        g.setColor(VisualKit.withAlpha(base, 115));
        g.setStroke(new BasicStroke(1.0f));
        g.drawRoundRect(x, y, size - 1, size - 1, arc, arc);

        // Inner icon glyph scaled proportionally
        double iconPad = size * 0.23;
        paintCategoryGlyph(g, cat, x + iconPad, y + iconPad, size - iconPad * 2.0, base);
        g.dispose();
    }

    public static void paintCategoryGlyph(Graphics2D g2, Category cat, double x, double y, double s, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        VisualKit.applyQualityHints(g);
        g.translate(x, y);
        float strokeW = (float) Math.max(1.4, Math.min(2.1, s * 0.11));
        g.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(color);

        switch (cat) {
            case ELEKTRIK: {
                // Sharp lightning bolt
                Path2D bolt = new Path2D.Double();
                bolt.moveTo(s * 0.58, s * 0.04);
                bolt.lineTo(s * 0.16, s * 0.54);
                bolt.lineTo(s * 0.48, s * 0.54);
                bolt.lineTo(s * 0.40, s * 0.96);
                bolt.lineTo(s * 0.84, s * 0.44);
                bolt.lineTo(s * 0.52, s * 0.44);
                bolt.closePath();
                g.setColor(VisualKit.withAlpha(color, 75));
                g.fill(bolt);
                g.setColor(color);
                g.draw(bolt);
                break;
            }
            case DOGALGAZ: {
                // Multi-layered organic flame
                Path2D outer = new Path2D.Double();
                outer.moveTo(s * 0.52, s * 0.04);
                outer.curveTo(s * 0.78, s * 0.28, s * 0.90, s * 0.52, s * 0.78, s * 0.78);
                outer.curveTo(s * 0.70, s * 0.93, s * 0.58, s * 0.96, s * 0.48, s * 0.96);
                outer.curveTo(s * 0.26, s * 0.96, s * 0.14, s * 0.76, s * 0.18, s * 0.54);
                outer.curveTo(s * 0.21, s * 0.40, s * 0.32, s * 0.34, s * 0.34, s * 0.22);
                outer.curveTo(s * 0.40, s * 0.30, s * 0.45, s * 0.18, s * 0.52, s * 0.04);
                outer.closePath();

                g.setColor(VisualKit.withAlpha(color, 65));
                g.fill(outer);
                g.setColor(color);
                g.draw(outer);

                // Inner flame tongue
                Path2D inner = new Path2D.Double();
                inner.moveTo(s * 0.51, s * 0.46);
                inner.curveTo(s * 0.65, s * 0.58, s * 0.66, s * 0.82, s * 0.49, s * 0.86);
                inner.curveTo(s * 0.36, s * 0.84, s * 0.35, s * 0.62, s * 0.51, s * 0.46);
                inner.closePath();
                g.setColor(new Color(253, 224, 71, 210));
                g.fill(inner);
                break;
            }
            case SU: {
                // Water droplet with inner specular sheen
                Path2D drop = new Path2D.Double();
                drop.moveTo(s * 0.50, s * 0.06);
                drop.curveTo(s * 0.76, s * 0.38, s * 0.86, s * 0.56, s * 0.84, s * 0.72);
                drop.curveTo(s * 0.82, s * 0.88, s * 0.68, s * 0.96, s * 0.50, s * 0.96);
                drop.curveTo(s * 0.32, s * 0.96, s * 0.18, s * 0.88, s * 0.16, s * 0.72);
                drop.curveTo(s * 0.14, s * 0.56, s * 0.24, s * 0.38, s * 0.50, s * 0.06);
                drop.closePath();

                g.setColor(VisualKit.withAlpha(color, 65));
                g.fill(drop);
                g.setColor(color);
                g.draw(drop);

                // Inner specular highlight arc
                g.setColor(new Color(255, 255, 255, 190));
                g.setStroke(new BasicStroke(Math.max(1.2f, strokeW * 0.75f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Arc2D.Double(s * 0.30, s * 0.54, s * 0.36, s * 0.30, 195, 72, Arc2D.OPEN));
                break;
            }
            case KIRA: {
                // Minimal pitched-roof home
                Path2D roof = new Path2D.Double();
                roof.moveTo(s * 0.08, s * 0.48);
                roof.lineTo(s * 0.50, s * 0.10);
                roof.lineTo(s * 0.92, s * 0.48);
                g.draw(roof);

                Path2D walls = new Path2D.Double();
                walls.moveTo(s * 0.20, s * 0.42);
                walls.lineTo(s * 0.20, s * 0.90);
                walls.lineTo(s * 0.80, s * 0.90);
                walls.lineTo(s * 0.80, s * 0.42);
                g.setColor(VisualKit.withAlpha(color, 40));
                g.fill(walls);
                g.setColor(color);
                g.draw(walls);

                // Minimal doorway
                g.draw(new RoundRectangle2D.Double(s * 0.41, s * 0.58, s * 0.18, s * 0.32, s * 0.06, s * 0.06));
                break;
            }
            case INTERNET: {
                // 3-tier Wi-Fi arcs + dot
                g.draw(new Arc2D.Double(s * 0.06, s * 0.16, s * 0.88, s * 0.88, 45, 90, Arc2D.OPEN));
                g.draw(new Arc2D.Double(s * 0.21, s * 0.34, s * 0.58, s * 0.58, 45, 90, Arc2D.OPEN));
                g.draw(new Arc2D.Double(s * 0.35, s * 0.52, s * 0.30, s * 0.30, 45, 90, Arc2D.OPEN));
                double dotR = Math.max(1.5, s * 0.09);
                g.fill(new Ellipse2D.Double(s * 0.50 - dotR, s * 0.82 - dotR, dotR * 2, dotR * 2));
                break;
            }
            case TELEFON: {
                // Modern smartphone with home indicator bar
                RoundRectangle2D body = new RoundRectangle2D.Double(s * 0.24, s * 0.06, s * 0.52, s * 0.88, s * 0.16, s * 0.16);
                g.setColor(VisualKit.withAlpha(color, 42));
                g.fill(body);
                g.setColor(color);
                g.draw(body);
                // Top dynamic speaker pill + bottom gesture bar
                g.draw(new Line2D.Double(s * 0.43, s * 0.17, s * 0.57, s * 0.17));
                g.draw(new Line2D.Double(s * 0.39, s * 0.83, s * 0.61, s * 0.83));
                break;
            }
            case DIGER:
            default: {
                // Isometric geometric cube
                Path2D hex = new Path2D.Double();
                hex.moveTo(s * 0.50, s * 0.08);
                hex.lineTo(s * 0.88, s * 0.29);
                hex.lineTo(s * 0.88, s * 0.71);
                hex.lineTo(s * 0.50, s * 0.92);
                hex.lineTo(s * 0.12, s * 0.71);
                hex.lineTo(s * 0.12, s * 0.29);
                hex.closePath();
                g.setColor(VisualKit.withAlpha(color, 42));
                g.fill(hex);
                g.setColor(color);
                g.draw(hex);

                g.draw(new Line2D.Double(s * 0.12, s * 0.29, s * 0.50, s * 0.50));
                g.draw(new Line2D.Double(s * 0.88, s * 0.29, s * 0.50, s * 0.50));
                g.draw(new Line2D.Double(s * 0.50, s * 0.50, s * 0.50, s * 0.92));
                break;
            }
        }
        g.dispose();
    }

    public static JComponent createCategoryBadge(Category cat, int badgeSize) {
        JComponent comp = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                paintCategoryBadge(g2, cat, 0, 0, Math.min(getWidth(), getHeight()));
                g2.dispose();
            }
        };
        comp.setOpaque(false);
        Dimension d = new Dimension(badgeSize, badgeSize);
        comp.setPreferredSize(d);
        comp.setMinimumSize(d);
        comp.setMaximumSize(d);
        return comp;
    }

    public static JComponent createAccentBadge(VectorIcon.Type type, Color accent, int badgeSize) {
        JComponent comp = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                int s = Math.min(getWidth(), getHeight());
                int arc = Math.max(8, Math.round(s * 0.34f));
                Color c = (accent != null) ? accent : Theme.PRIMARY_BLUE;

                GradientPaint gp = new GradientPaint(0, 0, VisualKit.withAlpha(c, 48), 0, s, VisualKit.withAlpha(c, 18));
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, s, s, arc, arc);

                g2.setColor(VisualKit.withAlpha(c, 110));
                g2.setStroke(new BasicStroke(1.0f));
                g2.drawRoundRect(0, 0, s - 1, s - 1, arc, arc);

                int pad = Math.max(4, Math.round(s * 0.23f));
                g2.translate(pad, pad);
                paintIcon(g2, type, s - pad * 2, s - pad * 2, c);
                g2.dispose();
            }
        };
        comp.setOpaque(false);
        Dimension d = new Dimension(badgeSize, badgeSize);
        comp.setPreferredSize(d);
        comp.setMinimumSize(d);
        comp.setMaximumSize(d);
        return comp;
    }

    /**
     * Paints a crisp 1.8px rounded stroke vector icon for UI navigation, KPIs, and action buttons.
     */
    public static void paintIcon(Graphics2D g2, VectorIcon.Type type, int w, int h, Color color) {
        if (w <= 2 || h <= 2 || type == null) return;
        Graphics2D g = (Graphics2D) g2.create();
        VisualKit.applyQualityHints(g);
        g.setColor(color != null ? color : Theme.TEXT_PRIMARY);
        float sw = 1.8f;
        BasicStroke stroke = new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        g.setStroke(stroke);

        double s = Math.min(w, h);
        double ox = (w - s) / 2.0;
        double oy = (h - s) / 2.0;
        g.translate(ox, oy);

        switch (type) {
            case DASHBOARD: {
                // 4-tile Bento Grid
                double gap = s * 0.14;
                double tw = (s - gap) / 2.0;
                double arc = Math.max(3.0, s * 0.18);
                g.draw(new RoundRectangle2D.Double(0, 0, tw, tw, arc, arc));
                g.draw(new RoundRectangle2D.Double(tw + gap, 0, tw, tw, arc, arc));
                g.draw(new RoundRectangle2D.Double(0, tw + gap, tw, tw, arc, arc));
                g.fill(new RoundRectangle2D.Double(tw + gap, tw + gap, tw, tw, arc, arc));
                break;
            }
            case BILLS: {
                // Document with structured lines
                double arc = Math.max(3.0, s * 0.18);
                g.draw(new RoundRectangle2D.Double(s * 0.14, s * 0.06, s * 0.72, s * 0.88, arc, arc));
                g.draw(new Line2D.Double(s * 0.30, s * 0.32, s * 0.70, s * 0.32));
                g.draw(new Line2D.Double(s * 0.30, s * 0.52, s * 0.70, s * 0.52));
                g.draw(new Line2D.Double(s * 0.30, s * 0.72, s * 0.54, s * 0.72));
                break;
            }
            case ANALYTICS: {
                // Pulse / upward trend curve
                Path2D p = new Path2D.Double();
                p.moveTo(s * 0.08, s * 0.78);
                p.lineTo(s * 0.34, s * 0.48);
                p.lineTo(s * 0.58, s * 0.64);
                p.lineTo(s * 0.90, s * 0.20);
                g.draw(p);
                g.draw(new Line2D.Double(s * 0.66, s * 0.20, s * 0.90, s * 0.20));
                g.draw(new Line2D.Double(s * 0.90, s * 0.20, s * 0.90, s * 0.44));
                break;
            }
            case BUDGET: {
                // Concentric target ring
                g.draw(new Ellipse2D.Double(s * 0.08, s * 0.08, s * 0.84, s * 0.84));
                g.draw(new Ellipse2D.Double(s * 0.28, s * 0.28, s * 0.44, s * 0.44));
                g.fill(new Ellipse2D.Double(s * 0.43, s * 0.43, s * 0.14, s * 0.14));
                break;
            }
            case ADD: {
                g.draw(new Line2D.Double(s * 0.50, s * 0.18, s * 0.50, s * 0.82));
                g.draw(new Line2D.Double(s * 0.18, s * 0.50, s * 0.82, s * 0.50));
                break;
            }
            case COPY: {
                double arc = Math.max(2.5, s * 0.15);
                g.draw(new RoundRectangle2D.Double(s * 0.30, s * 0.30, s * 0.58, s * 0.58, arc, arc));
                Path2D back = new Path2D.Double();
                back.moveTo(s * 0.30, s * 0.68);
                back.lineTo(s * 0.16, s * 0.68);
                back.quadTo(s * 0.10, s * 0.68, s * 0.10, s * 0.60);
                back.lineTo(s * 0.10, s * 0.18);
                back.quadTo(s * 0.10, s * 0.10, s * 0.18, s * 0.10);
                back.lineTo(s * 0.60, s * 0.10);
                back.quadTo(s * 0.68, s * 0.10, s * 0.68, s * 0.18);
                back.lineTo(s * 0.68, s * 0.30);
                g.draw(back);
                break;
            }
            case IMPORT: {
                // Up/into tray arrow
                g.draw(new Line2D.Double(s * 0.50, s * 0.62, s * 0.50, s * 0.12));
                g.draw(new Line2D.Double(s * 0.28, s * 0.34, s * 0.50, s * 0.12));
                g.draw(new Line2D.Double(s * 0.72, s * 0.34, s * 0.50, s * 0.12));
                Path2D tray = new Path2D.Double();
                tray.moveTo(s * 0.12, s * 0.66);
                tray.lineTo(s * 0.12, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.66);
                g.draw(tray);
                break;
            }
            case EXPORT: {
                g.draw(new Line2D.Double(s * 0.50, s * 0.12, s * 0.50, s * 0.66));
                g.draw(new Line2D.Double(s * 0.28, s * 0.44, s * 0.50, s * 0.66));
                g.draw(new Line2D.Double(s * 0.72, s * 0.44, s * 0.50, s * 0.66));
                Path2D tray = new Path2D.Double();
                tray.moveTo(s * 0.12, s * 0.68);
                tray.lineTo(s * 0.12, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.68);
                g.draw(tray);
                break;
            }
            case EDIT: {
                Path2D pen = new Path2D.Double();
                pen.moveTo(s * 0.16, s * 0.84);
                pen.lineTo(s * 0.22, s * 0.58);
                pen.lineTo(s * 0.72, s * 0.10);
                pen.lineTo(s * 0.90, s * 0.28);
                pen.lineTo(s * 0.40, s * 0.78);
                pen.closePath();
                g.draw(pen);
                break;
            }
            case TRASH: {
                g.draw(new Line2D.Double(s * 0.14, s * 0.24, s * 0.86, s * 0.24));
                g.draw(new Line2D.Double(s * 0.36, s * 0.12, s * 0.64, s * 0.12));
                g.draw(new RoundRectangle2D.Double(s * 0.22, s * 0.24, s * 0.56, s * 0.66, 3, 3));
                g.draw(new Line2D.Double(s * 0.41, s * 0.40, s * 0.41, s * 0.74));
                g.draw(new Line2D.Double(s * 0.59, s * 0.40, s * 0.59, s * 0.74));
                break;
            }
            case WARNING: {
                Path2D tri = new Path2D.Double();
                tri.moveTo(s * 0.50, s * 0.08);
                tri.lineTo(s * 0.92, s * 0.86);
                tri.lineTo(s * 0.08, s * 0.86);
                tri.closePath();
                g.draw(tri);
                g.draw(new Line2D.Double(s * 0.50, s * 0.36, s * 0.50, s * 0.60));
                g.fill(new Ellipse2D.Double(s * 0.45, s * 0.70, s * 0.10, s * 0.10));
                break;
            }
            case DANGER: {
                g.draw(new Ellipse2D.Double(s * 0.08, s * 0.08, s * 0.84, s * 0.84));
                g.draw(new Line2D.Double(s * 0.50, s * 0.28, s * 0.50, s * 0.56));
                g.fill(new Ellipse2D.Double(s * 0.45, s * 0.66, s * 0.10, s * 0.10));
                break;
            }
            case LIGHTBULB: {
                g.draw(new Arc2D.Double(s * 0.20, s * 0.08, s * 0.60, s * 0.60, -45, 270, Arc2D.OPEN));
                g.draw(new Line2D.Double(s * 0.36, s * 0.64, s * 0.36, s * 0.76));
                g.draw(new Line2D.Double(s * 0.64, s * 0.64, s * 0.64, s * 0.76));
                g.draw(new Line2D.Double(s * 0.36, s * 0.78, s * 0.64, s * 0.78));
                g.draw(new Line2D.Double(s * 0.40, s * 0.90, s * 0.60, s * 0.90));
                break;
            }
            case FORECAST: {
                g.draw(new Line2D.Double(s * 0.14, s * 0.82, s * 0.86, s * 0.18));
                g.draw(new Line2D.Double(s * 0.52, s * 0.18, s * 0.86, s * 0.18));
                g.draw(new Line2D.Double(s * 0.86, s * 0.18, s * 0.86, s * 0.52));
                break;
            }
            case CALENDAR: {
                g.draw(new RoundRectangle2D.Double(s * 0.10, s * 0.18, s * 0.80, s * 0.72, s * 0.16, s * 0.16));
                g.draw(new Line2D.Double(s * 0.10, s * 0.40, s * 0.90, s * 0.40));
                g.draw(new Line2D.Double(s * 0.32, s * 0.08, s * 0.32, s * 0.24));
                g.draw(new Line2D.Double(s * 0.68, s * 0.08, s * 0.68, s * 0.24));
                break;
            }
            case CHECK: {
                g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(s * 0.16, s * 0.52, s * 0.40, s * 0.76));
                g.draw(new Line2D.Double(s * 0.40, s * 0.76, s * 0.84, s * 0.24));
                break;
            }
            case HEALTH: {
                Path2D ecg = new Path2D.Double();
                ecg.moveTo(s * 0.06, s * 0.54);
                ecg.lineTo(s * 0.28, s * 0.54);
                ecg.lineTo(s * 0.42, s * 0.16);
                ecg.lineTo(s * 0.60, s * 0.86);
                ecg.lineTo(s * 0.74, s * 0.54);
                ecg.lineTo(s * 0.94, s * 0.54);
                g.draw(ecg);
                break;
            }
            case SAVINGS:
            case WALLET: {
                g.draw(new RoundRectangle2D.Double(s * 0.08, s * 0.20, s * 0.84, s * 0.64, s * 0.18, s * 0.18));
                g.draw(new Line2D.Double(s * 0.08, s * 0.40, s * 0.92, s * 0.40));
                g.fill(new Ellipse2D.Double(s * 0.66, s * 0.54, s * 0.12, s * 0.12));
                break;
            }
            case SEARCH: {
                double r = s * 0.34;
                g.draw(new Ellipse2D.Double(s * 0.10, s * 0.10, r * 2, r * 2));
                g.draw(new Line2D.Double(s * 0.66, s * 0.66, s * 0.90, s * 0.90));
                break;
            }
            case EMPTY_DOC: {
                g.draw(new RoundRectangle2D.Double(s * 0.16, s * 0.08, s * 0.68, s * 0.84, s * 0.16, s * 0.16));
                g.draw(new Line2D.Double(s * 0.34, s * 0.36, s * 0.66, s * 0.68));
                g.draw(new Line2D.Double(s * 0.66, s * 0.36, s * 0.34, s * 0.68));
                break;
            }
            case EYE: {
                Path2D eye = new Path2D.Double();
                eye.moveTo(s * 0.06, s * 0.50);
                eye.curveTo(s * 0.28, s * 0.16, s * 0.72, s * 0.16, s * 0.94, s * 0.50);
                eye.curveTo(s * 0.72, s * 0.84, s * 0.28, s * 0.84, s * 0.06, s * 0.50);
                eye.closePath();
                g.draw(eye);
                g.draw(new Ellipse2D.Double(s * 0.37, s * 0.37, s * 0.26, s * 0.26));
                break;
            }
            case EYE_OFF: {
                Path2D eye = new Path2D.Double();
                eye.moveTo(s * 0.06, s * 0.50);
                eye.curveTo(s * 0.28, s * 0.18, s * 0.72, s * 0.18, s * 0.94, s * 0.50);
                eye.curveTo(s * 0.72, s * 0.82, s * 0.28, s * 0.82, s * 0.06, s * 0.50);
                g.draw(eye);
                g.draw(new Ellipse2D.Double(s * 0.38, s * 0.38, s * 0.24, s * 0.24));
                g.draw(new Line2D.Double(s * 0.14, s * 0.86, s * 0.86, s * 0.14));
                break;
            }
            case UPLOAD: {
                g.draw(new Line2D.Double(s * 0.50, s * 0.68, s * 0.50, s * 0.14));
                g.draw(new Line2D.Double(s * 0.26, s * 0.38, s * 0.50, s * 0.14));
                g.draw(new Line2D.Double(s * 0.74, s * 0.38, s * 0.50, s * 0.14));
                Path2D tray = new Path2D.Double();
                tray.moveTo(s * 0.12, s * 0.68);
                tray.lineTo(s * 0.12, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.88);
                tray.lineTo(s * 0.88, s * 0.68);
                g.draw(tray);
                break;
            }
            case GOAL: {
                g.draw(new RoundRectangle2D.Double(s * 0.14, s * 0.24, s * 0.72, s * 0.64, s * 0.22, s * 0.22));
                g.draw(new Line2D.Double(s * 0.36, s * 0.14, s * 0.64, s * 0.14));
                g.draw(new Ellipse2D.Double(s * 0.40, s * 0.44, s * 0.20, s * 0.20));
                break;
            }
            case CARD: {
                g.draw(new RoundRectangle2D.Double(s * 0.08, s * 0.20, s * 0.84, s * 0.60, s * 0.16, s * 0.16));
                g.draw(new Line2D.Double(s * 0.08, s * 0.38, s * 0.92, s * 0.38));
                g.draw(new Line2D.Double(s * 0.22, s * 0.62, s * 0.44, s * 0.62));
                break;
            }
            case SUN: {
                double r = s * 0.22;
                g.draw(new Ellipse2D.Double(s * 0.50 - r, s * 0.50 - r, r * 2, r * 2));
                for (int i = 0; i < 8; i++) {
                    double ang = i * (Math.PI / 4.0);
                    double x1 = s * 0.50 + Math.cos(ang) * (s * 0.32);
                    double y1 = s * 0.50 + Math.sin(ang) * (s * 0.32);
                    double x2 = s * 0.50 + Math.cos(ang) * (s * 0.44);
                    double y2 = s * 0.50 + Math.sin(ang) * (s * 0.44);
                    g.draw(new Line2D.Double(x1, y1, x2, y2));
                }
                break;
            }
            case MOON: {
                Area full = new Area(new Ellipse2D.Double(s * 0.14, s * 0.14, s * 0.72, s * 0.72));
                Area cut = new Area(new Ellipse2D.Double(s * 0.36, s * 0.08, s * 0.64, s * 0.64));
                full.subtract(cut);
                g.setColor(VisualKit.withAlpha(color, 55));
                g.fill(full);
                g.setColor(color);
                g.draw(full);
                break;
            }
            case BELL: {
                Path2D bell = new Path2D.Double();
                bell.moveTo(s * 0.20, s * 0.68);
                bell.curveTo(s * 0.22, s * 0.28, s * 0.32, s * 0.16, s * 0.50, s * 0.16);
                bell.curveTo(s * 0.68, s * 0.16, s * 0.78, s * 0.28, s * 0.80, s * 0.68);
                bell.lineTo(s * 0.88, s * 0.76);
                bell.lineTo(s * 0.12, s * 0.76);
                bell.closePath();
                g.setColor(VisualKit.withAlpha(color, 38));
                g.fill(bell);
                g.setColor(color);
                g.draw(bell);
                g.draw(new Arc2D.Double(s * 0.40, s * 0.76, s * 0.20, s * 0.14, 180, 180, Arc2D.OPEN));
                break;
            }
        }
        g.dispose();
    }
}
