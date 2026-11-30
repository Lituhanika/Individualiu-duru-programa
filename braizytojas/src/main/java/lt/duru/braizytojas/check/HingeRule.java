package lt.duru.braizytojas.check;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Param;

/**
 * Automatinis vyrių skaičius: kai varčios masė viršija vyrių apkrovą arba varčia aukšta, vyriai pridedami patys.
 * Vyriai tik pridedami (sumažinti galima tol, kol jų užtenka); pridedama tiek, kiek telpa su
 * {@link Validator#MIN_HINGE_SPACING} tarpais.
 */
public final class HingeRule {
    private HingeRule() {
    }

    /** Kiek vyrių reikia: masė / vieno vyrio apkrova, aukštai varčiai – bent 3. */
    public static int required(DoorSpec s, DoorGeometry g) {
        int n = Math.max(2, (int) Math.ceil(g.leafMassKg() / s.hingeType().capacityKg - 1e-9));
        if (g.leafH() > Validator.MAX_LEAF_H) n = Math.max(n, 3);
        return Math.min(n, (int) Param.HINGE_COUNT.max);
    }

    /** Prireikus prideda vyrių; grąžina pridėtų vyrių skaičių (0 – nieko nekeista). */
    public static int apply(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        int have = s.hingeCount();
        int need = required(s, g);
        if (have >= need) return 0;
        if (s.hingeHeights().isEmpty()) {
            List<Double> c = g.hingeCenters();
            double span = c.get(c.size() - 1) - c.get(0);
            int fit = (int) Math.floor(span / Validator.MIN_HINGE_SPACING + 1e-9) + 1;
            int n = Math.min(need, fit);
            if (n <= have) return 0;
            s.set(Param.HINGE_COUNT, n);
        } else {
            // Atskiros padėtys išlaikomos – naujas vyris įstatomas didžiausio tarpo viduryje.
            List<Double> h = new ArrayList<>(s.hingeHeights());
            while (h.size() < need) {
                int best = -1;
                double gap = 0;
                for (int i = 1; i < h.size(); i++) {
                    if (h.get(i) - h.get(i - 1) > gap) {
                        gap = h.get(i) - h.get(i - 1);
                        best = i;
                    }
                }
                if (best < 0 || gap / 2 < Validator.MIN_HINGE_SPACING) break;
                h.add(best, (double) Math.round((h.get(best - 1) + gap / 2) / 10) * 10);
            }
            if (h.size() <= have) return 0;
            s.setHingeHeights(h);
        }
        return s.hingeCount() - have;
    }

    /** Pritaiko visoms užsakymo pozicijoms; grąžina, ar kas nors pakeista. */
    public static boolean applyAll(Order o) {
        boolean changed = false;
        for (Order.Position p : o.positions()) changed |= apply(p.spec()) > 0;
        return changed;
    }
}
