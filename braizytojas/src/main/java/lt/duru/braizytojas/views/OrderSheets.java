package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.cutlist.CutList.Kind;
import lt.duru.braizytojas.cutlist.OrderSummary;
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Prim.Xf;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Order.Rate;
import lt.duru.braizytojas.util.Fmt;

/**
 * Gamybos užsakymo lapai (A4, po dvi pozicijas lape) ir medžiagų suvestinė – kaip įmonėje naudojamas
 * užsakymo dokumentas: gamybos etapų žymų lentelė, eskizas „Vaizdas iš varstymo pusės“, detalių lentelė,
 * furnitūros pastabos.
 */
public final class OrderSheets {
    static final double X0 = SheetLayout.FRAME_L + 2, X1 = 203, W = X1 - X0;
    static final String[] STAGES = {"Priėmimo data", "Užsakymas gautas", "Mechaninis cechas", "Kada įvykdyti",
        "Gauta į apdailos barą", "Kada įvykdyti", "Kaustymas", "Paduota į sandėlį", "Pagaminimo data"};
    static final double TXT = 2.6, SMALL = 2.2;

    /** Pozicijos bloko viršus, pusės lapo aukštis ir žemiausia teksto eilutė (po ja – lapo numeris). */
    private static final double TOP = 246, HALF = 120, BOTTOM = 8;

    /** Dar neišspausdintos pozicijos detalės ir pastabos. */
    private record Rest(List<Item> rows, List<String> lines) {
        boolean isEmpty() {
            return rows.isEmpty() && lines.isEmpty();
        }
    }

    /** Pozicijos blokas: eskizo primityvai ir tai, kas netilpo. */
    private record Block(List<Prim> sketch, Rest rest) {
    }

    /** Medžiagų suvestinės lapo pavadinimas. */
    public static final String SUMMARY = "Medžiagų suvestinė";

    private OrderSheets() {
    }

    /** Visi užsakymo lapai: užsakymo lapai, medžiagų suvestinė ir kiekvienos pozicijos gamybos brėžiniai. */
    public static List<Sheet> allSheets(Order o) {
        List<Sheet> all = new ArrayList<>(build(o));
        for (Position pos : o.positions()) all.addAll(SheetLayout.build(pos.spec()).sheets());
        return all;
    }

    /** Visi užsakymo lapai: pozicijų lapai ir medžiagų suvestinė. */
    public static List<Sheet> build(Order o) {
        // Dvi pozicijos lape, jei abi telpa į savo puslapio pusę; didesnė (daug langų, pastabų) gauna visą lapą, o
        // netelpančios detalės ir pastabos perkeliamos į tęsinio lapą
        List<Drawing> pages = new ArrayList<>();
        List<List<Prim>> sketches = new ArrayList<>();
        boolean half = false; // paskutinio lapo apatinė pusė laisva
        for (Position pos : o.positions()) {
            boolean small = block(new Drawing(1), pos, TOP, TOP - HALF + 4).rest().isEmpty();
            if (half && small) {
                Drawing d = pages.get(pages.size() - 1);
                d.line(X0, TOP - HALF + 2, X1, TOP - HALF + 2, THIN);
                sketches.get(sketches.size() - 1).addAll(block(d, pos, TOP - HALF, BOTTOM).sketch());
                half = false;
                continue;
            }
            Drawing d = new Drawing(1);
            Block b = block(d, pos, TOP, small ? TOP - HALF + 4 : BOTTOM);
            pages.add(d);
            sketches.add(new ArrayList<>(b.sketch()));
            half = small;
            for (Rest rest = b.rest(); !rest.isEmpty();) {
                Drawing more = new Drawing(1);
                more.text(X0, TOP - 4, 4, pos.mark() + "   " + pos.qty() + " vnt. (tęsinys)", Align.LEFT, 0, true);
                rest = details(more, rest, pos.qty(), X0, TOP - 12, BOTTOM);
                pages.add(more);
                sketches.add(new ArrayList<>());
            }
        }
        List<Drawing> sums = summary(o);
        int total = pages.size() + sums.size();
        List<Sheet> out = new ArrayList<>();
        for (int i = 0; i < pages.size(); i++) {
            header(pages.get(i), o, i + 1, total);
            List<Prim> prims = sketches.get(i);
            prims.addAll(pages.get(i).prims());
            out.add(new Sheet("Užsakymas " + o.number() + " – " + (i + 1), Sheet.A4_W, Sheet.A4_H, prims));
        }
        for (int i = 0; i < sums.size(); i++) {
            sums.get(i).text(X1, 3, 2.5, "- " + (pages.size() + i + 1) + " / " + total + " -", Align.RIGHT);
            out.add(new Sheet(i == 0 ? SUMMARY : SUMMARY + " (tęsinys)", Sheet.A4_W, Sheet.A4_H, sums.get(i).prims()));
        }
        return out;
    }

