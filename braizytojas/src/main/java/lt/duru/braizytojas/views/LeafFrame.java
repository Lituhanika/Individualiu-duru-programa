package lt.duru.braizytojas.views;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.InnerBoard;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Param;

/**
 * Rėminės (karkasinės) varčios lentos priekiniame vaizde. Kraštinės lentos seka varčios kontūrą: apatinis skersinis –
 * prie apatinės kraštinės, statramsčiai – prie (beveik) vertikalių šonų, viršutinis skersinis – prie visų kitų
 * kraštinių (tiesios, nuožulnios ar lenktos). Statramsčiai eina per visą varčios aukštį, skersiniai – tarp jų.
 * Vidinės lentos – horizontalios (ištisinės tarp statramsčių) ir vertikalios (tarp horizontalių); rėminėje ir
 * įstiklintoje varčioje vidinė lenta – vidurinis skersinis. Aplink kiekvieną lauką tarp lentų gali būti
 * nusileidimas (profilis prie užpildo) – lygiagreti juosta su įstrižomis kampų linijomis. Linijos – staktos
 * koordinatėmis (kaip {@link DoorGeometry}).
 */
public final class LeafFrame {
    private LeafFrame() {
    }

    /** Ar varčia turi karkaso lentas. */
    public static boolean framed(DoorSpec s) {
        return s.framedLeaf();
    }

    /** Ar rėminėje ar įstiklintoje varčioje yra vidurinis skersinis. */
    public static boolean hasMid(DoorSpec s) {
        return s.hasMidRail();
    }

    /** Ar kraštinė – statramstis (beveik vertikali tiesi kraštinė, ne apačia). */
    static boolean stile(Outline.Seg sg, int i) {
        return i != 0 && !sg.arc() && Math.abs(sg.y2() - sg.y1()) > 2 * Math.abs(sg.x2() - sg.x1());
    }

    /**
     * Lentos plotis prie {@code i}-osios varčios kraštinės. Lenktas viršutinis skersinis (beveik pusapvalė arka)
     * siaurinamas tiek, kad jo vidinis lankas susikirstų su statramsčių vidiniais kraštais.
     */
    static double width(DoorSpec s, Outline leaf, int i) {
        if (i == 0) return s.get(Param.BOTTOM_RAIL);
        Outline.Seg sg = leaf.seg(i);
        if (stile(sg, i)) return s.get(Param.STILE_W);
        double w = s.get(Param.TOP_RAIL);
        if (sg.arc() && sg.bulge() > 0) {
            double[] lb = leaf.bounds();
            double xl = lb[0] + s.get(Param.STILE_W), xr = lb[2] - s.get(Param.STILE_W);
            double need = Math.max(Math.abs(sg.cx() - xl), Math.abs(sg.cx() - xr)) + 2;
            w = Math.max(10, Math.min(w, sg.radius() - need));
        }
        return w;
    }

    /** Laukas tarp kraštinių lentų (vidinis kontūras) arba {@code null}, jei lentų nėra ar jos netelpa. */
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
     * Vidinės lentos: laisvame dizaine – sąrašas, rėminėje ar įstiklintoje – vidurinis skersinis (jei jis yra).
     * Horizontalios lentos padėtis – aukštis nuo grindų, vertikalios – atstumas nuo varčios kairiojo krašto.
     */
    public static List<InnerBoard> innerBoards(DoorSpec s, DoorGeometry g) {
        if (!framed(s)) return List.of();
        if (s.freeDesign()) return s.innerBoards();
        if (!s.hasMidRail()) return List.of();
        return List.of(new InnerBoard(false, DoorGeometry.midRailY(s, g.handleY()), s.get(Param.MID_RAIL)));
    }

    /** Lentos vidurio linijos koordinatė staktos sistemoje (y – horizontaliai, x – vertikaliai). */
    static double center(InnerBoard b, DoorGeometry g) {
        return b.vertical() ? g.leafLeft() + b.pos() : b.pos();
    }

