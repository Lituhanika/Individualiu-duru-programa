package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.InnerBoard;
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Param;

/**
 * Vertikalus pjūvis B–B per durų vidurį (vaizdas iš šono): x – per sienos storį nuo priekinės plokštumos
 * (kaip pjūvio A–A y), y – aukštis nuo grindų. Rodoma siena virš angos, staktos viršus (tokio pat profilio kaip
 * šonai pjūvyje A–A), varčia per visą aukštį, slenkstis ir grindys.
 */
public final class VerticalSection {
    /** Pavaizduojamas sienos ruožas virš angos, mm. */
    static final double WALL_EXT = 300;
    /** Grindys abipus sienos, mm. */
    static final double FLOOR_EXT = 150;

    private VerticalSection() {
    }

    /** Kontūro aukščiausias taškas ties angos viduriu (arkinėms ir laisvo kontūro durims). */
    /** Pjūvio B–B x: durų vidurys, dvivėrėse – aktyviosios varčios vidurys (ne per varčių sandūrą). */
    static double cutX(DoorGeometry g) {
        return g.pair() ? (g.visLeft() + g.visRight()) / 2 : g.frameW() / 2;
    }

    static double topAtCenter(Outline o, double cx) {
        Area a = new Area(o.path());
        a.intersect(new Area(new Rectangle2D.Double(cx - 0.5, -1e5, 1, 2e5)));
        return a.isEmpty() ? o.bounds()[3] : a.getBounds2D().getMaxY();
    }

