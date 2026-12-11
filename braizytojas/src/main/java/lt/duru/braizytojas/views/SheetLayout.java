package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.FRAME;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Prim.Xf;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.util.Fmt;

/**
 * Brėžinio lapų sudarymas: 1 lapas (A4, gulsčias) – gamybos brėžinys, 2 lapas (A4, stačias) – detalių
 * sąrašas. Vaizdų mastelis parenkamas iš standartinių taip, kad vaizdai tilptų lape.
 */
public final class SheetLayout {
    /** Standartiniai vaizdų masteliai (vardikliai). */
    public static final int[] SCALES = {10, 15, 20, 25, 30, 40, 50};
    /** Mazgo masteliai. */
    public static final double[] DETAIL_SCALES = {1, 2, 2.5, 4, 5, 10};

    static final double TITLE_H = 5;
    static final double TEXT_H = 2.5;
    static final double SMALL_H = 2.2;
    /** Atsargus simbolio pločio koeficientas lentelių langeliams (skaitmenys ir didžiosios raidės platesni). */
    static final double WRAP_CHAR_W = 0.7;

    // Rėmelis: kairė ir apačia bendros visiems lapams; stačio A4 (2 ir 3 lapai) viršus
    static final double FRAME_L = 20, FRAME_B = 5, FRAME_T = 292;
    // 1 lapas – gulsčias A4 (297 × 210 mm): rėmelis ir sritys (mm)
    static final double S1_FRAME_R = 292, S1_FRAME_T = 205;
    static final double LEFT_X0 = 25, LEFT_X1 = 150, TOP = 200;
    static final double RIGHT_X0 = 157, RIGHT_X1 = 290;

    private SheetLayout() {
    }

    /**
     * Sudaryti lapai.
     *
     * @param scale       pagrindinių vaizdų mastelio vardiklis
     * @param detailScale mazgo mastelio vardiklis
     */
    public record Layout(Sheet drawing, List<Sheet> cutLists, Sheet hardware, int scale, double detailScale) {
        /** Visi lapai spausdinimo tvarka (detalių sąrašas gali užimti kelis lapus). */
        public List<Sheet> sheets() {
            List<Sheet> all = new ArrayList<>();
            all.add(drawing);
            all.addAll(cutLists);
            all.add(hardware);
            return List.copyOf(all);
        }

        /** Pirmas detalių sąrašo lapas. */
        public Sheet cutList() {
            return cutLists.get(0);
        }

        /** Detalių sąrašas rodymui programoje: keli lapai – vienas šalia kito. */
        public Sheet cutListView() {
            if (cutLists.size() == 1) return cutList();
            List<Prim> prims = new ArrayList<>();
            for (int i = 0; i < cutLists.size(); i++) {
                Prim.Xf t = new Prim.Xf(1, i * (Sheet.A4_W + 10), 0);
                for (Prim p : cutLists.get(i).prims()) prims.add(p.transform(t));
            }
            return new Sheet(cutList().title(), cutLists.size() * (Sheet.A4_W + 10) - 10, Sheet.A4_H, prims);
        }

        /** Programos kortelės lapas: 0 – brėžinys, 1 – detalių sąrašas, 2 – furnitūra. */
        public Sheet tabSheet(int tab) {
            return tab == 0 ? drawing : tab == 1 ? cutListView() : hardware;
        }
    }

