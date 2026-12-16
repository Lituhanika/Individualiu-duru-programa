package lt.duru.braizytojas.cutlist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.cutlist.CutList.Kind;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Order.Rate;

/**
 * Užsakymo medžiagų suvestinė: durų plotas, dažomas plotas, medienos tūris, tarpinių ilgis ir
 * dažų, impregnatoriaus bei grunto kiekiai pagal sąnaudų normas.
 */
public final class OrderSummary {

    /** Vienos pozicijos (vienų durų) rodikliai. */
    public record DoorFigures(double areaM2, double paintedM2, double woodM3, double sealM) {
    }

    /** Medžiagos eilutė suvestinėje. */
    public record Material(String name, double amount, String unit) {
    }

    /** Suvestinės rezultatas (visam užsakymui, su kiekiais). */
    public record Result(double areaM2, double paintedM2, Map<String, Double> woodM3BySpecies, List<Material> materials) {
    }

    private OrderSummary() {
    }

    /** Vienų durų rodikliai (be kiekio). */
    public static DoorFigures figures(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Item> items = CutList.build(s);
        double area = g.frameW() * g.frameH() / 1e6;

        // Dažomas plotas: varčios abi pusės ir kraštai, staktos matomi paviršiai (plotis + 2 storiai),
        // apvadai – iš visų pusių.
        double painted = 0;
        for (DoorSpec ls : s.leafSpecs()) {
            DoorGeometry lg = DoorGeometry.of(ls);
            painted += (2 * lg.leafW() * lg.leafH() + 2 * (lg.leafW() + lg.leafH()) * lg.leafT()) / 1e6;
        }
        double wood = 0;
        boolean framed = s.construction() != Construction.AKLINA;
        for (Item it : items) {
            if (!it.hasSize()) continue;
            double vol = it.length() * it.width() * it.thickness() * it.qty() / 1e9;
            switch (it.kind()) {
                case FRAME -> {
                    painted += (it.width() + 2 * it.thickness()) * it.length() * it.qty() / 1e6;
                    wood += vol;
                }
                case DECOR -> {
                    painted += (it.width() + 2 * it.thickness()) * it.length() * it.qty() / 1e6;
                    wood += vol;
                }
                case ARCHITRAVE -> {
                    painted += 2 * (it.width() + it.thickness()) * it.length() * it.qty() / 1e6;
                    wood += vol;
                }
                case LEAF_PART -> {
                    // Akla varčia – plokštė (ne mediena); dvivėrėse varčių konstrukcijos gali skirtis
                    if (s.doubleDoor() ? !plate(it) : framed) wood += vol;
                }
                case PANEL -> {
                    if (it.material().toLowerCase(Locale.ROOT).contains("medin")) wood += vol;
                }
                default -> {
                }
            }
        }
        // Tarpinė klijuojama staktos užlaidoje (išlaidoje): du šonai ir viršus.
        double seal = (2 * (g.frameH() - g.profile()) + (g.frameW() - 2 * g.profile())) / 1000;
        // Dvivėrėse – ir varčių susitikimo falce
        if (s.doubleDoor()) seal += g.leafH() / 1000;
        return new DoorFigures(area, painted, wood, seal);
    }

    /** Ar detalė – aklinos varčios plokštė (eilutė „Varčia…“, ne rėmo ruošinys „Varčios…“). */
    public static boolean plate(Item it) {
        return it.kind() == Kind.LEAF_PART && it.name().startsWith("Varčia");
    }

