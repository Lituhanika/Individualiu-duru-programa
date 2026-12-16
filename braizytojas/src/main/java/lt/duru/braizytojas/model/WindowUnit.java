package lt.duru.braizytojas.model;

import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.util.Locale;

/**
 * Langas šalia durų (viršduris, šoninis ar didesnis langas): savo stakta ({@code profile} pločio, sienos gylio) ir
 * nevarstomas stiklas su stiklajuostėmis. Koordinatės – durų staktos sistemoje: x nuo durų staktos kairiojo krašto,
 * y nuo grindų; (x, y) – lango staktos (jos ribų) apatinis kairysis kampas. {@code rise} &gt; 0 – viršus lenktas (arka).
 * {@code bars} – dekoratyvinės stiklajuostės ant stiklo.
 * {@code shape} – laisvas kontūras (lango koordinatėmis nuo (x, y), ribos {@code w × h}); tada {@code rise} nenaudojamas.
 */
public record WindowUnit(double x, double y, double w, double h, double rise, double profile, Outline shape,
                         GlassBars bars) {
    /** Mažiausias lango staktos plotis ir aukštis, mm. */
    public static final double MIN = 150;
    /** Numatytas viršdurio ir šoninio lango dydis (aukštis / plotis), mm. */
    public static final double DEFAULT_SIZE = 400;
    /** Stiklajuostės matomas plotis, mm. */
    public static final double BEAD_W = 15;

    public WindowUnit {
        bars = bars == null ? GlassBars.NONE : bars;
        if (shape != null) {
            // Laisvas kontūras: prieš laikrodžio rodyklę, nuo (0, 0); (x, y) – ribų kampas
            if (!shape.ccw()) shape = shape.reversed();
            double[] b = shape.bounds();
            shape = shape.translated(-b[0], -b[1]);
            x += b[0];
            y += b[1];
            w = b[2] - b[0];
            h = b[3] - b[1];
            rise = 0;
            profile = Math.max(15, Math.min(profile, Math.min(w, h) / 3));
        } else {
            w = Math.max(MIN, w);
            h = Math.max(MIN, h);
            profile = Math.max(15, Math.min(profile, Math.min(w, h) / 3));
            rise = Math.max(0, Math.min(rise, Math.min(w / 2, h - 2 * profile)));
        }
    }

    public WindowUnit(double x, double y, double w, double h, double rise, double profile) {
        this(x, y, w, h, rise, profile, null, GlassBars.NONE);
    }

    public WindowUnit(double x, double y, double w, double h, double rise, double profile, Outline shape) {
        this(x, y, w, h, rise, profile, shape, GlassBars.NONE);
    }

    public WindowUnit withBars(GlassBars b) {
        return new WindowUnit(x, y, w, h, rise, profile, shape, b);
    }

    /** Dekoratyvinės stiklajuostės vienoje stiklo pusėje (durų staktos koordinatėmis). */
    public java.util.List<GlassBars.Piece> barPieces() {
        return bars.active() ? bars.pieces(new Area(opening().path())) : java.util.List.of();
    }

    /** Ar langas laisvo kontūro. */
    public boolean free() {
        return shape != null;
    }

    /** Ar langas nestačiakampis (arka ar laisvas kontūras). */
    public boolean shaped() {
        return shape != null || rise > 0.5;
    }

    /** Lango staktos išorinis kontūras. */
    public Outline outline() {
        if (shape != null) return shape.translated(x, y);
        return (rise > 0 ? Outline.arch(w, h, rise) : Outline.rect(w, h)).translated(x, y);
    }

    /** Stiklo anga – staktos vidinis kontūras. */
    public Outline opening() {
        return outline().offset(profile, profile);
    }

    public WindowUnit moved(double nx, double ny) {
        return new WindowUnit(nx, ny, w, h, rise, profile, shape, bars);
    }

    /** Nauja padėtis ir dydis; laisvas kontūras ištempiamas. */
    public WindowUnit sized(double nx, double ny, double nw, double nh) {
        if (shape == null) return new WindowUnit(nx, ny, nw, nh, rise, profile, null, bars);
        nw = Math.max(MIN / 2, nw);
        nh = Math.max(MIN / 2, nh);
        return new WindowUnit(nx, ny, 0, 0, 0, profile, shape.scaled(nw / w, nh / h), bars);
    }

    public WindowUnit withRise(double r) {
        return shape != null ? this : new WindowUnit(x, y, w, h, r, profile, null, bars);
    }

    public WindowUnit withProfile(double p) {
        return new WindowUnit(x, y, w, h, rise, p, shape, bars);
    }

    /**
     * Langas su nauju kontūru (durų staktos koordinatėmis). Ašims lygiagretus stačiakampis – paprastas langas.
     */
    public WindowUnit withOutline(Outline o) {
        if (o.isRect()) {
            double[] b = o.bounds();
            return new WindowUnit(b[0], b[1], b[2] - b[0], b[3] - b[1], 0, profile, null, bars);
        }
        return new WindowUnit(0, 0, 0, 0, 0, profile, o, bars);
    }

    /** Tas pats langas laisvo kontūro pavidalu (redagavimui). */
    public WindowUnit toFree() {
        return shape != null ? this : new WindowUnit(0, 0, 0, 0, 0, profile, outline(), bars);
    }

    /** Lango kampų pavadinimai – tvarka kaip {@link #cornerVertex(int)}. */
    public static final java.util.List<String> CORNERS = java.util.List.of("Viršutinis kairysis", "Viršutinis dešinysis",
            "Apatinis kairysis", "Apatinis dešinysis");

    /** Kontūro taškas lango gabaritų kampe ({@link #CORNERS} tvarka) arba -1, jei to kampo nėra (arka, nupjautas). */
    public int cornerVertex(int corner) {
        double cx = corner % 2 == 0 ? x : x + w, cy = corner < 2 ? y + h : y;
        Outline o = outline();
        for (int i = 0; i < o.size(); i++) {
            if (Math.hypot(o.vertex(i).x() - cx, o.vertex(i).y() - cy) < 0.5) return i;
        }
        return -1;
    }

    /** Langas be vieno kampo: gretimi taškai sujungiami tiesiai. {@code null} – to kampo nėra ar liktų per mažai taškų. */
    public WindowUnit withoutCorner(int corner) {
        int k = cornerVertex(corner);
        Outline o = outline();
        if (k < 0 || o.size() <= 3) return null;
        Outline r = o.remove(k);
        return r.selfIntersects() ? null : new WindowUnit(0, 0, 0, 0, 0, profile, r, bars);
    }

    /** Ar du langai (ar langas ir durų stakta) persidengia plotu (gretimi kraštai – ne). */
    public static boolean overlap(double[] a, double[] b) {
        return a[0] < b[2] - 0.5 && b[0] < a[2] - 0.5 && a[1] < b[3] - 0.5 && b[1] < a[3] - 0.5;
    }

    /** Ar lango kontūras persidengia su kitu kontūru plotu (gretimi kraštai – ne). */
    public boolean overlaps(Outline other) {
        if (!overlap(bounds(), other.bounds())) return false;
        if (!shaped() && other.isRect()) return true;
        Area a = new Area(outline().path());
        a.intersect(new Area(other.path()));
        if (a.isEmpty()) return false;
        Rectangle2D r = a.getBounds2D();
        return r.getWidth() > 1 && r.getHeight() > 1 && area(a) > 2 * Math.max(r.getWidth(), r.getHeight());
    }

    private static double area(Area a) {
        double s = 0, x0 = 0, y0 = 0, px = 0, py = 0;
        double[] c = new double[6];
        for (java.awt.geom.PathIterator it = a.getPathIterator(null, 0.5); !it.isDone(); it.next()) {
            int t = it.currentSegment(c);
            if (t == java.awt.geom.PathIterator.SEG_MOVETO) {
                x0 = px = c[0];
                y0 = py = c[1];
            } else if (t == java.awt.geom.PathIterator.SEG_LINETO) {
                s += px * c[1] - c[0] * py;
                px = c[0];
                py = c[1];
            } else if (t == java.awt.geom.PathIterator.SEG_CLOSE) {
                s += px * y0 - x0 * py;
                px = x0;
                py = y0;
            }
        }
        return Math.abs(s) / 2;
    }

    /** Lango kontūro {min, max} išilgai horizontalios linijos {@code y}, arba {@code null}. */
    public double[] spanAtY(double yy) {
        return outline().span(yy, true);
    }

    /** Lango kontūro {min, max} išilgai vertikalios linijos {@code x}, arba {@code null}. */
    public double[] spanAtX(double xx) {
        return outline().span(xx, false);
    }

    /** Ar pjūvio linija kerta stiklo angą (ne tik staktos detalę). */
    public boolean glassAtY(double yy) {
        return new WindowUnit(0, 0, 0, 0, 0, profile, opening()).spanAtY(yy) != null;
    }

    public boolean glassAtX(double xx) {
        return new WindowUnit(0, 0, 0, 0, 0, profile, opening()).spanAtX(xx) != null;
    }

    /** Ribos {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        return new double[] {x, y, x + w, y + h};
    }

    /** Įrašas projekto faile: „x;y;w;h;pakilimas;profilis[;kontūras[;dekoratyvinės stiklajuostės]]“. */
    public String encode() {
        String base = String.format(Locale.ROOT, "%s;%s;%s;%s;%s;%s", n(x), n(y), n(w), n(h), n(rise), n(profile));
        if (!bars.active()) return shape == null ? base : base + ";" + shape.encode();
        return base + ";" + (shape == null ? "" : shape.encode()) + ";" + bars.encode();
    }

    private static String n(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    public static WindowUnit decode(String s) {
        String[] p = s.trim().split(";");
        if (p.length < 6) throw new IllegalArgumentException("Langas: " + s);
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(p[i].trim().replace(',', '.'));
        GlassBars gb = p.length >= 8 ? GlassBars.decode(p[7]) : GlassBars.NONE;
        if (p.length >= 7 && !p[6].isBlank()) {
            return new WindowUnit(v[0], v[1], 0, 0, 0, v[5], Outline.decode(p[6]), gb);
        }
        return new WindowUnit(v[0], v[1], v[2], v[3], v[4], v[5], null, gb);
    }
}
