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
        return DoorGeometry.archReveal(s);
    }

    public static Drawing build(DoorSpec s, double k) {
        return build(s, k, true);
    }

    /** {@code detailMarks} – rodyti mazgo C žymę (DXF eksporte mazgų nėra). */
    public static Drawing build(DoorSpec s, double k, boolean detailMarks) {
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
            if (arch && lt.duru.braizytojas.model.Trim.active(s)) {
                // Durys su langais: apvadai visam gaminiui, siūlėse (ir lenktose) – vienas apvadas
                for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(s)) {
                    d.outline(pc.shape(), CONTOUR, false);
                    topY = Math.max(topY, pc.shape().bounds()[3]);
                }
            } else if (arch) {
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
            if (!g.pair()) d.outline(g.leafOutline(), CONTOUR, false);
            String label = g.custom() ? "Laisvas kontūras: anga " + Fmt.mm(g.openingW()) + " × " + Fmt.mm(g.openingH())
                    : "Arka: pakilimas " + Fmt.mm(g.archRise()) + ", R " + Fmt.mm(g.archR());
            // Virš visko: durų, langų virš jų ir jų pločio matmenų
            double labelY = topY;
            for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
                double[] b = u.bounds();
                double ext = s.architraves() == lt.duru.braizytojas.model.Options.Architraves.NONE ? 0
                        : Math.max(0, s.get(Param.ARCH_W) - Math.min(u.profile(), DoorGeometry.ARCH_ON_FRAME));
                if (b[1] > 0.5) labelY = Math.max(labelY, b[3] + ext + d.paper(TIER) * 1.4);
            }
            d.text(w / 2, labelY + d.paper(3), 2.5, label, Align.CENTER);
        } else {
            d.polyline(arch ? HIDDEN : CONTOUR, 0, 0, 0, h, w, h, w, 0);
            d.polyline(s.falc() ? HIDDEN : THIN, p, 0, p, h - p, w - p, h - p, w - p, 0);
            if (arch && lt.duru.braizytojas.model.Trim.active(s)) {
                // Durys su langais: apvadai visam gaminiui, siūlėse – vienas apvadas
                for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(s)) {
                    d.outline(pc.shape(), CONTOUR, false);
                    topY = Math.max(topY, pc.shape().bounds()[3]);
                }
            } else if (arch) {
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
            if (!g.pair()) d.rect(g.leafLeft(), g.leafBottom(), g.leafW(), g.leafH(), CONTOUR);
        }

        // Slenkstis: medinis – tarp staktos šonų grindų lygyje
        if (s.threshold().wood()) {
            d.rect(g.profile(), 0, g.frameW() - 2 * g.profile(), s.get(Param.THRESHOLD_H), CONTOUR);
        }

        // Varčios (dvivėrėse – aktyvioji ir pasyvioji, kiekviena su savo dizainu ir furnitūra)
        for (DoorSpec ls : s.leafSpecs()) leaf(d, ls, DoorGeometry.of(ls), g);

        // Langai šalia durų – kiekvienas su savo stakta
        double[] wb = windowsBounds(s, 0, 0, w, h);
        boolean winArch = arch && lt.duru.braizytojas.model.Trim.active(s);
        for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) window(d, u, winArch ? HIDDEN : CONTOUR);

        // Grindys
        double fl = Math.min(-250, wb[0] - 250), fr = Math.max(w + 250, wb[2] + 250);
        d.line(fl, 0, fr, 0, CONTOUR);
        d.hatch(fl, -d.paper(1.5), fr - fl, d.paper(1.5), 1, 45);

        // Išoriniai vaizdo kraštai (anga arba apvadai)
        double rv = frontReveal(s, g), aw = s.get(Param.ARCH_W);
        double t0 = d.paper(TIER);
        boolean winL = wb[0] < -0.5, winR = wb[2] > w + 0.5;
        double edgeR = Math.max(Math.max(w, arch ? w - p + rv + aw : 0), winR ? wb[2] + t0 * 1.6 : wb[2]);
        double edgeL = Math.min(Math.min(0, arch ? p - rv - aw : 0), winL ? wb[0] - t0 * 1.6 : wb[0]);

        // Pjūvio A–A žymė iškart už vaizdo kraštų, matmenų eilės – toliau.
        double sy = s.get(Param.SECTION_Y);
        double markL = edgeL - d.paper(10), markR = edgeR + d.paper(10);
        d.line(markL, sy, markL + d.paper(8), sy, CONTOUR);
        d.line(markR - d.paper(8), sy, markR, sy, CONTOUR);
        sectionArrow(d, markL + d.paper(1), sy);
        sectionArrow(d, markR - d.paper(1), sy);
        d.text(markL + d.paper(1), sy + d.paper(1.5), 5, "A", Align.CENTER, 0, true);
        d.text(markR - d.paper(1), sy + d.paper(1.5), 5, "A", Align.CENTER, 0, true);

        // Mazgo C (pjūvis per varčios apačią) žymė varčios viduryje prie grindų
        double cr = d.paper(5), ccx = (g.leafLeft() + g.leafRight()) / 2;
        if (detailMarks) {
            d.circle(ccx, g.leafBottom(), cr, THIN);
            d.text(ccx + cr * 0.8, g.leafBottom() + cr * 0.8, 5, "C", Align.LEFT, 0, true);
        }

        // Matmenys – tik angos plotis ir aukštis (keičiami spustelėjus)
        double t = d.paper(TIER);
        d.edit(Param.OPENING_W).dimH(0, w, 0, -t * 1.3);
        d.edit(Param.OPENING_H).dimV(0, h, w, markR + d.paper(5));
        windowDims(d, s, w, h, markR + d.paper(5), -t * 1.3);
        return d;
    }

    /**
     * Viena varčia: dvivėrėse – matoma dalis ir po aktyviosios užlaida esantis kraštas, dizainas, karkasas,
     * furnitūra ir varstymo trikampis. {@code active} – aktyviosios varčios geometrija (spynai prieš pasyviąją).
     */
    static void leaf(Drawing d, DoorSpec s, DoorGeometry g, DoorGeometry active) {
        if (g.pair()) {
            d.outline(g.visibleOutline(), CONTOUR, false);
            // Pasyviosios varčios kraštas po aktyviosios užlaida
            if (g.passive()) d.line(g.handleEdgeX(), g.leafBottom(), g.handleEdgeX(), g.meetTop(), HIDDEN);
        }
        if (s.threshold() == Threshold.DROP) {
            d.rect(g.visLeft() + 10, g.leafBottom() + 4, g.visibleW() - 20, 26, HIDDEN);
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
        if (g.passive()) HardwareSymbols.passiveHardware(d, s, g, active);
        else HardwareSymbols.handleAndLock(d, s, g, false);

        // Varstymo trikampis: viršūnė – rankenos pusėje, pagrindas – vyrių pusėje.
        LineStyle tri = g.reverse() ? HIDDEN : THIN;
        double mid = g.leafBottom() + g.leafH() / 2;
        double he = g.hingeLeft() ? g.visLeft() : g.visRight(), oe = g.hingeLeft() ? g.visRight() : g.visLeft();
        d.line(he, g.leafBottom(), oe, mid, tri);
        d.line(he, g.leafTop(), oe, mid, tri);
    }

    /** Visų gaminio dalių (durų staktos {@code x0..x1, y0..y1} ir langų) ribos {minX, minY, maxX, maxY}. */
    public static double[] windowsBounds(DoorSpec s, double x0, double y0, double x1, double y1) {
        double[] r = {x0, y0, x1, y1};
        for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
            double[] b = u.bounds();
            r[0] = Math.min(r[0], b[0]);
            r[1] = Math.min(r[1], b[1]);
            r[2] = Math.max(r[2], b[2]);
            r[3] = Math.max(r[3], b[3]);
        }
        return r;
    }

    /** Langas: staktos išorinis ir vidinis kontūrai, stiklajuostės ir stiklo žymėjimas. */
    static void window(Drawing d, lt.duru.braizytojas.model.WindowUnit u, LineStyle outer) {
        d.outline(u.outline(), outer, u.y() < 0.5);
        lt.duru.braizytojas.model.Outline in = u.opening();
        d.outline(in, THIN, false);
        double[] ib = in.bounds();
        // Stiklajuostė – staktos falce, lygiai su angos kraštu
        double bw = lt.duru.braizytojas.model.WindowUnit.BEAD_W, rest = u.profile() - bw;
        if (rest > 1) d.outline(u.outline().offset(rest, rest), THIN, false);
        double cx = (ib[0] + ib[2]) / 2, cy = (ib[1] + ib[3]) / 2, a = Math.min(ib[2] - ib[0], ib[3] - ib[1]) * 0.18;
        if (u.free()) {
            // Trikampiame ar nuožulniame lange gabaritų vidurys gali būti ant staktos
            double[] m = in.centroid();
            if (in.contains(m[0], m[1])) {
                cx = m[0];
                cy = m[1];
            }
        }
        java.util.List<lt.duru.braizytojas.model.GlassBars.Piece> bars = u.barPieces();
        if (!bars.isEmpty()) {
            for (double[] l : lt.duru.braizytojas.model.GlassBars.edges(bars)) d.line(l[0], l[1], l[2], l[3], THIN);
            // Stiklo ženklas – viduriniame langelyje
            double[] c = u.bars().middleCell(ib);
            cx = c[0];
            cy = c[1];
            a = Math.min(c[2], c[3]) * 0.18;
        }
        d.line(cx - a, cy - a * 0.2, cx + a * 0.2, cy + a, THIN);
        d.line(cx - a * 0.2, cy - a, cx + a, cy + a * 0.2, THIN);
    }

    /**
     * Langų matmenys: ant grindų stovinčių langų pločiai – grandinėje su durų pločiu ({@code yd}), aukščiai – prie
     * išorinio šono; virš durų esančių langų aukščiai – grandinėje su durų aukščiu ({@code xd}), pločiai – virš jų.
     * Jei langų yra – ir viso gaminio plotis bei aukštis.
     */
    static void windowDims(Drawing d, DoorSpec s, double w, double h, double xd, double yd) {
        if (s.windows().isEmpty()) return;
        double t = d.paper(TIER);
        double[] all = windowsBounds(s, 0, 0, w, h);
        boolean any = false, fullRight = false, lowAbove = false;
        // Matmenys – už lango apvadų (jų dalis už staktos)
        double ext = s.architraves() == lt.duru.braizytojas.model.Options.Architraves.NONE ? 0 : s.get(Param.ARCH_W);
        for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
            double[] b = u.bounds();
            double off = t * 0.8 + Math.max(0, ext - Math.min(u.profile(), DoorGeometry.ARCH_ON_FRAME));
            // Ne ant grindų – virš durų (ir virš arkinių durų pečių, kai apačia žemiau arkos viršūnės)
            boolean above = b[1] > 0.5;
            if (above) {
                // Virš durų: aukštis grandinėje su durų aukščiu (jei prasideda žemiau durų viršaus – kitoje eilėje),
                // plotis – virš lango
                boolean low = b[1] < h - 0.5;
                lowAbove |= low;
                d.dimV(b[2], b[1], b[2], b[3], low ? xd + t : xd, null);
                d.dimH(b[0], b[3], b[2], b[3], b[3] + off, null);
            } else {
                d.dimH(b[0], b[1], b[2], b[1], yd, null);
                boolean left = b[2] <= 0.5;
                double x = left ? b[0] - off : b[2] + off;
                d.dimV(left ? b[0] : b[2], b[1], left ? b[0] : b[2], b[3], x, null);
                // Dešiniausias langas per visą aukštį – bendras aukštis būtų toks pat
                if (!left && b[2] >= all[2] - 0.5 && b[3] >= all[3] - 0.5) fullRight = true;
            }
            any = true;
        }
        if (any) {
            d.dimH(all[0], 0, all[2], 0, yd - t, null);
            if (all[3] > h + 0.5 && !fullRight) d.dimV(all[2], 0, all[2], all[3], xd + (lowAbove ? 2 : 1) * t, null);
        }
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
                    if (!e.barPieces().isEmpty()) {
                        // Stiklo ženklas – viduriniame langelyje
                        DesignShapes.bars(d, e, ox, oy, THIN);
                        double[] c = e.attrs().bars().middleCell(e.clearBounds()), q = new double[2];
                        e.rotation().transform(c, 0, q, 0, 1);
                        cx = ox + q[0];
                        cy = oy + q[1];
                        a = Math.min(c[2], c[3]) * 0.18;
                    }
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


    /** Žiūrėjimo krypties rodyklė (žemyn – į pjūvio plokštumą iš viršaus). */
    private static void sectionArrow(Drawing d, double x, double y) {
        double len = d.paper(5), head = d.paper(1.5);
        d.line(x, y, x, y - len, CONTOUR);
        d.line(x, y - len, x - head / 2, y - len + head, CONTOUR);
        d.line(x, y - len, x + head / 2, y - len + head, CONTOUR);
    }
}
