package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Param;

/**
 * Priekinis durų vaizdas su matmenimis. Koordinatės – modelio mm (x nuo kairiojo staktos krašto,
 * y nuo grindų). Matomos briaunos – storos, už apvado esančios – brūkšninės.
 */
public final class FrontView {
    /** Atstumas tarp matmenų eilių popieriuje, mm. */
    static final double TIER = 8;

    private FrontView() {
    }

    /** Ar apvadas matomas priekiniame vaizde (žiūrovo pusėje). */
    static boolean frontArchitrave(DoorSpec s, DoorGeometry g) {
        return s.architraves() == Architraves.BOTH || (s.architraves() == Architraves.ONE && !g.reverse());
    }

    /** Matoma staktos juosta žiūrovo (priekinėje) pusėje. */
    static double frontReveal(DoorSpec s, DoorGeometry g) {
        return g.reverse() ? s.get(Param.ARCH_REVEAL_B) : s.get(Param.ARCH_REVEAL);
    }

    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double w = g.frameW();
        double h = g.frameH();
        double p = g.profile();
        double mg = g.mountGap();
        boolean arch = frontArchitrave(s, g);

        // Sienos anga ir stakta: už apvado esančios briaunos nematomos.
        LineStyle hidden = arch ? HIDDEN : THIN;
        d.polyline(hidden, -mg, 0, -mg, h + mg, w + mg, h + mg, w + mg, 0);
        d.polyline(arch ? HIDDEN : CONTOUR, 0, 0, 0, h, w, h, w, 0);
        d.polyline(g.rebated() ? HIDDEN : THIN, p, 0, p, h - p, w - p, h - p, w - p, 0);

        double topY = h + mg;
        if (arch) {
            double rv = frontReveal(s, g);
            double aw = s.get(Param.ARCH_W);
            double xli = p - rv, xlo = xli - aw, xri = w - p + rv, xro = xri + aw;
            double yi = h - p + rv, yo = yi + aw;
            d.polyline(CONTOUR, xlo, 0, xlo, yo, xro, yo, xro, 0);
            d.polyline(CONTOUR, xli, 0, xli, yi, xri, yi, xri, 0);
            d.line(xli, yi, xlo, yo, THIN);
            d.line(xri, yi, xro, yo, THIN);
            topY = Math.max(topY, yo);
        }

        // Varčia ir jos konstrukcija
        d.rect(g.leafLeft(), g.leafBottom(), g.leafW(), g.leafH(), CONTOUR);
        double molding = 15;
        for (Rect r : g.panels()) {
            d.rect(r.x(), r.y(), r.w(), r.h(), THIN);
            if (r.w() > 3 * molding && r.h() > 3 * molding) {
                d.rect(r.x() + molding, r.y() + molding, r.w() - 2 * molding, r.h() - 2 * molding, THIN);
            }
        }
        if (g.glass() != null) {
            Rect gl = g.glass();
            d.rect(gl.x(), gl.y(), gl.w(), gl.h(), THIN);
            // Įstiklinimo žymėjimas – dvi trumpos įstrižos linijos.
            double cx = gl.x() + gl.w() / 2, cy = gl.y() + gl.h() / 2, a = Math.min(gl.w(), gl.h()) * 0.18;
            d.line(cx - a, cy - a * 0.2, cx + a * 0.2, cy + a, THIN);
            d.line(cx - a * 0.2, cy - a, cx + a, cy + a * 0.2, THIN);
        }

        // Furnitūra pagal pasirinktus tipus
        HardwareSymbols.hinges(d, s, g);
        HardwareSymbols.handleAndLock(d, s, g, false);
        double ry = g.handleY();

        // Varstymo trikampis: viršūnė – vyrių pusėje; brūkšninis – atsidaro nuo žiūrovo.
        LineStyle tri = g.reverse() ? HIDDEN : THIN;
        double mid = g.leafBottom() + g.leafH() / 2;
        d.line(g.handleEdgeX(), g.leafBottom(), g.hingeEdgeX(), mid, tri);
        d.line(g.handleEdgeX(), g.leafTop(), g.hingeEdgeX(), mid, tri);