    public static Layout build(DoorSpec s) {
        List<Item> items = CutList.build(s);
        List<Sheet> cutLists = cutListSheets(s, items);
        int total = cutLists.size() + 2;
        Drawing paper = new Drawing(1);
        List<Prim> prims = new ArrayList<>();

        paper.rect(FRAME_L, FRAME_B, S1_FRAME_R - FRAME_L, S1_FRAME_T - FRAME_B, FRAME);
        paper.rect(1, 1, Sheet.A4_H - 2, Sheet.A4_W - 2, THIN);

        // Specifikacijos 1 lape nėra – visos detalės pateiktos 2 lape (detalių sąraše); pastabų ir spaudo irgi nėra.
        double viewsBottom = FRAME_B + 4;

        // Pagrindiniai vaizdai: priekinis vaizdas ir po juo pjūvis A–A, sulygiuoti projekcijoje.
        int k = SCALES[SCALES.length - 1];
        Drawing front = null, section = null;
        for (int sc : SCALES) {
            Drawing f = FrontView.build(s, sc);
            Drawing sec = SectionView.build(s, sc);
            Bounds fb = f.bounds(), sb = sec.bounds();
            double w = (Math.max(fb.maxX, sb.maxX) - Math.min(fb.minX, sb.minX)) / sc;
            double h = fb.height() / sc + sb.height() / sc + 2 * (TITLE_H + 6) + 4;
            front = f;
            section = sec;
            k = sc;
            if (w <= LEFT_X1 - LEFT_X0 && h <= TOP - viewsBottom) break;
        }
        Bounds fb = front.bounds(), sb = section.bounds();
        double cx = (LEFT_X0 + LEFT_X1) / 2;
        double ox = cx - (Math.min(fb.minX, sb.minX) + Math.max(fb.maxX, sb.maxX)) / 2 / k;
        double frontTitle = TOP - TITLE_H - 2;
        double oyF = frontTitle - 4 - fb.maxY / k;
        prims.addAll(front.transformed(new Xf(k, ox, oyF)));
        paper.text(cx, frontTitle, TITLE_H, "PRIEKINIS VAIZDAS   M 1:" + k, Align.CENTER, 0, true);
        double frontBottom = fb.minY / k + oyF;
        double sectionTitle = frontBottom - 6 - TITLE_H;
        double oyS = sectionTitle - 4 - sb.maxY / k;
        prims.addAll(section.transformed(new Xf(k, ox, oyS)));
        paper.text(cx, sectionTitle, TITLE_H, "PJŪVIS A–A   M 1:" + k, Align.CENTER, 0, true);

        // Dešinė kolona: viršuje mazgas B, apačioje mazgas C (varčios apačia); brėžinio Nr. ir data – viršutiniame kampe.
        sheetHeader(paper, s, S1_FRAME_R, S1_FRAME_T, 1, total);
        // Dešinė kolona padalinta: apatinė dalis – mazgui C, viršutinė – mazgui B
        double split = FRAME_B + (TOP - FRAME_B) * 0.42;
        double cTop = split - TITLE_H - 2;
        double cBoxH = cTop - 4 - (FRAME_B + 3);
        double kc = DETAIL_SCALES[DETAIL_SCALES.length - 1];
        Drawing bottomC = null;
        for (double sc : DETAIL_SCALES) {
            Drawing dc = BottomDetail.build(s, sc);
            Bounds cb = dc.bounds();
            bottomC = dc;
            kc = sc;
            if (cb.width() / sc <= RIGHT_X1 - RIGHT_X0 && cb.height() / sc <= cBoxH) break;
        }
        Bounds cbd = bottomC.bounds();
        double rcxC = (RIGHT_X0 + RIGHT_X1) / 2;
        prims.addAll(bottomC.transformed(new Xf(kc, rcxC - (cbd.minX + cbd.maxX) / 2 / kc,
                FRAME_B + 3 + Math.max(0, cBoxH - cbd.height() / kc) / 2 - cbd.minY / kc)));
        paper.text(rcxC, cTop, TITLE_H, "MAZGAS C   M 1:" + Fmt.mm(kc), Align.CENTER, 0, true);

        double boxBottom = split + 4;
        double boxH = TOP - TITLE_H - 6 - boxBottom;
        double boxW = RIGHT_X1 - RIGHT_X0;
        double kd = DETAIL_SCALES[DETAIL_SCALES.length - 1];
        Drawing detail = null;
        for (double sc : DETAIL_SCALES) {
            Drawing dd = DetailView.build(s, sc);
            Bounds db = dd.bounds();
            detail = dd;
            kd = sc;
            if (db.width() / sc <= boxW && db.height() / sc <= boxH) break;
        }
        Bounds db = detail.bounds();
        double rcx = (RIGHT_X0 + RIGHT_X1) / 2;
        double oxD = rcx - (db.minX + db.maxX) / 2 / kd;
        double oyD = boxBottom + Math.max(0, boxH - db.height() / kd) / 2 - db.minY / kd;
        prims.addAll(detail.transformed(new Xf(kd, oxD, oyD)));
        paper.text(rcx, frontTitle, TITLE_H, "MAZGAS B   M 1:" + Fmt.mm(kd), Align.CENTER, 0, true);

        prims.addAll(paper.prims());
        Sheet drawingSheet = new Sheet("Gamybos brėžinys", Sheet.A4_H, Sheet.A4_W, prims);
        return new Layout(drawingSheet, cutLists, HardwareSheet.build(s, items, total, total), k, kd);
    }

