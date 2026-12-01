package lt.duru.braizytojas.drawing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.drawing.Prim.Arc;
import lt.duru.braizytojas.drawing.Prim.Circle;
import lt.duru.braizytojas.drawing.Prim.Line;
import lt.duru.braizytojas.drawing.Prim.Text;
import lt.duru.braizytojas.drawing.Prim.Xf;
import lt.duru.braizytojas.util.Fmt;

/**
 * Vaizdo braižymo įrankis modelio koordinatėmis (mm). Užrašų, matmenų rodyklių ir brūkšniuotės
 * dydžiai nurodomi popieriaus milimetrais ir perskaičiuojami pagal mastelį {@code k}
 * (k = 20 reiškia 1:20), todėl atspausdintas brėžinys turi standartinius teksto aukščius.
 */
public final class Drawing {
    /** Matmenų teksto aukštis popieriuje, mm. */
    public static final double DIM_TEXT = 2.5;
    /** Tarpas tarp objekto ir iškeliamosios linijos. */
    public static final double EXT_GAP = 1;
    /** Iškeliamosios linijos išsikišimas už matmens linijos. */
    public static final double EXT_OVER = 1.5;
    /** Matmens linijos išsikišimas už iškeliamųjų linijų. */
    public static final double DIM_EXT = 1.5;
    /** Įstrižo matmens žymeklio ilgis. */
    public static final double TICK = 2.5;
    /** Tarpas tarp matmens linijos ir teksto. */
    public static final double TEXT_GAP = 0.8;

    private final double k;
    private final List<Prim> prims = new ArrayList<>();

    /** @param k mastelio vardiklis (modelio mm viename popieriaus mm) */
    public Drawing(double k) {
        this.k = k;
    }

    public double k() {
        return k;
    }

    /** Popieriaus milimetrai → modelio milimetrai. */
    public double paper(double mm) {
        return mm * k;
    }

    public List<Prim> prims() {
        return Collections.unmodifiableList(prims);
    }

    public Drawing add(Prim p) {
        prims.add(p);
        return this;
    }

    public Drawing addAll(Drawing other) {
        prims.addAll(other.prims);
        return this;
    }

    public Drawing line(double x1, double y1, double x2, double y2, LineStyle s) {
        if (x1 != x2 || y1 != y2) prims.add(new Line(x1, y1, x2, y2, s));
        return this;
    }

    public Drawing rect(double x, double y, double w, double h, LineStyle s) {
        line(x, y, x + w, y, s);
        line(x + w, y, x + w, y + h, s);
        line(x + w, y + h, x, y + h, s);
        line(x, y + h, x, y, s);
        return this;
    }

    public Drawing polyline(LineStyle s, double... xy) {
        for (int i = 0; i + 3 < xy.length; i += 2) line(xy[i], xy[i + 1], xy[i + 2], xy[i + 3], s);
        return this;
    }

    /** Kontūro kraštinės (tiesės ir lankai); {@code skipBottom} – be apatinės (slenksčio) kraštinės. */
    public Drawing outline(lt.duru.braizytojas.model.Outline o, LineStyle s, boolean skipBottom) {
        for (int i = skipBottom ? 1 : 0; i < o.size(); i++) segment(o.seg(i), s);
        return this;
    }

    /** Viena kontūro kraštinė. */
    public Drawing segment(lt.duru.braizytojas.model.Outline.Seg g, LineStyle s) {
        if (!g.arc()) return line(g.x1(), g.y1(), g.x2(), g.y2(), s);
        double[] a = g.ccwAngles();
        return arc(g.cx(), g.cy(), g.radius(), a[0], a[1], s);
    }

    /** Užpildytas stačiakampis modelio koordinatėmis. */
    public Drawing fill(double x, double y, double w, double h) {
        prims.add(new Prim.Fill(x, y, w, h, LineStyle.TEXT));
        return this;
    }

    public Drawing circle(double cx, double cy, double r, LineStyle s) {
        prims.add(new Circle(cx, cy, r, s));
        return this;
    }

    public Drawing arc(double cx, double cy, double r, double startDeg, double endDeg, LineStyle s) {
        prims.add(new Arc(cx, cy, r, startDeg, endDeg, s));
        return this;
    }

    /** Tekstas; {@code paperHeight} – raidžių aukštis popieriuje, mm. */
    public Drawing text(double x, double y, double paperHeight, String text, Align align, double rotDeg, boolean bold) {
        prims.add(new Text(x, y, paper(paperHeight), text, align, rotDeg, bold, LineStyle.TEXT));
        return this;
    }

    public Drawing text(double x, double y, double paperHeight, String text, Align align) {
        return text(x, y, paperHeight, text, align, 0, false);
    }

