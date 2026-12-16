package lt.duru.braizytojas.cutlist;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.WindowUnit;
import lt.duru.braizytojas.util.Fmt;

/** Gamybos detalių sąrašo sudarymas. Matmenys – galutiniai (po apdirbimo), mm. */
public final class CutList {
    /** Stiklo storis. */
    public static final double GLASS_T = 4;

    private CutList() {
    }

    /** Detalės rūšis: pagal ją skaičiuojama mediena, dažomas plotas ir sudaromi užsakymo lapai. */
    public enum Kind {
        /** Staktos dalys ir išlaidos juostos. */
        FRAME,
        /** Surinkta varčia (informacinė eilutė). */
        LEAF,
        /** Varčios rėmo ruošiniai (statramsčiai, skersiniai) arba akla varčios plokštė. */
        LEAF_PART,
        PANEL,
        GLASS,
        ARCHITRAVE,
        HARDWARE,
        /** Dekoratyvinė mediena: juostos ir profiliai, užklijuojami ant varčios. */
        DECOR,
        /** Apdirbimas (frezavimas) – be matmenų, aprašas pastaboje. */
        MACHINING
    }

    /**
     * Viena sąrašo eilutė. Furnitūrai matmenys lygūs 0 (sąraše rodomas brūkšnys).
     *
     * @param length ilgis (išilgai pluošto / didžiausias matmuo)
     */
    public record Item(int pos, String name, int qty, double length, double width, double thickness,
                       String material, String note, Kind kind) {
        public boolean hasSize() {
            return length > 0;
        }

        /** Skerspjūvis „plotis × storis“, pvz., „285×60“. */
        public String profile() {
            return Fmt.mm(width) + "×" + Fmt.mm(thickness);
        }
    }

    public static List<Item> build(DoorSpec s) {
        s = s.main(); // sąrašas – visoms durims, nesvarbu, kuri varčia rodoma
        DoorGeometry g = DoorGeometry.of(s);
        List<Item> items = new ArrayList<>();
        String frameMat = s.info(Info.FRAME_MATERIAL);
        double p = g.profile();
        double d = g.depth();
        double innerW = g.frameW() - 2 * p;
        double joint = s.get(Param.FRAME_JOINT);

        // Stakta: viršus per visą plotį, šonai įleidžiami į jį.
        String hingeNote = "Vyrių išdrožos: " + s.hingeCount() + " vnt.";
        String lockNote = "Sklendės išdroža " + Fmt.mm(g.handleY()) + " mm nuo grindų";
        // Lygiai varčiai išlaida išfrezuojama staktoje: ruošinys storesnis per išlaidos plotį
        double lipW = s.get(Param.JAMB_LIP_W), lipD = s.get(Param.JAMB_LIP_T);
        // Staktos falcui (įeina į varčią) ruošinys storesnis per falco plotį: falcas paliekamas priekyje
        double ft = s.falc() ? p : s.jambLip() ? p + lipW : p + g.stopW();
        String seal = ", tarpinės griovelis " + Fmt.mm(lt.duru.braizytojas.views.SectionView.SEAL_W) + "×"
                + Fmt.mm(lt.duru.braizytojas.views.SectionView.SEAL_D) + " mm";
        String stopNote = s.jambLip() ? "Falcas priekyje " + Fmt.mm(lipW) + "×" + Fmt.mm(lipD) + " mm, toliau nufrezuoti iki "
                + Fmt.mm(p) + " mm"
                : s.falc() ? "Falcas " + Fmt.mm(s.get(Param.FALC_W)) + "×" + Fmt.mm(g.leafT() - g.lipT() + s.get(Param.SEAL_GAP)) + " mm" + seal
                : "Išlaida išfrezuota: falcas " + Fmt.mm(g.stopW()) + "×" + Fmt.mm(g.stopFrontY()) + " mm" + seal;
        if (!stopNote.isEmpty()) {
            hingeNote += "; " + stopNote;
            lockNote += "; " + stopNote;
        }
        if (g.shaped()) {
            // Nestačiakampė stakta: kiekviena kontūro kraštinė – atskira detalė, galai pjaunami pagal kampą.
            Outline out = g.frameOutline();
            int n = out.size();
            boolean pair = s.doubleDoor();
            add(items, pair ? "Staktos šonas (aktyviosios pusė)" : "Staktos šonas (vyrių pusė)", 1,
                    out.seg(g.hingeLeft() ? n - 1 : 1).length(), d, ft, frameMat,
                    hingeNote + "; " + cuts(out, g.hingeLeft() ? n - 1 : 1), Kind.FRAME);
            add(items, pair ? "Staktos šonas (pasyviosios pusė)" : "Staktos šonas (spynos pusė)", 1,
                    out.seg(g.hingeLeft() ? 1 : n - 1).length(), d, ft, frameMat,
                    (pair ? hingeNote : lockNote) + "; " + cuts(out, g.hingeLeft() ? 1 : n - 1), Kind.FRAME);
            tops(items, out, "Staktos viršus", "lenktas", d, ft, frameMat, Kind.FRAME, 1, "išorinio");
        } else {
            double side = g.frameH() - p + joint;
            if (s.doubleDoor()) {
                // Dvivėrės: abiejuose šonuose vyriai, spynos priešplokštė – pasyviojoje varčioje
                add(items, "Staktos šonas (aktyviosios pusė)", 1, side, d, ft, frameMat, hingeNote, Kind.FRAME);
                add(items, "Staktos šonas (pasyviosios pusė)", 1, side, d, ft, frameMat, hingeNote, Kind.FRAME);
            } else {
                add(items, "Staktos šonas (vyrių pusė)", 1, side, d, ft, frameMat, hingeNote, Kind.FRAME);
                add(items, "Staktos šonas (spynos pusė)", 1, side, d, ft, frameMat, lockNote, Kind.FRAME);
            }
            String topNote = (joint > 0 ? "Šonų įleidimas " + Fmt.mm(joint) + " mm" : "")
                    + (stopNote.isEmpty() ? "" : (joint > 0 ? "; " : "") + stopNote)
                    + (s.doubleDoor() ? "; špingaleto lizdas " + Fmt.mm(boltX(s)) + " mm nuo kairiojo krašto" : "");
            add(items, "Staktos viršus", 1, g.frameW(), d, ft, frameMat, topNote, Kind.FRAME);
        }
        if (s.threshold().wood()) {
            // Medinis slenkstis – tarp staktos šonų, per visą sienos gylį
            String rebate = s.threshold().rebated()
                    ? "; išlaida " + Fmt.mm(s.get(Param.THRESHOLD_REBATE)) + " mm gylio, tarpas iki atramos "
                            + Fmt.mm(s.get(Param.THRESHOLD_STEP_GAP)) + " mm"
                            + (s.get(Param.SEAL_GROOVE_W) > 0 && s.get(Param.SEAL_GROOVE_D) > 0
                                    ? ", atramos šone griovelis tarpinei " + Fmt.mm(s.get(Param.SEAL_GROOVE_W)) + "×"
                                            + Fmt.mm(s.get(Param.SEAL_GROOVE_D)) + " mm" : "")
                    : "";
            add(items, "Slenkstis (medinis)", 1, innerW, d, s.get(Param.THRESHOLD_H), frameMat,
                    "Tarp staktos šonų; tarpas iki varčios " + Fmt.mm(s.get(Param.THRESHOLD_GAP)) + " mm" + rebate, Kind.FRAME);
        }

        // Varčia (dvivėrėse – kiekviena varčia su savo konstrukcija, pavadinimuose – kuri)
        for (DoorSpec ls : s.leafSpecs()) leaf(items, ls, DoorGeometry.of(ls));

        architraves(items, s, g, frameMat);
        windows(items, s, g, frameMat);
        hardware(items, s, g);
        return items;
    }

