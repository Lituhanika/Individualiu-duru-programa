package lt.duru.braizytojas.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.Swing;

class DoorGeometryTest {

    /** Projektas su stakta 870 × 2065 (anga be montavimo tarpo). */
    static DoorSpec std() {
        DoorSpec s = new DoorSpec();
        s.set(lt.duru.braizytojas.model.Param.OPENING_W, 870);
        s.set(lt.duru.braizytojas.model.Param.OPENING_H, 2065);
        return s;
    }

    @Test
    void staktaIrVarciaSkaiciuojamosPagalAnga() {
        DoorGeometry g = DoorGeometry.of(std());
        // Anga 900 × 2080, montavimo tarpas 15 → stakta 870 × 2065
        assertEquals(870, g.frameW());
        assertEquals(2065, g.frameH());
        // Varčia: 870 − 2·30 − 2·3 = 804; 2065 − 30 − 3 − 8 = 2024
        assertEquals(804, g.leafW());
        assertEquals(2024, g.leafH());
        assertEquals(33, g.leafLeft());
        assertEquals(837, g.leafRight());
        assertEquals(2032, g.leafTop());
    }

    @Test
    void vyriaiIsdestomiNuoKraštuIrTolygiai() {
        DoorSpec s = std();
        assertEquals(List.of(308.0, 1782.0), DoorGeometry.of(s).hingeCenters());
        s.set(Param.HINGE_COUNT, 3);
        assertEquals(List.of(308.0, 1045.0, 1782.0), DoorGeometry.of(s).hingeCenters());
    }

    @Test
    void laisvasPraejimasIrUzleidimasAntIslaidos() {
        DoorGeometry g = DoorGeometry.of(std());
        // 870 − 60 − 15 − max(3 + 40, 15) = 752
        assertEquals(752, g.clearWidth());
        assertEquals(12, g.stopOverlap());
    }

    @Test
    void konstrukcijaNustatoFilingusArbaStikla() {
        DoorSpec s = std();
        DoorGeometry remine = DoorGeometry.of(s);
        assertEquals(2, remine.panels().size());
        assertNull(remine.glass());
        // Filingai tarp statramsčių: 804 − 2·120 = 564 pločio
        assertEquals(564, remine.panels().get(0).w());

        s.setConstruction(Construction.ISTIKLINTA);
        DoorGeometry glass = DoorGeometry.of(s);
        assertNotNull(glass.glass());
        assertTrue(glass.panels().isEmpty());
        // Stiklas nuo vidurinio skersinio viršaus iki viršutinio skersinio
        assertEquals(1060, glass.glass().y());
        assertEquals(2032 - 150, glass.glass().top());

        s.setConstruction(Construction.AKLINA);
        assertTrue(DoorGeometry.of(s).panels().isEmpty());
    }

    @Test
    void spynosKorpusasIrVarciosMase() {
        DoorSpec s = std();
        DoorGeometry g = DoorGeometry.of(s);
        // Korpusas: 60 + 25 mm pločio, nuo cilindro (928) −60 iki rankenos (1000) +60
        assertEquals(85, g.lockBody().w());
        assertEquals(868, g.lockBody().y());
        assertEquals(1060, g.lockBody().top());
        assertEquals(837 - 85, g.lockBody().x());
        // 0,804 × 2,024 m × 0,04 m × 520 kg/m³ ≈ 33,8 kg; 2 įsukami vyriai po 20 kg
        assertEquals(33.8, g.leafMassKg(), 0.1);
        assertEquals(40, g.hingeCapacityKg());

        s.setLockType(Options.LockType.SKLASTIS);
        assertEquals(1000, DoorGeometry.of(s).lockY());
    }

    @Test
    void varstymasIrVyriuPusePjuvyje() {
        DoorSpec s = std();
        DoorGeometry std = DoorGeometry.of(s);
        assertEquals(0, std.leafFrontY());
        assertEquals(40, std.stopFrontY());
        assertEquals(33, std.pivotX());

        s.setSwing(Swing.ATVIRKSTINIS);
        s.setHingeSide(HingeSide.DESININES);
        DoorGeometry rev = DoorGeometry.of(s);
        assertEquals(80, rev.leafFrontY());
        assertEquals(0, rev.stopFrontY()); // išlaida staktoje – nuo priekio iki varčios
        assertEquals(120, rev.pivotY());
        assertEquals(837, rev.pivotX());
        assertEquals(33 + 60, rev.handleX());
    }
}
