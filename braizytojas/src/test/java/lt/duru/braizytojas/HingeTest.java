package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.HingeRule;
import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.FrontView;

/** Kiekvieno vyrio atskiras aukštis. */
class HingeTest {
    @TempDir
    Path dir;

    static DoorSpec custom() {
        DoorSpec s = new DoorSpec();
        s.setHingeHeights(List.of(1750.0, 250.0, 900.0)); // tvarka nesvarbi
        return s;
    }

    @Test
    void kiekvienasVyrisSavoAukštyje() {
        DoorSpec s = custom();
        assertEquals(3, s.hingeCount());
        assertEquals(List.of(250.0, 900.0, 1750.0), s.hingeHeights());
        DoorGeometry g = DoorGeometry.of(s);
        double half = g.hingeLen() / 2;
        assertEquals(g.leafBottom() + 250 + half, g.hingeCenters().get(0), 1e-9);
        assertEquals(g.leafBottom() + 900 + half, g.hingeCenters().get(1), 1e-9);
        assertEquals(g.leafBottom() + 1750 + half, g.hingeCenters().get(2), 1e-9);
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
    }

    @Test
    void tolygusIšdėstymasPagalNutylėjimą() {
        DoorSpec s = new DoorSpec();
        s.set(Param.HINGE_COUNT, 3);
        List<Double> c = DoorGeometry.of(s).hingeCenters();
        assertEquals(c.get(1) - c.get(0), c.get(2) - c.get(1), 1e-9);
    }

    @Test
    void pakeitusSkaičiųGrįžtamaPrieTolygaus() {
        DoorSpec s = custom();
        s.set(Param.HINGE_COUNT, 4);
        assertTrue(s.hingeHeights().isEmpty());
        assertEquals(4, DoorGeometry.of(s).hingeCenters().size());
    }

    @Test
    void perArtiArbaNetelpaKlaida() {
        DoorSpec s = new DoorSpec();
        s.setHingeHeights(List.of(250.0, 330.0, 1700.0));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.param() == Param.HINGE_COUNT));
        s.setHingeHeights(List.of(250.0, 2000.0));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.message().contains("netelpa")));
    }

    @Test
    void aukštaiVarčiaiVyrisPridedamasAutomatiškai() {
        DoorSpec s = new DoorSpec();
        assertEquals(0, HingeRule.apply(s), "įprastoms durims pakanka 2 vyrių");
        s.set(Param.OPENING_H, 2600);
        assertEquals(1, HingeRule.apply(s));
        assertEquals(3, s.hingeCount());
        assertTrue(Validator.validate(s).stream().noneMatch(i -> i.param() == Param.HINGE_COUNT), Validator.validate(s).toString());
        s.set(Param.HINGE_COUNT, 5); // daugiau nei reikia – paliekama
        assertEquals(0, HingeRule.apply(s));
        assertEquals(5, s.hingeCount());
    }

    @Test
    void sunkiaiVarčiaiPridedamaPagalApkrovą() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 1200);
        s.set(Param.LEAF_T, Param.LEAF_T.max);
        DoorGeometry g = DoorGeometry.of(s);
        int need = HingeRule.required(s, g);
        HingeRule.apply(s);
        assertEquals(Math.max(need, 2), s.hingeCount());
        assertTrue(DoorGeometry.of(s).hingeCapacityKg() >= g.leafMassKg() || s.hingeCount() == Param.HINGE_COUNT.max);
    }

    @Test
    void atskirosPadėtysIšlaikomos() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_H, 2600);
        s.setHingeHeights(List.of(250.0, 2050.0));
        assertEquals(1, HingeRule.apply(s));
        assertEquals(List.of(250.0, 1150.0, 2050.0), s.hingeHeights());
    }

    @Test
    void išsaugomaFaile() throws Exception {
        DoorSpec s = custom();
        Path f = dir.resolve("v.durys");
        ProjectFile.save(s, f);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        assertEquals(s, l.spec());
    }

    @Test
    void brėžinyjeMatmuoKiekvienamVyriui() {
        Drawing d = FrontView.build(custom(), 20);
        List<String> texts = d.prims().stream().filter(p -> p instanceof Prim.Text).map(p -> ((Prim.Text) p).text()).toList();
        // Grandinė: 250 iki pirmo, 650 ir 850 tarp vyrių apačių
        for (String t : new String[] {"250", "650", "850"}) assertTrue(texts.contains(t), t + " " + texts);
    }
}
