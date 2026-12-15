package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

/**
 * Apple Health / macOS widget quality circular gauge:
 * - Multi-stop segment interpolation (#EF4444 -> #F59E0B -> #10B981) inside dark glass groove
 * - Radial scale tick marks every 5 units (0..100)
 * - Soft ambient center glow in active score color + metallic pivot ring + needle
 */
public class HealthScoreGauge extends JPanel {
    private int score = 75;
    private String statusText = "İyi";
    private Color scoreColor = Theme.PRIMARY_BLUE;

    public HealthScoreGauge() {
        setOpaque(false);
        setPreferredSize(new Dimension(210, 170));
        setMinimumSize(new Dimension(160, 145));
    }

    public void setScore(int score, String statusText, Color scoreColor) {
        this.score = Math.max(0, Math.min(100, score));
        this.statusText = (statusText != null) ? statusText : "";
        this.scoreColor = (scoreColor != null) ? scoreColor : Theme.PRIMARY_BLUE;
        repaint();
    }

    public int getScore() {
        return score;
    }

    private Color colorForFraction(double t) {
        if (t <= 0.5) {
            return VisualKit.interpolate(Theme.ACCENT_DANGER, Theme.ACCENT_WARNING, t / 0.5);
        }
        return VisualKit.interpolate(Theme.ACCENT_WARNING, Theme.ACCENT_GREEN, (t - 0.5) / 0.5);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        VisualKit.applyQualityHints(g2);

        int w = getWidth();
        int h = getHeight();

        int size = Math.min(w - 24, (int) (h * 1.12) - 20);
        if (size < 60) {
            g2.dispose();
            return;
        }

        int cx = w / 2;
        int cy = (int) (h * 0.54);
        int r = size / 2;
        int strokeWidth = 11;

        int arcX = cx - r;
        int arcY = cy - r;

        double startAngle = 200.0;
        double totalSweep = 220.0;

        // Soft ambient center glow tinted with active score color
        RadialGradientPaint centerGlow = new RadialGradientPaint(
                new Point2D.Float(cx, cy),
                Math.max(20f, r * 0.95f),
                new float[]{0.0f, 0.55f, 1.0f},
                new Color[]{
                        VisualKit.withAlpha(scoreColor, 38),
                        VisualKit.withAlpha(scoreColor, 14),
                        VisualKit.withAlpha(scoreColor, 0)
                }
        );
        g2.setPaint(centerGlow);
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);

        // 1. Inner-shadowed channel groove
        g2.setColor(VisualKit.withAlpha(Theme.TRACK_BG, 235));
        g2.setStroke(new BasicStroke(strokeWidth + 3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Double(arcX, arcY, r * 2, r * 2, startAngle, -totalSweep, Arc2D.OPEN));

        g2.setColor(VisualKit.withAlpha(Theme.TRACK_BORDER, 220));
        g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Double(arcX, arcY, r * 2, r * 2, startAngle, -totalSweep, Arc2D.OPEN));

        // 2. Smooth multi-stop segment interpolation (#EF4444 -> #F59E0B -> #10B981)
        double activeRatio = score / 100.0;
        double activeSweep = activeRatio * totalSweep;

        if (activeSweep > 0.5) {
            int segments = Math.max(16, (int) Math.round(activeRatio * 88));
            double segSweep = activeSweep / segments;

            // Soft outer glow pass along active arc
            g2.setColor(VisualKit.withAlpha(scoreColor, 38));
            g2.setStroke(new BasicStroke(strokeWidth + 8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Arc2D.Double(arcX, arcY, r * 2, r * 2, startAngle, -activeSweep, Arc2D.OPEN));

            g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < segments; i++) {
                double t = ((i + 0.5) / segments) * activeRatio;
                g2.setColor(colorForFraction(t));
                double aStart = startAngle - i * segSweep;
                // Slight overlap (+0.35 deg) prevents anti-aliasing seams between segments
                g2.draw(new Arc2D.Double(arcX, arcY, r * 2, r * 2, aStart, -(segSweep + 0.35), Arc2D.OPEN));
            }
        }