    /** Lapo viršus: gamybos etapų lentelė, užsakymo numeris ir terminas. */
    static void header(Drawing d, Order o, int page, int pages) {
        d.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
        double top = 290, headH = 9, signH = 8;
        double cw = W / STAGES.length;
        d.rect(X0, top - headH - signH, W, headH + signH, CONTOUR);
        d.line(X0, top - headH, X1, top - headH, THIN);
        for (int i = 0; i < STAGES.length; i++) {
            double x = X0 + cw * i;
            if (i > 0) d.line(x, top - headH - signH, x, top, THIN);
            List<String> lines = SheetLayout.wrap(STAGES[i], cw - 1.5, 1.8);
            for (int j = 0; j < lines.size() && j < 3; j++) {
                d.text(x + cw / 2, top - 2.8 - j * 2.4, 1.8, lines.get(j), Align.CENTER);
            }
        }
        double y = top - headH - signH - 8;
        d.text(X0, y, 4.5, "Užsakymas " + o.number() + "   (" + o.totalQty() + " vnt.)", Align.LEFT, 0, true);
        d.text(X0, y - 6, 3.2, "Terminas: " + o.deadline(), Align.LEFT);
        d.text(X1, 3, 2.5, "- " + page + " / " + pages + " -", Align.RIGHT);
    }

