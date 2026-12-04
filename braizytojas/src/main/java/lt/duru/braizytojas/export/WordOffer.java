package lt.duru.braizytojas.export;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.OfferDoors;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.price.Pricing.PositionPrice;
import lt.duru.braizytojas.price.Pricing.Result;
import lt.duru.braizytojas.util.Fmt;
import lt.duru.braizytojas.views.OrderSheets;
import lt.duru.braizytojas.views.PriceSheets;

/**
 * Komercinis pasiūlymas Word dokumentu (.docx), kurį galima toliau taisyti: tas pats turinys kaip PDF pasiūlyme –
 * logotipas su sertifikatais, šūkis, QR kodas, data, braižęs asmuo, numeris, įmonės pristatymas, pozicijų lentelė su
 * durų eskizais, sumos ir sąlygos; lapo apačioje – svetainės ir puslapių numeriai. Failas kuriamas be papildomų
 * bibliotekų (Office Open XML – ZIP archyvas su XML dalimis).
 */
public final class WordOffer {
    /** Teksto plotis (A4 be paraščių), twips. */
    private static final int TEXT_W = 9922;
    private static final long EMU_MM = 36000;

    private final List<byte[]> images = new ArrayList<>();
    private final StringBuilder body = new StringBuilder();

    private WordOffer() {
    }

    public static void export(Order o, Path file) throws IOException {
        Files.write(file, build(o));
    }

    /** Pasiūlymo .docx failo turinys. */
    public static byte[] build(Order o) throws IOException {
        WordOffer w = new WordOffer();
        w.content(o);
        return w.zip();
    }

    // ---------- Turinys ----------

    private void content(Order o) throws IOException {
        Result r = Pricing.build(o);

        // Viršus: logotipas ir sertifikatai | šūkis | QR
        StringBuilder c1 = new StringBuilder(), c2 = new StringBuilder(), c3 = new StringBuilder();
        if (PriceSheets.LOGO != null) {
            c1.append(p(image(PriceSheets.LOGO, PriceSheets.LOGO_H * PriceSheets.LOGO_RATIO, PriceSheets.LOGO_H), null, 60));
        }
        if (PriceSheets.CERTS != null) {
            c1.append(p(image(PriceSheets.CERTS, PriceSheets.CERTS_H * PriceSheets.CERTS_RATIO, PriceSheets.CERTS_H), null, 0));
        }
        for (int i = 0; i < PriceSheets.SLOGAN.length; i++) {
            String l = PriceSheets.SLOGAN[i];
            String runs;
            int k = l.indexOf("30 metų");
            if (k >= 0) {
                runs = run(l.substring(0, k), false, true, 22) + run("30 metų", true, true, 22)
                        + run(l.substring(k + 7), false, true, 22);
            } else {
                runs = run(l, false, true, 22);
            }
            c2.append(p(runs, null, 0));
        }
        if (PriceSheets.QR != null) c3.append(p(image(PriceSheets.QR, PriceSheets.QR_H, PriceSheets.QR_H), "right", 0));
        else c3.append(p("", null, 0));
        int[] hw = {3700, 4400, TEXT_W - 8100};
        body.append(table(hw, false, List.<String[]>of(new String[] {c1.toString(), c2.toString(), c3.toString()}), false));

        // Data, braižęs, numeris
        body.append(p("", null, 0));
        body.append(p(run(PriceSheets.date(o).replace('-', ' '), false, false, 22), null, 0));
        String drafter = PriceSheets.info(o, Info.DRAFTER);
        if (!drafter.isBlank()) body.append(p(run(drafter, false, false, 22), null, 0));
        body.append(p(run("Pasiūlymo nr. " + o.number(), false, false, 22), null, 120));
        body.append(p(run("KOMERCINIS PASIŪLYMAS", true, false, 32), "center", 160));

        // Įmonės pristatymas (kursyvu, svarbiausi žodžiai – paryškinti)
        body.append(p(intro(PriceSheets.INTRO), "both", 160));

        String client = PriceSheets.info(o, Info.CLIENT), project = PriceSheets.info(o, Info.PROJECT);
        if (!client.isBlank()) body.append(p(run("Užsakovas: " + client, false, false, 20), null, 0));
        if (!project.isBlank()) body.append(p(run("Objektas: " + project, false, false, 20), null, 0));
        body.append(p(run("Siūlome pagaminti individualias duris pagal pateiktus matmenis:", false, false, 20), null, 80));

        // Pozicijų lentelė
        int[] cw = {600, 5300, 1000, 1500, TEXT_W - 8400};
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {cell("Nr.", true, null), cell("Pozicija ir aprašymas", true, null), cell("Kiekis", true, "right"),
            cell("Kaina be PVM", true, "right"), cell("Suma be PVM", true, "right")});
        int n = 0;
        boolean beside = o.offerDoors() == OfferDoors.BESIDE;
        for (PositionPrice pp : r.positions()) {
            Position pos = pp.position();
            String desc = cell(pos.mark() + " – " + Pricing.describe(pos), false, null);
            if (beside) desc = p(image(sketch(pos), 40, 60), null, 40) + desc;
            rows.add(new String[] {cell(String.valueOf(++n), false, null), desc, cell(pp.qty() + " vnt.", false, "right"),
                cell(Fmt.eur(pp.unitPrice()), false, "right"), cell(Fmt.eur(pp.price()), false, "right")});
        }
        if (r.install() > 0) {
            rows.add(new String[] {cell(String.valueOf(++n), false, null), cell("Montavimas objekte", false, null),
                cell(o.totalQty() + " vnt.", false, "right"), cell(Fmt.eur(o.price(PriceItem.INSTALL)), false, "right"),
                cell(Fmt.eur(r.install()), false, "right")});
        }
        if (r.delivery() > 0) {
            rows.add(new String[] {cell(String.valueOf(++n), false, null), cell("Pristatymas", false, null), cell("1", false, "right"),
                cell(Fmt.eur(r.delivery()), false, "right"), cell(Fmt.eur(r.delivery()), false, "right")});
        }
        body.append(table(cw, true, rows, true));