    /**
     * Pjūvio brūkšniuotė stačiakampyje: lygiagrečios linijos 45° ({@code angle = 45}) arba 135° kampu.
     * Linijos išlygiuojamos visame brėžinyje, todėl gretimų detalių brūkšniuotė sutampa.
     */
    public Drawing hatch(double x, double y, double w, double h, double paperSpacing, int angle) {
        double step = paper(paperSpacing) * Math.sqrt(2);
        double x0 = x, x1 = x + w, y0 = y, y1 = y + h;
        if (angle == 45) {
            // x − y = c
            for (double c = Math.ceil((x0 - y1) / step) * step; c <= x1 - y0; c += step) {
                double ya = Math.max(y0, x0 - c);
                double yb = Math.min(y1, x1 - c);
                if (yb > ya) line(ya + c, ya, yb + c, yb, LineStyle.HATCH);
            }
        } else {
            // x + y = c
            for (double c = Math.ceil((x0 + y0) / step) * step; c <= x1 + y1; c += step) {
                double ya = Math.max(y0, c - x1);
                double yb = Math.min(y1, c - x0);
                if (yb > ya) line(c - ya, ya, c - yb, yb, LineStyle.HATCH);
            }
        }
        return this;
    }

    /** Parametras, priskiriamas kitam {@link #dimH}/{@link #dimV} matmeniui (spustelėjus jį galima keisti). */
    private lt.duru.braizytojas.model.Param editParam;

    /** Kitas matmuo bus susietas su parametru: įvedus naują reikšmę, parametras keičiamas tiek pat. */
    public Drawing edit(lt.duru.braizytojas.model.Param p) {
        editParam = p;
        return this;
    }

    /** Paskutiniam tekstui priskiria laukiantį parametrą (jei yra). */
    private void attachEdit(double shown) {
        if (editParam == null) return;
        Prim last = prims.get(prims.size() - 1);
        if (last instanceof Text t) prims.set(prims.size() - 1, t.withEdit(new Prim.Edit(editParam, 1, shown)));
        editParam = null;
    }

    /** Paveikslėlis (PNG) stačiakampyje; (x, y) – apatinis kairysis kampas. */
    public Drawing image(double x, double y, double w, double h, byte[] png) {
        prims.add(new Prim.Image(x, y, w, h, png, LineStyle.THIN));
        return this;
    }

    /** Horizontalus matmuo tarp taškų (x1, yf1) ir (x2, yf2), matmens linija aukštyje {@code yd}. */
    public Drawing dimH(double x1, double yf1, double x2, double yf2, double yd, String label) {
        if (x2 < x1) {
            double t = x1; x1 = x2; x2 = t;
            t = yf1; yf1 = yf2; yf2 = t;
        }
        String txt = label != null ? label : Fmt.mm(x2 - x1);
        extLine(x1, yf1, yd, true);
        extLine(x2, yf2, yd, true);
        line(x1 - paper(DIM_EXT), yd, x2 + paper(DIM_EXT), yd, LineStyle.DIM);
        tick(x1, yd);
        tick(x2, yd);
        double tw = txt.length() * paper(DIM_TEXT) * Text.CHAR_W;
        if (tw + paper(2) < x2 - x1) {
            text((x1 + x2) / 2, yd + paper(TEXT_GAP), DIM_TEXT, txt, Align.CENTER);
        } else {
            // Siauram matmeniui tekstas iškeliamas virš (ar po) matmens vidurio – į pusę nuo objekto.
            boolean objectAbove = (yf1 + yf2) / 2 > yd;
            double ty = objectAbove ? yd - paper(TEXT_GAP + DIM_TEXT + 1.2) : yd + paper(TEXT_GAP + DIM_TEXT + 1.2);
            text((x1 + x2) / 2, ty, DIM_TEXT, txt, Align.CENTER);
        }
        attachEdit(x2 - x1);
        return this;
    }

    public Drawing dimH(double x1, double x2, double yf, double yd) {
        return dimH(x1, yf, x2, yf, yd, null);
    }

    /** Vertikalus matmuo tarp taškų (xf1, y1) ir (xf2, y2), matmens linija ties {@code xd}. */
    public Drawing dimV(double xf1, double y1, double xf2, double y2, double xd, String label) {
        if (y2 < y1) {
            double t = y1; y1 = y2; y2 = t;
            t = xf1; xf1 = xf2; xf2 = t;
        }
        String txt = label != null ? label : Fmt.mm(y2 - y1);
        extLine(y1, xf1, xd, false);
        extLine(y2, xf2, xd, false);
        line(xd, y1 - paper(DIM_EXT), xd, y2 + paper(DIM_EXT), LineStyle.DIM);
        tick(xd, y1);
        tick(xd, y2);
        double tw = txt.length() * paper(DIM_TEXT) * Text.CHAR_W;
        if (tw + paper(2) < y2 - y1) {
            text(xd - paper(TEXT_GAP), (y1 + y2) / 2, DIM_TEXT, txt, Align.CENTER, 90, false);
        } else {
            // Siauram matmeniui tekstas rašomas horizontaliai šalia vidurio – į pusę nuo objekto.
            boolean objectRight = (xf1 + xf2) / 2 > xd;
            double tx = objectRight ? xd - paper(1.2) : xd + paper(1.2);
            text(tx, (y1 + y2) / 2 - paper(DIM_TEXT) / 2, DIM_TEXT, txt, objectRight ? Align.RIGHT : Align.LEFT);
        }
        attachEdit(y2 - y1);
        return this;
    }

