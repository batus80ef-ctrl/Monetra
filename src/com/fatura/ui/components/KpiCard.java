package com.fatura.ui.components;

import com.fatura.model.Category;
import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.DoubleFunction;

/**
 * macOS Glass KPI Card featuring:
 * - 60 FPS easeOutCubic animated KPI counters & progress bars
 * - Top-right 28x28 translucent category/status vector icon badge
 * - Bold KPI figure + subtitle
 * - CubicCurve2D Mini-Sparkline with area gradient & glowing endpoint OR glowing multi-stop progress capsule with 80% tick
 */
public class KpiCard extends ModernCard {
    private final JLabel lblTitle;
    private final JLabel lblValue;
    private final JLabel lblSubtitle;
    private final JLabel lblDiffPill;
    private Color diffPillColor = Theme.ACCENT_GREEN;
    private final JPanel badgeSlot;
    private final JPanel bottomPanel;
    private Color accentColor = Theme.PRIMARY_BLUE;
    private VectorIcon.Type iconType = VectorIcon.Type.WALLET;
    private Category badgeCategory = null;
    private Double progressValue = null;
    private double displayProgress = 0.0;
    private double[] sparklineData = null;
    private Color sparklineColor = Theme.PRIMARY_BLUE;

    private javax.swing.Timer valueAnimTimer;
    private javax.swing.Timer progressAnimTimer;
    private Double lastNumericValue = null;

    public KpiCard(String title, String initialValue, String subtitle, Color accentColor) {
        this(title, initialValue, subtitle, accentColor, VectorIcon.Type.WALLET);
    }

    public KpiCard(String title, String initialValue, String subtitle, Color accentColor, VectorIcon.Type iconType) {
        super(12);
        this.accentColor = accentColor != null ? accentColor : Theme.PRIMARY_BLUE;
        this.iconType = iconType != null ? iconType : VectorIcon.Type.WALLET;

        setBorder(BorderFactory.createEmptyBorder(12, 16, 10, 16));
        setCornerRadius(16);
        setHoverEnabled(true);
        setBottomGlowColor(this.accentColor);
        setLayout(new BorderLayout(0, 4));
        setMinimumSize(new Dimension(0, 136));

        // Top row: Left title + Right 28x28 rounded vector icon badge
        JPanel topRow = new JPanel(new BorderLayout(8, 0));
        topRow.setOpaque(false);

        lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_BODY_BOLD);
        lblTitle.setForeground(Theme.TEXT_SECONDARY);
        topRow.add(lblTitle, BorderLayout.WEST);

        badgeSlot = new JPanel(new BorderLayout());
        badgeSlot.setOpaque(false);
        badgeSlot.setPreferredSize(new Dimension(28, 28));
        rebuildBadge();
        topRow.add(badgeSlot, BorderLayout.EAST);

        add(topRow, BorderLayout.NORTH);

        // Center: Big KPI value + concise subtitle
        JPanel centerStack = new JPanel();
        centerStack.setOpaque(false);
        centerStack.setLayout(new BoxLayout(centerStack, BoxLayout.Y_AXIS));

