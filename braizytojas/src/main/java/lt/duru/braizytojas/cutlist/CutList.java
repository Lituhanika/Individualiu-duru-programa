package lt.duru.braizytojas.cutlist;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;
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
        HARDWARE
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
        double side = g.frameH() - p + joint;
        add(items, "Staktos šonas (vyrių pusė)", 1, side, d, p, frameMat, hingeNote, Kind.FRAME);
        add(items, "Staktos šonas (spynos pusė)", 1, side, d, p, frameMat, lockNote, Kind.FRAME);
        add(items, "Staktos viršus", 1, g.frameW(), d, p, frameMat,
                joint > 0 ? "Šonų įleidimas " + Fmt.mm(joint) + " mm" : "", Kind.FRAME);
        if (!g.rebated()) {
            // Lygiai varčiai klijuojama išlaida; užlaidinėje staktoje išlaida išfrezuojama profilyje.
            add(items, "Išlaidos juosta šoninė", 2, g.frameH() - p, g.stopW(), g.stopT(), frameMat,
                    "Klijuojama prie staktos šonų", Kind.FRAME);
            add(items, "Išlaidos juosta viršutinė", 1, innerW - 2 * g.stopW(), g.stopW(), g.stopT(), frameMat,
                    "Tarp šoninių juostų", Kind.FRAME);
        }

        // Varčia
        String leafNote = s.construction().label + ", " + s.hingeSide().label.toLowerCase() + " vyriai"
                + (g.rebated() ? ", apifrezuotas matmuo" : "");
        boolean framed = s.construction() != Construction.AKLINA;
        add(items, "Varčia", 1, g.leafH(), g.leafW(), g.leafT(), s.info(Info.FINISH), leafNote,
                framed ? Kind.LEAF : Kind.LEAF_PART);
        if (framed) {
            double stile = s.get(Param.STILE_W);
            double stileLen = g.leafH() + s.get(Param.STILE_ALLOW);
            double railLen = g.leafW() - 2 * stile + 2 * s.get(Param.TENON);
            String species = s.info(Info.SPECIES);
            String tenon = "Su spygliais po " + Fmt.mm(s.get(Param.TENON)) + " mm";
            add(items, "Varčios šonas", 2, stileLen, stile, g.leafT(), species,
                    "Su " + Fmt.mm(s.get(Param.STILE_ALLOW)) + " mm priedu", Kind.LEAF_PART);
            add(items, "Varčios viršus", 1, railLen, s.get(Param.TOP_RAIL), g.leafT(), species, tenon, Kind.LEAF_PART);
            if (s.construction() == Construction.ISTIKLINTA || s.panelCount() > 1) {
                add(items, "Varčios vidurys", 1, railLen, s.get(Param.MID_RAIL), g.leafT(), species, tenon, Kind.LEAF_PART);
            }
            add(items, "Varčios apačia", 1, railLen, s.get(Param.BOTTOM_RAIL), g.leafT(), species, tenon, Kind.LEAF_PART);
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
            add(items, "Stiklas", 1, gl.h() + 2 * groove, gl.w() + 2 * groove, GLASS_T, "Grūdintas stiklas", grooveNote, Kind.GLASS);
        }

        architraves(items, s, g, frameMat);
        hardware(items, s, g);
        return items;
    }

    /** Apvadai abiejose pusėse; vienodos pusės sujungiamos į vieną eilutę. */
    private static void architraves(List<Item> items, DoorSpec s, DoorGeometry g, String mat) {
        if (s.architraves() == Architraves.NONE) return;
        double aw = s.get(Param.ARCH_W);
        double at = s.get(Param.ARCH_T);
        double p = g.profile();
        double[] rv = {s.get(Param.ARCH_REVEAL), s.get(Param.ARCH_REVEAL_B)};
        ArchJoint[] joint = {s.jointA(), s.jointB()};
        int sides = s.architraves() == Architraves.BOTH ? 2 : 1;
        boolean same = sides == 2 && rv[0] == rv[1] && joint[0] == joint[1];
        for (int i = 0; i < (same ? 1 : sides); i++) {
            int mult = same ? 2 : 1;
            String suffix = sides == 2 && !same ? (i == 0 ? " (varčios pusė)" : " (kita pusė)") : "";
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

    /** Furnitūra pagal pasirinktus vyrių, rankenos ir spynos tipus. */
    private static void hardware(List<Item> items, DoorSpec s, DoorGeometry g) {
        String fin = s.info(Info.FITTINGS_FINISH);
        HingeType ht = s.hingeType();
        add(items, "Vyriai – " + Fmt.lowerFirst(ht.label), s.hingeCount(), 0, 0, 0, fin,
                model(s, Info.HINGE_MODEL) + Fmt.mm(g.hingeLen()) + " mm, apkrova iki " + Fmt.mm(ht.capacityKg) + " kg/vnt.",
                Kind.HARDWARE);
        add(items, "Rankenų komplektas – " + Fmt.lowerFirst(s.handleType().label), 1, 0, 0, 0, fin,
                model(s, Info.HANDLE_MODEL) + "ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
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
        add(items, lt == LockType.MAGNETINE ? "Magnetinė priešplokštė (staktoje)" : "Sklendės plokštelė (staktoje)",
                1, 0, 0, 0, fin, "Ašis " + Fmt.mm(g.handleY()) + " mm nuo grindų", Kind.HARDWARE);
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
