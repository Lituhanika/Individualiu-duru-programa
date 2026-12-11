package lt.duru.braizytojas.price;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.cutlist.OrderSummary;
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Order.Rate;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.util.Fmt;

/**
 * Užsakymo kainodara iš medžiagų ir darbo. Kiekiai imami iš detalių sąrašo ir medžiagų suvestinės
 * (tos pačios sąnaudų normos), kainos – iš projekto kainyno.
 *
 * <p>Savikaina = medžiagos + furnitūra + apdirbimas + darbas. Kaina be PVM = savikaina + antkainis
 * (+ montavimas ir pristatymas), toliau – nuolaida, PVM ir galutinė suma. Kliento kainos apvalinamos
 * iki cento kiekvienoje eilutėje, todėl pasiūlymo eilučių suma sutampa su rezultatu.
 */
public final class Pricing {
    /** Sąmatos eilutė: kiekis × vieneto kaina. */
    public record Line(String name, double qty, String unit, double unitPrice) {
        public double sum() {
            return qty * unitPrice;
        }
    }

    /** Sąmatos grupė (medžiagos, furnitūra, apdirbimas, darbas). */
    public record Group(String name, List<Line> lines) {
        public double sum() {
            return lines.stream().mapToDouble(Line::sum).sum();
        }
    }

    /** Vienos pozicijos savikaina (vienoms durims) ir kliento kaina. */
    public record PositionPrice(Position position, List<Group> groups, double hours, double unitCost, double unitPrice) {
        public int qty() {
            return position.qty();
        }

        public double cost() {
            return unitCost * qty();
        }

        public double price() {
            return unitPrice * qty();
        }
    }

    /** Užsakymo kainodaros rezultatas (eurais). */
    public record Result(List<PositionPrice> positions, double cost, double markup, double goods, double install,
                         double delivery, double subtotal, double discount, double net, double vat, double total,
                         double hours) {
        /** Pelnas: kaina be PVM po nuolaidos minus savikaina (montavimas ir pristatymas – be pelno). */
        public double profit() {
            return net - cost - install - delivery;
        }

        /** Pelno dalis nuo kainos be PVM, %. */
        public double marginPct() {
            return net <= 0 ? 0 : profit() / net * 100;
        }
    }

    private Pricing() {
    }

    public static Result build(Order o) {
        double markupPct = o.price(PriceItem.MARKUP) / 100;
        List<PositionPrice> list = new ArrayList<>();
        double cost = 0, goods = 0, hours = 0;
        for (Position p : o.positions()) {
            PositionPrice pp = position(o, p, markupPct);
            list.add(pp);
            cost += pp.cost();
            goods += pp.price();
            hours += pp.hours() * pp.qty();
        }
        double install = round(o.price(PriceItem.INSTALL) * o.totalQty());
        double delivery = round(o.price(PriceItem.DELIVERY));
        double subtotal = round(goods + install + delivery);
        double discount = round(subtotal * o.price(PriceItem.DISCOUNT) / 100);
        double net = round(subtotal - discount);
        double vat = round(net * o.price(PriceItem.VAT) / 100);
        return new Result(List.copyOf(list), cost, goods - cost, goods, install, delivery, subtotal, discount, net, vat,
                round(net + vat), hours);
    }