    /** Vienos pozicijos blokas nuo {@code top} iki {@code limit} (žemiausios teksto eilutės). */
    private static Block block(Drawing d, Position pos, double top, double limit) {
        DoorSpec s = pos.spec();
        DoorGeometry g = DoorGeometry.of(s);
        List<Item> items = CutList.build(s);
        d.text(X0, top - 4, 4, pos.mark() + "   " + pos.qty() + " vnt.", Align.LEFT, 0, true);

        // Eskizas kairėje
        Drawing sk = sketch(s, g);
        Bounds b = sk.bounds();
        double boxX0 = X0, boxX1 = X0 + 62, boxTop = top - 12, boxBottom = top - 108;
        double k = Math.max(b.width() / (boxX1 - boxX0), b.height() / (boxTop - boxBottom));
        double kk = Math.ceil(k / 5) * 5;
        Drawing scaled = sketch(s, g, kk);
        Bounds sb = scaled.bounds();
        double ox = (boxX0 + boxX1) / 2 - (sb.minX + sb.maxX) / 2 / kk;
        double oy = boxTop - sb.maxY / kk;
        List<Prim> prims = new ArrayList<>(scaled.transformed(new Xf(kk, ox, oy)));
        double sketchBottom = sb.minY / kk + oy;
        d.text((boxX0 + boxX1) / 2, sketchBottom - 6, 3.2, "Vaizdas iš varstymo pusės", Align.CENTER);

        // Tekstas ir detalių lentelė dešinėje
        double x = X0 + 68, y = top - 16;
        String type = s.info(Info.DOOR_TYPE);
        String species = s.info(Info.SPECIES);
        if (!species.isBlank() && !type.contains(species)) type = type + ", " + species;
        for (String part : SheetLayout.wrap("Tipas: " + type, X1 - x, 3.4)) {
            d.text(x, y, 3.4, part, Align.LEFT);
            y -= 4.6;
        }
        y -= 0.4;
        d.text(x, y, 3.4, SheetLayout.fit("Spalva: " + s.info(Info.FINISH), X1 - x, 3.4), Align.LEFT);
        y -= 4.2;
        if (s.architraves() != Architraves.NONE) {
            d.text(x, y, SMALL, "Apvadai varčios pusėje: " + s.jointA().degrees + " laipsn.", Align.LEFT);
            y -= 3;
            if (s.architraves() == Architraves.BOTH) {
                d.text(x, y, SMALL, "Apvadai kitoje pusėje: " + s.jointB().degrees + " laipsn.", Align.LEFT);
                y -= 3;
            }
        }
        List<String> lines = new ArrayList<>();
        if (!s.info(Info.SEALS).isBlank()) lines.add(s.info(Info.SEALS));
        if (s.doubleDoor()) {
            DoorGeometry gp = DoorGeometry.of(s.main().otherLeaf());
            lines.add("Dvivėrės: aktyvioji varčia " + Fmt.mm(g.leafFullH()) + "×" + Fmt.mm(g.leafW()) + ", pasyvioji "
                    + Fmt.mm(gp.leafFullH()) + "×" + Fmt.mm(gp.leafW()) + (s.falc() ? "  (apifrezuoti matmenys)" : "")
                    + "; susitikimo krašte falcas " + Fmt.mm(DoorGeometry.meetingLap(s)) + "×" + Fmt.mm(g.leafT() / 2) + " mm");
        } else {
            lines.add("Varčia " + Fmt.mm(g.leafFullH()) + "×" + Fmt.mm(g.leafW()) + (s.falc() ? "  (apifrezuotas matmuo)" : "")
                    + (g.custom() ? ", laisvo kontūro" : g.arched() ? ", arka – pakilimas " + Fmt.mm(g.archRise()) : ""));
        }
        for (Item it : items) {
            if (it.kind() == Kind.MACHINING) lines.add(it.name() + ": " + it.note());
            if (it.kind() == Kind.PANEL || it.kind() == Kind.GLASS) {
                // Filingų ir stiklų matmenys – lentelėje; čia – medžiaga
                lines.add(it.name() + ": " + it.material());
            }
            if (OrderSummary.isBead(it) || OrderSummary.isDecorBead(it)) {
                lines.add(it.name() + " " + it.profile() + ":  " + Fmt.mm(it.length()) + " mm × " + it.qty() * pos.qty() + " vnt.");
            }
        }
        OrderSummary.beadsByProfile(items, pos.qty()).forEach((profile, m) -> lines.add(String.format(
                java.util.Locale.forLanguageTag("lt"), "Stiklajuosčių %s iš viso: %.2f m", profile, m)));
        OrderSummary.decorBeadsByProfile(items, pos.qty()).forEach((profile, m) -> lines.add(String.format(
                java.util.Locale.forLanguageTag("lt"), "Dekoratyvinių stiklajuosčių %s iš viso: %.2f m", profile, m)));
        lines.addAll(hardwareLines(s));
        return new Block(prims, details(d, new Rest(tableRows(items), lines), pos.qty(), x, y - 1, limit));
    }

    /** Detalių lentelė ir pastabos iki {@code limit}; grąžina, kas netilpo. */
    private static Rest details(Drawing d, Rest r, int qty, double x, double y, double limit) {
        if (!r.rows().isEmpty()) {
            int fit = Math.min(r.rows().size(), Math.max(0, (int) Math.floor((y - limit) / ROW_H + 1e-9)));
            if (fit > 0) y = partsTable(d, r.rows().subList(0, fit), qty, x, y);
            if (fit < r.rows().size()) return new Rest(r.rows().subList(fit, r.rows().size()), r.lines());
        }
        for (int i = 0; i < r.lines().size(); i++) {
            List<String> parts = SheetLayout.wrap(r.lines().get(i), X1 - x, TXT);
            // Pastaba neskaidoma tarp lapų
            if (y - (parts.size() - 1) * 3.5 < limit) return new Rest(List.of(), r.lines().subList(i, r.lines().size()));
            for (String part : parts) {
                d.text(x, y, TXT, part, Align.LEFT);
                y -= 3.5;
            }
        }
        return new Rest(List.of(), List.of());
    }

