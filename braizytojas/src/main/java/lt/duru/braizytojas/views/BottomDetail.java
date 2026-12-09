package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CONTOUR;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Threshold;
import lt.duru.braizytojas.model.Param;

/**
 * Mazgas C – vertikalus pjūvis per varčios apačią (varčios viduryje): varčia, tarpas iki grindų arba medinio
 * slenksčio, nuleidžiamo slenksčio išfrezavimas. Horizontaliai – staktos gylio kryptis (kaip pjūvyje A–A),
 * vertikaliai – aukštis nuo grindų.
 */
public final class BottomDetail {
    /** Kiek varčios rodoma virš jos apačios, mm. */
    static final double LEAF_SHOWN = 110;
    /** Nuleidžiamo slenksčio išfrezavimas varčios apačioje (plotis × aukštis), mm. */
    static final double DROP_W = 16, DROP_H = 30;

    private BottomDetail() {
    }

    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(k);
        double t = g.leafT(), x0 = g.leafFrontY(), dep = g.depth();
        boolean wood = s.threshold() == Threshold.WOOD;
        double th = wood ? s.get(Param.THRESHOLD_H) : 0;
        double yb = g.leafBottom();
        double top = yb + LEAF_SHOWN;

        // Grindys ir (medinis) slenkstis per visą staktos gylį
        double fl = Math.min(0, x0) - 30, fr = Math.max(dep, x0 + t) + 30;
        d.line(fl, 0, fr, 0, CONTOUR);
        d.hatch(fl, -d.paper(1.5), fr - fl, d.paper(1.5), 1, 45);
        if (wood) {
            d.rect(0, 0, dep, th, CONTOUR);
            d.hatch(0, 0, dep, th, 1.5, 135);
        }

        // Varčia (nutraukta viršuje), nuleidžiamam slenksčiui – išfrezavimas apačioje
        boolean drop = s.threshold() == Threshold.DROP;
        double sx = x0 + (t - DROP_W) / 2;
        if (drop) {
            d.hatch(x0, yb, sx - x0, top - yb, 1.5, 45);
            d.hatch(sx + DROP_W, yb, x0 + t - sx - DROP_W, top - yb, 1.5, 45);
            d.hatch(sx, yb + DROP_H, DROP_W, top - yb - DROP_H, 1.5, 45);
            d.line(x0, yb, sx, yb, CONTOUR);
            d.line(sx, yb, sx, yb + DROP_H, CONTOUR);
            d.line(sx, yb + DROP_H, sx + DROP_W, yb + DROP_H, CONTOUR);
            d.line(sx + DROP_W, yb + DROP_H, sx + DROP_W, yb, CONTOUR);
            d.line(sx + DROP_W, yb, x0 + t, yb, CONTOUR);
        } else {
            d.hatch(x0, yb, t, top - yb, 1.5, 45);
            d.line(x0, yb, x0 + t, yb, CONTOUR);
        }
        d.line(x0, yb, x0, top, CONTOUR);
        d.line(x0 + t, yb, x0 + t, top, CONTOUR);
        // Nutraukimo linija
        double z = d.paper(1.5), m = x0 + t / 2;
        d.line(x0 - z, top, m - z, top, THIN);
        d.line(m - z, top, m - z / 2, top + z, THIN);
        d.line(m - z / 2, top + z, m + z / 2, top - z, THIN);
        d.line(m + z / 2, top - z, m + z, top, THIN);
        d.line(m + z, top, x0 + t + z, top, THIN);

        // Matmenys dešinėje (keičiami brėžinyje): tarpas iki grindų arba slenksčio, slenksčio aukštis
        double tier = d.paper(7), xd = Math.max(fr - 30, x0 + t) + d.paper(4);
        d.edit(wood ? Param.THRESHOLD_GAP : Param.GAP_FLOOR).dimV(x0 + t, th, x0 + t, yb, xd, null);
        if (wood) d.edit(Param.THRESHOLD_H).dimV(dep, 0, dep, th, xd + tier, null);

        return d;
    }
}
