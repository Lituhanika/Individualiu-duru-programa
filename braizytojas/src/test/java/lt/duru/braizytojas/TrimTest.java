package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.geom.Area;
import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.model.Trim;
import lt.duru.braizytojas.model.WindowUnit;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.views.SectionView;
import lt.duru.braizytojas.views.VerticalSection;

/** Durų su langais apvadai ir pjūviai. */
class TrimTest {
    /** Durys 900 × h su šoniniais langais (kairėje aukštesnis už duris), viršdurys ir žemas langas dešinėje. */
    static DoorSpec sample() {
        DoorSpec s = new DoorSpec();
        DoorGeometry g = DoorGeometry.of(s);
        double w = g.frameW(), h = g.frameH();
        s.setWindows(List.of(new WindowUnit(0, h, w, 400, 0, 50), new WindowUnit(-450, 0, 450, h + 400, 0, 50),
                new WindowUnit(w, 0, 500, 1000, 0, 50)));
        return s;
    }

    private static Area union(DoorSpec s) {
        Area a = new Area();
        for (Trim.Piece p : Trim.pieces(s)) a.add(new Area(p.shape().path()));
        return a;
    }

    @Test
    void beLanguNaudojamiDuruApvadai() {
        assertFalse(Trim.active(new DoorSpec()));
        assertTrue(Trim.active(sample()));
    }

    @Test
    void siulesApvadasCentruotas() {
        DoorSpec s = sample();
        double aw = s.get(Param.ARCH_W), h = DoorGeometry.of(s).frameH();
        Trim.Piece seam = Trim.pieces(s).stream().filter(p -> p.vertical() && p.name().contains("siūlėje"))
                .filter(p -> Math.abs(p.shape().bounds()[0] + aw / 2) < 1e-6).findFirst().orElseThrow();
        assertEquals(aw / 2, seam.shape().bounds()[2], 1e-6);
        // Kairysis langas aukštesnis: siūlė eina per durų ir viršdurio aukštį iki viršaus
        assertTrue(seam.shape().bounds()[3] > h + 300);
    }

    @Test
    void apvadaiBeTarpu() {
        DoorSpec s = sample();
        Area a = union(s);
        DoorGeometry g = DoorGeometry.of(s);
        double w = g.frameW(), h = g.frameH(), aw = s.get(Param.ARCH_W);
        // Siūlės ašys ir išoriniai kraštai – visur padengti
        for (double y = 10; y < h + 400 - 30; y += 5) {
            assertTrue(a.contains(0, y), "siūlė x=0, y=" + y);
            assertTrue(a.contains(-450 + 20 - aw / 2, y), "kairysis kraštas, y=" + y);
        }
        for (double x = 5; x < w - 5; x += 5) assertTrue(a.contains(x, h), "siūlė virš durų, x=" + x);
        for (double y = 10; y < 1000 - 30; y += 5) assertTrue(a.contains(w, y), "siūlė dešinėje, y=" + y);
        // Sandūra, kur baigiasi žemas langas, ir viršdurio šonas virš jos
        for (double y = 1000 - 25; y < h + 380; y += 2) {
            assertTrue(a.contains(w - 20 + aw / 2, y), "durų dešinysis kraštas, y=" + y);
        }
        for (double x = w - 20 + 1; x < w + 500 - 20; x += 2) assertTrue(a.contains(x, 1000 - 20 + 1), "lango viršus, x=" + x);
    }

    @Test
    void pjuviaiApimaLangus() {
        DoorSpec s = sample();
        s.set(Param.SECTION_Y, 1500);
        Bounds aa = SectionView.build(s, 10).bounds();
        assertTrue(aa.minX < -450 - 250, "A–A siena už kairiojo lango");
        Bounds bb = VerticalSection.build(s, 10).bounds();
        assertTrue(bb.maxY > DoorGeometry.of(s).frameH() + 400 + 250, "B–B siena virš viršdurio");
    }

    @Test
    void aprasymeLangai() {
        String d = Pricing.describe(Order.single(sample()).position(0));
        assertTrue(d.contains("su langais: L1 900 × 400 mm"), d);
    }

    @Test
    void siulesApvadasNeturiUzeitiAntStiklo() {
        DoorSpec s = sample();
        assertTrue(Validator.validate(s).stream().noneMatch(i -> i.message().contains("siūlės apvadas")));
        s.set(Param.ARCH_W, 120);
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.message().contains("siūlės apvadas")));
    }
}
