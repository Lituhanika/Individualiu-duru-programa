package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.cutlist.OrderSummary;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.Order;

/**
 * Tikrinama pagal tikrą įmonės užsakymo lapą Nr. 3536 (6 vidaus durys): programos detalių matmenys
 * turi sutapti su užsakymo lape nurodytais.
 */
class SampleOrderTest {
    static Order order;

    @BeforeAll
    static void load() throws Exception {
        ProjectFile.LoadedOrder l = ProjectFile.loadOrder(Path.of("pavyzdziai", "uzsakymas-3536.durys"));
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        order = l.order();
    }

    private static double len(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("Nėra: " + name)).length();
    }

    @Test
    void uzsakymoDuomenys() {
        assertEquals("3536", order.number());
        assertEquals(6, order.size());
        assertEquals(6, order.totalQty());
        assertEquals("VD6", order.position(5).mark());
        assertEquals("Impregnatorius AA1955", order.impregnantName());
    }

    /** Užsakymo lapo reikšmės: staktos plotis ir aukštis, staktos šonas, varčia, varčios šonas ir skersinis, filingas, apvadai. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "VD1, 860, 2160, 2112, 2111, 782, 2116, 707, 1906, 577, 2217, 834, 2203, 806",
        "VD2, 770, 2160, 2112, 2111, 692, 2116, 617, 1906, 487, 2217, 744, 2203, 716",
        "VD3, 840, 2080, 2032, 2031, 762, 2036, 687, 1826, 557, 2137, 814, 2123, 786",
        "VD4, 840, 2080, 2032, 2031, 762, 2036, 687, 1826, 557, 2137, 814, 2123, 786",
        "VD5, 760, 2080, 2032, 2031, 682, 2036, 607, 1826, 477, 2137, 734, 2123, 706",
        "VD6, 840, 2080, 2032, 2031, 762, 2036, 687, 1826, 557, 2137, 814, 2123, 786",
    })
    void matmenysSutampaSuUzsakymoLapu(String mark, double w, double h, double side, double leafH, double leafW,
                                        double stile, double rail, double panelH, double panelW,
                                        double archV1, double archH1, double archV2, double archH2) {
        Order.Position p = order.positions().stream().filter(x -> x.mark().equals(mark)).findFirst().orElseThrow();
        DoorGeometry g = DoorGeometry.of(p.spec());
        List<Item> items = CutList.build(p.spec());
        assertEquals(w, g.frameW());
        assertEquals(h, g.frameH());
        assertEquals(side, len(items, "Staktos šonas (vyrių pusė)"));
        assertEquals(w, len(items, "Staktos viršus"));
        assertEquals(leafH, g.leafH());
        assertEquals(leafW, g.leafW());
        assertEquals(stile, len(items, "Varčios šonas"));
        assertEquals(rail, len(items, "Varčios viršus"));
        assertEquals(rail, len(items, "Varčios apačia"));
        Item panel = items.stream().filter(i -> i.name().equals("Filingas")).findFirst().orElseThrow();
        assertEquals(panelH, panel.length());
        assertEquals(panelW, panel.width());
        assertEquals(archV1, len(items, "Apvadas vertikalus (varčios pusė)"));
        assertEquals(archH1, len(items, "Apvadas horizontalus (varčios pusė)"));
        assertEquals(archV2, len(items, "Apvadas vertikalus (kita pusė)"));
        assertEquals(archH2, len(items, "Apvadas horizontalus (kita pusė)"));
        assertFalse(Validator.hasErrors(Validator.validate(p.spec())), mark);
    }

    @Test
    void medziaguSuvestineArtimaUzsakymoLapui() {
        OrderSummary.Result r = OrderSummary.build(order);
        // Užsakymo lape: „VISO 10.35 kv.m. durų“, „39.68 kv.m. daž. plotas“, tarpinė 33.70 m, dažai 15.87 l,
        // impregnatorius 3.37 l, gruntas 17.46 l, uosis 1.850 m³.
        assertEquals(10.35, r.areaM2(), 0.02);
        assertEquals(39.68, r.paintedM2(), 0.5);
        assertEquals(1.850, r.woodM3BySpecies().get("Uosis"), 0.05);
        double seal = r.materials().stream().filter(m -> m.unit().equals("m")).mapToDouble(OrderSummary.Material::amount).sum();
        assertEquals(33.70, seal, 0.3);
        double paint = r.materials().get(0).amount();
        assertEquals(15.87, paint, 0.3);
    }
}
