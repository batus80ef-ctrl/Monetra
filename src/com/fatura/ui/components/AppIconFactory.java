package com.fatura.ui.components;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Generates macOS-quality multi-DPI Monetra squircle icons using pure Java 2D Graphics
 * and exports a multi-frame Windows .ico file (16, 32, 48, 256 PNG layers).
 */
public final class AppIconFactory {
    private static final Color GRAD_START = new Color(0x09, 0x11, 0x24); // Deep Midnight Navy #091124
    private static final Color GRAD_MID   = new Color(0x1E, 0x40, 0xAF); // Sapphire Blue #1E40AF
    private static final Color GRAD_END   = new Color(0x06, 0xB6, 0xD4); // Cyan Ocean #06B6D4
    private static final Color PLATINUM   = new Color(0xF8, 0xFA, 0xFC); // Platinum White
    private static final Color EMERALD    = new Color(0x10, 0xB9, 0x81); // Emerald Trend #10B981

    private AppIconFactory() {}

    public static BufferedImage createAppIcon(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

        double pad = Math.max(1.0, size * 0.04);
        double s = size - pad * 2.0;
        // Corner radius = 22% of size -> arc diameter = 44% of size
        double arc = s * 0.44;

        RoundRectangle2D squircle = new RoundRectangle2D.Double(pad, pad, s, s, arc, arc);

        // 1. Diagonal macOS Gradient Fill
        LinearGradientPaint bgPaint = new LinearGradientPaint(
                new Point2D.Double(pad, pad),
                new Point2D.Double(pad + s, pad + s),
                new float[]{0.0f, 0.52f, 1.0f},
                new Color[]{GRAD_START, GRAD_MID, GRAD_END}
        );
        g2.setPaint(bgPaint);
        g2.fill(squircle);

        // 2. Soft inner glow & depth clipped inside squircle
        Shape oldClip = g2.getClip();
        g2.setClip(squircle);

        // Top ambient glass sheen
        RadialGradientPaint topSheen = new RadialGradientPaint(
                new Point2D.Double(pad + s * 0.35, pad + s * 0.12),
                (float) (s * 0.75),
                new float[]{0.0f, 1.0f},
                new Color[]{new Color(255, 255, 255, 58), new Color(255, 255, 255, 0)}
        );
        g2.setPaint(topSheen);
        g2.fill(squircle);

        // Soft bottom-right inner shadow depth (strictly inside squircle)
        g2.setColor(new Color(0, 0, 0, 55));
        g2.setStroke(new BasicStroke((float) Math.max(1.2, size * 0.025)));
        g2.draw(new RoundRectangle2D.Double(pad + 1.0, pad + 1.0, s - 2.0, s - 2.0, arc, arc));

        // Top-edge thin glass highlight line (rgba(255,255,255,0.28))
        g2.setColor(new Color(255, 255, 255, 72));
        g2.setStroke(new BasicStroke((float) Math.max(1.0, size * 0.016)));
        g2.draw(new RoundRectangle2D.Double(pad + 1.0, pad + 1.5, s - 2.0, s - 2.0, arc, arc));

        g2.setClip(oldClip);

        // 3. Center Emblem: Geometric 'M' monogram + crisp '₺' accent + bottom-right emerald trend
        double u = s / 100.0; // normalized 0..100 coordinate unit inside squircle
        g2.translate(pad, pad);

        // Geometric M path (balanced with clean gap from ₺ and trend)
        double mStroke = Math.max(1.8, 8.8 * u);
        g2.setColor(PLATINUM);
        g2.setStroke(new BasicStroke((float) mStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        Path2D mPath = new Path2D.Double();
        mPath.moveTo(20 * u, 69 * u);
        mPath.lineTo(20 * u, 31 * u);
        mPath.lineTo(42 * u, 55 * u);
        mPath.lineTo(64 * u, 31 * u);
        mPath.lineTo(64 * u, 56 * u);
        g2.draw(mPath);

        // Crisp '₺' accent cleanly spaced at top-right of M
        double tlStroke = Math.max(1.2, 4.0 * u);
        g2.setStroke(new BasicStroke((float) tlStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(0xBA, 0xE6, 0xFD));
        Path2D tlStem = new Path2D.Double();
        tlStem.moveTo(78 * u, 19 * u);
        tlStem.lineTo(78 * u, 41 * u);
        tlStem.quadTo(86 * u, 40 * u, 87 * u, 33 * u);
        g2.draw(tlStem);
        g2.setStroke(new BasicStroke((float) Math.max(1.0, 2.8 * u), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(72 * u, 27 * u, 84 * u, 23 * u));
        g2.draw(new Line2D.Double(72 * u, 33 * u, 84 * u, 29 * u));

        // Bottom-right emerald green (#10B981) rising financial trend accent
        double trendStroke = Math.max(1.3, 4.8 * u);
        g2.setColor(EMERALD);
        g2.setStroke(new BasicStroke((float) trendStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        Path2D trend = new Path2D.Double();
        trend.moveTo(56 * u, 79 * u);
        trend.lineTo(66 * u, 71 * u);
        trend.lineTo(73 * u, 75 * u);
        trend.lineTo(85 * u, 62 * u);
        g2.draw(trend);

        // Arrow head on trend
        Path2D arrow = new Path2D.Double();
        arrow.moveTo(78 * u, 62 * u);
        arrow.lineTo(85 * u, 62 * u);
        arrow.lineTo(85 * u, 69 * u);
        g2.draw(arrow);

        g2.dispose();
        return img;
    }

    public static List<Image> createWindowIcons() {
        List<Integer> sizes = Arrays.asList(16, 24, 32, 48, 64, 128, 256);
        List<Image> icons = new ArrayList<>(sizes.size());
        for (int size : sizes) {
            icons.add(createAppIcon(size));
        }
        return icons;
    }

    /**
     * Exports a multi-resolution Windows .ico file containing 16, 32, 48, and 256px PNG frames.
     */
    public static void exportMultiSizeIco(File targetIco) throws IOException {
        int[] sizes = {16, 32, 48, 256};
        List<byte[]> pngFrames = new ArrayList<>(sizes.length);

        for (int size : sizes) {
            BufferedImage img = createAppIcon(size);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(img, "PNG", baos);
            pngFrames.add(baos.toByteArray());
        }

        int count = sizes.length;
        int headerSize = 6 + count * 16;
        int offset = headerSize;

        try (FileOutputStream fos = new FileOutputStream(targetIco)) {
            // ICONDIR (6 bytes)
            ByteBuffer dir = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN);
            dir.putShort((short) 0);     // idReserved
            dir.putShort((short) 1);     // idType (1 = ICO)
            dir.putShort((short) count); // idCount
            fos.write(dir.array());

            // ICONDIRENTRY (16 bytes each)
            for (int i = 0; i < count; i++) {
                int s = sizes[i];
                byte[] frame = pngFrames.get(i);
                ByteBuffer entry = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
                entry.put((byte) (s == 256 ? 0 : s)); // bWidth (0 means 256)
                entry.put((byte) (s == 256 ? 0 : s)); // bHeight
                entry.put((byte) 0);                  // bColorCount
                entry.put((byte) 0);                  // bReserved
                entry.putShort((short) 1);            // wPlanes
                entry.putShort((short) 32);           // wBitCount
                entry.putInt(frame.length);           // dwBytesInRes
                entry.putInt(offset);                 // dwImageOffset
                fos.write(entry.array());
                offset += frame.length;
            }

            // Image payload bytes
            for (byte[] frame : pngFrames) {
                fos.write(frame);
            }
        }
    }

    public static void main(String[] args) throws IOException {
        String outPath = (args.length > 0) ? args[0] : "Monetra.ico";
        File icoFile = new File(outPath);
        exportMultiSizeIco(icoFile);
        System.out.println("Cok katmanli ikon olusturuldu: " + icoFile.getAbsolutePath() + " (" + icoFile.length() + " bytes)");

        if (args.length > 1) {
            int pngSize = 256;
            File pngFile = new File(args[1]);
            if (pngFile.getParentFile() != null) {
                pngFile.getParentFile().mkdirs();
            }
            ImageIO.write(createAppIcon(pngSize), "PNG", pngFile);
            System.out.println("PNG onizleme ikonu olusturuldu: " + pngFile.getAbsolutePath());
        }
    }
}
