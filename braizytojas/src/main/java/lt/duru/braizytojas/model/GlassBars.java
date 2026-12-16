package lt.duru.braizytojas.model;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dekoratyvinės stiklajuostės: juostelės, klijuojamos ant stiklo paviršiaus, kad vientisas stiklas (stiklo paketas)
 * atrodytų padalytas į mažesnius langelius. Stiklo ir jo matmenų nekeičia. Langeliai – vienodo dydžio arba, jei
 * juostelės sudėtos laisvai ({@code xs}, {@code ys}), pagal jų vietas.
 *
 * @param cols  langelių skaičius pločiu
 * @param rows  langelių skaičius aukščiu
 * @param width juostelės plotis, mm
 * @param thick juostelės storis (aukštis nuo stiklo), mm
 * @param both  ar klijuojamos abiejose stiklo pusėse
 * @param xs    vertikalių juostelių centrai – matomo stiklo pločio dalys (0–1) nuo kairės; tuščias – vienodi langeliai
 * @param ys    horizontalių juostelių centrai – matomo stiklo aukščio dalys (0–1) nuo apačios; tuščias – vienodi
 */
public record GlassBars(int cols, int rows, double width, double thick, boolean both, List<Double> xs, List<Double> ys) {
    /** Didžiausias langelių skaičius viena kryptimi. */
    public static final int MAX = 12;
    public static final double DEFAULT_W = 20, DEFAULT_T = 8;
    /** Mažiausias tarpas tarp juostelių ir iki stiklo krašto jas tempiant, mm. */
    public static final double MIN_GAP = 10;
    /** Be dekoratyvinių stiklajuosčių. */
    public static final GlassBars NONE = new GlassBars(1, 1, DEFAULT_W, DEFAULT_T, true);

    /** Vienodi langeliai. */
    public GlassBars(int cols, int rows, double width, double thick, boolean both) {
        this(cols, rows, width, thick, both, List.of(), List.of());
    }

    public GlassBars {
        xs = clean(xs);
        ys = clean(ys);
        if (!xs.isEmpty()) cols = xs.size() + 1;
        if (!ys.isEmpty()) rows = ys.size() + 1;
        cols = Math.max(1, Math.min(MAX, cols));
        rows = Math.max(1, Math.min(MAX, rows));
        if (cols == 1 && rows == 1) {
            width = DEFAULT_W;
            thick = DEFAULT_T;
            both = true;
        }
        width = Math.max(3, Math.min(200, width));
        thick = Math.max(1, Math.min(60, thick));
    }

    private static List<Double> clean(List<Double> v) {
        if (v == null || v.isEmpty()) return List.of();
        return v.stream().filter(Double::isFinite).map(d -> Math.round(Math.max(0, Math.min(1, d)) * 1e7) / 1e7).sorted()
                .limit(MAX - 1).toList();
    }

    /** Juostelė: vertikalios – ištisinės, horizontalios – atkarpomis tarp vertikalių. */
    public record Piece(boolean vertical, Area area, double length, boolean shaped) {
    }

    public boolean active() {
        return cols > 1 || rows > 1;
    }

    public int sides() {
        return both ? 2 : 1;
    }

    /** Ar bent viena kryptimi juostelės sudėtos laisvai. */
    public boolean custom() {
        return !xs.isEmpty() || !ys.isEmpty();
    }

    /** Vienodi langeliai (tas pats juostelių skaičius). */
    public GlassBars equalized() {
        return new GlassBars(cols, rows, width, thick, both);
    }

    /** Kitas langelių skaičius; kryptis, kurios skaičius nepakito, išlaiko savo juostelių vietas. */
    public GlassBars withGrid(int c, int r) {
        return new GlassBars(c, r, width, thick, both, c == cols ? xs : null, r == rows ? ys : null);
    }

    /** Veidrodinis atspindys horizontaliai. */
    public GlassBars mirrored() {
        return new GlassBars(cols, rows, width, thick, both, xs.stream().map(v -> 1 - v).toList(), ys);
    }

