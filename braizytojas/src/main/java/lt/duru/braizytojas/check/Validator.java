package lt.duru.braizytojas.check;

import static lt.duru.braizytojas.check.Issue.error;
import static lt.duru.braizytojas.check.Issue.warning;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.util.Fmt;

/**
 * Techninės durų gamybos taisyklės. Klaidos reiškia, kad pagal brėžinį durų pagaminti negalima
 * (detalės nesutelpa ar persidengia), įspėjimai – kad reikšmė neįprasta ir verta ją patikrinti.
 */
public final class Validator {
    public static final double MIN_LEAF_W = 500;
    public static final double MAX_LEAF_W = 1100;
    public static final double MIN_LEAF_H = 1800;
    public static final double MAX_LEAF_H = 2400;
    public static final double MIN_STOP_OVERLAP = 5;
    public static final double MIN_PANEL = 150;
    public static final double MIN_HINGE_SPACING = 200;
    public static final double MIN_CLEAR_WIDTH = 700;

    private Validator() {
    }

    public static List<Issue> validate(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Issue> out = new ArrayList<>();

        // Varčios matmenys
        if (g.leafW() < MIN_LEAF_W) {
            out.add(error(Param.OPENING_W, "Varčia per siaura: " + Fmt.mm(g.leafW()) + " mm (mažiausiai "
                    + Fmt.mm(MIN_LEAF_W) + " mm). Padidinkite angos plotį arba sumažinkite staktos profilį."));
        } else if (g.leafW() > MAX_LEAF_W) {
            out.add(warning(Param.OPENING_W, "Plati varčia (" + Fmt.mm(g.leafW())
                    + " mm) – patikrinkite vyrių apkrovą arba apsvarstykite dvivėres duris."));
        }
        if (g.leafH() < MIN_LEAF_H) {
            out.add(error(Param.OPENING_H, "Varčia per žema: " + Fmt.mm(g.leafH()) + " mm (mažiausiai "
                    + Fmt.mm(MIN_LEAF_H) + " mm)."));
        } else if (g.leafH() > MAX_LEAF_H) {
            out.add(warning(Param.OPENING_H, "Aukšta varčia (" + Fmt.mm(g.leafH())
                    + " mm) – rekomenduojamas trečias vyris ir stabilizuota šerdis."));
        }

        // Stakta ir išlaida
        double needDepth = g.leafT() + (g.rebated() ? 0 : g.stopT()) + 10;
        if (g.depth() < needDepth) {
            out.add(error(Param.WALL, "Staktos gylis " + Fmt.mm(g.depth()) + " mm per mažas varčiai"
                    + (g.rebated() ? "" : " ir išlaidai") + " (reikia bent " + Fmt.mm(needDepth) + " mm)."));
        }
        if (g.rebated()) {
            if (g.stopOverlap() < MIN_STOP_OVERLAP) {
                out.add(error(Param.LEAF_LAP, "Užlaida užeina ant staktos tik " + Fmt.mm(g.stopOverlap())
                        + " mm už tarpo – reikia bent " + Fmt.mm(MIN_STOP_OVERLAP) + " mm."));
            }
            if (g.lap() >= g.profile()) {
                out.add(error(Param.LEAF_LAP, "Užlaida turi būti siauresnė už staktos profilį."));
            }
            if (g.lipT() > g.leafT() - 10) {
                out.add(error(Param.LIP_T, "Užlaidos storis turi būti bent 10 mm mažesnis už varčios storį."));
            }
        } else if (g.stopOverlap() < MIN_STOP_OVERLAP) {
            out.add(error(Param.STOP_W, "Varčia užeina ant išlaidos tik " + Fmt.mm(g.stopOverlap())
                    + " mm – reikia bent " + Fmt.mm(MIN_STOP_OVERLAP) + " mm (padidinkite išlaidos plotį arba sumažinkite šoninį tarpą)."));
        }

        // Tarpai
        range(out, s, Param.GAP_SIDE, 2, 5, "Šoninis tarpas");
        range(out, s, Param.GAP_TOP, 2, 5, "Viršutinis tarpas");
        if (s.get(Param.GAP_FLOOR) < 5) {
            out.add(warning(Param.GAP_FLOOR, "Mažas tarpas iki grindų – varčia gali kliūti už grindų dangos."));
        } else if (s.get(Param.GAP_FLOOR) > 15) {
            out.add(warning(Param.GAP_FLOOR, "Didelis tarpas iki grindų – prastesnė garso izoliacija."));
        }
        if (s.get(Param.MOUNT_GAP) < 8) {
            out.add(warning(Param.MOUNT_GAP, "Montavimo tarpas mažesnis nei 8 mm – sunku užpildyti putomis."));
        } else if (s.get(Param.MOUNT_GAP) > 30) {
            out.add(warning(Param.MOUNT_GAP, "Montavimo tarpas didesnis nei 30 mm – angą verta susiaurinti."));
        }

        // Vyriai
        List<Double> h = g.hingeCenters();
        double half = g.hingeLen() / 2;
        if (h.get(0) - half < g.leafBottom() || h.get(h.size() - 1) + half > g.leafTop()) {
            out.add(error(Param.HINGE_TOP, "Vyriai netelpa varčioje – sumažinkite atstumus nuo varčios kraštų."));
        }
        for (int i = 1; i < h.size(); i++) {
            if (h.get(i) - h.get(i - 1) < MIN_HINGE_SPACING) {
                out.add(error(Param.HINGE_COUNT, "Vyriai per arti vienas kito (" + Fmt.mm(h.get(i) - h.get(i - 1))
                        + " mm tarp centrų, reikia bent " + Fmt.mm(MIN_HINGE_SPACING) + " mm)."));
                break;
            }
        }
        if (g.leafH() > MAX_LEAF_H && s.hingeCount() < 3) {
            out.add(warning(Param.HINGE_COUNT, "Aukštai varčiai rekomenduojami 3 vyriai."));
        }

        // Rankena ir spyna
        double handle = s.get(Param.HANDLE_H);
        if (handle < g.leafBottom() + 200 || handle > g.leafTop() - 200) {
            out.add(error(Param.HANDLE_H, "Rankena turi būti varčioje bent 200 mm nuo jos kraštų."));
        } else if (handle < 900 || handle > 1100) {
            out.add(warning(Param.HANDLE_H, "Įprastas rankenos aukštis – 900–1100 mm nuo grindų."));
        }
        if (g.lockY() < g.leafBottom() + 150) {
            out.add(error(Param.LOCK_OFFSET, "Spynos cilindras per žemai varčioje."));
        }
        hardware(out, s, g);

        // Konstrukcija
        if (s.construction() == Construction.REMINE) {
            for (Rect r : g.panels()) checkPanel(out, r, "Filingas");
        } else if (s.construction() == Construction.ISTIKLINTA) {
            checkPanel(out, g.glass(), "Stiklas");
        }

        // Apvadai turi uždengti montavimo tarpą ir užeiti ant sienos bent 10 mm.
        if (s.architraves() != Architraves.NONE) {
            Param[] reveals = s.architraves() == Architraves.BOTH
                    ? new Param[] {Param.ARCH_REVEAL, Param.ARCH_REVEAL_B} : new Param[] {Param.ARCH_REVEAL};
            for (Param rv : reveals) {
                double wallOverlap = s.get(Param.ARCH_W) - (g.profile() - s.get(rv)) - g.mountGap();
                if (wallOverlap < 10) {
                    out.add(error(Param.ARCH_W, "Apvadas neuždengia montavimo tarpo: ant sienos užeina tik "
                            + Fmt.mm(wallOverlap) + " mm (reikia bent 10 mm)."));
                    break;
                }
            }
            for (Param rv : reveals) {
                if (s.get(rv) >= g.profile()) {
                    out.add(error(rv, "Matoma staktos juosta turi būti siauresnė už staktos profilį."));
                }
            }
        }

        // Praėjimas ir pjūvis
        if (g.clearWidth() < MIN_CLEAR_WIDTH) {
            out.add(warning(Param.OPENING_W, "Laisvas praėjimo plotis tik " + Fmt.mm(g.clearWidth()) + " mm (mažiau nei "
                    + Fmt.mm(MIN_CLEAR_WIDTH) + " mm)."));
        }
        double sy = s.get(Param.SECTION_Y);
        if (sy <= g.leafBottom() || sy >= g.leafTop()) {
            out.add(warning(Param.SECTION_Y, "Pjūvis A–A turi kirsti varčią."));
        }
        return out;
    }

