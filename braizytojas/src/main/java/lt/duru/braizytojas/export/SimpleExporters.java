package lt.duru.braizytojas.export;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.imageio.ImageIO;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.util.Fmt;

/** PNG ir CSV eksportas. */
public final class SimpleExporters {
    private SimpleExporters() {
    }

    /** Lapo vaizdas PNG formatu nurodyta raiška. */
    public static BufferedImage render(Sheet sheet, int dpi) {
        double pxPerMm = dpi / 25.4;
        int w = (int) Math.round(sheet.width() * pxPerMm);
        int h = (int) Math.round(sheet.height() * pxPerMm);
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            SheetPainter.paint(g, sheet, pxPerMm, 0, 0, 1);
        } finally {
            g.dispose();
        }
        return img;
    }

    public static void png(Sheet sheet, int dpi, Path file) throws IOException {
        if (!ImageIO.write(render(sheet, dpi), "png", file.toFile())) throw new IOException("PNG rašymas nepalaikomas.");
    }

    /**
     * Detalių sąrašas CSV formatu skaičiuoklėms: kabliataškis kaip skirtukas, kablelis – dešimtainis
     * ženklas, UTF-8 su BOM (taip lietuviškas raides teisingai atpažįsta ir Excel).
     */
    public static String csv(List<Item> items) {
        StringBuilder b = new StringBuilder("\uFEFF");
        b.append("Poz.;Pavadinimas;Kiekis;Ilgis, mm;Plotis, mm;Storis, mm;Medžiaga;Pastaba\r\n");
        for (Item it : items) {
            b.append(it.pos()).append(';')
                    .append(cell(it.name())).append(';')
                    .append(it.qty()).append(';')
                    .append(it.hasSize() ? Fmt.mm(it.length()) : "").append(';')
                    .append(it.hasSize() ? Fmt.mm(it.width()) : "").append(';')
                    .append(it.hasSize() ? Fmt.mm(it.thickness()) : "").append(';')
                    .append(cell(it.material())).append(';')
                    .append(cell(it.note())).append("\r\n");
        }
        return b.toString();
    }

    public static void csv(List<Item> items, Path file) throws IOException {
        Files.writeString(file, csv(items), StandardCharsets.UTF_8);
    }

    /** Viso užsakymo detalių sąrašas su pozicijos stulpeliu; kiekiai padauginti iš durų kiekio. */
    public static String csv(Order o) {
        StringBuilder b = new StringBuilder("\uFEFF");
        b.append("Pozicija;Poz.;Pavadinimas;Kiekis;Ilgis, mm;Plotis, mm;Storis, mm;Medžiaga;Pastaba\r\n");
        for (Order.Position p : o.positions()) {
            for (Item it : CutList.build(p.spec())) {
                b.append(cell(o.number() + "-" + p.mark())).append(';')
                        .append(it.pos()).append(';')
                        .append(cell(it.name())).append(';')
                        .append(it.qty() * p.qty()).append(';')
                        .append(it.hasSize() ? Fmt.mm(it.length()) : "").append(';')
                        .append(it.hasSize() ? Fmt.mm(it.width()) : "").append(';')
                        .append(it.hasSize() ? Fmt.mm(it.thickness()) : "").append(';')
                        .append(cell(it.material())).append(';')
                        .append(cell(it.note())).append("\r\n");
            }
        }
        return b.toString();
    }

    public static void csv(Order o, Path file) throws IOException {
        Files.writeString(file, csv(o), StandardCharsets.UTF_8);
    }

    private static String cell(String v) {
        if (v == null) return "";
        if (v.contains(";") || v.contains("\"") || v.contains("\n")) return "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }
}