    /**
     * Daugiakampio kraštinių susikirtimų su tiese intervalas: horizontali tiesė {@code y = c} – {min x, max x},
     * vertikali {@code x = c} – {min y, max y}; {@code null} – nekerta.
     */
    static double[] span(List<double[]> poly, double c, boolean vertical) {
        int a = vertical ? 0 : 1, o = vertical ? 1 : 0;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < poly.size(); i++) {
            double[] p = poly.get(i), q = poly.get((i + 1) % poly.size());
            if ((p[a] - c) * (q[a] - c) > 0 || p[a] == q[a]) continue;
            double v = p[o] + (q[o] - p[o]) * (c - p[a]) / (q[a] - p[a]);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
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

    /** Statramsčių galų linijos iki varčios krašto (statramsčiai – per visą aukštį). */
    static List<double[]> joints(DoorSpec s, DoorGeometry g, Outline in) {
        List<double[]> out = new ArrayList<>();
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
        return out;
    }

    /**
     * Vidinių lentų kraštai pagal {@link #innerBoards} tvarką: {apatinis / kairysis kraštas, viršutinis / dešinysis}
     * kaip {x1, y1, x2, y2} per visą lauką; {@code null} – lenta už lauko ribų.
     */
    public static List<double[][]> innerEdges(DoorSpec s, DoorGeometry g) {
        List<double[][]> out = new ArrayList<>();
        Outline in = inner(s, g);
        List<InnerBoard> bs = innerBoards(s, g);
        List<double[]> poly = in == null ? null : in.flatten(2);
        for (InnerBoard b : bs) {
            if (poly == null) {
                out.add(null);
                continue;
            }
            double c = center(b, g), lo = c - b.width() / 2, hi = c + b.width() / 2;
            double[] a = span(poly, lo, b.vertical()), z = span(poly, hi, b.vertical());
            if (a == null || z == null) {
                out.add(null);
            } else if (b.vertical()) {
                out.add(new double[][] {{lo, a[0], lo, a[1]}, {hi, z[0], hi, z[1]}});
            } else {
                out.add(new double[][] {{a[0], lo, a[1], lo}, {z[0], hi, z[1], hi}});
            }
        }
        return out;
    }

    /**
     * Lentų sandūrų linijos {x1, y1, x2, y2} (be vidinio kontūro): statramsčių galai iki varčios krašto, horizontalių
     * vidinių lentų kraštai (ištisiniai) ir vertikalių lentų kraštai tarp horizontalių lentų.
     */
    public static List<double[]> boards(DoorSpec s, DoorGeometry g) {
        List<double[]> out = new ArrayList<>();
        Outline in = inner(s, g);
        if (in == null) return out;
        out.addAll(joints(s, g, in));
        List<InnerBoard> bs = innerBoards(s, g);
        List<double[][]> es = innerEdges(s, g);
        List<double[]> bands = new ArrayList<>(); // horizontalių lentų juostos {apačia, viršus}
        for (int i = 0; i < bs.size(); i++) {
            if (bs.get(i).vertical() || es.get(i) == null) continue;
            out.add(es.get(i)[0]);
            out.add(es.get(i)[1]);
            bands.add(new double[] {es.get(i)[0][1], es.get(i)[1][1]});
        }
        for (int i = 0; i < bs.size(); i++) {
            if (!bs.get(i).vertical() || es.get(i) == null) continue;
            for (double[] l : es.get(i)) {
                for (double[] seg : minus(l[1], l[3], bands)) out.add(new double[] {l[0], seg[0], l[0], seg[1]});
            }
        }
        return out;
    }

    /** Intervalas [a, b] be nurodytų intervalų. */
    public static List<double[]> minus(double a, double b, List<double[]> cut) {
        List<double[]> out = new ArrayList<>();
        out.add(new double[] {a, b});
        for (double[] c : cut) {
            List<double[]> next = new ArrayList<>();
            for (double[] r : out) {
                if (c[1] <= r[0] || c[0] >= r[1]) {
                    next.add(r);
                    continue;
                }
                if (c[0] > r[0] + 0.5) next.add(new double[] {r[0], c[0]});
                if (c[1] < r[1] - 0.5) next.add(new double[] {c[1], r[1]});
            }
            out = next;
        }
        return out;
    }

    /** Laukai tarp lentų (užpildų vietos) kaip daugiakampiai prieš laikrodžio rodyklę. */
    public static List<List<double[]>> cells(DoorSpec s, DoorGeometry g) {
        List<List<double[]>> out = new ArrayList<>();
        Outline in = inner(s, g);
        if (in == null) return out;
        Path2D.Double path = new Path2D.Double();
        boolean first = true;
        for (double[] q : in.flatten(2)) {
            if (first) path.moveTo(q[0], q[1]);
            else path.lineTo(q[0], q[1]);
            first = false;
        }
        path.closePath();
        Area a = new Area(path);
        double[] lb = g.leafOutline().bounds();
        for (InnerBoard b : innerBoards(s, g)) {
            double c = center(b, g);
            a.subtract(new Area(b.vertical()
                    ? new Rectangle2D.Double(c - b.width() / 2, lb[1] - 10, b.width(), lb[3] - lb[1] + 20)
                    : new Rectangle2D.Double(lb[0] - 10, c - b.width() / 2, lb[2] - lb[0] + 20, b.width())));
        }
        List<double[]> cur = new ArrayList<>();
        double[] pt = new double[6];
        for (PathIterator it = a.getPathIterator(null); !it.isDone(); it.next()) {
            int t = it.currentSegment(pt);
            if (t == PathIterator.SEG_MOVETO) {
                cur = new ArrayList<>();
                cur.add(new double[] {pt[0], pt[1]});
            } else if (t == PathIterator.SEG_LINETO) {
                cur.add(new double[] {pt[0], pt[1]});
            } else if (t == PathIterator.SEG_CLOSE) {
                List<double[]> c = clean(cur);
                if (c.size() >= 3 && Math.abs(signedArea(c)) > 50 * 50) {
                    if (signedArea(c) < 0) java.util.Collections.reverse(c);
                    out.add(c);
                }
            }
        }
        return out;
    }

    private static double signedArea(List<double[]> p) {
        double a = 0;
        for (int i = 0; i < p.size(); i++) {
            double[] u = p.get(i), v = p.get((i + 1) % p.size());
            a += u[0] * v[1] - v[0] * u[1];
        }
        return a / 2;
    }

    /** Pašalina pasikartojančius ir vienoje tiesėje esančius taškus. */
    private static List<double[]> clean(List<double[]> in) {
        List<double[]> p = new ArrayList<>();
        for (double[] q : in) {
            if (p.isEmpty() || Math.hypot(q[0] - p.get(p.size() - 1)[0], q[1] - p.get(p.size() - 1)[1]) > 0.05) p.add(q);
        }
        if (p.size() > 1 && Math.hypot(p.get(0)[0] - p.get(p.size() - 1)[0], p.get(0)[1] - p.get(p.size() - 1)[1]) <= 0.05) {
            p.remove(p.size() - 1);
        }
        boolean changed = true;
        while (changed && p.size() > 3) {
            changed = false;
            for (int i = 0; i < p.size(); i++) {
                double[] a = p.get(Math.floorMod(i - 1, p.size())), b = p.get(i), c = p.get((i + 1) % p.size());
                double cross = (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]);
                double l1 = Math.hypot(b[0] - a[0], b[1] - a[1]), l2 = Math.hypot(c[0] - b[0], c[1] - b[1]);
                if (Math.abs(cross) < 1e-3 * l1 * l2) {
                    p.remove(i);
                    changed = true;
                    break;
                }
            }
        }
        return p;
    }

