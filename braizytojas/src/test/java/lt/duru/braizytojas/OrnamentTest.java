package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.export.DesignDxf;
import lt.duru.braizytojas.io.OrnamentImport;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Ornament;

/** Ornamentų importas iš DXF ir SVG ir ornamentas kaip frezuojamas griovelis. */
class OrnamentTest {
    @TempDir
    Path dir;

    private static String dxf(String... entities) {
        StringBuilder b = new StringBuilder("0\nSECTION\n2\nENTITIES\n");
        for (String e : entities) b.append(e);
        return b.append("0\nENDSEC\n0\nEOF\n").toString();
    }

    @Test
    void dxfLinijosLankaiIrApskritimas() throws Exception {
        Path f = dir.resolve("r.dxf");
        Files.writeString(f, dxf(
                // Trys atskiros linijos, sudarančios laužtę – turi susijungti į vieną
                "0\nLINE\n8\n0\n10\n0\n20\n0\n11\n100\n21\n0\n",
                "0\nLINE\n8\n0\n10\n100\n20\n0\n11\n100\n21\n50\n",
                "0\nLINE\n8\n0\n10\n0\n20\n50\n11\n0\n21\n0\n",
                // Polilinija su puslankiu (bulge 1) tarp (200,0) ir (300,0)
                "0\nLWPOLYLINE\n8\n0\n90\n2\n70\n0\n10\n200\n20\n0\n42\n1\n10\n300\n20\n0\n",
                "0\nCIRCLE\n8\n0\n10\n500\n20\n100\n40\n25\n",
                "0\nARC\n8\n0\n10\n600\n20\n0\n40\n50\n50\n0\n51\n90\n"), StandardCharsets.UTF_8);
        Ornament o = OrnamentImport.read(f);
        assertEquals(4, o.strokes().size(), o.toString());
        double[] b = o.bounds();
        assertEquals(0, b[0], 1e-6);
        assertEquals(650, b[2], 1e-6);
        // Puslankis – iki y = −50 arba +50 (spindulys 50), apskritimas – iki 125
        assertEquals(125, b[3], 0.05);
        // Linijų laužtė: 100 + 50 + … ilgis; apskritimas 2π·25
        double len = o.length();
        assertTrue(len > 100 + 50 + 50 + Math.PI * 50 + 2 * Math.PI * 25 * 0.99, "ilgis " + len);
    }

    @Test
    void svgKreivesLankaiIrTransformacija() throws Exception {
        Path f = dir.resolve("r.svg");
        Files.writeString(f, "<?xml version=\"1.0\"?><svg xmlns=\"http://www.w3.org/2000/svg\" width=\"200mm\" height=\"100mm\">"
                + "<g transform=\"translate(10,20) scale(2)\">"
                + "<path d=\"M0 0 C 10 -20, 30 -20, 40 0 S 70 20, 80 0\" fill=\"none\"/>"
                + "<path d=\"m 0,30 h 40 v 10 a 5 5 0 0 1 -10 0 z\"/>"
                + "</g><circle cx=\"150\" cy=\"50\" r=\"20\"/></svg>", StandardCharsets.UTF_8);
        Ornament o = OrnamentImport.read(f);
        assertEquals(3, o.strokes().size(), o.toString());
        double[] b = o.bounds();
        // x: 10 … apskritimas iki 170. y apverstas: kreivė pakyla iki SVG y = 20 + 2·(−15) = −10 → +10;
        // antras kelias su lanku nusileidžia iki SVG y = 20 + 2·45 = 110 → −110
        assertEquals(10, b[0], 0.5);
        assertEquals(170, b[2], 0.5);
        assertEquals(10, b[3], 0.5);
        assertEquals(-110, b[1], 0.5);
        assertTrue(o.strokes().stream().anyMatch(Ornament.Stroke::closed), "z – uždara");
        assertTrue(o.strokes().stream().anyMatch(s -> !s.closed()), "kreivė – atvira");
    }

    @Test
    void ornamentasKaipGriovelis() throws Exception {
        Ornament o = new Ornament(List.of(new Ornament.Stroke(new double[] {100, 500, 300, 700, 500, 500}, false),
                new Ornament.Stroke(new double[] {200, 1000, 400, 1000, 400, 1200, 200, 1200}, true)));
        DesignElement e = DesignElement.ornament(o, 6, 3, Attrs.DEFAULT.withAngle(0));
        assertEquals(Shape.PATH, e.shape());
        assertEquals(100, e.x(), 1e-9);
        assertEquals(400, e.width(), 1e-9);
        assertEquals(700, e.height(), 1e-9);
        assertEquals(2 * Math.hypot(200, 200) + 800, e.pathLength(), 0.05);
        assertFalse(e.region().isEmpty());
        // Įrašas, dydžio keitimas, atspindys
        assertEquals(e, DesignElement.decode(e.encode()));
        DesignElement big = e.withBox(100, 500, 800, 700);
        assertEquals(800, big.width(), 1e-9);
        assertTrue(big.pathLength() > e.pathLength());
        DesignElement m = e.mirrored(834);
        assertEquals(834 - 500, m.x(), 1e-9);
        // Projektas, detalių sąrašas ir CNC
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(e));
        Path f = dir.resolve("o.durys");
        ProjectFile.save(s, f);
        assertEquals(s.design(), ProjectFile.load(f).spec().design());
        // Vienas griovelis: 2 · 282,8 + 800 = 1365,7 mm
        List<CutList.Item> mill = CutList.build(s).stream().filter(i -> i.kind() == CutList.Kind.MACHINING).toList();
        assertEquals(1, mill.size(), mill.toString());
        assertEquals("Frezavimas – grioveliai", mill.get(0).name());
        assertEquals(1, mill.get(0).qty());
        assertTrue(mill.get(0).note().startsWith("Bendras ilgis 1,37 m, freza 6 mm, gylis 3 mm"), mill.get(0).note());
        // CNC: atvira laužtė ir uždaras kvadratas tiksliai savo vietose
        Drawing cnc = DesignDxf.drawing(s);
        assertEquals(2 + 4, cnc.prims().stream().filter(p -> p.style() == LineStyle.GROOVE).count());
        Prims.assertLine(cnc, LineStyle.GROOVE, 100, 500, 300, 700, "laužtė");
        Prims.assertLine(cnc, LineStyle.GROOVE, 300, 700, 500, 500, "laužtė");
        Prims.assertRect(cnc, LineStyle.GROOVE, 200, 1000, 400, 1200, "kvadratas");
    }
}