    /** Langai virš durų, kuriuos kerta pjūvis ties {@code cx} (iš eilės nuo durų viršaus {@code top}). */
    static List<lt.duru.braizytojas.model.WindowUnit> windowsAbove(DoorSpec s, double cx, double top) {
        List<lt.duru.braizytojas.model.WindowUnit> r = new ArrayList<>();
        double at = top;
        boolean found = true;
        while (found) {
            found = false;
            for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
                if (r.contains(u)) continue;
                double[] c = range(u, cx);
                if (c != null && Math.abs(c[0] - at) < 0.5 && (!u.free() || u.glassAtX(cx))) {
                    r.add(u);
                    at = c[1];
                    found = true;
                }
            }
        }
        return r;
    }

    /** Lango staktos ribos pjūvio B–B linijoje {apačia, viršus} arba {@code null} – nekerta. */
    static double[] range(lt.duru.braizytojas.model.WindowUnit u, double cx) {
        if (u.free()) return u.spanAtX(cx);
        return cx > u.x() && cx < u.x() + u.w() ? new double[] {u.y(), u.y() + u.h()} : null;
    }

    /** Apvadų aukščio intervalai pjūvyje B–B: be langų – virš angos; su langais – kertamos detalės. */
    static List<double[]> architraveYs(DoorSpec s, DoorGeometry g, double rv, double top, double cx) {
        List<double[]> r = new ArrayList<>();
        double aw = s.get(Param.ARCH_W), x0 = g.profile() - rv - aw; // apvado vidinis kraštas nuo staktos išorės
        if (!lt.duru.braizytojas.model.Trim.active(s)) {
            r.add(new double[] {top - x0 - aw, top - x0});
            return r;
        }
        for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(s)) {
            Area a = new Area(pc.shape().path());
            a.intersect(new Area(new Rectangle2D.Double(cx - 0.5, -1e5, 1, 2e5)));
            if (pc.vertical() || a.isEmpty()) continue;
            r.add(new double[] {a.getBounds2D().getMinY(), a.getBounds2D().getMaxY()});
        }
        return r;
    }

    public static Drawing build(DoorSpec s, double k) {
        s = s.main();
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double dep = g.depth(), cx = cutX(g);
        double top = topAtCenter(g.frameOutline(), cx);
        double yTop = topAtCenter(g.leafOutline(), cx);
        double yb = g.leafBottom();
        double frameTop = top;
        // Langai virš durų, kuriuos kerta pjūvis; siena – virš aukščiausio
        List<lt.duru.braizytojas.model.WindowUnit> wins = windowsAbove(s, cx, top);
        for (lt.duru.braizytojas.model.WindowUnit u : wins) {
            double[] c = range(u, cx);
            WindowSection.draw(d, s, g, c[0], c[1], u, cx, true);
            top = Math.max(top, c[1]);
        }

        // Siena virš angos su nutraukimo linija
        d.hatch(0, top, dep, WALL_EXT, SectionView.HATCH_WALL, 45);
        d.line(0, top, dep, top, CONTOUR);
        d.line(0, top, 0, top + WALL_EXT, CONTOUR);
        d.line(dep, top, dep, top + WALL_EXT, CONTOUR);
        double a = d.paper(1.5), mid = dep / 2, yw = top + WALL_EXT;
        d.polyline(THIN, -a, yw, mid - a, yw, mid - a / 2, yw + a, mid + a / 2, yw - a, mid + a, yw, dep + a, yw);

        // Grindys ir slenkstis, staktos viršus, apvadai virš angos
        BottomDetail.floorAndThreshold(d, s, g, -FLOOR_EXT, dep + FLOOR_EXT);
        SectionView.frameHead(d, s, g, frameTop);
        double aw = s.get(Param.ARCH_W), p = g.profile();
        for (double[] row : SectionView.architraveRows(s, g)) {
            for (double[] yr : architraveYs(s, g, row[2], frameTop, cx)) {
                d.hatch(row[0], yr[0], row[1] - row[0], yr[1] - yr[0], SectionView.HATCH_WOOD, 135);
                d.rect(row[0], yr[0], row[1] - row[0], yr[1] - yr[0], CONTOUR);
            }
        }

        // Varčia
        leaf(d, s, g, yb, yTop);

        // Matmenys: angos aukštis per vidurį, varčios aukštis, sienos storis
        double t = d.paper(FrontView.TIER);
        double left = Math.min(0, g.leafFrontY()) - SectionView.architraveRows(s, g).stream()
                .filter(r -> r[1] <= 0).mapToDouble(r -> r[1] - r[0]).max().orElse(0);
        d.dimV(0, 0, 0, frameTop, left - t, null);
        for (lt.duru.braizytojas.model.WindowUnit u : wins) {
            double[] c = range(u, cx);
            d.dimV(0, c[0], 0, c[1], left - t, null);
        }
        if (!wins.isEmpty()) d.dimV(0, 0, 0, top, left - 2 * t, null);
        d.dimV(g.leafFrontY(), yb, g.leafFrontY(), yTop, left - t / 2, null);
        d.dimH(0, top + WALL_EXT, dep, top + WALL_EXT, top + WALL_EXT + d.paper(6), null);
        return d;
    }

    /**
     * Varčios pjūvis: lygi – stačiakampis; užlaidinė – užlaida viršuje užeina ant staktos ({@code LEAF_LAP});
     * su staktos falcu – priekyje viršuje išpjova falcui; nuleidžiamam slenksčiui – išfrezavimas apačioje.
     * Rėminėje varčioje pjūvis eina per skersinius, tarp jų – filingai (įleisti į griovelius) ar stiklas
     * (griovelyje arba falce su stiklajuostėmis).
     */
    private static void leaf(Drawing d, DoorSpec s, DoorGeometry g, double yb, double yTop) {
        double t = g.leafT(), x0 = g.leafFrontY(), dep = g.depth();
        Area leaf;
        if (s.falc()) {
            double f = g.reverse() ? dep : 0, sgn = g.reverse() ? -1 : 1, lip = g.lipT(), body = t - lip;
            leaf = rect(f - sgn * lip, f, yb, yTop);
            leaf.add(rect(f, f + sgn * body, yb, yTop - g.lap()));
        } else if (s.jambLip()) {
            double f = g.reverse() ? 0 : dep, sgn = g.reverse() ? 1 : -1;
            double cut = s.get(Param.JAMB_LIP_W), cutD = s.get(Param.JAMB_LIP_T) + g.gapSide();
            leaf = rect(f, f + sgn * cutD, yb, yTop - cut);
            leaf.add(rect(f + sgn * cutD, f + sgn * t, yb, yTop));
        } else {
            leaf = rect(x0, x0 + t, yb, yTop);
        }
        if (s.threshold() == Threshold.DROP) {
            double sx = x0 + (t - BottomDetail.DROP_W) / 2;
            leaf.subtract(rect(sx, sx + BottomDetail.DROP_W, yb, yb + BottomDetail.DROP_H));
        }

        // Laukai tarp skersinių ties durų viduriu: filingai ir stiklai
        double c = x0 + t / 2, groove = s.get(Param.PANEL_GROOVE);
        List<Area> panels = new ArrayList<>(), glass = new ArrayList<>(), beads = new ArrayList<>();
        for (double[] f : fields(s, g, g.frameW() / 2)) {
            leaf.subtract(rect(x0, x0 + t, f[0], f[1]));
            if (f[2] == 0) {
                double pt = Math.min(s.get(Param.PANEL_T), t);
                Area pa = rect(c - pt / 2, c + pt / 2, f[0] - groove, f[1] + groove);
                leaf.subtract(pa);
                panels.add(pa);
            } else {
                double gt = lt.duru.braizytojas.cutlist.CutList.GLASS_T;
                double bw = s.construction() == lt.duru.braizytojas.model.Options.Construction.ISTIKLINTA
                        ? s.get(Param.BEAD_W) : 0, bh = s.get(Param.BEAD_H);
                double in = bw > 0 ? s.get(Param.GLASS_REBATE) : groove;
                Area ga = rect(c - gt / 2, c + gt / 2, f[0] - in, f[1] + in);
                leaf.subtract(ga);
                glass.add(ga);
                if (bw > 0) {
                    // Stiklajuostės abipus stiklo prie skersinių
                    double th = Math.min(bh, (t - gt) / 2);
                    for (double[] u : new double[][] {{c - gt / 2 - th, c - gt / 2}, {c + gt / 2, c + gt / 2 + th}}) {
                        beads.add(rect(u[0], u[1], f[0], Math.min(f[1], f[0] + bw)));
                        beads.add(rect(u[0], u[1], Math.max(f[0], f[1] - bw), f[1]));
                    }
                }
            }
        }
        // Dekoratyvinės stiklajuostės ant stiklo
        if (s.freeDesign()) {
            double gt = lt.duru.braizytojas.cutlist.CutList.GLASS_T;
            for (DesignElement e : s.design()) {
                double bt = e.attrs().bars().thick();
                for (double[] r : lt.duru.braizytojas.model.GlassBars.cut(e.barAreas(), g.frameW() / 2 - g.leafLeft(), false)) {
                    double y0 = g.leafBottom() + r[0], y1 = g.leafBottom() + r[1];
                    beads.add(rect(c - gt / 2 - bt, c - gt / 2, y0, y1));
                    if (e.attrs().bars().both()) beads.add(rect(c + gt / 2, c + gt / 2 + bt, y0, y1));
                }
            }
        }
        hatchArea(d, leaf, SectionView.HATCH_LEAF, 45);
        outlineArea(d, leaf);
        for (Area a : panels) {
            hatchArea(d, a, SectionView.HATCH_WOOD, 135);
            outlineArea(d, a);
        }
        for (Area a : glass) outlineArea(d, a);
        for (Area a : beads) {
            hatchArea(d, a, SectionView.HATCH_WOOD, 135);
            outlineArea(d, a);
        }
    }

    /**
     * Varčios laukai, kuriuos kerta vertikali tiesė {@code x = cx}: {apačia, viršus, tipas} (0 – filingas,
     * 1 – stiklas). Rėminėje varčioje – vidinis kontūras be vidinių skersinių; ištisinėje (laisvo dizaino) plokštėje –
     * tik stiklų išpjovos.
     */
    public static List<double[]> fields(DoorSpec s, DoorGeometry g, double cx) {
        List<double[]> out = new ArrayList<>();
        if (!s.framedLeaf()) {
            if (s.freeDesign()) {
                for (DesignElement e : s.design()) {
                    if (e.kind() != DesignElement.Kind.GLASS) continue;
                    double[] fp = e.footprint();
                    double lx = cx - g.leafLeft();
                    if (lx > fp[0] && lx < fp[2]) out.add(new double[] {g.leafBottom() + fp[1], g.leafBottom() + fp[3], 1});
                }
            }
            return out;
        }
        Outline in = LeafFrame.inner(s, g);
        if (in == null) return out;
        double[] sp = LeafFrame.span(in.flatten(2), cx, true);
        if (sp == null) return out;
        List<double[]> iv = new ArrayList<>();
        iv.add(sp);
        for (InnerBoard bd : LeafFrame.innerBoards(s, g)) {
            if (bd.vertical()) {
                if (Math.abs(g.leafLeft() + bd.pos() - cx) < bd.width() / 2) return out; // pjūvis eina per lentą
                continue;
            }
            double lo = bd.pos() - bd.width() / 2, hi = bd.pos() + bd.width() / 2;
            List<double[]> next = new ArrayList<>();
            for (double[] r : iv) {
                if (hi <= r[0] || lo >= r[1]) {
                    next.add(r);
                    continue;
                }
                if (lo > r[0]) next.add(new double[] {r[0], lo});
                if (hi < r[1]) next.add(new double[] {hi, r[1]});
            }
            iv = next;
        }
        for (double[] r : iv) {
            if (r[1] - r[0] < 1) continue;
            out.add(new double[] {r[0], r[1], glassAt(s, g, cx, (r[0] + r[1]) / 2) ? 1 : 0});
        }
        return out;
    }

    /** Ar varčios taške – stiklas (įstiklintos varčios stiklas ar laisvo dizaino stiklo elementas). */
    private static boolean glassAt(DoorSpec s, DoorGeometry g, double x, double y) {
        DoorGeometry.Rect gl = g.glass();
        if (gl != null && x > gl.x() && x < gl.x() + gl.w() && y > gl.y() && y < gl.y() + gl.h()) return true;
        if (!s.freeDesign()) return false;
        for (DesignElement e : s.design()) {
            if (e.kind() != DesignElement.Kind.GLASS) continue;
            double[] fp = e.footprint();
            double lx = x - g.leafLeft(), ly = y - g.leafBottom();
            if (lx > fp[0] && lx < fp[2] && ly > fp[1] && ly < fp[3]) return true;
        }
        return false;
    }

    static Area rect(double x1, double x2, double y1, double y2) {
        return new Area(new Rectangle2D.Double(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1)));
    }

    /** Stačiakampių sąjungos brūkšniuotė – po langelį tinklelyje iš visų kraštinių koordinačių. */
    static void hatchArea(Drawing d, Area a, double spacing, int angle) {
        TreeSet<Double> xs = new TreeSet<>(), ys = new TreeSet<>();
        for (double[] seg : segments(a)) {
            xs.add(seg[0]);
            xs.add(seg[2]);
            ys.add(seg[1]);
            ys.add(seg[3]);
        }
        List<Double> xl = new ArrayList<>(xs), yl = new ArrayList<>(ys);
        for (int i = 0; i + 1 < xl.size(); i++) {
            for (int j = 0; j + 1 < yl.size(); j++) {
                double x1 = xl.get(i), x2 = xl.get(i + 1), y1 = yl.get(j), y2 = yl.get(j + 1);
                if (x2 - x1 > 1e-6 && y2 - y1 > 1e-6 && a.contains((x1 + x2) / 2, (y1 + y2) / 2)) {
                    d.hatch(x1, y1, x2 - x1, y2 - y1, spacing, angle);
                }
            }
        }
    }

    static void outlineArea(Drawing d, Area a) {
        for (double[] seg : segments(a)) d.line(seg[0], seg[1], seg[2], seg[3], CONTOUR);
    }

    /** Ploto kontūro atkarpos {x1, y1, x2, y2} (stačiakampių sąjunga – tik tiesės). */
    private static List<double[]> segments(Area a) {
        List<double[]> out = new ArrayList<>();
        double[] c = new double[6];
        double sx = 0, sy = 0, px = 0, py = 0;
        for (PathIterator it = a.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(c)) {
                case PathIterator.SEG_MOVETO -> {
                    sx = px = c[0];
                    sy = py = c[1];
                }
                case PathIterator.SEG_LINETO -> {
                    out.add(new double[] {px, py, c[0], c[1]});
                    px = c[0];
                    py = c[1];
                }
                case PathIterator.SEG_CLOSE -> {
                    if (px != sx || py != sy) out.add(new double[] {px, py, sx, sy});
                    px = sx;
                    py = sy;
                }
                default -> {
                }
            }
        }
        return out;
    }

    /**
     * Pjūvio B–B žymė priekiniame vaizde: trumpos linijos virš angos ir po grindų matmenimis ties durų viduriu,
     * rodyklės – žiūrėjimo kryptis (į kairę).
     */
    public static void markOnFront(Drawing front, DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        double cx = cutX(g), top = topAtCenter(g.frameOutline(), cx);
        double topEdge = Math.max(top, front.bounds().maxY);
        double y1 = topEdge + front.paper(3), y0 = front.bounds().minY - front.paper(3);
        for (double[] m : new double[][] {{y1, y1 + front.paper(8)}, {y0 - front.paper(8), y0}}) {
            front.line(cx, m[0], cx, m[1], CONTOUR);
            double ya = m[0] == y1 ? m[1] - front.paper(1) : m[0] + front.paper(1);
            double len = front.paper(5), head = front.paper(1.5);
            front.line(cx, ya, cx - len, ya, CONTOUR);
            front.line(cx - len, ya, cx - len + head, ya + head / 2, CONTOUR);
            front.line(cx - len, ya, cx - len + head, ya - head / 2, CONTOUR);
            front.text(cx + front.paper(1.5), ya - front.paper(2.5), 5, "B", Align.LEFT, 0, true);
        }
    }
}