    static boolean fits(String text, double width, double h) {
        return text.length() <= Math.floor(width / (h * WRAP_CHAR_W));
    }

    /** Didžiausias teksto aukštis tarp {@code max} ir {@code min}, kuriuo tekstas telpa vienoje eilutėje. */
    static double shrink(String text, double width, double max, double min) {
        for (double h = max; h > min; h -= 0.2) {
            if (fits(text == null ? "" : text, width, h)) return h;
        }
        return min;
    }

    /** 2 lapas: detalių sąrašas (A4, stačias); netilpusios eilutės – tęsinio lapuose. */
    static List<Sheet> cutListSheets(DoorSpec s, List<Item> items) {
        List<Drawing> pages = new ArrayList<>();
        double[] cols = {10, 46, 12, 16, 16, 15, 32, 38};
        double x0 = FRAME_L, w = 185, lh = 3.1, top = 266;
        // Vietos apačioje palieka suvestinės eilutėms
        double bottom = FRAME_B + 16;
        Drawing d = cutListPage(s, cols, top, false);
        pages.add(d);
        double y = top - 8;
        int total = 0;
        for (Item it : items) {
            String[] cells = {String.valueOf(it.pos()), it.name(), String.valueOf(it.qty()),
                    size(it, it.length()), size(it, it.width()), size(it, it.thickness()), it.material(), it.note()};
            List<List<String>> wrapped = new ArrayList<>();
            int lines = 1;
            for (int c = 0; c < cols.length; c++) {
                List<String> l = wrap(cells[c], cols[c] - 2, SMALL_H);
                wrapped.add(l);
                lines = Math.max(lines, l.size());
            }
            double rowH = lines * lh + 2.4;
            if (y - rowH < bottom) {
                cutListColumns(d, cols, top, y);
                d = cutListPage(s, cols, top, true);
                pages.add(d);
                y = top - 8;
            }
            double x = x0;
            for (int c = 0; c < cols.length; c++) {
                boolean num = c == 0 || (c >= 2 && c <= 5);
                for (int i = 0; i < wrapped.get(c).size(); i++) {
                    double ty = y - 1.2 - SMALL_H - i * lh;
                    String t = wrapped.get(c).get(i);
                    if (num) d.text(x + cols[c] / 2, ty, SMALL_H, t, Align.CENTER);
                    else d.text(x + 1, ty, SMALL_H, t, Align.LEFT);
                }
                x += cols[c];
            }
            y -= rowH;
            d.line(x0, y, x0 + w, y, THIN);
            total += it.qty();
        }
        cutListColumns(d, cols, top, y);
        d.text(x0 + 1, y - 6, TEXT_H, "Iš viso pozicijų: " + items.size() + ", detalių ir furnitūros vienetų: " + total + ".",
                Align.LEFT);
        d.text(x0 + 1, y - 11, TEXT_H, "Matmenys – galutiniai, mm. Filingų ir stiklo matmenys nurodyti su įleidimu į griovelį.",
                Align.LEFT);

        List<Sheet> out = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            sheetHeader(pages.get(i), s, A4_FRAME_R, FRAME_T, 2 + i, pages.size() + 2);
            out.add(new Sheet(i == 0 ? "Detalių sąrašas" : "Detalių sąrašas (tęsinys)", Sheet.A4_W, Sheet.A4_H,
                    pages.get(i).prims()));
        }
        return List.copyOf(out);
    }

    /** Detalių sąrašo lapo rėmelis, antraštė ir lentelės galva. */
    private static Drawing cutListPage(DoorSpec s, double[] cols, double top, boolean cont) {
        Drawing d = new Drawing(1);
        d.rect(FRAME_L, FRAME_B, 205 - FRAME_L, FRAME_T - FRAME_B, FRAME);
        d.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
        double x0 = FRAME_L, w = 185, headH = 8;
        d.text(x0 + w / 2, 280, TITLE_H, cont ? "DETALIŲ SĄRAŠAS (TĘSINYS)" : "DETALIŲ SĄRAŠAS", Align.CENTER, 0, true);
        String info = "Projektas: " + s.info(Info.PROJECT)
                + (s.info(Info.CLIENT).isEmpty() ? "" : "   Užsakovas: " + s.info(Info.CLIENT));
        d.text(x0 + w / 2, 273, 3, fit(info, w - 4, 3), Align.CENTER);
        String[] head = {"Poz.", "Pavadinimas", "Kiekis", "Ilgis", "Plotis", "Storis", "Medžiaga", "Pastaba"};
        d.line(x0, top, x0 + w, top, LineStyle.CONTOUR);
        double x = x0;
        for (int c = 0; c < cols.length; c++) {
            d.text(x + cols[c] / 2, top - headH + 2.8, SMALL_H, head[c], Align.CENTER, 0, true);
            x += cols[c];
        }
        d.line(x0, top - headH, x0 + w, top - headH, LineStyle.CONTOUR);
        return d;
    }

    /** Vertikalios lentelės linijos ir apatinė riba ties {@code y}. */
    private static void cutListColumns(Drawing d, double[] cols, double top, double y) {
        double x0 = FRAME_L, w = 185, x = x0;
        d.line(x0, top, x0, y, LineStyle.CONTOUR);
        for (double c : cols) {
            x += c;
            d.line(x, top, x, y, x >= x0 + w - 0.01 ? LineStyle.CONTOUR : THIN);
        }
        d.line(x0, y, x0 + w, y, LineStyle.CONTOUR);
    }

    /** A4 lapo rėmelio dešinysis kraštas, mm. */
    static final double A4_FRAME_R = 205;

    /** Brėžinio Nr., data ir lapo numeris – viena eilute viršutiniame dešiniajame rėmelio kampe (visuose lapuose). */
    static void sheetHeader(Drawing d, DoorSpec s, double frameRight, double frameTop, int sheetNo, int sheets) {
        d.text(frameRight - 2, frameTop - 4, TEXT_H, "Brėžinio Nr. " + s.info(Info.DRAWING_NO) + "   " + s.info(Info.DATE)
                + "   Lapas " + sheetNo + " / " + sheets, Align.RIGHT);
    }

    private static String size(Item it, double v) {
        return it.hasSize() ? Fmt.mm(v) : "–";
    }

    /** Teksto eilutės apkarpymas pagal plotį (su daugtaškiu). */
    static String fit(String text, double width, double h) {
        if (text == null) return "";
        int max = (int) Math.floor(width / (h * WRAP_CHAR_W));
        if (text.length() <= max) return text;
        return max <= 1 ? "…" : text.substring(0, max - 1) + "…";
    }

    /** Žodžių perkėlimas į kelias eilutes pagal apytikslį simbolio plotį. */
    static List<String> wrap(String text, double width, double h) {
        List<String> out = new ArrayList<>();
        int max = Math.max(1, (int) Math.floor(width / (h * WRAP_CHAR_W)));
        StringBuilder line = new StringBuilder();
        for (String word : (text == null ? "" : text).split(" ")) {
            while (word.length() > max) {
                if (line.length() > 0) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                out.add(word.substring(0, max));
                word = word.substring(max);
            }
            if (line.length() > 0 && line.length() + 1 + word.length() > max) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0 || out.isEmpty()) out.add(line.toString());
        return out;
    }
}
