package com.fatura.ui.components;

import com.fatura.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.util.function.DoubleConsumer;

/**
 * Shared macOS Sonoma / Sequoia Graphics2D rendering utilities:
 * HiDPI quality hints, ambient radial lighting canvas, color helpers,
 * and self-terminating easeOutCubic animations.
 */
public final class VisualKit {
    private VisualKit() {}

    /**
     * Applies crisp HiDPI / LCD text & stroke rendering hints for 100%, 125%, 150%+ scaling.
     */
    public static void applyQualityHints(Graphics2D g2) {
        if (g2 == null) return;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    /**
     * Paints the macOS dark ambient depth background with subtle sky-blue (top-left)
     * and indigo (bottom-right) radial glows.
     */
    public static void paintAmbientBackground(Graphics2D g2, int w, int h) {
        if (w <= 0 || h <= 0) return;
        Graphics2D g = (Graphics2D) g2.create();
        applyQualityHints(g);

        boolean light = Theme.isLightMode();

        // Rich multi-stop diagonal canvas gradient
        Color[] stops = light
                ? new Color[]{new Color(0xF1, 0xF5, 0xF9), new Color(0xF8, 0xFA, 0xFC), new Color(0xE2, 0xE8, 0xF0)}
                : new Color[]{new Color(0x0B, 0x12, 0x21), new Color(0x0F, 0x1B, 0x33), new Color(0x09, 0x0E, 0x1A)};
        LinearGradientPaint bgGrad = new LinearGradientPaint(
                0f, 0f, Math.max(1f, w), Math.max(1f, h),
                new float[]{0.0f, 0.50f, 1.0f},
                stops
        );
        g.setPaint(bgGrad);
        g.fillRect(0, 0, w, h);

        // Luminous ambient atmospheric orbs behind translucent frosted glass cards
        float r1 = Math.max(w, h) * 0.58f;
        Color c1 = light ? new Color(37, 99, 235, 24) : new Color(0, 210, 255, 26);
        RadialGradientPaint rg1 = new RadialGradientPaint(
                new Point2D.Float(w * 0.16f, h * 0.12f),
                Math.max(80f, r1),
                new float[]{0.0f, 0.55f, 1.0f},
                new Color[]{c1, withAlpha(c1, light ? 8 : 9), withAlpha(c1, 0)}
        );
        g.setPaint(rg1);
        g.fillRect(0, 0, w, h);

        float r2 = Math.max(w, h) * 0.60f;
        Color c2 = light ? new Color(6, 182, 212, 22) : new Color(99, 102, 241, 24);
        RadialGradientPaint rg2 = new RadialGradientPaint(
                new Point2D.Float(w * 0.85f, h * 0.82f),
                Math.max(80f, r2),
                new float[]{0.0f, 0.55f, 1.0f},
                new Color[]{c2, withAlpha(c2, light ? 7 : 8), withAlpha(c2, 0)}
        );
        g.setPaint(rg2);
        g.fillRect(0, 0, w, h);

        float r3 = Math.max(w, h) * 0.45f;
        Color c3 = light ? new Color(139, 92, 246, 14) : new Color(16, 185, 129, 15);
        RadialGradientPaint rg3 = new RadialGradientPaint(
                new Point2D.Float(w * 0.54f, h * 0.42f),
                Math.max(80f, r3),
                new float[]{0.0f, 1.0f},
                new Color[]{c3, withAlpha(c3, 0)}
        );
        g.setPaint(rg3);
        g.fillRect(0, 0, w, h);

        g.dispose();
    }

    public static Color withAlpha(Color c, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    public static Color interpolate(Color a, Color b, double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        int r = (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * clamped);
        int g = (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * clamped);
        int bl = (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * clamped);
        int al = (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * clamped);
        return new Color(r, g, bl, al);
    }

    public static double easeOutCubic(double t) {
        double inv = 1.0 - Math.max(0.0, Math.min(1.0, t));
        return 1.0 - (inv * inv * inv);
    }

    /**
     * Starts a 60fps easeOutCubic Swing Timer that guarantees stop() at progress >= 1.0.
     * Caller can keep the returned Timer to stop an older animation if needed.
     */
    public static Timer animateEaseOutCubic(int durationMs, DoubleConsumer onProgress, Runnable onComplete) {
        final long startNanos = System.nanoTime();
        final double durationNanos = Math.max(16, durationMs) * 1_000_000.0;

        Timer timer = new Timer(16, null);
        timer.addActionListener(e -> {
            double raw = Math.min(1.0, (System.nanoTime() - startNanos) / durationNanos);
            double eased = easeOutCubic(raw);
            if (onProgress != null) {
                onProgress.accept(eased);
            }
            if (raw >= 1.0) {
                timer.stop();
                if (onComplete != null) {
                    onComplete.run();
                }
            }
        });
        timer.setCoalesce(true);
        timer.start();
        return timer;
    }
}
