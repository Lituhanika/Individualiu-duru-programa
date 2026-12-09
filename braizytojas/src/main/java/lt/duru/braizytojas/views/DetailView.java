package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.THIN;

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
        double rv = DoorGeometry.archReveal(s);
        double left = Math.min(0, g.profile() - rv - aw) - 30;
        double right = g.profile() + Math.max(g.stopW(), g.gapSide() + g.leafT()) + 45;
        double bottom = Math.min(0, -at) - 10;
        double top = Math.max(g.depth(), g.depth() + at) + 10;
        return new double[] {left, bottom, right, top};
    }

    public static Drawing build(DoorSpec s, double k) {
        DoorGeometry g = DoorGeometry.of(s);
        double[] r = region(s, g);
        Drawing d = SectionView.base(s, k, false).clip(r[0], r[1], r[2], r[3]);
        d.rect(r[0], r[1], r[2] - r[0], r[3] - r[1], THIN);

        double p = g.profile();
        double dep = g.depth();
        double tier = d.paper(7);
        double aw = s.get(Param.ARCH_W);
        List<double[]> arch = SectionView.architraveRows(s, g);
        boolean frontArch = arch.stream().anyMatch(a -> a[1] <= 0);
        double rv = arch.stream().filter(a -> a[1] <= 0).mapToDouble(a -> a[2]).findFirst()
                .orElse(arch.isEmpty() ? 0 : arch.get(0)[2]);
        boolean backArch = arch.stream().anyMatch(a -> a[0] >= dep);

        // 1 lape – tik pagrindiniai matmenys (visi keičiami iš brėžinio): staktos plotis, apvado plotis,
        // varčios storis ir sienos storis. Lygiai varčiai – visas staktos plotis su išlaida, kitoms – profilis.
        boolean falc = s.falc(), jambLip = s.jambLip();
        double topY = r[3] + d.paper(2);
        double fy = backArch ? dep + s.get(Param.ARCH_T) : dep;
        double width = falc || jambLip ? p : p + g.stopW(); // užlaidai – visas plotis su falcu (40 + 12)
        d.edit(Param.PROFILE).dimH(0, fy, width, fy, topY + tier, null);

        double botY = r[1] - d.paper(2);
        double by = frontArch ? -s.get(Param.ARCH_T) : 0;
        if (!arch.isEmpty()) d.edit(Param.ARCH_W).dimH(p - rv - aw, by, p - rv, by, botY - tier, null);

        double rx = r[2] + d.paper(2);
        d.edit(Param.LEAF_T).dimV(r[2], g.leafFrontY(), r[2], g.leafFrontY() + g.leafT(), rx + tier, null);
        d.edit(Param.WALL).dimV(p, 0, p, dep, rx + tier * 2, null);

        return d;
    }

}
