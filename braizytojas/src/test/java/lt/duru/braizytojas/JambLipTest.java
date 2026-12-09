package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Param;

/** Lygi varčia, į kurios krašto išpjovą įeina staktos falcas (brėžinys: stakta 40, falcas 12, tarpas 3, 43). */
class JambLipTest {
    static DoorSpec sample() {
        DoorSpec s = new DoorSpec();
        s.setLeafType(LeafType.STAKTOS_FALCAS);
        s.set(Param.PROFILE, 40);
        s.set(Param.WALL, 126);
        s.set(Param.GAP_SIDE, 3);
        s.set(Param.LEAF_T, 40);
        s.set(Param.JAMB_LIP_W, 12);
        s.set(Param.JAMB_LIP_T, 15);
        return s;
    }

    @Test
    void matmenysKaipBrezinyje() {
        DoorGeometry g = DoorGeometry.of(sample());
        assertEquals(43, g.leafLeft(), 1e-9, "nuo staktos išorės iki varčios krašto: 40 + 3");
        // Varčia ir falcas – priešingoje varstymui pusėje: varčia lygi su staktos galu, atsidaro nuo falco
        assertEquals(126 - 40, g.leafFrontY(), 1e-9, "varčia lygi su staktos paviršiumi falco pusėje");
        assertEquals(126 - 15, g.stopFrontY(), 1e-9, "falcas – toje pačioje pusėje");
        assertEquals(126 - 40, g.pivotY(), 1e-9, "vyrio ašis – varčios paviršiuje varstymo pusėje");
        assertEquals(9, g.stopOverlap(), 1e-9, "falcas užeina ant varčios: 12 − 3");
    }

    @Test
    void patikraIrDetales() {
        DoorSpec s = sample();
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
        Item side = CutList.build(s).stream().filter(i -> i.name().equals("Staktos šonas (vyrių pusė)")).findFirst().orElseThrow();
        assertEquals(52, side.thickness(), 1e-9, "ruošinys 40 + 12 falcui");
        assertTrue(side.note().contains("Falcas priekyje 12×15"), side.note());
        // Per storas falcas – klaida
        s.set(Param.JAMB_LIP_T, 35);
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.isError() && i.param() == Param.JAMB_LIP_T));
    }

    @Test
    void staktosPlotisIslaikomasKeiciantTipa() {
        DoorSpec s = new DoorSpec();
        DoorGeometry g = DoorGeometry.of(s);
        assertEquals(40, g.profile() + g.stopW(), 1e-9, "lygi: visa stakta 40");
        s.changeLeafType(LeafType.FALCINE);
        assertEquals(52, DoorGeometry.of(s).profile(), 1e-9, "uzlaida ant staktos: 40 + falcas 12");
        s.changeLeafType(LeafType.STAKTOS_FALCAS);
        assertEquals(52, s.get(Param.PROFILE) + s.get(Param.JAMB_LIP_W), 1e-9, "staktos falcas: 40 + 12");
        // Pakeistas mazge B plotis (45) išlieka keičiant tipą
        s.set(Param.PROFILE, 45);
        s.changeLeafType(LeafType.LYGI);
        assertEquals(45, s.frameWidth(LeafType.LYGI), 1e-9);
        s.changeLeafType(LeafType.FALCINE);
        assertEquals(57, s.get(Param.PROFILE), 1e-9, "45 + falcas 12");
        s.changeLeafType(LeafType.STAKTOS_FALCAS);
        assertEquals(45, s.get(Param.PROFILE), 1e-9);
    }
    @Test
    void staktosPlotisKaipMazgeB() {
        DoorSpec s = new DoorSpec();
        assertEquals(40, s.shownFrameWidth(), 1e-9, "lygi: 28 + išlaida 12");
        s.setShownFrameWidth(45);
        assertEquals(33, s.get(Param.PROFILE), 1e-9);
        s.changeLeafType(LeafType.FALCINE);
        assertEquals(s.get(Param.PROFILE), s.shownFrameWidth(), 1e-9, "užlaida: visas plotis su falcu");
    }
}
