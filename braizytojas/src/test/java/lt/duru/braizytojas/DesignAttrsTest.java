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
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.DesignShapes;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;

/** Dizaino elemento papildomos savybės: pavadinimas, kampas, storis, medžiaga, spalva, kontūras, užrakinimas, grupė. */
class DesignAttrsTest {
    @TempDir
    Path dir;

    static final Attrs ATTRS = new Attrs("Viršutinis; stiklas", 30, 6, "Matinis stiklas", 0x3366CC, 1.5, true, 2);

    static DesignElement glass() {
        return new DesignElement(Kind.GLASS, Shape.RECT, 200, 1200, 400, 100, 0, 0, 8, 4).withAttrs(ATTRS);
    }

    @Test
    void irasomaIrNuskaitoma() {
        DesignElement e = glass();
        DesignElement back = DesignElement.decode(e.encode());
        assertEquals("Viršutinis, stiklas", back.attrs().name(), "kabliataškis pakeičiamas, kad nesugadintų įrašo");
        assertEquals(30, back.angle(), 1e-9);
        assertEquals(6, back.attrs().thickness(), 1e-9);
        assertEquals("Matinis stiklas", back.attrs().material());
        assertEquals(0x3366CC, back.attrs().color());
        assertEquals(1.5, back.attrs().stroke(), 1e-9);
        assertTrue(back.locked());
        assertEquals(2, back.attrs().group());
        // Senas įrašas (be papildomų savybių) – numatytosios reikšmės
        DesignElement old = DesignElement.decode("PANEL;RECT;10;20;300;400;0;0;8;4");
        assertEquals(Attrs.DEFAULT, old.attrs());
        assertEquals("PANEL;RECT;10;20;300;400;0;0;8;4", old.encode(), "be savybių įrašas toks pat kaip anksčiau");
    }

    @Test
    void savybesIslaikomosKeiciantGeometrija() {
        DesignElement e = glass();
        assertEquals(ATTRS, e.moved(10, 20).attrs());
        assertEquals(ATTRS, e.withBox(0, 0, 50, 60).attrs());
        assertEquals(ATTRS, e.with(Kind.PANEL, Shape.RECT, 1, 2, 3, 4, 0, 0, 8, 4).attrs());
        assertEquals(-30, e.mirrored(800).angle(), 1e-9, "veidrodis apverčia kampą");
    }

    @Test
    void pasuktasUzimaPasuktaPlota() {
        DesignElement e = new DesignElement(Kind.GLASS, Shape.RECT, 200, 1200, 400, 100, 0, 0, 8, 4)
                .withAttrs(Attrs.DEFAULT.withAngle(90));
        double[] f = e.footprint();
        assertEquals(100, f[2] - f[0], 1e-6, "pasuktas 90° – plotis tampa 100");
        assertEquals(400, f[3] - f[1], 1e-6);
        // Brėžinyje (ir CNC DXF) kontūras pasuktas
        Drawing d = new Drawing(1);
        DesignShapes.outline(d, e, 0, 0, 0, LineStyle.THIN);
        Bounds b = new Bounds();
        for (Prim p : d.prims()) p.extend(b);
        assertEquals(100, b.maxX - b.minX, 1e-6);
        assertEquals(400, b.maxY - b.minY, 1e-6);
    }

    @Test
    void detaliuSarasasIrPatikra() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(glass().withAttrs(new Attrs("Langelis", 15, 6, "Matinis stiklas", -1, 0, false, 0))));
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
        Item it = CutList.build(s).stream().filter(i -> i.name().startsWith("Stiklas")).findFirst().orElseThrow();
        assertEquals("Stiklas 1 – Langelis", it.name());
        assertEquals(6, it.thickness(), 1e-9);
        assertEquals("Matinis stiklas", it.material());
        assertTrue(it.note().contains("pasuktas 15°"), it.note());
        // Projekto faile išlieka
        Path file = dir.resolve("a.durys");
        ProjectFile.save(s, file);
        assertEquals(s.design(), ProjectFile.load(file).spec().design());
    }
}