    /** Vienų durų sąmata. */
    static PositionPrice position(Order o, Position pos, double markupPct) {
        DoorSpec s = pos.spec();
        DoorGeometry g = DoorGeometry.of(s);
        List<Item> items = CutList.build(s);
        OrderSummary.DoorFigures f = OrderSummary.figures(s);
        boolean pair = s.doubleDoor();
        List<DoorSpec> leaves = s.main().leafSpecs();

        // Medžiagos
        List<Line> mat = new ArrayList<>();
        double wood = 0, panel = 0, glass = 0;
        for (Item it : items) {
            if (!it.hasSize()) continue;
            double vol = it.length() * it.width() * it.thickness() * it.qty() / 1e9;
            double area = it.length() * it.width() * it.qty() / 1e6;
            switch (it.kind()) {
                case FRAME, ARCHITRAVE, DECOR -> wood += vol;
                case LEAF_PART -> {
                    if (!OrderSummary.plate(it)) wood += vol;
                }
                case PANEL -> panel += area;
                case GLASS -> glass += area;
                default -> {
                }
            }
        }
        double yield = o.rate(Rate.WOOD_YIELD);
        add(mat, "Mediena su išeiga ×" + Fmt.num(yield), wood * yield, "m³", o.price(PriceItem.WOOD));
        double plate = 0;
        for (DoorSpec ls : leaves) if (!ls.framedLeaf()) plate += DoorGeometry.of(ls).leafOutline().area() / 1e6;
        add(mat, "Varčios plokštė " + Fmt.mm(g.leafT()) + " mm", plate, "m²", o.price(PriceItem.PLATE));
        add(mat, "Filingai", panel, "m²", o.price(PriceItem.PANEL));
        add(mat, "Stiklas", glass, "m²", o.price(PriceItem.GLASS));
        double painted = f.paintedM2();
        add(mat, "Dažai / alyva (" + Fmt.num(painted) + " m²)", painted * o.rate(Rate.PAINT), "l", o.price(PriceItem.PAINT));
        add(mat, "Impregnatorius", painted * o.rate(Rate.IMPREGNANT), "l", o.price(PriceItem.IMPREGNANT));
        add(mat, "Gruntas", painted * o.rate(Rate.PRIMER), "l", o.price(PriceItem.PRIMER));
        add(mat, "Tarpinė", f.sealM() * (1 + o.rate(Rate.SEAL_RESERVE) / 100), "m", o.price(PriceItem.SEAL));

        // Furnitūra
        List<Line> hw = new ArrayList<>();
        boolean hidden = s.hingeType() == HingeType.PASLEPTI;
        add(hw, hidden ? "Vyriai paslėpti" : "Vyriai", s.hingeCount() * leaves.size(), "vnt.",
                o.price(hidden ? PriceItem.HINGE_HIDDEN : PriceItem.HINGE));
        add(hw, "Rankenų komplektas", 1, "kompl.", o.price(PriceItem.HANDLE));
        add(hw, "Spyna", 1, "vnt.", o.price(PriceItem.LOCK));
        if (s.lockType().hasCylinder()) add(hw, "Cilindras", 1, "vnt.", o.price(PriceItem.CYLINDER));
        if (s.threshold() == Threshold.DROP) {
            add(hw, "Nuleidžiamas slenkstis", leaves.size(), "vnt.", o.price(PriceItem.DROP_SEAL));
        }
        if (pair) {
            add(hw, "Špingaletai įleidžiami", 2, "vnt.", o.price(PriceItem.FLUSH_BOLT));
            if (s.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY) {
                add(hw, "Netikra rankena", 1, "vnt.", o.price(PriceItem.DUMMY_HANDLE));
            }
        }

        // Apdirbimas (CNC)
        List<Line> mach = new ArrayList<>();
        double grooves = 0, pockets = 0;
        int cutouts = 0, handles = 0;
        for (DoorSpec ls : leaves) {
            if (!ls.freeDesign()) continue;
            for (DesignElement e : ls.design()) {
                switch (e.kind()) {
                    case GROOVE -> grooves += e.pathLength() / 1000;
                    case INSERT -> pockets += e.pathLength() / 1000;
                    case HANDLE -> handles++;
                    default -> {
                        if (e.kind().cutout()) cutouts++;
                    }
                }
            }
        }
        add(mach, "CNC grioveliai", grooves, "m", o.price(PriceItem.CNC));
        add(mach, "CNC kišenės įdėklams", pockets, "m", o.price(PriceItem.CNC));
        add(hw, "Papildomos rankenos", handles, "kompl.", o.price(PriceItem.HANDLE));
        if (g.shaped()) {
            double per = 0;
            for (DoorSpec ls : leaves) per += DoorGeometry.of(ls).leafOutline().perimeter();
            add(mach, pair ? "CNC varčių kontūrai" : "CNC varčios kontūras", per / 1000, "m", o.price(PriceItem.CNC));
        }
        add(mach, "Išpjovos stiklui ir filingams", cutouts, "vnt.", o.price(PriceItem.CUTOUT));

        // Darbas
        List<Line> work = new ArrayList<>();
        double rate = o.price(PriceItem.LABOR);

        int archSides = s.architraves() == Architraves.BOTH ? 2 : s.architraves() == Architraves.ONE ? 1 : 0;
        double hFrame = o.price(PriceItem.H_FRAME);
        double hLeaf = 0;
        List<Line> leafLines = new ArrayList<>();
        for (DoorSpec ls : leaves) {
            PriceItem leafHours = switch (ls.construction()) {
                case AKLINA -> PriceItem.H_LEAF_SOLID;
                case DIZAINAS -> PriceItem.H_LEAF_DESIGN;
                default -> PriceItem.H_LEAF_FRAMED;
            };
            String who = !pair ? "Varčios" : ls.passiveRole() ? "Pasyviosios varčios" : "Aktyviosios varčios";
            add(leafLines, who + " gamyba: " + Fmt.lowerFirst(ls.construction().label), o.price(leafHours), "h", rate);
            hLeaf += o.price(leafHours);
        }
        // Apvadai: durims ir kiekvienam langui
        double hArch = archSides * o.price(PriceItem.H_ARCHITRAVE) * (1 + s.windows().size());
        double hFinish = painted * o.price(PriceItem.H_FINISH);
        double hHardware = o.price(PriceItem.H_HARDWARE) + (pair ? o.price(PriceItem.H_PASSIVE) : 0);
        add(work, "Staktos gamyba", hFrame, "h", rate);
        work.addAll(leafLines);
        add(work, "Apvadai", hArch, "h", rate);
        add(work, "Apdaila", hFinish, "h", rate);
        add(work, pair ? "Furnitūros įleidimas (su špingaletais)" : "Furnitūros įleidimas", hHardware, "h", rate);
        double baseHours = hFrame + hLeaf + hArch + hFinish + hHardware;
        double extraPct = g.custom() ? o.price(PriceItem.CUSTOM) : g.arched() ? o.price(PriceItem.SHAPED) : 0;
        double extraHours = baseHours * extraPct / 100;
        add(work, (g.custom() ? "Priemoka: laisvas kontūras " : "Priemoka: arka ") + Fmt.num(extraPct) + " %", extraHours, "h", rate);
        // Langai: valandos už langą, arkiniams – arkos priemoka
        double hWin = 0;
        for (lt.duru.braizytojas.model.WindowUnit u : s.windows()) {
            hWin += o.price(PriceItem.H_WINDOW) * (u.shaped() ? 1 + o.price(PriceItem.SHAPED) / 100 : 1);
        }
        add(work, "Langų gamyba (" + s.windows().size() + " vnt.)", hWin, "h", rate);

        List<Group> groups = new ArrayList<>();
        for (Object[] gr : new Object[][] {{"Medžiagos", mat}, {"Furnitūra", hw}, {"Apdirbimas (CNC)", mach}, {"Darbas", work}}) {
            @SuppressWarnings("unchecked")
            List<Line> l = (List<Line>) gr[1];
            if (!l.isEmpty()) groups.add(new Group((String) gr[0], List.copyOf(l)));
        }
        double unitCost = groups.stream().mapToDouble(Group::sum).sum();
        return new PositionPrice(pos, List.copyOf(groups), baseHours + extraHours + hWin, unitCost, round(unitCost * (1 + markupPct)));
    }

