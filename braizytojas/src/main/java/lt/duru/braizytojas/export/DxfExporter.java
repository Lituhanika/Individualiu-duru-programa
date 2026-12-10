package lt.duru.braizytojas.export;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Prim.Xf;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.views.FrontView;
import lt.duru.braizytojas.views.SectionView;
import lt.duru.braizytojas.views.VerticalSection;

/**
 * DXF eksportas (AutoCAD R12, ASCII). Viso užsakymo pozicijos: priekinis vaizdas, pjūviai A–A ir B–B tikru dydžiu (1:1, mm),
 * užrašų aukščiai parinkti braižymui masteliu 1:k ({@code $LTSCALE = k}). Kiekvienas linijų tipas –
 * atskiras sluoksnis. Tekstas koduojamas Windows-1257 (Baltijos) kodų lentele.
 */
public final class DxfExporter {
    static final Charset CP1257 = charset();

    private DxfExporter() {
    }

    private static Charset charset() {
        try {
            return Charset.forName("windows-1257");
        } catch (RuntimeException e) {
            return StandardCharsets.ISO_8859_1;
        }
    }

    public static void export(DoorSpec s, int k, Path file) throws IOException {
        Files.write(file, encode(build(s, k)));
    }

    public static void export(Order o, int k, Path file) throws IOException {
        Files.write(file, encode(build(o, k)));
    }

    /** Vienos pozicijos DXF (kaip vienos pozicijos užsakymas). */
    public static String build(DoorSpec s, int k) {
        return build(Order.single(s), k);
    }

    /**
     * Viso užsakymo DXF: kiekviena pozicija – atskira eilutė (priekinis vaizdas, pjūvis A–A, pjūvis B–B per
     * durų vidurį), virš jos – pozicijos žymė ir kiekis. Vaizdai 1:1 (mm), grindų lygis eilutėje bendras.
     */
    public static String build(Order o, int k) {
        return fromPrims(prims(o, k), k);
    }

    /** Užsakymo DXF primityvai (modelio mm). */
    public static List<Prim> prims(Order o, int k) {
        List<Prim> prims = new ArrayList<>();
        Drawing titles = new Drawing(k);
        double gap = 25.0 * k, titleGap = titles.paper(4), rowTitle = titles.paper(12);
        double base = 0;
        boolean first = true;
        for (Order.Position pos : o.positions()) {
            DoorSpec s = pos.spec();
            Drawing front = FrontView.build(s, k, false);
            VerticalSection.markOnFront(front, s);
            Drawing a = SectionView.build(s, k, false);
            Drawing b = VerticalSection.build(s, k);
            Bounds fb = front.bounds(), ab = a.bounds(), bb = b.bounds();
            double th = titles.paper(5);
            double above = Math.max(fb.maxY, bb.maxY) + titleGap + th + rowTitle;
            if (!first) base -= above;
            first = false;

            // Priekinis vaizdas ir po juo pjūvis A–A – tos pačios x koordinatės (projekcinis ryšys)
            double left = Math.min(fb.minX, ab.minX);
            double dx = -left;
            double fc = (fb.minX + fb.maxX) / 2 + dx;
            double twF = titleW(titles, "PRIEKINIS VAIZDAS"), twB = titleW(titles, "PJŪVIS B–B");
            prims.addAll(front.transformed(new Xf(1, dx, base)));
            double aTop = base + fb.minY - gap - titleGap - th;
            double dyA = aTop - ab.maxY;
            prims.addAll(a.transformed(new Xf(1, dx, dyA)));
            // Pjūvis B–B – priekinio vaizdo dešinėje, grindys tame pačiame lygyje
            double bw = bb.maxX - bb.minX, slotB = Math.max(bw, twB);
            double xB = Math.max(fb.maxX + dx, fc + twF / 2) + gap;
            prims.addAll(b.transformed(new Xf(1, xB + (slotB - bw) / 2 - bb.minX, base)));

            double titleY = base + Math.max(fb.maxY, bb.maxY) + titleGap;
            titles.text(fc, titleY, 5, "PRIEKINIS VAIZDAS", Align.CENTER, 0, true);
            titles.text(xB + slotB / 2, titleY, 5, "PJŪVIS B–B", Align.CENTER, 0, true);
            titles.text((ab.minX + ab.maxX) / 2 + dx, aTop + titleGap, 5, "PJŪVIS A–A", Align.CENTER, 0, true);
            double rowTop = base + above - rowTitle;
            titles.text(0, rowTop + titles.paper(4), 7, pos.mark() + " – " + pos.qty() + " vnt. (braižyti M 1:" + k + ")",
                    Align.LEFT, 0, true);
            base = dyA + ab.minY - gap;
        }
        prims.addAll(titles.prims());
        return prims;
    }

    /** Pavadinimo (5 mm raidžių) plotis modelio mm. */
    private static double titleW(Drawing d, String s) {
        return s.length() * d.paper(5) * Prim.Text.CHAR_W * 1.1;
    }

    /** DXF failas iš primityvų (modelio mm); {@code ltscale} – brūkšninių linijų mastelis. */
    public static String fromPrims(List<Prim> prims, int ltscale) {
        Bounds all = new Bounds();
        for (Prim p : prims) p.extend(all);
        if (all.isEmpty()) all.add(0, 0);
        Writer w = new Writer();
        w.header(all, ltscale);
        w.tables();
        w.pair(0, "SECTION");
        w.pair(2, "ENTITIES");
        for (Prim p : prims) w.entity(p);
        w.pair(0, "ENDSEC");
        w.pair(0, "EOF");
        return w.toString();
    }

