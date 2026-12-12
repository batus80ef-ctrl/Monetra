package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;

/**
 * Apple Health / macOS widget quality circular gauge with soft glow, smooth gradient arc, and needle.
 */
public class HealthScoreGauge extends JPanel {
    private int score = 75;
    private String statusText = "İyi";
    private Color scoreColor = Theme.PRIMARY_BLUE;

    public HealthScoreGauge() {
        setOpaque(false);
        setPreferredSize(new Dimension(210, 165));
        setMinimumSize(new Dimension(160, 140));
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

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Theme.setupAntiAliasing(g);
        Graphics2D g2 = (Graphics2D) g.create();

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

        // 1. Track groove
        g2.setColor(new Color(0x28, 0x35, 0x48, 170));
        g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Arc2D.Double(arcX, arcY, r * 2, r * 2, startAngle, -totalSweep, Arc2D.OPEN));

        // 2. Active arc with subtle Apple Health-style multi-pass glow
        double activeSweep = (score / 100.0) * totalSweep;
        if (activeSweep > 0) {
            Arc2D.Double activeArc = new Arc2D.Double(arcX, arcY, r * 2, r * 2, startAngle, -activeSweep, Arc2D.OPEN);

            // Soft outer glow pass
            g2.setColor(new Color(scoreColor.getRed(), scoreColor.getGreen(), scoreColor.getBlue(), 42));
            g2.setStroke(new BasicStroke(strokeWidth + 7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(activeArc);

            // Crisp gradient arc
            GradientPaint arcGrad = new GradientPaint(
                    arcX, cy, scoreColor.darker(),
                    arcX + r * 2, cy, scoreColor.brighter()
            );
            g2.setPaint(arcGrad);
            g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(activeArc);
        }

        // 3. Subtle tick marks (0, 25, 50, 75, 100)
        g2.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int t = 0; t <= 4; t++) {
            double frac = t / 4.0;
            double deg = startAngle - frac * totalSweep;
            double rad = Math.toRadians(deg);
            int x1 = cx + (int) Math.round(Math.cos(rad) * (r - 13));
            int y1 = cy - (int) Math.round(Math.sin(rad) * (r - 13));
            int x2 = cx + (int) Math.round(Math.cos(rad) * (r - 17));
            int y2 = cy - (int) Math.round(Math.sin(rad) * (r - 17));
            g2.setColor(new Color(148, 163, 184, 120));
            g2.drawLine(x1, y1, x2, y2);
        }

        // 4. Sleek Needle (İbre)
        double needleDeg = startAngle - activeSweep;
        double needleRad = Math.toRadians(needleDeg);
        double perpRad = needleRad + Math.PI / 2.0;

        double tipLen = r - 16;
        double baseOffset = 3.5;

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

        g2.setColor(new Color(scoreColor.getRed(), scoreColor.getGreen(), scoreColor.getBlue(), 220));
        g2.fill(needle);

        // Pivot hub
        g2.setColor(Theme.CARD_BG);
        g2.fillOval(cx - 9, cy - 9, 18, 18);
        g2.setColor(scoreColor);
        g2.setStroke(new BasicStroke(2.0f));
        g2.drawOval(cx - 9, cy - 9, 18, 18);

        // 5. Numeric Score & Pill Status Badge
        g2.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 28));
        g2.setColor(Theme.TEXT_PRIMARY);
        FontMetrics fmScore = g2.getFontMetrics();
        String scoreStr = String.valueOf(score);
        g2.drawString(scoreStr, cx - fmScore.stringWidth(scoreStr) / 2, cy + 33);

        // Pill badge for status text
        g2.setFont(Theme.FONT_SMALL_BOLD);
        FontMetrics fmStatus = g2.getFontMetrics();
        String badgeStr = statusText + " • " + score + "/100";
        int pillW = fmStatus.stringWidth(badgeStr) + 18;
        int pillH = 22;
        int pillX = cx - pillW / 2;
        int pillY = cy + 40;

        g2.setColor(new Color(scoreColor.getRed(), scoreColor.getGreen(), scoreColor.getBlue(), 34));
        g2.fillRoundRect(pillX, pillY, pillW, pillH, pillH, pillH);
        g2.setColor(new Color(scoreColor.getRed(), scoreColor.getGreen(), scoreColor.getBlue(), 130));
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(pillX, pillY, pillW - 1, pillH - 1, pillH, pillH);

        g2.setColor(scoreColor);
        g2.drawString(badgeStr, cx - fmStatus.stringWidth(badgeStr) / 2, pillY + 15);

        g2.dispose();
    }
}