    /** Juostelių pradžios (kairysis ar apatinis kraštas) nuo matomo stiklo krašto, mm; {@code len} – stiklo plotis ar aukštis. */
    public double[] starts(boolean vertical, double len) {
        List<Double> v = vertical ? xs : ys;
        int n = (vertical ? cols : rows) - 1;
        double cell = (len - n * width) / (n + 1);
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            out[i] = v.isEmpty() ? (i + 1) * cell + i * width : Math.round((v.get(i) * len - width / 2) * 100) / 100.0;
        }
        return out;
    }

    private GlassBars withStarts(boolean vertical, List<Double> starts, double len) {
        List<Double> c = starts.stream().map(s -> (s + width / 2) / len).toList();
        int n = c.size() + 1;
        return vertical ? new GlassBars(n, rows, width, thick, both, c, ys) : new GlassBars(cols, n, width, thick, both, xs, c);
    }

    private List<Double> startList(boolean vertical, double len) {
        List<Double> l = new ArrayList<>();
        for (double s : starts(vertical, len)) l.add(s);
        return l;
    }

    /** Leistinos juostelės pradžios ribos {min, max}: nesiekia kaimyninių juostelių ir stiklo krašto. */
    public double[] range(boolean vertical, int i, double len) {
        double[] s = starts(vertical, len);
        return new double[] {i == 0 ? MIN_GAP : s[i - 1] + width + MIN_GAP,
            (i == s.length - 1 ? len : s[i + 1]) - MIN_GAP - width};
    }

    /** Juostelė {@code i} perkeliama: {@code start} – atstumas nuo stiklo kairės (apačios) iki juostelės krašto, mm. */
    public GlassBars moved(boolean vertical, int i, double start, double len) {
        List<Double> l = startList(vertical, len);
        double[] r = range(vertical, i, len);
        l.set(i, Math.max(r[0], Math.min(Math.max(r[0], r[1]), start)));
        return withStarts(vertical, l, len);
    }

    /** Nauja juostelė, kurios pradžia {@code start}; jei netelpa tarp kaimyninių – {@code null}. */
    public GlassBars added(boolean vertical, double start, double len) {
        if ((vertical ? cols : rows) >= MAX || start < MIN_GAP || start > len - MIN_GAP - width) return null;
        List<Double> l = startList(vertical, len);
        for (double s : l) if (Math.abs(s - start) < width + MIN_GAP) return null;
        l.add(start);
        return withStarts(vertical, l, len);
    }

    /** Be juostelės {@code i}; kitos lieka savo vietose. */
    public GlassBars removed(boolean vertical, int i, double len) {
        List<Double> l = startList(vertical, len);
        l.remove(i);
        return withStarts(vertical, l, len);
    }

    /** Langelių intervalai {nuo, iki} viena kryptimi, mm. */
    private List<double[]> panes(boolean vertical, double len) {
        List<double[]> out = new ArrayList<>();
        double at = 0;
        for (double s : starts(vertical, len)) {
            out.add(new double[] {at, s});
            at = s + width;
        }
        out.add(new double[] {at, len});
        return out;
    }

    /** Mažiausio langelio dydis {plotis, aukštis} matomame {@code w × h} stikle. */
    public double[] cell(double w, double h) {
        return new double[] {panes(true, w).stream().mapToDouble(p -> p[1] - p[0]).min().orElse(w),
            panes(false, h).stream().mapToDouble(p -> p[1] - p[0]).min().orElse(h)};
    }

    /** Vidurinio (laisvai sudėjus – didžiausio) langelio centras ir dydis {cx, cy, plotis, aukštis}; {@code b} – stiklo ribos. */
    public double[] middleCell(double[] b) {
        double[] x = main(panes(true, b[2] - b[0]), xs.isEmpty()), y = main(panes(false, b[3] - b[1]), ys.isEmpty());
        return new double[] {b[0] + (x[0] + x[1]) / 2, b[1] + (y[0] + y[1]) / 2, x[1] - x[0], y[1] - y[0]};
    }

    private static double[] main(List<double[]> panes, boolean equal) {
        if (equal) return panes.get(panes.size() / 2);
        return panes.stream().max((p, q) -> Double.compare(p[1] - p[0], q[1] - q[0])).orElseThrow();
    }

    /** Vienos pusės juostelės matomame stikle (apkirptos pagal jo formą); jei netelpa – tuščias sąrašas. */
    public List<Piece> pieces(Area visible) {
        List<Piece> out = new ArrayList<>();
        if (!active() || visible == null || visible.isEmpty()) return out;
        Rectangle2D b = visible.getBounds2D();
        double[] c = cell(b.getWidth(), b.getHeight());
        if (c[0] < 1 || c[1] < 1) return out;
        for (double x : starts(true, b.getWidth())) add(out, visible, true, b.getX() + x, b.getY(), width, b.getHeight());
        for (double y : starts(false, b.getHeight())) {
            for (double[] p : panes(true, b.getWidth())) {
                add(out, visible, false, b.getX() + p[0], b.getY() + y, p[1] - p[0], width);
            }
        }
        return out;
    }

    private static void add(List<Piece> out, Area visible, boolean vertical, double x, double y, double w, double h) {
        Area a = new Area(new Rectangle2D.Double(x, y, w, h));
        a.intersect(visible);
        // Įgaubtos formos stikle juostelė gali nutrūkti – kiekviena dalis atskira
        for (Area part : parts(a)) {
            Rectangle2D r = part.getBounds2D();
            double len = vertical ? r.getHeight() : r.getWidth();
            if (len > 1 && Math.min(r.getWidth(), r.getHeight()) > 0.5) {
                out.add(new Piece(vertical, part, Math.round(len * 10) / 10.0, !part.isRectangular()));
            }
        }
    }

    private static List<Area> parts(Area a) {
        if (a.isEmpty()) return List.of();
        if (a.isSingular()) return List.of(a);
        List<Area> out = new ArrayList<>();
        Path2D.Double p = new Path2D.Double();
        double[] c = new double[6];
        for (PathIterator it = a.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO -> {
                    p = new Path2D.Double();
                    p.moveTo(c[0], c[1]);
                }
                case PathIterator.SEG_LINETO -> p.lineTo(c[0], c[1]);
                case PathIterator.SEG_QUADTO -> p.quadTo(c[0], c[1], c[2], c[3]);
                case PathIterator.SEG_CUBICTO -> p.curveTo(c[0], c[1], c[2], c[3], c[4], c[5]);
                default -> {
                    p.closePath();
                    out.add(new Area(p));
                }
            }
        }
        return out;
    }

    /**
     * Išilginės juostelių briaunos {x1, y1, x2, y2} brėžiniui. Galai nebraižomi: jie sutampa su stiklo kraštu ar
     * kitos juostelės briauna.
     */
    public static List<double[]> edges(List<Piece> pieces) {
        List<double[]> out = new ArrayList<>();
        double[] c = new double[6];
        for (Piece pc : pieces) {
            double sx = 0, sy = 0, px = 0, py = 0;
            for (PathIterator it = pc.area().getPathIterator(null, 0.2); !it.isDone(); it.next()) {
                int t = it.currentSegment(c);
                double x = t == PathIterator.SEG_CLOSE ? sx : c[0], y = t == PathIterator.SEG_CLOSE ? sy : c[1];
                if (t == PathIterator.SEG_MOVETO) {
                    sx = x;
                    sy = y;
                } else {
                    double along = pc.vertical() ? Math.abs(y - py) : Math.abs(x - px);
                    double across = pc.vertical() ? Math.abs(x - px) : Math.abs(y - py);
                    if (along > 1 && across < 1e-6) out.add(new double[] {px, py, x, y});
                }
                px = x;
                py = y;
            }
        }
        return out;
    }

    /**
     * Juostelių intervalai pjūvio linijoje: {@code horizontal} – linija {@code y = at} (grąžinami x), kitaip –
     * {@code x = at} (grąžinami y). Besiliečiantys sujungiami.
     */
    public static List<double[]> cut(List<Area> areas, double at, boolean horizontal) {
        List<double[]> iv = new ArrayList<>();
        Area strip = new Area(horizontal ? new Rectangle2D.Double(-1e5, at - 0.05, 2e5, 0.1)
                : new Rectangle2D.Double(at - 0.05, -1e5, 0.1, 2e5));
        for (Area src : areas) {
            Area a = new Area(src);
            a.intersect(strip);
            if (a.isEmpty()) continue;
            Rectangle2D r = a.getBounds2D();
            iv.add(horizontal ? new double[] {r.getMinX(), r.getMaxX()} : new double[] {r.getMinY(), r.getMaxY()});
        }
        iv.sort((a, b) -> Double.compare(a[0], b[0]));
        List<double[]> out = new ArrayList<>();
        for (double[] i : iv) {
            if (!out.isEmpty() && i[0] <= out.get(out.size() - 1)[1] + 0.2) {
                double[] last = out.get(out.size() - 1);
                last[1] = Math.max(last[1], i[1]);
            } else {
                out.add(i);
            }
        }
        return out;
    }

    /** Įrašas faile: „stulpeliai:eilutės:plotis:storis:pusės[:vertikalių vietos:horizontalių vietos]“. */
    public String encode() {
        return String.format(Locale.ROOT, "%d:%d:%s:%s:%d", cols, rows, n(width), n(thick), sides())
                + (custom() ? ":" + list(xs) + ":" + list(ys) : "");
    }

    public static GlassBars decode(String s) {
        if (s == null || s.isBlank()) return NONE;
        String[] p = s.trim().split(":", -1);
        if (p.length < 5) throw new IllegalArgumentException("Dekoratyvinės stiklajuostės: " + s);
        return new GlassBars(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Double.parseDouble(p[2]),
                Double.parseDouble(p[3]), p[4].trim().equals("2"),
                p.length > 5 ? list(p[5]) : null, p.length > 6 ? list(p[6]) : null);
    }

    private static String list(List<Double> v) {
        return String.join(",", v.stream().map(String::valueOf).toList());
    }

    private static List<Double> list(String s) {
        List<Double> out = new ArrayList<>();
        for (String t : s.split(",")) if (!t.isBlank()) out.add(Double.parseDouble(t.trim()));
        return out;
    }

    private static String n(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