    /** Užkoduoja Windows-1257; neužkoduojami simboliai jau pakeisti {@code \U+XXXX} sekomis. */
    public static byte[] encode(String dxf) {
        return dxf.getBytes(CP1257);
    }

    /** Ne kodų lentelės simboliai užrašomi {@code \U+XXXX} forma, kurią supranta CAD programos. */
    static String text(String s) {
        CharsetEncoder enc = CP1257.newEncoder();
        StringBuilder b = new StringBuilder();
        s.codePoints().forEach(cp -> {
            String ch = new String(Character.toChars(cp));
            if (cp < 128 || canEncode(enc, ch)) b.append(ch);
            else b.append(String.format("\\U+%04X", cp));
        });
        return b.toString();
    }

    private static boolean canEncode(CharsetEncoder enc, String ch) {
        try {
            ByteBuffer bb = enc.encode(CharBuffer.wrap(ch));
            return bb.limit() > 0;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    /** Grupių kodų ir reikšmių porų rašytojas. */
    private static final class Writer {
        private final StringBuilder out = new StringBuilder();

        void pair(int code, String value) {
            out.append(code).append("\r\n").append(value).append("\r\n");
        }

        void pair(int code, double value) {
            pair(code, num(value));
        }

        static String num(double v) {
            String s = String.format(Locale.ROOT, "%.4f", v);
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
            return s.equals("-0") ? "0" : s;
        }

        void header(Bounds b, int k) {
            pair(0, "SECTION");
            pair(2, "HEADER");
            pair(9, "$ACADVER");
            pair(1, "AC1009");
            pair(9, "$DWGCODEPAGE");
            pair(3, "ANSI_1257");
            pair(9, "$INSUNITS");
            pair(70, "4");
            pair(9, "$LTSCALE");
            pair(40, k);
            pair(9, "$EXTMIN");
            pair(10, b.minX);
            pair(20, b.minY);
            pair(30, 0);
            pair(9, "$EXTMAX");
            pair(10, b.maxX);
            pair(20, b.maxY);
            pair(30, 0);
            pair(0, "ENDSEC");
        }

        void tables() {
            pair(0, "SECTION");
            pair(2, "TABLES");
            pair(0, "TABLE");
            pair(2, "LTYPE");
            pair(70, "3");
            ltype("CONTINUOUS", "Solid line", new double[0]);
            ltype("DASHED", "__ __ __", new double[] {3, -1.5});
            ltype("CENTER", "____ _ ____", new double[] {8, -1.5, 1, -1.5});
            pair(0, "ENDTAB");
            pair(0, "TABLE");
            pair(2, "LAYER");
            pair(70, String.valueOf(LineStyle.values().length));
            for (LineStyle s : LineStyle.values()) {
                pair(0, "LAYER");
                pair(2, s.layer);
                pair(70, "0");
                pair(62, String.valueOf(s.dxfColor));
                pair(6, s.dxfLinetype);
            }
            pair(0, "ENDTAB");
            pair(0, "ENDSEC");
        }

        private void ltype(String name, String desc, double[] pattern) {
            double total = 0;
            for (double v : pattern) total += Math.abs(v);
            pair(0, "LTYPE");
            pair(2, name);
            pair(70, "0");
            pair(3, desc);
            pair(72, "65");
            pair(73, String.valueOf(pattern.length));
            pair(40, total);
            for (double v : pattern) pair(49, v);
        }

        void entity(Prim p) {
            if (p instanceof Prim.Line l) {
                pair(0, "LINE");
                pair(8, l.style().layer);
                pair(10, l.x1());
                pair(20, l.y1());
                pair(30, 0);
                pair(11, l.x2());
                pair(21, l.y2());
                pair(31, 0);
            } else if (p instanceof Prim.Circle c) {
                pair(0, "CIRCLE");
                pair(8, c.style().layer);
                pair(10, c.cx());
                pair(20, c.cy());
                pair(30, 0);
                pair(40, c.r());
            } else if (p instanceof Prim.Arc a) {
                pair(0, "ARC");
                pair(8, a.style().layer);
                pair(10, a.cx());
                pair(20, a.cy());
                pair(30, 0);
                pair(40, a.r());
                pair(50, a.startDeg());
                pair(51, (a.startDeg() + a.sweep()) % 360);
            } else if (p instanceof Prim.Fill f) {
                // SOLID: kampai eilės tvarka 1, 2, 4, 3
                pair(0, "SOLID");
                pair(8, f.style().layer);
                pair(10, f.x());
                pair(20, f.y());
                pair(30, 0);
                pair(11, f.x() + f.w());
                pair(21, f.y());
                pair(31, 0);
                pair(12, f.x());
                pair(22, f.y() + f.h());
                pair(32, 0);
                pair(13, f.x() + f.w());
                pair(23, f.y() + f.h());
                pair(33, 0);
            } else if (p instanceof Prim.Text t) {
                pair(0, "TEXT");
                pair(8, t.style().layer);
                pair(10, t.x());
                pair(20, t.y());
                pair(30, 0);
                pair(40, t.height());
                pair(1, text(t.text()));
                if (t.rotDeg() != 0) pair(50, t.rotDeg());
                if (t.align() != Align.LEFT) {
                    pair(72, t.align() == Align.CENTER ? "1" : "2");
                    pair(11, t.x());
                    pair(21, t.y());
                    pair(31, 0);
                }
            }
        }

        @Override
        public String toString() {
            return out.toString();
        }
    }
}