    /** Vienos varčios detalės; dvivėrėse pavadinimams prirašoma „(aktyvioji)“ arba „(pasyvioji)“. */
    private static void leaf(List<Item> items, DoorSpec s, DoorGeometry g) {
        int from = items.size();
        double lipW = s.get(Param.JAMB_LIP_W), lipD = s.get(Param.JAMB_LIP_T);
        String side = (g.hingeLeft() ? lt.duru.braizytojas.model.Options.HingeSide.KAIRINES
                : lt.duru.braizytojas.model.Options.HingeSide.DESININES).label.toLowerCase();
        String leafNote = s.construction().label + ", " + side + " vyriai"
                + (g.pair() ? ", susitikimo krašte falcas " + Fmt.mm(DoorGeometry.meetingLap(s)) + "×" + Fmt.mm(g.leafT() / 2)
                        + " mm " + (g.passive() ? "varstymo pusėje (po aktyviosios užlaida)" : "kitoje nei varstymo pusėje")
                        + (g.passive() ? ", špingaletų išdrožos viršuje ir apačioje" : "") : "")
                + (s.falc() ? ", apifrezuotas matmuo (su užlaida)" : "")
                + (s.jambLip() ? ", krašte išpjova staktos falcui " + Fmt.mm(lipW) + "×" + Fmt.mm(lipD + g.gapSide()) + " mm" : "")
                + (g.custom() ? ", laisvo kontūro (šonuose " + Fmt.mm(g.leafH()) + " mm), pjaunama pagal DXF"
                        : g.arched() ? ", viršus lenktas (šonuose " + Fmt.mm(g.leafH()) + " mm)" : "");
        boolean framed = s.framedLeaf();
        if (s.freeDesign() && !framed) {
            add(items, "Varčia (plokštė)", 1, g.leafFullH(), g.leafW(), g.leafT(), s.info(Info.SPECIES),
                    leafNote + "; išpjovos ir frezavimas pagal dizainą", Kind.LEAF_PART);
        } else {
            add(items, "Varčia", 1, g.leafFullH(), g.leafW(), g.leafT(), s.info(Info.FINISH),
                    s.freeDesign() ? leafNote + "; karkasas, užpildai pagal dizainą" : leafNote,
                    framed ? Kind.LEAF : Kind.LEAF_PART);
        }
        if (framed) {
            double stile = s.get(Param.STILE_W);
            double stileLen = g.leafH() + s.get(Param.STILE_ALLOW);
            double railLen = g.leafW() - 2 * stile + 2 * s.get(Param.TENON);
            String species = s.info(Info.SPECIES);
            String tenon = "Su spygliais po " + Fmt.mm(s.get(Param.TENON)) + " mm";
            double meetLen = g.pair() ? g.meetTop() - g.leafBottom() + s.get(Param.STILE_ALLOW) : stileLen;
            if (Math.abs(meetLen - stileLen) > 0.5) {
                // Dvivėrės po arka: susitikimo krašto statramstis aukštesnis, viršus nupjaunamas pagal lanką
                add(items, "Varčios šonas prie vyrių", 1, stileLen, stile, g.leafT(), species,
                        "Su " + Fmt.mm(s.get(Param.STILE_ALLOW)) + " mm priedu; viršus pagal lanką", Kind.LEAF_PART);
                add(items, "Varčios šonas sandūroje", 1, meetLen, stile, g.leafT(), species,
                        "Su " + Fmt.mm(s.get(Param.STILE_ALLOW)) + " mm priedu; viršus pagal lanką", Kind.LEAF_PART);
            } else {
                add(items, "Varčios šonas", 2, stileLen, stile, g.leafT(), species,
                        "Su " + Fmt.mm(s.get(Param.STILE_ALLOW)) + " mm priedu", Kind.LEAF_PART);
            }
            boolean shapedTop = g.leafApex() - g.leafTop() > 0.5;
            add(items, shapedTop ? "Varčios viršus (lenktas)" : "Varčios viršus", 1, railLen, s.get(Param.TOP_RAIL)
                    + (shapedTop ? g.leafApex() - g.leafTop() : 0), g.leafT(), species,
                    shapedTop ? tenon + "; ruošinio plotis su viršaus pakilimu, išpjaunama pagal šabloną" : tenon,
                    Kind.LEAF_PART);
            if (s.hasMidRail()) {
                add(items, "Varčios vidurys", 1, railLen, s.get(Param.MID_RAIL), g.leafT(), species, tenon, Kind.LEAF_PART);
            }
            add(items, "Varčios apačia", 1, railLen, s.get(Param.BOTTOM_RAIL), g.leafT(), species, tenon, Kind.LEAF_PART);
            if (s.freeDesign()) innerBoards(items, s, g, species, tenon);
        }
        double groove = s.get(Param.PANEL_GROOVE);
        String grooveNote = "Su įleidimu į griovelį po " + Fmt.mm(groove) + " mm";
        if (s.construction() == Construction.REMINE) {
            String desc = s.info(Info.PANEL_DESC);
            String mat = desc.isBlank() ? "MDF" : desc;
            double pt = s.get(Param.PANEL_T);
            if (g.panels().size() == 1) {
                Rect r = g.panels().get(0);
                add(items, "Filingas", 1, r.h() + 2 * groove, r.w() + 2 * groove, pt, mat, grooveNote, Kind.PANEL);
            } else {
                Rect lower = g.panels().get(0);
                Rect upper = g.panels().get(1);
                add(items, "Filingas viršutinis", 1, upper.h() + 2 * groove, upper.w() + 2 * groove, pt, mat, grooveNote, Kind.PANEL);
                add(items, "Filingas apatinis", 1, lower.h() + 2 * groove, lower.w() + 2 * groove, pt, mat, grooveNote, Kind.PANEL);
            }
        } else if (s.construction() == Construction.ISTIKLINTA) {
            Rect gl = g.glass();
            double bw = s.get(Param.BEAD_W);
            if (bw > 0) {
                double reb = s.get(Param.GLASS_REBATE);
                add(items, "Stiklas", 1, gl.h() + 2 * reb, gl.w() + 2 * reb, GLASS_T, "Grūdintas stiklas",
                        "Įleidimas į falcą po " + Fmt.mm(reb) + " mm; tvirtinamas stiklajuostėmis", Kind.GLASS);
                String wood = s.info(Info.SPECIES).isBlank() ? "Mediena" : s.info(Info.SPECIES);
                beads(items, "stiklui", DesignElement.of(DesignElement.Kind.GLASS, DesignElement.Shape.RECT, 0, 0, gl.w(), gl.h()),
                        bw, s.get(Param.BEAD_H), wood);
            } else {
                add(items, "Stiklas", 1, gl.h() + 2 * groove, gl.w() + 2 * groove, GLASS_T, "Grūdintas stiklas", grooveNote, Kind.GLASS);
            }
        } else if (s.freeDesign()) {
            design(items, s, groove);
        }
        if (!g.pair()) return;
        String tag = g.passive() ? " (pasyvioji)" : " (aktyvioji)";
        for (int i = from; i < items.size(); i++) {
            Item it = items.get(i);
            items.set(i, new Item(it.pos(), it.name() + tag, it.qty(), it.length(), it.width(), it.thickness(), it.material(),
                    it.note(), it.kind()));
        }
    }

