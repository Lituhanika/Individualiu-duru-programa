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
            assertEquals(420 * PT, doc.getPage(0).getMediaBox().getWidth(), 0.5);
            assertEquals(297 * PT, doc.getPage(0).getMediaBox().getHeight(), 0.5);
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
        assertEquals(Math.round(420 / 25.4 * 100), img.getWidth());
        assertEquals(Math.round(297 / 25.4 * 100), img.getHeight());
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
