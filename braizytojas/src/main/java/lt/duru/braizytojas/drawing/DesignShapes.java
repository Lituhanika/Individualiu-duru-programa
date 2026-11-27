package lt.duru.braizytojas.drawing;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Shape;

/**
 * Laisvo dizaino elementų kontūrai. Kontūras gali būti paslinktas į vidų ({@code inset} > 0) arba
 * į išorę ({@code inset} < 0): taip braižomi griovelio kraštai, filingo profilis ir išpjovos.
 */
public final class DesignShapes {
    private DesignShapes() {
    }

    /** Elemento kontūras; (ox, oy) – varčios kairiojo apatinio kampo padėtis brėžinyje. */
    public static void outline(Drawing d, DesignElement e, double ox, double oy, double inset, LineStyle st) {
        double x = ox + e.x(), y = oy + e.y(), w = e.w(), h = e.h();
        switch (e.shape()) {
            case LINE -> line(d, x, y, w, h, inset, st);
            case CIRCLE -> {
                double r = w / 2 - inset;
                if (r > 0) d.circle(x + w / 2, y + w / 2, r, st);
            }
            case RECT -> roundedRect(d, x + inset, y + inset, w - 2 * inset, h - 2 * inset, Math.max(0, e.r() - inset), st);
            case ARCH -> arch(d, x, y, w, h, e.rise(), inset, st);
        }
    }

    /** Griovelis: abu kraštai (centro linija ± pusė frezos). */
    public static void groove(Drawing d, DesignElement e, double ox, double oy, LineStyle st) {
        if (e.shape() == Shape.LINE) {
            line(d, ox + e.x(), oy + e.y(), e.w(), e.h(), e.tool() / 2, st);
        } else {
            outline(d, e, ox, oy, e.tool() / 2, st);
            outline(d, e, ox, oy, -e.tool() / 2, st);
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