        // 3. Radial scale tick marks every 5 units (0, 5, 10, ..., 100)
        for (int u = 0; u <= 100; u += 5) {
            boolean isMajor = (u % 25 == 0);
            double frac = u / 100.0;
            double deg = startAngle - frac * totalSweep;
            double rad = Math.toRadians(deg);

            int outerR = r - 11;
            int innerR = isMajor ? r - 17 : r - 14;
            int x1 = cx + (int) Math.round(Math.cos(rad) * outerR);
            int y1 = cy - (int) Math.round(Math.sin(rad) * outerR);
            int x2 = cx + (int) Math.round(Math.cos(rad) * innerR);
            int y2 = cy - (int) Math.round(Math.sin(rad) * innerR);

            g2.setStroke(new BasicStroke(isMajor ? 1.5f : 1.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Color tickMaj = Theme.isLightMode() ? new Color(71, 85, 105, 165) : new Color(203, 213, 225, 165);
            Color tickMin = Theme.isLightMode() ? new Color(100, 116, 139, 100) : new Color(148, 163, 184, 95);
            g2.setColor(isMajor ? tickMaj : tickMin);
            g2.drawLine(x1, y1, x2, y2);
        }

        // 4. Sleek Needle + Metallic Ring Pivot Hub
        double needleDeg = startAngle - activeSweep;
        double needleRad = Math.toRadians(needleDeg);
        double perpRad = needleRad + Math.PI / 2.0;

        double tipLen = r - 16;
        double baseOffset = 3.4;

        double tipX = cx + Math.cos(needleRad) * tipLen;
        double tipY = cy - Math.sin(needleRad) * tipLen;
        double leftX = cx + Math.cos(perpRad) * baseOffset;
        double leftY = cy - Math.sin(perpRad) * baseOffset;
        double rightX = cx - Math.cos(perpRad) * baseOffset;
        double rightY = cy + Math.sin(perpRad) * baseOffset;

        Path2D needle = new Path2D.Double();
        needle.moveTo(leftX, leftY);
        needle.lineTo(tipX, tipY);
        needle.lineTo(rightX, rightY);
        needle.closePath();

        g2.setColor(VisualKit.withAlpha(scoreColor, 230));
        g2.fill(needle);

        // Metallic outer hub ring + core + bright pin
        g2.setPaint(new GradientPaint(cx - 9, cy - 9, new Color(0xE2, 0xE8, 0xF0), cx + 9, cy + 9, new Color(0x64, 0x74, 0x8B)));
        g2.fillOval(cx - 9, cy - 9, 18, 18);
        g2.setColor(Theme.CARD_BG);
        g2.fillOval(cx - 6, cy - 6, 12, 12);
        g2.setColor(scoreColor);
        g2.fillOval(cx - 3, cy - 3, 6, 6);

        // 5. Numeric Score & Pill Status Badge
        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 28));
        g2.setColor(Theme.TEXT_PRIMARY);
        FontMetrics fmScore = g2.getFontMetrics();
        String scoreStr = String.valueOf(score);
        g2.drawString(scoreStr, cx - fmScore.stringWidth(scoreStr) / 2, cy + 33);

        g2.setFont(Theme.FONT_SMALL_BOLD);
        FontMetrics fmStatus = g2.getFontMetrics();
        String badgeStr = statusText + " • " + score + "/100";
        int pillW = fmStatus.stringWidth(badgeStr) + 18;
        int pillH = 22;
        int pillX = cx - pillW / 2;
        int pillY = cy + 40;

        g2.setColor(VisualKit.withAlpha(scoreColor, 34));
        g2.fillRoundRect(pillX, pillY, pillW, pillH, pillH, pillH);
        g2.setColor(VisualKit.withAlpha(scoreColor, 140));
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(pillX, pillY, pillW - 1, pillH - 1, pillH, pillH);

        g2.setColor(scoreColor);
        g2.drawString(badgeStr, cx - fmStatus.stringWidth(badgeStr) / 2, pillY + 15);

        g2.dispose();
    }
}
