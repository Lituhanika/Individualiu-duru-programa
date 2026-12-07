package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.io.OrnamentImport;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Ornament;

/** Bandymų failai (pavyzdziai/bandymai): ornamentai nuskaitomi, fonai – atidaromi paveikslėliai. */
class SampleFilesTest {
    static final Path DIR = Path.of("pavyzdziai", "bandymai");

    private static long closed(Ornament o) {
        return o.strokes().stream().filter(Ornament.Stroke::closed).count();
    }

    @Test
    void garbanosDxf() throws Exception {
        Ornament o = OrnamentImport.read(DIR.resolve("ornamentas-1-garbanos.dxf"));
        // Dvi garbanos iš to paties taško – viena linija; apskritimas; rombas iš 4 linijų – uždaras; 2 lankai
        assertEquals(5, o.strokes().size(), o.toString());
        assertEquals(2, closed(o));
        double[] b = o.bounds();
        assertTrue(b[2] - b[0] > 250 && b[3] - b[1] > 400, "tikras dydis mm");
    }

    @Test
    void remelisDxfTikroDydzio() throws Exception {
        Ornament o = OrnamentImport.read(DIR.resolve("ornamentas-2-remelis-400x600.dxf"));
        assertEquals(3, o.strokes().size());
        assertEquals(3, closed(o));
        double[] b = o.bounds();
        assertEquals(400, b[2] - b[0], 0.01);
        assertEquals(600, b[3] - b[1], 0.01);
        // Įdėtas į standartines duris tikro dydžio – be klaidų
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        DoorGeometry g = DoorGeometry.of(s);
        Ornament placed = o.transformed(1, 1, (g.leafW() - 400) / 2 - b[0], 700 - b[1]);
        s.setDesign(List.of(DesignElement.ornament(placed, 6, 3, DesignElement.Attrs.DEFAULT)));
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
    }

    @Test
    void geleIrMonogramaSvg() throws Exception {
        Ornament gele = OrnamentImport.read(DIR.resolve("ornamentas-3-gele.svg"));
        // 8 žiedlapiai, vidurys, stiebas, 2 lapai, žemė
        assertEquals(13, gele.strokes().size(), gele.toString());
        Ornament mono = OrnamentImport.read(DIR.resolve("ornamentas-4-monograma.svg"));
        assertEquals(6, mono.strokes().size(), mono.toString());
        double[] b = mono.bounds();
        assertEquals(360, b[2] - b[0], 0.5);
        assertEquals(360, b[3] - b[1], 0.5);
    }

    @Test
    void fonuPaveiksleliai() throws Exception {
        for (String n : new String[] {"fonas-1-eskizas-arka.png", "fonas-2-nuotrauka.jpg"}) {
            assertNotNull(javax.imageio.ImageIO.read(DIR.resolve(n).toFile()), n);
        }
    }
}