    /** Furnitūros ir gamybos pastabos, kaip užsakymo lape. */
    static List<String> hardwareLines(DoorSpec s) {
        List<String> l = new ArrayList<>();
        if (!s.info(Info.HANDLE_MODEL).isBlank()) l.add(s.info(Info.HANDLE_MODEL));
        String lock = s.info(Info.LOCK_MODEL);
        l.add("spyna " + (lock.isBlank() ? Fmt.lowerFirst(s.lockType().label) : lock));
        if (s.lockType() == LockType.WC) l.add("WC suktukas");
        String hm = s.info(Info.HINGE_MODEL);
        l.add(Fmt.lowerFirst(s.hingeType().label.replaceAll(" \\(.*\\)", "")) + " vyriai"
                + (hm.isBlank() ? "" : " " + hm) + " (" + s.hingeCount() * (s.doubleDoor() ? 2 : 1) + " vnt."
                + (s.doubleDoor() ? ", po " + s.hingeCount() + " kiekvienai varčiai" : "") + ")");
        if (s.doubleDoor()) {
            l.add("pasyviojoje varčioje: 2 įleidžiami špingaletai, spynos priešplokštė"
                    + (s.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY ? ", netikra rankena" : ""));
        }
        if (!s.hingeHeights().isEmpty()) {
            l.add("vyrių apačios nuo varčios apačios: "
                    + String.join(" / ", s.hingeHeights().stream().map(Fmt::mm).toList()) + " mm");
        }
        for (String n : s.info(Info.NOTES).split(";")) {
            if (!n.isBlank()) l.add(n.trim());
        }
        return l;
    }

    /** Užsakymo lapo lentelės eilutės: staktos, apvadų, varčios, filingų ir stiklų ruošiniai. */
    private static List<Item> tableRows(List<Item> items) {
        return items.stream()
                .filter(i -> i.kind() == Kind.FRAME || i.kind() == Kind.ARCHITRAVE
                        || (i.kind() == Kind.LEAF_PART && i.name().startsWith("Varčios"))
                        || i.kind() == Kind.PANEL || i.kind() == Kind.GLASS)
                .toList();
    }

    private static final double ROW_H = 3.9;

    /** Detalių lentelė: pavadinimas, profilis, ilgis, kiekis (su durų kiekiu); grąžina apačios y. */
    private static double partsTable(Drawing d, List<Item> rows, int doorQty, double x, double top) {
        double[] cols = {58, 22, 19, 14};
        double rh = ROW_H;
        double w = 0;
        for (double c : cols) w += c;
        double bottom = top - rh * rows.size();
        d.rect(x, bottom, w, top - bottom, CONTOUR);
        double cx = x;
        for (int c = 0; c < cols.length - 1; c++) {
            cx += cols[c];
            d.line(cx, bottom, cx, top, THIN);
        }
        for (int i = 0; i < rows.size(); i++) {
            Item it = rows.get(i);
            double yb = top - rh * (i + 1);
            if (i > 0) d.line(x, yb + rh, x + w, yb + rh, THIN);
            double ty = yb + 1.1;
            d.text(x + 1, ty, SMALL, SheetLayout.fit(it.name(), cols[0] - 2, SMALL), Align.LEFT);
            d.text(x + cols[0] + cols[1] - 1, ty, SMALL, it.profile(), Align.RIGHT);
            d.text(x + cols[0] + cols[1] + cols[2] - 1, ty, SMALL, Fmt.mm(it.length()), Align.RIGHT);
            d.text(x + w - 1, ty, SMALL, it.qty() * doorQty + " vnt.", Align.RIGHT);
        }
        return bottom - 4.5;
    }

