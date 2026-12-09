package lt.duru.braizytojas.check;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;

class ValidatorTest {

    /** Projektas su stakta 870 × 2065 (anga be montavimo tarpo). */
    static DoorSpec std() {
        DoorSpec s = new DoorSpec();
        s.set(lt.duru.braizytojas.model.Param.OPENING_W, 870);
        s.set(lt.duru.braizytojas.model.Param.OPENING_H, 2065);
        s.set(Param.PROFILE, 30);
        return s;
    }

    private static boolean hasError(List<Issue> issues, Param p) {
        return issues.stream().anyMatch(i -> i.isError() && i.param() == p);
    }

    private static boolean hasWarning(List<Issue> issues, Param p) {
        return issues.stream().anyMatch(i -> !i.isError() && i.param() == p);
    }

    @Test
    void numatytasisProjektasBeKlaiduIrIspejimu() {
        assertTrue(Validator.validate(std()).isEmpty());
    }

    @Test
    void perSiauraVarcia() {
        DoorSpec s = std();
        s.set(Param.OPENING_W, 560); // varčia 494 mm
        assertTrue(hasError(Validator.validate(s), Param.OPENING_W));
    }

    @Test
    void perPlonaSienaVarciaiIrIslaidai() {
        DoorSpec s = std();
        s.set(Param.WALL, 55); // reikia 40 + 12 + 10 = 62
        assertTrue(hasError(Validator.validate(s), Param.WALL));
    }

    @Test
    void varciaTuriUzeitiAntIslaidos() {
        DoorSpec s = std();
        s.set(Param.STOP_W, 6); // užeina tik 3 mm
        assertTrue(hasError(Validator.validate(s), Param.STOP_W));
    }

    @Test
    void apvadasTuriTilptiAntStaktos() {
        DoorSpec s = std();
        s.set(Param.PROFILE, 16); // apvadas užeina 20 mm – stakta per siaura
        assertTrue(hasError(Validator.validate(s), Param.PROFILE));
        s.setArchitraves(Architraves.NONE);
        assertFalse(hasError(Validator.validate(s), Param.PROFILE));
    }

    @Test
    void vyriaiPerArtiVienasKito() {
        DoorSpec s = std();
        s.set(Param.OPENING_H, 1835);
        s.set(Param.HINGE_COUNT, 4);
        s.set(Param.HINGE_TOP, 500);
        s.set(Param.HINGE_BOTTOM, 600);
        assertTrue(hasError(Validator.validate(s), Param.HINGE_COUNT));
    }

    @Test
    void neiprastasRankenosAukstisTikIspejimas() {
        DoorSpec s = std();
        s.set(Param.HANDLE_H, 800);
        List<Issue> issues = Validator.validate(s);
        assertTrue(hasWarning(issues, Param.HANDLE_H));
        assertFalse(Validator.hasErrors(issues));
    }

    @Test
    void siaurasPraejimasIspejimas() {
        DoorSpec s = std();
        s.set(Param.OPENING_W, 750); // praėjimas 602 mm
        assertTrue(hasWarning(Validator.validate(s), Param.OPENING_W));
    }

    @Test
    void perMazasStiklas() {
        DoorSpec s = std();
        s.setConstruction(Construction.ISTIKLINTA);
        s.set(Param.OPENING_W, 600);
        s.set(Param.STILE_W, 250);
        assertTrue(hasError(Validator.validate(s), Param.STILE_W));
    }

    @Test
    void vyriaiTuriIslaikytiVarciosMase() {
        DoorSpec s = std();
        s.set(Param.OPENING_W, 1150);
        s.set(Param.OPENING_H, 2600);
        s.set(Param.LEAF_T, 50); // apie 64 kg, 2 įsukami vyriai – 40 kg
        assertTrue(hasError(Validator.validate(s), Param.HINGE_COUNT));
        s.setHingeType(HingeType.PASLEPTI);
        s.set(Param.HINGE_COUNT, 2); // 2 × 40 kg
        assertFalse(hasError(Validator.validate(s), Param.HINGE_COUNT));
    }

    @Test
    void pasleptiemsVyriamsReikiaStorosVarcios() {
        DoorSpec s = std();
        s.setHingeType(HingeType.PASLEPTI);
        s.set(Param.LEAF_T, 38);
        assertTrue(hasError(Validator.validate(s), Param.LEAF_T));
    }

    @Test
    void spynaTuriTilptiIStatramsti() {
        DoorSpec s = std();
        s.set(Param.STILE_W, 80); // korpusas 60 + 25 = 85 mm
        assertTrue(hasError(Validator.validate(s), Param.LOCK_BACKSET));
        s.setConstruction(Construction.AKLINA);
        assertFalse(hasError(Validator.validate(s), Param.LOCK_BACKSET));
    }

    @Test
    void nestandartinisAtstumasTarpAsiu() {
        DoorSpec s = std();
        s.set(Param.LOCK_OFFSET, 80);
        assertTrue(hasWarning(Validator.validate(s), Param.LOCK_OFFSET));
        s.setLockType(LockType.WC);
        s.set(Param.LOCK_OFFSET, 78);
        assertFalse(hasWarning(Validator.validate(s), Param.LOCK_OFFSET));
        s.setLockType(LockType.SKLASTIS);
        s.set(Param.LOCK_OFFSET, 80); // be cilindro – atstumas nenaudojamas
        assertFalse(hasWarning(Validator.validate(s), Param.LOCK_OFFSET));
    }

    @Test
    void pjuvisTuriKirstiVarcia() {
        DoorSpec s = std();
        s.set(Param.SECTION_Y, 2000);
        s.set(Param.OPENING_H, 2000);
        assertTrue(hasWarning(Validator.validate(s), Param.SECTION_Y));
    }
}