        // Grindys
        double fl = -mg - 250, fr = w + mg + 250;
        d.line(fl, 0, fr, 0, CONTOUR);
        d.hatch(fl, -d.paper(1.5), fr - fl, d.paper(1.5), 1, 45);

        // Išoriniai vaizdo kraštai (anga arba apvadai)
        double rv = frontReveal(s, g), aw = s.get(Param.ARCH_W);
        double edgeR = Math.max(w + mg, arch ? w - p + rv + aw : 0);
        double edgeL = Math.min(-mg, arch ? p - rv - aw : 0);

        // Pjūvio A–A žymė iškart už vaizdo kraštų, matmenų eilės – toliau.
        double sy = s.get(Param.SECTION_Y);
        double markL = edgeL - d.paper(10), markR = edgeR + d.paper(10);
        d.line(markL, sy, markL + d.paper(8), sy, CONTOUR);
        d.line(markR - d.paper(8), sy, markR, sy, CONTOUR);
        sectionArrow(d, markL + d.paper(1), sy);
        sectionArrow(d, markR - d.paper(1), sy);
        d.text(markL + d.paper(1), sy + d.paper(1.5), 5, "A", Align.CENTER, 0, true);
        d.text(markR - d.paper(1), sy + d.paper(1.5), 5, "A", Align.CENTER, 0, true);

        // Matmenys apačioje: varčia, stakta, anga
        double t = d.paper(TIER);
        d.dimH(g.leafLeft(), g.leafRight(), g.leafBottom(), -t * 1.3);
        d.dimH(0, w, 0, -t * 2.3);
        d.dimH(-mg, w + mg, 0, -t * 3.3);

        // Dešinėje: varčios, staktos ir angos aukščiai
        double right = edgeR + d.paper(5);
        int tier = 1;
        if (!g.hingeLeft()) {
            // Rankena kairėje – jos aukštis kairėje pusėje; vyriai – dešinėje.
            hingeDims(d, g, right + t * tier++, w - p);
        } else {
            d.dimV(g.handleEdgeX(), 0, g.handleEdgeX(), ry, right + t * tier++, null);
        }
        d.dimV(g.leafBottom(), g.leafTop(), g.leafRight(), right + t * tier++);
        d.dimV(0, h, w, right + t * tier++);
        d.dimV(0, h + mg, w + mg, right + t * tier);

        // Kairėje: vyrių padėtys arba rankenos aukštis
        double leftEdge = edgeL - d.paper(5);
        if (g.hingeLeft()) {
            hingeDims(d, g, leftEdge - t, p);
        } else {
            d.dimV(g.handleEdgeX(), 0, g.handleEdgeX(), ry, leftEdge - t, null);
        }
        return d;
    }

    /** Vyrių padėčių matmenys nuo varčios viršaus ir apačios. */
    private static void hingeDims(Drawing d, DoorGeometry g, double x, double featureX) {
        List<Double> hc = g.hingeCenters();
        double half = g.hingeLen() / 2;
        double topHinge = hc.get(hc.size() - 1) + half;
        double bottomHinge = hc.get(0) - half;
        d.dimV(featureX, topHinge, featureX, g.leafTop(), x, null);
        d.dimV(featureX, g.leafBottom(), featureX, bottomHinge, x, null);
        d.dimV(featureX, bottomHinge, featureX, bottomHinge + g.hingeLen(), x, null);
    }

    /** Žiūrėjimo krypties rodyklė (žemyn – į pjūvio plokštumą iš viršaus). */
    private static void sectionArrow(Drawing d, double x, double y) {
        double len = d.paper(5), head = d.paper(1.5);
        d.line(x, y, x, y - len, CONTOUR);
        d.line(x, y - len, x - head / 2, y - len + head, CONTOUR);
        d.line(x, y - len, x + head / 2, y - len + head, CONTOUR);
    }
}
