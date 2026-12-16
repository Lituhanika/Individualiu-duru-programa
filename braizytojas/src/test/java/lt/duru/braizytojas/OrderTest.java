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
        o.position(i).spec().setLeafType(LeafType.FALCINE);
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
    void svetimasArSugadintasFailasNeatidaromas() throws Exception {
        Path f = dir.resolve("x.durys");
        for (String bad : new String[] {"", "labas pasauli", "a=1\nb=2", "profile=\\uZZZZ"}) {
            Files.writeString(f, bad, StandardCharsets.UTF_8);
            org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> ProjectFile.loadOrder(f), bad);
        }
        Files.write(f, new byte[] {'P', 'K', 3, 4, (byte) 0xFF, (byte) 0xFE});
        org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> ProjectFile.loadOrder(f));
        // Senas failas be „format“, tik su parametrais – atidaromas
        Files.writeString(f, "opening_w=950\n", StandardCharsets.UTF_8);
        assertEquals(950, ProjectFile.loadOrder(f).order().position(0).spec().get(Param.OPENING_W));
    }

    @Test
    void issaugantNeliekaLaikinuFailuIrPerrasoma() throws Exception {
        Path f = dir.resolve("p.durys");
        Order o = new Order();
        ProjectFile.saveOrder(o, f);
        o.setNumber("77");
        ProjectFile.saveOrder(o, f);
        assertEquals("77", ProjectFile.loadOrder(f).order().number());
        try (var files = Files.list(dir)) {
            assertEquals(List.of(f), files.toList());
        }
        // Vietoje failo – netuščias aplankas: klaida, laikinas failas pašalinamas
        Path blocked = Files.createDirectories(dir.resolve("b.durys"));
        Files.writeString(blocked.resolve("a.txt"), "a");
        org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class, () -> ProjectFile.saveOrder(o, blocked));
        try (var files = Files.list(dir)) {
            assertEquals(2, files.count());
        }
    }

    @Test
    void ilgosPastabosKeliamosITesinioLapa() {
        Order o = new Order();
        o.add(new DoorSpec());
        String notes = String.join(";", java.util.stream.IntStream.rangeClosed(1, 90).mapToObj(i -> "pastaba nr. " + i).toList());
        o.position(0).spec().setInfo(lt.duru.braizytojas.model.Info.NOTES, notes);
        List<Sheet> sheets = OrderSheets.build(o);
        assertEquals(4, sheets.size()); // ilgoji pozicija – 2 lapai, trumpoji – atskiras, suvestinė
        List<Prim.Text> texts = sheets.stream().flatMap(s -> s.prims().stream()).filter(p -> p instanceof Prim.Text)
                .map(p -> (Prim.Text) p).toList();
        for (int i = 1; i <= 90; i++) {
            String n = "pastaba nr. " + i;
            assertEquals(1, texts.stream().filter(t -> t.text().equals(n)).count(), n);
        }
        assertTrue(texts.stream().filter(t -> t.text().startsWith("pastaba")).allMatch(t -> t.y() >= 8));
        assertTrue(texts.stream().anyMatch(t -> t.text().equals("VD1   1 vnt. (tęsinys)")));
    }

    @Test
    void suvestineSuDaugPozicijuKeliuoseLapuose() {
        Order o = new Order();
        while (o.size() < 130) o.add(new DoorSpec());
        List<Sheet> sums = OrderSheets.build(o).stream().filter(s -> s.title().startsWith(OrderSheets.SUMMARY)).toList();
        assertTrue(sums.size() > 2, "lapų " + sums.size());
        List<String> cells = new java.util.ArrayList<>();
        for (Sheet sh : sums) {
            for (Prim p : sh.prims()) {
                Bounds b = new Bounds();
                p.extend(b);
                assertTrue(b.minY >= 0 && b.maxY <= sh.height(), sh.title() + " " + p);
                if (p instanceof Prim.Text t) cells.add(t.text());
            }
        }
        for (int i = 1; i <= 130; i++) assertEquals(1, java.util.Collections.frequency(cells, "1-VD" + i), "VD" + i);
        int total = OrderSheets.build(o).size();
        assertTrue(cells.contains("- " + total + " / " + total + " -"));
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
