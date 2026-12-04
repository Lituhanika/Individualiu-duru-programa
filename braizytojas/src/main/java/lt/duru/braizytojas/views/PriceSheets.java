package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order.OfferDoors;
import lt.duru.braizytojas.model.Order.Position;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.price.Pricing.PositionPrice;
import lt.duru.braizytojas.price.Pricing.Result;
import lt.duru.braizytojas.util.Fmt;

/**
 * Komercinio pasiūlymo lapai (A4, stati), pasirinktinai su durų eskizais.
 * Daug pozicijų – keli lapai, lentelės antraštė kartojama.
 */
public final class PriceSheets {
    static final double X0 = 22, W = 181, TOP = 286, BOTTOM = 14;
    static final double TEXT = 2.6, SMALL = 2.3, LH = 3.5;
    /** Įmonės logotipas (PNG iš programos išteklių) ir jo aukštis lape, mm; {@code null} – be logotipo. */
    public static final byte[] LOGO = resource("logotipas.png");
    public static final double LOGO_H = 10, LOGO_RATIO = ratio(LOGO, 5);
    /** Sertifikatų ženklai (NDVK, CE, „Stipriausi Lietuvoje“) po logotipu. */
    public static final byte[] CERTS = resource("sertifikatai.png");
    public static final double CERTS_H = 9, CERTS_RATIO = ratio(CERTS, 3.9);
    /** QR kodas dešinėje viršuje (jei programos ištekliuose yra {@code qr.png}). */
    public static final byte[] QR = resource("qr.png");
    public static final double QR_H = 22;
    /** Šūkis šalia logotipo pasiūlymo pirmame lape. */
    public static final String[] SLOGAN = {"Jau 30 metų pildome", "klientų norus ir svajones.",
        "Tikimės, kad ir Jums, darbus ir svajones", "padėsime paversti realybe.", "Ačiū, kad renkatės mūsų įmonę!"};
    /** Įmonės pristatymas po pasiūlymo antrašte. */
    public static final String INTRO = "Dėkojame, kad domitės mūsų įmonės UAB „P. Varkojis ir Ko“ gaminamais medienos gaminiais. "
            + "Esame viena didžiausių ir pažangiausių medinių langų ir durų gamintojų Lietuvoje. Savo produkciją eksportuojame "
            + "į kitas ES šalis ir ženkliname CE atitikties ženklu. Mūsų gaminių kokybę patvirtina KTU ASI Statybinės fizikos "
            + "laboratorijos bandymai, Statybos produkcijos sertifikavimo centro ir Norvegijos NDVK sertifikatai. Savo gaminius "
            + "gaminame iš medienos, turinčios FSC sertifikatą, užtikrinantį atsakingą miškų tvarkymą. Esame finansiškai patikima "
            + "ir aukštais kredito reitingais vertinama įmonė, kuriai yra suteiktas „Stipriausi Lietuvoje“ sertifikatas.";
    /** Svetainės kiekvieno pasiūlymo lapo apačioje kairėje. */
    public static final String[] FOOTER = {"www.varkojis.com", "evarkojis.lt"};

    private static byte[] resource(String name) {
        try (java.io.InputStream in = PriceSheets.class.getResourceAsStream("/lt/duru/braizytojas/" + name)) {
            return in == null ? null : in.readAllBytes();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private static double ratio(byte[] png, double def) {
        try {
            java.awt.image.BufferedImage bi = png == null ? null : javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png));
            return bi == null ? def : (double) bi.getWidth() / bi.getHeight();
        } catch (java.io.IOException e) {
            return def;
        }
    }

    private PriceSheets() {
    }

    // ---------- Puslapiavimas ----------

    /** Lapų rinkinys su žymekliu {@code y} ir lentelės antrašte, kartojama naujame lape. */
    private static final class Pager {
        final String title;
        final String subtitle;
        /** Pirmo lapo eilutės po logotipu (data, braižė, pasiūlymo nr.); {@code null} – paprasta antraštė. */
        final List<String> firstLines;
        final List<Drawing> pages = new ArrayList<>();
        Drawing d;
        double y;
        double[] cols;
        String[] head;
        boolean[] right;

        Pager(String title, String subtitle, List<String> firstLines) {
            this.title = title;
            this.subtitle = subtitle;
            this.firstLines = firstLines;
            newPage();
        }

