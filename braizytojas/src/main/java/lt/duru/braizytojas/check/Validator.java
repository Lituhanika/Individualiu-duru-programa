package lt.duru.braizytojas.check;

import static lt.duru.braizytojas.check.Issue.error;
import static lt.duru.braizytojas.check.Issue.warning;

import java.awt.geom.Area;
import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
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
    /** Mažiausias staktoje išfrezuotos išlaidos (atramos) gylis už varčios, mm. */
    public static final double MIN_STOP_DEPTH = 15;
    public static final double MIN_CLEAR_WIDTH = 700;
    /** Rekomenduojamas medienos plotis tarp išpjovų, mm (elementai iki varčios krašto neribojami). */
    public static final double DESIGN_EDGE = 40;
    public static final double MIN_CUTOUT = 80;
    /** Mažiausias slenksčio storis po išlaidos frezavimu, mm. */
    public static final double MIN_REBATE_REST = 8;
    /** Lango staktos dalis, likusi po stiklo falcu (stiklo atrama), mm. */
    public static final double MIN_WINDOW_LIP = 15;

    private Validator() {
    }

    /** Mažiausias dvivėrių durų pasyviosios varčios matomas plotis, mm. */
    public static final double MIN_PASSIVE_W = 250;

    /**
     * Visos taisyklės. Dvivėrėse tikrinamos abi varčios: kitos varčios pranešimai, kurių nėra tarp šios varčios
     * pranešimų, pridedami su užrašu „Aktyvioji / Pasyvioji varčia:“.
     */
    public static List<Issue> validate(DoorSpec s) {
        List<Issue> out = validateLeaf(s);
        if (!s.doubleDoor()) return out;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Issue i : out) seen.add(i.message());
        DoorSpec o = s.otherLeaf();
        String who = o.passiveRole() ? "Pasyvioji varčia: " : "Aktyvioji varčia: ";
        for (Issue i : validateLeaf(o)) {
            if (seen.contains(i.message())) continue;
            String m = i.message().startsWith("Pasyvioji varčia") ? i.message() : who + Fmt.lowerFirst(i.message());
            out.add(new Issue(i.level(), i.param(), m));
        }
        return out;
    }

    /** Vienos varčios (ir bendros durų) taisyklės. */
    private static List<Issue> validateLeaf(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Issue> out = new ArrayList<>();

        // Varčios matmenys
        if (g.passive()) {
            // Abiejų varčių vieta be tarpo; įvestas aktyviosios plotis gali būti ir didesnis, nei telpa
            double room = g.visibleW() + DoorGeometry.of(s.otherLeaf()).leafW(), wa = s.get(Param.ACTIVE_LEAF_W);
            double left = wa > 0 ? room - wa : g.visibleW();
            if (left < MIN_PASSIVE_W) {
                out.add(error(Param.ACTIVE_LEAF_W, "Pasyvioji varčia per siaura: "
                        + (left > 0 ? "matoma " + Fmt.mm(left) + " mm" : "jai nelieka vietos") + " (mažiausiai " + Fmt.mm(MIN_PASSIVE_W)
                        + " mm). Sumažinkite aktyviosios varčios plotį arba padidinkite angos plotį."));
            }
        } else if (g.leafW() < MIN_LEAF_W) {
            out.add(error(Param.OPENING_W, "Varčia per siaura: " + Fmt.mm(g.leafW()) + " mm (mažiausiai "
                    + Fmt.mm(MIN_LEAF_W) + " mm). Padidinkite angos plotį arba sumažinkite staktos profilį."));
        } else if (g.leafW() > MAX_LEAF_W) {
            out.add(warning(Param.OPENING_W, "Plati varčia (" + Fmt.mm(g.leafW())
                    + " mm) – patikrinkite vyrių apkrovą arba apsvarstykite dvivėres duris."));
        }
        if (g.leafFullH() < MIN_LEAF_H) {
            out.add(error(Param.OPENING_H, "Varčia per žema: " + Fmt.mm(g.leafFullH()) + " mm (mažiausiai "
                    + Fmt.mm(MIN_LEAF_H) + " mm)."));
        } else if (g.leafH() > MAX_LEAF_H) {
            out.add(warning(Param.OPENING_H, "Aukšta varčia (" + Fmt.mm(g.leafH())
                    + " mm) – rekomenduojamas trečias vyris ir stabilizuota šerdis."));
        }

        // Slenksčio išlaida: po frezavimo slenkstyje turi likti medienos
        if (s.threshold().rebated()) {
            double rb = s.get(Param.THRESHOLD_REBATE);
            if (s.get(Param.THRESHOLD_H) - rb < MIN_REBATE_REST) {
                out.add(error(Param.THRESHOLD_H, "Slenkstis per žemas išlaidai: po " + Fmt.mm(rb)
                        + " mm frezavimo turi likti bent " + Fmt.mm(MIN_REBATE_REST) + " mm (slenksčio aukštis bent "
                        + Fmt.mm(rb + MIN_REBATE_REST) + " mm)."));
            }
            double gw = s.get(Param.SEAL_GROOVE_W);
            if (gw > 0 && s.get(Param.SEAL_GROOVE_D) > 0 && gw >= rb) {
                out.add(error(Param.SEAL_GROOVE_W, "Griovelis tarpinei per platus: jis turi tilpti atramos šone ("
                        + Fmt.mm(rb) + " mm)."));
            }
        }

        // Stakta ir išlaida
        double needDepth = s.falc() ? g.leafT() - g.lipT() + s.get(Param.SEAL_GAP) + MIN_STOP_DEPTH
                : s.jambLip() ? g.leafT() + 10 : g.leafT() + s.get(Param.SEAL_GAP) + MIN_STOP_DEPTH + 10;
        if (g.depth() < needDepth) {
            out.add(error(Param.WALL, "Staktos gylis " + Fmt.mm(g.depth()) + " mm per mažas varčiai"
                    + (s.jambLip() ? "" : " ir išlaidai") + " (reikia bent " + Fmt.mm(needDepth) + " mm)."));
        }
        if (s.jambLip()) {
            // Staktos falcas įeina į varčios krašto išpjovą
            if (g.stopOverlap() < MIN_STOP_OVERLAP) {
                out.add(error(Param.JAMB_LIP_W, "Staktos falcas užeina ant varčios tik " + Fmt.mm(g.stopOverlap())
                        + " mm už tarpo – reikia bent " + Fmt.mm(MIN_STOP_OVERLAP) + " mm (platesnis falcas arba mažesnis tarpas)."));
            }
            if (s.get(Param.JAMB_LIP_T) + g.gapSide() > g.leafT() - 10) {
                out.add(error(Param.JAMB_LIP_T, "Staktos falcas per storas: už išpjovos varčioje turi likti bent 10 mm."));
            }
        } else if (s.falc()) {
            double fw = s.get(Param.FALC_W);
            if (g.stopOverlap() < MIN_STOP_OVERLAP) {
                out.add(error(Param.GAP_SIDE, "Varčia į falcą įeina tik " + Fmt.mm(g.stopOverlap()) + " mm už tarpo – reikia bent "
                        + Fmt.mm(MIN_STOP_OVERLAP) + " mm (mažesnis šoninis tarpas)."));
            }
            if (fw >= g.profile() - 10) {
                out.add(error(Param.PROFILE, "Staktos profilis per siauras – be falco turi likti bent 10 mm."));
            }
            if (g.lap() <= g.gapSide()) {
                out.add(error(Param.LEAF_LAP, "Užlaida turi būti platesnė už šoninį tarpą, kad uždengtų falcą."));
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
        arch(out, s, g);
        if (s.freeDesign()) design(out, s, g);

        // Konstrukcija
        if (s.construction() == Construction.REMINE) {
            for (Rect r : g.panels()) checkPanel(out, r, "Filingas");
        } else if (s.construction() == Construction.ISTIKLINTA) {
            checkPanel(out, g.glass(), "Stiklas");
        }

        // Apvadai: visada užeina 20 mm ant staktos, ant sienos – bent 10 mm; užlaida neturi užeiti ant apvado.
        if (s.architraves() != Architraves.NONE) {
            double onFrame = Math.min(DoorGeometry.ARCH_ON_FRAME, g.profile());
            double wallOverlap = s.get(Param.ARCH_W) - onFrame;
            if (wallOverlap < 10) {
                out.add(error(Param.ARCH_W, "Apvadas per siauras: ant sienos užeina tik "
                        + Fmt.mm(wallOverlap) + " mm (reikia bent 10 mm)."));
            }
            if (g.profile() < DoorGeometry.ARCH_ON_FRAME) {
                out.add(error(Param.PROFILE, "Staktos profilis siauresnis už " + Fmt.mm(DoorGeometry.ARCH_ON_FRAME)
                        + " mm – apvadas netelpa ant staktos."));
            } else if (s.falc() && g.leafLeft() < DoorGeometry.ARCH_ON_FRAME) {
                out.add(error(Param.PROFILE, "Užlaida užeina ant apvado: apvadas užima " + Fmt.mm(DoorGeometry.ARCH_ON_FRAME)
                        + " mm staktos, užlaida prasideda " + Fmt.mm(g.leafLeft()) + " mm nuo krašto – platinkite staktą."));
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
        // Langai: po stiklo falcu staktoje turi likti atrama stiklui
        double reb = s.get(Param.GLASS_REBATE), bw = lt.duru.braizytojas.model.WindowUnit.BEAD_W;
        boolean trim = lt.duru.braizytojas.model.Trim.active(s);
        for (int i = 0; i < s.windows().size(); i++) {
            lt.duru.braizytojas.model.WindowUnit wu = s.windows().get(i);
            double p = wu.profile();
            String nm = lt.duru.braizytojas.cutlist.CutList.windowName(i);
            if (wu.free()) {
                if (wu.outline().selfIntersects()) {
                    out.add(error(null, nm + ": lango kontūro kraštinės kertasi."));
                } else {
                    lt.duru.braizytojas.model.Outline in = wu.opening();
                    if (in.selfIntersects() || !in.ccw() || in.area() < 0.2 * wu.outline().area()
                            || in.width() < 2 * MIN_WINDOW_LIP || in.height() < 2 * MIN_WINDOW_LIP) {
                        out.add(error(null, nm + ": per siauras kontūro kampas ar dalis – " + Fmt.mm(p)
                                + " mm staktai neužtenka vietos stiklui."));
                    }
                }
                if (wu.w() < lt.duru.braizytojas.model.WindowUnit.MIN || wu.h() < lt.duru.braizytojas.model.WindowUnit.MIN) {
                    out.add(warning(null, nm + ": langas mažesnis nei " + Fmt.mm(lt.duru.braizytojas.model.WindowUnit.MIN) + " mm."));
                }
            }
            if (p - Math.max(reb, bw) < MIN_WINDOW_LIP) {
                out.add(error(Param.GLASS_REBATE, nm + ": staktos profilis " + Fmt.mm(p) + " mm per siauras – po "
                        + Fmt.mm(Math.max(reb, bw)) + " mm stiklo falco turi likti bent " + Fmt.mm(MIN_WINDOW_LIP) + " mm."));
            }
            double[] ob = wu.opening().bounds();
            bars(out, nm + ": ", wu.bars(), ob[2] - ob[0], ob[3] - ob[1], -1);
            if (reb > bw - 2) {
                out.add(error(Param.GLASS_REBATE, nm + ": stiklo įleidimas " + Fmt.mm(reb) + " mm netelpa po "
                        + Fmt.mm(bw) + " mm stiklajuoste."));
            }
            if (trim && s.get(Param.ARCH_W) / 2 > p) {
                out.add(error(Param.ARCH_W, nm + ": siūlės apvadas (po " + Fmt.mm(s.get(Param.ARCH_W) / 2)
                        + " mm ant staktos) užeina ant stiklo – lango staktos profilis tik " + Fmt.mm(p) + " mm."));
            }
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
        if (s.construction() == Construction.REMINE || s.construction() == Construction.ISTIKLINTA) {
            double stile = s.get(Param.STILE_W);
            if (g.lockBody().w() > stile) {
                out.add(error(Param.LOCK_BACKSET, "Spynos korpusas (" + Fmt.mm(g.lockBody().w())
                        + " mm) netelpa į " + Fmt.mm(stile) + " mm rėmo statramstį."));
            } else if (backset + s.handleType().halfWidth > stile) {
                out.add(warning(Param.LOCK_BACKSET, "Rankenos rozetė užlips ant " + (s.construction() == Construction.ISTIKLINTA ? "stiklo" : "filingo") + "."));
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
    }

    /** Arkinių ir laisvo kontūro durų taisyklės. */
    private static void arch(List<Issue> out, DoorSpec s, DoorGeometry g) {
        if (s.contour() != null) {
            contour(out, s, g);
            return;
        }
        double rise = s.get(Param.ARCH_RISE);
        if (rise <= 0) return;
        if (rise > g.frameW() / 2 + 0.01) {
            out.add(error(Param.ARCH_RISE, "Arkos pakilimas negali viršyti pusės staktos pločio ("
                    + Fmt.mm(g.frameW() / 2) + " mm)."));
        }
        if (g.leafTop() - g.leafBottom() < MIN_LEAF_H - 300) {
            out.add(error(Param.ARCH_RISE, "Per didelis arkos pakilimas – varčios šonai per žemi vyriams ir spynai."));
        }
    }

    /** Laisvo kontūro taisyklės: forma tinka durims, šonai pakankamai aukšti vyriams ir spynai. */
    private static void contour(List<Issue> out, DoorSpec s, DoorGeometry g) {
        String problem = s.contour().doorProblem();
        if (problem != null) {
            out.add(error(null, "Durų kontūras netinka: " + problem + ".").on(Issue.Target.CONTOUR));
            return;
        }
        if (g.leafTop() - g.leafBottom() < MIN_LEAF_H - 300) {
            out.add(error(null, "Varčios šonai per žemi vyriams ir spynai (" + Fmt.mm(g.leafTop() - g.leafBottom())
                    + " mm, reikia bent " + Fmt.mm(MIN_LEAF_H - 300) + " mm vertikalaus šono).").on(Issue.Target.CONTOUR));
        }
        if (s.construction() == Construction.REMINE || s.construction() == Construction.ISTIKLINTA) {
            out.add(error(null, "Laisvo kontūro varčia gaminama kaip plokštė – pasirinkite konstrukciją „"
                    + Construction.DIZAINAS.label + "“ arba „" + Construction.AKLINA.label + "“.").on(Issue.Target.LEAF));
        }
        double minSeg = Double.MAX_VALUE;
        for (Outline.Seg seg : g.frameOutline().segs()) minSeg = Math.min(minSeg, seg.length());
        if (minSeg < 3 * g.profile()) {
            out.add(warning(null, "Labai trumpa kontūro kraštinė (" + Fmt.mm(minSeg) + " mm) – staktos detalė bus per maža.").on(Issue.Target.CONTOUR));
        }
    }

    /** Mažiausias dekoratyvinių stiklajuosčių langelis, mm. */
    static final double MIN_PANE = 30;

    /** Dekoratyvinės stiklajuostės turi tilpti ant {@code w × h} matomo stiklo. */
    private static void bars(List<Issue> out, String who, lt.duru.braizytojas.model.GlassBars b, double w, double h, int element) {
        if (!b.active()) return;
        double[] c = b.cell(w, h);
        if (Math.min(c[0], c[1]) >= MIN_PANE) return;
        Issue is = c[0] < 1 || c[1] < 1
                ? error(null, who + "dekoratyvinės stiklajuostės netelpa ant stiklo – sumažinkite langelių skaičių ar juostelės plotį.")
                : warning(null, who + "dekoratyvinių stiklajuosčių langelis tik " + Fmt.mm(c[0]) + "×" + Fmt.mm(c[1])
                        + " mm (rekomenduojama bent " + Fmt.mm(MIN_PANE) + " mm).");
        out.add(element >= 0 ? is.on(Issue.Target.ELEMENT, element) : is);
    }

    /** Laisvo dizaino taisyklės: elementai varčios ribose (galima iki pat krašto), nepersidengia, palieka medienos tarp išpjovų. */
    private static void design(List<Issue> out, DoorSpec s, DoorGeometry g) {
        List<DesignElement> els = s.design();
        Outline leaf = g.leafLocal();
        Area zone = new Area(leaf.path());
        for (int i = 0; i < els.size(); i++) {
            DesignElement e = els.get(i);
            String name = (i + 1) + " (" + e.title() + ")";
            double[] b = e.footprint();
            boolean cut = e.kind().removesMaterial();   // išpjova arba įdėklo kišenė
            if (cut && (e.width() < MIN_CUTOUT || e.height() < MIN_CUTOUT)) {
                out.add(error(null, "Dizaino elementas " + name + " per mažas (mažiausiai " + Fmt.mm(MIN_CUTOUT) + " mm).")
                        .on(Issue.Target.ELEMENT, i));
            }
            if (e.kind() == DesignElement.Kind.GLASS && e.attrs().bars().active()) {
                double[] cb = e.clearBounds();
                bars(out, "Stiklas " + name + ": ", e.attrs().bars(), cb[2] - cb[0], cb[3] - cb[1], i);
                double gt = e.attrs().thickness() > 0 ? e.attrs().thickness() : lt.duru.braizytojas.cutlist.CutList.GLASS_T;
                double room = (g.leafT() - gt) / 2;
                if (e.attrs().bars().thick() > room) {
                    out.add(warning(null, "Stiklas " + name + ": dekoratyvinė stiklajuostė " + Fmt.mm(e.attrs().bars().thick())
                            + " mm storio išsikiša iš varčios paviršiaus (telpa iki " + Fmt.mm(Math.max(0, room)) + " mm).")
                            .on(Issue.Target.ELEMENT, i));
                }
            }
            Area outside = e.region();
            outside.subtract(zone);
            if (!outside.isEmpty() && area(outside) > 1) {
                out.add(error(null, "Dizaino elementas " + name + " išeina už varčios ribų.").on(Issue.Target.ELEMENT, i));
            }
            if (cut && overlaps(b, g.lockBody(), g.leafLeft(), g.leafBottom())
                    && distance(e.region(), lockArea(g)) < 0) {
                out.add(error(Param.LOCK_BACKSET, "Dizaino elementas " + name + " kerta spynos korpusą.").on(Issue.Target.ELEMENT, i));
            }
            for (int j = i + 1; j < els.size(); j++) {
                DesignElement f = els.get(j);
                // Pirma – greitai pagal gabaritus, arti esantiems – pagal tikras formas (apvalios, pasuktos, žiedai)
                double gap = gap(b, f.footprint());
                if (gap < DESIGN_EDGE) gap = distance(e.region(), f.region());
                boolean cut2 = f.kind().removesMaterial();
                if (cut && cut2 && gap < 0) {
                    out.add(error(null, "Dizaino elementai " + (i + 1) + " ir " + (j + 1) + " persidengia.").on(Issue.Target.ELEMENT, i, j));
                } else if (cut && cut2 && gap < DESIGN_EDGE) {
                    out.add(warning(null, "Tarp dizaino elementų " + (i + 1) + " ir " + (j + 1) + " lieka tik "
                            + Fmt.mm(gap) + " mm medienos (rekomenduojama bent " + Fmt.mm(DESIGN_EDGE) + " mm).")
                            .on(Issue.Target.ELEMENT, i, j));
                } else if (cut != cut2 && gap < 0) {
                    boolean groove = e.kind() == DesignElement.Kind.GROOVE || f.kind() == DesignElement.Kind.GROOVE;
                    out.add(warning(null, (groove ? "Griovelis kerta išpjovą ar įdėklą" : "Uždedamas elementas dengia išpjovą ar įdėklą")
                            + " (elementai " + (i + 1) + " ir " + (j + 1) + ").").on(Issue.Target.ELEMENT, i, j));
                }
            }
        }
    }

    /** Apytikslis srities plotas pagal ribas (mažoms paklaidoms atmesti). */
    private static double area(Area a) {
        java.awt.geom.Rectangle2D r = a.getBounds2D();
        return r.getWidth() * r.getHeight();
    }

    /** Atstumas tarp dviejų ribų stačiakampių (neigiamas – persidengia). */
    static double gap(double[] a, double[] b) {
        double dx = Math.max(a[0] - b[2], b[0] - a[2]);
        double dy = Math.max(a[1] - b[3], b[1] - a[3]);
        return Math.max(dx, dy);
    }

    private static Area lockArea(DoorGeometry g) {
        Rect r = g.lockBody();
        return new Area(new java.awt.geom.Rectangle2D.Double(r.x() - g.leafLeft(), r.y() - g.leafBottom(), r.w(), r.h()));
    }

    /** Tikras atstumas tarp dviejų formų kraštų, mm; -1 – formos persidengia plotu. */
    static double distance(Area a, Area b) {
        Area both = new Area(a);
        both.intersect(b);
        if (!both.isEmpty() && area(both) > 1) return -1;
        List<double[]> p = segments(a), q = segments(b);
        double best = Double.MAX_VALUE;
        for (double[] s : p) {
            for (double[] t : q) {
                best = Math.min(best, Math.min(
                        Math.min(java.awt.geom.Line2D.ptSegDist(t[0], t[1], t[2], t[3], s[0], s[1]),
                                java.awt.geom.Line2D.ptSegDist(t[0], t[1], t[2], t[3], s[2], s[3])),
                        Math.min(java.awt.geom.Line2D.ptSegDist(s[0], s[1], s[2], s[3], t[0], t[1]),
                                java.awt.geom.Line2D.ptSegDist(s[0], s[1], s[2], s[3], t[2], t[3]))));
            }
        }
        return Math.round(best * 10) / 10.0;
    }

    /** Formos kontūro atkarpos {x1, y1, x2, y2} (lankai suskaidyti 0,1 mm tikslumu). */
    private static List<double[]> segments(Area a) {
        List<double[]> out = new ArrayList<>();
        double[] c = new double[6];
        double sx = 0, sy = 0, x = 0, y = 0;
        for (java.awt.geom.PathIterator it = a.getPathIterator(null, 0.1); !it.isDone(); it.next()) {
            int type = it.currentSegment(c);
            if (type == java.awt.geom.PathIterator.SEG_MOVETO) {
                sx = x = c[0];
                sy = y = c[1];
                continue;
            }
            double nx = type == java.awt.geom.PathIterator.SEG_CLOSE ? sx : c[0];
            double ny = type == java.awt.geom.PathIterator.SEG_CLOSE ? sy : c[1];
            out.add(new double[] {x, y, nx, ny});
            x = nx;
            y = ny;
        }
        return out;
    }

    private static boolean overlaps(double[] local, DoorGeometry.Rect r, double ox, double oy) {
        double[] rb = {r.x() - ox, r.y() - oy, r.right() - ox, r.top() - oy};
        return gap(local, rb) < 0;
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