    public Drawing dimV(double y1, double y2, double xf, double xd) {
        return dimV(xf, y1, xf, y2, xd, null);
    }

    /** Nuoroda: linija nuo taško iki užrašo su horizontalia lentynėle. */
    public Drawing leader(double px, double py, double tx, double ty, String txt) {
        double shelf = txt.length() * paper(DIM_TEXT) * Text.CHAR_W + paper(1);
        boolean right = tx >= px;
        line(px, py, tx, ty, LineStyle.DIM);
        line(tx, ty, right ? tx + shelf : tx - shelf, ty, LineStyle.DIM);
        circle(px, py, paper(0.4), LineStyle.DIM);
        text(right ? tx + paper(0.5) : tx - paper(0.5), ty + paper(TEXT_GAP), DIM_TEXT, txt,
                right ? Align.LEFT : Align.RIGHT);
        return this;
    }

    /** Vertikali nutraukimo linija (zigzagas) nuo y1 iki y2. */
    public Drawing breakLineV(double x, double y1, double y2) {
        double mid = (y1 + y2) / 2;
        double a = paper(1.5);
        polyline(LineStyle.THIN, x, y1, x, mid - a, x - a, mid - a / 2, x + a, mid + a / 2, x, mid + a, x, y2);
        return this;
    }

    private void extLine(double along, double from, double to, boolean vertical) {
        double sign = Math.signum(to - from);
        if (sign == 0) sign = 1;
        double start = from + sign * paper(EXT_GAP);
        double end = to + sign * paper(EXT_OVER);
        if (Math.abs(to - from) < paper(EXT_GAP)) start = from;
        if (vertical) line(along, start, along, end, LineStyle.DIM);
        else line(start, along, end, along, LineStyle.DIM);
    }

    private void tick(double x, double y) {
        double d = paper(TICK) / 2 / Math.sqrt(2);
        prims.add(new Line(x - d, y - d, x + d, y + d, LineStyle.CONTOUR));
    }

    public Bounds bounds() {
        Bounds b = new Bounds();
        for (Prim p : prims) p.extend(b);
        return b;
    }

    /** Primityvai lapo koordinatėmis. */
    public List<Prim> transformed(Xf t) {
        List<Prim> out = new ArrayList<>(prims.size());
        for (Prim p : prims) out.add(p.transform(t));
        return out;
    }

    /**
     * Iškarpa (mazgo vaizdui): linijos apkarpomos stačiakampiu, kiti primityvai paliekami tik tada,
     * kai visi telpa jame.
     */
    public Drawing clip(double xmin, double ymin, double xmax, double ymax) {
        Drawing out = new Drawing(k);
        for (Prim p : prims) {
            if (p instanceof Line l) {
                double[] c = clipLine(l.x1(), l.y1(), l.x2(), l.y2(), xmin, ymin, xmax, ymax);
                if (c != null) out.line(c[0], c[1], c[2], c[3], l.style());
            } else {
                Bounds b = new Bounds();
                p.extend(b);
                if (b.minX >= xmin && b.maxX <= xmax && b.minY >= ymin && b.maxY <= ymax) out.prims.add(p);
            }
        }
        return out;
    }

    /** Liang–Barsky linijos apkarpymas; grąžina {@code null}, jei linija už ribų. */
    static double[] clipLine(double x1, double y1, double x2, double y2,
                             double xmin, double ymin, double xmax, double ymax) {
        double dx = x2 - x1, dy = y2 - y1;
        double t0 = 0, t1 = 1;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x1 - xmin, xmax - x1, y1 - ymin, ymax - y1};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return null;
            } else {
                double r = q[i] / p[i];
                if (p[i] < 0) {
                    if (r > t1) return null;
                    t0 = Math.max(t0, r);
                } else {
                    if (r < t0) return null;
                    t1 = Math.min(t1, r);
                }
            }
        }
        if (t1 - t0 < 1e-9) return null;
        return new double[] {x1 + t0 * dx, y1 + t0 * dy, x1 + t1 * dx, y1 + t1 * dy};
    }
}