        /** Pasiūlymo pirmo lapo viršus: logotipas su sertifikatais, šūkis, QR, data ir numeris, antraštė per vidurį. */
        private void firstHead() {
            d.image(X0, TOP - LOGO_H + 1, LOGO_H * LOGO_RATIO, LOGO_H, LOGO);
            double below = TOP - LOGO_H + 1;
            if (CERTS != null) {
                below -= 2 + CERTS_H;
                d.image(X0 + 0.8, below, CERTS_H * CERTS_RATIO, CERTS_H, CERTS);
            }
            double sx = X0 + LOGO_H * LOGO_RATIO + 6, sh = 2.8;
            for (int i = 0; i < SLOGAN.length; i++) d.text(sx, TOP - 2.5 - i * 4.3, sh, SLOGAN[i], Align.LEFT, 0, i == 0);
            if (QR != null) d.image(X0 + W - QR_H, TOP - QR_H + 1, QR_H, QR_H, QR);
            double ty = Math.min(below, TOP - 22) - 6;
            for (String l : firstLines) {
                d.text(X0, ty, TEXT, l, Align.LEFT);
                ty -= 4.5;
            }
            ty -= 3;
            d.text(X0 + W / 2, ty, 4.5, title, Align.CENTER, 0, true);
            y = ty - 4;
        }

        void newPage() {
            d = new Drawing(1);
            pages.add(d);
            d.rect(X0 - 4, 6, W + 8, Sheet.A4_H - 12, THIN);
            d.text(X0, 11.5, SMALL, FOOTER[0], Align.LEFT);
            d.text(X0, 8.2, SMALL, FOOTER[1], Align.LEFT);
            if (firstLines != null && pages.size() == 1 && LOGO != null) {
                firstHead();
                return;
            }
            double top = TOP;
            if (LOGO != null) {
                // Įmonės logotipas viršuje kairėje, numeris ir data – dešinėje
                d.image(X0, TOP - LOGO_H + 1, LOGO_H * LOGO_RATIO, LOGO_H, LOGO);
                d.text(X0 + W, TOP - 5, TEXT, subtitle, Align.RIGHT);
                top = TOP - 13;
                d.text(X0, top - 4, 5.5, title, Align.LEFT, 0, true);
            } else {
                d.text(X0, TOP - 4, 5.5, title, Align.LEFT, 0, true);
                d.text(X0 + W, TOP - 4, TEXT, subtitle, Align.RIGHT);
            }
            d.line(X0, top - 7, X0 + W, top - 7, CONTOUR);
            y = top - 12;
            if (pages.size() > 1 && cols != null) tableHead();
        }

        /** Užtikrina vietą {@code h} mm; jei netelpa – naujas lapas. */
        void need(double h) {
            if (y - h < BOTTOM) newPage();
        }

        void table(double[] cols, String[] head, boolean[] right) {
            this.cols = cols;
            this.head = head;
            this.right = right;
            need(16);
            tableHead();
        }

        void tableHead() {
            double h = 7;
            d.line(X0, y, X0 + W, y, CONTOUR);
            double x = X0;
            for (int c = 0; c < cols.length; c++) {
                double tx = right[c] ? x + cols[c] - 1.5 : x + 1.5;
                d.text(tx, y - h + 2.3, SMALL, head[c], right[c] ? Align.RIGHT : Align.LEFT, 0, true);
                x += cols[c];
            }
            y -= h;
            d.line(X0, y, X0 + W, y, CONTOUR);
        }

        /** Lentelės eilutė; ilgi tekstai laužomi. */
        void row(String[] cells, boolean bold, LineStyle under) {
            List<List<String>> wrapped = new ArrayList<>();
            int lines = 1;
            for (int c = 0; c < cols.length; c++) {
                List<String> l = right[c] ? List.of(cells[c]) : SheetLayout.wrap(cells[c], (cols[c] - 3) * 1.12, SMALL);
                wrapped.add(l);
                lines = Math.max(lines, l.size());
            }
            double h = lines * LH + 2;
            need(h);
            double x = X0;
            for (int c = 0; c < cols.length; c++) {
                for (int i = 0; i < wrapped.get(c).size(); i++) {
                    double ty = y - 1 - SMALL - i * LH;
                    if (right[c]) d.text(x + cols[c] - 1.5, ty, SMALL, wrapped.get(c).get(i), Align.RIGHT, 0, bold);
                    else d.text(x + 1.5, ty, SMALL, wrapped.get(c).get(i), Align.LEFT, 0, bold);
                }
                x += cols[c];
            }
            y -= h;
            if (under != null) d.line(X0, y, X0 + W, y, under);
        }