    /**
     * Nusileidimo (nuožulnumo prie užpildo) linijos visuose laukuose: lygiagreti juosta {@code BOARD_BEVEL} pločio
     * prie tų lentų, kurios su nuožulnumu, ir įstrižos linijos kampuose, kur susieina dvi tokios lentos.
     */
    public static List<double[]> bevel(DoorSpec s, DoorGeometry g) {
        List<double[]> out = new ArrayList<>();
        double w = s.get(Param.BOARD_BEVEL);
        if (w <= 0) return out;
        Outline in = inner(s, g);
        if (in == null) return out;
        List<InnerBoard> bs = innerBoards(s, g);
        List<double[]> flat = new ArrayList<>();
        for (double[] f : s.flatCells()) flat.add(new double[] {g.leafLeft() + f[0] * g.leafW(), g.leafBottom() + f[1] * g.leafFullH()});
        for (List<double[]> c : cells(s, g)) {
            if (flatCell(c, flat)) continue; // laukas be nuožulnumo
            int n = c.size();
            boolean[] on = new boolean[n];
            for (int i = 0; i < n; i++) {
                double[] a = c.get(i), b = c.get((i + 1) % n);
                on[i] = edgeBevel(s, g, in, bs, (a[0] + b[0]) / 2, (a[1] + b[1]) / 2);
            }
            out.addAll(bevel(c, w, on));
        }
        return out;
    }