    /** Dvivėrių durų viršutinio špingaleto ašis nuo staktos kairiojo krašto, mm. */
    public static double boltX(DoorSpec s) {
        DoorGeometry p = DoorGeometry.of(s.main().otherLeaf());
        double bw = lt.duru.braizytojas.views.HardwareSymbols.BOLT_W;
        return Math.round(p.hingeLeft() ? p.handleEdgeX() - bw / 2 : p.handleEdgeX() + bw / 2);
    }

    /** Lango pavadinimas sąrašuose: „Langas L1“. */
    public static String windowName(int i) {
        return "Langas L" + (i + 1);
    }

    /**
     * Langai: stakta (gylis kaip durų staktos, plotis – lango profilis; stačios detalės per visą aukštį, gulsčios
     * įleidžiamos tarp jų kaip durų staktoje), stiklas su įleidimu į falcą ir stiklajuostės.
     */
    private static void windows(List<Item> items, DoorSpec s, DoorGeometry g, String mat) {
        double d = g.depth(), joint = s.get(Param.FRAME_JOINT), reb = s.get(Param.GLASS_REBATE);
        String wood = s.info(Info.SPECIES).isBlank() ? "Mediena" : s.info(Info.SPECIES);
        for (int i = 0; i < s.windows().size(); i++) {
            WindowUnit u = s.windows().get(i);
            String n = windowName(i) + ": ";
            double p = u.profile();
            String rebNote = "Stiklo falcas " + Fmt.mm(reb) + " mm";
            String jointNote = joint > 0 ? "Įleidžiama į šonus po " + Fmt.mm(joint) + " mm; " : "";
            double rail = u.w() - 2 * p + 2 * joint;
            if (u.free()) {
                // Laisvas kontūras: kiekviena kraštinė – atskira detalė, galai įstrižai pagal kampus
                Outline out = u.outline().translated(-u.x(), -u.y());
                edgePieces(items, out, n + "staktos ", d, p, mat, rebNote, Kind.FRAME, "išorinio");
                Outline in = u.opening(), glass = in.offset(-reb, -reb);
                double[] gb = glass.bounds();
                add(items, n + "stiklas", 1, gb[3] - gb[1], gb[2] - gb[0], GLASS_T, "Grūdintas stiklas",
                        "Laisvo kontūro (" + in.size() + " kraštinės), pjaunama pagal šabloną; įleidimas į falcą po "
                                + Fmt.mm(reb) + " mm; tvirtinamas stiklajuostėmis", Kind.GLASS);
                edgePieces(items, in, "Stiklajuostė (" + windowName(i) + ") ", WindowUnit.BEAD_W, s.get(Param.BEAD_H), wood,
                        "Vienoje pusėje", Kind.DECOR, "");
                decorBeads(items, "(" + windowName(i) + ")", u.barPieces(), u.bars(), u.opening().bounds(), wood);
                continue;
            }
            if (u.rise() > 0.5) {
                Outline out = u.outline().translated(-u.x(), -u.y());
                add(items, n + "staktos šonas", 2, out.seg(1).length(), d, p, mat, rebNote + "; viršus pjaunamas " + Fmt.mm(cutAngle(out, 2)) + "° kampu",
                        Kind.FRAME);
                tops(items, out, n + "staktos viršus", "lenktas", d, p, mat, Kind.FRAME, 1, "išorinio");
                add(items, n + "staktos apačia", 1, rail, d, p, mat, jointNote + Fmt.lowerFirst(rebNote), Kind.FRAME);
            } else {
                add(items, n + "staktos šonas", 2, u.h(), d, p, mat, rebNote, Kind.FRAME);
                add(items, n + "staktos viršus ir apačia", 2, rail, d, p, mat, jointNote + Fmt.lowerFirst(rebNote), Kind.FRAME);
            }
            double ow = u.w() - 2 * p, oh = u.h() - 2 * p;
            double rise = openingRise(u);
            add(items, n + "stiklas", 1, oh + 2 * reb, ow + 2 * reb, GLASS_T, "Grūdintas stiklas",
                    "Įleidimas į falcą po " + Fmt.mm(reb) + " mm"
                            + (rise > 0.5 ? "; viršus lenktas (pakilimas " + Fmt.mm(rise) + " mm), pjaunama pagal šabloną" : "")
                            + "; tvirtinamas stiklajuostėmis", Kind.GLASS);
            DesignElement e = DesignElement.of(DesignElement.Kind.GLASS, rise > 0.5 ? DesignElement.Shape.ARCH : DesignElement.Shape.RECT,
                    0, 0, ow, oh);
            if (rise > 0.5) e = e.with(e.kind(), e.shape(), 0, 0, ow, oh, 0, rise, e.tool(), e.depth());
            beads(items, "(" + windowName(i) + ")", e, WindowUnit.BEAD_W, s.get(Param.BEAD_H), wood);
            decorBeads(items, "(" + windowName(i) + ")", u.barPieces(), u.bars(), u.opening().bounds(), wood);
        }
    }

