package lt.duru.braizytojas.export;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.util.EnumMap;
import java.util.Map;

import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;

/**
 * Lapo piešimas per Java2D. Naudojamas ekrane, spausdinant ir eksportuojant į PNG.
 * Lapo milimetrai paverčiami įrenginio taškais: X = ox + x·mastelis, Y = oy + (lapo aukštis − y)·mastelis.
 */
public final class SheetPainter {
    /** Didžiųjų raidžių aukščio ir šrifto dydžio santykis (Arial). */
    public static final double CAP_RATIO = 0.716;
    private static final String FONT = "Arial";

    private SheetPainter() {
    }

    /**
     * @param pxPerMm   įrenginio taškų viename lapo milimetre
     * @param minStroke mažiausias linijos storis taškais (ekrane, kad plonos linijos neišnyktų)
     */
    public static void paint(Graphics2D g, Sheet sheet, double pxPerMm, double ox, double oy, double minStroke) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setColor(Color.BLACK);

        Map<LineStyle, BasicStroke> strokes = new EnumMap<>(LineStyle.class);
        for (LineStyle s : LineStyle.values()) {
            float w = (float) Math.max(s.width * pxPerMm, minStroke);
            float[] dash = s.dash();
            if (dash != null) for (int i = 0; i < dash.length; i++) dash[i] *= (float) pxPerMm;
            strokes.put(s, new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, dash, 0f));
        }

        double h = sheet.height();
        for (Prim p : sheet.prims()) {
            if (p instanceof Prim.Fill f) {
                g.fill(new java.awt.geom.Rectangle2D.Double(ox + f.x() * pxPerMm, oy + (h - f.y() - f.h()) * pxPerMm,
                        f.w() * pxPerMm, f.h() * pxPerMm));
                continue;
            }
            if (p instanceof Prim.Text t) {
                drawText(g, t, pxPerMm, ox + t.x() * pxPerMm, oy + (h - t.y()) * pxPerMm);
                continue;
            }
            if (p instanceof Prim.Image im) {
                java.awt.image.BufferedImage bi = image(im.png());
                if (bi != null) {
                    Object hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    java.awt.geom.AffineTransform at = new java.awt.geom.AffineTransform();
                    at.translate(ox + im.x() * pxPerMm, oy + (h - im.y() - im.h()) * pxPerMm);
                    at.scale(im.w() * pxPerMm / bi.getWidth(), im.h() * pxPerMm / bi.getHeight());
                    g.drawImage(bi, at, null);
                    if (hint != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
                }
                continue;
            }
            Shape shape = null;
            if (p instanceof Prim.Line l) {
                shape = new Line2D.Double(ox + l.x1() * pxPerMm, oy + (h - l.y1()) * pxPerMm,
                        ox + l.x2() * pxPerMm, oy + (h - l.y2()) * pxPerMm);
            } else if (p instanceof Prim.Circle c) {
                shape = new Ellipse2D.Double(ox + (c.cx() - c.r()) * pxPerMm,
                        oy + (h - c.cy() - c.r()) * pxPerMm, 2 * c.r() * pxPerMm, 2 * c.r() * pxPerMm);
            } else if (p instanceof Prim.Arc a) {
                shape = new Arc2D.Double(ox + (a.cx() - a.r()) * pxPerMm, oy + (h - a.cy() - a.r()) * pxPerMm,
                        2 * a.r() * pxPerMm, 2 * a.r() * pxPerMm, a.startDeg(), a.sweep(), Arc2D.OPEN);
            }
            if (shape == null) continue;
            g.setStroke(strokes.get(p.style()));
            g.draw(shape);
        }
    }

    /** Iškoduoti paveikslėliai (tie patys baitai – tas pats paveikslėlis). */
    private static final Map<byte[], java.awt.image.BufferedImage> IMAGES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static java.awt.image.BufferedImage image(byte[] png) {
        return IMAGES.computeIfAbsent(png, b -> {
            try {
                return javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(b));
            } catch (java.io.IOException e) {
                return null;
            }
        });
    }

    private static void drawText(Graphics2D g, Prim.Text t, double pxPerMm, double x, double y) {
        float size = (float) (t.height() / CAP_RATIO * pxPerMm);
        if (size < 0.5f) return;
        Font font = new Font(FONT, t.bold() ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
        g.setFont(font);
        double width = font.getStringBounds(t.text(), g.getFontRenderContext()).getWidth();
        double shift = switch (t.align()) {
            case LEFT -> 0;
            case CENTER -> -width / 2;
            case RIGHT -> -width;
        };
        AffineTransform saved = g.getTransform();
        g.translate(x, y);
        if (t.rotDeg() != 0) g.rotate(-Math.toRadians(t.rotDeg()));
        g.drawString(t.text(), (float) shift, 0f);
        g.setTransform(saved);
    }
}