    /** Ar lauke yra kuris nors iš taškų (staktos koordinatėmis). */
    public static boolean flatCell(List<double[]> cell, List<double[]> pts) {
        if (pts.isEmpty()) return false;
        java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double();
        for (int i = 0; i < cell.size(); i++) {
            if (i == 0) p.moveTo(cell.get(i)[0], cell.get(i)[1]);
            else p.lineTo(cell.get(i)[0], cell.get(i)[1]);
        }
        p.closePath();
        for (double[] q : pts) if (p.contains(q[0], q[1])) return true;
        return false;
    }

    /** Lenta, prie kurios yra lauko kraštinė (vidurio taškas {@code x, y}): vidinė lenta arba kraštinė. */
    static boolean edgeBevel(DoorSpec s, DoorGeometry g, Outline in, List<InnerBoard> bs, double x, double y) {
        for (InnerBoard b : bs) {
            double c = center(b, g), v = b.vertical() ? x : y;
            if (Math.abs(v - (c - b.width() / 2)) < 0.5 || Math.abs(v - (c + b.width() / 2)) < 0.5) return b.bevel();
        }
        return s.boardBevel(frameBoard(g, in, x, y));
    }

    /** Kuri kraštinė lenta arčiausiai taško prie vidinio kontūro. */
    public static lt.duru.braizytojas.model.FrameBoard frameBoard(DoorGeometry g, Outline in, double x, double y) {
        Outline leaf = g.leafOutline();
        int best = 0;
        double bd = Double.MAX_VALUE;
        for (int i = 0; i < in.size(); i++) {
            double d = in.seg(i).distance(x, y);
            if (d < bd) {
                bd = d;
                best = i;
            }
        }
        if (best == 0) return lt.duru.braizytojas.model.FrameBoard.BOTTOM;
        return stile(leaf.seg(best), best) ? lt.duru.braizytojas.model.FrameBoard.STILES : lt.duru.braizytojas.model.FrameBoard.TOP;
    }

