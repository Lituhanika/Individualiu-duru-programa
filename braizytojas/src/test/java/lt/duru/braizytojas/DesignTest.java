package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.SheetLayout;

class DesignTest {
    @TempDir
    Path dir;

    /** Pavyzdys: varčia 804 × 2024 su stiklu su arka, filingu ir grioveliu. */
    static DoorSpec design() {
        DoorSpec s = new DoorSpec();
        s.set(Param.PROFILE, 30);
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(
                new DesignElement(Kind.GLASS, Shape.ARCH, 120, 1150, 500, 700, 0, 150, 8, 4),
                new DesignElement(Kind.PANEL, Shape.RECT, 120, 150, 500, 800, 30, 0, 8, 4),
                new DesignElement(Kind.GROOVE, Shape.LINE, 120, 1050, 500, 0, 0, 0, 10, 5)));
        return s;
    }

    private static Item find(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow(() -> new AssertionError(name));
    }

    @Test
    void elementoNormalizavimasIrMatai() {
        // Tempiant į kairę ir žemyn matmenys paverčiami teigiamais
        DesignElement e = DesignElement.of(Kind.PANEL, Shape.RECT, 500, 900, -300, -400);
        assertEquals(200, e.x());
        assertEquals(500, e.y());
        assertEquals(300, e.w());
        DesignElement c = DesignElement.of(Kind.GLASS, Shape.CIRCLE, 0, 0, 200, 50);
        assertEquals(200, c.h());
        assertEquals(Math.PI * 200, c.pathLength(), 1e-9);
        // Lankas: styga 400, pakilimas 200 – pusapskritimis, spindulys 200
        assertEquals(200, DesignElement.arcRadius(400, 200), 1e-9);
        assertEquals(Math.PI * 200, DesignElement.arcLength(400, 200), 1e-6);
        DesignElement l = DesignElement.of(Kind.GROOVE, Shape.LINE, 0, 0, 300, 400);
        assertEquals(500, l.pathLength(), 1e-9);
        assertEquals(new DesignElement(Kind.PANEL, Shape.RECT, 10, 20, 300, 400, 0, 0, 8, 4).mirrored(800).x(), 490);
    }

    @Test
    void elementoIrasasFaile() {
        DesignElement e = new DesignElement(Kind.GROOVE, Shape.RECT, 100.5, 200, 300, 400, 25, 0, 10, 5);
        assertEquals(e, DesignElement.decode(e.encode()));
    }

    @Test
    void dizainasIssaugomasProjekte() throws Exception {
        DoorSpec s = design();
        s.set(Param.ARCH_RISE, 250);
        Path f = dir.resolve("d.durys");
        ProjectFile.save(s, f);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        assertEquals(s, l.spec());
    }

    @Test
    void detaliuSarasasLaisvamDizainui() {
        List<Item> items = CutList.build(design());
        Item leaf = find(items, "Varčia (plokštė)");
        assertEquals(CutList.Kind.LEAF_PART, leaf.kind());
        // Stiklas ir filingas su įleidimu po 8 mm
        assertEquals(500 + 16, find(items, "Stiklas 1").width());
        assertEquals(700 + 16, find(items, "Stiklas 1").length());
        assertEquals(800 + 16, find(items, "Filingas 1").length());
        Item mill = find(items, "Frezavimas – grioveliai");
        assertEquals(CutList.Kind.MACHINING, mill.kind());
        assertTrue(mill.note().contains("0,50 m") && mill.note().contains("freza 10"), mill.note());
        assertTrue(items.stream().noneMatch(i -> i.name().startsWith("Varčios šonas")));
    }

    @Test
    void numatytasisDizainasBeKlaidu() {
        List<Issue> issues = Validator.validate(design());
        assertFalse(Validator.hasErrors(issues), issues.toString());
    }

    @Test
    void dizainoTaisykles() {
        DoorSpec s = design();
        // Išeina už varčios, persidengia su filingu, griovelis kerta stiklą
        s.setDesign(List.of(
                new DesignElement(Kind.GLASS, Shape.RECT, -20, 1100, 500, 600, 0, 0, 8, 4),
                new DesignElement(Kind.PANEL, Shape.RECT, 120, 150, 500, 1000, 0, 0, 8, 4),
                new DesignElement(Kind.GROOVE, Shape.LINE, 100, 1300, 600, 0, 0, 0, 10, 5)));
        List<Issue> issues = Validator.validate(s);
        assertTrue(issues.stream().anyMatch(i -> i.isError() && i.message().contains("išeina už varčios")), issues.toString());
        assertTrue(issues.stream().anyMatch(i -> i.isError() && i.message().contains("persidengia")), issues.toString());
        assertTrue(issues.stream().anyMatch(i -> !i.isError() && i.message().contains("Griovelis kerta")), issues.toString());
        // Išpjova spynos zonoje
        s.setDesign(List.of(new DesignElement(Kind.GLASS, Shape.RECT, 600, 900, 160, 200, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("spynos korpusą")));
    }

    @Test
    void patikraPagalTikrasFormas() {
        DoorSpec s = design();
        DesignElement glass = new DesignElement(Kind.GLASS, Shape.CIRCLE, 250, 1300, 300, 300, 0, 0, 8, 4);
        // Apvalus griovelis 20 mm aplink apvalų stiklą – jo nekerta
        s.setDesign(List.of(glass, new DesignElement(Kind.GROOVE, Shape.CIRCLE, 230, 1280, 340, 340, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).isEmpty(), Validator.validate(s).toString());
        // Pastumtas 30 mm – jau kerta
        s.setDesign(List.of(glass, new DesignElement(Kind.GROOVE, Shape.CIRCLE, 260, 1280, 340, 340, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.message().contains("Griovelis kerta")));
        // Dekoratyvinis profilis (rėmelis) aplink stiklą jo nedengia
        s.setDesign(List.of(glass, new DesignElement(Kind.PROFILE, Shape.RECT, 200, 1250, 400, 400, 0, 0, 20, 4)));
        assertTrue(Validator.validate(s).isEmpty(), Validator.validate(s).toString());
        // Du apskritimai įstrižai: gabaritai persidengia, tarp pačių stiklų – 200·√2 − 200 = 82,8 mm
        s.setDesign(List.of(new DesignElement(Kind.GLASS, Shape.CIRCLE, 150, 1300, 200, 200, 0, 0, 8, 4),
                new DesignElement(Kind.GLASS, Shape.CIRCLE, 340, 1490, 200, 200, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).isEmpty(), Validator.validate(s).toString());
        // Arčiau: 160·√2 − 200 = 26,3 mm – per mažai medienos, bet ne persidengimas
        s.setDesign(List.of(new DesignElement(Kind.GLASS, Shape.CIRCLE, 150, 1300, 200, 200, 0, 0, 8, 4),
                new DesignElement(Kind.GLASS, Shape.CIRCLE, 310, 1460, 200, 200, 0, 0, 8, 4)));
        List<Issue> near = Validator.validate(s);
        assertEquals(1, near.size(), near.toString());
        assertTrue(near.get(0).message().contains("26,3 mm"), near.toString());
        // Mažesnis stiklas didesniame – persidengia
        s.setDesign(List.of(glass, new DesignElement(Kind.PANEL, Shape.CIRCLE, 350, 1400, 100, 100, 0, 0, 8, 4)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("persidengia")));
    }

    @Test
    void pranešimaiSusietiSuVieta() {
        DoorSpec s = design();
        s.setDesign(List.of(
                new DesignElement(Kind.PANEL, Shape.RECT, 120, 150, 500, 1000, 0, 0, 8, 4),
                new DesignElement(Kind.GLASS, Shape.RECT, 120, 1100, 500, 600, 0, 0, 8, 4)));
        s.setHingeHeights(List.of(250.0, 330.0));
        List<Issue> issues = Validator.validate(s);
        Issue overlap = issues.stream().filter(i -> i.message().contains("persidengia")).findFirst().orElseThrow();
        assertEquals(Issue.Target.ELEMENT, overlap.where());
        assertEquals(List.of(0, 1), overlap.refs());
        Issue hinges = issues.stream().filter(i -> i.message().contains("Vyriai per arti")).findFirst().orElseThrow();
        assertEquals(Issue.Target.HINGES, hinges.where());
        DoorSpec c = new DoorSpec();
        c.set(Param.ARCH_RISE, 600);
        assertTrue(Validator.validate(c).stream().anyMatch(i -> i.where() == Issue.Target.CONTOUR && i.isError()));
    }

    @Test
    void arkinėsDurysGeometrija() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 870);
        s.set(Param.OPENING_H, 2065);
        s.set(Param.PROFILE, 30);
        s.set(Param.ARCH_RISE, 300);
        DoorGeometry g = DoorGeometry.of(s);
        // Stakta 870 pločio: spindulys (435² + 300²) / 600 = 465,375
        assertEquals((435.0 * 435 + 300 * 300) / 600, g.archR(), 1e-9);
        assertEquals(2065 - 300, g.frameSideH(), 1e-9);
        // Varčios viršūnė – lanko spindulys be profilio ir tarpo
        assertEquals(g.archCy() + g.archR() - 30 - 3, g.leafApex(), 1e-9);
        assertTrue(g.leafTop() < g.leafApex());
        List<Item> items = CutList.build(s);
        Item head = find(items, "Staktos viršus (lenktas)");
        assertTrue(head.length() > 870 && head.length() < Math.PI * g.archR(), "lanko ilgis " + head.length());
        assertEquals(2065 - 300, find(items, "Staktos šonas (vyrių pusė)").length(), 1e-9);
        assertTrue(items.stream().anyMatch(i -> i.name().equals("Apvadas lenktas")));
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
    }

    @Test
    void perDidelisArkosPakilimas() {
        DoorSpec s = new DoorSpec();
        s.set(Param.ARCH_RISE, 600);
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.param() == Param.ARCH_RISE && i.isError()));
    }

    @Test
    void cncDxfSluoksniai() {
        String dxf = DesignDxf.build(design());
        for (String layer : new String[] {"KONTURAS", "ISPJOVOS", "FREZAVIMAS"}) {
            assertTrue(dxf.contains("\r\n8\r\n" + layer + "\r\n"), layer);
        }
        assertTrue(dxf.endsWith("0\r\nEOF\r\n"));
    }

    @Test
    void lapaiTelpaSuArkaIrDizainu() {
        DoorSpec s = design();
        s.set(Param.ARCH_RISE, 400);
        s.set(Param.OPENING_H, 2300);
        for (Sheet sheet : SheetLayout.build(s).sheets()) {
            Bounds b = new Bounds();
            for (Prim p : sheet.prims()) p.extend(b);
            assertTrue(b.minX >= 0 && b.minY >= 0 && b.maxX <= sheet.width() && b.maxY <= sheet.height(), sheet.title() + " " + b);
        }
    }
}
