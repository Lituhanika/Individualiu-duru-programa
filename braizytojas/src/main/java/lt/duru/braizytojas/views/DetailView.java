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
        double rv = Math.max(DoorGeometry.leafSideReveal(s), s.get(Param.ARCH_REVEAL_B));
        double left = Math.min(0, g.profile() - rv - aw) - 30;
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
        d.edit(Param.PROFILE).dimH(0, fy, p, fy, topY + tier, null);
        boolean falc = s.falc();
        double fw = s.get(Param.FALC_W);
        double body = g.leafT() - g.lipT();
        double stopFace = face + sgn * (body + s.get(Param.SEAL_GAP));
        boolean jambLip = s.jambLip();
        double lw = s.get(Param.JAMB_LIP_W), lt = s.get(Param.JAMB_LIP_T);
        double lipFace = g.reverse() ? 0 : dep, lipSgn = g.reverse() ? 1 : -1; // falcas – priešingoje varstymui pusėje
        if (falc) d.edit(Param.FALC_W).dimH(p - fw, stopFace, p, stopFace, topY + tier * 2, null);
        else if (jambLip) d.edit(Param.JAMB_LIP_W).dimH(p, lipFace, p + lw, lipFace, topY + tier * 2, null);
        else d.edit(Param.STOP_W).dimH(p, g.stopFrontY(), p + g.stopW(), g.stopFrontY(), topY + tier, null);
        // Visas staktos plotis (su išlaida ar falcu): keičiant keičiamas profilis, išlaida / falcas lieka
        double whole = falc ? p : p + (jambLip ? lw : g.stopW());
        int wholeTier = jambLip ? 3 : 2;
        if (!falc) d.edit(Param.PROFILE).dimH(0, fy, whole, fy, topY + tier * wholeTier, null);
        // Matoma staktos juosta kitoje (viršutinėje) pusėje – virš apvado
        if (backArch && frontArch) { // tik viršutinis apvadas – jo juosta jau parodyta apačioje
            double rvBack = arch.stream().filter(a -> a[0] >= dep).mapToDouble(a -> a[2]).findFirst().orElse(0);
            double rvBackEnd = falc && revealParam(g, false) == Param.ARCH_REVEAL ? g.leafLeft() : p;
            if (rvBackEnd - (p - rvBack) > 0.5) {
                d.edit(revealParam(g, false)).dimH(p - rvBack, fy, rvBackEnd, fy, topY + tier * (falc || jambLip ? 4 : 3), null);
            }
        }

        // Apačioje: apvado plotis, matoma staktos juosta, tarpas iki varčios.
        double botY = r[1] - d.paper(2);
        double by = frontArch ? -s.get(Param.ARCH_T) : 0;
        if (!arch.isEmpty()) {
            d.edit(Param.ARCH_W).dimH(p - rv - aw, by, p - rv, by, botY - tier, null);
            boolean leafSide = revealParam(g, frontArch) == Param.ARCH_REVEAL;
            double rvEnd = s.falc() && leafSide ? g.leafLeft() : p;
            if (rvEnd - (p - rv) > 0.5) d.edit(revealParam(g, frontArch)).dimH(p - rv, by, rvEnd, by, botY - tier * 2, null);
        }
        int gapTier = arch.isEmpty() ? 1 : (rv > 0 ? 3 : 2);
        double gapEnd = g.leafLeft();
        if (falc) {
            // Tarpas falce, užlaida nuo varčios krašto ir matoma staktos juosta iki užlaidos
            double bodyEdge = p - fw + g.gapSide();
            d.edit(Param.GAP_SIDE).dimH(p - fw, face, bodyEdge, face, botY - tier * gapTier, null);
            d.edit(Param.LEAF_LAP).dimH(g.leafLeft(), face - sgn * g.lipT(), bodyEdge, face, botY - tier * (gapTier + 1), null);
            d.edit(Param.PROFILE).dimH(0, by, g.leafLeft(), face - sgn * g.lipT(), botY - tier * (gapTier + 2), null);
        } else {
            d.edit(Param.GAP_SIDE).dimH(p, g.leafFrontY(), gapEnd, g.leafFrontY(), botY - tier * gapTier, null);
            // Nuo staktos išorės (sienos pusės) iki varčios krašto – keičiant keičiamas staktos profilis
            d.edit(Param.PROFILE).dimH(0, by, gapEnd, g.leafFrontY(), botY - tier * (gapTier + 1), null);
        }

        // Dešinėje: varčios ir išlaidos storiai, staktos gylis, apvado storis.
        double rx = r[2] + d.paper(2);
        double fx = r[2];
        d.edit(Param.LEAF_T).dimV(fx, g.leafFrontY(), fx, g.leafFrontY() + g.leafT(), rx + tier, null);
        if (jambLip) d.edit(Param.JAMB_LIP_T).dimV(p + lw, lipFace, p + lw, lipFace + lipSgn * lt, rx + tier * 3, null);
        if (falc) {
            d.edit(Param.LIP_T).dimV(g.leafLeft(), face, g.leafLeft(), face - sgn * g.lipT(), rx + tier * 3, null);
            d.edit(Param.SEAL_GAP).dimV(p - fw / 2, face + sgn * body, p - fw / 2, stopFace, rx + tier * 3, null);
        }
        // Lygiai varčiai falco gylis lygus varčios storiui – atskiras matmuo nereikalingas
        d.edit(Param.WALL).dimV(p, 0, p, dep, rx + tier * 2, null);
        for (double[] a : arch) d.edit(Param.ARCH_T).dimV(p - a[2], a[0], p - a[2], a[1], rx + tier, null);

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
            labels.add(new Object[] {p + g.stopW() / 2, (g.reverse() ? g.leafFrontY() - 3 : g.leafFrontY() + g.leafT() + 12),
                "Išlaida (staktoje)"});
            if (g.stopW() >= SectionView.SEAL_W + 4) {
                double sy = g.reverse() ? g.leafFrontY() - SectionView.SEAL_D / 2 : g.leafFrontY() + g.leafT() + SectionView.SEAL_D / 2;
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

    /**
     * Kuris parametras – matoma staktos juosta pjūvio apatinėje ({@code front}) ar viršutinėje pusėje:
     * varčios pusė – {@link Param#ARCH_REVEAL}, kita – {@link Param#ARCH_REVEAL_B} (kaip {@code architraveRows}).
     */
    static Param revealParam(DoorGeometry g, boolean front) {
        return front != g.reverse() ? Param.ARCH_REVEAL : Param.ARCH_REVEAL_B;
    }
}
