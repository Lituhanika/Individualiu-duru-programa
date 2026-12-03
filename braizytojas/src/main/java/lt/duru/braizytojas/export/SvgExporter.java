package lt.duru.braizytojas.export;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;

import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;

/**
 * Lapas kaip SVG vektorinis paveikslas: matmenys milimetrais (1 vienetas = 1 mm popieriuje), linijų storiai ir
 * brūkšniai – kaip spausdinant. Tinka maketavimo programoms ir svetainėms; atidaromas naršyklėje.
 */
public final class SvgExporter {
    private SvgExporter() {
    }

    public static String svg(Sheet sheet) {
        double h = sheet.height();
        StringBuilder b = new StringBuilder(64 * sheet.prims().size() + 512);
        b.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        b.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(n(sheet.width())).append("mm\" height=\"")
                .append(n(h)).append("mm\" viewBox=\"0 0 ").append(n(sheet.width())).append(' ').append(n(h)).append("\">\n");
        b.append("<title>").append(xml(sheet.title())).append("</title>\n");
        b.append("<rect width=\"100%\" height=\"100%\" fill=\"white\"/>\n");
        b.append("<g fill=\"none\" stroke=\"black\" stroke-linecap=\"round\" stroke-linejoin=\"round\">\n");
        for (Prim p : sheet.prims()) {
            if (p instanceof Prim.Line l) {
                b.append("<line x1=\"").append(n(l.x1())).append("\" y1=\"").append(n(h - l.y1()))
                        .append("\" x2=\"").append(n(l.x2())).append("\" y2=\"").append(n(h - l.y2())).append('"')
                        .append(stroke(l.style())).append("/>\n");
            } else if (p instanceof Prim.Circle c) {
                b.append("<circle cx=\"").append(n(c.cx())).append("\" cy=\"").append(n(h - c.cy()))
                        .append("\" r=\"").append(n(c.r())).append('"').append(stroke(c.style())).append("/>\n");
            } else if (p instanceof Prim.Arc a) {
                arc(b, a, h);
            } else if (p instanceof Prim.Fill f) {
                b.append("<rect x=\"").append(n(f.x())).append("\" y=\"").append(n(h - f.y() - f.h()))
                        .append("\" width=\"").append(n(f.w())).append("\" height=\"").append(n(f.h()))
                        .append("\" fill=\"black\" stroke=\"none\"/>\n");
            } else if (p instanceof Prim.Text t) {
                text(b, t, h);
            } else if (p instanceof Prim.Image im) {
                b.append("<image x=\"").append(n(im.x())).append("\" y=\"").append(n(h - im.y() - im.h()))
                        .append("\" width=\"").append(n(im.w())).append("\" height=\"").append(n(im.h()))
                        .append("\" preserveAspectRatio=\"none\" href=\"data:image/png;base64,")
                        .append(Base64.getEncoder().encodeToString(im.png())).append("\"/>\n");
            }
        }
        b.append("</g>\n</svg>\n");
        return b.toString();
    }

    public static void svg(Sheet sheet, Path file) throws IOException {
        Files.writeString(file, svg(sheet), StandardCharsets.UTF_8);
    }

    /** Lankas prieš laikrodžio rodyklę (y aukštyn) – SVG (y žemyn) braižomas prieš laikrodžio rodyklę ekrane. */
    private static void arc(StringBuilder b, Prim.Arc a, double h) {
        double sweep = a.sweep();
        if (sweep >= 359.999) {
            b.append("<circle cx=\"").append(n(a.cx())).append("\" cy=\"").append(n(h - a.cy())).append("\" r=\"")
                    .append(n(a.r())).append('"').append(stroke(a.style())).append("/>\n");
            return;
        }
        double s = Math.toRadians(a.startDeg()), e = Math.toRadians(a.startDeg() + sweep);
        double x1 = a.cx() + a.r() * Math.cos(s), y1 = h - (a.cy() + a.r() * Math.sin(s));
        double x2 = a.cx() + a.r() * Math.cos(e), y2 = h - (a.cy() + a.r() * Math.sin(e));
        b.append("<path d=\"M").append(n(x1)).append(' ').append(n(y1)).append(" A").append(n(a.r())).append(' ')
                .append(n(a.r())).append(" 0 ").append(sweep > 180 ? 1 : 0).append(" 0 ").append(n(x2)).append(' ')
                .append(n(y2)).append('"').append(stroke(a.style())).append("/>\n");
    }

    private static void text(StringBuilder b, Prim.Text t, double h) {
        double size = t.height() / SheetPainter.CAP_RATIO;
        double x = t.x(), y = h - t.y();
        String anchor = switch (t.align()) {
            case LEFT -> "start";
            case CENTER -> "middle";
            case RIGHT -> "end";
        };
        b.append("<text x=\"").append(n(x)).append("\" y=\"").append(n(y)).append("\" font-family=\"Arial, Helvetica, sans-serif\" font-size=\"")
                .append(n(size)).append("\" text-anchor=\"").append(anchor).append("\" fill=\"black\" stroke=\"none\"");
        if (t.bold()) b.append(" font-weight=\"bold\"");
        if (t.rotDeg() != 0) {
            b.append(" transform=\"rotate(").append(n(-t.rotDeg())).append(' ').append(n(x)).append(' ').append(n(y)).append(")\"");
        }
        b.append('>').append(xml(t.text())).append("</text>\n");
    }

    private static String stroke(LineStyle s) {
        StringBuilder b = new StringBuilder(" stroke-width=\"").append(n(s.width)).append('"');
        float[] d = s.dash();
        if (d != null) {
            b.append(" stroke-dasharray=\"");
            for (int i = 0; i < d.length; i++) b.append(i > 0 ? " " : "").append(n(d[i]));
            b.append('"');
        }
        return b.toString();
    }

    private static String n(double v) {
        String s = String.format(Locale.ROOT, "%.3f", v);
        s = s.replaceAll("0+$", "");
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s.equals("-0") ? "0" : s;
    }

    private static String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