        // Sumos dešinėje
        body.append(p("", null, 0));
        List<String[]> tot = new ArrayList<>();
        tot.add(total("Suma be PVM:", Fmt.eur(r.subtotal()), false));
        if (r.discount() > 0) {
            tot.add(total("Nuolaida " + Fmt.num(o.price(PriceItem.DISCOUNT)) + " %:", "−" + Fmt.eur(r.discount()), false));
            tot.add(total("Suma be PVM po nuolaidos:", Fmt.eur(r.net()), false));
        }
        tot.add(total("PVM " + Fmt.num(o.price(PriceItem.VAT)) + " %:", Fmt.eur(r.vat()), false));
        tot.add(total("IŠ VISO SU PVM:", Fmt.eur(r.total()), true));
        body.append(table(new int[] {TEXT_W - 2000, 2000}, false, tot, false));

        // Sąlygos
        body.append(p("", null, 120));
        StringBuilder incl = new StringBuilder("Į kainą įskaičiuota: durų gamyba, apdaila, furnitūra");
        if (r.install() > 0) incl.append(", montavimas");
        if (r.delivery() > 0) incl.append(", pristatymas");
        body.append(p(run(incl + ".", false, false, 20), null, 40));
        if (!o.deadline().isBlank()) body.append(p(run("Pagaminimo terminas: " + o.deadline() + ".", false, false, 20), null, 40));
        body.append(p(run("Pasiūlymas galioja " + Fmt.mm(o.price(PriceItem.VALID_DAYS))
                + " d. nuo pateikimo dienos. Kainos nurodytos eurais.", false, false, 20), null, 240));
        body.append(p(run("Pasiūlymą parengė: ______________________________", false, false, 20), null, 0));

