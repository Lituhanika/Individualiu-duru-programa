package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;

import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.export.SvgExporter;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DesignVariant;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Outline;
import lt.duru.braizytojas.views.SheetLayout;

/** Dizaino variantai projekte ir SVG eksportas. */
class VariantsSvgTest {
    @TempDir
    Path dir;

    @Test
    void variantaiIrasomiIrIkeliami() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(DesignElement.of(Kind.GLASS, Shape.RECT, 200, 1200, 400, 500)));
        DesignVariant a = DesignVariant.of("Su stiklu", s);
        s.setDesign(List.of(new DesignElement(Kind.PANEL, Shape.ARCH, 150, 300, 500, 700, 0, 200, 8, 4),
                DesignElement.polygon(Kind.GLASS, List.of(new double[] {300, 1300}, new double[] {500, 1300},
                        new double[] {400, 1500}), DesignElement.Attrs.DEFAULT)));
        s.setContour(Outline.rect(900, 2080));
        DesignVariant b = DesignVariant.of("Filingas; arka", s);
        s.setVariants(List.of(a, b));
        Path file = dir.resolve("v.durys");
        ProjectFile.save(s, file);
        DoorSpec back = ProjectFile.load(file).spec();
        assertEquals(s.variants(), back.variants());
        assertEquals(s, back);
        // Įkėlus variantą – jo dizainas
        a.applyTo(back);
        assertEquals(a.design(), back.design());
        assertEquals(null, back.contour());
        // Kopija apima variantus
        assertEquals(2, s.copy().variants().size());
    }

    @Test
    void variantasSuLentomisIrNuozulnumu() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        s.setInnerBoards(List.of(new lt.duru.braizytojas.model.InnerBoard(false, 1000, 100),
                new lt.duru.braizytojas.model.InnerBoard(true, 400, 80, false)));
        s.setBoardBevel(lt.duru.braizytojas.model.FrameBoard.STILES, false);
        s.set(lt.duru.braizytojas.model.Param.BOARD_BEVEL, 20);
        s.set(lt.duru.braizytojas.model.Param.STILE_W, 140);
        s.setDesign(List.of(DesignElement.of(Kind.GLASS, Shape.RECT, 200, 1200, 400, 500)));
        DesignVariant v = DesignVariant.of("Su lentomis", s);
        // Projektas pakeičiamas: be lentų, kitas nuožulnumas
        s.setInnerBoards(List.of());
        s.setBoardBevel(lt.duru.braizytojas.model.FrameBoard.STILES, true);
        s.set(lt.duru.braizytojas.model.Param.BOARD_BEVEL, 30);
        s.set(lt.duru.braizytojas.model.Param.STILE_W, 120);
        s.setVariants(List.of(v));
        Path file = dir.resolve("l.durys");
        ProjectFile.save(s, file);
        DoorSpec back = ProjectFile.load(file).spec();
        assertEquals(s.variants(), back.variants());
        back.variants().get(0).applyTo(back);
        assertEquals(2, back.innerBoards().size());
        assertEquals(false, back.innerBoards().get(1).bevel());
        assertEquals(false, back.boardBevel(lt.duru.braizytojas.model.FrameBoard.STILES));
        assertEquals(20, back.get(lt.duru.braizytojas.model.Param.BOARD_BEVEL), 1e-9);
        assertEquals(140, back.get(lt.duru.braizytojas.model.Param.STILE_W), 1e-9);
        // Senas variantas (be lentų) dabartinių lentų nekeičia
        DesignVariant old = new DesignVariant("Senas", Construction.DIZAINAS, null, List.of());
        old.applyTo(back);
        assertEquals(2, back.innerBoards().size());
    }

    @Test
    void svgLapas() throws Exception {
        DoorSpec s = new DoorSpec();
        s.set(lt.duru.braizytojas.model.Param.ARCH_RISE, 300);
        Sheet sheet = SheetLayout.build(s).drawing();
        String svg = SvgExporter.svg(sheet);
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        Document doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        assertEquals("svg", doc.getDocumentElement().getNodeName());
        assertEquals(sheet.width() + "mm", doc.getDocumentElement().getAttribute("width").replace("mm", ".0mm").replace(".0.0", ".0"));
        long lines = sheet.prims().stream().filter(p -> p instanceof Prim.Line).count();
        assertEquals(lines, doc.getElementsByTagName("line").getLength());
        long texts = sheet.prims().stream().filter(p -> p instanceof Prim.Text).count();
        assertEquals(texts, doc.getElementsByTagName("text").getLength());
        assertTrue(doc.getElementsByTagName("path").getLength() > 0, "arkos lankai");
        assertTrue(svg.contains("stroke-dasharray"), "brūkšninės linijos");
    }
}
