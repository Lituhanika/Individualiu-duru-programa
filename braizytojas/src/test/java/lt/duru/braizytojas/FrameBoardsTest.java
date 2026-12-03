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

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.LeafFrame;

/** Karkaso lentos seka varčios kontūrą ir lieka laisvame dizaine; vidurinė lenta išimama. */
class FrameBoardsTest {
    @TempDir
    Path dir;

    private static boolean has(List<Item> items, String name) {
        return items.stream().anyMatch(i -> i.name().equals(name));
    }

    @Test
    void staciakampesVarciosLentos() {
        DoorSpec s = new DoorSpec(); // rėminė, 2 filingai
        DoorGeometry g = DoorGeometry.of(s);
        Outline in = LeafFrame.inner(s, g);
        assertNotNull(in);
        double[] b = in.bounds();
        assertEquals(g.leafLeft() + s.get(Param.STILE_W), b[0], 1e-6);
        assertEquals(g.leafRight() - s.get(Param.STILE_W), b[2], 1e-6);
        assertEquals(g.leafBottom() + s.get(Param.BOTTOM_RAIL), b[1], 1e-6);
        assertEquals(g.leafTop() - s.get(Param.TOP_RAIL), b[3], 1e-6);
        // 4 statramsčių galai iki varčios krašto + 2 vidurinio skersinio kraštai
        List<double[]> lines = LeafFrame.boards(s, g);
        assertEquals(6, lines.size());
        double[][] e = LeafFrame.edges(s, g);
        for (int i = 0; i < 6; i++) assertNotNull(e[i], "kraštas " + i);
        // Vienas filingas – be vidurinės lentos
        s.set(Param.PANEL_COUNT, 1);
        assertEquals(4, LeafFrame.boards(s, g).size());
        assertNull(LeafFrame.edges(s, DoorGeometry.of(s))[4]);
    }

    @Test
    void arkinesVarciosVirsusSekaLanka() {
        DoorSpec s = new DoorSpec();
        s.set(Param.ARCH_RISE, 300);
        DoorGeometry g = DoorGeometry.of(s);
        Outline in = LeafFrame.inner(s, g);
        assertNotNull(in);
        assertTrue(in.segs().stream().anyMatch(Outline.Seg::arc), "vidinis kontūras lenktas");
        // Lauko viršūnė – viršutinio skersinio pločiu žemiau varčios viršūnės
        assertEquals(g.leafApex() - s.get(Param.TOP_RAIL), in.bounds()[3], 1);
        // Statramsčiai eina iki lanko: viršutiniai galai aukščiau už varčios šonų viršų
        long up = LeafFrame.boards(s, g).stream().filter(l -> l[3] > g.leafTop() + 1).count();
        assertEquals(2, up);
        List<Item> items = CutList.build(s);
        assertTrue(has(items, "Varčios viršus (lenktas)"));
    }

    @Test
    void laisvasDizainasSuKarkasu() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        s.setDesign(List.of(DesignElement.of(Kind.GLASS, Shape.RECT, 0, 1200, 300, 500)));
        s.setContour(new Outline(List.of(new Outline.Vertex(0, 0, 0), new Outline.Vertex(900, 0, 0),
                new Outline.Vertex(900, 2000, 0), new Outline.Vertex(450, 2300, 0), new Outline.Vertex(0, 2000, 0))));
        DoorGeometry g = DoorGeometry.of(s);
        assertTrue(LeafFrame.framed(s));
        assertFalse(LeafFrame.hasMid(s));
        Outline in = LeafFrame.inner(s, g);
        assertNotNull(in, "lentos seka laisvą kontūrą");
        assertEquals(5, in.size());
        List<Item> items = CutList.build(s);
        assertTrue(has(items, "Varčios šonas"));
        assertTrue(has(items, "Varčios viršus (lenktas)"));
        assertFalse(has(items, "Varčios vidurys"));
        assertFalse(has(items, "Varčia (plokštė)"));
        // Elementas prie pat varčios krašto – ne klaida
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
        // Vidurinė lenta
        s.setDesignMidRail(true);
        assertTrue(has(CutList.build(s), "Varčios vidurys"));
        assertEquals(2, LeafFrame.boards(s, g).stream().filter(l -> Math.abs(l[1] - l[3]) < 1e-9).count());
        // Įrašoma projekte
        Path f = dir.resolve("k.durys");
        ProjectFile.save(s, f);
        DoorSpec back = ProjectFile.load(f).spec();
        assertTrue(back.designFrame() && back.designMidRail());
        assertEquals(s, back);
        // Be karkaso – plokštė
        s.setDesignFrame(false);
        assertTrue(has(CutList.build(s), "Varčia (plokštė)"));
        assertNull(LeafFrame.inner(s, g));
    }

    @Test
    void senasFailasSuMontavimoTarpuIslaikoStaktosDydi() throws Exception {
        Path f = dir.resolve("senas.durys");
        DoorSpec s = new DoorSpec();
        ProjectFile.save(s, f);
        String txt = java.nio.file.Files.readString(f, java.nio.charset.StandardCharsets.UTF_8);
        txt = txt.replace("opening_w=900", "opening_w=900\nmount_gap=15").replace("opening_w=900.0", "opening_w=900.0\nmount_gap=15");
        java.nio.file.Files.writeString(f, txt, java.nio.charset.StandardCharsets.UTF_8);
        DoorGeometry g = DoorGeometry.of(ProjectFile.load(f).spec());
        assertEquals(870, g.frameW(), 1e-9);
        assertEquals(2065, g.frameH(), 1e-9);
    }
}