    /** Durų eskizas, sutalpintas į lapo stačiakampį (mm), centruotas horizontaliai ir prilygintas viršui. */
    public static List<Prim> fitSketch(DoorSpec s, double x0, double x1, double top, double bottom) {
        DoorGeometry g = DoorGeometry.of(s);
        Bounds b = sketch(s, g).bounds();
        double k = Math.max(b.width() / (x1 - x0), b.height() / (top - bottom));
        double kk = Math.ceil(k / 5) * 5;
        Drawing scaled = sketch(s, g, kk);
        Bounds sb = scaled.bounds();
        double ox = (x0 + x1) / 2 - (sb.minX + sb.maxX) / 2 / kk;
        double oy = top - sb.maxY / kk;
        return scaled.transformed(new Xf(kk, ox, oy));
    }

    /** Eskizas modelio koordinatėmis, pradinis mastelis įvertinti dydį. */
    static Drawing sketch(DoorSpec s, DoorGeometry g) {
        return sketch(s, g, 30);
    }

    /** Supaprastintas priekinis vaizdas su pagrindiniais matmenimis (kaip užsakymo eskize). */
    static Drawing sketch(DoorSpec s, DoorGeometry g, double k) {
        Drawing d = new Drawing(k);
        double w = g.frameW(), h = g.frameH(), p = g.profile();
        if (g.shaped()) {
            d.outline(g.frameOutline(), CONTOUR, true);
            d.outline(g.frameOffset(p), s.falc() ? HIDDEN : THIN, true);
            if (!g.pair()) d.outline(g.leafOutline(), CONTOUR, false);
        } else {
            d.polyline(CONTOUR, 0, 0, 0, h, w, h, w, 0);
            d.polyline(s.falc() ? HIDDEN : THIN, p, 0, p, h - p, w - p, h - p, w - p, 0);
        }
        for (DoorSpec ls : s.leafSpecs()) sketchLeaf(d, ls, DoorGeometry.of(ls));
        d.line(-d.paper(3), 0, w + d.paper(3), 0, CONTOUR);

        // Matmenys: plotis viršuje, aukštis šone, staktos profilis ir tarpas iki grindų
        boolean wins = !s.windows().isEmpty();
        double[] all = FrontView.windowsBounds(s, 0, 0, w, h);
        // Su langais: durų plotis – po grindimis, aukštis – už langų
        d.dimH(0, wins ? 0 : h, w, wins ? 0 : h, wins ? -d.paper(6) : h + d.paper(6), null);
        double side = g.hingeLeft() ? all[2] + d.paper(6) : all[0] - d.paper(6);
        d.dimV(g.hingeLeft() ? w : 0, 0, g.hingeLeft() ? w : 0, h, side, null);
        // Staktos profilio plotis – šalia rėmo (kairėje, dešinėje ir po viršumi), jei ten nėra lango
        if (all[0] > -0.5) d.text(-d.paper(1), h * 0.62, 2.4, Fmt.mm(p), Align.RIGHT, 0, true);
        if (all[2] < w + 0.5) d.text(w + d.paper(1), h * 0.38, 2.4, Fmt.mm(p), Align.LEFT, 0, true);
        d.text(w / 2, h - p - d.paper(3.2), 2.4, Fmt.mm(p), Align.CENTER, 0, true);
        d.text(w / 2 - d.paper(10), d.paper(1), 2.4, Fmt.mm(g.gapFloor()), Align.CENTER, 0, true);
        if (!s.windows().isEmpty()) {
            // Langai: stakta, stiklas, matmenys viduje; bendri gaminio matmenys – toliau
            for (int i = 0; i < s.windows().size(); i++) {
                lt.duru.braizytojas.model.WindowUnit u = s.windows().get(i);
                d.outline(u.outline(), CONTOUR, u.y() < 0.5);
                d.outline(u.opening(), THIN, false);
                for (double[] l : lt.duru.braizytojas.model.GlassBars.edges(u.barPieces())) d.line(l[0], l[1], l[2], l[3], THIN);
                double cx = u.x() + u.w() / 2, cy = u.y() + u.h() / 2;
                String size = Fmt.mm(u.w()) + "×" + Fmt.mm(u.h());
                boolean narrow = u.w() / d.k() < size.length() * 1.6;
                d.text(cx, cy + d.paper(narrow ? 8 : 1), 2.4, "L" + (i + 1), Align.CENTER, 0, true);
                d.text(narrow ? cx + d.paper(0.8) : cx, cy - d.paper(narrow ? 2 : 3), 2.2, size, Align.CENTER, narrow ? 90 : 0, false);
            }
            d.line(Math.min(-d.paper(3), all[0] - d.paper(3)), 0, Math.max(w + d.paper(3), all[2] + d.paper(3)), 0, CONTOUR);
            double top = Math.max(h + d.paper(12), all[3] + d.paper(6));
            d.dimH(all[0], all[3], all[2], all[3], top, null);
            if (all[3] > h + 0.5) d.dimV(g.hingeLeft() ? all[2] : all[0], 0, g.hingeLeft() ? all[2] : all[0], all[3],
                    side + (g.hingeLeft() ? 1 : -1) * d.paper(6), null);
        }
        return d;
    }

