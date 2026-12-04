package lt.duru.braizytojas.views;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DesignTemplate;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.InnerBoard;
import lt.duru.braizytojas.model.Param;

/**
 * Dizaino katalogas: dabartinio dizaino įrašymas šablonu ir šablono pritaikymas kito dydžio varčiai. Prie varčios
 * kraštų esantys elementai (iki {@link #EDGE} mm) išlaiko atstumą iki krašto, vidurinė dalis tempiama ar spaudžiama;
 * apvalūs ir pasukti elementai išlaiko dydį, perkeliamas jų centras. Laukus tarp lentų užpildantys elementai
 * (stiklas, filingas) užpildo atitinkamą naujos varčios lauką.
 */
public final class DesignAdapter {
    /** Kraštų zona, kurioje išlaikomas atstumas iki varčios krašto, mm. */
    public static final double EDGE = 200;

    private DesignAdapter() {
    }

    /** Dabartinis projekto dizainas šablonu. */
    public static DesignTemplate capture(String name, DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        Set<Integer> fills = new HashSet<>();
        List<List<double[]>> cs = LeafFrame.cells(s, g);
        List<DesignElement> d = s.design();
        for (int i = 0; i < d.size(); i++) {
            DesignElement e = d.get(i);
            if (e.kind() != Kind.GLASS && e.kind() != Kind.PANEL || e.angle() != 0) continue;
            double[] f = e.footprint();
            for (List<double[]> c : cs) {
                double[] cb = bounds(c);
                if (Math.abs(f[0] + g.leafLeft() - cb[0]) < 1 && Math.abs(f[1] + g.leafBottom() - cb[1]) < 1
                        && Math.abs(f[2] + g.leafLeft() - cb[2]) < 1 && Math.abs(f[3] + g.leafBottom() - cb[3]) < 1) {
                    fills.add(i);
                    break;
                }
            }
        }
        return new DesignTemplate(name, s.construction(), s.designFrame(), s.freeDesign() ? s.innerBoards()
                : LeafFrame.innerBoards(s, g), s.flatBoards(), s.get(Param.BOARD_BEVEL), g.leafW(), g.leafFullH(),
                g.leafBottom(), d, fills);
    }

    /** Pritaiko šabloną projektui (durų dydis ir kontūras nekeičiami). */
    public static void apply(DesignTemplate t, DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        double w1 = g.leafW(), h1 = g.leafFullH();
        lt.duru.braizytojas.model.Options.Construction c = t.construction();
        if ((c == lt.duru.braizytojas.model.Options.Construction.REMINE
                || c == lt.duru.braizytojas.model.Options.Construction.ISTIKLINTA) && t.design().isEmpty()) {
            // Rėminė ar įstiklinta be elementų – ta pati konstrukcija, vidurinis skersinis perkeliamas
            s.setConstruction(c);
            s.setDesign(List.of());
            s.setFlatBoards(t.flat());
            s.set(Param.BOARD_BEVEL, t.bevel());
            InnerBoard mid = t.inner().isEmpty() ? null : t.inner().get(0);
            if (c == lt.duru.braizytojas.model.Options.Construction.REMINE) s.set(Param.PANEL_COUNT, mid == null ? 1 : 2);
            if (mid != null) {
                s.set(Param.MID_RAIL, Param.MID_RAIL.clamp(mid.width()));
                s.set(Param.MID_RAIL_Y, Param.MID_RAIL_Y.clamp(
                        Math.round(map(mid.pos() - t.leafBottom(), t.leafH(), h1) + g.leafBottom())));
            }
            return;
        }
        boolean framed = t.frame() || t.construction() != lt.duru.braizytojas.model.Options.Construction.AKLINA
                && t.construction() != lt.duru.braizytojas.model.Options.Construction.DIZAINAS;
        // Laisvas dizainas: lentos (jei buvo) ir elementai; rėminė/įstiklinta su vidine lenta taip pat tampa juo
        s.setConstruction(lt.duru.braizytojas.model.Options.Construction.DIZAINAS);
        s.setDesignFrame(framed);
        s.setFlatBoards(t.flat());
        s.set(Param.BOARD_BEVEL, t.bevel());
        List<InnerBoard> inner = new ArrayList<>();
        for (InnerBoard b : t.inner()) {
            inner.add(b.vertical() ? b.withPos(round(map(b.pos(), t.leafW(), w1)))
                    : b.withPos(round(map(b.pos() - t.leafBottom(), t.leafH(), h1) + g.leafBottom())));
        }
        s.setInnerBoards(framed ? inner : List.of());
        List<DesignElement> out = new ArrayList<>();
        for (DesignElement e : t.design()) out.add(adapt(e, t.leafW(), t.leafH(), w1, h1));
        // Laukų užpildai – į atitinkamą naujos varčios lauką
        if (framed && !t.fills().isEmpty()) {
            List<List<double[]>> cs = LeafFrame.cells(s, g);
            for (int i : t.fills()) {
                if (i >= out.size()) continue;
                DesignElement e = out.get(i);
                double[] f = e.footprint();
                Path2D.Double box = new Path2D.Double(new java.awt.geom.Rectangle2D.Double(f[0] + g.leafLeft(),
                        f[1] + g.leafBottom(), f[2] - f[0], f[3] - f[1]));
                int best = -1;
                double bestA = 0;
                for (int j = 0; j < cs.size(); j++) {
                    Area a = new Area(path(cs.get(j)));
                    a.intersect(new Area(box));
                    java.awt.geom.Rectangle2D r = a.getBounds2D();
                    double ar = a.isEmpty() ? 0 : r.getWidth() * r.getHeight();
                    if (ar > bestA) {
                        bestA = ar;
                        best = j;
                    }
                }
                if (best >= 0) out.set(i, cellElement(cs.get(best), g, e.kind(), e.attrs()));
            }
        }
        s.setDesign(out);
    }

