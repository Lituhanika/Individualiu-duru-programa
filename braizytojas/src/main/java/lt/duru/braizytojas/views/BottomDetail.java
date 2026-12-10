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
        boolean wood = s.threshold().wood();
        double th = wood ? s.get(Param.THRESHOLD_H) : 0;
        boolean reb = s.threshold().rebated();
        double tm = th - (reb ? s.get(Param.THRESHOLD_REBATE) : 0); // nufrezuoto paviršiaus aukštis
        double yb = g.leafBottom();
        double top = yb + LEAF_SHOWN;

        // Grindys ir (medinis) slenkstis per visą staktos gylį
        double fl = Math.min(0, x0) - 30, fr = Math.max(dep, x0 + t) + 30;
        floorAndThreshold(d, s, g, fl, fr);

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
        if (reb) {
            // Slenkstis su išlaida: rodomas tik slenksčio aukštis (kiti dydžiai – formoje ir detalių sąraše)
            d.edit(Param.THRESHOLD_H).dimV(dep, 0, dep, th, xd, null);
        } else {
            d.edit(wood ? Param.THRESHOLD_GAP : Param.GAP_FLOOR).dimV(x0 + t, tm, x0 + t, yb, xd, null);
            if (wood) d.edit(Param.THRESHOLD_H).dimV(dep, 0, dep, th, xd + tier, null);
        }

        return d;
    }

    /** Grindys nuo {@code fl} iki {@code fr} ir slenkstis pagal tipą (su išlaida, atrama ir grioveliu tarpinei). */
    static void floorAndThreshold(Drawing d, DoorSpec s, DoorGeometry g, double fl, double fr) {
        double dep = g.depth();
        boolean wood = s.threshold().wood();
        double th = wood ? s.get(Param.THRESHOLD_H) : 0;
        boolean reb = s.threshold().rebated();
        double rb = reb ? s.get(Param.THRESHOLD_REBATE) : 0, tm = th - rb; // nufrezuoto paviršiaus aukštis
        // Slenksčio atrama už varčios ir tarpo; jos šone, atsuktame į varčią – griovelis tarpinei
        boolean stopBehind = stopBehind(g);
        double sg = stopBehind ? 1 : -1; // kryptis nuo varčios į atramą
        double[] span = rebateSpan(g, s);
        double face = stopBehind ? span[1] : span[0], end = stopBehind ? dep : 0;
        double gw = reb ? s.get(Param.SEAL_GROOVE_W) : 0, gd = reb ? s.get(Param.SEAL_GROOVE_D) : 0;
        boolean groove = reb && gw > 0 && gd > 0 && gw < rb;
        double gy = grooveY(s); // griovelio apačia
        d.line(fl, 0, fr, 0, CONTOUR);
        d.hatch(fl, -d.paper(1.5), fr - fl, d.paper(1.5), 1, 45);
        if (wood && rb > 0) {
            // Išlaida: po varčia nufrezuota žemiau, už tarpo – atrama per visą slenksčio aukštį
            d.hatch(0, 0, dep, tm, 1.5, 135);
            boolean step = (end - face) * sg > 0;
            if (step) {
                if (groove) {
                    hatchX(d, face, end, tm, gy - tm);
                    hatchX(d, face + sg * gd, end, gy, gw);
                    hatchX(d, face, end, gy + gw, th - gy - gw);
                } else {
                    hatchX(d, face, end, tm, rb);
                }
            }
            d.line(0, 0, dep, 0, CONTOUR);
            double hFront = stopBehind ? tm : step ? th : tm, hBack = stopBehind ? (step ? th : tm) : tm;
            d.line(0, 0, 0, hFront, CONTOUR);
            d.line(dep, 0, dep, hBack, CONTOUR);
            d.line(stopBehind ? 0 : face, tm, stopBehind ? face : dep, tm, CONTOUR);
            if (step) {
                if (groove) {
                    d.line(face, tm, face, gy, CONTOUR);
                    d.line(face, gy, face + sg * gd, gy, CONTOUR);
                    d.line(face + sg * gd, gy, face + sg * gd, gy + gw, CONTOUR);
                    d.line(face + sg * gd, gy + gw, face, gy + gw, CONTOUR);
                    d.line(face, gy + gw, face, th, CONTOUR);
                } else {
                    d.line(face, tm, face, th, CONTOUR);
                }
                d.line(face, th, end, th, CONTOUR);
            }
        } else if (wood) {
            d.rect(0, 0, dep, th, CONTOUR);
            d.hatch(0, 0, dep, th, 1.5, 135);
        }
    }

    private static void hatchX(Drawing d, double x1, double x2, double y, double h) {
        if (h > 0 && x1 != x2) d.hatch(Math.min(x1, x2), y, Math.abs(x2 - x1), h, 1.5, 135);
    }

    /** Griovelio tarpinei apačia: griovelis atramos šono viduryje. */
    public static double grooveY(DoorSpec s) {
        double th = s.get(Param.THRESHOLD_H), rb = s.get(Param.THRESHOLD_REBATE);
        return th - rb / 2 - s.get(Param.SEAL_GROOVE_W) / 2;
    }

    /** Atrama (staktos išlaida) yra už varčios – varčia staktos priekyje. */
    static boolean stopBehind(DoorGeometry g) {
        return g.leafFrontY() + g.leafT() / 2 <= g.depth() / 2;
    }

    /**
     * Slenksčio išlaidos ruožas per staktos gylį [nuo, iki]: po varčia ir tarpu iki atramos,
     * kita pusė – iki slenksčio krašto.
     */
    public static double[] rebateSpan(DoorGeometry g, DoorSpec s) {
        double x0 = g.leafFrontY(), t = g.leafT(), dep = g.depth();
        double gap = s.get(Param.THRESHOLD_STEP_GAP);
        boolean behind = stopBehind(g);
        double a = behind ? 0 : Math.max(0, x0 - gap);
        double b = behind ? Math.min(dep, x0 + t + gap) : dep;
        return new double[] {a, b};
    }
}