    /** Eskizo varčia: kontūras (dvivėrėse – matoma dalis), dizainas, karkasas, varstymo trikampis ir rankena. */
    private static void sketchLeaf(Drawing d, DoorSpec s, DoorGeometry g) {
        if (g.pair()) {
            d.outline(g.visibleOutline(), CONTOUR, false);
        } else if (!g.shaped()) {
            d.rect(g.leafLeft(), g.leafBottom(), g.leafW(), g.leafH(), CONTOUR);
        }
        if (s.freeDesign()) {
            // Eskize – tik elementų kontūrai (grioveliai – centro linija)
            for (lt.duru.braizytojas.model.DesignElement e : s.design()) {
                lt.duru.braizytojas.drawing.DesignShapes.outline(d, e, g.leafLeft(), g.leafBottom(), 0, THIN);
                if (e.attrs().beads() && !e.barPieces().isEmpty()) {
                    lt.duru.braizytojas.drawing.DesignShapes.outline(d, e, g.leafLeft(), g.leafBottom(), e.attrs().beadW(), THIN);
                }
                lt.duru.braizytojas.drawing.DesignShapes.bars(d, e, g.leafLeft(), g.leafBottom(), THIN);
            }
        }
        LeafFrame.draw(d, s, g, THIN); // karkaso lentos ir filingai
        // Varstymo trikampis: viršūnė – rankenos pusėje, pagrindas – vyrių pusėje.
        LineStyle tri = g.reverse() ? HIDDEN : THIN;
        double mid = g.leafBottom() + g.leafH() / 2;
        double he = g.hingeLeft() ? g.visLeft() : g.visRight(), oe = g.hingeLeft() ? g.visRight() : g.visLeft();
        d.line(he, g.leafBottom(), oe, mid, tri);
        d.line(he, g.leafTop(), oe, mid, tri);
        // Rankena ir rakto anga (pasyviojoje – tik netikra rankena)
        boolean handle = !g.passive() || s.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY;
        double dir = g.hingeLeft() ? -1 : 1;
        if (handle) d.line(g.handleX(), g.handleY(), g.handleX() + dir * 120, g.handleY(), CONTOUR);
        if (!g.passive() && (s.lockType() == LockType.RAKTAS || s.lockType() == LockType.CILINDRINE)) {
            d.circle(g.handleX(), g.lockY(), 18, THIN);
        }
    }

