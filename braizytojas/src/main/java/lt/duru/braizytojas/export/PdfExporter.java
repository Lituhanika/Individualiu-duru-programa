package lt.duru.braizytojas.export;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.util.Matrix;

import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;

/**
 * Vektorinis PDF eksportas: kiekvienas lapas – atskiras PDF puslapis tikru dydžiu (A3, A4), todėl
 * atspausdinus 100 % masteliu brėžinio mastelis išlieka. Lietuviškoms raidėms įterpiamas sistemos
 * TrueType šriftas (Arial arba DejaVu Sans); jei jo nėra – naudojamas Helvetica be diakritikos.
 */
public final class PdfExporter {
    private static final float PT_PER_MM = 72f / 25.4f;
    private static final String[] REGULAR = {
        "C:/Windows/Fonts/arial.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/dejavu/DejaVuSans.ttf",
        "/System/Library/Fonts/Supplemental/Arial.ttf",
        "/Library/Fonts/Arial.ttf",
    };
    private static final String[] BOLD = {
        "C:/Windows/Fonts/arialbd.ttf",
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/dejavu/DejaVuSans-Bold.ttf",
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
        "/Library/Fonts/Arial Bold.ttf",
    };

    private PdfExporter() {
    }

    /** Eksportuoja lapus į PDF; grąžina {@code false}, jei teko naudoti šriftą be lietuviškų raidžių. */
    public static boolean export(List<Sheet> sheets, String title, Path file) throws IOException {
        try (PDDocument doc = new PDDocument()) {
            PDFont regular = load(doc, REGULAR);
            PDFont bold = load(doc, BOLD);
            boolean unicode = regular != null;
            if (regular == null) regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            if (bold == null) bold = unicode ? regular : new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            java.util.Map<byte[], org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject> images = new java.util.IdentityHashMap<>();
            for (Sheet sheet : sheets) {
                PDPage page = new PDPage(new PDRectangle((float) sheet.width() * PT_PER_MM, (float) sheet.height() * PT_PER_MM));
                doc.addPage(page);
                try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                    cs.setLineCapStyle(1);
                    cs.setLineJoinStyle(1);
                    for (Prim p : sheet.prims()) {
                        if (p instanceof Prim.Image im) {
                            // Tas pats paveikslėlis dokumente įrašomas vieną kartą
                            org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject x = images.get(im.png());
                            if (x == null) {
                                x = org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject.createFromByteArray(doc, im.png(), "logotipas");
                                images.put(im.png(), x);
                            }
                            cs.drawImage(x, pt(im.x()), pt(im.y()), pt(im.w()), pt(im.h()));
                            continue;
                        }
                        draw(cs, p, regular, bold, unicode);
                    }
                }
            }
            var info = doc.getDocumentInformation();
            info.setTitle(title);
            info.setCreator("Durų braižytojo darbo vieta");
            doc.save(file.toFile());
            return unicode;
        }
    }

    private static PDFont load(PDDocument doc, String[] candidates) {
        for (String path : candidates) {
            File f = new File(path);
            if (f.isFile()) {
                try {
                    return PDType0Font.load(doc, f);
                } catch (IOException ignored) {
                    // bandomas kitas šriftas
                }
            }
        }
        return null;
    }

    private static void stroke(PDPageContentStream cs, LineStyle s) throws IOException {
        cs.setLineWidth((float) s.width * PT_PER_MM);
        float[] dash = s.dash();
        if (dash == null) {
            cs.setLineDashPattern(new float[0], 0);
        } else {
            for (int i = 0; i < dash.length; i++) dash[i] *= PT_PER_MM;
            cs.setLineDashPattern(dash, 0);
        }
    }

    private static float pt(double mm) {
        return (float) (mm * PT_PER_MM);
    }

    private static void draw(PDPageContentStream cs, Prim p, PDFont regular, PDFont bold, boolean unicode) throws IOException {
        if (p instanceof Prim.Fill f) {
            cs.addRect(pt(f.x()), pt(f.y()), pt(f.w()), pt(f.h()));
            cs.fill();
        } else if (p instanceof Prim.Line l) {
            stroke(cs, l.style());
            cs.moveTo(pt(l.x1()), pt(l.y1()));
            cs.lineTo(pt(l.x2()), pt(l.y2()));
            cs.stroke();
        } else if (p instanceof Prim.Circle c) {
            stroke(cs, c.style());
            float k = 0.5523f * pt(c.r());
            float x = pt(c.cx()), y = pt(c.cy()), r = pt(c.r());
            cs.moveTo(x + r, y);
            cs.curveTo(x + r, y + k, x + k, y + r, x, y + r);
            cs.curveTo(x - k, y + r, x - r, y + k, x - r, y);
            cs.curveTo(x - r, y - k, x - k, y - r, x, y - r);
            cs.curveTo(x + k, y - r, x + r, y - k, x + r, y);
            cs.closeAndStroke();
        } else if (p instanceof Prim.Arc a) {
            stroke(cs, a.style());
            int n = Math.max(8, (int) Math.ceil(a.sweep() / 3));
            for (int i = 0; i <= n; i++) {
                double ang = Math.toRadians(a.startDeg() + a.sweep() * i / n);
                float x = pt(a.cx() + a.r() * Math.cos(ang));
                float y = pt(a.cy() + a.r() * Math.sin(ang));
                if (i == 0) cs.moveTo(x, y);
                else cs.lineTo(x, y);
            }
            cs.stroke();
        } else if (p instanceof Prim.Text t) {
            PDFont font = t.bold() ? bold : regular;
            String text = unicode ? t.text() : ascii(t.text());
            float size = (float) (t.height() / SheetPainter.CAP_RATIO) * PT_PER_MM;
            float width = font.getStringWidth(text) / 1000f * size;
            float shift = switch (t.align()) {
                case LEFT -> 0f;
                case CENTER -> -width / 2;
                case RIGHT -> -width;
                };
            double rad = Math.toRadians(t.rotDeg());
            float x = pt(t.x()) + (float) (shift * Math.cos(rad));
            float y = pt(t.y()) + (float) (shift * Math.sin(rad));
            cs.beginText();
            cs.setFont(font, size);
            cs.setTextMatrix(Matrix.getRotateInstance(rad, x, y));
            cs.showText(text);
            cs.endText();
        }
    }

    /** Diakritikos pašalinimas, kai nėra Unicode šrifto (Ą → A, ž → z). */
    static String ascii(String s) {
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replace('–', '-').replace('×', 'x').replace('„', '"').replace('“', '"').replace('°', 'o')
                .replace('…', '.');
    }
}