    public static Result build(Order o) {
        double area = 0, painted = 0;
        Map<String, Double> wood = new LinkedHashMap<>();
        Map<String, Double> paintByFinish = new LinkedHashMap<>();
        Map<String, Double> sealByType = new LinkedHashMap<>();
        Map<String, Double> beads = new java.util.TreeMap<>();
        Map<String, Double> decor = new java.util.TreeMap<>();
        Map<String, Double> sheets = new LinkedHashMap<>();
        for (Position p : o.positions()) {
            List<Item> items = CutList.build(p.spec());
            beadsByProfile(items, p.qty()).forEach((k, v) -> beads.merge(k, v, Double::sum));
            decorBeadsByProfile(items, p.qty()).forEach((k, v) -> decor.merge(k, v, Double::sum));
            sheetsByMaterial(items, p.qty()).forEach((k, v) -> sheets.merge(k, v, Double::sum));
            DoorFigures f = figures(p.spec());
            int q = p.qty();
            area += f.areaM2() * q;
            painted += f.paintedM2() * q;
            wood.merge(nonBlank(p.spec().info(Info.SPECIES), "Mediena"), f.woodM3() * q * o.rate(Rate.WOOD_YIELD), Double::sum);
            paintByFinish.merge(nonBlank(p.spec().info(Info.FINISH), "Dažai"), f.paintedM2() * q, Double::sum);
            sealByType.merge(nonBlank(p.spec().info(Info.SEALS), "Tarpinė"), f.sealM() * q, Double::sum);
        }
        List<Material> materials = new ArrayList<>();
        paintByFinish.forEach((name, m2) -> materials.add(new Material(name, m2 * o.rate(Rate.PAINT), "l")));
        materials.add(new Material(nonBlank(o.impregnantName(), "Impregnatorius"), painted * o.rate(Rate.IMPREGNANT), "l"));
        materials.add(new Material(nonBlank(o.primerName(), "Gruntas"), painted * o.rate(Rate.PRIMER), "l"));
        double reserve = 1 + o.rate(Rate.SEAL_RESERVE) / 100;
        sealByType.forEach((name, m) -> materials.add(new Material(name, m * reserve, "m")));
        sheets.forEach((name, m2) -> materials.add(new Material(name, m2, "m²")));
        beads.forEach((profile, m) -> materials.add(new Material("Stiklajuostė " + profile + " mm", m, "m")));
        decor.forEach((profile, m) -> materials.add(new Material(CutList.DECOR_BEAD + " " + profile + " mm", m, "m")));
        return new Result(area, painted, wood, materials);
    }

    /**
     * Filingų ir stiklų plotas m² pagal medžiagą ir storį (su įleidimu į griovelį ar falcą), {@code doorQty} durims:
     * pvz. „Filingai – MDF 12 mm“, „Stiklas – Grūdintas stiklas 4 mm“.
     */
    public static Map<String, Double> sheetsByMaterial(List<Item> items, int doorQty) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (Item it : items) {
            if (it.kind() != CutList.Kind.PANEL && it.kind() != CutList.Kind.GLASS) continue;
            String th = lt.duru.braizytojas.util.Fmt.mm(it.thickness()) + " mm";
            // Storis prirašomas tik tada, kai jo nėra medžiagos pavadinime
            String name = (it.kind() == CutList.Kind.PANEL ? "Filingai – " : "Stiklas – ") + it.material()
                    + (it.material().contains(th) ? "" : " " + th);
            out.merge(name, it.length() * it.width() * it.qty() * doorQty / 1e6, Double::sum);
        }
        return out;
    }

    /** Ar detalė – stiklajuostė. */
    public static boolean isBead(Item it) {
        return it.name().startsWith("Stiklajuostė");
    }

    /** Ar detalė – dekoratyvinė stiklajuostė (klijuojama ant stiklo). */
    public static boolean isDecorBead(Item it) {
        return it.name().startsWith(CutList.DECOR_BEAD);
    }

    /** Stiklajuosčių ilgis metrais pagal profilį (plotis×aukštis), {@code doorQty} durims. */
    public static Map<String, Double> beadsByProfile(List<Item> items, int doorQty) {
        return metres(items, doorQty, OrderSummary::isBead);
    }

    /** Dekoratyvinių stiklajuosčių ilgis metrais pagal profilį (plotis×storis), {@code doorQty} durims. */
    public static Map<String, Double> decorBeadsByProfile(List<Item> items, int doorQty) {
        return metres(items, doorQty, OrderSummary::isDecorBead);
    }

    private static Map<String, Double> metres(List<Item> items, int doorQty, java.util.function.Predicate<Item> which) {
        Map<String, Double> out = new java.util.TreeMap<>();
        for (Item it : items) {
            if (which.test(it)) out.merge(it.profile(), it.length() * it.qty() * doorQty / 1000, Double::sum);
        }
        return out;
    }

    private static String nonBlank(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }

    /** Pozicijos ruošinių kiekiai pagal pavadinimo pradžią (visų tokių eilučių suma, su durų kiekiu). */
    public static int qtyOf(List<Item> items, String prefix, int doorQty) {
        return items.stream().filter(i -> i.name().startsWith(prefix)).mapToInt(Item::qty).sum() * doorQty;
    }

    /** Pirmos eilutės, kurios pavadinimas prasideda {@code prefix}, ilgis (0 – nėra). */
    public static double lengthOf(List<Item> items, String prefix) {
        return items.stream().filter(i -> i.name().startsWith(prefix) && i.kind() != Kind.HARDWARE)
                .mapToDouble(Item::length).findFirst().orElse(0);
    }
}