        // Durų eskizai po pasiūlymo – naujame lape, po 3 eilutėje
        if (o.offerDoors() == OfferDoors.AFTER) {
            body.append("<w:p><w:r><w:br w:type=\"page\"/></w:r></w:p>");
            body.append(p(run("Durų eskizai", true, false, 28), null, 40));
            body.append(p(run("Vaizdas iš varstymo pusės; matmenys – mm.", false, false, 18), null, 120));
            List<String[]> grid = new ArrayList<>();
            String[] row = null;
            int col = 0;
            for (PositionPrice pp : r.positions()) {
                Position pos = pp.position();
                if (col == 0) row = new String[] {p("", null, 0), p("", null, 0), p("", null, 0)};
                row[col] = p(run(pos.mark() + "   " + pos.qty() + " vnt.", true, false, 20), "center", 0)
                        + p(run("Anga " + Fmt.mm(pos.spec().get(Param.OPENING_W)) + " × " + Fmt.mm(pos.spec().get(Param.OPENING_H))
                                + " mm", false, false, 18), "center", 60)
                        + p(image(sketch(pos), 50, 75), "center", 160);
                if (++col == 3) {
                    grid.add(row);
                    col = 0;
                }
            }
            if (col > 0) grid.add(row);
            int third = TEXT_W / 3;
            body.append(table(new int[] {third, third, TEXT_W - 2 * third}, false, grid, false));
        }
    }

    /** Įmonės pristatymas: kursyvas, svarbiausios frazės – paryškintos (kaip įmonės pasiūlymo šablone). */
    private static String intro(String text) {
        String[] bold = {"UAB „P. Varkojis ir Ko“", "CE atitikties ženklu", "KTU ASI", "Norvegijos NDVK sertifikatai",
            "FSC sertifikatą", "„Stipriausi Lietuvoje“"};
        StringBuilder out = new StringBuilder();
        String rest = text;
        while (!rest.isEmpty()) {
            int best = -1;
            String hit = null;
            for (String b : bold) {
                int k = rest.indexOf(b);
                if (k >= 0 && (best < 0 || k < best)) {
                    best = k;
                    hit = b;
                }
            }
            if (hit == null) {
                out.append(run(rest, false, true, 22));
                break;
            }
            if (best > 0) out.append(run(rest.substring(0, best), false, true, 22));
            out.append(run(hit, true, false, 22));
            rest = rest.substring(best + hit.length());
        }
        return out.toString();
    }

    private static String[] total(String label, String value, boolean strong) {
        int sz = strong ? 24 : 20;
        return new String[] {p(run(label, strong, false, sz), "right", 0), p(run(value, strong, false, sz), "right", 0)};
    }

    /** Durų eskizas (vaizdas iš varstymo pusės su matmenimis) PNG paveikslu. */
    private static byte[] sketch(Position pos) throws IOException {
        Drawing d = new Drawing(1);
        for (Prim pr : OrderSheets.fitSketch(pos.spec(), 2, 42, 62, 2)) d.add(pr);
        BufferedImage img = SimpleExporters.render(new Sheet("", 44, 64, d.prims()), 300);
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        ImageIO.write(img, "png", b);
        return b.toByteArray();
    }

    // ---------- WordprocessingML ----------

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** Teksto atkarpa; {@code size} – pusės punkto vienetais. */
    private static String run(String t, boolean bold, boolean italic, int size) {
        if (t.isEmpty()) return "";
        return "<w:r><w:rPr>" + (bold ? "<w:b/>" : "") + (italic ? "<w:i/>" : "") + "<w:sz w:val=\"" + size + "\"/></w:rPr>"
                + "<w:t xml:space=\"preserve\">" + esc(t) + "</w:t></w:r>";
    }

    /** Pastraipa; {@code align} – left / center / right / both; {@code after} – tarpas po ja, twips. */
    private static String p(String runs, String align, int after) {
        return "<w:p><w:pPr><w:spacing w:before=\"0\" w:after=\"" + after + "\"/>"
                + (align != null ? "<w:jc w:val=\"" + align + "\"/>" : "") + "</w:pPr>" + runs + "</w:p>";
    }

    private static String cell(String t, boolean bold, String align) {
        return p(run(t, bold, false, 18), align, 0);
    }

    /** Lentelė; kiekvienas langelis – paruoštos pastraipos. {@code header} – pirma eilutė kartojama naujame lape. */
    private static String table(int[] widths, boolean borders, List<String[]> rows, boolean header) {
        StringBuilder t = new StringBuilder("<w:tbl><w:tblPr><w:tblW w:w=\"" + sum(widths) + "\" w:type=\"dxa\"/>");
        String b = borders ? "single\" w:sz=\"6\" w:space=\"0\" w:color=\"000000" : "nil";
        t.append("<w:tblBorders>");
        for (String side : new String[] {"top", "left", "bottom", "right", "insideH", "insideV"}) {
            t.append("<w:").append(side).append(" w:val=\"").append(b).append("\"/>");
        }
        t.append("</w:tblBorders><w:tblLayout w:type=\"fixed\"/><w:tblCellMar><w:left w:w=\"80\" w:type=\"dxa\"/>"
                + "<w:right w:w=\"80\" w:type=\"dxa\"/></w:tblCellMar></w:tblPr><w:tblGrid>");
        for (int w : widths) t.append("<w:gridCol w:w=\"").append(w).append("\"/>");
        t.append("</w:tblGrid>");
        for (int i = 0; i < rows.size(); i++) {
            t.append("<w:tr><w:trPr><w:cantSplit/>").append(header && i == 0 ? "<w:tblHeader/>" : "").append("</w:trPr>");
            String[] r = rows.get(i);
            for (int c = 0; c < widths.length; c++) {
                t.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(widths[c]).append("\" w:type=\"dxa\"/>")
                        .append(header && i == 0 ? "<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"E8ECEF\"/>" : "")
                        .append("</w:tcPr>").append(c < r.length && !r[c].isEmpty() ? r[c] : "<w:p/>").append("</w:tc>");
            }
            t.append("</w:tr>");
        }
        return t.append("</w:tbl>").toString();
    }

    private static int sum(int[] a) {
        int s = 0;
        for (int v : a) s += v;
        return s;
    }

    /** Įterptas paveikslas ({@code w × h} mm). */
    private String image(byte[] png, double wMm, double hMm) {
        images.add(png);
        int id = images.size();
        long cx = Math.round(wMm * EMU_MM), cy = Math.round(hMm * EMU_MM);
        return "<w:r><w:drawing><wp:inline distT=\"0\" distB=\"0\" distL=\"0\" distR=\"0\"><wp:extent cx=\"" + cx + "\" cy=\"" + cy
                + "\"/><wp:docPr id=\"" + id + "\" name=\"Paveikslas " + id + "\"/>"
                + "<a:graphic xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\">"
                + "<a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">"
                + "<pic:pic xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">"
                + "<pic:nvPicPr><pic:cNvPr id=\"" + id + "\" name=\"image" + id + ".png\"/><pic:cNvPicPr/></pic:nvPicPr>"
                + "<pic:blipFill><a:blip r:embed=\"rIdImg" + id + "\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>"
                + "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></a:xfrm>"
                + "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic>"
                + "</wp:inline></w:drawing></w:r>";
    }

    // ---------- Paketas ----------

    private static final String NS = "xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\" "
            + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\" "
            + "xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\"";

    private byte[] zip() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            put(z, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Default Extension=\"png\" ContentType=\"image/png\"/>"
                    + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                    + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
                    + "<Override PartName=\"/word/footer1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml\"/>"
                    + "<Override PartName=\"/docProps/core.xml\" ContentType=\"application/vnd.openxmlformats-package.core-properties+xml\"/>"
                    + "</Types>");
            put(z, "_rels/.rels", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties\" Target=\"docProps/core.xml\"/>"
                    + "</Relationships>");
            put(z, "docProps/core.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<cp:coreProperties xmlns:cp=\"http://schemas.openxmlformats.org/package/2006/metadata/core-properties\" "
                    + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><dc:title>Komercinis pasiūlymas</dc:title>"
                    + "<dc:creator>Durų braižytojas</dc:creator></cp:coreProperties>");
            StringBuilder rels = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rIdStyles\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
                    + "<Relationship Id=\"rIdFooter\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer\" Target=\"footer1.xml\"/>");
            for (int i = 1; i <= images.size(); i++) {
                rels.append("<Relationship Id=\"rIdImg").append(i)
                        .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/image\" Target=\"media/image")
                        .append(i).append(".png\"/>");
            }
            put(z, "word/_rels/document.xml.rels", rels.append("</Relationships>").toString());
            put(z, "word/styles.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:docDefaults>"
                    + "<w:rPrDefault><w:rPr><w:rFonts w:ascii=\"Times New Roman\" w:hAnsi=\"Times New Roman\" w:cs=\"Times New Roman\"/>"
                    + "<w:sz w:val=\"22\"/><w:lang w:val=\"lt-LT\"/></w:rPr></w:rPrDefault>"
                    + "<w:pPrDefault><w:pPr><w:spacing w:after=\"0\" w:line=\"240\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault>"
                    + "</w:docDefaults><w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>"
                    + "</w:styles>");
            put(z, "word/footer1.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:ftr " + NS + ">"
                    + "<w:p><w:pPr><w:tabs><w:tab w:val=\"right\" w:pos=\"" + TEXT_W + "\"/></w:tabs></w:pPr>"
                    + run(PriceSheets.FOOTER[0], false, false, 18) + "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:tab/><w:t xml:space=\"preserve\">Lapas </w:t></w:r>"
                    + field("PAGE") + run(" / ", false, false, 18) + field("NUMPAGES") + "</w:p>"
                    + p(run(PriceSheets.FOOTER[1], false, false, 18), null, 0) + "</w:ftr>");
            put(z, "word/document.xml", "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><w:document " + NS + "><w:body>"
                    + body + "<w:sectPr><w:footerReference w:type=\"default\" r:id=\"rIdFooter\"/>"
                    + "<w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"850\" w:right=\"850\" w:bottom=\"1134\" w:left=\"1134\" "
                    + "w:header=\"425\" w:footer=\"425\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>");
            for (int i = 1; i <= images.size(); i++) {
                z.putNextEntry(new ZipEntry("word/media/image" + i + ".png"));
                z.write(images.get(i - 1));
                z.closeEntry();
            }
        }
        return out.toByteArray();
    }

    private static String field(String code) {
        return "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:fldChar w:fldCharType=\"begin\"/></w:r>"
                + "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:instrText xml:space=\"preserve\"> " + code + " </w:instrText></w:r>"
                + "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:fldChar w:fldCharType=\"separate\"/></w:r>"
                + "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:t>1</w:t></w:r>"
                + "<w:r><w:rPr><w:sz w:val=\"18\"/></w:rPr><w:fldChar w:fldCharType=\"end\"/></w:r>";
    }

    private static void put(ZipOutputStream z, String name, String xml) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(xml.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }
}
