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
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.util.Fmt;

/**
 * Brėžinio lapų sudarymas: 1 lapas (A3, gulsčias) – gamybos brėžinys, 2 lapas (A4, stačias) – detalių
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
    static final int SHEETS = 3;
    /** Atsargus simbolio pločio koeficientas lentelių langeliams (skaitmenys ir didžiosios raidės platesni). */
    static final double WRAP_CHAR_W = 0.7;

    // A3 lapo sritys (mm)
    static final double FRAME_L = 20, FRAME_B = 5, FRAME_R = 415, FRAME_T = 292;
    static final double LEFT_X0 = 25, LEFT_X1 = 225, TOP = 287;
    static final double RIGHT_X0 = 232, RIGHT_X1 = 413;
    static final double TB_X = 230, TB_W = 185, TB_H = 55;

    private SheetLayout() {
    }

    /**
     * Sudaryti lapai.
     *
     * @param scale       pagrindinių vaizdų mastelio vardiklis
     * @param detailScale mazgo mastelio vardiklis
     */
    public record Layout(Sheet drawing, Sheet cutList, Sheet hardware, int scale, double detailScale) {
        public List<Sheet> sheets() {
            return List.of(drawing, cutList, hardware);
        }
    }

    public static Layout build(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Item> items = CutList.build(s);
        Drawing paper = new Drawing(1);
        List<Prim> prims = new ArrayList<>();

        paper.rect(FRAME_L, FRAME_B, FRAME_R - FRAME_L, FRAME_T - FRAME_B, FRAME);
        paper.rect(1, 1, Sheet.A3_W - 2, Sheet.A3_H - 2, THIN);

        // Pastabos kairės kolonos apačioje, vaizdai – virš jų.
        double notesTop = notes(paper, notesFor(s, g), LEFT_X0, FRAME_B + 4, LEFT_X1 - LEFT_X0);
        double viewsBottom = notesTop + 4;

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

        // Dešinė kolona: spaudas, specifikacija, pastabos, mazgas B.
        titleBlock(paper, s, TB_X, FRAME_B, "Gamybos brėžinys", "1:" + k, 1);
        // Furnitūra 1 lape sutraukiama į vieną eilutę – išsamiai ji pateikta 3 lape.
        // Rėminės varčios ruošiniai pateikiami detalių sąraše (2 lapas), specifikacijoje – surinkta varčia.
        java.util.function.Predicate<Item> leafPart = i -> i.kind() == CutList.Kind.LEAF_PART && i.name().startsWith("Varčios");
        List<Item> spec = new ArrayList<>(items.stream().filter(i -> i.hasSize() && !leafPart.test(i)).toList());
        // Praleistų ruošinių numeriai nurodomi prie varčios, kad numeracija nešokinėtų be paaiškinimo
        int[] parts = items.stream().filter(i -> i.hasSize() && leafPart.test(i)).mapToInt(Item::pos).sorted().toArray();
        if (parts.length > 0) {
            String range = parts.length == 1 ? String.valueOf(parts[0]) : parts[0] + "–" + parts[parts.length - 1];
            spec.replaceAll(i -> i.kind() != CutList.Kind.LEAF ? i : new Item(i.pos(), i.name() + " (detalės " + range
                    + " – žr. 2 lapą)", i.qty(), i.length(), i.width(), i.thickness(), i.material(), i.note(), i.kind()));
        }
        int firstHardware = items.stream().filter(i -> i.kind() == CutList.Kind.HARDWARE).mapToInt(Item::pos).min()
                .orElse(items.size() + 1);
        spec.add(new Item(firstHardware, "Furnitūra (vyriai, rankena, spyna)", 0, 0, 0, 0,
                s.info(Info.FITTINGS_FINISH), "žr. 3 lapą", CutList.Kind.HARDWARE));
        double specTop = specTable(paper, spec, TB_X, FRAME_B + TB_H);

        double boxBottom = specTop + 4;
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
        Sheet drawingSheet = new Sheet("Gamybos brėžinys", Sheet.A3_W, Sheet.A3_H, prims);
        return new Layout(drawingSheet, cutListSheet(s, items), HardwareSheet.build(s, items), k, kd);
    }

    static List<String> notesFor(DoorSpec s, DoorGeometry g) {
        List<String> n = new ArrayList<>();
        n.add("Matmenys nurodyti milimetrais.");
        boolean wood = s.threshold() == Threshold.WOOD;
        n.add("Tarpai tarp varčios ir staktos: šonuose " + Fmt.mm(g.gapSide()) + ", viršuje " + Fmt.mm(g.gapTop())
                + (wood ? ", iki slenksčio " + Fmt.mm(s.get(Param.THRESHOLD_GAP)) + " mm; medinis slenkstis "
                        + Fmt.mm(s.get(Param.THRESHOLD_H)) + " mm aukščio."
                        : ", iki grindų " + Fmt.mm(g.gapFloor()) + " mm."));
        if (s.threshold() == Threshold.DROP) {
            n.add("Varčios apačioje įfrezuojamas nuleidžiamas (automatinis) slenkstis.");
        }
        n.add("Varstymo trikampio viršūnė rodo rankenos pusę, pagrindas – vyrių pusę.");
        n.add("Laisvas praėjimo plotis atidarius varčią 90°: " + Fmt.mm(g.clearWidth()) + " mm.");
        n.add("Varčia: " + s.construction().label.toLowerCase() + (s.freeDesign() && s.designFrame() ? " su karkaso lentomis" : "")
                + ", apdaila – " + s.info(Info.FINISH) + ".");
        return n;
    }

    /** Pastabų blokas; grąžina viršutinę bloko ribą. */
    static double notes(Drawing d, List<String> lines, double x, double bottom, double width) {
        List<String> wrapped = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            List<String> parts = wrap((i + 1) + ". " + lines.get(i), width - 4, TEXT_H);
            for (int j = 0; j < parts.size(); j++) wrapped.add(j == 0 ? parts.get(j) : "    " + parts.get(j));
        }
        double lh = TEXT_H * 1.6;
        double top = bottom + wrapped.size() * lh + 7;
        d.text(x, top - 4, 3.5, "PASTABOS", Align.LEFT, 0, true);
        for (int i = 0; i < wrapped.size(); i++) d.text(x, top - 8 - lh * i - TEXT_H, TEXT_H, wrapped.get(i), Align.LEFT);
        return top;
    }

    /** Specifikacija virš spaudo; grąžina viršutinę lentelės ribą. */
    static double specTable(Drawing d, List<Item> items, double x0, double y0) {
        double[] cols = {10, 68, 14, 52, 41};
        String[] head = {"Poz.", "Pavadinimas", "Kiekis", "Matmenys, mm", "Medžiaga"};
        double rowH = 5.5, headH = 7;
        double top = y0 + headH + rowH * items.size();
        double w = 0;
        for (double c : cols) w += c;
        d.rect(x0, y0, w, top - y0, LineStyle.CONTOUR);
        d.line(x0, top - headH, x0 + w, top - headH, LineStyle.CONTOUR);
        double x = x0;
        for (int c = 0; c < cols.length; c++) {
            d.text(x + cols[c] / 2, top - headH + 2.3, SMALL_H, head[c], Align.CENTER, 0, true);
            x += cols[c];
            if (c < cols.length - 1) d.line(x, y0, x, top, LineStyle.CONTOUR);
        }
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            double yb = top - headH - rowH * (i + 1);
            if (i > 0) d.line(x0, yb + rowH, x0 + w, yb + rowH, THIN);
            String dims = it.hasSize() ? Fmt.mm(it.length()) + " × " + Fmt.mm(it.width()) + " × " + Fmt.mm(it.thickness())
                    : it.note().isEmpty() ? "–" : it.note();
            String[] cells = {String.valueOf(it.pos()), it.name(), it.qty() == 0 ? "–" : String.valueOf(it.qty()), dims, it.material()};
            x = x0;
            for (int c = 0; c < cols.length; c++) {
                boolean center = c == 0 || c == 2;
                String txt = fit(cells[c], cols[c] - 2, SMALL_H);
                d.text(center ? x + cols[c] / 2 : x + 1, yb + 1.7, SMALL_H, txt, center ? Align.CENTER : Align.LEFT);
                x += cols[c];
            }
        }
        d.text(x0, top + 2, 3.5, "SPECIFIKACIJA", Align.LEFT, 0, true);
        return top + 6;
    }

    /** Brėžinio spaudas (185 × 55 mm). */
    static void titleBlock(Drawing d, DoorSpec s, double x0, double y0, String sheetName, String scale, int sheetNo) {
        double w = TB_W, h = TB_H;
        LineStyle c = LineStyle.CONTOUR;
        d.rect(x0, y0, w, h, c);
        double[] rows = {y0 + 10, y0 + 20, y0 + 30, y0 + 40};
        for (double r : rows) d.line(x0, r, x0 + w, r, c);
        double c1 = x0 + 25, c2 = x0 + 100, c3 = x0 + 142;
        d.line(c1, y0, c1, y0 + 20, c);
        d.line(c2, y0, c2, y0 + 40, c);
        d.line(c3, y0, c3, y0 + 30, c);

        // Pavadinimas ir projektas
        d.text(x0 + w / 2, y0 + 49, 4, "INDIVIDUALIŲ DURŲ " + sheetName.toUpperCase(), Align.CENTER, 0, true);
        double ph = shrink(s.info(Info.PROJECT), w - 4, 3, 2.2);
        d.text(x0 + w / 2, y0 + 42.5, ph, fit(s.info(Info.PROJECT), w - 4, ph), Align.CENTER);
        // 4 eilutė: užsakovas, brėžinio Nr.
        label(d, x0 + 1.5, y0 + 37, "Užsakovas");
        value(d, x0 + 1.5, y0 + 32, s.info(Info.CLIENT), c2 - x0 - 3);
        label(d, c2 + 1.5, y0 + 37, "Brėžinio Nr.");
        value(d, c2 + 1.5, y0 + 32, s.info(Info.DRAWING_NO), x0 + w - c2 - 3);
        // 3 eilutė: apdaila, mastelis, lapas
        label(d, x0 + 1.5, y0 + 27, "Varčios apdaila / staktos medžiaga");
        value(d, x0 + 1.5, y0 + 22, s.info(Info.FINISH) + " / " + s.info(Info.FRAME_MATERIAL), c2 - x0 - 3);
        label(d, c2 + 1.5, y0 + 27, "Mastelis");
        value(d, c2 + 1.5, y0 + 22, scale, c3 - c2 - 3);
        label(d, c3 + 1.5, y0 + 27, "Lapas / lapų");
        value(d, c3 + 1.5, y0 + 22, sheetNo + " / " + SHEETS, x0 + w - c3 - 3);
        // 2 ir 1 eilutės: braižė, tikrino
        label(d, x0 + 1.5, y0 + 13.5, "Braižė");
        value(d, c1 + 1.5, y0 + 13.5, s.info(Info.DRAFTER), c2 - c1 - 3);
        label(d, x0 + 1.5, y0 + 3.5, "Tikrino");
        value(d, c1 + 1.5, y0 + 3.5, s.info(Info.CHECKER), c2 - c1 - 3);
        label(d, c2 + 1.5, y0 + 17, "Data");
        value(d, c2 + 1.5, y0 + 12, s.info(Info.DATE), c3 - c2 - 3);
        label(d, c3 + 1.5, y0 + 17, "Lapas");
        value(d, c3 + 1.5, y0 + 12, sheetName, x0 + w - c3 - 3);
    }

    private static void label(Drawing d, double x, double y, String t) {
        d.text(x, y, 1.8, t, Align.LEFT);
    }

    /**
     * Spaudo langelio reikšmė (y – įprastos eilutės atrama). Netelpantis tekstas laužomas į dvi mažesnes
     * eilutes, o jei netelpa ir taip – raidės dar sumažinamos ir galiausiai sutrumpinama.
     */
    static void value(Drawing d, double x, double y, String t, double width) {
        if (t == null) t = "";
        // Spaudo langeliuose – tikslesnis (siauresnis) vidutinis raidės plotis nei bendras įvertis
        width *= 1.12;
        if (fits(t, width, 3)) {
            d.text(x, y, 3, t, Align.LEFT);
            return;
        }
        for (double h : new double[] {2.2, 1.8}) {
            List<String> lines = wrap(t, width, h);
            if (lines.size() <= 2) {
                d.text(x, y + 2.1, h, lines.get(0), Align.LEFT);
                if (lines.size() > 1) d.text(x, y - 1.1, h, lines.get(1), Align.LEFT);
                return;
            }
        }
        List<String> lines = wrap(t, width, 1.8);
        d.text(x, y + 2.1, 1.8, lines.get(0), Align.LEFT);
        d.text(x, y - 1.1, 1.8, fit(String.join(" ", lines.subList(1, lines.size())), width, 1.8), Align.LEFT);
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

    /** 2 lapas: detalių sąrašas (A4, stačias). */
    static Sheet cutListSheet(DoorSpec s, List<Item> items) {
        Drawing d = new Drawing(1);
        d.rect(FRAME_L, FRAME_B, 205 - FRAME_L, FRAME_T - FRAME_B, FRAME);
        d.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
        double x0 = FRAME_L, w = 185;
        d.text(x0 + w / 2, 280, TITLE_H, "DETALIŲ SĄRAŠAS", Align.CENTER, 0, true);
        String info = "Projektas: " + s.info(Info.PROJECT) + "   Brėžinio Nr.: " + s.info(Info.DRAWING_NO)
                + (s.info(Info.CLIENT).isEmpty() ? "" : "   Užsakovas: " + s.info(Info.CLIENT));
        d.text(x0 + w / 2, 273, 3, fit(info, w - 4, 3), Align.CENTER);

        double[] cols = {10, 46, 12, 16, 16, 15, 32, 38};
        String[] head = {"Poz.", "Pavadinimas", "Kiekis", "Ilgis", "Plotis", "Storis", "Medžiaga", "Pastaba"};
        double lh = 3.1, headH = 8;
        double top = 266;
        d.line(x0, top, x0 + w, top, LineStyle.CONTOUR);
        double x = x0;
        for (int c = 0; c < cols.length; c++) {
            d.text(x + cols[c] / 2, top - headH + 2.8, SMALL_H, head[c], Align.CENTER, 0, true);
            x += cols[c];
        }
        double y = top - headH;
        d.line(x0, y, x0 + w, y, LineStyle.CONTOUR);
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
            x = x0;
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
        // Vertikalios lentelės linijos
        x = x0;
        d.line(x0, top, x0, y, LineStyle.CONTOUR);
        for (double c : cols) {
            x += c;
            d.line(x, top, x, y, x >= x0 + w - 0.01 ? LineStyle.CONTOUR : THIN);
        }
        d.line(x0, y, x0 + w, y, LineStyle.CONTOUR);
        d.text(x0 + 1, y - 6, TEXT_H, "Iš viso pozicijų: " + items.size() + ", detalių ir furnitūros vienetų: " + total + ".",
                Align.LEFT);
        d.text(x0 + 1, y - 11, TEXT_H, "Matmenys – galutiniai, mm. Filingų ir stiklo matmenys nurodyti su įleidimu į griovelį.",
                Align.LEFT);

        smallTitleBlock(d, s, "Individualių durų detalių sąrašas", 2);
        return new Sheet("Detalių sąrašas", Sheet.A4_W, Sheet.A4_H, d.prims());
    }

    /** Supaprastintas A4 lapo spaudas (185 × 20 mm). */
    static void smallTitleBlock(Drawing d, DoorSpec s, String title, int sheetNo) {
        double x0 = FRAME_L, w = 185, tbY = FRAME_B, tbH = 20;
        d.rect(x0, tbY, w, tbH, LineStyle.CONTOUR);
        d.line(x0, tbY + 10, x0 + w, tbY + 10, LineStyle.CONTOUR);
        double c1 = x0 + 100, c2 = x0 + 142;
        d.line(c1, tbY, c1, tbY + tbH, LineStyle.CONTOUR);
        d.line(c2, tbY, c2, tbY + tbH, LineStyle.CONTOUR);
        d.text(x0 + 1.5, tbY + 13.5, 3, fit(title, 97, 3), Align.LEFT, 0, true);
        label(d, x0 + 1.5, tbY + 6.5, "Braižė");
        value(d, x0 + 14, tbY + 3, s.info(Info.DRAFTER), 84);
        label(d, c1 + 1.5, tbY + 17, "Brėžinio Nr.");
        value(d, c1 + 1.5, tbY + 12, s.info(Info.DRAWING_NO), 39);
        label(d, c1 + 1.5, tbY + 6.5, "Data");
        value(d, c1 + 1.5, tbY + 2, s.info(Info.DATE), 39);
        label(d, c2 + 1.5, tbY + 17, "Lapas / lapų");
        value(d, c2 + 1.5, tbY + 12, sheetNo + " / " + SHEETS, 39);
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
