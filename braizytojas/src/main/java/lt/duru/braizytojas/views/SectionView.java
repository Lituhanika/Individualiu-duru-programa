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
        double rvA = DoorGeometry.archReveal(s), rvB = rvA;
        if (both || (one && !g.reverse())) rows.add(new double[] {-at, 0, g.reverse() ? rvB : rvA});
        if (both || (one && g.reverse())) rows.add(new double[] {g.depth(), g.depth() + at, g.reverse() ? rvA : rvB});
        return rows;
    }

    /** Langai, kuriuos kerta pjūvis A–A (stačiakampėje lango dalyje). */
    static List<lt.duru.braizytojas.model.WindowUnit> cutWindows(DoorSpec s) {
        double sy = s.get(Param.SECTION_Y);
        List<lt.duru.braizytojas.model.WindowUnit> r = new ArrayList<>();
        for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
            if (u.free() ? u.glassAtY(sy) : sy > u.y() + u.profile() && sy < u.y() + u.h() - u.rise() - u.profile()) r.add(u);
        }
        return r;
    }

    /** Lango staktos ribos pjūvio A–A aukštyje {kairė, dešinė}. */
    static double[] cutRange(DoorSpec s, lt.duru.braizytojas.model.WindowUnit u) {
        double[] r = u.free() ? u.spanAtY(s.get(Param.SECTION_Y)) : null;
        return r != null ? r : new double[] {u.x(), u.x() + u.w()};
    }

    /** Pjūvio A–A gaminio ribos {kairė, dešinė}: durys ir pjaunami langai. */
    static double[] cutSpan(DoorSpec s, double w) {
        double l = 0, r = w;
        for (lt.duru.braizytojas.model.WindowUnit u : cutWindows(s)) {
            double[] c = cutRange(s, u);
            l = Math.min(l, c[0]);
            r = Math.max(r, c[1]);
        }
        return new double[] {l, r};
    }

    /** Apvadų x intervalai pjūvyje A–A: be langų – abipus durų; su langais – pjūvio aukštyje kertamos detalės. */
    static List<double[]> architraveXs(DoorSpec s, DoorGeometry g, double rv) {
        List<double[]> r = new ArrayList<>();
        double aw = s.get(Param.ARCH_W), p = g.profile(), w = g.frameW();
        if (!lt.duru.braizytojas.model.Trim.active(s)) {
            r.add(new double[] {p - rv - aw, p - rv});
            r.add(new double[] {w - p + rv, w - p + rv + aw});
            return r;
        }
        double sy = s.get(Param.SECTION_Y);
        for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(s)) {
            double[] b = pc.shape().bounds();
            if (pc.vertical() && sy > b[1] && sy < b[3]) r.add(new double[] {b[0], b[2]});
        }
        return r;
    }

    /** Tarpinės griovelio plotis ir gylis išlaidoje (atramoje), mm. */
    public static final double SEAL_W = 4, SEAL_D = 5;
    /** Paslėpto vyrio plokštelės storis ir aukštis (staktoje / varčioje) pjūvyje, mm. */
    static final double HINGE_PLATE = 3, HINGE_JAMB_H = 22, HINGE_LEAF_H = 18;
    /** Varčios kampų užapvalinimas pjūvyje, mm. */
    static final double LEAF_R = 3;

    /**
     * Montavimo išėma staktos sienos pusėje: {gylis į staktą, apačia, viršus} (y per sienos storį) arba {@code null},
     * jei stakta per plona ar per sekli.
     */
    static double[] mountRecess(DoorGeometry g) {
        double depthIn = Math.min(20, g.profile() * 0.35);
        // Abiejuose staktos galuose lieka po ~40 mm pilno storio, išėma – per visą likusį ilgį
        double leg = Math.min(RECESS_LEG, g.depth() * 0.3);
        double h = g.depth() - 2 * leg;
        if (depthIn < 5 || h < 20) return null;
        return new double[] {depthIn, leg, g.depth() - leg};
    }

    /** Pilno storio staktos galų ilgis prie montavimo išėmos, mm. */
    static final double RECESS_LEG = 40;

    /** Pjūvio geometrija be matmenų; {@code withSwing} – rodyti atidarytą varčią ir varstymo lanką. */
    public static Drawing base(DoorSpec s, double k, boolean withSwing) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double w = g.frameW();
        double p = g.profile();
        double dep = g.depth();
        // Langai, kuriuos kerta pjūvis A–A; siena – už kraštinių langų
        double[] span = cutSpan(s, w);
        for (lt.duru.braizytojas.model.WindowUnit u : cutWindows(s)) {
            double[] c = cutRange(s, u);
            WindowSection.draw(d, s, g, c[0], c[1], u, s.get(Param.SECTION_Y), false);
        }
        // Sienos su nutraukimo linijomis – stakta statoma tiesiai prie sienos
        for (double x0 : new double[] {span[0] - WALL_EXT, span[1]}) {
            boolean left = x0 < span[0];
            double inner = left ? span[0] : span[1];
            double outer = left ? span[0] - WALL_EXT : span[1] + WALL_EXT;
            d.hatch(Math.min(inner, outer), 0, WALL_EXT, dep, HATCH_WALL, 45);
            d.line(outer, 0, inner, 0, CONTOUR);
            d.line(outer, dep, inner, dep, CONTOUR);
            d.line(inner, 0, inner, dep, CONTOUR);
            d.breakLineV(outer, 0, dep);
        }

        // Stakta: užlaidai ant staktos – su falcu, lygiai varčiai – su išfrezuota išlaida
        if (s.falc()) {
            for (Map2 m : sides(g)) frameWithFalc(d, s, g, m);
        } else if (s.jambLip()) {
            for (Map2 m : sides(g)) frameWithLip(d, s, g, m);
        } else {
            for (Map2 m : sides(g)) frameWithStop(d, g, m);
        }

        // Apvadai
        double aw = s.get(Param.ARCH_W);
        for (double[] row : architraveRows(s, g)) {
            double rv = row[2];
            for (double[] xr : architraveXs(s, g, rv)) {
                d.hatch(xr[0], row[0], xr[1] - xr[0], row[1] - row[0], HATCH_WOOD, 135);
                d.rect(xr[0], row[0], xr[1] - xr[0], row[1] - row[0], CONTOUR);
            }
        }

        // Uždaryta varčia (dvivėrėse – abi, su falcu susitikimo krašte), vyriai ir varstymas
        for (DoorSpec ls : s.leafSpecs()) {
            DoorGeometry lg = DoorGeometry.of(ls);
            if (lg.pair()) pairLeaf(d, ls, lg);
            else closedLeaf(d, ls, lg);
            hingeAndSwing(d, ls, lg, withSwing);
        }
        return d;
    }

    /** Uždaryta viengubų durų varčia pagal krašto tipą. */
    private static void closedLeaf(Drawing d, DoorSpec s, DoorGeometry g) {
        double w = g.frameW(), p = g.profile(), dep = g.depth();
        if (s.falc()) {
            // Varčia įeina į falcą, užlaida – prieš staktos plokštumą ir užeina ant staktos priekio
            double f = g.reverse() ? dep : 0, sgn = g.reverse() ? -1 : 1, lip = g.lipT(), body = g.leafT() - lip;
            double fw = s.get(Param.FALC_W);
            double bl = p - fw + g.gapSide(), br = w - bl;
            double l0 = g.leafLeft(), r0 = g.leafRight();
            d.hatch(l0, Math.min(f, f - sgn * lip), r0 - l0, lip, HATCH_LEAF, 45);
            d.hatch(bl, Math.min(f, f + sgn * body), br - bl, body, HATCH_LEAF, 45);
            double rr = Math.min(LEAF_R, Math.min(lip, body) / 3);
            roundedPolygon(d, new double[][] {
                {l0, f - sgn * lip, rr}, {r0, f - sgn * lip, rr}, {r0, f, rr}, {br, f, 0}, {br, f + sgn * body, rr},
                {bl, f + sgn * body, rr}, {bl, f, 0}, {l0, f, rr}});
        } else if (s.jambLip()) {
            // Varčios krašte (falco pusėje) – išpjova staktos falcui (falco plotis + tarpas, falco storis + tarpas)
            double f = g.reverse() ? 0 : dep, sgn = g.reverse() ? 1 : -1, t = g.leafT();
            double cut = s.get(Param.JAMB_LIP_W), cutD = s.get(Param.JAMB_LIP_T) + g.gapSide();
            double l0 = g.leafLeft(), r0 = g.leafRight();     // varčios kraštas už falco (43 nuo staktos išorės)
            double lf = l0 + cut, rf = r0 - cut;              // varčios kraštas prie priekio (už falco)
            d.hatch(lf, Math.min(f, f + sgn * cutD), rf - lf, cutD, HATCH_LEAF, 45);
            d.hatch(l0, Math.min(f + sgn * cutD, f + sgn * t), r0 - l0, t - cutD, HATCH_LEAF, 45);
            double rr = Math.min(LEAF_R, t / 4);
            roundedPolygon(d, new double[][] {
                {lf, f, rr}, {rf, f, rr}, {rf, f + sgn * cutD, 0}, {r0, f + sgn * cutD, rr}, {r0, f + sgn * t, rr},
                {l0, f + sgn * t, rr}, {l0, f + sgn * cutD, rr}, {lf, f + sgn * cutD, 0}});
        } else {
            d.hatch(g.leafLeft(), g.leafFrontY(), g.leafW(), g.leafT(), HATCH_LEAF, 45);
            roundRect(d, g.leafLeft(), g.leafFrontY(), g.leafW(), g.leafT(), Math.min(LEAF_R, g.leafT() / 4));
        }
    }

    /** Vyrio ašis (paslėptam – plokštelės) ir, jei reikia, atidaryta varčia su varstymo lanku. */
    private static void hingeAndSwing(Drawing d, DoorSpec s, DoorGeometry g, boolean withSwing) {
        // Matomo vyrio ašis; paslėptas vyris – plokštelės staktoje ir varčios krašte
        if (s.hingeType().visible) d.circle(g.pivotX(), g.pivotY(), 7, THIN);
        else hiddenHinge(d, s, g);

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
    }

    /**
     * Dvivėrių durų varčia: staktos pusėje – kraštas pagal varčios tipą, susitikimo krašte – falcas per pusę storio
     * (aktyviosios užlaida varstymo pusėje dengia pasyviosios kraštą).
     */
    private static void pairLeaf(Drawing d, DoorSpec s, DoorGeometry g) {
        double w = g.frameW(), p = g.profile(), dep = g.depth(), t = g.leafT();
        double F, sgn, fa;            // varčios plokštuma, kryptis per storį, staktos krašto pakopa
        double e = g.hingeEdgeX(), in = g.hingeLeft() ? 1 : -1;
        double fx1 = e, fx2 = e;      // staktos krašto x: prie plokštumos F ir už pakopos
        double rr = Math.min(LEAF_R, t / 4);
        if (s.falc()) {
            sgn = g.reverse() ? -1 : 1;
            F = (g.reverse() ? dep : 0) - sgn * g.lipT();
            fa = g.lipT();
            double bl = p - s.get(Param.FALC_W) + g.gapSide();
            fx2 = g.hingeLeft() ? bl : w - bl;
            rr = Math.min(LEAF_R, Math.min(fa, t - fa) / 3);
        } else if (s.jambLip()) {
            sgn = g.reverse() ? 1 : -1;
            F = g.reverse() ? 0 : dep;
            fa = s.get(Param.JAMB_LIP_T) + g.gapSide();
            fx1 = e + in * s.get(Param.JAMB_LIP_W);
        } else {
            sgn = 1;
            F = g.leafFrontY();
            fa = 0;
        }
        // Susitikimo kraštas: arčiau žiūrovo (mažesnis y) esanti pusė – iki matomo krašto, kita – iki falco
        double m = g.handleEdgeX(), out = in, lap = DoorGeometry.meetingLap(s); // į kitą varčią
        double vis = g.hingeLeft() ? g.visRight() : g.visLeft();
        double front = vis, back = g.passive() ? m : m - out * lap;
        boolean nearFront = sgn > 0; // ar plokštumos F pusė – žiūrovo pusė
        double mx1 = nearFront ? front : back, mx2 = nearFront ? back : front, ma = t / 2;
        // Kairė ir dešinė pusės: {pakopa, x prie F, x už pakopos}
        double[] hs = {fa, fx1, fx2}, ms = {ma, mx1, mx2};
        double[] L = g.hingeLeft() ? hs : ms, R = g.hingeLeft() ? ms : hs;
        double Fb = F + sgn * t;
        List<double[]> pts = new ArrayList<>();
        pts.add(new double[] {L[1], F, rr});
        pts.add(new double[] {R[1], F, rr});
        if (R[0] > 0 && Math.abs(R[1] - R[2]) > 1e-6) {
            pts.add(new double[] {R[1], F + sgn * R[0], rr});
            pts.add(new double[] {R[2], F + sgn * R[0], 0});
        }
        pts.add(new double[] {R[2], Fb, rr});
        pts.add(new double[] {L[2], Fb, rr});
        if (L[0] > 0 && Math.abs(L[1] - L[2]) > 1e-6) {
            pts.add(new double[] {L[2], F + sgn * L[0], 0});
            pts.add(new double[] {L[1], F + sgn * L[0], rr});
        }
        java.awt.geom.Path2D.Double path = new java.awt.geom.Path2D.Double();
        for (int i = 0; i < pts.size(); i++) {
            if (i == 0) path.moveTo(pts.get(i)[0], pts.get(i)[1]);
            else path.lineTo(pts.get(i)[0], pts.get(i)[1]);
        }
        path.closePath();
        VerticalSection.hatchArea(d, new java.awt.geom.Area(path), HATCH_LEAF, 45);
        roundedPolygon(d, pts.toArray(new double[0][]));
    }

    /**
     * Lygios varčios stakta (L formos): profilis {@code p} per visą sienos storį, o už varčios – išfrezuota išlaida
     * {@code stopW} pločio iki staktos galo. Išlaidos paviršiuje prie varčios – tarpinės griovelis, sienos pusėje –
     * montavimo išėma.
     */
    private static void frameWithStop(Drawing d, DoorGeometry g, Map2 X) {
        double w = g.frameW(), p = g.profile(), dep = g.depth(), sw = g.stopW();
        // y intervalas, kurį užima varčia, ir išlaidos paviršius prie varčios
        double ly0 = g.leafFrontY(), ly1 = ly0 + g.leafT();
        double face = g.reverse() ? ly0 : g.stopFrontY(); // išlaidos plokštuma už varčios (su tarpu tarpinei)
        double sy0 = g.reverse() ? 0 : face, sy1 = g.reverse() ? ly0 : dep;
        double dir = g.reverse() ? -1 : 1;          // griovelio kryptis į išlaidą
        double[] rc = mountRecess(g);

        // Užbrūkšniavimas – stačiakampiais be išėmų
        double rd = rc == null ? 0 : rc[0];
        hatchLocal(d, X, rd, 0, p, dep);
        if (rc != null) {
            hatchLocal(d, X, 0, 0, rd, rc[1]);
            hatchLocal(d, X, 0, rc[2], rd, dep);
        }
        hatchLocal(d, X, p, sy0, p + sw, sy1);

        // Kontūras: sienos pusė (su išėma), priekis, falcas su tarpinės grioveliu, galas
        List<double[]> pts = new ArrayList<>();
        pts.add(new double[] {0, 0});
        if (!g.reverse()) {
            pts.add(new double[] {p, 0});
            pts.add(new double[] {p, face});
            seal(pts, p, sw, face, dir);
            pts.add(new double[] {p + sw, face});
            pts.add(new double[] {p + sw, dep});
        } else {
            pts.add(new double[] {p + sw, 0});
            pts.add(new double[] {p + sw, face});
            List<double[]> groove = new ArrayList<>();
            seal(groove, p, sw, face, dir);
            for (int i = groove.size() - 1; i >= 0; i--) pts.add(groove.get(i));
            pts.add(new double[] {p, face});
            pts.add(new double[] {p, dep});
        }
        pts.add(new double[] {0, dep});
        if (rc != null) {
            pts.add(new double[] {0, rc[2]});
            pts.add(new double[] {rd, rc[2]});
            pts.add(new double[] {rd, rc[1]});
            pts.add(new double[] {0, rc[1]});
        }
        pts.add(new double[] {0, 0});
        double[] xy = new double[pts.size() * 2];
        for (int i = 0; i < pts.size(); i++) {
            double[] q = X.at(pts.get(i)[0], pts.get(i)[1]);
            xy[2 * i] = q[0];
            xy[2 * i + 1] = q[1];
        }
        d.polyline(CONTOUR, xy);
    }

    /**
     * Stakta užlaidinei varčiai, kurios užlaida guli ant staktos priekio: profilis {@code p} per visą sienos storį,
     * varčios pusėje – falcas ({@code FALC_W} gylio, varčios be užlaidos ir tarpo tarpinei ilgio), atramos paviršiuje –
     * tarpinės griovelis, sienos pusėje – montavimo išėma.
     */
    private static void frameWithFalc(Drawing d, DoorSpec s, DoorGeometry g, Map2 X) {
        double w = g.frameW(), p = g.profile(), dep = g.depth(), fw = s.get(Param.FALC_W);
        double rebate = g.leafT() - g.lipT() + s.get(Param.SEAL_GAP); // falco ilgis per sienos storį
        double[] rc = mountRecess(g);
        double rd = rc == null ? 0 : rc[0];
        double r0 = g.reverse() ? dep - rebate : 0, r1 = g.reverse() ? dep : rebate; // falco y intervalas
        double stopFace = g.reverse() ? r0 : r1, dir = g.reverse() ? -1 : 1;

        // Užbrūkšniavimas: profilis be falco ir be išėmos
        hatchLocal(d, X, rd, 0, p - fw, dep);
        if (rc != null) {
            hatchLocal(d, X, 0, 0, rd, rc[1]);
            hatchLocal(d, X, 0, rc[2], rd, dep);
        }
        hatchLocal(d, X, p - fw, g.reverse() ? 0 : r1, p, g.reverse() ? r0 : dep);

        List<double[]> pts = new ArrayList<>();
        pts.add(new double[] {0, 0});
        if (!g.reverse()) {
            pts.add(new double[] {p - fw, 0});
            pts.add(new double[] {p - fw, stopFace});
            sealAt(pts, p - fw, fw, stopFace, dir);
            pts.add(new double[] {p, stopFace});
            pts.add(new double[] {p, dep});
        } else {
            pts.add(new double[] {p, 0});
            pts.add(new double[] {p, stopFace});
            List<double[]> groove = new ArrayList<>();
            sealAt(groove, p - fw, fw, stopFace, dir);
            for (int i = groove.size() - 1; i >= 0; i--) pts.add(groove.get(i));
            pts.add(new double[] {p - fw, stopFace});
            pts.add(new double[] {p - fw, dep});
        }
        pts.add(new double[] {0, dep});
        if (rc != null) {
            pts.add(new double[] {0, rc[2]});
            pts.add(new double[] {rd, rc[2]});
            pts.add(new double[] {rd, rc[1]});
            pts.add(new double[] {0, rc[1]});
        }
        pts.add(new double[] {0, 0});
        double[] xy = new double[pts.size() * 2];
        for (int i = 0; i < pts.size(); i++) {
            double[] q = X.at(pts.get(i)[0], pts.get(i)[1]);
            xy[2 * i] = q[0];
            xy[2 * i + 1] = q[1];
        }
        d.polyline(CONTOUR, xy);
    }

    /**
     * Stakta su falcu, įeinančiu į varčią: profilis {@code p} per visą sienos storį, o priekyje (varstymo pusėje)
     * staktos dalis {@code JAMB_LIP_W} pločio ir {@code JAMB_LIP_T} storio išsikiša į angą – į varčios krašto išpjovą.
     * Sienos pusėje – montavimo išėma.
     */
    private static void frameWithLip(Drawing d, DoorSpec s, DoorGeometry g, Map2 X) {
        double w = g.frameW(), p = g.profile(), dep = g.depth();
        double lw = s.get(Param.JAMB_LIP_W), lt = s.get(Param.JAMB_LIP_T);
        double[] rc = mountRecess(g);
        double rd = rc == null ? 0 : rc[0];
        boolean back = !g.reverse();   // falcas – priešingoje varstymui pusėje
        double l0 = back ? dep - lt : 0, l1 = back ? dep : lt; // falco y intervalas

        // Užbrūkšniavimas: profilis be išėmos ir falcas
        hatchLocal(d, X, rd, 0, p, dep);
        if (rc != null) {
            hatchLocal(d, X, 0, 0, rd, rc[1]);
            hatchLocal(d, X, 0, rc[2], rd, dep);
        }
        hatchLocal(d, X, p, l0, p + lw, l1);

        // Kontūras: sienos pusės priekis -> falcas -> staktos kraštas prie angos -> galas -> sienos pusė su išėma
        List<double[]> pts = new ArrayList<>();
        pts.add(new double[] {0, 0});
        if (!back) {
            pts.add(new double[] {p + lw, 0});
            pts.add(new double[] {p + lw, lt});
            pts.add(new double[] {p, lt});
            pts.add(new double[] {p, dep});
        } else {
            pts.add(new double[] {p, 0});
            pts.add(new double[] {p, dep - lt});
            pts.add(new double[] {p + lw, dep - lt});
            pts.add(new double[] {p + lw, dep});
        }
        pts.add(new double[] {0, dep});
        if (rc != null) {
            pts.add(new double[] {0, rc[2]});
            pts.add(new double[] {rd, rc[2]});
            pts.add(new double[] {rd, rc[1]});
            pts.add(new double[] {0, rc[1]});
        }
        pts.add(new double[] {0, 0});
        double[] xy = new double[pts.size() * 2];
        for (int i = 0; i < pts.size(); i++) {
            double[] q = X.at(pts.get(i)[0], pts.get(i)[1]);
            xy[2 * i] = q[0];
            xy[2 * i + 1] = q[1];
        }
        d.polyline(CONTOUR, xy);
    }

    /** Tarpinės griovelis atramos paviršiuje {@code face}, centruotas ruože [x0; x0 + width]. */
    private static void sealAt(List<double[]> pts, double x0, double width, double face, double dir) {
        if (width < SEAL_W + 4) return;
        double g0 = x0 + (width - SEAL_W) / 2, g1 = g0 + SEAL_W;
        pts.add(new double[] {g0, face});
        pts.add(new double[] {g0, face + dir * SEAL_D});
        pts.add(new double[] {g1, face + dir * SEAL_D});
        pts.add(new double[] {g1, face});
    }

    /** Tarpinės griovelio taškai išlaidos plokštumoje {@code face} (nuo staktos profilio krašto į išlaidos vidurį). */
    private static void seal(List<double[]> pts, double p, double sw, double face, double dir) {
        if (sw < SEAL_W + 4) return;
        double g0 = p + (sw - SEAL_W) / 2, g1 = g0 + SEAL_W;
        pts.add(new double[] {g0, face});
        pts.add(new double[] {g0, face + dir * SEAL_D});
        pts.add(new double[] {g1, face + dir * SEAL_D});
        pts.add(new double[] {g1, face});
    }

    private static void hatchLocal(Drawing d, Map2 X, double x0, double y0, double x1, double y1) {
        double[] p = X.at(x0, y0), q = X.at(x1, y1);
        double a = Math.min(p[0], q[0]), b = Math.max(p[0], q[0]), c = Math.min(p[1], q[1]), e = Math.max(p[1], q[1]);
        if (b - a > 1e-6 && e - c > 1e-6) d.hatch(a, c, b - a, e - c, HATCH_WOOD, 135);
    }

    /**
     * Staktos vietinės koordinatės (x – nuo sienos į angą, y – per sienos storį) → brėžinio koordinatės.
     * Pasukimai tik 90° kampais, todėl stačiakampiai lieka stačiakampiais.
     */
    interface Map2 {
        double[] at(double x, double y);
    }

    /** Kairysis ir dešinysis staktos šonai pjūvyje A–A. */
    private static Map2[] sides(DoorGeometry g) {
        double w = g.frameW();
        return new Map2[] {(x, y) -> new double[] {x, y}, (x, y) -> new double[] {w - x, y}};
    }

    /**
     * Staktos viršus vertikaliame pjūvyje: x – per sienos storį, y – aukštis; {@code top} – staktos viršaus aukštis.
     * Profilis toks pat kaip staktos šonų pjūvyje A–A.
     */
    static void frameHead(Drawing d, DoorSpec s, DoorGeometry g, double top) {
        Map2 m = (x, y) -> new double[] {y, top - x};
        if (s.falc()) frameWithFalc(d, s, g, m);
        else if (s.jambLip()) frameWithLip(d, s, g, m);
        else frameWithStop(d, g, m);
    }

    /**
     * Uždaras daugiakampis statmenais kampais; kiekvienas taškas {x, y, r} – kampo užapvalinimo spindulys (0 – aštrus).
     */
    static void roundedPolygon(Drawing d, double[][] pts) {
        int n = pts.length;
        double[][] start = new double[n][], end = new double[n][];
        for (int i = 0; i < n; i++) {
            double[] c = pts[i], prev = pts[(i + n - 1) % n], next = pts[(i + 1) % n];
            double r = c[2];
            double ux = Math.signum(prev[0] - c[0]), uy = Math.signum(prev[1] - c[1]);
            double vx = Math.signum(next[0] - c[0]), vy = Math.signum(next[1] - c[1]);
            start[i] = new double[] {c[0] + ux * r, c[1] + uy * r}; // ateinančios kraštinės galas
            end[i] = new double[] {c[0] + vx * r, c[1] + vy * r};   // išeinančios kraštinės pradžia
            if (r > 0) {
                double cx = c[0] + (ux + vx) * r, cy = c[1] + (uy + vy) * r;
                double a1 = Math.toDegrees(Math.atan2(start[i][1] - cy, start[i][0] - cx));
                double a2 = Math.toDegrees(Math.atan2(end[i][1] - cy, end[i][0] - cx));
                double sweep = ((a2 - a1) % 360 + 360) % 360;
                if (Math.abs(sweep - 90) < 1) d.arc(cx, cy, r, a1, a2, CONTOUR);
                else d.arc(cx, cy, r, a2, a1, CONTOUR);
            }
        }
        for (int i = 0; i < n; i++) {
            double[] a = end[i], b = start[(i + 1) % n];
            d.line(a[0], a[1], b[0], b[1], CONTOUR);
        }
    }

    /** Stačiakampis užapvalintais kampais. */
    private static void roundRect(Drawing d, double x, double y, double w, double h, double r) {
        d.line(x + r, y, x + w - r, y, CONTOUR);
        d.line(x + r, y + h, x + w - r, y + h, CONTOUR);
        d.line(x, y + r, x, y + h - r, CONTOUR);
        d.line(x + w, y + r, x + w, y + h - r, CONTOUR);
        d.arc(x + r, y + r, r, 180, 270, CONTOUR);
        d.arc(x + w - r, y + r, r, 270, 360, CONTOUR);
        d.arc(x + w - r, y + h - r, r, 0, 90, CONTOUR);
        d.arc(x + r, y + h - r, r, 90, 180, CONTOUR);
    }

    /** Paslėptas vyris: plokštelė, įleista į staktą, ir plokštelė varčios krašte (vyrių pusėje), per varčios vidurį. */
    private static void hiddenHinge(Drawing d, DoorSpec s, DoorGeometry g) {
        double p = g.profile(), w = g.frameW();
        // Užlaidai ant staktos – vyris falco dugne, per varčios dalį be užlaidos
        double face = s.falc() ? p - s.get(Param.FALC_W) : p;
        double jamb = g.hingeLeft() ? face : w - face;                 // staktos paviršius prie varčios
        double edge = g.hingeLeft() ? face + g.gapSide() : w - face - g.gapSide(); // varčios kraštas
        double sgn = g.hingeLeft() ? 1 : -1;                           // kryptis į angos vidų
        double body = g.leafT() - g.lipT();
        double yc = !s.falc() ? g.leafFrontY() + g.leafT() / 2 : g.reverse() ? g.depth() - body / 2 : body / 2;
        if (s.jambLip()) {
            // Už staktos falco: tarp išpjovos ir varčios galo
            double cutD = s.get(Param.JAMB_LIP_T) + g.gapSide(), sg = g.reverse() ? 1 : -1, f = g.reverse() ? 0 : g.depth();
            yc = f + sg * (cutD + (g.leafT() - cutD) / 2);
        }
        double jx = Math.min(jamb, jamb - sgn * HINGE_PLATE), lx = Math.min(edge, edge + sgn * HINGE_PLATE);
        for (double[] r : new double[][] {{jx, yc - HINGE_JAMB_H / 2, HINGE_JAMB_H}, {lx, yc - HINGE_LEAF_H / 2, HINGE_LEAF_H}}) {
            d.fill(r[0], r[1], HINGE_PLATE, r[2]);
            d.rect(r[0], r[1], HINGE_PLATE, r[2], CONTOUR);
        }
    }

    /** Pjūvis su bendraisiais matmenimis ir mazgo B žyme. */
    public static Drawing build(DoorSpec s, double k) {
        return build(s, k, true);
    }

    /** {@code detailMarks} – rodyti mazgo B žymę (DXF eksporte mazgų nėra). */
    public static Drawing build(DoorSpec s, double k, boolean detailMarks) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = base(s, k, true);
        double w = g.frameW();
        double p = g.profile();
        double dep = g.depth();
        double t = d.paper(FrontView.TIER);
        double at = s.get(Param.ARCH_T);

        // Matmenys dedami priešingoje pusėje nei atidaryta varčia.
        boolean above = !g.reverse();
        double edge = above ? dep + (architraveRows(s, g).stream().anyMatch(r -> r[0] >= dep) ? at : 0) + d.paper(2)
                : -(architraveRows(s, g).stream().anyMatch(r -> r[1] <= 0) ? at : 0) - d.paper(2);
        double dirY = above ? 1 : -1;
        double featY = above ? dep : 0;
        // Tik rodomi (keičiami priekiniame vaizde ir mazge B); laisvas praėjimas – pastabose
        d.dimH(0, featY, w, featY, edge + dirY * t, null);
        double[] span = cutSpan(s, w);
        for (lt.duru.braizytojas.model.WindowUnit u : cutWindows(s)) {
            double[] c = cutRange(s, u);
            d.dimH(c[0], featY, c[1], featY, edge + dirY * t, null);
        }
        if (span[0] < -0.5 || span[1] > w + 0.5) d.dimH(span[0], featY, span[1], featY, edge + dirY * 2 * t, null);
        d.dimV(span[0] - WALL_EXT, 0, span[0] - WALL_EXT, dep, span[0] - WALL_EXT - d.paper(4), null);

        // Mazgo B žymė aplink kairįjį staktos statramstį.
        if (!detailMarks) return d;
        double r = Math.max(dep, s.get(Param.ARCH_W) + p) * 0.75;
        double cx = (p - s.get(Param.ARCH_W)) / 2 + p / 2;
        d.circle(cx, dep / 2, r, THIN);
        d.text(cx - r * 0.75, dep / 2 + r * 0.75, 5, "B", Align.RIGHT, 0, true);
        return d;
    }
}