    /**
     * Koordinatės perkėlimas iš {@code s0} ilgio į {@code s1}: iki {@link #EDGE} nuo kraštų – atstumas iki krašto
     * išlaikomas, tarp jų – tolygiai tempiama.
     */
    public static double map(double u, double s0, double s1) {
        double a = Math.min(EDGE, Math.min(s0, s1) / 3);
        if (s0 <= 2 * a) return u * s1 / s0;
        if (u <= a) return u;
        if (u >= s0 - a) return s1 - (s0 - u);
        return a + (u - a) * (s1 - 2 * a) / (s0 - 2 * a);
    }

    /** Elementas kitam varčios dydžiui. */
    static DesignElement adapt(DesignElement e, double w0, double h0, double w1, double h1) {
        if (e.shape() == Shape.CIRCLE || e.angle() != 0) {
            double[] c = e.center();
            double dx = map(c[0], w0, w1) - c[0], dy = map(c[1], h0, h1) - c[1];
            return e.moved(round(dx), round(dy));
        }
        if (e.shape() == Shape.POLY) {
            double[] b = e.bounds();
            double x0 = map(b[0], w0, w1), x1 = map(b[2], w0, w1), y0 = map(b[1], h0, h1), y1 = map(b[3], h0, h1);
            return e.withBox(round(x0), round(y0), round(x1 - x0), round(y1 - y0));
        }
        // Stačiakampis, arka, linija: kraštai atskirai (linijos kryptis išlieka)
        double x0 = map(e.x(), w0, w1), x1 = map(e.x() + e.w(), w0, w1);
        double y0 = map(e.y(), h0, h1), y1 = map(e.y() + e.h(), h0, h1);
        return e.withBox(round(x0), round(y0), round(x1 - x0), round(y1 - y0));
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static double[] bounds(List<double[]> c) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double[] q : c) {
            b[0] = Math.min(b[0], q[0]);
            b[1] = Math.min(b[1], q[1]);
            b[2] = Math.max(b[2], q[0]);
            b[3] = Math.max(b[3], q[1]);
        }
        return b;
    }

    private static Path2D.Double path(List<double[]> c) {
        Path2D.Double p = new Path2D.Double();
        for (int k = 0; k < c.size(); k++) {
            if (k == 0) p.moveTo(c.get(k)[0], c.get(k)[1]);
            else p.lineTo(c.get(k)[0], c.get(k)[1]);
        }
        p.closePath();
        return p;
    }

    /** Tiksliai lauko dydžio elementas (lauko taškai – staktos koordinatėmis). */
    public static DesignElement cellElement(List<double[]> cell, DoorGeometry g, Kind kind, DesignElement.Attrs at) {
        List<double[]> pts = new ArrayList<>();
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (double[] q : cell) {
            double x = Math.round((q[0] - g.leafLeft()) * 10) / 10.0, y = Math.round((q[1] - g.leafBottom()) * 10) / 10.0;
            pts.add(new double[] {x, y});
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            x1 = Math.max(x1, x);
            y1 = Math.max(y1, y);
        }
        boolean rect = pts.size() == 4;
        for (double[] q : pts) rect &= (q[0] == x0 || q[0] == x1) && (q[1] == y0 || q[1] == y1);
        double rise = rect ? 0 : archRise(pts, x0, y0, x1, y1);
        return rect ? DesignElement.of(kind, Shape.RECT, x0, y0, x1 - x0, y1 - y0).withAttrs(at)
                : rise > 0 ? new DesignElement(kind, Shape.ARCH, x0, y0, x1 - x0, y1 - y0, 0, rise, DesignElement.DEFAULT_TOOL,
                        DesignElement.DEFAULT_DEPTH).withAttrs(at)
                : DesignElement.polygon(kind, pts, at);
    }

    /**
     * Ar laukas – stačiakampis su simetrišku lanku viršuje (kaip elemento forma „su arka“): grąžina lanko pakilimą
     * arba 0. Lankas tikrinamas keliuose taškuose (apskritimo lankas per kampus ir viršūnę).
     */
    static double archRise(List<double[]> pts, double x0, double y0, double x1, double y1) {
        double ysL = -1, ysR = -1;
        int bottom = 0;
        for (double[] q : pts) {
            if (Math.abs(q[1] - y0) < 0.2) {
                bottom++;
                continue;
            }
            if (Math.abs(q[0] - x0) < 0.2) ysL = Math.max(ysL, q[1]);
            else if (Math.abs(q[0] - x1) < 0.2) ysR = Math.max(ysR, q[1]);
        }
        if (bottom != 2 || ysL < 0 || Math.abs(ysL - ysR) > 0.5) return 0;
        double w = x1 - x0, rise = y1 - ysL;
        if (rise <= 0.5 || rise > w / 2 + 0.5) return 0;
        double r = (w * w / 4 + rise * rise) / (2 * rise), cx = (x0 + x1) / 2, cy = y1 - r;
        for (double[] q : pts) {
            if (q[1] <= ysL + 0.2) continue;
            if (Math.abs(Math.hypot(q[0] - cx, q[1] - cy) - r) > 1) return 0;
        }
        return Math.round(rise * 10) / 10.0;
    }
}
