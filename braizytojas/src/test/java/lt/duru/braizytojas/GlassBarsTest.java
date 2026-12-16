package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.cutlist.OrderSummary;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.GlassBars;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.WindowUnit;

/** Dekoratyvinės stiklajuostės: langeliai ant vientiso stiklo, detalės, įrašas faile ir patikra. */
class GlassBarsTest {
    private static final GlassBars B23 = new GlassBars(2, 3, 20, 8, true);

    private static Item find(List<Item> items, String start) {
        return items.stream().filter(i -> i.name().startsWith(start)).findFirst().orElse(null);
    }

    private static DoorSpec door(DesignElement... e) {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(e));
        return s;
    }

    @Test
    void langeliaiVienodiStiklasNesikeicia() {
        DesignElement plain = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 500, 700);
        DesignElement e = plain.withAttrs(Attrs.DEFAULT.withBars(B23));
        List<Item> items = CutList.build(door(e));
        // Langelis: (500 − 20) / 2 = 240 ir (700 − 2·20) / 3 = 220
        assertEquals(240, B23.cell(500, 700)[0], 1e-9);
        assertEquals(220, B23.cell(500, 700)[1], 1e-9);
        Item v = find(items, "Dekoratyvinė stiklajuostė stiklui 1 (vertikali)");
        Item h = find(items, "Dekoratyvinė stiklajuostė stiklui 1 (horizontali)");
        assertEquals(700, v.length(), 1e-6);
        assertEquals(2, v.qty()); // viena juostelė × 2 pusės
        assertEquals(240, h.length(), 1e-6);
        assertEquals(8, h.qty()); // 2 eilės × 2 dalys × 2 pusės
        assertEquals(20, h.width(), 1e-9);
        assertEquals(8, h.thickness(), 1e-9);
        // Stiklas lieka vienas, to paties dydžio
        Item g0 = find(CutList.build(door(plain)), "Stiklas 1"), g1 = find(items, "Stiklas 1");
        assertEquals(g0.length(), g1.length(), 1e-9);
        assertEquals(g0.width(), g1.width(), 1e-9);
        assertNull(find(items, "Stiklas 2"));
        // Laikančių stiklajuosčių kiekis neįtraukia dekoratyvinių
        assertTrue(OrderSummary.beadsByProfile(items, 1).isEmpty());
        assertEquals(2 * 0.7 + 8 * 0.24, OrderSummary.decorBeadsByProfile(items, 1).get("20×8"), 1e-6);
    }

    @Test
    void suLaikanciomisStiklajuostemisIrVienojePuseje() {
        DesignElement e = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 500, 700)
                .withAttrs(Attrs.DEFAULT.withBeads(15, 12).withBars(new GlassBars(2, 1, 20, 8, false)));
        Item v = find(CutList.build(door(e)), "Dekoratyvinė stiklajuostė stiklui 1 (vertikali)");
        assertEquals(670, v.length(), 1e-6); // tarp laikančių stiklajuosčių
        assertEquals(1, v.qty());
    }

    @Test
    void arkaIrApskritimasApkerpami() {
        DesignElement arch = new DesignElement(Kind.GLASS, Shape.ARCH, 100, 900, 600, 900, 0, 200, 8, 4)
                .withAttrs(Attrs.DEFAULT.withBars(new GlassBars(2, 2, 20, 8, true)));
        GlassBars.Piece mid = arch.barPieces().stream().filter(GlassBars.Piece::vertical).findFirst().orElseThrow();
        assertEquals(900, mid.length(), 0.2);
        assertTrue(mid.shaped());
        DesignElement c = DesignElement.of(Kind.GLASS, Shape.CIRCLE, 200, 1200, 400, 400)
                .withAttrs(Attrs.DEFAULT.withBars(new GlassBars(2, 2, 20, 8, true)));
        assertEquals(3, c.barPieces().size()); // viena vertikali ir dvi horizontalios dalys
        for (GlassBars.Piece p : c.barPieces()) assertTrue(p.length() <= 400);
    }

    @Test
    void irasasFaile() {
        DesignElement e = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 500, 700)
                .withAttrs(Attrs.DEFAULT.withBars(new GlassBars(3, 4, 22.5, 6, false)));
        assertEquals(e, DesignElement.decode(e.encode()));
        DesignElement poly = DesignElement.polygon(Kind.GLASS, List.of(new double[] {0, 0}, new double[] {300, 0},
                new double[] {300, 500}, new double[] {0, 400}), Attrs.DEFAULT.withBeads(15, 12).withBars(B23));
        assertEquals(B23, DesignElement.decode(poly.encode()).attrs().bars());
        WindowUnit w = new WindowUnit(900, 0, 400, 2100, 0, 45).withBars(B23);
        assertEquals(w, WindowUnit.decode(w.encode()));
        assertEquals(B23, WindowUnit.decode(w.toFree().encode()).bars());
        // Perkeltas, ištemptas ir kitos formos langas juosteles išlaiko
        assertEquals(B23, w.moved(1000, 0).sized(1000, 0, 500, 2000).withRise(100).withProfile(50).toFree().bars());
        // Senas įrašas – be juostelių
        assertFalse(WindowUnit.decode("900;0;400;2100;0;45").bars().active());
    }

    @Test
    void langoDetalesIrLapai() {
        DoorSpec s = door(DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 500, 700).withAttrs(Attrs.DEFAULT.withBars(B23)));
        double fw = lt.duru.braizytojas.model.DoorGeometry.of(s).frameW();
        s.setWindows(List.of(new WindowUnit(fw, 0, 400, 2000, 0, 45).withBars(new GlassBars(1, 4, 20, 8, true))));
        Item h = find(CutList.build(s), "Dekoratyvinė stiklajuostė (Langas L1) (horizontali)");
        assertEquals(310, h.length(), 1e-6);
        assertEquals(6, h.qty());
        lt.duru.braizytojas.model.Order o = lt.duru.braizytojas.model.Order.single(s);
        o.position(0).setQty(2);
        assertTrue(OrderSummary.build(o).materials().stream().anyMatch(m -> m.name().equals("Dekoratyvinė stiklajuostė 20×8 mm")));
        assertFalse(lt.duru.braizytojas.views.OrderSheets.build(o).isEmpty());
    }

    @Test
    void laisvasIsdestymas() {
        // Stiklas 500×700: vertikali 100 mm nuo kairės, horizontalios lieka vienodos
        GlassBars b = B23.moved(true, 0, 100, 500);
        assertTrue(b.custom());
        assertEquals(100, b.starts(true, 500)[0], 0.01);
        assertEquals(220, b.starts(false, 700)[0], 1e-9);
        // Kaimyno ir krašto neperžengia
        assertEquals(500 - 20 - GlassBars.MIN_GAP, B23.moved(true, 0, 9999, 500).starts(true, 500)[0], 0.01);
        assertEquals(460 - 20 - GlassBars.MIN_GAP, B23.moved(false, 0, 9999, 700).starts(false, 700)[0], 0.01);
        // Pridedama ir pašalinama po vieną, kitos nejuda
        GlassBars c = b.added(true, 300, 500);
        assertEquals(3, c.cols());
        assertEquals(100, c.starts(true, 500)[0], 0.01);
        assertEquals(300, c.starts(true, 500)[1], 0.01);
        assertNull(c.added(true, 310, 500));
        assertEquals(300, c.removed(true, 0, 500).starts(true, 500)[0], 0.01);
        assertFalse(new GlassBars(2, 1, 20, 8, true).removed(true, 0, 500).active());
        assertEquals(2, GlassBars.NONE.added(false, 200, 700).rows());
        // Detalės: horizontalių atkarpos 100 ir 380 mm, vietos pastaboje
        DesignElement e = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 500, 700).withAttrs(Attrs.DEFAULT.withBars(b));
        List<Item> hz = CutList.build(door(e)).stream().filter(i -> i.name().contains("juostė stiklui 1 (horizontali)")).toList();
        assertEquals(List.of(100.0, 380.0), hz.stream().map(Item::length).sorted().toList());
        Item v = find(CutList.build(door(e)), "Dekoratyvinė stiklajuostė stiklui 1 (vertikali)");
        assertTrue(v.note().contains("nuo stiklo kairės: 100 mm"), v.note());
        // Failas, veidrodis, vienodi langeliai, kitas skaičius
        assertEquals(e, DesignElement.decode(e.encode()));
        WindowUnit w = new WindowUnit(900, 0, 400, 2100, 0, 45).withBars(c);
        assertEquals(w, WindowUnit.decode(w.encode()));
        assertEquals(380, e.mirrored(800).attrs().bars().starts(true, 500)[0], 0.01);
        assertEquals(B23, b.equalized());
        assertEquals(b.xs(), b.withGrid(2, 5).xs());
        assertTrue(b.withGrid(4, 3).xs().isEmpty());
    }

    @Test
    void patikra() {
        DesignElement g = DesignElement.of(Kind.GLASS, Shape.RECT, 150, 1000, 200, 700);
        assertTrue(Validator.validate(door(g.withAttrs(Attrs.DEFAULT.withBars(new GlassBars(12, 1, 20, 8, true)))))
                .stream().anyMatch(i -> i.message().contains("netelpa ant stiklo")));
        assertTrue(Validator.validate(door(g.withAttrs(Attrs.DEFAULT.withBars(new GlassBars(2, 2, 20, 40, true)))))
                .stream().anyMatch(i -> i.message().contains("išsikiša iš varčios")));
        assertTrue(Validator.validate(door(g.withAttrs(Attrs.DEFAULT.withBars(B23))))
                .stream().noneMatch(i -> i.message().contains("ekoratyvin")));
    }
}
