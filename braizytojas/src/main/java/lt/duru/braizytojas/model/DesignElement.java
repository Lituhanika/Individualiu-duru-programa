package lt.duru.braizytojas.model;

import java.util.Locale;

/**
 * Laisvo varčios dizaino elementas. Koordinatės – varčios koordinatėmis (mm): x nuo kairiojo varčios
 * krašto, y nuo varčios apačios.
 *
 * <ul>
 *   <li>{@link Shape#RECT} – stačiakampis (x, y – kairysis apatinis kampas), {@code r} – kampų spindulys;</li>
 *   <li>{@link Shape#ARCH} – stačiakampis su lanku viršuje, {@code rise} – lanko pakilimas (įeina į aukštį {@code h});</li>
 *   <li>{@link Shape#CIRCLE} – apskritimas, įbrėžtas į kvadratą x, y, w (skersmuo; h = w);</li>
 *   <li>{@link Shape#LINE} – tiesi linija nuo (x, y) iki (x + w, y + h); tik grioveliams.</li>
 * </ul>
 *
 * @param tool  griovelio plotis (frezos skersmuo), mm
 * @param depth griovelio gylis, mm
 */
public record DesignElement(Kind kind, Shape shape, double x, double y, double w, double h,
                            double r, double rise, double tool, double depth) {

    /** Elemento rūšis. */
    public enum Kind {
        PANEL("Filingas"),
        GLASS("Stiklas"),
        GROOVE("Griovelis");

        public final String label;

        Kind(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Elemento forma. */
    public enum Shape {
        RECT("Stačiakampis"),
        ARCH("Su arka"),
        CIRCLE("Apskritimas"),
        LINE("Linija");

        public final String label;

        Shape(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Numatytasis griovelio plotis ir gylis. */
    public static final double DEFAULT_TOOL = 8, DEFAULT_DEPTH = 4;

    public DesignElement {
        if (shape == Shape.CIRCLE) h = w;
        if (shape != Shape.LINE) {
            // Neigiami matmenys (tempiant pele į kairę ar žemyn) paverčiami teigiamais.
            if (w < 0) {
                x += w;
                w = -w;
            }
            if (h < 0) {
                y += h;
                h = -h;
            }
            if (shape == Shape.CIRCLE) h = w;
        }
        r = Math.max(0, Math.min(r, Math.min(Math.abs(w), Math.abs(h)) / 2));
        rise = Math.max(0, Math.min(rise, Math.min(Math.abs(h), Math.abs(w) / 2)));
        tool = Math.max(1, tool);
        depth = Math.max(0.5, depth);
    }

    public static DesignElement of(Kind k, Shape s, double x, double y, double w, double h) {
        double rise = s == Shape.ARCH ? Math.min(Math.abs(w) / 2, Math.abs(h) / 3) : 0;
        return new DesignElement(k, s, x, y, w, h, 0, rise, DEFAULT_TOOL, DEFAULT_DEPTH);
    }

    public DesignElement moved(double dx, double dy) {
        return new DesignElement(kind, shape, x + dx, y + dy, w, h, r, rise, tool, depth);
    }

    public DesignElement withBox(double nx, double ny, double nw, double nh) {
        return new DesignElement(kind, shape, nx, ny, nw, nh, r, rise, tool, depth);
    }

    public DesignElement with(Kind k, Shape s, double nx, double ny, double nw, double nh, double nr, double nrise,
                              double ntool, double ndepth) {
        return new DesignElement(k, s, nx, ny, nw, nh, nr, nrise, ntool, ndepth);
    }

    /** Veidrodinis atspindys per varčios vidurį (plotis {@code leafW}). */
    public DesignElement mirrored(double leafW) {
        if (shape == Shape.LINE) return new DesignElement(kind, shape, leafW - x, y, -w, h, r, rise, tool, depth);
        return new DesignElement(kind, shape, leafW - x - w, y, w, h, r, rise, tool, depth);
    }

    /** Ribos: {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        return new double[] {Math.min(x, x + w), Math.min(y, y + h), Math.max(x, x + w), Math.max(y, y + h)};
    }

    public double width() {
        return Math.abs(w);
    }

    public double height() {
        return Math.abs(h);
    }

    /** Plotas, m² (stiklui ir filingui). */
    public double areaM2() {
        double a = switch (shape) {
            case CIRCLE -> Math.PI * w * w / 4;
            case ARCH -> (h - rise) * w + segmentArea(w, rise);
            case RECT -> w * h - (4 - Math.PI) * r * r;
            case LINE -> 0;
        };
        return a / 1e6;
    }

    /** Griovelio (kontūro) ilgis, mm. */
    public double pathLength() {
        return switch (shape) {
            case LINE -> Math.hypot(w, h);
            case CIRCLE -> Math.PI * w;
            case RECT -> 2 * (w + h) - 8 * r + 2 * Math.PI * r;
            case ARCH -> w + 2 * (h - rise) + arcLength(w, rise);
        };
    }

    /** Elemento užimama sritis varčios koordinatėmis (y aukštyn); griovelio – su frezos pločiu. */
    public java.awt.geom.Area region() {
        double[] b = bounds();
        java.awt.Shape sh = switch (shape) {
            case LINE -> new java.awt.geom.Line2D.Double(x, y, x + w, y + h);
            case CIRCLE -> new java.awt.geom.Ellipse2D.Double(b[0], b[1], width(), width());
            case RECT -> new java.awt.geom.RoundRectangle2D.Double(b[0], b[1], width(), height(), 2 * r, 2 * r);
            case ARCH -> Outline.arch(width(), height(), Math.min(rise, width() / 2)).translated(b[0], b[1]).path();
        };
        if (kind == Kind.GROOVE) {
            sh = new java.awt.BasicStroke((float) tool, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
                    .createStrokedShape(sh);
        }
        return new java.awt.geom.Area(sh);
    }

    /** Lanko spindulys pagal stygą ir pakilimą. */
    public static double arcRadius(double chord, double rise) {
        return rise <= 0 ? Double.POSITIVE_INFINITY : (chord * chord / 4 + rise * rise) / (2 * rise);
    }

    /** Lanko ilgis pagal stygą ir pakilimą. */
    public static double arcLength(double chord, double rise) {
        if (rise <= 0) return chord;
        double rad = arcRadius(chord, rise);
        double half = Math.asin(Math.min(1, chord / 2 / rad));
        if (rise > chord / 2) half = Math.PI - half;
        return 2 * half * rad;
    }

    static double segmentArea(double chord, double rise) {
        if (rise <= 0) return 0;
        double rad = arcRadius(chord, rise);
        double theta = 2 * Math.acos(Math.max(-1, Math.min(1, (rad - rise) / rad)));
        return rad * rad / 2 * (theta - Math.sin(theta));
    }

    /** Įrašas projekto faile. */
    public String encode() {
        return String.join(";", kind.name(), shape.name(), num(x), num(y), num(w), num(h), num(r), num(rise),
                num(tool), num(depth));
    }

    public static DesignElement decode(String s) {
        String[] p = s.split(";");
        if (p.length < 6) throw new IllegalArgumentException("Per mažai reikšmių");
        double[] v = new double[8];
        for (int i = 0; i < 8; i++) {
            v[i] = i + 2 < p.length ? Double.parseDouble(p[i + 2].trim().replace(',', '.')) : 0;
        }
        return new DesignElement(Kind.valueOf(p[0].trim()), Shape.valueOf(p[1].trim()), v[0], v[1], v[2], v[3], v[4], v[5],
                v[6] > 0 ? v[6] : DEFAULT_TOOL, v[7] > 0 ? v[7] : DEFAULT_DEPTH);
    }

    private static String num(double d) {
        return String.format(Locale.ROOT, "%.1f", d).replace(".0", "");
    }
}
