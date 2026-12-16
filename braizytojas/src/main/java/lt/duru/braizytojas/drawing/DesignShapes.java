package lt.duru.braizytojas.drawing;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.model.DesignElement.Shape;

/**
 * Laisvo dizaino elementų kontūrai. Kontūras gali būti paslinktas į vidų ({@code inset} > 0) arba
 * į išorę ({@code inset} < 0): taip braižomi griovelio kraštai, filingo profilis ir išpjovos.
 */
public final class DesignShapes {
    private DesignShapes() {
    }

    /** Elemento kontūras; (ox, oy) – varčios kairiojo apatinio kampo padėtis brėžinyje. Pasuktas – pasuktas. */
    public static void outline(Drawing d, DesignElement e, double ox, double oy, double inset, LineStyle st) {
        if (e.angle() != 0) {
            Drawing tmp = new Drawing(d.k());
            outlinePlain(tmp, e, ox, oy, inset, st);
            double[] c = e.center();
            rotateInto(d, tmp, ox + c[0], oy + c[1], e.angle());
            return;
        }
        outlinePlain(d, e, ox, oy, inset, st);
    }

    /** Dekoratyvinių stiklajuosčių briaunos (su elemento pasukimu). */
    public static void bars(Drawing d, DesignElement e, double ox, double oy, LineStyle st) {
        java.awt.geom.AffineTransform r = e.rotation();
        for (double[] l : lt.duru.braizytojas.model.GlassBars.edges(e.barPieces())) {
            double[] q = new double[4];
            r.transform(l, 0, q, 0, 2);
            d.line(ox + q[0], oy + q[1], ox + q[2], oy + q[3], st);
        }
    }

    private static void outlinePlain(Drawing d, DesignElement e, double ox, double oy, double inset, LineStyle st) {
        double x = ox + e.x(), y = oy + e.y(), w = e.w(), h = e.h();
        switch (e.shape()) {
            case LINE -> line(d, x, y, w, h, inset, st);
            case CIRCLE -> {
                double r = w / 2 - inset;
                if (r > 0) d.circle(x + w / 2, y + w / 2, r, st);
            }
            case RECT -> roundedRect(d, x + inset, y + inset, w - 2 * inset, h - 2 * inset, Math.max(0, e.r() - inset), st);
            case ARCH -> arch(d, x, y, w, h, e.rise(), inset, st);
            case POLY -> {
                lt.duru.braizytojas.model.Outline o = e.poly();
                try {
                    if (inset != 0) o = o.offset(i -> inset);
                } catch (RuntimeException ex) {
                    return; // per maža forma atitraukimui
                }
                d.outline(o.translated(x, y), st, false);
            }
            case PATH -> {
                // Ornamentas – linijos (frezos centro linija); atitraukimas neprasmingas
                if (inset != 0) return;
                for (lt.duru.braizytojas.model.Ornament.Stroke s : e.orn().strokes()) {
                    double[] p = s.xy();
                    for (int i = 2; i < p.length; i += 2) d.line(x + p[i - 2], y + p[i - 1], x + p[i], y + p[i + 1], st);
                    if (s.closed()) d.line(x + p[p.length - 2], y + p[p.length - 1], x + p[0], y + p[1], st);
                }
            }
        }
    }

    /** Griovelis: abu kraštai (centro linija ± pusė frezos). */
    public static void groove(Drawing d, DesignElement e, double ox, double oy, LineStyle st) {
        if (e.angle() != 0) {
            Drawing tmp = new Drawing(d.k());
            groove(tmp, e.withAttrs(e.attrs().withAngle(0)), ox, oy, st);
            double[] c = e.center();
            rotateInto(d, tmp, ox + c[0], oy + c[1], e.angle());
            return;
        }
        if (e.shape() == Shape.LINE) {
            line(d, ox + e.x(), oy + e.y(), e.w(), e.h(), e.tool() / 2, st);
        } else if (e.shape() == Shape.PATH) {
            outline(d, e, ox, oy, 0, st); // ornamentas – centro linija
        } else {
            outline(d, e, ox, oy, e.tool() / 2, st);
            outline(d, e, ox, oy, -e.tool() / 2, st);
        }
    }

