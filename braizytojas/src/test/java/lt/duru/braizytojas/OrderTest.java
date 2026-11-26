package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Rate;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.OrderSheets;

class OrderTest {
    @TempDir
    Path dir;

    @Test
    void pozicijuPridejimasKopijavimasSalinimas() {
        Order o = new Order();
        assertEquals("VD1", o.position(0).mark());
        int i = o.add(new DoorSpec());
        assertEquals("VD2", o.position(i).mark());
        o.position(0).spec().set(Param.OPENING_W, 1000);
        int c = o.duplicate(0);
        assertEquals(1, c);
        assertEquals("VD3", o.position(c).mark());
        assertEquals(1000, o.position(c).spec().get(Param.OPENING_W));
        assertNotSame(o.position(0).spec(), o.position(c).spec());
        assertTrue(o.remove(1));
        assertTrue(o.remove(0));
        assertFalse(o.remove(0)); // paskutinė pozicija lieka
    }

    @Test
    void uzsakymoFailasIssaugomasIrAtkuriamas() throws Exception {
        Order o = new Order();
        o.setNumber("4012");
        o.setDeadline("2026-12-15");
        o.setRate(Rate.PAINT, 0.35);
        o.position(0).setQty(3);
        int i = o.add(new DoorSpec());
        o.position(i).spec().setLeafType(LeafType.UZLAIDINE);
        o.position(i).setMark("WC1");
        Path f = dir.resolve("u.durys");
        ProjectFile.saveOrder(o, f);
        ProjectFile.LoadedOrder l = ProjectFile.loadOrder(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        assertEquals(o, l.order());
    }

    @Test
    void bendriRaktaiTaikomiVisomsPozicijoms() throws Exception {
        Path f = dir.resolve("b.durys");
        Files.writeString(f, "format=2\ndoors.count=2\ndoor.all.profile=50\ndoor.2.profile=40\n", StandardCharsets.UTF_8);
        Order o = ProjectFile.loadOrder(f).order();
        assertEquals(50, o.position(0).spec().get(Param.PROFILE));
        assertEquals(40, o.position(1).spec().get(Param.PROFILE));
    }

    @Test
    void senasVienuDuruFailasTampaUzsakymu() throws Exception {
        Path f = dir.resolve("v1.durys");
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 950);
        ProjectFile.save(s, f);
        Order o = ProjectFile.loadOrder(f).order();
        assertEquals(1, o.size());
        assertEquals("VD1", o.position(0).mark());
        assertEquals(s, o.position(0).spec());
    }

    @Test
    void uzsakymoLapaiPoDviPozicijasIrSuvestine() {
        Order o = new Order();
        o.add(new DoorSpec());
        o.add(new DoorSpec());
        List<Sheet> sheets = OrderSheets.build(o);
        assertEquals(3, sheets.size()); // 2 pozicijų lapai + suvestinė
        for (Sheet sh : sheets) {
            Bounds b = new Bounds();
            for (Prim p : sh.prims()) p.extend(b);
            assertTrue(b.minX >= 0 && b.minY >= 0 && b.maxX <= sh.width() && b.maxY <= sh.height(), sh.title() + " " + b);
        }
        assertEquals(3 + 3 * 3, OrderSheets.allSheets(o).size());
    }
}