    /** Medžiagų suvestinė ir ruošinių lentelė (daug pozicijų – keli lapai), be lapų numerių. */
    private static List<Drawing> summary(Order o) {
        Drawing d = new Drawing(1);
        d.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
        OrderSummary.Result r = OrderSummary.build(o);
        double y = 284;
        d.text(X0, y, 5, "MEDŽIAGŲ SUVESTINĖ", Align.LEFT, 0, true);
        d.text(X1, y, 3.2, "Užsakymas " + o.number(), Align.RIGHT);
        y -= 10;

        // Medžiagos
        double[] cols = {120, 30, 20};
        double tw = cols[0] + cols[1] + cols[2];
        double rh = 5.5;
        List<OrderSummary.Material> mats = r.materials();
        double top = y, bottom = y - rh * (mats.size() + 1);
        d.rect(X0, bottom, tw, top - bottom, CONTOUR);
        d.line(X0 + cols[0], bottom, X0 + cols[0], top, THIN);
        d.line(X0 + cols[0] + cols[1], bottom, X0 + cols[0] + cols[1], top, THIN);
        d.text(X0 + 1.5, top - rh + 1.6, TXT, "Pavadinimas", Align.LEFT, 0, true);
        d.text(X0 + cols[0] + cols[1] - 1.5, top - rh + 1.6, TXT, "Kiekis", Align.RIGHT, 0, true);
        d.text(X0 + tw - 1.5, top - rh + 1.6, TXT, "Mat. vnt.", Align.RIGHT, 0, true);
        for (int i = 0; i < mats.size(); i++) {
            double yb = top - rh * (i + 2);
            d.line(X0, yb + rh, X0 + tw, yb + rh, THIN);
            OrderSummary.Material m = mats.get(i);
            d.text(X0 + 1.5, yb + 1.6, TXT, SheetLayout.fit(m.name(), cols[0] - 3, TXT), Align.LEFT);
            d.text(X0 + cols[0] + cols[1] - 1.5, yb + 1.6, TXT, String.format(java.util.Locale.forLanguageTag("lt"), "%.2f", m.amount()), Align.RIGHT);
            d.text(X0 + tw - 1.5, yb + 1.6, TXT, m.unit(), Align.RIGHT);
        }
        y = bottom - 8;
        d.text(X0, y, 3.2, String.format(java.util.Locale.forLanguageTag("lt"),
                "VISO %.2f kv.m. durų (%d vnt.), %.2f kv.m. dažomas plotas", r.areaM2(), o.totalQty(), r.paintedM2()),
                Align.LEFT, 0, true);
        for (Map.Entry<String, Double> e : r.woodM3BySpecies().entrySet()) {
            y -= 5;
            d.text(X0, y, 3.2, String.format(java.util.Locale.forLanguageTag("lt"), "%s: %.3f m³", e.getKey(), e.getValue()),
                    Align.LEFT, 0, true);
        }
        y -= 5;
        d.text(X0, y, SMALL, String.format(java.util.Locale.forLanguageTag("lt"),
                "Sąnaudos: dažai %.2f l/m², impregnatorius %.3f l/m², gruntas %.2f l/m²; tarpinių atsarga %.0f %%; "
                        + "medienos išeigos koef. %.2f.", o.rate(Rate.PAINT), o.rate(Rate.IMPREGNANT), o.rate(Rate.PRIMER),
                o.rate(Rate.SEAL_RESERVE), o.rate(Rate.WOOD_YIELD)), Align.LEFT);

        // Ruošinių suvestinė pagal pozicijas
        y -= 12;
        d.text(X0, y, 3.5, "RUOŠINIŲ SUVESTINĖ", Align.LEFT, 0, true);
        y -= 3;
        String[] head = {"Pozicija", "Staktos viršus", "vnt.", "Staktos šonas", "vnt.", "Varčios skersinis", "vnt.",
            "Varčios šonas", "vnt."};
        double[] bc = {25, 26, 12, 26, 12, 26, 12, 26, 12};
        double bt = y, bh = 5;
        // Eilutės: viena pozicijai, dvivėrėms – kiekvienai varčiai (stakta – pirmoje)
        List<String[]> table = new ArrayList<>();
        for (int i = 0; i < o.size(); i++) {
            Position p = o.position(i);
            List<Item> all = CutList.build(p.spec());
            List<String> tags = p.spec().doubleDoor() ? List.of(" (aktyvioji)", " (pasyvioji)") : List.of("");
            for (String tag : tags) {
                List<Item> items = all.stream().filter(it -> !it.name().startsWith("Varčios") || it.name().endsWith(tag)).toList();
                boolean first = tag.equals(tags.get(0));
                table.add(new String[] {o.number() + "-" + p.mark() + (tag.isEmpty() ? "" : tag.contains("aktyv") ? " A" : " P"),
                    first ? len(OrderSummary.lengthOf(items, "Staktos viršus")) : "–",
                    first ? qty(OrderSummary.qtyOf(items, "Staktos viršus", p.qty())) : "–",
                    first ? len(OrderSummary.lengthOf(items, "Staktos šonas")) : "–",
                    first ? qty(OrderSummary.qtyOf(items, "Staktos šonas", p.qty())) : "–",
                    len(OrderSummary.lengthOf(items, "Varčios viršus")),
                    qty(OrderSummary.qtyOf(items, "Varčios viršus", p.qty()) + OrderSummary.qtyOf(items, "Varčios apačia", p.qty())
                            + OrderSummary.qtyOf(items, "Varčios vidurys", p.qty())),
                    len(OrderSummary.lengthOf(items, "Varčios šonas")), qty(OrderSummary.qtyOf(items, "Varčios šonas", p.qty()))});
            }
        }
        List<Drawing> out = new ArrayList<>();
        out.add(d);
        for (int from = 0; from < table.size();) {
            // Tiek eilučių, kiek telpa iki lapo numerio (su antrašte); likusios – tęsinio lape
            int n = Math.min(table.size() - from, (int) Math.floor((bt - BOTTOM) / bh + 1e-9) - 1);
            if (n > 0) {
                blanksTable(d, head, bc, table.subList(from, from + n), bt, bh);
                from += n;
            }
            if (from < table.size()) {
                d = new Drawing(1);
                d.rect(1, 1, Sheet.A4_W - 2, Sheet.A4_H - 2, THIN);
                d.text(X0, 284, 3.5, "RUOŠINIŲ SUVESTINĖ (tęsinys)", Align.LEFT, 0, true);
                d.text(X1, 284, 3.2, "Užsakymas " + o.number(), Align.RIGHT);
                out.add(d);
                bt = 279;
            }
        }
        return out;
    }