    /** Perkelia {@code src} primityvus į {@code d}, pasuktus apie (cx, cy) kampu {@code deg} (prieš laikrodžio rodyklę). */
    static void rotateInto(Drawing d, Drawing src, double cx, double cy, double deg) {
        double a = Math.toRadians(deg), cos = Math.cos(a), sin = Math.sin(a);
        java.util.function.BiFunction<Double, Double, double[]> rot =
                (x, y) -> new double[] {cx + (x - cx) * cos - (y - cy) * sin, cy + (x - cx) * sin + (y - cy) * cos};
        for (Prim p : src.prims()) {
            if (p instanceof Prim.Line l) {
                double[] p1 = rot.apply(l.x1(), l.y1()), p2 = rot.apply(l.x2(), l.y2());
                d.add(new Prim.Line(p1[0], p1[1], p2[0], p2[1], l.style()));
            } else if (p instanceof Prim.Arc ar) {
                double[] c = rot.apply(ar.cx(), ar.cy());
                d.add(new Prim.Arc(c[0], c[1], ar.r(), ar.startDeg() + deg, ar.endDeg() + deg, ar.style()));
            } else if (p instanceof Prim.Circle ci) {
                double[] c = rot.apply(ci.cx(), ci.cy());
                d.add(new Prim.Circle(c[0], c[1], ci.r(), ci.style()));
            } else {
                d.add(p);
            }
        }
    }

    /** Stačiakampis su užapvalintais kampais. */
    public static void roundedRect(Drawing d, double x, double y, double w, double h, double r, LineStyle st) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0.01) {
            d.rect(x, y, w, h, st);
            return;
        }
        d.line(x + r, y, x + w - r, y, st);
        d.line(x + w, y + r, x + w, y + h - r, st);
        d.line(x + w - r, y + h, x + r, y + h, st);
        d.line(x, y + h - r, x, y + r, st);
        d.arc(x + w - r, y + r, r, 270, 360, st);
        d.arc(x + w - r, y + h - r, r, 0, 90, st);
        d.arc(x + r, y + h - r, r, 90, 180, st);
        d.arc(x + r, y + r, r, 180, 270, st);
    }

    /** Stačiakampis su lanku viršuje (pakilimas {@code rise} įeina į aukštį {@code h}). */
    public static void arch(Drawing d, double x, double y, double w, double h, double rise, double inset, LineStyle st) {
        if (rise <= 0.01) {
            roundedRect(d, x + inset, y + inset, w - 2 * inset, h - 2 * inset, 0, st);
            return;
        }
        double r = DesignElement.arcRadius(w, rise);
        double cx = x + w / 2, cy = y + h - r;
        double ri = r - inset;
        double xl = x + inset, xr = x + w - inset, yb = y + inset;
        if (ri <= 0 || xr <= xl) return;
        double dx = Math.min(ri, w / 2 - inset);
        double ys = cy + Math.sqrt(Math.max(0, ri * ri - dx * dx));
        d.line(xl, yb, xr, yb, st);
        if (ys > yb) {
            d.line(xr, yb, xr, ys, st);
            d.line(xl, yb, xl, ys, st);
        }
        double a = Math.toDegrees(Math.atan2(ys - cy, xr - cx));
        double b = Math.toDegrees(Math.atan2(ys - cy, xl - cx));
        d.arc(cx, cy, ri, a, b, st);
    }

    /** Tiesus griovelis: centro linija (offset = 0) arba kraštai su pusapvaliais galais. */
    static void line(Drawing d, double x, double y, double w, double h, double offset, LineStyle st) {
        double len = Math.hypot(w, h);
        if (len < 0.01) return;
        if (offset <= 0) {
            d.line(x, y, x + w, y + h, st);
            return;
        }
        double nx = -h / len * offset, ny = w / len * offset;
        d.line(x + nx, y + ny, x + w + nx, y + h + ny, st);
        d.line(x - nx, y - ny, x + w - nx, y + h - ny, st);
        double ang = Math.toDegrees(Math.atan2(h, w));
        d.arc(x + w, y + h, offset, ang - 90, ang + 90, st);
        d.arc(x, y, offset, ang + 90, ang + 270, st);
    }
}
