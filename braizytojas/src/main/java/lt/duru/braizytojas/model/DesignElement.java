package lt.duru.braizytojas.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
 *   <li>{@link Shape#PATH} – ornamentas (importuotas raštas iš DXF ar SVG): kelios atviros ar uždaros laužtės,
 *   ištemptos per x, y, w, h; frezuojamas kaip griovelis.</li>
 * </ul>
 *
 * @param tool  griovelio plotis (frezos skersmuo), mm
 * @param depth griovelio gylis, mm
 * @param attrs pavadinimas, kampas, storis, medžiaga, spalva, kontūro storis, užrakinimas ir grupė
 * @param poly  laisvos formos ({@link Shape#POLY}) kontūras elemento koordinatėmis (nuo x, y); kitoms formoms – null
 * @param orn   ornamento ({@link Shape#PATH}) linijos elemento koordinatėmis (nuo x, y); kitoms formoms – null
 */
public record DesignElement(Kind kind, Shape shape, double x, double y, double w, double h,
                            double r, double rise, double tool, double depth, Attrs attrs, Outline poly, Ornament orn) {

    /** Elementas be ornamento. */
    public DesignElement(Kind kind, Shape shape, double x, double y, double w, double h, double r, double rise, double tool,
                         double depth, Attrs attrs, Outline poly) {
        this(kind, shape, x, y, w, h, r, rise, tool, depth, attrs, poly, null);
    }

    /** Ornamentas (frezuojamas raštas) iš linijų varčios koordinatėmis. */
    public static DesignElement ornament(Ornament o, double tool, double depth, Attrs attrs) {
        double[] b = o.bounds();
        return new DesignElement(Kind.GROOVE, Shape.PATH, b[0], b[1], b[2] - b[0], b[3] - b[1], 0, 0, tool, depth, attrs,
                null, o.transformed(1, 1, -b[0], -b[1]));
    }

    /**
     * Papildomos elemento savybės (matmenys – mm, kampas – laipsniais prieš laikrodžio rodyklę apie elemento centrą).
     *
     * @param name      vartotojo pavadinimas (tuščias – pagal rūšį)
     * @param angle     pasukimo kampas, °
     * @param thickness storis, mm (0 – pagal konstrukciją: filingo storis, stiklas 4 mm)
     * @param material  medžiaga (tuščia – pagal konstrukciją)
     * @param color     spalva braižymo lange, 0xRRGGBB (−1 – pagal rūšį)
     * @param stroke    kontūro storis braižymo lange, mm (0 – įprastas)
     * @param locked    užrakintas – pele nejudinamas
     * @param group     grupės numeris (0 – be grupės)
     * @param beadW     stiklajuostės plotis (0 – stiklas griovelyje, be stiklajuosčių)
     * @param beadH     stiklajuostės aukštis
     * @param bars      dekoratyvinės stiklajuostės ant stiklo (vizualiai dalija į langelius)
     */
    public record Attrs(String name, double angle, double thickness, String material, int color, double stroke,
                        boolean locked, int group, double beadW, double beadH, GlassBars bars) {
        public static final Attrs DEFAULT = new Attrs("", 0, 0, "", -1, 0, false, 0);

        public Attrs {
            name = name == null ? "" : name.strip();
            material = material == null ? "" : material.strip();
            angle = normalize(angle);
            thickness = Math.max(0, thickness);
            stroke = Math.max(0, stroke);
            group = Math.max(0, group);
            beadW = Math.max(0, beadW);
            beadH = Math.max(0, beadH);
            bars = bars == null ? GlassBars.NONE : bars;
        }

        /** Savybės be dekoratyvinių stiklajuosčių. */
        public Attrs(String name, double angle, double thickness, String material, int color, double stroke,
                     boolean locked, int group, double beadW, double beadH) {
            this(name, angle, thickness, material, color, stroke, locked, group, beadW, beadH, GlassBars.NONE);
        }

        /** Savybės be stiklajuosčių. */
        public Attrs(String name, double angle, double thickness, String material, int color, double stroke,
                     boolean locked, int group) {
            this(name, angle, thickness, material, color, stroke, locked, group, 0, 0);
        }

        /** Ar stiklas tvirtinamas stiklajuostėmis (ne griovelyje). */
        public boolean beads() {
            return beadW > 0;
        }

        public Attrs withBeads(double w, double h) {
            return new Attrs(name, angle, thickness, material, color, stroke, locked, group, w, h, bars);
        }

        public Attrs withBars(GlassBars b) {
            return new Attrs(name, angle, thickness, material, color, stroke, locked, group, beadW, beadH, b);
        }

        /** Kampas intervale (−180; 180]. */
        static double normalize(double a) {
            if (!Double.isFinite(a)) return 0;
            a = a % 360;
            if (a <= -180) a += 360;
            if (a > 180) a -= 360;
            return Math.abs(a) < 1e-9 ? 0 : a;
        }

        public Attrs withAngle(double a) {
            return new Attrs(name, a, thickness, material, color, stroke, locked, group, beadW, beadH, bars);
        }

        public Attrs withLocked(boolean l) {
            return new Attrs(name, angle, thickness, material, color, stroke, l, group, beadW, beadH, bars);
        }

        public Attrs withGroup(int g) {
            return new Attrs(name, angle, thickness, material, color, stroke, locked, g, beadW, beadH, bars);
        }
    }

    /** Elementas be papildomų savybių (kaip ankstesnėse versijose). */
    public DesignElement(Kind kind, Shape shape, double x, double y, double w, double h, double r, double rise, double tool,
                         double depth) {
        this(kind, shape, x, y, w, h, r, rise, tool, depth, Attrs.DEFAULT, null);
    }

    /** Elementas su papildomomis savybėmis (ne laisvos formos). */
    public DesignElement(Kind kind, Shape shape, double x, double y, double w, double h, double r, double rise, double tool,
                         double depth, Attrs attrs) {
        this(kind, shape, x, y, w, h, r, rise, tool, depth, attrs, null);
    }

    /**
     * Laisvos formos elementas iš taškų varčios koordinatėmis (bent 3, tiesios kraštinės). Taškai išdėstomi prieš
     * laikrodžio rodyklę, x, y – ribų kairysis apatinis kampas.
     */
    public static DesignElement polygon(Kind k, List<double[]> pts, Attrs attrs) {
        if (pts.size() < 3) throw new IllegalArgumentException("Laisvai formai reikia bent 3 taškų");
        double area2 = 0;
        for (int i = 0; i < pts.size(); i++) {
            double[] a = pts.get(i), b = pts.get((i + 1) % pts.size());
            area2 += a[0] * b[1] - b[0] * a[1];
        }
        List<Outline.Vertex> v = new ArrayList<>();
        for (double[] q : pts) v.add(new Outline.Vertex(q[0], q[1], 0));
        if (area2 < 0) Collections.reverse(v);
        Outline o = new Outline(v);
        double[] b = o.bounds();
        return new DesignElement(k, Shape.POLY, b[0], b[1], b[2] - b[0], b[3] - b[1], 0, 0, DEFAULT_TOOL,
                DEFAULT_DEPTH, attrs, o.translated(-b[0], -b[1]));
    }

    /** Laisvos formos taškai varčios koordinatėmis (be pasukimo). */
    public List<double[]> polyPoints() {
        List<double[]> out = new ArrayList<>();
        if (poly == null) return out;
        for (Outline.Vertex v : poly.vertices()) out.add(new double[] {x + v.x(), y + v.y()});
        return out;
    }

    /** Laisva forma su perkeltu taškų {@code i} (varčios koordinatėmis). */
    public DesignElement withPolyPoint(int i, double px, double py) {
        List<double[]> pts = polyPoints();
        pts.set(i, new double[] {px, py});
        DesignElement e = polygon(kind, pts, attrs);
        return new DesignElement(kind, Shape.POLY, e.x, e.y, e.w, e.h, r, rise, tool, depth, attrs, e.poly);
    }

    /** Elemento rūšis. */
    public enum Kind {
        PANEL("Filingas"),
        GLASS("Stiklas"),
        GROOVE("Griovelis"),
        STRIP("Juosta"),
        PROFILE("Dekoratyvinis profilis"),
        INSERT("Įdėklas"),
        HANDLE("Papildoma rankena");

        public final String label;

        Kind(String label) {
            this.label = label;
        }

        /** Išpjova kiaurai varčią (stiklas, filingas). */
        public boolean cutout() {
            return this == PANEL || this == GLASS;
        }

        /** Varčioje pašalinama medžiaga: išpjova arba įdėklo kišenė. */
        public boolean removesMaterial() {
            return cutout() || this == INSERT;
        }

        /** Uždedamas ant varčios paviršiaus (juosta, profilis, rankena). */
        public boolean applied() {
            return this == STRIP || this == PROFILE || this == HANDLE;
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
        LINE("Linija"),
        POLY("Laisva forma"),
        PATH("Ornamentas");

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
        if (shape == Shape.POLY) {
            if (poly == null || poly.size() < 3) {
                // Be taškų – stačiakampis per ribas
                double ww = Math.max(1, Math.abs(w)), hh = Math.max(1, Math.abs(h));
                poly = new Outline(List.of(new Outline.Vertex(0, 0, 0), new Outline.Vertex(ww, 0, 0),
                        new Outline.Vertex(ww, hh, 0), new Outline.Vertex(0, hh, 0)));
            }
            double[] pb = poly.bounds();
            poly = poly.translated(-pb[0], -pb[1]);
            double pw = pb[2] - pb[0], ph = pb[3] - pb[1];
            if (w > 0 && pw > 0 && Math.abs(w - pw) > 1e-6) poly = poly.scaled(w / pw, 1);
            if (h > 0 && ph > 0 && Math.abs(h - ph) > 1e-6) poly = poly.scaled(1, h / ph);
            w = w > 0 ? w : pw;
            h = h > 0 ? h : ph;
        } else {
            poly = null;
        }
        if (shape == Shape.PATH) {
            if (orn == null || orn.isEmpty()) {
                double ww = Math.max(1, Math.abs(w)), hh = Math.max(1, Math.abs(h));
                orn = new Ornament(List.of(new Ornament.Stroke(new double[] {0, 0, ww, 0, ww, hh, 0, hh}, true)));
            }
            double[] ob = orn.bounds();
            double ow = ob[2] - ob[0], oh = ob[3] - ob[1];
            if (w < 0) {
                // Tempiant per kraštą – atspindima
                orn = orn.transformed(-1, 1, 0, 0);
                x += w;
                w = -w;
            }
            if (h < 0) {
                orn = orn.transformed(1, -1, 0, 0);
                y += h;
                h = -h;
            }
            ob = orn.bounds();
            double sx = w > 0 && ow > 0 && Math.abs(w - ow) > 0.02 ? w / ow : 1;
            double sy = h > 0 && oh > 0 && Math.abs(h - oh) > 0.02 ? h / oh : 1;
            if (ob[0] != 0 || ob[1] != 0 || sx != 1 || sy != 1) orn = orn.transformed(sx, sy, -ob[0] * sx, -ob[1] * sy);
            w = w > 0 ? w : Math.max(ow, 1);
            h = h > 0 ? h : Math.max(oh, 1);
        } else {
            orn = null;
        }
        if (shape == Shape.CIRCLE) h = w;
        if (shape != Shape.LINE && shape != Shape.POLY && shape != Shape.PATH) {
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
        if (attrs == null) attrs = Attrs.DEFAULT;
    }

    public static DesignElement of(Kind k, Shape s, double x, double y, double w, double h) {
        double rise = s == Shape.ARCH ? Math.min(Math.abs(w) / 2, Math.abs(h) / 3) : 0;
        return new DesignElement(k, s, x, y, w, h, 0, rise, DEFAULT_TOOL, DEFAULT_DEPTH);
    }

    public DesignElement moved(double dx, double dy) {
        return new DesignElement(kind, shape, x + dx, y + dy, w, h, r, rise, tool, depth, attrs, poly, orn);
    }

    public DesignElement withBox(double nx, double ny, double nw, double nh) {
        if (shape == Shape.POLY && (nw < 0 || nh < 0)) {
            // Laisva forma tempiant per kraštą – atspindima, kad liktų teigiami matmenys
            DesignElement e = this;
            if (nw < 0) e = e.flippedX();
            if (nh < 0) e = e.flippedY();
            return new DesignElement(kind, shape, Math.min(nx, nx + nw), Math.min(ny, ny + nh), Math.abs(nw), Math.abs(nh),
                    r, rise, tool, depth, attrs, e.poly);
        }
        return new DesignElement(kind, shape, nx, ny, nw, nh, r, rise, tool, depth, attrs, poly, orn);
    }

    public DesignElement with(Kind k, Shape s, double nx, double ny, double nw, double nh, double nr, double nrise,
                              double ntool, double ndepth) {
        Outline p = poly;
        if (s == Shape.POLY && p == null) {
            // Kita forma paverčiama laisva: jos ribų stačiakampis (taškus paskui galima tempti)
            p = new Outline(List.of(new Outline.Vertex(0, 0, 0), new Outline.Vertex(Math.abs(nw), 0, 0),
                    new Outline.Vertex(Math.abs(nw), Math.abs(nh), 0), new Outline.Vertex(0, Math.abs(nh), 0)));
        }
        return new DesignElement(k, s, nx, ny, nw, nh, nr, nrise, ntool, ndepth, attrs, p, s == Shape.PATH ? orn : null);
    }

    /** Tas pats elementas su kitomis papildomomis savybėmis. */
    public DesignElement withAttrs(Attrs a) {
        return new DesignElement(kind, shape, x, y, w, h, r, rise, tool, depth, a, poly, orn);
    }

    /** Laisva forma, atspindėta horizontaliai savo ribose. */
    private DesignElement flippedX() {
        List<Outline.Vertex> v = new ArrayList<>();
        for (Outline.Vertex q : poly.vertices()) v.add(new Outline.Vertex(w - q.x(), q.y(), -q.bulge()));
        Collections.reverse(v);
        return new DesignElement(kind, shape, x, y, w, h, r, rise, tool, depth, attrs, new Outline(v));
    }

    /** Laisva forma, atspindėta vertikaliai savo ribose. */
    private DesignElement flippedY() {
        List<Outline.Vertex> v = new ArrayList<>();
        for (Outline.Vertex q : poly.vertices()) v.add(new Outline.Vertex(q.x(), h - q.y(), -q.bulge()));
        Collections.reverse(v);
        return new DesignElement(kind, shape, x, y, w, h, r, rise, tool, depth, attrs, new Outline(v));
    }

    public double angle() {
        return attrs.angle();
    }

    public boolean locked() {
        return attrs.locked();
    }

    /** Pavadinimas: vartotojo arba rūšies. */
    public String title() {
        return attrs.name().isEmpty() ? kind.label : attrs.name();
    }

    /** Veidrodinis atspindys per varčios vidurį (plotis {@code leafW}); kampas apverčiamas. */
    public DesignElement mirrored(double leafW) {
        DesignElement m = mirroredShape(leafW);
        return attrs.bars().custom() ? m.withAttrs(m.attrs().withBars(attrs.bars().mirrored())) : m;
    }

    private DesignElement mirroredShape(double leafW) {
        Attrs a = attrs.withAngle(-attrs.angle());
        if (shape == Shape.LINE) return new DesignElement(kind, shape, leafW - x, y, -w, h, r, rise, tool, depth, a, null);
        Outline p = shape == Shape.POLY ? flippedX().poly : null;
        Ornament o = shape == Shape.PATH ? orn.transformed(-1, 1, w, 0) : null;
        return new DesignElement(kind, shape, leafW - x - w, y, w, h, r, rise, tool, depth, a, p, o);
    }

    /** Pasukimo centras – nepasukto elemento ribų vidurys. */
    public double[] center() {
        double[] b = bounds();
        return new double[] {(b[0] + b[2]) / 2, (b[1] + b[3]) / 2};
    }

    /** Pasukimas apie elemento centrą (tapatus, kai kampas 0). */
    public java.awt.geom.AffineTransform rotation() {
        double[] c = center();
        return java.awt.geom.AffineTransform.getRotateInstance(Math.toRadians(attrs.angle()), c[0], c[1]);
    }

    /** Užimamos srities ribos su pasukimu: {minX, minY, maxX, maxY}. */
    public double[] footprint() {
        if (attrs.angle() == 0) return bounds();
        java.awt.geom.Rectangle2D r2 = region().getBounds2D();
        return new double[] {r2.getMinX(), r2.getMinY(), r2.getMaxX(), r2.getMaxY()};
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
            case LINE, PATH -> 0;
            case POLY -> poly.area();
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
            case POLY -> poly.perimeter();
            case PATH -> orn.length();
        };
    }

    /** Elemento užimama sritis varčios koordinatėmis (y aukštyn); griovelio – su frezos pločiu. */
    public java.awt.geom.Area region() {
        double[] b = bounds();
        java.awt.Shape sh = baseShape(0);
        if (kind == Kind.PROFILE && shape != Shape.LINE) {
            // Profilis – žiedas tarp kontūro ir jo atitraukimo per profilio plotį
            java.awt.geom.Area ring = new java.awt.geom.Area(sh);
            java.awt.Shape inner = baseShape(tool);
            if (inner != null) ring.subtract(new java.awt.geom.Area(inner));
            if (attrs.angle() != 0) ring.transform(rotation());
            return ring;
        }
        if (kind == Kind.GROOVE || (kind == Kind.PROFILE && shape == Shape.LINE)) {
            sh = new java.awt.BasicStroke((float) tool, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
                    .createStrokedShape(sh);
        }
        java.awt.geom.Area a = new java.awt.geom.Area(sh);
        if (attrs.angle() != 0) a.transform(rotation());
        return a;
    }

    /** Elemento sritis, atitraukta į vidų per {@code inset} (pvz. stiklajuostės vidinis kraštas); per mažai vietos – null. */
    public java.awt.geom.Area insetRegion(double inset) {
        java.awt.Shape sh = baseShape(inset);
        if (sh == null) return null;
        java.awt.geom.Area a = new java.awt.geom.Area(sh);
        if (attrs.angle() != 0) a.transform(rotation());
        return a;
    }

    /** Matomo stiklo (be stiklajuosčių pločio) ribos {minX, minY, maxX, maxY} be pasukimo. */
    public double[] clearBounds() {
        java.awt.Shape sh = baseShape(attrs.beadW());
        if (sh == null) return bounds();
        java.awt.geom.Rectangle2D b = new java.awt.geom.Area(sh).getBounds2D();
        return new double[] {b.getMinX(), b.getMinY(), b.getMaxX(), b.getMaxY()};
    }

    /** Dekoratyvinės stiklajuostės vienoje stiklo pusėje, varčios koordinatėmis be pasukimo. */
    public List<GlassBars.Piece> barPieces() {
        if (kind != Kind.GLASS || !attrs.bars().active()) return List.of();
        java.awt.Shape sh = baseShape(attrs.beadW());
        return sh == null ? List.of() : attrs.bars().pieces(new java.awt.geom.Area(sh));
    }

    /** Dekoratyvinių stiklajuosčių plotai varčios koordinatėmis su pasukimu. */
    public List<java.awt.geom.Area> barAreas() {
        List<java.awt.geom.Area> out = new ArrayList<>();
        for (GlassBars.Piece p : barPieces()) {
            java.awt.geom.Area a = new java.awt.geom.Area(p.area());
            if (attrs.angle() != 0) a.transform(rotation());
            out.add(a);
        }
        return out;
    }

    /** Elemento forma (be pasukimo), atitraukta į vidų per {@code inset}; per mažai vietos – null. */
    private java.awt.Shape baseShape(double inset) {
        double[] b = bounds();
        double ww = width() - 2 * inset, hh = height() - 2 * inset;
        if (shape != Shape.LINE && inset > 0 && (ww <= 0 || hh <= 0)) return null;
        if (shape == Shape.PATH && inset != 0) return null;
        return switch (shape) {
            case LINE -> new java.awt.geom.Line2D.Double(x, y, x + w, y + h);
            case CIRCLE -> new java.awt.geom.Ellipse2D.Double(b[0] + inset, b[1] + inset, ww, ww);
            case RECT -> new java.awt.geom.RoundRectangle2D.Double(b[0] + inset, b[1] + inset, ww, hh,
                    2 * Math.max(0, r - inset), 2 * Math.max(0, r - inset));
            case ARCH -> inset == 0 ? Outline.arch(width(), height(), Math.min(rise, width() / 2)).translated(b[0], b[1]).path()
                    : Outline.arch(width(), height(), Math.min(rise, width() / 2)).offset(i -> inset).translated(b[0], b[1]).path();
            case POLY -> (inset == 0 ? poly : poly.offset(i -> inset)).translated(x, y).path();
            case PATH -> orn.path(x, y);
        };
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
        String base = String.join(";", kind.name(), shape.name(), num(x), num(y), num(w), num(h), num(r), num(rise),
                num(tool), num(depth));
        if (attrs.equals(Attrs.DEFAULT) && poly == null && orn == null) return base;
        return base + ";" + String.join(";", num(attrs.angle()), num(attrs.thickness()),
                attrs.color() < 0 ? "" : String.format("#%06X", attrs.color() & 0xFFFFFF), num(attrs.stroke()),
                attrs.locked() ? "1" : "0", String.valueOf(attrs.group()), clean(attrs.name()), clean(attrs.material()))
                + (poly == null && !attrs.beads() && orn == null && !attrs.bars().active() ? "" : ";" + (poly == null ? "" : poly.encode()))
                + (attrs.beads() || orn != null || attrs.bars().active() ? ";" + num(attrs.beadW()) + ";" + num(attrs.beadH()) : "")
                + (orn != null || attrs.bars().active() ? ";" + (orn == null ? "" : orn.encode()) : "")
                + (attrs.bars().active() ? ";" + attrs.bars().encode() : "");
    }

    /** Tekstas įrašui: be kabliataškių ir eilučių lūžių. */
    private static String clean(String t) {
        return t.replace(';', ',').replace('\n', ' ').replace('\r', ' ');
    }

    public static DesignElement decode(String s) {
        String[] p = s.split(";");
        if (p.length < 6) throw new IllegalArgumentException("Per mažai reikšmių");
        double[] v = new double[8];
        for (int i = 0; i < 8; i++) {
            v[i] = i + 2 < p.length ? Double.parseDouble(p[i + 2].trim().replace(',', '.')) : 0;
        }
        Attrs a = Attrs.DEFAULT;
        if (p.length > 10) {
            double angle = number(p, 10), thick = number(p, 11), stroke = number(p, 13);
            String col = p.length > 12 ? p[12].trim() : "";
            int color = col.startsWith("#") ? Integer.parseInt(col.substring(1), 16) : -1;
            boolean locked = p.length > 14 && p[14].trim().equals("1");
            int group = (int) number(p, 15);
            a = new Attrs(p.length > 16 ? p[16] : "", angle, thick, p.length > 17 ? p[17] : "", color, stroke, locked, group,
                    number(p, 19), number(p, 20), p.length > 22 ? GlassBars.decode(p[22]) : GlassBars.NONE);
        }
        Outline poly = p.length > 18 && !p[18].isBlank() ? Outline.decode(p[18].trim()) : null;
        Ornament orn = p.length > 21 && !p[21].isBlank() ? Ornament.decode(p[21]) : null;
        return new DesignElement(Kind.valueOf(p[0].trim()), Shape.valueOf(p[1].trim()), v[0], v[1], v[2], v[3], v[4], v[5],
                v[6] > 0 ? v[6] : DEFAULT_TOOL, v[7] > 0 ? v[7] : DEFAULT_DEPTH, a, poly, orn);
    }

    private static double number(String[] p, int i) {
        if (i >= p.length || p[i].isBlank()) return 0;
        return Double.parseDouble(p[i].trim().replace(',', '.'));
    }

    private static String num(double d) {
        return String.format(Locale.ROOT, "%.1f", d).replace(".0", "");
    }
}