    /** Vieno lauko (daugiakampis prieš laikrodžio rodyklę) nusileidimo linijos; {@code on[i]} – ar kraštinė i su juo. */
    static List<double[]> bevel(List<double[]> p, double w, boolean[] on) {
        List<double[]> out = new ArrayList<>();
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (double[] q : p) {
            minX = Math.min(minX, q[0]);
            maxX = Math.max(maxX, q[0]);
            minY = Math.min(minY, q[1]);
            maxY = Math.max(maxY, q[1]);
        }
        double b = Math.min(w, Math.min(maxX - minX, maxY - minY) / 4);
        if (b < 3) return out;
        int n = p.size();
        double[][] q = new double[n][];
        boolean[] corner = new boolean[n];
        for (int i = 0; i < n; i++) {
            int pi = Math.floorMod(i - 1, n);
            double[] a = p.get(pi), v = p.get(i), c = p.get((i + 1) % n);
            double d1x = v[0] - a[0], d1y = v[1] - a[1], l1 = Math.hypot(d1x, d1y);
            double d2x = c[0] - v[0], d2y = c[1] - v[1], l2 = Math.hypot(d2x, d2y);
            d1x /= l1;
            d1y /= l1;
            d2x /= l2;
            d2y /= l2;
            corner[i] = d1x * d2x + d1y * d2y < Math.cos(Math.toRadians(15));
            double o1 = on[pi] ? b : 0, o2 = on[i] ? b : 0;
            // Pastumtos kraštinės (vidinė normalė – kairėje) ir jų susikirtimas
            double ax = v[0] - d1y * o1, ay = v[1] + d1x * o1, bx = v[0] - d2y * o2, by = v[1] + d2x * o2;
            double den = d1x * d2y - d1y * d2x;
            if (Math.abs(den) < 1e-6) {
                q[i] = new double[] {bx, by};
            } else {
                double t = ((bx - ax) * d2y - (by - ay) * d2x) / den;
                q[i] = new double[] {ax + d1x * t, ay + d1y * t};
            }
        }
        for (int i = 0; i < n; i++) {
            double[] a = q[i], c = q[(i + 1) % n];
            if (on[i]) out.add(new double[] {a[0], a[1], c[0], c[1]});
            if (corner[i] && on[i] && on[Math.floorMod(i - 1, n)]) out.add(new double[] {p.get(i)[0], p.get(i)[1], a[0], a[1]});
        }
        return out;
    }

    /**
     * Kraštinių lentų kraštai, kuriuos galima tempti: {x1, y1, x2, y2} pagal indeksą – 0 kairiojo ir 1 dešiniojo
     * statramsčio vidinis kraštas, 2 viršutinio skersinio vidinis kraštas (lenkto ar nuožulnaus viršaus – trumpa linija
     * ties aukščiausiu tašku), 3 apatinio skersinio kraštas; {@code null} – tokio krašto nėra.
     */
    public static double[][] edges(DoorSpec s, DoorGeometry g) {
        double[][] e = new double[4][];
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
        for (int i = 1; i < in.size(); i++) {
            Outline.Seg sg = in.seg(i);
            if (flat && !sg.arc() && Math.abs(sg.y1() - b[3]) < 0.5 && Math.abs(sg.y2() - b[3]) < 0.5) {
                e[2] = new double[] {Math.min(sg.x1(), sg.x2()), b[3], Math.max(sg.x1(), sg.x2()), b[3]};
            }
        }
        if (e[2] == null) {
            double[] apex = null;
            for (double[] p : in.flatten(2)) if (apex == null || p[1] > apex[1]) apex = p;
            double hw = Math.min(60, (b[2] - b[0]) / 4);
            e[2] = new double[] {apex[0] - hw, apex[1], apex[0] + hw, apex[1]};
        }
        return e;
    }

    /** Nubraižo karkaso lentas, vidines lentas ir nusileidimą aplink laukus. */
    public static void draw(Drawing d, DoorSpec s, DoorGeometry g, LineStyle style) {
        Outline in = inner(s, g);
        if (in == null) return;
        d.outline(in, style, false);
        for (double[] l : boards(s, g)) d.line(l[0], l[1], l[2], l[3], style);
        for (double[] l : bevel(s, g)) d.line(l[0], l[1], l[2], l[3], style);
    }
}
