package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Outline.Vertex;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.Trim;
import lt.duru.braizytojas.model.WindowUnit;
import lt.duru.braizytojas.views.FrontView;
import lt.duru.braizytojas.views.SectionView;

/** Laisvo kontūro langai: modelis, įrašymas, apvadai, detalių sąrašas ir patikra. */
class FreeWindowTest {
    /** Šoninis langas dešinėje su nuožulniu viršumi (žemėja nuo durų). */
    static WindowUnit sloped(double w, double h) {
        return new WindowUnit(0, 0, 0, 0, 0, 50, new Outline(List.of(new Vertex(w, 0, 0), new Vertex(w + 450, 0, 0),
                new Vertex(w + 450, h - 300, 0), new Vertex(w, h, 0))));
    }

    static DoorSpec sample() {
        DoorSpec s = new DoorSpec();
        DoorGeometry g = DoorGeometry.of(s);
        s.setWindows(List.of(sloped(g.frameW(), g.frameH())));
        return s;
    }

    @Test
    void kontūrasNormalizuojamas() {
        DoorGeometry g = DoorGeometry.of(new DoorSpec());
        // Pagal laikrodžio rodyklę nubrėžtas kontūras apverčiamas, (x, y) – ribų kampas
        Outline cw = new Outline(List.of(new Vertex(1000, 0, 0), new Vertex(1000, 500, 0), new Vertex(1400, 300, 0), new Vertex(1400, 0, 0)));
        WindowUnit u = new WindowUnit(0, 0, 0, 0, 0, 50, cw);
        assertTrue(u.free());
        assertTrue(u.shape().ccw());
        assertEquals(1000, u.x(), 1e-9);
        assertEquals(0, u.y(), 1e-9);
        assertEquals(400, u.w(), 1e-9);
        assertEquals(500, u.h(), 1e-9);
        assertEquals(cw.area(), u.outline().area(), 1);
        // Dydžio keitimas ištempia kontūrą
        WindowUnit big = u.sized(1000, 0, 800, 1000);
        assertEquals(800, big.w(), 1e-6);
        assertEquals(1000, big.h(), 1e-6);
        assertEquals(4 * cw.area(), big.outline().area(), 10);
        // Stačiakampis langas paverčiamas laisvu be formos pokyčio
        WindowUnit r = new WindowUnit(g.frameW(), 0, 400, 1200, 100, 50);
        assertEquals(r.outline().area(), r.toFree().outline().area(), 1);
        assertEquals(r.x(), r.toFree().x(), 1e-6);
    }

    @Test
    void irasomaIrAtidaroma(@TempDir Path dir) throws Exception {
        DoorSpec s = sample();
        WindowUnit u = s.windows().get(0);
        assertEquals(u, WindowUnit.decode(u.encode()));
        Path f = dir.resolve("l.durys");
        ProjectFile.save(s, f);
        DoorSpec r = ProjectFile.load(f).spec();
        assertTrue(r.windows().get(0).free());
        assertEquals(u.outline(), r.windows().get(0).outline());
        assertTrue(Files.readString(f).contains(";50;"));
    }

    @Test
    void apvadaiSekaKontura() {
        DoorSpec s = sample();
        DoorGeometry g = DoorGeometry.of(s);
        List<Trim.Piece> ps = Trim.pieces(s);
        Trim.Piece slope = ps.stream().filter(p -> p.name().equals("Apvadas nuožulnus (L1)")).findFirst().orElseThrow();
        assertTrue(slope.ends().startsWith("galai įstrižai"), slope.ends());
        // Nuožulnus apvadas baigiasi ties siūlės apvadu, o ne užeina ant jo
        double aw = s.get(Param.ARCH_W);
        assertTrue(slope.shape().bounds()[0] >= g.frameW() + aw / 2 - 0.5, java.util.Arrays.toString(slope.shape().bounds()));
        // Dešinysis lango šonas – iki nuožulnios kraštinės, viršus įstrižai
        assertTrue(ps.stream().anyMatch(p -> p.name().equals("Apvadas vertikalus (L1)") && p.ends().contains("įstrižai")));
        assertTrue(ps.stream().anyMatch(p -> p.name().equals("Apvadas siūlėje vertikalus")));
    }

