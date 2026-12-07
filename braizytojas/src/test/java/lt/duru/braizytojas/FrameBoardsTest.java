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
import lt.duru.braizytojas.model.InnerBoard;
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
        for (int i = 0; i < 4; i++) assertNotNull(e[i], "kraštas " + i);
        assertEquals(1, LeafFrame.innerEdges(s, g).size());
        // Vienas filingas – be vidurinės lentos
        s.set(Param.PANEL_COUNT, 1);
        assertEquals(4, LeafFrame.boards(s, g).size());
        assertTrue(LeafFrame.innerEdges(s, DoorGeometry.of(s)).isEmpty());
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
        // Vidinė horizontali lenta
        s.setInnerBoards(List.of(new InnerBoard(false, 1000, 100)));
        assertTrue(has(CutList.build(s), "Varčios vidinis skersinis"));
        assertEquals(2, LeafFrame.boards(s, g).stream().filter(l -> Math.abs(l[1] - l[3]) < 1e-9).count());
        // Įrašoma projekte
        Path f = dir.resolve("k.durys");
        ProjectFile.save(s, f);
        DoorSpec back = ProjectFile.load(f).spec();
        assertTrue(back.designFrame());
        assertEquals(s.innerBoards(), back.innerBoards());
        assertEquals(s, back);
        // Be karkaso – plokštė
        s.setDesignFrame(false);
        assertTrue(has(CutList.build(s), "Varčia (plokštė)"));
        assertNull(LeafFrame.inner(s, g));
    }

    @Test
    void keliosVidinesLentosIrNusileidimas() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        // Dvi horizontalios ir viena vertikali lenta per visą aukštį
        s.setInnerBoards(List.of(new InnerBoard(false, 800, 100), new InnerBoard(false, 1500, 100),
                new InnerBoard(true, 417, 80)));
        DoorGeometry g = DoorGeometry.of(s);
        // Laukai: 3 aukštai × 2 pusės
        assertEquals(6, LeafFrame.cells(s, g).size());
        List<Item> items = CutList.build(s);
        assertEquals(2, items.stream().filter(i -> i.name().equals("Varčios vidinis skersinis")).count());
        // Vertikali lenta padalinta horizontaliųjų į 3 dalis
        List<Item> parts = items.stream().filter(i -> i.name().equals("Varčios vidinė statinė lenta")).toList();
        assertEquals(3, parts.size());
        double tenon = 2 * s.get(Param.TENON);
        double inside = g.leafTop() - s.get(Param.TOP_RAIL) - (g.leafBottom() + s.get(Param.BOTTOM_RAIL)) - 200;
        assertEquals(inside + 3 * tenon, parts.stream().mapToDouble(Item::length).sum(), 1.5);
        // Nusileidimas: kiekviename stačiakampiame lauke 4 juostos kraštinės + 4 kampų linijos
        assertEquals(6 * 8, LeafFrame.bevel(s, g).size());
        s.set(Param.BOARD_BEVEL, 0);
        assertTrue(LeafFrame.bevel(s, g).isEmpty());
        // Rėminė varčia: du filingai – du laukai su nusileidimu
        DoorSpec r = new DoorSpec();
        assertEquals(2, LeafFrame.cells(r, DoorGeometry.of(r)).size());
        assertEquals(16, LeafFrame.bevel(r, DoorGeometry.of(r)).size());
    }

    @Test
    void nuozulnumasAtskiromsLentoms() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        DoorGeometry g = DoorGeometry.of(s);
        // Vienas stačiakampis laukas: 4 juostos + 4 kampai
        assertEquals(8, LeafFrame.bevel(s, g).size());
        // Statramsčiai be nuožulnumo – lieka viršaus ir apačios juostos, be kampų linijų
        s.setBoardBevel(lt.duru.braizytojas.model.FrameBoard.STILES, false);
        List<double[]> l = LeafFrame.bevel(s, g);
        assertEquals(2, l.size());
        for (double[] q : l) assertEquals(q[1], q[3], 1e-6); // tik horizontalios
        // Vidinė lenta be nuožulnumo: prie jos juostos nėra
        s.setBoardBevel(lt.duru.braizytojas.model.FrameBoard.STILES, true);
        s.setInnerBoards(List.of(new InnerBoard(false, 1000, 100, false)));
        // 2 laukai: kiekviename 3 juostos (be lentos pusės) + 2 kampai
        assertEquals(10, LeafFrame.bevel(s, g).size());
        // Įrašoma projekte
        s.setBoardBevel(lt.duru.braizytojas.model.FrameBoard.TOP, false);
        Path f = dir.resolve("n.durys");
        ProjectFile.save(s, f);
        DoorSpec back = ProjectFile.load(f).spec();
        assertEquals(s.flatBoards(), back.flatBoards());
        assertFalse(back.innerBoards().get(0).bevel());
        assertEquals(s, back);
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
    @Test
    void laukasBeNuozulnumo() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        s.setInnerBoards(List.of(new InnerBoard(true, 417, 100)));
        DoorGeometry g = DoorGeometry.of(s);
        List<List<double[]>> cs = LeafFrame.cells(s, g);
        assertEquals(2, cs.size());
        int all = LeafFrame.bevel(s, g).size();
        // Kairysis laukas be nuožulnumo: jo linijos dingsta, dešiniojo – lieka
        s.setFlatCells(List.of(new double[] {0.2, 0.5}));
        int left = LeafFrame.bevel(s, g).size();
        assertTrue(left > 0 && left < all, left + " / " + all);
        assertEquals(all - left, left, "abu laukai vienodi – dingsta pusė linijų");
        // Lentos nuožulnumas lieka dešiniajame lauke
        assertTrue(s.innerBoards().get(0).bevel());
        // Įrašoma faile
        Path f = dir.resolve("laukas.durys");
        ProjectFile.save(s, f);
        DoorSpec r = ProjectFile.load(f).spec();
        assertEquals(s.flatCellsCode(), r.flatCellsCode());
        assertEquals(left, LeafFrame.bevel(r, DoorGeometry.of(r)).size());
        assertEquals(s, r);
        assertFalse(s.equals(new DoorSpec()));
    }
}