    /** Ruošinių lentelė su antrašte nuo {@code bt} žemyn. */
    private static void blanksTable(Drawing d, String[] head, double[] bc, List<String[]> rows, double bt, double bh) {
        double bw = 0;
        for (double c : bc) bw += c;
        int n = rows.size();
        double bb = bt - bh * (n + 1);
        d.rect(X0, bb, bw, bt - bb, CONTOUR);
        double cx = X0;
        for (int c = 0; c < bc.length; c++) {
            d.text(cx + bc[c] / 2, bt - bh + 1.5, 1.9, head[c], Align.CENTER, 0, true);
            cx += bc[c];
            if (c < bc.length - 1) d.line(cx, bb, cx, bt, THIN);
        }
        for (int i = 0; i < n; i++) {
            double yb = bt - bh * (i + 2);
            d.line(X0, yb + bh, X0 + bw, yb + bh, THIN);
            String[] cells = rows.get(i);
            cx = X0;
            for (int c = 0; c < bc.length; c++) {
                if (c == 0) d.text(cx + 1, yb + 1.5, SMALL, cells[c], Align.LEFT);
                else d.text(cx + bc[c] - 1.5, yb + 1.5, SMALL, cells[c], Align.RIGHT);
                cx += bc[c];
            }
        }
    }

    private static String len(double v) {
        return v > 0 ? Fmt.mm(v) : "–";
    }

    private static String qty(int q) {
        return q > 0 ? String.valueOf(q) : "–";
    }
}
