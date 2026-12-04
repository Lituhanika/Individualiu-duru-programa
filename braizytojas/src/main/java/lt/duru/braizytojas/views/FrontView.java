package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.List;

import lt.duru.braizytojas.drawing.DesignShapes;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.util.Fmt;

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
        return g.reverse() ? s.get(Param.ARCH_REVEAL_B) : DoorGeometry.leafSideReveal(s);
    }

    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double w = g.frameW();
        double h = g.frameH();
        double p = g.profile();
        boolean arch = frontArchitrave(s, g);

        // Sienos anga ir stakta: už apvado esančios briaunos nematomos.
        LineStyle hidden = arch ? HIDDEN : THIN;
        double openTop = g.openingOutline().bounds()[3];
        double topY = openTop;
        if (g.shaped()) {
            // Nestačiakampės durys: visi kontūrai lygiagretūs staktos išoriniam.
            d.outline(g.frameOutline(), arch ? HIDDEN : CONTOUR, true);
            d.outline(g.frameOffset(p), s.falc() ? HIDDEN : THIN, true);
            if (arch) {
                double rv = frontReveal(s, g);
                double aw = s.get(Param.ARCH_W);
                var outer = g.frameOffset(p - rv - aw);
                var inner = g.frameOffset(p - rv);
                d.outline(outer, CONTOUR, true);
                d.outline(inner, CONTOUR, true);
                // Apvadų sujungimai kampuose
                for (int i = 2; i < outer.size(); i++) {
                    d.line(inner.vertex(i).x(), inner.vertex(i).y(), outer.vertex(i).x(), outer.vertex(i).y(), THIN);
                }
                topY = Math.max(topY, outer.bounds()[3]);
            }
            d.outline(g.leafOutline(), CONTOUR, false);
            String label = g.custom() ? "Laisvas kontūras: anga " + Fmt.mm(g.openingW()) + " × " + Fmt.mm(g.openingH())
                    : "Arka: pakilimas " + Fmt.mm(g.archRise()) + ", R " + Fmt.mm(g.archR());
            d.text(w / 2, topY + d.paper(3), 2.5, label, Align.CENTER);
        } else {
            d.polyline(arch ? HIDDEN : CONTOUR, 0, 0, 0, h, w, h, w, 0);
            d.polyline(s.falc() ? HIDDEN : THIN, p, 0, p, h - p, w - p, h - p, w - p, 0);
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
            d.rect(g.leafLeft(), g.leafBottom(), g.leafW(), g.leafH(), CONTOUR);
        }

        // Slenkstis: medinis – tarp staktos šonų grindų lygyje, nuleidžiamas – varčios apačioje (nematomas)
        if (s.threshold() == Threshold.WOOD) {
            d.rect(g.profile(), 0, g.frameW() - 2 * g.profile(), s.get(Param.THRESHOLD_H), CONTOUR);
        } else if (s.threshold() == Threshold.DROP) {
            d.rect(g.leafLeft() + 10, g.leafBottom() + 4, g.leafW() - 20, 26, HIDDEN);
        }

        // Laisvas dizainas
        if (s.freeDesign()) design(d, s, g.leafLeft(), g.leafBottom());

        // Varčios konstrukcija: karkaso lentos (statramsčiai, skersiniai) ir filingai su profiliu
        LeafFrame.draw(d, s, g, THIN);
        if (g.glass() != null) {
            Rect gl = g.glass();
            // Įstiklinimo žymėjimas – dvi trumpos įstrižos linijos.
            double cx = gl.x() + gl.w() / 2, cy = gl.y() + gl.h() / 2, a = Math.min(gl.w(), gl.h()) * 0.18;
            d.line(cx - a, cy - a * 0.2, cx + a * 0.2, cy + a, THIN);
            d.line(cx - a * 0.2, cy - a, cx + a, cy + a * 0.2, THIN);
        }

        // Furnitūra pagal pasirinktus tipus
        HardwareSymbols.hinges(d, s, g);
        HardwareSymbols.handleAndLock(d, s, g, false);
        double ry = g.handleY();

        // Varstymo trikampis: viršūnė – rankenos pusėje, pagrindas – vyrių pusėje.
        LineStyle tri = g.reverse() ? HIDDEN : THIN;
        double mid = g.leafBottom() + g.leafH() / 2;
        d.line(g.hingeEdgeX(), g.leafBottom(), g.handleEdgeX(), mid, tri);
        d.line(g.hingeEdgeX(), g.leafTop(), g.handleEdgeX(), mid, tri);

        // Grindys
        double fl = -250, fr = w + 250;
        d.line(fl, 0, fr, 0, CONTOUR);
        d.hatch(fl, -d.paper(1.5), fr - fl, d.paper(1.5), 1, 45);

        // Išoriniai vaizdo kraštai (anga arba apvadai)
        double rv = frontReveal(s, g), aw = s.get(Param.ARCH_W);
        double edgeR = Math.max(w, arch ? w - p + rv + aw : 0);
        double edgeL = Math.min(0, arch ? p - rv - aw : 0);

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
        // Spustelėjus matmenį keičiama anga tiek pat (tarpai išlieka)
        d.edit(Param.OPENING_W).dimH(g.leafLeft(), g.leafRight(), g.leafBottom(), -t * 1.3);
        d.edit(Param.OPENING_W).dimH(0, w, 0, -t * 2.3);

        // Dešinėje: varčios, staktos ir angos aukščiai
        double right = edgeR + d.paper(5);
        int tier = 1;
        if (!g.hingeLeft()) {
            // Rankena kairėje – jos aukštis kairėje pusėje; vyriai – dešinėje.
            hingeDims(d, s, g, right + t * tier++, w - p);
        }
        d.edit(Param.OPENING_H).dimV(g.leafBottom(), g.leafApex(), g.leafRight(), right + t * tier++);
        d.edit(Param.OPENING_H).dimV(0, h, w, right + t * tier++);

        // Kairėje: vyrių padėtys arba rankenos aukštis
        double leftEdge = edgeL - d.paper(5);
        if (g.hingeLeft()) {
            hingeDims(d, s, g, leftEdge - t, p);
        }
        return d;
    }

    /** Laisvo dizaino elementai priekiniame vaizde; (ox, oy) – varčios kairysis apatinis kampas. */
    static void design(Drawing d, DoorSpec s, double ox, double oy) {
        double molding = 15;
        for (lt.duru.braizytojas.model.DesignElement e : s.design()) {
            switch (e.kind()) {
                case PANEL -> {
                    DesignShapes.outline(d, e, ox, oy, 0, THIN);
                    if (e.width() > 3 * molding && e.height() > 3 * molding) DesignShapes.outline(d, e, ox, oy, molding, THIN);
                }
                case GLASS -> {
                    DesignShapes.outline(d, e, ox, oy, 0, THIN);
                    // Stiklajuostė – vidinis kraštas
                    if (e.attrs().beads()) DesignShapes.outline(d, e, ox, oy, e.attrs().beadW(), THIN);
                    double cx = ox + e.x() + e.w() / 2, cy = oy + e.y() + e.h() * 0.45, a = Math.min(e.width(), e.height()) * 0.18;
                    d.line(cx - a, cy - a * 0.2, cx + a * 0.2, cy + a, THIN);
                    d.line(cx - a * 0.2, cy - a, cx + a, cy + a * 0.2, THIN);
                }
                case GROOVE -> DesignShapes.groove(d, e, ox, oy, lt.duru.braizytojas.drawing.LineStyle.GROOVE);
                case STRIP, INSERT -> DesignShapes.outline(d, e, ox, oy, 0, THIN);
                case PROFILE -> {
                    if (e.shape() == lt.duru.braizytojas.model.DesignElement.Shape.LINE) {
                        DesignShapes.groove(d, e, ox, oy, THIN);
                    } else {
                        DesignShapes.outline(d, e, ox, oy, 0, THIN);
                        DesignShapes.outline(d, e, ox, oy, e.tool(), THIN);
                    }
                }
                case HANDLE -> DesignShapes.outline(d, e, ox, oy, 0, lt.duru.braizytojas.drawing.LineStyle.CONTOUR);
            }
        }
    }

    /**
     * Vyrių padėčių matmenų grandinė: nuo varčios apačios iki kiekvieno vyrio apačios, viršutinio vyrio
     * aukštis ir atstumas iki varčios viršaus.
     */
    private static void hingeDims(Drawing d, DoorSpec s, DoorGeometry g, double x, double featureX) {
        List<Double> hc = g.hingeCenters();
        double half = g.hingeLen() / 2;
        double prev = g.leafBottom();
        // Tolygiai išdėstytų vyrių atstumai nuo varčios kraštų keičiami spustelėjus (atskiros padėtys – braižymo lange)
        boolean uniform = s.hingeHeights().isEmpty();
        for (int i = 0; i < hc.size(); i++) {
            double c = hc.get(i);
            if (i == 0 && uniform) d.edit(Param.HINGE_BOTTOM);
            d.dimV(featureX, prev, featureX, c - half, x, null);
            prev = c - half;
        }
        double topHinge = hc.get(hc.size() - 1) + half;
        d.edit(Param.HINGE_LEN).dimV(featureX, prev, featureX, topHinge, x, null);
        if (uniform) d.edit(Param.HINGE_TOP);
        d.dimV(featureX, topHinge, featureX, g.leafTop(), x, null);
    }

    /** Žiūrėjimo krypties rodyklė (žemyn – į pjūvio plokštumą iš viršaus). */
    private static void sectionArrow(Drawing d, double x, double y) {
        double len = d.paper(5), head = d.paper(1.5);
        d.line(x, y, x, y - len, CONTOUR);
        d.line(x, y - len, x - head / 2, y - len + head, CONTOUR);
        d.line(x, y - len, x + head / 2, y - len + head, CONTOUR);
    }
}
