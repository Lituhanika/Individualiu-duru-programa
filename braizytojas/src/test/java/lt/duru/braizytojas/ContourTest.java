package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.export.DesignDxf;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Outline.Vertex;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.SheetLayout;

class ContourTest {
    @TempDir
    Path dir;

    /** Smaili (gotikinė) arka: 1000 × 2450, šonai 1900. */
    static Outline gothic() {
        return new Outline(List.of(new Vertex(0, 0, 0), new Vertex(1000, 0, 0), new Vertex(1000, 1900, 0.296),
                new Vertex(500, 2450, 0.296), new Vertex(0, 1900, 0)));
    }

    /** Nuožulnus viršus: kairėje 2300, dešinėje 2000. */
    static Outline sloped() {
        return new Outline(List.of(new Vertex(0, 0, 0), new Vertex(900, 0, 0), new Vertex(900, 2000, 0),
                new Vertex(0, 2300, 0)));
    }

    static DoorSpec spec(Outline o) {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setContour(o);
        s.set(Param.HINGE_COUNT, 3);
        return s;
    }

    private static Item find(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow(() -> new AssertionError(name));
    }

    @Test
    void stačiakampioPoslinkis() {
        Outline r = Outline.rect(1000, 2000).offset(i -> i == 0 ? 0 : 50);
        double[] b = r.bounds();
        assertEquals(50, b[0], 1e-9);
        assertEquals(0, b[1], 1e-9);
        assertEquals(950, b[2], 1e-9);
        assertEquals(1950, b[3], 1e-9);
        assertTrue(r.isRect());
        assertEquals(900 * 1950, r.area(), 1e-6);
    }

    @Test
    void lankoPoslinkisKoncentriškas() {
        Outline a = Outline.arch(800, 2000, 400); // pusapskritimis R 400
        Outline.Seg top = a.seg(2);
        assertEquals(400, top.radius(), 1e-9);
        assertEquals(400, top.cx(), 1e-9);
        assertEquals(1600, top.cy(), 1e-9);
        assertEquals(2000, a.bounds()[3], 1e-9);
        Outline in = a.offset(40, 0);
        assertEquals(360, in.seg(2).radius(), 1e-6);
        assertEquals(1960, in.bounds()[3], 1e-6);
        // Plotas: stačiakampis + pusė skritulio
        assertEquals(800 * 1600 + Math.PI * 400 * 400 / 2, a.area(), 50);
    }

    @Test
    void įterpimasIrŠalinimas() {
        Outline a = Outline.arch(800, 2000, 400);
        Outline s = a.split(2, 0.5);
        assertEquals(5, s.size());
        assertEquals(400, s.vertex(3).x(), 1e-6);
        assertEquals(2000, s.vertex(3).y(), 1e-6);
        assertEquals(400, s.seg(2).radius(), 1e-6);
        assertEquals(a.seg(2).length(), s.seg(2).length() + s.seg(3).length(), 1e-6);
        assertEquals(4, s.remove(3).size());
    }

    @Test
    void kontūroĮrašas() {
        Outline g = gothic();
        assertEquals(g, Outline.decode(g.encode()));
    }

    @Test
    void durųKontūroTaisyklės() {
        assertNull(gothic().doorProblem());
        assertNull(sloped().doorProblem());
        // Šonas ne vertikalus
        Outline bad = new Outline(List.of(new Vertex(0, 0, 0), new Vertex(900, 0, 0), new Vertex(800, 2000, 0),
                new Vertex(0, 2000, 0)));
        assertNotNull(bad.doorProblem());
        // Kertasi
        Outline cross = new Outline(List.of(new Vertex(0, 0, 0), new Vertex(900, 0, 0), new Vertex(900, 2000, 0),
                new Vertex(100, 2200, 0), new Vertex(800, 2300, 0), new Vertex(0, 2000, 0)));
        assertTrue(cross.selfIntersects());
    }