        lblValue = new JLabel(initialValue) {
            @Override
            protected void paintComponent(Graphics g) {
                if (Theme.isPrivacyMode() && getText() != null && getText().contains("•")) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    VisualKit.applyQualityHints(g2);
                    g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, Theme.isLightMode() ? 22 : 34));
                    g2.fillRoundRect(0, 2, Math.min(getWidth(), 132), getHeight() - 4, 12, 12);
                    g2.setColor(VisualKit.withAlpha(Theme.PRIMARY_BLUE, 115));
                    g2.drawRoundRect(0, 2, Math.min(getWidth(), 132) - 1, getHeight() - 5, 12, 12);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        lblValue.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 22));
        lblValue.setForeground(Theme.TEXT_PRIMARY);
        lblValue.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblSubtitle = new JLabel(subtitle);
        lblSubtitle.setFont(Theme.FONT_SMALL);
        lblSubtitle.setForeground(Theme.TEXT_MUTED);

        lblDiffPill = new JLabel("") {
            @Override
            protected void paintComponent(Graphics g) {
                String t = getText();
                if (t == null || t.trim().isEmpty()) return;
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);
                g2.setColor(VisualKit.withAlpha(diffPillColor, Theme.isLightMode() ? 24 : 36));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                g2.setColor(VisualKit.withAlpha(diffPillColor, 130));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 9, 9);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lblDiffPill.setFont(new Font(Theme.FONT_FAMILY, Font.BOLD, 10));
        lblDiffPill.setForeground(Theme.ACCENT_GREEN);
        lblDiffPill.setOpaque(false);
        lblDiffPill.setBorder(BorderFactory.createEmptyBorder(1, 6, 1, 6));
        lblDiffPill.setVisible(false);

        JPanel subDiffRow = new JPanel(new BorderLayout(6, 0));
        subDiffRow.setOpaque(false);
        subDiffRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        subDiffRow.add(lblSubtitle, BorderLayout.CENTER);
        subDiffRow.add(lblDiffPill, BorderLayout.EAST);

        centerStack.add(lblValue);
        centerStack.add(Box.createVerticalStrut(1));
        centerStack.add(subDiffRow);
        add(centerStack, BorderLayout.CENTER);

        // Bottom: Mini-Sparkline or Glowing Capsule Progress Bar
        bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setOpaque(false);
        bottomPanel.setPreferredSize(new Dimension(0, 22));
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void rebuildBadge() {
        badgeSlot.removeAll();
        if (badgeCategory != null) {
            badgeSlot.add(VectorIcons.createCategoryBadge(badgeCategory, 28), BorderLayout.CENTER);
        } else {
            badgeSlot.add(VectorIcons.createAccentBadge(iconType, accentColor, 28), BorderLayout.CENTER);
        }
        badgeSlot.revalidate();
        badgeSlot.repaint();
    }

    public void setIconType(VectorIcon.Type type) {
        this.badgeCategory = null;
        this.iconType = type;
        rebuildBadge();
    }

    public void setCategoryBadge(Category category) {
        this.badgeCategory = category;
        if (category != null) {
            setBottomGlowColor(category.getColor());
        }
        rebuildBadge();
    }

    public void setValue(String value) {
        if (valueAnimTimer != null && valueAnimTimer.isRunning()) {
            valueAnimTimer.stop();
        }
        lblValue.setText(value);
        repaint();
    }

    public void setAnimatedCurrency(double targetAmount) {
        setAnimatedNumericValue(targetAmount, Theme::displayCurrency);
    }

    public void setAnimatedPercent(double targetPct) {
        setAnimatedNumericValue(targetPct, Theme::formatPercent);
    }

    public void setAnimatedCount(int targetCount, String suffix) {
        setAnimatedNumericValue(targetCount, v -> Math.round(v) + (suffix != null ? suffix : ""));
    }

    public void setAnimatedNumericValue(double target, DoubleFunction<String> formatter) {
        if (formatter == null) return;
        double start = (lastNumericValue != null) ? lastNumericValue : 0.0;
        lastNumericValue = target;

        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("monetra.testMode")
                || Theme.isPrivacyMode() || Math.abs(target - start) < 0.01) {
            if (valueAnimTimer != null && valueAnimTimer.isRunning()) valueAnimTimer.stop();
            lblValue.setText(formatter.apply(target));
            repaint();
            return;
        }
        if (valueAnimTimer != null && valueAnimTimer.isRunning()) {
            valueAnimTimer.stop();
        }
        valueAnimTimer = VisualKit.animateEaseOutCubic(420, p -> {
            double cur = start + (target - start) * p;
            lblValue.setText(formatter.apply(cur));
        }, () -> {
            lblValue.setText(formatter.apply(target));
            repaint();
        });
    }

    public void setSubtitle(String subtitle) {
        lblSubtitle.setText(subtitle);
        repaint();
    }

    public void setDiffBadge(String diffText, Color accent) {
        if (diffText == null || diffText.trim().isEmpty()) {
            lblDiffPill.setText("");
            lblDiffPill.setVisible(false);
        } else {
            this.diffPillColor = (accent != null) ? accent : Theme.PRIMARY_BLUE;
            lblDiffPill.setText(diffText);
            lblDiffPill.setForeground(this.diffPillColor);
            lblDiffPill.setVisible(true);
        }
        revalidate();
        repaint();
    }

    public void setSparkline(double[] points, Color lineColor) {
        this.sparklineData = points;
        this.sparklineColor = (lineColor != null) ? lineColor : accentColor;
        this.progressValue = null;

        bottomPanel.removeAll();
        bottomPanel.setPreferredSize(new Dimension(0, 22));
        bottomPanel.add(new SparklineCanvas(), BorderLayout.CENTER);
        bottomPanel.revalidate();
        repaint();
    }

    public void setProgress(Double progressPercentage, Color barColor) {
        double prevProg = (this.progressValue != null) ? this.displayProgress : 0.0;
        this.progressValue = progressPercentage;
        this.sparklineData = null;

        bottomPanel.removeAll();
        bottomPanel.setPreferredSize(new Dimension(0, 18));

        JPanel progressBar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                if (progressValue == null) return;
                Graphics2D g2 = (Graphics2D) g.create();
                VisualKit.applyQualityHints(g2);

                int w = getWidth();
                int h = 8;
                int y = (getHeight() - h) / 2;
                int arc = h;

                if (w <= 8) {
                    g2.dispose();
                    return;
                }

                // Inner-shadowed track
                RoundRectangle2D trackShape = new RoundRectangle2D.Double(0, y, w, h, arc, arc);
                g2.setColor(Theme.TRACK_BG);
                g2.fill(trackShape);
                g2.setColor(Theme.TRACK_BORDER);
                g2.setStroke(new BasicStroke(1.0f));
                g2.draw(new RoundRectangle2D.Double(0.5, y + 0.5, w - 1, h - 1, arc, arc));

                double clamped = Math.min(Math.max(displayProgress, 0.0), 100.0);
                int fillW = (int) Math.round((clamped / 100.0) * w);

                if (fillW > 2) {
                    // Subtle glow under bar
                    Color glowColor = (barColor != null) ? barColor
                            : (clamped >= 100 ? Theme.ACCENT_DANGER : (clamped >= 80 ? Theme.ACCENT_WARNING : Theme.ACCENT_GREEN));
                    g2.setColor(VisualKit.withAlpha(glowColor, 55));
                    g2.fillRoundRect(0, y - 2, fillW, h + 4, arc + 4, arc + 4);

                    // Glowing multi-stop capsule (#10B981 -> #F59E0B -> #EF4444)
                    Shape oldClip = g2.getClip();
                    g2.clip(new RoundRectangle2D.Double(0, y, fillW, h, arc, arc));
                    LinearGradientPaint multiStop = new LinearGradientPaint(
                            0f, y, Math.max(w, 10f), y,
                            new float[]{0.0f, 0.72f, 1.0f},
                            new Color[]{Theme.ACCENT_GREEN, Theme.ACCENT_WARNING, Theme.ACCENT_DANGER}
                    );
                    g2.setPaint(multiStop);
                    g2.fillRect(0, y, fillW, h);

                    // Subtle top glass sheen inside capsule
                    g2.setColor(new Color(255, 255, 255, 70));
                    g2.fillRect(1, y + 1, Math.max(0, fillW - 2), 2);
                    g2.setClip(oldClip);
                }

                // 80% warning threshold notch
                int x80 = (int) Math.round(w * 0.80);
                g2.setColor(Theme.isLightMode() ? new Color(15, 23, 42, 175) : new Color(248, 250, 252, 200));
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.drawLine(x80, y - 2, x80, y + h + 2);

                g2.dispose();
            }
        };
        progressBar.setOpaque(false);
        bottomPanel.add(progressBar, BorderLayout.CENTER);
        bottomPanel.revalidate();

        double targetProg = (progressPercentage != null) ? progressPercentage : 0.0;
        if (progressAnimTimer != null && progressAnimTimer.isRunning()) {
            progressAnimTimer.stop();
        }
        if (GraphicsEnvironment.isHeadless() || Boolean.getBoolean("monetra.testMode")
                || Math.abs(targetProg - prevProg) < 0.1) {
            this.displayProgress = targetProg;
            repaint();
        } else {
            this.displayProgress = prevProg;
            progressAnimTimer = VisualKit.animateEaseOutCubic(420, p -> {
                displayProgress = prevProg + (targetProg - prevProg) * p;
                progressBar.repaint();
            }, () -> {
                displayProgress = targetProg;
                progressBar.repaint();
            });
        }
    }

    private class SparklineCanvas extends JComponent {
        SparklineCanvas() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (sparklineData == null || sparklineData.length < 2) return;
            Graphics2D g2 = (Graphics2D) g.create();
            VisualKit.applyQualityHints(g2);

            int w = getWidth();
            int h = getHeight();
            if (w < 20 || h < 12) {
                g2.dispose();
                return;
            }

            double min = Double.MAX_VALUE;
            double max = -Double.MAX_VALUE;
            for (double v : sparklineData) {
                min = Math.min(min, v);
                max = Math.max(max, v);
            }
            double span = max - min;
            if (span < 1e-6) span = Math.max(1.0, max);

            int padX = 4;
            int padTop = 4;
            int padBot = 3;
            double plotW = w - padX * 2.0 - 4.0;
            double plotH = h - padTop - padBot;

            int n = sparklineData.length;
            double[] xs = new double[n];
            double[] ys = new double[n];
            for (int i = 0; i < n; i++) {
                xs[i] = padX + (plotW * i) / (n - 1);
                double norm = (max - min < 1e-6) ? 0.5 : (sparklineData[i] - min) / span;
                ys[i] = padTop + plotH * (1.0 - norm);
            }

            Path2D linePath = new Path2D.Double();
            Path2D areaPath = new Path2D.Double();
            linePath.moveTo(xs[0], ys[0]);
            areaPath.moveTo(xs[0], h - 1);
            areaPath.lineTo(xs[0], ys[0]);

            for (int i = 0; i < n - 1; i++) {
                double cx = (xs[i] + xs[i + 1]) / 2.0;
                CubicCurve2D seg = new CubicCurve2D.Double(xs[i], ys[i], cx, ys[i], cx, ys[i + 1], xs[i + 1], ys[i + 1]);
                linePath.append(seg, true);
                areaPath.curveTo(cx, ys[i], cx, ys[i + 1], xs[i + 1], ys[i + 1]);
            }

            areaPath.lineTo(xs[n - 1], h - 1);
            areaPath.closePath();

            // Luminous gradient area fill beneath sparkline
            g2.setPaint(new GradientPaint(
                    0, padTop, VisualKit.withAlpha(sparklineColor, Theme.isLightMode() ? 64 : 88),
                    0, h, VisualKit.withAlpha(sparklineColor, 0)
            ));
            g2.fill(areaPath);

            // Soft outer neon glow pass along sparkline curve
            g2.setColor(VisualKit.withAlpha(sparklineColor, Theme.isLightMode() ? 42 : 68));
            g2.setStroke(new BasicStroke(5.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(linePath);

            // Crisp luminous sparkline curve
            g2.setPaint(new GradientPaint(
                    (float) xs[0], 0f, VisualKit.interpolate(sparklineColor, Color.WHITE, 0.25),
                    (float) xs[n - 1], 0f, sparklineColor
            ));
            g2.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(linePath);

            // Glowing accent dot at final point
            double lastX = xs[n - 1];
            double lastY = ys[n - 1];
            g2.setColor(VisualKit.withAlpha(sparklineColor, 85));
            g2.fill(new Ellipse2D.Double(lastX - 5, lastY - 5, 10, 10));
            g2.setColor(sparklineColor);
            g2.fill(new Ellipse2D.Double(lastX - 2.6, lastY - 2.6, 5.2, 5.2));
            g2.setColor(Color.WHITE);
            g2.fill(new Ellipse2D.Double(lastX - 1.1, lastY - 1.1, 2.2, 2.2));

            g2.dispose();
        }
    }
}