    /** Vyrių, rankenos ir spynos taisyklės. */
    private static void hardware(List<Issue> out, DoorSpec s, DoorGeometry g) {
        HingeType ht = s.hingeType();
        if (g.leafMassKg() > g.hingeCapacityKg()) {
            out.add(error(Param.HINGE_COUNT, "Varčios masė apie " + Fmt.mm(Math.round(g.leafMassKg())) + " kg viršija "
                    + s.hingeCount() + " vyrių leistiną apkrovą " + Fmt.mm(g.hingeCapacityKg())
                    + " kg – pridėkite vyrį arba rinkitės tvirtesnius vyrius."));
        }
        if (g.leafT() < ht.minLeafT) {
            out.add(error(Param.LEAF_T, "Vyriams „" + ht.label + "“ reikia bent " + Fmt.mm(ht.minLeafT)
                    + " mm storio varčios."));
        }

        double backset = g.backset();
        if (backset < 50 || backset > 70) {
            out.add(warning(Param.LOCK_BACKSET, "Įprastas spynos atstumas iki ašies – 50–70 mm."));
        }
        // Rėminėje ir įstiklintoje varčioje spyna ir rankena turi tilpti į statramstį.
        if (s.construction() != Construction.AKLINA) {
            double stile = s.get(Param.STILE_W);
            if (g.lockBody().w() > stile) {
                out.add(error(Param.LOCK_BACKSET, "Spynos korpusas (" + Fmt.mm(g.lockBody().w())
                        + " mm) netelpa į " + Fmt.mm(stile) + " mm rėmo statramstį."));
            } else if (backset + s.handleType().halfWidth > stile) {
                out.add(warning(Param.LOCK_BACKSET, "Rankenos " + (s.handleType() == HandleType.PLOKSTELE ? "plokštelė" : "rozetė")
                        + " užlips ant " + (s.construction() == Construction.ISTIKLINTA ? "stiklo" : "filingo") + "."));
            }
        }
        LockType lt = s.lockType();
        if (lt.hasCylinder()) {
            double sp = s.get(Param.LOCK_OFFSET);
            boolean standard = false;
            StringBuilder list = new StringBuilder();
            for (double v : lt.spacings()) {
                standard |= Math.abs(v - sp) < 0.01;
                if (list.length() > 0) list.append(", ");
                list.append(Fmt.mm(v));
            }
            if (!standard) {
                out.add(warning(Param.LOCK_OFFSET, "Nestandartinis atstumas " + Fmt.mm(sp) + " mm spynai „" + lt.label
                        + "“ (standartiniai: " + list + " mm)."));
            }
        }
        if (s.handleType() == HandleType.RUTULYS && lt != LockType.MAGNETINE && lt != LockType.SKLASTIS) {
            out.add(warning(null, "Apvali rankenėlė paprastai naudojama su skląsčiu arba magnetine spyna."));
        }
    }

    public static boolean hasErrors(List<Issue> issues) {
        return issues.stream().anyMatch(Issue::isError);
    }

    private static void range(List<Issue> out, DoorSpec s, Param p, double lo, double hi, String name) {
        double v = s.get(p);
        if (v < lo || v > hi) {
            out.add(warning(p, name + " " + Fmt.mm(v) + " mm – įprasta " + Fmt.mm(lo) + "–" + Fmt.mm(hi) + " mm."));
        }
    }

    private static void checkPanel(List<Issue> out, Rect r, String name) {
        if (r.w() < MIN_PANEL || r.h() < MIN_PANEL) {
            out.add(error(Param.STILE_W, name + " per mažas: " + Fmt.mm(r.w()) + " × " + Fmt.mm(r.h())
                    + " mm (mažiausiai " + Fmt.mm(MIN_PANEL) + " mm). Sumažinkite rėmo elementų plotį."));
        }
    }
}
