package lt.duru.braizytojas.views;

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;

import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.WindowUnit;

/**
 * Lango pjūvis per staktą: dvi staktos dalys (profilis × sienos gylis) su stiklo falcu, stiklas ir stiklajuostės.
 * Falcas – stiklajuostės pločio ({@link WindowUnit#BEAD_W}), stiklajuostės – varčios pusėje; stiklas įeina į falcą
 * {@link Param#GLASS_REBATE}. Vietinės koordinatės: u – išilgai pjūvio, v – per sienos storį.
 */
final class WindowSection {
    private WindowSection() {
    }

    /** Stiklajuosčių (varčios) pusė: v = 0 ar v = gylis. */
    static boolean beadAtZero(DoorGeometry g) {
        return g.leafFrontY() + g.leafT() / 2 < g.depth() / 2;
    }

    /**
     * Lango staktos pjūvis tarp išorinių kraštų {@code u0} ir {@code u1}.
     *
     * @param u    langas
     * @param at   pjūvio linijos vieta (dekoratyvinėms stiklajuostėms)
     * @param swap {@code true} – vertikaliam pjūviui (u – aukštis y, v – x)
     */
    static void draw(Drawing d, DoorSpec s, DoorGeometry g, double u0, double u1, WindowUnit u, double at,
                     boolean swap) {
        double p = u.profile();
        double dep = g.depth(), gt = CutList.GLASS_T, bw = WindowUnit.BEAD_W, reb = s.get(Param.GLASS_REBATE);
        double bh = Math.max(5, Math.min(s.get(Param.BEAD_H), dep - gt - 10));
        boolean zero = beadAtZero(g);
        // v intervalai: stiklajuostė ir stiklas
        double[] bead = zero ? new double[] {0, bh} : new double[] {dep - bh, dep};
        double[] glass = zero ? new double[] {bh, bh + gt} : new double[] {dep - bh - gt, dep - bh};
        double[] rebate = {Math.min(bead[0], glass[0]), Math.max(bead[1], glass[1])};

        Area frame = VerticalSection.rect(u0, u0 + p, 0, dep);
        frame.add(VerticalSection.rect(u1 - p, u1, 0, dep));
        frame.subtract(VerticalSection.rect(u0 + p - bw, u0 + p, rebate[0], rebate[1]));
        frame.subtract(VerticalSection.rect(u1 - p, u1 - p + bw, rebate[0], rebate[1]));
        Area beads = VerticalSection.rect(u0 + p - bw, u0 + p, bead[0], bead[1]);
        beads.add(VerticalSection.rect(u1 - p, u1 - p + bw, bead[0], bead[1]));
        Area gl = VerticalSection.rect(u0 + p - reb, u1 - p + reb, glass[0], glass[1]);
        // Dekoratyvinės stiklajuostės ant stiklo; vienoje pusėje – ten, kur ir laikančios stiklajuostės
        Area bars = new Area();
        java.util.List<Area> areas = u.barPieces().stream().map(lt.duru.braizytojas.model.GlassBars.Piece::area).toList();
        double bt = u.bars().thick();
        for (double[] r : lt.duru.braizytojas.model.GlassBars.cut(areas, at, !swap)) {
            if (zero || u.bars().both()) bars.add(VerticalSection.rect(r[0], r[1], glass[0] - bt, glass[0]));
            if (!zero || u.bars().both()) bars.add(VerticalSection.rect(r[0], r[1], glass[1], glass[1] + bt));
        }
        if (swap) {
            AffineTransform t = new AffineTransform(0, 1, 1, 0, 0, 0);
            frame.transform(t);
            beads.transform(t);
            gl.transform(t);
            bars.transform(t);
        }
        VerticalSection.hatchArea(d, frame, SectionView.HATCH_WOOD, 45);
        VerticalSection.outlineArea(d, frame);
        VerticalSection.hatchArea(d, beads, SectionView.HATCH_WOOD, 135);
        VerticalSection.outlineArea(d, beads);
        VerticalSection.outlineArea(d, gl);
        VerticalSection.hatchArea(d, bars, SectionView.HATCH_WOOD, 135);
        VerticalSection.outlineArea(d, bars);
    }
}