    /**
     * Laisvo kontūro kraštinės – atskiros detalės (vienodos – viena eilutė): pavadinimas pagal padėtį (apačia, viršus,
     * šonas, lenkta, nuožulni), ilgis – kontūro kraštinės (išorinės briaunos), galai – įstrižai pusiau kampo.
     */
    private static void edgePieces(List<Item> items, Outline o, String prefix, double w, double t, String mat, String note,
                                   Kind kind, String edge) {
        double[] b = o.bounds();
        java.util.Map<String, Integer> qty = new java.util.LinkedHashMap<>();
        java.util.Map<String, Object[]> first = new java.util.HashMap<>();
        boolean frame = kind == Kind.FRAME;
        for (int k = 0; k < o.size(); k++) {
            Outline.Seg sg = o.seg(k);
            String pos = sg.arc() ? "lenkta" : sg.horizontal() ? (Math.abs(sg.y1() - b[1]) < 0.5 ? "apačia" : Math.abs(sg.y1() - b[3]) < 0.5 ? "viršus" : "gulsčia")
                    : sg.vertical() ? "šonas" : "nuožulni";
            String name = frame ? (pos.equals("lenkta") || pos.equals("nuožulni") ? prefix + "dalis (" + pos + ")" : prefix + pos)
                    : prefix.trim() + " (" + pos + ")";
            double a0 = miter(o, k), a1 = miter(o, k + 1);
            String cuts = "galai įstrižai " + Fmt.mm(Math.min(a0, a1)) + "° / " + Fmt.mm(Math.max(a0, a1)) + "°";
            String nt = (sg.arc() ? "Išskleistas " + (edge.isEmpty() ? "" : edge + " ") + "lanko ilgis, spindulys "
                    + Fmt.mm(sg.radius()) + ", styga " + Fmt.mm(sg.chord()) + "; " + Fmt.lowerFirst(note) : note) + "; " + cuts;
            String key = name + "|" + Math.round(sg.length()) + "|" + nt;
            qty.merge(key, 1, Integer::sum);
            first.putIfAbsent(key, new Object[] {name, sg.length(), nt});
        }
        qty.forEach((key, q) -> {
            Object[] f = first.get(key);
            add(items, (String) f[0], q, (double) f[1], w, t, mat, (String) f[2], kind);
        });
    }

