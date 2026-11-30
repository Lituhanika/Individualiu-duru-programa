package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.util.Fmt;

/**
 * Horizontalus pjūvis A–A (vaizdas iš viršaus). x – kaip priekiniame vaizde, y – per sienos storį
 * nuo priekinės plokštumos (žiūrovo pusė apačioje). Perpjautos detalės – storu kontūru su brūkšniuote:
 * siena 45°, mediena 135°.
 */
public final class SectionView {
    /** Pavaizduojamas sienos ruožas abipus angos, mm. */
    static final double WALL_EXT = 300;
    static final double HATCH_WALL = 2.5;
    static final double HATCH_WOOD = 1.2;
    static final double HATCH_LEAF = 2;

    private SectionView() {
    }

    /** Apvadų padėtys pjūvyje: y intervalai [nuo, iki]. */
    static List<double[]> architraveRows(DoorSpec s, DoorGeometry g) {
        List<double[]> rows = new ArrayList<>();
        double at = s.get(Param.ARCH_T);
        boolean both = s.architraves() == Architraves.BOTH;
        boolean one = s.architraves() == Architraves.ONE;
        // Trečias elementas – matoma staktos juosta toje pusėje (varčios pusė – A, kita – B).
        double rvA = s.get(Param.ARCH_REVEAL), rvB = s.get(Param.ARCH_REVEAL_B);
        if (both || (one && !g.reverse())) rows.add(new double[] {-at, 0, g.reverse() ? rvB : rvA});
        if (both || (one && g.reverse())) rows.add(new double[] {g.depth(), g.depth() + at, g.reverse() ? rvA : rvB});
        return rows;
    }

    /** Užlaidos išpjovos staktoje gylis (per sienos storį). */
    static double notchDepth(DoorGeometry g) {
        return g.lipT() + g.gapSide();
    }

    /** Pjūvio geometrija be matmenų; {@code withSwing} – rodyti atidarytą varčią ir varstymo lanką. */
    public static Drawing base(DoorSpec s, double k, boolean withSwing) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double w = g.frameW();
        double p = g.profile();
        double dep = g.depth();
        double mg = g.mountGap();

        // Sienos su nutraukimo linijomis
        for (double x0 : new double[] {-mg - WALL_EXT, w + mg}) {
            boolean left = x0 < 0;
            double inner = left ? -mg : w + mg;
            double outer = left ? -mg - WALL_EXT : w + mg + WALL_EXT;
            d.hatch(Math.min(inner, outer), 0, WALL_EXT, dep, HATCH_WALL, 45);
            d.line(outer, 0, inner, 0, CONTOUR);
            d.line(outer, dep, inner, dep, CONTOUR);
            d.line(inner, 0, inner, dep, CONTOUR);
            d.breakLineV(outer, 0, dep);
        }

        // Stakta ir išlaidos (užlaidinėje staktoje – išpjova varčios užlaidai)
        if (g.rebated()) {
            double nd = notchDepth(g);
            double notchW = g.lap() + g.gapSide();
            // y0/y1 – išpjovos ribos per sienos storį varčios plokštumoje
            double y0 = g.reverse() ? dep - nd : 0, y1 = g.reverse() ? dep : nd;
            double solidY0 = g.reverse() ? 0 : nd, solidY1 = g.reverse() ? dep - nd : dep;
            for (boolean left : new boolean[] {true, false}) {
                double outer = left ? 0 : w;
                double inner = left ? p : w - p;
                double notch = left ? p - notchW : w - p + notchW;
                double a = Math.min(outer, notch), b = Math.max(outer, notch);
                d.hatch(a, 0, b - a, dep, HATCH_WOOD, 135);
                d.hatch(Math.min(notch, inner), solidY0, notchW, solidY1 - solidY0, HATCH_WOOD, 135);
                // Kontūras
                d.line(outer, 0, outer, dep, CONTOUR);
                d.line(outer, 0, g.reverse() ? inner : notch, 0, CONTOUR);
                d.line(outer, dep, g.reverse() ? notch : inner, dep, CONTOUR);
                double yIn0 = g.reverse() ? 0 : nd, yIn1 = g.reverse() ? dep - nd : dep;
                d.line(inner, yIn0, inner, yIn1, CONTOUR);
                double yStep = g.reverse() ? dep - nd : nd;
                d.line(notch, yStep, inner, yStep, CONTOUR);
                d.line(notch, y0, notch, y1, CONTOUR);
            }
        } else {
            for (double x0 : new double[] {0, w - p}) {
                d.hatch(x0, 0, p, dep, HATCH_WOOD, 135);
                d.rect(x0, 0, p, dep, CONTOUR);
            }
            for (double x0 : new double[] {p, w - p - g.stopW()}) {
                d.hatch(x0, g.stopFrontY(), g.stopW(), g.stopT(), HATCH_WOOD, 135);
                d.rect(x0, g.stopFrontY(), g.stopW(), g.stopT(), CONTOUR);
            }
        }

