package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;

/**
 * Mazgas B: kairiojo staktos statramsčio, išlaidos, apvadų ir varčios krašto pjūvis stambesniu
 * masteliu su visais gamybai reikalingais matmenimis.
 */
public final class DetailView {
    private DetailView() {
    }

    /** Iškarpos ribos modelio koordinatėmis: {xmin, ymin, xmax, ymax}. */
    static double[] region(DoorSpec s, DoorGeometry g) {
        double at = s.get(Param.ARCH_T);
        double aw = s.get(Param.ARCH_W);
        double rv = Math.max(s.get(Param.ARCH_REVEAL), s.get(Param.ARCH_REVEAL_B));
        double left = Math.min(-g.mountGap(), g.profile() - rv - aw) - 30;
        double right = g.profile() + Math.max(g.stopW(), g.gapSide() + g.leafT()) + 45;
        double bottom = Math.min(0, -at) - 15;
        double top = Math.max(g.depth(), g.depth() + at) + 15;
        return new double[] {left, bottom, right, top};
    }

    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        double[] r = region(s, g);
        Drawing d = SectionView.base(s, k, false).clip(r[0], r[1], r[2], r[3]);
        d.rect(r[0], r[1], r[2] - r[0], r[3] - r[1], THIN);

        double p = g.profile();
        double dep = g.depth();
        double mg = g.mountGap();
        double tier = d.paper(7);
        double aw = s.get(Param.ARCH_W);
        List<double[]> arch = SectionView.architraveRows(s, g);
        boolean frontArch = arch.stream().anyMatch(a -> a[1] <= 0);
        double rv = arch.stream().filter(a -> a[1] <= 0).mapToDouble(a -> a[2]).findFirst()
                .orElse(arch.isEmpty() ? 0 : arch.get(0)[2]);
        // Varčios plokštuma varstymo pusėje ir užlaidos storio kryptis
        double face = g.reverse() ? dep : 0, sgn = g.reverse() ? -1 : 1;
        boolean backArch = arch.stream().anyMatch(a -> a[0] >= dep);

        // Viršuje: montavimo tarpas, staktos profilis, išlaida.
        double topY = r[3] + d.paper(2);
        double fy = backArch ? dep + s.get(Param.ARCH_T) : dep;
        d.edit(Param.MOUNT_GAP).dimH(-mg, fy, 0, fy, topY + tier, null);
        d.edit(Param.PROFILE).dimH(0, fy, p, fy, topY + tier, null);
        if (g.rebated()) d.edit(Param.LEAF_LAP).dimH(g.leafLeft(), face, p, face, topY + tier * 2, null);
        else d.edit(Param.STOP_W).dimH(p, g.stopFrontY(), p + g.stopW(), g.stopFrontY(), topY + tier, null);
        // Matoma staktos juosta kitoje (viršutinėje) pusėje – virš apvado
        if (backArch && frontArch) { // tik viršutinis apvadas – jo juosta jau parodyta apačioje
            double rvBack = arch.stream().filter(a -> a[0] >= dep).mapToDouble(a -> a[2]).findFirst().orElse(0);
            if (rvBack > 0) {
                d.edit(revealParam(g, false)).dimH(p - rvBack, fy, p, fy, topY + tier * (g.rebated() ? 3 : 2), null);
            }
        }

        // Apačioje: apvado plotis, matoma staktos juosta, tarpas iki varčios.
        double botY = r[1] - d.paper(2);
        double by = frontArch ? -s.get(Param.ARCH_T) : 0;
        if (!arch.isEmpty()) {
            d.edit(Param.ARCH_W).dimH(p - rv - aw, by, p - rv, by, botY - tier, null);
            if (rv > 0) d.edit(revealParam(g, frontArch)).dimH(p - rv, by, p, by, botY - tier * 2, null);
        }
        int gapTier = arch.isEmpty() ? 1 : (rv > 0 ? 3 : 2);
        double gapEnd = g.rebated() ? p + g.gapSide() : g.leafLeft();
        d.edit(Param.GAP_SIDE).dimH(p, g.leafFrontY(), gapEnd, g.leafFrontY(), botY - tier * gapTier, null);

        // Dešinėje: varčios ir išlaidos storiai, staktos gylis, apvado storis.
        double rx = r[2] + d.paper(2);
        double fx = r[2];
        d.edit(Param.LEAF_T).dimV(fx, g.leafFrontY(), fx, g.leafFrontY() + g.leafT(), rx + tier, null);
        if (g.rebated()) d.edit(Param.LIP_T).dimV(g.leafLeft(), face, g.leafLeft(), face + sgn * g.lipT(), rx + tier * 3, null);
        else d.edit(Param.STOP_T).dimV(p + g.stopW(), g.stopFrontY(), p + g.stopW(), g.stopFrontY() + g.stopT(), rx + tier, null);
        d.edit(Param.WALL).dimV(p, 0, p, dep, rx + tier * 2, null);
        for (double[] a : arch) d.edit(Param.ARCH_T).dimV(p - a[2], a[0], p - a[2], a[1], rx + tier, null);

        // Kairėje: nuorodos į detales, išdėstytos pagal aukštį, kad linijos nesikirstų.
        List<Object[]> labels = new ArrayList<>();
        labels.add(new Object[] {(r[0] - mg) / 2, dep * 0.8, "Siena"});
        labels.add(new Object[] {-mg / 2, dep * 0.5, "Montavimo putos"});
        labels.add(new Object[] {p / 2, dep * 0.3, "Stakta"});
        if (g.rebated()) labels.add(new Object[] {(g.leafLeft() + p) / 2, face + sgn * g.lipT() / 2, "Užlaida"});
        else labels.add(new Object[] {p + g.stopW() / 2, g.stopFrontY() + g.stopT() / 2, "Išlaida"});
        labels.add(new Object[] {Math.min(g.leafLeft() + 30, r[2] - 5), g.leafFrontY() + g.leafT() / 2, "Varčia"});
        for (double[] a : arch) labels.add(new Object[] {p - a[2] - aw / 2, (a[0] + a[1]) / 2, "Apvadas"});
        labels.sort(Comparator.comparingDouble((Object[] o) -> (double) o[1]).reversed());
        double lx = r[0] - d.paper(6);
        double spacing = (r[3] - r[1]) / (labels.size() + 1);
        for (int i = 0; i < labels.size(); i++) {
            Object[] l = labels.get(i);
            d.leader((double) l[0], (double) l[1], lx, r[3] - spacing * (i + 1), (String) l[2]);
        }
        return d;
    }

    /**
     * Kuris parametras – matoma staktos juosta pjūvio apatinėje ({@code front}) ar viršutinėje pusėje:
     * varčios pusė – {@link Param#ARCH_REVEAL}, kita – {@link Param#ARCH_REVEAL_B} (kaip {@code architraveRows}).
     */
    static Param revealParam(DoorGeometry g, boolean front) {
        return front != g.reverse() ? Param.ARCH_REVEAL : Param.ARCH_REVEAL_B;
    }
}