    /** Įstrižo sujungimo kampas viršūnėje {@code k} (nuo statmens): pusė krypties pokyčio. */
    static double miter(Outline o, int k) {
        double[] a = o.seg(k - 1).tangent(1), b = o.seg(k).tangent(0);
        double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1]))));
        return Math.round(turn / 2 * 10) / 10.0;
    }

    /** Stiklo angos (staktos vidinio kontūro) arkos pakilimas: lankas koncentriškas išoriniam. */
    static double openingRise(WindowUnit u) {
        if (u.rise() <= 0.5) return 0;
        double r = (u.w() * u.w() / 4 + u.rise() * u.rise()) / (2 * u.rise()), ri = r - u.profile(), hw = u.w() / 2 - u.profile();
        return ri > hw ? ri - Math.sqrt(ri * ri - hw * hw) : 0;
    }

    /**
     * Laisvo dizaino karkaso vidinės lentos: horizontalios – per visą lauką tarp statramsčių, vertikalios – dalimis
     * tarp horizontalių lentų ir skersinių; ilgis su spygliais abiejuose galuose.
     */
    private static void innerBoards(List<Item> items, DoorSpec s, DoorGeometry g, String species, String tenon) {
        lt.duru.braizytojas.model.Outline in = lt.duru.braizytojas.views.LeafFrame.inner(s, g);
        if (in == null) return;
        List<lt.duru.braizytojas.model.InnerBoard> bs = s.innerBoards();
        List<double[][]> es = lt.duru.braizytojas.views.LeafFrame.innerEdges(s, g);
        List<double[]> bands = new ArrayList<>();
        double t2 = 2 * s.get(Param.TENON);
        for (int i = 0; i < bs.size(); i++) {
            if (bs.get(i).vertical() || es.get(i) == null) continue;
            double[][] e = es.get(i);
            double len = Math.min(e[0][2] - e[0][0], e[1][2] - e[1][0]);
            add(items, "Varčios vidinis skersinis", 1, Math.round(len + t2), bs.get(i).width(), g.leafT(), species, tenon,
                    Kind.LEAF_PART);
            bands.add(new double[] {e[0][1], e[1][1]});
        }
        for (int i = 0; i < bs.size(); i++) {
            if (!bs.get(i).vertical() || es.get(i) == null) continue;
            double[][] e = es.get(i);
            double lo = Math.max(e[0][1], e[1][1]), hi = Math.min(e[0][3], e[1][3]);
            for (double[] part : lt.duru.braizytojas.views.LeafFrame.minus(lo, hi, bands)) {
                add(items, "Varčios vidinė statinė lenta", 1, Math.round(part[1] - part[0] + t2), bs.get(i).width(), g.leafT(),
                        species, tenon, Kind.LEAF_PART);
            }
        }
    }

    /**
     * Stiklajuostės vienoje varčios pusėje aplink stiklo angą: tiesios – po kraštinę (galai 45°), lenktos – išilgai
     * lanko; laisvos formos ar užapvalintų kampų angai – vienas komplektas pagal perimetrą.
     */
    private static void beads(List<Item> items, String forWhat, DesignElement e, double w, double h, String wood) {
        String name = "Stiklajuostė " + forWhat;
        String note = "Vienoje pusėje; galai 45°";
        switch (e.shape()) {
            case RECT -> {
                if (e.r() > 0) {
                    add(items, name + " (komplektas)", 1, Math.round(e.pathLength()), w, h, wood,
                            "Visas perimetras; kampai užapvalinti R" + Fmt.mm(e.r()), Kind.DECOR);
                } else if (Math.abs(e.width() - e.height()) < 0.05) {
                    add(items, name, 4, e.width(), w, h, wood, note, Kind.DECOR);
                } else {
                    add(items, name + " (horizontali)", 2, e.width(), w, h, wood, note, Kind.DECOR);
                    add(items, name + " (vertikali)", 2, e.height(), w, h, wood, note, Kind.DECOR);
                }
            }
            case ARCH -> {
                double side = e.height() - e.rise();
                add(items, name + " (apačia)", 1, e.width(), w, h, wood, note, Kind.DECOR);
                if (side > 0.5) add(items, name + " (šonas)", 2, side, w, h, wood, note, Kind.DECOR);
                add(items, name + " (lenkta)", 1, Math.round(e.pathLength() - e.width() - 2 * side), w, h, wood,
                        "Lenkta pagal lanką, pakilimas " + Fmt.mm(e.rise()) + " mm", Kind.DECOR);
            }
            case CIRCLE -> add(items, name + " (apvali)", 1, Math.round(e.pathLength()), w, h, wood,
                    "Lenkta, skersmuo " + Fmt.mm(e.width()) + " mm", Kind.DECOR);
            default -> add(items, name + " (komplektas)", 1, Math.round(e.pathLength()), w, h, wood,
                    "Visas perimetras", Kind.DECOR);
        }
    }

    private static String places(double[] v) {
        return String.join(" / ", java.util.Arrays.stream(v).mapToObj(Fmt::mm).toList()) + " mm";
    }

    /** Dekoratyvinių stiklajuosčių pavadinimo pradžia. */
    public static final String DECOR_BEAD = "Dekoratyvinė stiklajuostė";

    /** Dekoratyvinės stiklajuostės: vienodo ilgio detalės – viena eilutė; kiekis – abiem pusėms, jei klijuojama abipus. */
    private static void decorBeads(List<Item> items, String forWhat, List<lt.duru.braizytojas.model.GlassBars.Piece> pieces,
                                   lt.duru.braizytojas.model.GlassBars b, double[] clear, String wood) {
        java.util.Map<String, Integer> qty = new java.util.LinkedHashMap<>();
        java.util.Map<String, lt.duru.braizytojas.model.GlassBars.Piece> first = new java.util.HashMap<>();
        for (lt.duru.braizytojas.model.GlassBars.Piece p : pieces) {
            String key = p.vertical() + "|" + Fmt.mm(p.length()) + "|" + p.shaped();
            qty.merge(key, b.sides(), Integer::sum);
            first.putIfAbsent(key, p);
        }
        String note = "Klijuojama ant stiklo " + (b.both() ? "abiejose pusėse" : "vienoje pusėje") + "; langeliai "
                + b.cols() + "×" + b.rows();
        // Laisvai sudėtoms – vietos klijavimui: nuo matomo stiklo krašto iki juostelės krašto
        String vx = b.xs().isEmpty() ? "" : "; nuo stiklo kairės: " + places(b.starts(true, clear[2] - clear[0]));
        String hy = b.ys().isEmpty() ? "" : "; nuo stiklo apačios: " + places(b.starts(false, clear[3] - clear[1]));
        qty.forEach((key, q) -> {
            lt.duru.braizytojas.model.GlassBars.Piece p = first.get(key);
            add(items, DECOR_BEAD + " " + forWhat + (p.vertical() ? " (vertikali)" : " (horizontali)"), q, p.length(), b.width(),
                    b.thick(), wood, note + (p.shaped() ? "; galas pagal stiklo kontūrą (ilgis – ilgiausia vieta)" : "; galai 90°")
                            + (p.vertical() ? vx : hy),
                    Kind.DECOR);
        });
    }

    /** Apvadai abiejose pusėse; vienodos pusės sujungiamos į vieną eilutę. */
    private static void architraves(List<Item> items, DoorSpec s, DoorGeometry g, String mat) {
        if (s.architraves() == Architraves.NONE) return;
        double aw = s.get(Param.ARCH_W);
        double at = s.get(Param.ARCH_T);
        double p = g.profile();
        double[] rv = {DoorGeometry.archReveal(s), DoorGeometry.archReveal(s)};
        ArchJoint[] joint = {s.jointA(), s.jointB()};
        int sides = s.architraves() == Architraves.BOTH ? 2 : 1;
        if (lt.duru.braizytojas.model.Trim.active(s)) {
            // Durys su langais: apvadai visam gaminiui (abiejose pusėse vienodi), vienodos detalės – viena eilutė
            java.util.Map<String, Integer> qty = new java.util.LinkedHashMap<>();
            java.util.Map<String, lt.duru.braizytojas.model.Trim.Piece> first = new java.util.HashMap<>();
            for (lt.duru.braizytojas.model.Trim.Piece pc : lt.duru.braizytojas.model.Trim.pieces(s)) {
                String key = pc.name() + "|" + Math.round(pc.length()) + "|" + pc.ends();
                qty.merge(key, sides, Integer::sum);
                first.putIfAbsent(key, pc);
            }
            qty.forEach((key, q) -> {
                lt.duru.braizytojas.model.Trim.Piece pc = first.get(key);
                add(items, pc.name(), q, Math.round(pc.length()), aw, at, mat,
                        pc.ends().substring(0, 1).toUpperCase() + pc.ends().substring(1)
                                + (pc.name().contains("siūlėje") ? "; centruojamas per siūlę" : ""), Kind.ARCHITRAVE);
            });
            return;
        }
        boolean same = sides == 2 && rv[0] == rv[1] && joint[0] == joint[1];
        for (int i = 0; i < (same ? 1 : sides); i++) {
            int mult = same ? 2 : 1;
            String suffix = sides == 2 && !same ? (i == 0 ? " (varčios pusė)" : " (kita pusė)") : "";
            if (g.shaped()) {
                // Apvadai seka staktos kontūrą: matuojama išorinė briauna, galai pjaunami pagal kampą.
                Outline outer = g.frameOffset(p - rv[i] - aw);
                sides(items, outer, "Apvadas vertikalus" + suffix, aw, at, mat, "Viršus pjaunamas pagal kampą", mult);
                tops(items, outer, "Apvadas viršutinis" + suffix, null, aw, at, mat, Kind.ARCHITRAVE, mult, "išorinis");
                continue;
            }
            double vertical = g.frameH() - p + rv[i] + aw;
            double inner = g.frameW() - 2 * p + 2 * rv[i];
            boolean miter = joint[i] == ArchJoint.MITER_45;
            add(items, "Apvadas vertikalus" + suffix, 2 * mult, vertical, aw, at, mat,
                    miter ? "Viršus pjaunamas 45° kampu, ilgis – ilgojoje pusėje" : "Galai pjaunami 90° kampu",
                    Kind.ARCHITRAVE);
            add(items, "Apvadas horizontalus" + suffix, mult, miter ? inner + 2 * aw : inner, aw, at, mat,
                    miter ? "Abu galai pjaunami 45° kampu" : "90° kampu, tarp vertikalių apvadų", Kind.ARCHITRAVE);
        }
    }

    /**
     * Viršutinės kontūro kraštinės (be apačios ir šonų), vienodos sujungiamos į vieną eilutę.
     * {@code curved} – lenktos detalės pavadinimo priedas ({@code null} – apvadams: „Apvadas lenktas“).
     */
    private static void tops(List<Item> items, Outline o, String name, String curved, double w, double t, String mat,
                             Kind kind, int mult, String edge) {
        int n = o.size();
        List<List<Integer>> groups = new ArrayList<>();
        for (int k = 2; k < n - 1; k++) {
            Outline.Seg a = o.seg(k);
            List<Integer> found = null;
            for (List<Integer> gr : groups) {
                Outline.Seg b = o.seg(gr.get(0));
                if (Math.abs(a.length() - b.length()) < 0.5 && Math.abs(Math.abs(a.bulge()) - Math.abs(b.bulge())) < 1e-4) found = gr;
            }
            if (found == null) groups.add(found = new ArrayList<>());
            found.add(k);
        }
        int straight = 0, arcs = 0;
        for (List<Integer> gr : groups) {
            if (o.seg(gr.get(0)).arc()) arcs++;
            else straight++;
        }
        int si = 0, ai = 0;
        for (List<Integer> gr : groups) {
            Outline.Seg sg = o.seg(gr.get(0));
            String label;
            if (curved == null) {
                label = sg.arc() ? name.replace("viršutinis", "lenktas") : name;
                int idx = sg.arc() ? ++ai : ++si;
                if ((sg.arc() ? arcs : straight) > 1) label = label.replaceFirst("(Apvadas \\S+)", "$1 " + idx);
            } else {
                int idx = sg.arc() ? ++ai : ++si;
                label = name + ((sg.arc() ? arcs : straight) > 1 ? " " + idx : "") + (sg.arc() ? " (" + curved + ")" : "");
            }
            String note = sg.arc()
                    ? "Išskleistas " + (edge.isEmpty() ? "" : edge + " ") + "lanko ilgis, spindulys " + Fmt.mm(sg.radius())
                            + ", styga " + Fmt.mm(sg.chord()) + "; " + cuts(o, gr.get(0))
                    : cuts(o, gr.get(0));
            add(items, label, gr.size() * mult, sg.length(), w, t, mat, note, kind);
        }
    }

    /** Šoninės kontūro kraštinės (1 ir paskutinė): vienodo ilgio – viena eilutė po 2. */
    private static void sides(List<Item> items, Outline o, String name, double w, double t, String mat, String note, int mult) {
        Outline.Seg r = o.seg(1), l = o.seg(-1);
        Kind kind = name.startsWith("Apvadas") ? Kind.ARCHITRAVE : Kind.FRAME;
        if (Math.abs(r.length() - l.length()) < 0.5) {
            add(items, name, 2 * mult, r.length(), w, t, mat, note, kind);
        } else {
            add(items, name + " (kairysis)", mult, l.length(), w, t, mat, note, kind);
            add(items, name + " (dešinysis)", mult, r.length(), w, t, mat, note, kind);
        }
    }

    /** Detalės galų pjūvio kampai (nuo statmeno), kai gretimos detalės sujungiamos įstrižai. */
    static String cuts(Outline o, int k) {
        return "galai pjaunami " + Fmt.mm(cutAngle(o, k)) + "° / " + Fmt.mm(cutAngle(o, k + 1)) + "°";
    }

    /** Įstrižo sujungimo kampas viršūnėje {@code k}: pusė krypties pokyčio; prie grindų – 0°. */
    static double cutAngle(Outline o, int k) {
        int n = o.size();
        int kk = Math.floorMod(k, n);
        if (kk == 0 || kk == 1) return 0;
        double[] a = o.seg(kk - 1).tangent(1), b = o.seg(kk).tangent(0);
        double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1]))));
        return Math.round(turn / 2 * 10) / 10.0;
    }

    /** Laisvo dizaino elementai: stiklai ir filingai atskirai, grioveliai – frezavimo suvestinė. */
    private static void design(List<Item> items, DoorSpec s, double groove) {
        int glass = 0, panel = 0, strip = 0, profile = 0, insert = 0, handle = 0;
        String wood = s.info(Info.SPECIES).isBlank() ? "Mediena" : s.info(Info.SPECIES);
        String desc = s.info(Info.PANEL_DESC);
        String panelMat = desc.isBlank() ? "MDF" : desc;
        java.util.Map<String, double[]> grooves = new java.util.LinkedHashMap<>();
        for (DesignElement e : s.design()) {
            String shape = switch (e.shape()) {
                case RECT -> e.r() > 0 ? "stačiakampis, kampų spindulys " + Fmt.mm(e.r()) : "stačiakampis";
                case ARCH -> "su arka, pakilimas " + Fmt.mm(e.rise());
                case CIRCLE -> "apvalus, skersmuo " + Fmt.mm(e.width());
                case LINE -> "linija";
                case POLY -> "laisva forma (" + e.poly().size() + " kampų)";
                case PATH -> "ornamentas (" + e.orn().strokes().size() + " linijų)";
            };
            DesignElement.Attrs at = e.attrs();
            String extra = (e.angle() != 0 ? "; pasuktas " + Fmt.mm(e.angle()) + "°" : "");
            switch (e.kind()) {
                case GLASS -> {
                    String nm = "Stiklas " + (++glass) + (at.name().isEmpty() ? "" : " – " + at.name());
                    double in = at.beads() ? s.get(Param.GLASS_REBATE) : groove;
                    add(items, nm, 1, e.height() + 2 * in, e.width() + 2 * in, at.thickness() > 0 ? at.thickness() : GLASS_T,
                            at.material().isEmpty() ? "Grūdintas stiklas" : at.material(),
                            shape + (at.beads() ? "; įleidimas į falcą po " + Fmt.mm(in) + " mm, tvirtinamas stiklajuostėmis"
                                    : "; su įleidimu po " + Fmt.mm(in) + " mm") + extra, Kind.GLASS);
                    if (at.beads()) beads(items, "stiklui " + glass, e, at.beadW(), at.beadH(), wood);
                    decorBeads(items, "stiklui " + glass, e.barPieces(), at.bars(), e.clearBounds(), wood);
                }
                case PANEL -> add(items, "Filingas " + (++panel) + (at.name().isEmpty() ? "" : " – " + at.name()), 1,
                        e.height() + 2 * groove, e.width() + 2 * groove, at.thickness() > 0 ? at.thickness() : s.get(Param.PANEL_T),
                        at.material().isEmpty() ? panelMat : at.material(),
                        shape + "; su įleidimu po " + Fmt.mm(groove) + " mm" + extra, Kind.PANEL);
                case STRIP -> add(items, "Juosta " + (++strip) + (at.name().isEmpty() ? "" : " – " + at.name()), 1,
                        Math.max(e.width(), e.height()), Math.min(e.width(), e.height()), at.thickness() > 0 ? at.thickness() : 10,
                        at.material().isEmpty() ? wood : at.material(), "Užklijuojama ant varčios" + extra, Kind.DECOR);
                case PROFILE -> add(items, "Profilis " + (++profile) + (at.name().isEmpty() ? "" : " – " + at.name()), 1,
                        Math.round(e.pathLength()), e.tool(), at.thickness() > 0 ? at.thickness() : 15,
                        at.material().isEmpty() ? wood : at.material(),
                        "Dekoratyvinis profilis: " + shape + ", ilgis – išorinis kontūras, kampai įstrižai" + extra, Kind.DECOR);
                case INSERT -> add(items, "Įdėklas " + (++insert) + (at.name().isEmpty() ? "" : " – " + at.name()), 1,
                        e.height(), e.width(), at.thickness() > 0 ? at.thickness() : e.depth(),
                        at.material().isEmpty() ? "Fanera" : at.material(),
                        shape + "; kišenė varčioje " + Fmt.mm(e.depth()) + " mm gylio" + extra, Kind.PANEL);
                case HANDLE -> add(items, "Papildoma rankena " + (++handle) + (at.name().isEmpty() ? "" : " – " + at.name()), 1,
                        0, 0, 0, at.material(), "Padėtis: X " + Fmt.mm(e.center()[0]) + ", Y " + Fmt.mm(e.center()[1])
                                + " mm nuo varčios kairiojo apatinio kampo; " + Fmt.mm(e.width()) + "×" + Fmt.mm(e.height()) + " mm",
                        Kind.HARDWARE);
                case GROOVE -> grooves.merge(Fmt.mm(e.tool()) + "|" + Fmt.mm(e.depth()),
                        new double[] {1, e.pathLength()}, (a, b) -> new double[] {a[0] + b[0], a[1] + b[1]});
            }
        }
        for (var en : grooves.entrySet()) {
            String[] td = en.getKey().split("\\|");
            double[] v = en.getValue();
            add(items, "Frezavimas – grioveliai", (int) v[0], 0, 0, 0, "",
                    "Bendras ilgis " + String.format(java.util.Locale.forLanguageTag("lt"), "%.2f", v[1] / 1000)
                            + " m, freza " + td[0] + " mm, gylis " + td[1] + " mm (abi pusės – pagal brėžinį)", Kind.MACHINING);
        }
    }

    /** Furnitūra pagal pasirinktus vyrių, rankenos ir spynos tipus. */
    private static void hardware(List<Item> items, DoorSpec s, DoorGeometry g) {
        String fin = s.info(Info.FITTINGS_FINISH);
        HingeType ht = s.hingeType();
        boolean pair = s.doubleDoor();
        add(items, "Vyriai – " + Fmt.lowerFirst(ht.label), s.hingeCount() * (pair ? 2 : 1), 0, 0, 0, fin,
                model(s, Info.HINGE_MODEL) + Fmt.mm(g.hingeLen()) + " mm, apkrova iki " + Fmt.mm(ht.capacityKg) + " kg/vnt.",
                Kind.HARDWARE);
        add(items, "Rankenų komplektas – " + Fmt.lowerFirst(s.handleType().label), 1, 0, 0, 0, fin,
                model(s, Info.HANDLE_MODEL) + "ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
        if (pair && s.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY) {
            add(items, "Netikra rankena (pasyviojoje varčioje)", 1, 0, 0, 0, fin,
                    "Be mechanizmo, ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
        }
        LockType lt = s.lockType();
        String lockNote = "atstumas iki ašies " + Fmt.mm(g.backset()) + " mm"
                + (lt.hasCylinder() ? ", tarp ašių " + Fmt.mm(s.get(Param.LOCK_OFFSET)) + " mm" : "");
        add(items, lt.partName, 1, 0, 0, 0, fin, model(s, Info.LOCK_MODEL) + lockNote, Kind.HARDWARE);
        switch (lt) {
            case CILINDRINE -> {
                int half = cylinderHalf(g.leafT());
                add(items, "Cilindras (įdėklas) " + half + "/" + half, 1, 0, 0, 0, fin,
                        "Varčios storiui " + Fmt.mm(g.leafT()) + " mm", Kind.HARDWARE);
                add(items, "Cilindro rozetė", 2, 0, 0, 0, fin, "", Kind.HARDWARE);
            }
            case RAKTAS -> add(items, "Raktas BB", 2, 0, 0, 0, "", "", Kind.HARDWARE);
            case WC -> add(items, "WC suktukas su indikatoriumi", 1, 0, 0, 0, fin, "", Kind.HARDWARE);
            default -> {
            }
        }
        if (s.threshold() == Threshold.DROP) {
            if (pair) {
                DoorGeometry gp = DoorGeometry.of(s.main().otherLeaf()), ga = DoorGeometry.of(s.main());
                add(items, "Nuleidžiamas slenkstis (automatinis)", 2, 0, 0, 0, fin,
                        "Po vieną kiekvienos varčios apačioje, ilgiai ~" + Fmt.mm(Math.floor((ga.leafW() - 20) / 10) * 10)
                                + " ir ~" + Fmt.mm(Math.floor((gp.leafW() - 20) / 10) * 10) + " mm", Kind.HARDWARE);
            } else {
                add(items, "Nuleidžiamas slenkstis (automatinis)", 1, 0, 0, 0, fin,
                        "Įfrezuojamas varčios apačioje, ilgis ~" + Fmt.mm(Math.floor((g.leafW() - 20) / 10) * 10) + " mm", Kind.HARDWARE);
            }
        }
        if (pair) {
            add(items, lt == LockType.MAGNETINE ? "Magnetinė priešplokštė (pasyviojoje varčioje)"
                    : "Spynos priešplokštė (pasyviojoje varčioje)", 1, 0, 0, 0, fin,
                    "Susitikimo krašte, ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
            add(items, "Špingaletas įleidžiamas", 2, 0, 0, 0, fin,
                    "Pasyviojoje varčioje: į staktą ir " + (s.threshold().wood() ? "slenkstį" : "grindis"), Kind.HARDWARE);
            add(items, "Špingaleto lizdas", 2, 0, 0, 0, fin,
                    "Staktoje ir " + (s.threshold().wood() ? "slenkstyje" : "grindyse") + ", " + Fmt.mm(boltX(s))
                            + " mm nuo kairės", Kind.HARDWARE);
        } else {
            add(items, lt == LockType.MAGNETINE ? "Magnetinė priešplokštė (staktoje)" : "Sklendės plokštelė (staktoje)",
                    1, 0, 0, 0, fin, "Ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
        }
    }

    /** Modelio pavadinimas pastabos pradžiai, pvz., „Pivota FX2 80 3-D; “. */
    private static String model(DoorSpec s, Info i) {
        String m = s.info(i);
        return m.isBlank() ? "" : m + "; ";
    }

    /**
     * Cilindro pusės ilgis: pusė varčios storio ir 10 mm rozetei, suapvalinta iki 5 mm
     * (pvz., 40 mm varčiai – 30/30).
     */
    public static int cylinderHalf(double leafT) {
        return (int) (Math.ceil((leafT / 2 + 10) / 5) * 5);
    }

    private static void add(List<Item> items, String name, int qty, double l, double w, double t, String mat, String note,
                            Kind kind) {
        items.add(new Item(items.size() + 1, name, qty, l, w, t, mat == null ? "" : mat, note, kind));
    }
}
