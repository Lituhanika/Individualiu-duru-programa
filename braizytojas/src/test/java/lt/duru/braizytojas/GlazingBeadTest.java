package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Param;

/** Stiklajuostės: kiekvienam stiklui savo dydis, stiklas į falcą, stiklajuostės detalių sąraše. */
class GlazingBeadTest {
    private static Item find(List<Item> items, String start) {
        return items.stream().filter(i -> i.name().startsWith(start)).findFirst().orElse(null);
    }

    @Test
    void stiklasSuStiklajuostemis() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.set(Param.GLASS_REBATE, 10);
        DesignElement glass = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1100, 500, 700)
                .withAttrs(Attrs.DEFAULT.withBeads(15, 12));
        DesignElement plain = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 300, 500, 600);
        s.setDesign(List.of(glass, plain));
        List<Item> items = CutList.build(s);
        // Stiklas su stiklajuostėmis – į falcą po 10 mm, be jų – griovelyje po 8 mm
        Item g1 = find(items, "Stiklas 1");
        assertEquals(700 + 20, g1.length(), 1e-9);
        assertEquals(500 + 20, g1.width(), 1e-9);
        Item g2 = find(items, "Stiklas 2");
        assertEquals(600 + 2 * s.get(Param.PANEL_GROOVE), g2.length(), 1e-9);
        Item hz = find(items, "Stiklajuostė stiklui 1 (horizontali)");
        Item vt = find(items, "Stiklajuostė stiklui 1 (vertikali)");
        assertEquals(2, hz.qty());
        assertEquals(500, hz.length(), 1e-9);
        assertEquals(15, hz.width(), 1e-9);
        assertEquals(12, hz.thickness(), 1e-9);
        assertEquals(700, vt.length(), 1e-9);
        assertNull(find(items, "Stiklajuostė stiklui 2"));
        // Įrašas faile
        DesignElement back = DesignElement.decode(glass.encode());
        assertEquals(glass, back);
        assertEquals(plain, DesignElement.decode(plain.encode()));
    }

    @Test
    void stiklajuosciuIlgisUzsakymeIrSuvestineje() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1100, 500, 700).withAttrs(Attrs.DEFAULT.withBeads(15, 12)),
                DesignElement.of(Kind.GLASS, Shape.RECT, 150, 300, 400, 400).withAttrs(Attrs.DEFAULT.withBeads(20, 15))));
        lt.duru.braizytojas.model.Order o = lt.duru.braizytojas.model.Order.single(s);
        o.position(0).setQty(3);
        // 15×12: 2·500 + 2·700 = 2,4 m vienoms durims; 20×15: 4·400 = 1,6 m
        java.util.Map<String, Double> one = lt.duru.braizytojas.cutlist.OrderSummary.beadsByProfile(CutList.build(s), 1);
        assertEquals(2.4, one.get("15×12"), 1e-9);
        assertEquals(1.6, one.get("20×15"), 1e-9);
        var mats = lt.duru.braizytojas.cutlist.OrderSummary.build(o).materials();
        assertEquals(7.2, mats.stream().filter(m -> m.name().equals("Stiklajuostė 15×12 mm")).findFirst().orElseThrow().amount(), 1e-9);
        assertEquals(4.8, mats.stream().filter(m -> m.name().equals("Stiklajuostė 20×15 mm")).findFirst().orElseThrow().amount(), 1e-9);
        // Užsakymo lape – ilgiai ir suma
        String text = lt.duru.braizytojas.views.OrderSheets.build(o).stream().flatMap(sh -> sh.prims().stream())
                .filter(p -> p instanceof lt.duru.braizytojas.drawing.Prim.Text).map(p -> ((lt.duru.braizytojas.drawing.Prim.Text) p).text())
                .reduce("", (x, y) -> x + "\n" + y);
        assertTrue(text.contains("Stiklajuosčių 15×12 iš viso: 7,20 m"), text);
        assertTrue(text.contains("500 mm × 6 vnt."), text);
    }

    @Test
    void arkinisStiklasIrIstiklintaVarcia() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(new DesignElement(Kind.GLASS, Shape.ARCH, 150, 1100, 500, 700, 0, 200, 8, 4)
                .withAttrs(Attrs.DEFAULT.withBeads(20, 15))));
        List<Item> items = CutList.build(s);
        assertEquals(500, find(items, "Stiklajuostė stiklui 1 (apačia)").length(), 1e-9);
        assertEquals(2, find(items, "Stiklajuostė stiklui 1 (šonas)").qty());
        assertEquals(500, find(items, "Stiklajuostė stiklui 1 (šonas)").length(), 1e-9);
        assertTrue(find(items, "Stiklajuostė stiklui 1 (lenkta)").length() > 500);
        // Įstiklinta varčia: stiklajuostės pagal varčios parametrus
        DoorSpec t = new DoorSpec();
        t.setConstruction(Construction.ISTIKLINTA);
        assertNull(find(CutList.build(t), "Stiklajuostė"));
        t.set(Param.BEAD_W, 15);
        assertNotNull(find(CutList.build(t), "Stiklajuostė stiklui"));
    }
}
