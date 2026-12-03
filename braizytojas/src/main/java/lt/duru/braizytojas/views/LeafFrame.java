package lt.duru.braizytojas.views;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Param;

/**
 * Rėminės (karkasinės) varčios lentos priekiniame vaizde. Lentos seka varčios kontūrą: apatinis skersinis – prie
 * apatinės kraštinės, statramsčiai – prie (beveik) vertikalių šonų, viršutinis skersinis – prie visų kitų kraštinių
 * (tiesios, nuožulnios ar lenktos). Statramsčiai eina per visą varčios aukštį, skersiniai – tarp jų. Vidurinis
 * skersinis – išimama lenta lauko viduje. Linijos – staktos koordinatėmis (kaip {@link DoorGeometry}).
 */
public final class LeafFrame {
    /** Filingo nuožulos (profilio) plotis priekiniame vaizde, mm. */
    public static final double BEVEL = 30;

    private LeafFrame() {
    }

    /** Ar varčia turi karkaso lentas. */
    public static boolean framed(DoorSpec s) {
        return s.framedLeaf();
    }

    /** Ar karkase yra vidurinis skersinis. */
    public static boolean hasMid(DoorSpec s) {
        return s.hasMidRail();
    }

    /** Ar kraštinė – statramstis (beveik vertikali tiesi kraštinė, ne apačia). */
    static boolean stile(Outline.Seg sg, int i) {
        return i != 0 && !sg.arc() && Math.abs(sg.y2() - sg.y1()) > 2 * Math.abs(sg.x2() - sg.x1());
    }

    /** Lentos plotis prie {@code i}-osios varčios kraštinės. */
    static double width(DoorSpec s, Outline leaf, int i) {
        if (i == 0) return s.get(Param.BOTTOM_RAIL);
        return stile(leaf.seg(i), i) ? s.get(Param.STILE_W) : s.get(Param.TOP_RAIL);
    }