        // Apvadai
        double aw = s.get(Param.ARCH_W);
        for (double[] row : architraveRows(s, g)) {
            double rv = row[2];
            for (double x0 : new double[] {p - rv - aw, w - p + rv}) {
                d.hatch(x0, row[0], aw, row[1] - row[0], HATCH_WOOD, 135);
                d.rect(x0, row[0], aw, row[1] - row[0], CONTOUR);
            }
        }

        // Uždaryta varčia
        if (g.rebated()) {
            double t = g.leafT(), lip = g.lipT();
            double bl = p + g.gapSide(), br = w - p - g.gapSide();
            double l0 = g.leafLeft(), r0 = g.leafRight();
            // Varčios plokštuma varstymo pusėje: priekyje (y = 0) arba gale (y = sienos storis)
            double f = g.reverse() ? dep : 0, sgn = g.reverse() ? -1 : 1;
            d.hatch(bl, Math.min(f, f + sgn * t), br - bl, t, HATCH_LEAF, 45);
            d.hatch(l0, Math.min(f, f + sgn * lip), bl - l0, lip, HATCH_LEAF, 45);
            d.hatch(br, Math.min(f, f + sgn * lip), r0 - br, lip, HATCH_LEAF, 45);
            d.polyline(CONTOUR, l0, f, r0, f, r0, f + sgn * lip, br, f + sgn * lip, br, f + sgn * t,
                    bl, f + sgn * t, bl, f + sgn * lip, l0, f + sgn * lip, l0, f);
        } else {
            d.hatch(g.leafLeft(), g.leafFrontY(), g.leafW(), g.leafT(), HATCH_LEAF, 45);
            d.rect(g.leafLeft(), g.leafFrontY(), g.leafW(), g.leafT(), CONTOUR);
        }

        // Matomo vyrio ašis
        if (s.hingeType().visible) d.circle(g.pivotX(), g.pivotY(), 7, THIN);

        if (withSwing) {
            // Varčia atidaryta 90° apie vyrių ašį ir varstymo lankas.
            double px = g.pivotX();
            double py = g.pivotY();
            double t = g.leafT();
            double lw = g.leafW();
            double x0 = g.hingeLeft() ? px : px - t;
            double y0 = g.reverse() ? py : py - lw;
            d.rect(x0, y0, t, lw, THIN);
            double closedDir = g.hingeLeft() ? 0 : 180;
            double openDir = g.reverse() ? 90 : 270;
            double start = (closedDir + 90) % 360 == openDir ? closedDir : openDir;
            d.arc(px, py, lw, start, (start + 90) % 360, HIDDEN);
        }
        return d;
    }

    /** Pjūvis su bendraisiais matmenimis ir mazgo B žyme. */
    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = base(s, k, true);
        double w = g.frameW();
        double p = g.profile();
        double dep = g.depth();
        double mg = g.mountGap();
        double t = d.paper(FrontView.TIER);
        double at = s.get(Param.ARCH_T);

        // Matmenys dedami priešingoje pusėje nei atidaryta varčia.
        boolean above = !g.reverse();
        double edge = above ? dep + (architraveRows(s, g).stream().anyMatch(r -> r[0] >= dep) ? at : 0) + d.paper(2)
                : -(architraveRows(s, g).stream().anyMatch(r -> r[1] <= 0) ? at : 0) - d.paper(2);
        double dirY = above ? 1 : -1;
        double featY = above ? dep : 0;
        double sw = g.rebated() ? 0 : g.stopW();
        double clearA = g.hingeLeft() ? Math.max(g.leafLeft() + g.leafT(), p + sw) : p + sw;
        double clearB = g.hingeLeft() ? w - p - sw : Math.min(g.leafRight() - g.leafT(), w - p - sw);
        d.dimH(clearA, featY, clearB, featY, edge + dirY * t, Fmt.mm(clearB - clearA) + " praėjimas");
        d.edit(Param.OPENING_W).dimH(0, featY, w, featY, edge + dirY * t * 2, null);
        d.edit(Param.OPENING_W).dimH(-mg, featY, w + mg, featY, edge + dirY * t * 3, null);
        d.edit(Param.WALL).dimV(-mg - WALL_EXT, 0, -mg - WALL_EXT, dep, -mg - WALL_EXT - d.paper(4), null);

        // Mazgo B žymė aplink kairįjį staktos statramstį.
        double r = Math.max(dep, s.get(Param.ARCH_W) + mg + p) * 0.75;
        double cx = (p - s.get(Param.ARCH_W) - mg) / 2 + p / 2;
        d.circle(cx, dep / 2, r, THIN);
        d.text(cx - r * 0.75, dep / 2 + r * 0.75, 5, "B", Align.RIGHT, 0, true);
        return d;
    }
}
