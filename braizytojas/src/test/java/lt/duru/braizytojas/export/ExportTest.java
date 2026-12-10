package lt.duru.braizytojas.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.views.SheetLayout;

class ExportTest {

    /** Projektas su stakta 870 × 2065 (anga be montavimo tarpo). */
    static DoorSpec std() {
        DoorSpec s = new DoorSpec();
        s.set(lt.duru.braizytojas.model.Param.PROFILE, 30);
        s.set(lt.duru.braizytojas.model.Param.STOP_W, 15);
        s.set(lt.duru.braizytojas.model.Param.OPENING_W, 870);
        s.set(lt.duru.braizytojas.model.Param.OPENING_H, 2065);
        return s;
    }
    private static final float PT = 72f / 25.4f;

    @TempDir
    Path dir;

    @Test
    void pdfDuPuslapiaiTikruDydziu(@TempDir Path tmp) throws Exception {
        SheetLayout.Layout l = SheetLayout.build(std());
        Path f = tmp.resolve("brezinys.pdf");
        boolean unicode = PdfExporter.export(l.sheets(), "Bandymas", f);
        try (PDDocument doc = Loader.loadPDF(f.toFile())) {
            assertEquals(3, doc.getNumberOfPages());
            assertEquals(297 * PT, doc.getPage(0).getMediaBox().getWidth(), 0.5);
            assertEquals(210 * PT, doc.getPage(0).getMediaBox().getHeight(), 0.5);
            assertEquals(210 * PT, doc.getPage(1).getMediaBox().getWidth(), 0.5);
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains(unicode ? "DETALIŲ SĄRAŠAS" : "DETALIU SARASAS"), text);
            assertTrue(text.contains(unicode ? "FURNITŪROS IŠDĖSTYMAS" : "FURNITUROS ISDESTYMAS"), text);
            assertTrue(text.contains("2022"));
        }
    }

    @Test
    void pngLapoDydisPagalRaiska() {
        SheetLayout.Layout l = SheetLayout.build(std());
        BufferedImage img = SimpleExporters.render(l.drawing(), 100);
        assertEquals(Math.round(297 / 25.4 * 100), img.getWidth());
        assertEquals(Math.round(210 / 25.4 * 100), img.getHeight());
        // Lape turi būti juodų (nubraižytų) taškų
        boolean ink = false;
        for (int x = 0; x < img.getWidth() && !ink; x += 3) {
            for (int y = 0; y < img.getHeight() && !ink; y += 3) ink = (img.getRGB(x, y) & 0xFFFFFF) == 0;
        }
        assertTrue(ink);
    }

    @Test
    void dxfStrukturaSluoksniaiIrKoduote() throws Exception {
        String dxf = DxfExporter.build(std(), 20);
        String[] lines = dxf.split("\r\n");
        assertEquals(0, lines.length % 2);
        for (int i = 0; i < lines.length; i += 2) assertTrue(lines[i].trim().matches("-?\\d+"), "kodas: " + lines[i]);
        assertTrue(dxf.contains("$ACADVER\r\n1\r\nAC1009"));
        assertTrue(dxf.contains("$DWGCODEPAGE\r\n3\r\nANSI_1257"));
        assertTrue(dxf.contains("$LTSCALE\r\n40\r\n20"));
        assertTrue(dxf.endsWith("0\r\nEOF\r\n"));
        for (LineStyle s : LineStyle.values()) assertTrue(dxf.contains("LAYER\r\n2\r\n" + s.layer), s.layer);
        assertTrue(dxf.contains("\r\nARC\r\n"));
        // Ū (PJŪVIS) Windows-1257 lentelėje – 0xDB
        byte[] bytes = DxfExporter.encode(dxf);
        boolean found = false;
        for (byte b : bytes) found |= b == (byte) 0xDB;
        assertTrue(found);

        Path f = dir.resolve("b.dxf");
        DxfExporter.export(std(), 20, f);
        assertTrue(Arrays.equals(bytes, Files.readAllBytes(f)));
    }

    @Test
    void dxfVisasUzsakymasSuPjuviuBB() {
        lt.duru.braizytojas.model.Order o = lt.duru.braizytojas.model.Order.single(std());
        DoorSpec second = std();
        second.setLeafType(lt.duru.braizytojas.model.Options.LeafType.FALCINE);
        second.setThreshold(lt.duru.braizytojas.model.Options.Threshold.WOOD_REBATE);
        o.addPosition(new lt.duru.braizytojas.model.Order.Position("VD2", 3, second));
        List<lt.duru.braizytojas.drawing.Prim> prims = DxfExporter.prims(o, 20);
        List<String> texts = prims.stream().filter(p -> p instanceof lt.duru.braizytojas.drawing.Prim.Text)
                .map(p -> ((lt.duru.braizytojas.drawing.Prim.Text) p).text()).toList();
        assertEquals(2, texts.stream().filter("PJŪVIS B–B"::equals).count(), texts.toString());
        assertEquals(2, texts.stream().filter("PJŪVIS A–A"::equals).count());
        assertTrue(texts.stream().anyMatch(t -> t.startsWith("VD2 – 3 vnt.")), texts.toString());
        // Mazgų B ir C DXF faile nėra – nėra ir jų žymių
        assertTrue(texts.stream().noneMatch(t -> t.equals("C")), texts.toString());
        assertEquals(4, texts.stream().filter("B"::equals).count()); // tik pjūvio B–B žymės (2 pozicijos × 2)
    }

    @Test
    void pjuvisBBPerSkersiniusIrLaukus() {
        DoorSpec s = std();
        s.setConstruction(lt.duru.braizytojas.model.Options.Construction.REMINE);
        var g = lt.duru.braizytojas.model.DoorGeometry.of(s);
        double cx = g.frameW() / 2;
        List<double[]> f = lt.duru.braizytojas.views.VerticalSection.fields(s, g, cx);
        assertEquals(g.panels().size(), f.size());
        // Apatinis laukas prasideda virš apatinio skersinio, visi – filingai
        assertEquals(g.leafBottom() + s.get(lt.duru.braizytojas.model.Param.BOTTOM_RAIL), f.get(0)[0], 0.5);
        assertTrue(f.stream().allMatch(r -> r[2] == 0));
        s.setConstruction(lt.duru.braizytojas.model.Options.Construction.ISTIKLINTA);
        g = lt.duru.braizytojas.model.DoorGeometry.of(s);
        assertTrue(lt.duru.braizytojas.views.VerticalSection.fields(s, g, cx).stream().anyMatch(r -> r[2] == 1));
        s.setConstruction(lt.duru.braizytojas.model.Options.Construction.AKLINA);
        assertTrue(lt.duru.braizytojas.views.VerticalSection.fields(s, lt.duru.braizytojas.model.DoorGeometry.of(s), cx).isEmpty());
    }

    @Test
    void pjuvisBBVisiemsStaktuIrSlenksciuTipams() {
        for (lt.duru.braizytojas.model.Options.Threshold th : lt.duru.braizytojas.model.Options.Threshold.values()) {
            for (int type = 0; type < 3; type++) {
                DoorSpec s = std();
                s.setThreshold(th);
                if (type == 1) s.setLeafType(lt.duru.braizytojas.model.Options.LeafType.FALCINE);
                if (type == 2) s.setLeafType(lt.duru.braizytojas.model.Options.LeafType.STAKTOS_FALCAS);
                var b = lt.duru.braizytojas.views.VerticalSection.build(s, 20).bounds();
                // Nuo grindų (ir jų brūkšniuotės) iki sienos virš angos
                assertTrue(b.minY < 0 && b.maxY > s.get(lt.duru.braizytojas.model.Param.OPENING_H) + 250, th + " " + type);
            }
        }
    }

    @Test
    void dxfNekoduojamiSimboliaiPakeiciami() {
        // Lietuviškos raidės ir € yra Windows-1257 lentelėje, graikiška Ω – ne.
        assertEquals("Varčia € \\U+03A9", DxfExporter.text("Varčia € Ω"));
    }

    @Test
    void csvSkaiciuoklei() {
        String csv = SimpleExporters.csv(CutList.build(std()));
        assertTrue(csv.startsWith("﻿Poz.;Pavadinimas;Kiekis;"));
        List<String> rows = csv.lines().toList();
        assertEquals(19, rows.size());
        assertTrue(rows.get(1).startsWith("1;Staktos šonas (vyrių pusė);1;2047;120;45;Klijuota pušies mediena;\"Vyrių išdrožos: 2 vnt.; "
                + "Išlaida išfrezuota"), rows.get(1));
        assertTrue(rows.stream().anyMatch(r -> r.contains(";Vyriai – įsukami (cilindriniai);2;;;;Matinis nikelis;")));
    }
}