    /** Laukas tarp karkaso lentų (vidinis kontūras) arba {@code null}, jei lentų nėra ar jos netelpa. */
    public static Outline inner(DoorSpec s, DoorGeometry g) {
        if (!framed(s)) return null;
        Outline leaf = g.leafOutline();
        try {
            Outline in = leaf.offset(i -> width(s, leaf, i));
            if (in.size() != leaf.size() || in.area() < 100 * 100 || in.selfIntersects()) return null;
            double[] b = in.bounds(), lb = leaf.bounds();
            if (b[0] < lb[0] || b[2] > lb[2] || b[1] < lb[1] || b[3] > lb[3]) return null;
            return in;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Lentų sandūrų linijos {x1, y1, x2, y2} (be vidinio kontūro): statramsčių galai iki varčios krašto ir
     * vidurinio skersinio kraštai.
     */
    public static List<double[]> boards(DoorSpec s, DoorGeometry g) {
        List<double[]> out = new ArrayList<>();
        Outline in = inner(s, g);
        if (in == null) return out;
        Outline leaf = g.leafOutline();
        List<double[]> poly = leaf.flatten(2);
        int n = in.size();
        for (int k = 0; k < n; k++) {
            int prev = Math.floorMod(k - 1, n);
            boolean sp = stile(leaf.seg(prev), prev), sn = stile(leaf.seg(k), k);
            if (sp == sn) continue;
            Outline.Seg sg = in.seg(sp ? prev : k);
            double dx = sg.x2() - sg.x1(), dy = sg.y2() - sg.y1();
            if (!sp) {
                dx = -dx;
                dy = -dy;
            }
            double len = Math.hypot(dx, dy);
            if (len < 1e-9) continue;
            Outline.Vertex v = in.vertex(k);
            double[] hit = ray(poly, v.x(), v.y(), dx / len, dy / len);
            if (hit != null) out.add(new double[] {v.x(), v.y(), hit[0], hit[1]});
        }
        double[][] mid = mid(s, g, in);
        if (mid != null) {
            out.add(mid[0]);
            out.add(mid[1]);
        }
        return out;
    }

    /** Vidurinio skersinio apatinis ir viršutinis kraštai arba {@code null}. */
    private static double[][] mid(DoorSpec s, DoorGeometry g, Outline in) {
        if (!hasMid(s)) return null;
        double my = DoorGeometry.midRailY(s, g.handleY());
        double mt = my + s.get(Param.MID_RAIL) / 2, mb = my - s.get(Param.MID_RAIL) / 2;
        List<double[]> poly = in.flatten(2);
        double[] a = across(poly, mb), b = across(poly, mt);
        if (a == null || b == null) return null;
        return new double[][] {{a[0], mb, a[1], mb}, {b[0], mt, b[1], mt}};
    }

    /** Kairiausias ir dešiniausias daugiakampio taškas aukštyje {@code y} arba {@code null}. */
    static double[] across(List<double[]> poly, double y) {
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < poly.size(); i++) {
            double[] p = poly.get(i), q = poly.get((i + 1) % poly.size());
            if ((p[1] - y) * (q[1] - y) > 0 || p[1] == q[1]) continue;
            double x = p[0] + (q[0] - p[0]) * (y - p[1]) / (q[1] - p[1]);
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
        }
        return hi - lo > 1 ? new double[] {lo, hi} : null;
    }

    /** Artimiausias spindulio nuo (x, y) kryptimi (dx, dy) susikirtimas su daugiakampiu. */
    static double[] ray(List<double[]> poly, double x, double y, double dx, double dy) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < poly.size(); i++) {
            double[] p = poly.get(i), q = poly.get((i + 1) % poly.size());
            double ex = q[0] - p[0], ey = q[1] - p[1];
            double den = dx * ey - dy * ex;
            if (Math.abs(den) < 1e-12) continue;
            double t = ((p[0] - x) * ey - (p[1] - y) * ex) / den;
            double u = ((p[0] - x) * dy - (p[1] - y) * dx) / den;
            if (t > 1e-6 && u >= -1e-9 && u <= 1 + 1e-9 && t < best) best = t;
        }
        return best == Double.MAX_VALUE ? null : new double[] {x + dx * best, y + dy * best};
    }

    /**
     * Lentų kraštai, kuriuos galima tempti: {x1, y1, x2, y2} pagal indeksą – 0 kairiojo ir 1 dešiniojo statramsčio
     * vidinis kraštas, 2 viršutinio skersinio vidinis kraštas (lenkto ar nuožulnaus viršaus – trumpa linija ties
     * aukščiausiu tašku), 3 apatinio skersinio kraštas, 4 ir 5 vidurinio skersinio apačia ir viršus (jei jis yra);
     * {@code null} – tokio krašto nėra.
     */
    public static double[][] edges(DoorSpec s, DoorGeometry g) {
        double[][] e = new double[6][];
        Outline in = inner(s, g);
        if (in == null) return e;
        Outline leaf = g.leafOutline();
        double left = Double.MAX_VALUE, right = -Double.MAX_VALUE;
        for (int i = 0; i < in.size(); i++) {
            if (!stile(leaf.seg(i), i)) continue;
            Outline.Seg sg = in.seg(i);
            double[] l = {sg.x1(), Math.min(sg.y1(), sg.y2()), sg.x2(), Math.max(sg.y1(), sg.y2())};
            double cx = (sg.x1() + sg.x2()) / 2;
            if (cx < left) {
                left = cx;
                e[0] = l;
            }
            if (cx > right) {
                right = cx;
                e[1] = l;
            }
        }
        if (e[0] == e[1]) e[1] = null;
        Outline.Seg bot = in.seg(0);
        e[3] = new double[] {bot.x1(), bot.y1(), bot.x2(), bot.y2()};
        double[] b = in.bounds();
        boolean flat = g.leafApex() - g.leafTop() < 0.5;
        double[] apex = null;
        for (int i = 1; i < in.size(); i++) {
            Outline.Seg sg = in.seg(i);
            if (flat && !sg.arc() && Math.abs(sg.y1() - b[3]) < 0.5 && Math.abs(sg.y2() - b[3]) < 0.5) {
                e[2] = new double[] {Math.min(sg.x1(), sg.x2()), b[3], Math.max(sg.x1(), sg.x2()), b[3]};
            }
        }
        if (e[2] == null) {
            for (double[] p : in.flatten(2)) if (apex == null || p[1] > apex[1]) apex = p;
            double hw = Math.min(60, (b[2] - b[0]) / 4);
            e[2] = new double[] {apex[0] - hw, apex[1], apex[0] + hw, apex[1]};
        }
        double[][] m = mid(s, g, in);
        if (m != null) {
            e[4] = m[0];
            e[5] = m[1];
        }
        return e;
    }

    /** Filingo profiliuoto lauko linijos: vidinis stačiakampis ir keturios įstrižos kampų linijos. */
    public static List<double[]> panelBevel(Rect r) {
        List<double[]> out = new ArrayList<>();
        double b = Math.min(BEVEL, Math.min(r.w(), r.h()) / 4);
        if (b < 3) return out;
        double x0 = r.x(), y0 = r.y(), x1 = r.right(), y1 = r.top();
        double ix0 = x0 + b, iy0 = y0 + b, ix1 = x1 - b, iy1 = y1 - b;
        out.add(new double[] {ix0, iy0, ix1, iy0});
        out.add(new double[] {ix1, iy0, ix1, iy1});
        out.add(new double[] {ix1, iy1, ix0, iy1});
        out.add(new double[] {ix0, iy1, ix0, iy0});
        out.add(new double[] {x0, y0, ix0, iy0});
        out.add(new double[] {x1, y0, ix1, iy0});
        out.add(new double[] {x1, y1, ix1, iy1});
        out.add(new double[] {x0, y1, ix0, iy1});
        return out;
    }

    /** Nubraižo karkaso lentas, filingus su profiliu ir stiklo angą. */
    public static void draw(Drawing d, DoorSpec s, DoorGeometry g, LineStyle style) {
        Outline in = inner(s, g);
        if (in != null) d.outline(in, style, false);
        for (double[] l : boards(s, g)) d.line(l[0], l[1], l[2], l[3], style);
        for (Rect r : g.panels()) {
            d.rect(r.x(), r.y(), r.w(), r.h(), style);
            for (double[] l : panelBevel(r)) d.line(l[0], l[1], l[2], l[3], style);
        }
        if (g.glass() != null) d.rect(g.glass().x(), g.glass().y(), g.glass().w(), g.glass().h(), style);
    }
}