    @Test
    void geometrijaPagalKontūrą() {
        DoorSpec s = spec(gothic());
        assertEquals(1000, s.get(Param.OPENING_W));
        assertEquals(2450, s.get(Param.OPENING_H));
        DoorGeometry g = DoorGeometry.of(s);
        assertTrue(g.custom() && g.shaped());
        assertEquals(1000, g.frameW(), 1e-6); // stakta – tiesiai angoje
        assertEquals(1000 - 2 * g.profile() - 2 * 3, g.leafW(), 1e-6);
        assertEquals(2450, g.openingOutline().bounds()[3], 1e-9);
        assertTrue(g.leafApex() > g.leafTop() + 400);
        assertTrue(g.leafOutline().doorProblem() == null);
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
    }

    @Test
    void detalėsPagalKontūrą() {
        List<Item> items = CutList.build(spec(sloped()));
        // Kairysis šonas aukštesnis už dešinįjį – vyrių pusė kairėje
        Item hinge = find(items, "Staktos šonas (vyrių pusė)");
        Item lock = find(items, "Staktos šonas (spynos pusė)");
        assertTrue(hinge.length() > 2265 && hinge.length() < 2315, "vyrių pusė " + hinge.length());
        assertTrue(hinge.length() > lock.length());
        Item top = find(items, "Staktos viršus");
        assertEquals(1, top.qty());
        assertTrue(top.note().contains("°"), top.note());
        assertTrue(items.stream().anyMatch(i -> i.name().startsWith("Apvadas vertikalus (")), "skirtingo ilgio apvadai");
        // Gotikinė arka: du vienodi lenkti viršaus elementai
        Item arc = find(CutList.build(spec(gothic())), "Staktos viršus (lenktas)");
        assertEquals(2, arc.qty());
    }

    @Test
    void rėminėKonstrukcijaNetinka() {
        DoorSpec s = spec(gothic());
        s.setConstruction(Construction.REMINE);
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("plokštė")));
    }

    @Test
    void perŽemiŠonai() {
        DoorSpec s = spec(new Outline(List.of(new Vertex(0, 0, 0), new Vertex(900, 0, 0), new Vertex(900, 1200, 0),
                new Vertex(450, 2300, 0), new Vertex(0, 1200, 0))));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("šonai per žemi")));
    }

    @Test
    void kontūrasSekaAngosMatmenis() {
        DoorSpec s = spec(gothic());
        s.set(Param.OPENING_W, 1200);
        assertEquals(1200, s.contour().vertex(1).x(), 1e-9);
        assertEquals(600, s.contour().vertex(3).x(), 1e-9);
        s.set(Param.OPENING_H, 2205);
        assertEquals(2205, s.contour().bounds()[3], 1e-6);
    }

    @Test
    void išsaugomasProjekte() throws Exception {
        DoorSpec s = spec(gothic());
        Path f = dir.resolve("k.durys");
        ProjectFile.save(s, f);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        assertEquals(s, l.spec());
    }

    @Test
    void pavyzdysBeKlaidųIrTelpaLapuose() throws Exception {
        DoorSpec s = ProjectFile.load(Path.of("pavyzdziai/laisvas-konturas.durys")).spec();
        assertNotNull(s.contour());
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
        for (Sheet sheet : SheetLayout.build(s).sheets()) {
            Bounds b = new Bounds();
            for (Prim p : sheet.prims()) p.extend(b);
            assertTrue(b.minX >= 0 && b.minY >= 0 && b.maxX <= sheet.width() && b.maxY <= sheet.height(), sheet.title() + " " + b);
        }
        String dxf = DesignDxf.build(s);
        assertTrue(dxf.contains("\r\nARC\r\n8\r\nKONTURAS\r\n"), "lenktas varčios kontūras");
    }

    @Test
    void dizainasUžLankoKontūroKlaida() throws Exception {
        DoorSpec s = ProjectFile.load(Path.of("pavyzdziai/laisvas-konturas.durys")).spec();
        s.setDesign(List.of(new lt.duru.braizytojas.model.DesignElement(lt.duru.braizytojas.model.DesignElement.Kind.GLASS,
                lt.duru.braizytojas.model.DesignElement.Shape.RECT, 60, 1800, 300, 500, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.message().contains("išeina už varčios")));
    }
}