    /** Prideda eilutę, jei kiekis ir kaina teigiami. */
    private static void add(List<Line> l, String name, double qty, String unit, double price) {
        if (qty > 1e-9 && price > 0) l.add(new Line(name, qty, unit, price));
    }

    static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }

    /** Pozicijos aprašymas klientui (pasiūlymui). */
    public static String describe(Position p) {
        DoorSpec s = p.spec();
        DoorGeometry g = DoorGeometry.of(s);
        String shape = g.custom() ? ", nestandartinės formos" : g.arched() ? ", arkinės" : "";
        String type = s.info(lt.duru.braizytojas.model.Info.DOOR_TYPE);
        return (type.isBlank() ? "Durys" : type) + shape + "; anga " + Fmt.mm(g.openingW()) + " × " + Fmt.mm(g.openingH())
                + " mm; " + Fmt.lowerFirst(s.construction().label) + "; "
                + s.info(lt.duru.braizytojas.model.Info.SPECIES) + ", " + Fmt.lowerFirst(s.info(lt.duru.braizytojas.model.Info.FINISH))
                + (s.doubleDoor() ? "" : "; " + Fmt.lowerFirst(s.hingeSide().label) + " vyriai")
                + (s.doubleDoor() ? "" : ", " + Fmt.lowerFirst(s.lockType().label) + " spyna")
                + doubleText(s)
                + windowsText(s);
    }

    /**
     * Dvivėrių durų aprašymas pasiūlymui: „; dvivėrės: aktyvioji varčia 800 mm (kairėje), pasyvioji 547 mm (įstiklinta),
     * cilindrinė spyna, pasyviojoje – du įleidžiami špingaletai“.
     */
    static String doubleText(DoorSpec s) {
        if (!s.doubleDoor()) return "";
        DoorSpec m = s.main();
        DoorGeometry a = DoorGeometry.of(m), p = DoorGeometry.of(m.otherLeaf());
        Construction pc = m.passiveDesign().construction();
        return "; dvivėrės: aktyvioji varčia " + Fmt.mm(a.leafW()) + " mm (" + (a.hingeLeft() ? "kairėje" : "dešinėje")
                + "), pasyvioji " + Fmt.mm(p.leafW()) + " mm"
                + (pc != m.construction() ? " (" + Fmt.lowerFirst(pc.label) + ")" : "")
                + ", " + Fmt.lowerFirst(m.lockType().label) + " spyna, pasyviojoje – du įleidžiami špingaletai"
                + (m.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY ? " ir netikra rankena" : "");
    }

    /** Langų aprašymas pasiūlymui: „; su langais: L1 900 × 400 mm (arkinis), …“. */
    static String windowsText(DoorSpec s) {
        if (s.windows().isEmpty()) return "";
        StringBuilder b = new StringBuilder(s.windows().size() == 1 ? "; su langu: " : "; su langais: ");
        for (int i = 0; i < s.windows().size(); i++) {
            lt.duru.braizytojas.model.WindowUnit u = s.windows().get(i);
            if (i > 0) b.append(", ");
            b.append("L").append(i + 1).append(' ').append(Fmt.mm(u.w())).append(" × ").append(Fmt.mm(u.h())).append(" mm")
                    .append(u.free() ? " (laisvo kontūro)" : u.rise() > 0.5 ? " (arkinis)" : "");
        }
        return b.append(", stiklas grūdintas").toString();
    }
}