        /** Pozicijos eilutė su durų eskizu antrajame stulpelyje, šalia aprašymo. */
        void rowWithDoor(String[] cells, DoorSpec s) {
            double descX = X0 + cols[0];
            double picW = 44, picH = 66;
            double textX = descX + picW + 2;
            double textW = cols[1] - picW - 2;
            List<String> desc = SheetLayout.wrap(cells[1], (textW - 3) * 1.12, SMALL);
            double textH = desc.size() * LH + 2;
            double h = Math.max(textH, picH + 3);
            need(h);
            double x = X0;
            for (int c = 0; c < cols.length; c++) {
                double ty = y - 1 - SMALL;
                if (c == 1) {
                    for (int i = 0; i < desc.size(); i++) d.text(textX + 1.5, ty - i * LH, SMALL, desc.get(i), Align.LEFT);
                } else if (right[c]) {
                    d.text(x + cols[c] - 1.5, ty, SMALL, cells[c], Align.RIGHT);
                } else {
                    d.text(x + 1.5, ty, SMALL, cells[c], Align.LEFT);
                }
                x += cols[c];
            }
            double picTop = y - 1.5;
            double px = descX + 1.5;
            for (Prim pr : OrderSheets.fitSketch(s, px, px + picW, picTop, picTop - picH)) d.add(pr);
            y -= h;
            d.line(X0, y, X0 + W, y, THIN);
        }

        /** Visų pozicijų durų eskizai tinkleliu po 3 eilutėje: žymė, kiekis ir angos matmenys virš eskizo. */
        void doorGrid(List<Position> positions) {
            int perRow = 3;
            double cellW = W / perRow, picH = 82, h = 2 * LH + 3 + picH + 6;
            for (int i = 0; i < positions.size(); i += perRow) {
                need(h);
                for (int j = 0; j < perRow && i + j < positions.size(); j++) {
                    Position pos = positions.get(i + j);
                    double cx = X0 + j * cellW + cellW / 2;
                    d.text(cx, y - 1 - TEXT, TEXT, pos.mark() + "   " + pos.qty() + " vnt.", Align.CENTER, 0, true);
                    d.text(cx, y - 1 - TEXT - LH - 0.5, SMALL, "Anga " + Fmt.mm(pos.spec().get(Param.OPENING_W)) + " × "
                            + Fmt.mm(pos.spec().get(Param.OPENING_H)) + " mm", Align.CENTER);
                    double top = y - 2 * LH - 4;
                    for (Prim pr : OrderSheets.fitSketch(pos.spec(), cx - cellW / 2 + 4, cx + cellW / 2 - 4, top, top - picH)) d.add(pr);
                }
                y -= h;
            }
        }

        /** Sumos eilutė dešinėje: pavadinimas ir reikšmė. */
        void total(String label, String value, double h, boolean bold) {
            need(h + 2);
            y -= h + 1.5;
            d.text(X0 + W - 42, y, h, label, Align.RIGHT, 0, bold);
            d.text(X0 + W - 1.5, y, h, value, Align.RIGHT, 0, bold);
        }

        void text(String t, double h, boolean bold) {
            text(t, h, bold, W * 1.12);
        }

        /** Tekstas, laužomas pagal {@code wrapW} (ilgi tekstai su daug plačių raidžių – siauriau). */
        void text(String t, double h, boolean bold, double wrapW) {
            for (String line : SheetLayout.wrap(t, wrapW, h)) {
                need(h + 2);
                y -= h + 1.8;
                d.text(X0, y, h, line, Align.LEFT, 0, bold);
            }
        }

        void gap(double h) {
            y -= h;
        }

        List<Sheet> sheets(String name) {
            List<Sheet> out = new ArrayList<>();
            for (int i = 0; i < pages.size(); i++) {
                Drawing p = pages.get(i);
                p.text(X0 + W, 9, SMALL, "Lapas " + (i + 1) + " / " + pages.size(), Align.RIGHT);
                out.add(new Sheet(name + (pages.size() > 1 ? " " + (i + 1) : ""), Sheet.A4_W, Sheet.A4_H, p.prims()));
            }
            return out;
        }
    }

    // ---------- Komercinis pasiūlymas ----------

