package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.price.Pricing;

/** Slenkstis: be slenksčio, medinis (varčia virš jo), nuleidžiamas (varčios apačioje). */
class ThresholdTest {
    @TempDir
    Path dir;

    private static Item find(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst().orElse(null);
    }

    @Test
    void mediniSlenkstisPakeliaVarcia() throws Exception {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 860);
        s.set(Param.OPENING_H, 2080);
        s.set(Param.PROFILE, 48);
        DoorGeometry none = DoorGeometry.of(s);
        assertEquals(2080 - 48 - 3 - 10, none.leafH(), 1e-9);
        s.setThreshold(Threshold.WOOD);
        s.set(Param.THRESHOLD_H, 20);
        s.set(Param.THRESHOLD_GAP, 3);
        DoorGeometry g = DoorGeometry.of(s);
        // Varčia virš slenksčio: 2080 − 48 − 3 − (20 + 3)
        assertEquals(23, g.leafBottom(), 1e-9);
        assertEquals(2080 - 48 - 3 - 23, g.leafH(), 1e-9);
        assertEquals(none.leafW(), g.leafW(), 1e-9);
        List<Item> items = CutList.build(s);
        Item th = find(items, "Slenkstis (medinis)");
        assertEquals(860 - 2 * 48, th.length(), 1e-9);
        assertEquals(20, th.thickness(), 1e-9);
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
        // Įrašoma projekte
        Path f = dir.resolve("s.durys");
        ProjectFile.save(s, f);
        assertEquals(s, ProjectFile.load(f).spec());
    }

    @Test
    void slenkstisSuIslaidaPailginaVarcia() throws Exception {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_H, 2080);
        s.set(Param.PROFILE, 48);
        s.set(Param.THRESHOLD_H, 20);
        s.set(Param.THRESHOLD_GAP, 3);
        s.setThreshold(Threshold.WOOD);
        DoorGeometry wood = DoorGeometry.of(s);
        s.setThreshold(Threshold.WOOD_REBATE);
        DoorGeometry g = DoorGeometry.of(s);
        // 3 mm tarpas nuo nufrezuoto paviršiaus: 20 − 12 + 3
        assertEquals(11, g.leafBottom(), 1e-9);
        assertEquals(wood.leafH() + 12, g.leafH(), 1e-9);
        Item th = find(CutList.build(s), "Slenkstis (medinis)");
        assertEquals(20, th.thickness(), 1e-9);
        assertTrue(th.note().contains("išlaida 12 mm"), th.note());
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
        // Varčia lygi; atrama 5 mm už jos, atramos šone – griovelis tarpinei 4×6 jos viduryje
        assertFalse(find(CutList.build(s), "Varčia").note().contains("išpjova slenksčio"));
        assertTrue(th.note().contains("griovelis tarpinei 4×6 mm"), th.note());
        double[] r = lt.duru.braizytojas.views.BottomDetail.rebateSpan(g, s);
        assertEquals(g.leafFrontY() + g.leafT() + 5, r[1], 1e-9);
        assertEquals(20 - 6 - 2, lt.duru.braizytojas.views.BottomDetail.grooveY(s), 1e-9);
        // Per platus griovelis netelpa atramos šone
        s.set(Param.SEAL_GROOVE_W, 10);
        s.set(Param.THRESHOLD_REBATE, 10);
        assertTrue(Validator.hasErrors(Validator.validate(s)));
        s.set(Param.SEAL_GROOVE_W, 4);
        s.set(Param.THRESHOLD_REBATE, 12);
        // Per žemas slenkstis išlaidai – klaida
        s.set(Param.THRESHOLD_H, 15);
        assertTrue(Validator.hasErrors(Validator.validate(s)));
        Path f = dir.resolve("r.durys");
        ProjectFile.save(s, f);
        assertEquals(Threshold.WOOD_REBATE, ProjectFile.load(f).spec().threshold());
    }

    @Test
    void nuleidziamasSlenkstisFurnituroje() {
        DoorSpec s = new DoorSpec();
        s.setThreshold(Threshold.DROP);
        DoorGeometry g = DoorGeometry.of(s);
        assertEquals(s.get(Param.GAP_FLOOR), g.leafBottom(), 1e-9); // tarpas iki grindų lieka
        List<Item> items = CutList.build(s);
        assertTrue(find(items, "Nuleidžiamas slenkstis (automatinis)") != null);
        assertTrue(find(items, "Slenkstis (medinis)") == null);
        Order o = Order.single(s);
        double with = Pricing.build(o).cost();
        s.setThreshold(Threshold.NONE);
        assertTrue(with > Pricing.build(Order.single(s)).cost(), "slenkstis įskaičiuotas į savikainą");
    }
}
