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
        // Varčios plokštuma varstymo pusėje ir užlaidos storio kryptis
        double face = g.reverse() ? dep : 0, sgn = g.reverse() ? -1 : 1;
        boolean backArch = arch.stream().anyMatch(a -> a[0] >= dep);

        // 1 lape – tik pagrindiniai matmenys (visi keičiami iš brėžinio): staktos plotis, apvado plotis,
        // varčios storis ir sienos storis. Lygiai varčiai – visas staktos plotis su išlaida, kitoms – profilis.
        boolean falc = s.falc(), jambLip = s.jambLip();
        double fw = s.get(Param.FALC_W);
        double stopFace = face + sgn * (g.leafT() - g.lipT() + s.get(Param.SEAL_GAP));
        double lw = s.get(Param.JAMB_LIP_W), lt = s.get(Param.JAMB_LIP_T);
        double lipFace = g.reverse() ? 0 : dep, lipSgn = g.reverse() ? 1 : -1; // falcas – priešingoje varstymui pusėje
        double topY = r[3] + d.paper(2);
        double fy = backArch ? dep + s.get(Param.ARCH_T) : dep;
        double width = falc ? p - fw : jambLip ? p : p + g.stopW(); // užlaidai – stakta be falco (40 + falcas 12)
        d.edit(Param.PROFILE).dimH(0, fy, width, fy, topY + tier, null);

        double botY = r[1] - d.paper(2);
        double by = frontArch ? -s.get(Param.ARCH_T) : 0;
        if (!arch.isEmpty()) d.edit(Param.ARCH_W).dimH(p - rv - aw, by, p - rv, by, botY - tier, null);

        double rx = r[2] + d.paper(2);
        d.edit(Param.LEAF_T).dimV(r[2], g.leafFrontY(), r[2], g.leafFrontY() + g.leafT(), rx + tier, null);
        d.edit(Param.WALL).dimV(p, 0, p, dep, rx + tier * 2, null);

        // Kairėje: nuorodos į detales, išdėstytos pagal aukštį, kad linijos nesikirstų.
        List<Object[]> labels = new ArrayList<>();
        labels.add(new Object[] {r[0] / 2, dep * 0.8, "Siena"});
        labels.add(new Object[] {p / 2, dep * 0.3, "Stakta"});
        if (falc) {
            labels.add(new Object[] {g.leafLeft() + 4, face - sgn * g.lipT() / 2, "Užlaida"});
            labels.add(new Object[] {p - fw / 2, stopFace + sgn * 12, "Išlaida (staktoje)"});
            if (fw >= SectionView.SEAL_W + 4) labels.add(new Object[] {p - fw / 2, stopFace + sgn * SectionView.SEAL_D / 2, "Tarpinė"});
        } else if (jambLip) {
            labels.add(new Object[] {p + lw / 2, lipFace + lipSgn * lt / 2, "Staktos falcas"});
        } else {
            labels.add(new Object[] {p + g.stopW() / 2, (g.reverse() ? g.leafFrontY() - 3 : g.stopFrontY() + 12),
                "Išlaida (staktoje)"});
            if (g.stopW() >= SectionView.SEAL_W + 4) {
                double sy = g.reverse() ? g.leafFrontY() - SectionView.SEAL_D / 2 : g.stopFrontY() + SectionView.SEAL_D / 2;
                labels.add(new Object[] {p + g.stopW() / 2, sy, "Tarpinė"});
            }
        }
        double[] rc = SectionView.mountRecess(g);
        if (rc != null) labels.add(new Object[] {rc[0] / 2, (rc[1] + rc[2]) / 2, "Montavimo išėma"});
        if (!s.hingeType().visible && g.hingeLeft()) {
            labels.add(new Object[] {p + g.gapSide() / 2, g.leafFrontY() + g.leafT() / 2, "Paslėptas vyris"});
        }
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

}
