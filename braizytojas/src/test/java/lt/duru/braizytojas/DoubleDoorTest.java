package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.LeafDesign;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.Leaves;
import lt.duru.braizytojas.model.Options.PassiveHandle;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.FrontView;

/** Dvivėrės durys: varčių padėtys, kiekvienos varčios dizainas, įrašymas ir patikra. */
class DoubleDoorTest {
    private static DoorSpec doors() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 1400);
        s.setLeaves(Leaves.DOUBLE);
        return s;
    }

    @Test
    void varciuPadetysSuFalcuTarpVarciu() {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 800);
        DoorGeometry a = DoorGeometry.of(s), p = DoorGeometry.of(s.otherLeaf());
        // Viengubos varčios plotas: 28 + 3 … 1400 − 28 − 3
        assertEquals(31, a.leafLeft(), 1e-9);
        assertEquals(831, a.leafRight(), 1e-9);
        assertTrue(a.hingeLeft());
        assertFalse(a.passive());
        // Pasyvioji įeina po aktyviosios užlaida: falcas 12 minus tarpas 3
        assertTrue(p.passive());
        assertFalse(p.hingeLeft());
        assertEquals(822, p.leafLeft(), 1e-9);
        assertEquals(1369, p.leafRight(), 1e-9);
        assertEquals(834, p.visLeft(), 1e-9);
        assertEquals(535, p.visibleW(), 1e-9);
        // Rankena (netikra) – nuo matomo krašto
        assertEquals(834 + s.get(Param.LOCK_BACKSET), p.handleX(), 1e-9);
    }

    @Test
    void lygiosVarciosIrAktyviojiDesineje() {
        DoorSpec s = doors();
        s.setHingeSide(HingeSide.DESININES);
        DoorGeometry a = DoorGeometry.of(s), p = DoorGeometry.of(s.otherLeaf());
        assertFalse(a.hingeLeft());
        assertEquals(1369, a.leafRight(), 1e-9);
        assertTrue(p.hingeLeft());
        assertEquals(31, p.leafLeft(), 1e-9);
        // 0 – matomos dalys lygios, tarp jų – tarpas
        assertEquals(a.visibleW(), p.visibleW(), 1e-9);
        assertEquals(s.get(Param.LEAF_GAP), a.visLeft() - p.visRight(), 1e-9);
    }

    @Test
    void kiekvienaVarciaSuSavoDizainu() {
        DoorSpec s = doors();
        s.setConstruction(Construction.REMINE);
        DesignElement glass = new DesignElement(DesignElement.Kind.GLASS, DesignElement.Shape.RECT, 100, 900, 300, 600,
                0, 0, 0, 0, DesignElement.Attrs.DEFAULT, null);
        DoorSpec pv = s.otherLeaf();
        pv.setConstruction(Construction.DIZAINAS);
        pv.setDesign(List.of(glass));
        s.assign(pv.otherLeaf());
        assertFalse(s.passiveRole());
        assertEquals(Construction.REMINE, s.construction());
        assertEquals(Construction.DIZAINAS, s.passiveDesign().construction());
        assertEquals(List.of(glass), s.passiveDesign().design());
        assertTrue(s.design().isEmpty());
        // Vaizdai – aktyvioji pirmoji, pasyviosios vaizdo „kita varčia“ – vėl tas pats projektas
        assertEquals(2, s.leafSpecs().size());
        assertTrue(s.leafSpecs().get(1).passiveRole());
        assertEquals(s, s.otherLeaf().otherLeaf());
        assertEquals(s, s.otherLeaf().main());
    }

    @Test
    void irasomaIrAtidaroma(@TempDir Path dir) throws Exception {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 750);
        s.setPassiveHandle(PassiveHandle.DUMMY);
        s.setOtherDesign(new LeafDesign(Construction.ISTIKLINTA, List.of(), false, List.of(), java.util.Set.of(), ""));
        Path f = dir.resolve("d.durys");
        // Įrašoma ir iš pasyviosios varčios vaizdo – failas tas pats
        ProjectFile.save(s.otherLeaf(), f);
        DoorSpec r = ProjectFile.load(f).spec();
        assertEquals(s, r);
        assertTrue(Files.readString(f).contains("passive.construction=ISTIKLINTA"));
    }

    @Test
    void patikra() {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 1150);
        List<Issue> issues = Validator.validate(s);
        assertTrue(issues.stream().anyMatch(i -> i.isError() && i.message().startsWith("Pasyvioji varčia per siaura")), issues.toString());
        s.set(Param.ACTIVE_LEAF_W, 0);
        s.set(Param.ARCH_RISE, 200);
        assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError), Validator.validate(s).toString());
        s.set(Param.ARCH_RISE, 0);
        assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError), Validator.validate(s).toString());
    }

    @Test
    void perPlatiAktyviojiTikKlaidaNeLuzis() {
        DoorSpec s = doors();
        for (int w = 1; w <= 1500; w += 7) {
            s.set(Param.ACTIVE_LEAF_W, w);
            List<Issue> issues = Validator.validate(s);
            if (w > 1400) assertTrue(issues.stream().anyMatch(i -> i.isError() && i.param() == Param.ACTIVE_LEAF_W
                    && i.message().contains("jai nelieka vietos")), w + " " + issues);
            assertFalse(lt.duru.braizytojas.views.SheetLayout.build(s).sheets().isEmpty());
            assertFalse(CutList.build(s).isEmpty());
        }
        // Anga sumažinama iki ankstesnės lūžio ribos
        s.set(Param.ACTIVE_LEAF_W, 800);
        s.set(Param.OPENING_W, 853);
        assertTrue(Validator.hasErrors(Validator.validate(s)));
    }

    @Test
    void arkiniuIrNuozulniuDuruSarasasNepriklausoNuoVarcios() {
        DoorSpec s = doors();
        s.set(Param.ARCH_RISE, 300);
        assertEquals(CutList.build(s), CutList.build(s.otherLeaf()));
        // Nuožulnus viršus: šonai skirtingo ilgio – negali susikeisti
        s = doors();
        s.setConstruction(Construction.DIZAINAS);
        s.setContour(new Outline(List.of(new Outline.Vertex(0, 0, 0), new Outline.Vertex(1400, 0, 0),
                new Outline.Vertex(1400, 2000, 0), new Outline.Vertex(0, 2300, 0))));
        assertTrue(rows(s).get("Staktos šonas (aktyviosios pusė)").length() > rows(s).get("Staktos šonas (pasyviosios pusė)").length());
        assertEquals(CutList.build(s), CutList.build(s.otherLeaf()));
    }

    @Test
    void kontūroKarpymasPagalX() {
        Outline r = Outline.rect(1000, 2000).clipX(200, 700);
        double[] b = r.bounds();
        assertEquals(200, b[0], 1e-9);
        assertEquals(700, b[2], 1e-9);
        assertEquals(2000, b[3], 1e-9);
        assertEquals(500 * 2000, r.area(), 1e-6);
        // Arka: nukirpta dalis lieka lanku, plotas – kaip pradinės dalies
        Outline a = Outline.arch(1000, 2000, 300);
        Outline left = a.clipX(0, 500), right = a.clipX(500, 1000);
        assertEquals(a.area(), left.area() + right.area(), 1);
        assertEquals(2000, left.bounds()[3], 1);
        assertTrue(left.segs().stream().anyMatch(Outline.Seg::arc));
    }

    @Test
    void arkaPerAbiVarcias() {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 800);
        s.set(Param.ARCH_RISE, 300);
        DoorGeometry a = DoorGeometry.of(s), p = DoorGeometry.of(s.otherLeaf());
        // Varčios nukirptos iš bendros arkos: plotis kaip stačiakampių
        assertEquals(31, a.leafOutline().bounds()[0], 1e-6);
        assertEquals(831, a.leafOutline().bounds()[2], 1e-6);
        assertEquals(834, p.visibleOutline().bounds()[0], 1e-6);
        // Aukščiausias taškas – aktyviojoje (arkos viršūnė ties angos viduriu)
        assertTrue(a.leafApex() > p.leafApex());
        // Susitikimo kraštas aukštesnis už vyrių kraštą
        assertTrue(a.meetTop() > a.leafTop());
        assertTrue(p.meetTop() > p.leafTop());
        var r = rows(s);
        CutList.Item hinge = r.get("Varčios šonas prie vyrių (aktyvioji)"), meet = r.get("Varčios šonas sandūroje (aktyvioji)");
        assertTrue(hinge != null && meet != null, r.keySet().toString());
        assertTrue(meet.length() > hinge.length());
        assertTrue(r.containsKey("Staktos šonas (aktyviosios pusė)"), r.keySet().toString());
        assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError));
    }

    private static java.util.Map<String, CutList.Item> rows(DoorSpec s) {
        java.util.Map<String, CutList.Item> m = new java.util.LinkedHashMap<>();
        for (CutList.Item i : CutList.build(s)) m.put(i.name(), i);
        return m;
    }

    @Test
    void detaliuSarasasAbiemVarciom() {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 800);
        s.setPassiveHandle(PassiveHandle.DUMMY);
        s.setOtherDesign(new LeafDesign(Construction.AKLINA, List.of(), false, List.of(), java.util.Set.of(), ""));
        var r = rows(s);
        assertEquals(800, r.get("Varčia (aktyvioji)").width(), 1e-9);
        assertEquals(547, r.get("Varčia (pasyvioji)").width(), 1e-9);
        assertTrue(r.get("Varčia (pasyvioji)").note().contains("falcas 12×20 mm"));
        assertEquals(2, r.get("Varčios šonas (aktyvioji)").qty());
        // Akla pasyvioji – be rėmo ruošinių
        assertFalse(r.containsKey("Varčios šonas (pasyvioji)"));
        assertTrue(r.containsKey("Staktos šonas (pasyviosios pusė)"));
        assertFalse(r.containsKey("Sklendės plokštelė (staktoje)"));
        assertEquals(2 * s.hingeCount(), r.get("Vyriai – įsukami (cilindriniai)").qty());
        assertEquals(2, r.get("Špingaletas įleidžiamas").qty());
        assertTrue(r.containsKey("Spynos priešplokštė (pasyviojoje varčioje)"));
        assertTrue(r.containsKey("Netikra rankena (pasyviojoje varčioje)"));
        // Viršutinio špingaleto lizdas – pasyviosios krašte (822) + pusė korpuso
        assertEquals(832, CutList.boltX(s), 1e-9);
        // Iš pasyviosios vaizdo – tas pats sąrašas
        assertEquals(CutList.build(s), CutList.build(s.otherLeaf()));
    }

    @Test
    void kainaAbiemVarciom() {
        DoorSpec s = doors();
        s.setPassiveHandle(PassiveHandle.DUMMY);
        s.setOtherDesign(new LeafDesign(Construction.AKLINA, List.of(), false, List.of(), java.util.Set.of(), ""));
        Pricing.Result r = Pricing.build(Order.single(s));
        List<Pricing.Line> lines = r.positions().get(0).groups().stream().flatMap(g -> g.lines().stream()).toList();
        java.util.function.Function<String, Pricing.Line> line = n -> lines.stream().filter(l -> l.name().startsWith(n))
                .findFirst().orElseThrow(() -> new AssertionError(n + " nėra: " + lines));
        assertEquals(2 * s.hingeCount(), line.apply("Vyriai").qty(), 1e-9);
        assertEquals(2, line.apply("Špingaletai").qty(), 1e-9);
        assertEquals(1, line.apply("Netikra rankena").qty(), 1e-9);
        assertTrue(line.apply("Varčios plokštė").qty() > 0); // pasyvioji akla – plokštė
        line.apply("Aktyviosios varčios gamyba: rėminė");
        line.apply("Pasyviosios varčios gamyba: aklina");
        String d = Pricing.describe(Order.single(s).position(0));
        assertTrue(d.contains("dvivėrės: aktyvioji varčia"), d);
        assertTrue(d.contains("du įleidžiami špingaletai ir netikra rankena"), d);
        // Brangiau nei viengubos tokio paties pločio
        DoorSpec one = new DoorSpec();
        one.set(Param.OPENING_W, 1400);
        assertTrue(r.cost() > Pricing.build(Order.single(one)).cost());
    }

    @Test
    void priekinisVaizdasSuDviemVarciom() {
        DoorSpec s = doors();
        s.set(Param.ACTIVE_LEAF_W, 800);
        Drawing d = FrontView.build(s, 20);
        // Varčios nuo 10 mm virš grindų iki 2080 − 28 − 3; aktyvioji 800 mm, tarp matomų dalių – 3 mm
        double b = 10, t = 2049, mid = (b + t) / 2;
        Prims.assertRect(d, LineStyle.CONTOUR, 31, b, 831, t, "aktyvioji varčia");
        Prims.assertRect(d, LineStyle.CONTOUR, 834, b, 1369, t, "pasyvioji varčia");
        Prims.assertLine(d, LineStyle.HIDDEN, 822, b, 822, t, "pasyviosios kraštas po užlaida");
        // Varstymo trikampiai: kiekvienos varčios pagrindas – prie savo vyrių, viršūnės – prie sandūros
        Prims.assertLine(d, LineStyle.THIN, 31, b, 831, mid, "aktyviosios varstymas");
        Prims.assertLine(d, LineStyle.THIN, 31, t, 831, mid, "aktyviosios varstymas");
        Prims.assertLine(d, LineStyle.THIN, 1369, b, 834, mid, "pasyviosios varstymas");
        Prims.assertLine(d, LineStyle.THIN, 1369, t, 834, mid, "pasyviosios varstymas");
        // Viena stakta abiem varčioms
        assertTrue(Prims.texts(d).contains("1400"), Prims.texts(d).toString());
    }

    @Test
    void pjuviaiLapaiIrEskizas() {
        DoorSpec s = doors();
        s.setPassiveHandle(PassiveHandle.DUMMY);
        DoorSpec one = new DoorSpec();
        one.set(Param.OPENING_W, 1400);
        // Pjūvyje A–A – dvi varčios ir du varstymo lankai
        long arcs2 = lt.duru.braizytojas.views.SectionView.build(s, 20).prims().stream()
                .filter(p -> p instanceof lt.duru.braizytojas.drawing.Prim.Arc).count();
        long arcs1 = lt.duru.braizytojas.views.SectionView.build(one, 20).prims().stream()
                .filter(p -> p instanceof lt.duru.braizytojas.drawing.Prim.Arc).count();
        assertTrue(arcs2 > arcs1, arcs2 + " / " + arcs1);
        // Visi lapai sudaromi (brėžinys, detalės, furnitūra su pasyviąja), užsakymo lapai ir pjūvis B–B
        assertFalse(lt.duru.braizytojas.views.SheetLayout.build(s).sheets().isEmpty());
        assertFalse(lt.duru.braizytojas.views.OrderSheets.allSheets(Order.single(s)).isEmpty());
        assertFalse(lt.duru.braizytojas.views.VerticalSection.build(s.otherLeaf(), 20).prims().isEmpty());
        // Užsakymo lapo furnitūros pastabos
        String text = String.join("\n", lt.duru.braizytojas.views.OrderSheets.allSheets(Order.single(s)).get(0).prims().stream()
                .filter(p -> p instanceof lt.duru.braizytojas.drawing.Prim.Text).map(p -> ((lt.duru.braizytojas.drawing.Prim.Text) p).text())
                .toList());
        assertTrue(text.contains("2 įleidžiami špingaletai"), text);
        assertTrue(text.contains("Dvivėrės: aktyvioji varčia"), text);
    }
}