    /** Komercinis pasiūlymas klientui: pozicijos su kainomis, nuolaida, PVM ir galutinė suma (be savikainos). */
    public static List<Sheet> offer(Order o) {
        Result r = Pricing.build(o);
        List<String> head = new ArrayList<>();
        head.add(date(o).replace('-', ' '));
        String drafter = info(o, Info.DRAFTER);
        if (!drafter.isBlank()) head.add(drafter);
        head.add("Pasiūlymo nr. " + o.number());
        Pager p = new Pager("KOMERCINIS PASIŪLYMAS", "Nr. " + o.number() + "   " + date(o), head);
        p.text(INTRO, TEXT, false, W * 0.98);
        p.gap(3);
        String client = info(o, Info.CLIENT), project = info(o, Info.PROJECT);
        if (!client.isBlank()) p.text("Užsakovas: " + client, TEXT, false);
        if (!project.isBlank()) p.text("Objektas: " + project, TEXT, false);
        p.text("Siūlome pagaminti individualias duris pagal pateiktus matmenis:", TEXT, false);
        p.gap(3);

        double[] cols = {10, 103, 16, 26, 26};
        p.table(cols, new String[] {"Nr.", "Pozicija ir aprašymas", "Kiekis", "Kaina be PVM", "Suma be PVM"},
                new boolean[] {false, false, true, true, true});
        int n = 0;
        for (PositionPrice pp : r.positions()) {
            Position pos = pp.position();
            String[] cells = {String.valueOf(++n), pos.mark() + " – " + Pricing.describe(pos), pp.qty() + " vnt.",
                Fmt.eur(pp.unitPrice()), Fmt.eur(pp.price())};
            if (o.offerDoors() == OfferDoors.BESIDE) p.rowWithDoor(cells, pos.spec());
            else p.row(cells, false, THIN);
        }
        if (r.install() > 0) {
            p.row(new String[] {String.valueOf(++n), "Montavimas objekte", o.totalQty() + " vnt.",
                Fmt.eur(o.price(PriceItem.INSTALL)), Fmt.eur(r.install())}, false, THIN);
        }
        if (r.delivery() > 0) {
            p.row(new String[] {String.valueOf(++n), "Pristatymas", "1", Fmt.eur(r.delivery()), Fmt.eur(r.delivery())}, false, THIN);
        }
        p.d.line(X0, p.y, X0 + W, p.y, CONTOUR);

        p.gap(2);
        p.total("Suma be PVM:", Fmt.eur(r.subtotal()), TEXT, false);
        if (r.discount() > 0) {
            p.total("Nuolaida " + Fmt.num(o.price(PriceItem.DISCOUNT)) + " %:", "−" + Fmt.eur(r.discount()), TEXT, false);
            p.total("Suma be PVM po nuolaidos:", Fmt.eur(r.net()), TEXT, false);
        }
        p.total("PVM " + Fmt.num(o.price(PriceItem.VAT)) + " %:", Fmt.eur(r.vat()), TEXT, false);
        p.total("IŠ VISO SU PVM:", Fmt.eur(r.total()), 4, true);

        p.gap(8);
        StringBuilder incl = new StringBuilder("Į kainą įskaičiuota: durų gamyba, apdaila, furnitūra");
        if (r.install() > 0) incl.append(", montavimas");
        if (r.delivery() > 0) incl.append(", pristatymas");
        p.text(incl + ".", TEXT, false);
        if (!o.deadline().isBlank()) p.text("Pagaminimo terminas: " + o.deadline() + ".", TEXT, false);
        p.text("Pasiūlymas galioja " + Fmt.mm(o.price(PriceItem.VALID_DAYS)) + " d. nuo pateikimo dienos. Kainos nurodytos eurais.",
                TEXT, false);
        p.gap(10);
        p.text("Pasiūlymą parengė: ______________________________", TEXT, false);
        if (o.offerDoors() == OfferDoors.AFTER) {
            // Durų eskizai – po viso pasiūlymo, naujame lape (be lentelės antraštės)
            p.cols = null;
            p.newPage();
            p.text("Durų eskizai", 4, true);
            p.text("Vaizdas iš varstymo pusės; matmenys – mm.", SMALL, false);
            p.gap(3);
            List<Position> all = new ArrayList<>();
            for (PositionPrice pp : r.positions()) all.add(pp.position());
            p.doorGrid(all);
        }
        return p.sheets("Komercinis pasiūlymas");
    }

    /** Pirmos pozicijos, kurioje užpildyta, informacijos laukas. */
    public static String info(Order o, Info i) {
        for (Position p : o.positions()) {
            String v = p.spec().info(i);
            if (v != null && !v.isBlank()) return v;
        }
        return "";
    }

    /** Pasiūlymo data (projekto data arba šiandien). */
    public static String date(Order o) {
        String d = info(o, Info.DATE);
        return d.isBlank() ? LocalDate.now().toString() : d;
    }
}
