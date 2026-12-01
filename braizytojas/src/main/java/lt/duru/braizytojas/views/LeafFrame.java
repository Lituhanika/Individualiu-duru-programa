package lt.duru.braizytojas.views;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Param;

/**
 * Rėminės (karkasinės) varčios lentos priekiniame vaizde: statramsčiai per visą varčios aukštį, skersiniai tarp jų
 * ir filingų profiliuotas laukas (vidinis stačiakampis su įstrižomis kampų linijomis). Linijos – staktos
 * koordinatėmis (kaip {@link DoorGeometry}).
 */
public final class LeafFrame {
    /** Filingo nuožulos (profilio) plotis priekiniame vaizde, mm. */
    public static final double BEVEL = 30;

    private LeafFrame() {
    }

    /** Ar varčia rėminė (su karkaso lentomis). */
    public static boolean framed(DoorSpec s) {
        return s.construction() == Construction.REMINE || s.construction() == Construction.ISTIKLINTA;
    }

    /** Lentų sandūrų linijos {x1, y1, x2, y2}: statramsčiai ir skersiniai. */
    public static List<double[]> boards(DoorSpec s, DoorGeometry g) {
        List<double[]> out = new ArrayList<>();
        if (!framed(s)) return out;
        double stile = s.get(Param.STILE_W);
        double xl = g.leafLeft() + stile, xr = g.leafRight() - stile;
        double bottom = g.leafBottom(), top = g.leafTop();
        if (xr <= xl) return out;
        // Statramsčiai – per visą varčios aukštį
        out.add(new double[] {xl, bottom, xl, top});
        out.add(new double[] {xr, bottom, xr, top});
        // Skersiniai – tarp statramsčių
        double lowerBottom = bottom + s.get(Param.BOTTOM_RAIL);
        double upperTop = top - s.get(Param.TOP_RAIL);
        out.add(new double[] {xl, lowerBottom, xr, lowerBottom});
        out.add(new double[] {xl, upperTop, xr, upperTop});
        boolean mid = s.construction() == Construction.ISTIKLINTA || s.panelCount() > 1;
        if (mid) {
            double my = DoorGeometry.midRailY(s, g.handleY());
            double mt = my + s.get(Param.MID_RAIL) / 2, mb = my - s.get(Param.MID_RAIL) / 2;
            if (mb > lowerBottom && mt < upperTop) {
                out.add(new double[] {xl, mb, xr, mb});
                out.add(new double[] {xl, mt, xr, mt});
            }
        }
        return out;
    }

    /**
     * Lentų kraštai, kuriuos galima tempti: {x1, y1, x2, y2} pagal indeksą – 0 kairiojo ir 1 dešiniojo statramsčio
     * vidinis kraštas, 2 viršutinio ir 3 apatinio skersinio kraštas, 4 ir 5 vidurinio skersinio apačia ir viršus
     * (jei jis yra); {@code null} – tokio krašto nėra.
     */
    public static double[][] edges(DoorSpec s, DoorGeometry g) {
        double[][] e = new double[6][];
        if (!framed(s)) return e;
        double stile = s.get(Param.STILE_W);
        double xl = g.leafLeft() + stile, xr = g.leafRight() - stile;
        double bottom = g.leafBottom(), top = g.leafTop();
        e[0] = new double[] {xl, bottom, xl, top};
        e[1] = new double[] {xr, bottom, xr, top};
        double up = top - s.get(Param.TOP_RAIL), lo = bottom + s.get(Param.BOTTOM_RAIL);
        e[2] = new double[] {xl, up, xr, up};
        e[3] = new double[] {xl, lo, xr, lo};
        if (s.construction() == Construction.ISTIKLINTA || s.panelCount() > 1) {
            double my = DoorGeometry.midRailY(s, g.handleY());
            double mt = my + s.get(Param.MID_RAIL) / 2, mb = my - s.get(Param.MID_RAIL) / 2;
            e[4] = new double[] {xl, mb, xr, mb};
            e[5] = new double[] {xl, mt, xr, mt};
        }
        return e;
    }

    /** Filingo profiliuoto lauko linijos: vidinis stačiakampis ir keturios įstrižos kampų linijos. */
    public static List<double[]> panelBevel(Rect r) {
        List<double[]> out = new ArrayList<>();
        double b = Math.min(BEVEL, Math.min(r.w(), r.h()) / 4);
        if (b < 3) return out;
        double x0 = r.x(), y0 = r.y(), x1 = r.right(), y1 = r.top();
        double ix0 = x0 + b, iy0 = y0 + b, ix1 = x1 - b, iy1 = y1 - b;
        out.add(new double[] {ix0, iy0, ix1, iy0});
        out.add(new double[] {ix1, iy0, ix1, iy1});
        out.add(new double[] {ix1, iy1, ix0, iy1});
        out.add(new double[] {ix0, iy1, ix0, iy0});
        out.add(new double[] {x0, y0, ix0, iy0});
        out.add(new double[] {x1, y0, ix1, iy0});
        out.add(new double[] {x1, y1, ix1, iy1});
        out.add(new double[] {x0, y1, ix0, iy1});
        return out;
    }

    /** Nubraižo karkaso lentas, filingus su profiliu ir stiklo angą. */
    public static void draw(Drawing d, DoorSpec s, DoorGeometry g, LineStyle style) {
        for (double[] l : boards(s, g)) d.line(l[0], l[1], l[2], l[3], style);
        for (Rect r : g.panels()) {
            d.rect(r.x(), r.y(), r.w(), r.h(), style);
            for (double[] l : panelBevel(r)) d.line(l[0], l[1], l[2], l[3], style);
        }
        if (g.glass() != null) d.rect(g.glass().x(), g.glass().y(), g.glass().w(), g.glass().h(), style);
    }
}