    @Test
    void detaliuSarasasKiekvienaKrastine() {
        DoorSpec s = sample();
        java.util.Map<String, CutList.Item> r = new java.util.LinkedHashMap<>();
        for (CutList.Item i : CutList.build(s)) r.put(i.name(), i);
        CutList.Item slope = r.get("Langas L1: staktos dalis (nuožulni)");
        assertNotNull(slope, r.keySet().toString());
        assertEquals(Math.hypot(450, 300), slope.length(), 0.5);
        assertNotNull(r.get("Langas L1: staktos apačia"));
        assertNotNull(r.get("Langas L1: stiklas"));
        assertTrue(r.get("Langas L1: stiklas").note().contains("pagal šabloną"));
        assertNotNull(r.get("Stiklajuostė (Langas L1) (nuožulni)"));
    }

    @Test
    void patikraIrPjuviai() {
        DoorSpec s = sample();
        assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError), Validator.validate(s).toString());
        // Susikertančios kraštinės – klaida
        DoorGeometry g = DoorGeometry.of(s);
        double w = g.frameW();
        WindowUnit bow = new WindowUnit(0, 0, 0, 0, 0, 50, new Outline(List.of(new Vertex(w, 0, 0), new Vertex(w + 400, 600, 0),
                new Vertex(w + 400, 0, 0), new Vertex(w, 600, 0))));
        s.setWindows(List.of(bow));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("kertasi")));
        // Pjūvis A–A per nuožulnų langą ir priekinis vaizdas
        s = sample();
        s.set(Param.SECTION_Y, 1000);
        Drawing low = SectionView.build(s, 10);
        // Lango stakta: dvi dalys po 50 mm, stiklas įeina į falcą po 8 mm; dešinysis kraštas – už 450 mm
        Prims.assertLine(low, LineStyle.CONTOUR, w, 120, w + 50, 120, "kairė staktos dalis");
        Prims.assertLine(low, LineStyle.CONTOUR, w + 400, 120, w + 450, 120, "dešinė staktos dalis");
        Prims.assertRect(low, LineStyle.CONTOUR, w + 42, 15, w + 408, 19, "stiklas");
        assertTrue(Prims.texts(low).contains("450"), Prims.texts(low).toString());
        // Aukščiau, kur viršus jau žemėja (300 mm per 450 mm), langas pjūvyje siauresnis
        double h = g.frameH();
        s.set(Param.SECTION_Y, h - 180);
        Drawing high = SectionView.build(s, 10);
        Prims.assertLine(high, LineStyle.CONTOUR, w + 220, 120, w + 270, 120, "dešinė staktos dalis ties nuožulna");
        // Matmuo – tiksliai ties pjūvio linija: 450 · 180 / 300
        assertTrue(Prims.texts(high).contains("270"), Prims.texts(high).toString());
        assertFalse(Prims.hasLine(high, LineStyle.CONTOUR, w + 400, 120, w + 450, 120, 0.5), "už nuožulnos staktos nėra");
        // Priekinis vaizdas: nuožulni kraštinė; stakta po apvadu – brūkšninė
        Drawing front = FrontView.build(s, 20);
        Prims.assertLine(front, LineStyle.HIDDEN, w, h, w + 450, h - 300, "nuožulnus staktos viršus");
        Prims.assertLine(front, LineStyle.HIDDEN, w + 450, 0, w + 450, h - 300, "dešinysis staktos šonas");
        // Anga – lygiagreti kontūrui per 50 mm profilį: viršus žemiau per 50 · √(450² + 300²) / 450
        double drop = 50 * Math.hypot(450, 300) / 450;
        Prims.assertLine(front, LineStyle.THIN, w + 50, h - 50 * 300 / 450.0 - drop, w + 400, h - 400 * 300 / 450.0 - drop,
                "nuožulnus angos viršus");
        Prims.assertLine(front, LineStyle.THIN, w + 50, 50, w + 400, 50, "angos apačia");
        assertTrue(Prims.texts(front).contains("450"), Prims.texts(front).toString());
    }

    @Test
    void arkinesDurysSuLangais() {
        DoorSpec s = new DoorSpec();
        s.set(Param.ARCH_RISE, 200);
        DoorGeometry g = DoorGeometry.of(s);
        Outline fo = g.frameOutline();
        double w = g.frameW(), side = fo.vertex(2).y(), top = g.frameH() + 200;
        // Viršdurys, kurio apačia – durų arka; šoniniai langai iki jo viršaus
        WindowUnit fan = new WindowUnit(0, 0, 0, 0, 0, 50, new Outline(List.of(new Vertex(0, side, -fo.vertex(2).bulge()),
                new Vertex(w, side, 0), new Vertex(w, top, 0), new Vertex(0, top, 0))));
        s.setWindows(List.of(fan, new WindowUnit(-400, 0, 400, top, 0, 50), new WindowUnit(w, 0, 400, top, 0, 50)));
        assertTrue(Trim.active(s));
        List<Trim.Piece> ps = Trim.pieces(s);
        // Lenkta siūlė – vienas apvadas; durų apvadas neužeina ant šoninių langų
        assertEquals(1, ps.stream().filter(p -> p.name().equals("Apvadas siūlėje lenktas")).count(), ps.toString());
        assertTrue(ps.stream().noneMatch(p -> p.name().contains("(durys)")), ps.toString());
        assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError), Validator.validate(s).toString());
    }

    @Test
    void vienoKampoPasalinimas() {
        DoorSpec s = new DoorSpec();
        double w = DoorGeometry.of(s).frameW();
        WindowUnit u = new WindowUnit(w, 0, 600, 2000, 0, 50);
        // Kiekvienas kampas: lieka trikampis – pusė ploto, tie patys gabaritai, kiti trys taškai vietoje
        for (int c = 0; c < 4; c++) {
            WindowUnit r = u.withoutCorner(c);
            assertEquals(3, r.outline().size());
            assertEquals(600 * 2000 / 2.0, r.outline().area(), 1e-6);
            assertArrayEquals(u.bounds(), r.bounds(), 1e-9);
            for (int i = 0; i < 4; i++) assertEquals(i == c, r.cornerVertex(i) < 0, "pašalintas " + c + ", kampas " + i);
            assertNull(r.withoutCorner((c + 1) % 4), "trikampio kampo pašalinti nebegalima");
            s.setWindows(List.of(r));
            assertTrue(Validator.validate(s).stream().noneMatch(Issue::isError), c + " " + Validator.validate(s));
            assertTrue(CutList.build(s).stream().anyMatch(i -> i.name().equals("Langas L1: staktos dalis (nuožulni)")
                    && Math.abs(i.length() - Math.hypot(600, 2000)) < 0.5), "įstriža staktos dalis, kampas " + c);
            // Stiklo ženklas (dvi įstrižos linijos) – visas stiklo angoje
            Outline in = r.opening();
            double[] b = in.bounds(), m = in.centroid();
            assertEquals(c % 2 == 0 ? b[0] + (b[2] - b[0]) * 2 / 3 : b[0] + (b[2] - b[0]) / 3, m[0], 1e-6);
            double a = (b[2] - b[0]) * 0.18;
            double[][] mark = {{-a, -a * 0.2, a * 0.2, a}, {-a * 0.2, -a, a, a * 0.2}};
            for (double[] l : mark) {
                Prims.assertLine(FrontView.build(s, 20), LineStyle.THIN, m[0] + l[0], m[1] + l[1], m[0] + l[2], m[1] + l[3], "stiklo ženklas");
                assertTrue(in.contains(m[0] + l[0], m[1] + l[1]) && in.contains(m[0] + l[2], m[1] + l[3]), "ženklas stikle, kampas " + c);
            }
        }
        // Arkinis langas viršutinių kampų neturi
        WindowUnit arch = u.withRise(200);
        assertNull(arch.withoutCorner(0));
        assertNull(arch.withoutCorner(1));
    }

    @Test
    void plotisIrAukstisTiksliaiTiesLinija() {
        WindowUnit u = sloped(900, 2080);
        assertArrayEquals(new double[] {900, 1170}, u.spanAtY(1900), 1e-9);
        assertArrayEquals(new double[] {0, 1930}, u.spanAtX(1125), 1e-9);
        assertNull(u.spanAtY(2100));
        // Pusapskritimis R 400 virš 1600 mm aukščio: 240 mm virš centro pusė stygos – 320
        WindowUnit arch = new WindowUnit(0, 0, 0, 0, 0, 50, Outline.arch(800, 2000, 400));
        assertArrayEquals(new double[] {80, 720}, arch.spanAtY(1840), 1e-6);
        assertArrayEquals(new double[] {0, 1920}, arch.spanAtX(160), 1e-6);
        assertArrayEquals(new double[] {0, 800}, arch.spanAtY(1000), 1e-9);
    }

    @Test
    void persidengimasPagalKontura() {
        DoorGeometry g = DoorGeometry.of(new DoorSpec());
        // Trikampis virš durų kampo: ribos persidengia su durimis, bet plotu – ne
        double w = g.frameW(), h = g.frameH();
        WindowUnit tri = new WindowUnit(0, 0, 0, 0, 0, 50, new Outline(List.of(new Vertex(w, h, 0), new Vertex(w + 600, h, 0),
                new Vertex(w + 600, h + 600, 0))));
        assertFalse(tri.overlaps(g.frameOutline()));
        assertTrue(new WindowUnit(w - 100, 0, 400, 400, 0, 50).overlaps(g.frameOutline()));
    }
}
