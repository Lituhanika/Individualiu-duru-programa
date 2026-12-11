package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.model.WindowUnit;
import lt.duru.braizytojas.price.Pricing;

/** Langų detalės, kaina ir patikra. */
class WindowPartsTest {
    private static Item find(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("Nėra pozicijos: " + name));
    }

    @Test
    void staciakampioLangoDetales() {
        DoorSpec s = new DoorSpec();
        s.setWindows(List.of(new WindowUnit(900, 0, 500, 2000, 0, 50)));
        List<Item> items = CutList.build(s);
        double d = DoorGeometry.of(s).depth(), joint = s.get(Param.FRAME_JOINT), reb = s.get(Param.GLASS_REBATE);
        Item side = find(items, "Langas L1: staktos šonas");
        assertEquals(2, side.qty());
        assertEquals(2000, side.length());
        assertEquals(d, side.width());
        assertEquals(50, side.thickness());
        Item rail = find(items, "Langas L1: staktos viršus ir apačia");
        assertEquals(2, rail.qty());
        assertEquals(500 - 100 + 2 * joint, rail.length());
        Item glass = find(items, "Langas L1: stiklas");
        assertEquals(1900 + 2 * reb, glass.length());
        assertEquals(400 + 2 * reb, glass.width());
        assertEquals(CutList.Kind.GLASS, glass.kind());
        assertEquals(2, find(items, "Stiklajuostė (Langas L1) (vertikali)").qty());
        assertEquals(1900, find(items, "Stiklajuostė (Langas L1) (vertikali)").length());
        // Pozicijos numeruojamos iš eilės
        for (int i = 0; i < items.size(); i++) assertEquals(i + 1, items.get(i).pos());
    }

    @Test
    void arkinioLangoViršusLenktas() {
        DoorSpec s = new DoorSpec();
        s.setWindows(List.of(new WindowUnit(0, 2100, 900, 400, 150, 50)));
        List<Item> items = CutList.build(s);
        assertEquals(250, find(items, "Langas L1: staktos šonas").length(), 0.01);
        assertTrue(find(items, "Langas L1: staktos viršus (lenktas)").length() > 900);
        assertEquals(1, find(items, "Langas L1: staktos apačia").qty());
        assertTrue(find(items, "Langas L1: stiklas").note().contains("lenktas"));
        find(items, "Stiklajuostė (Langas L1) (lenkta)");
    }

    @Test
    void langaiKainuoja() {
        DoorSpec s = new DoorSpec();
        Order o = Order.single(s);
        double cost = Pricing.build(o).cost();
        s.setWindows(List.of(new WindowUnit(900, 0, 500, 2000, 0, 50), new WindowUnit(0, 2100, 900, 400, 150, 50)));
        Pricing.Result r = Pricing.build(Order.single(s));
        double h = o.price(PriceItem.H_WINDOW);
        Pricing.Line work = r.positions().get(0).groups().stream().flatMap(g -> g.lines().stream())
                .filter(l -> l.name().startsWith("Langų gamyba")).findFirst().orElseThrow();
        // Arkiniam langui – arkos priemoka
        assertEquals(h + h * (1 + o.price(PriceItem.SHAPED) / 100), work.qty(), 1e-6);
        // Brangsta ir medžiagos (stakta, stiklas), ir dažymas
        assertTrue(r.cost() > cost + work.sum());
    }

    @Test
    void persiauraLangoStaktaKlaida() {
        DoorSpec s = new DoorSpec();
        s.setWindows(List.of(new WindowUnit(900, 0, 500, 2000, 0, 20)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.message().startsWith("Langas L1")));
        s.setWindows(List.of(new WindowUnit(900, 0, 500, 2000, 0, 50)));
        assertTrue(Validator.validate(s).stream().noneMatch(i -> i.message().startsWith("Langas L1")));
    }
}
