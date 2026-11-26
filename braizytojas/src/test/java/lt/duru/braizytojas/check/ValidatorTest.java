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

    private static boolean hasError(List<Issue> issues, Param p) {
        return issues.stream().anyMatch(i -> i.isError() && i.param() == p);
    }

    private static boolean hasWarning(List<Issue> issues, Param p) {
        return issues.stream().anyMatch(i -> !i.isError() && i.param() == p);
    }

    @Test
    void numatytasisProjektasBeKlaiduIrIspejimu() {
        assertTrue(Validator.validate(new DoorSpec()).isEmpty());
    }

    @Test
    void perSiauraVarcia() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 590); // varčia 494 mm
        assertTrue(hasError(Validator.validate(s), Param.OPENING_W));
    }

    @Test
    void perPlonaSienaVarciaiIrIslaidai() {
        DoorSpec s = new DoorSpec();
        s.set(Param.WALL, 55); // reikia 40 + 12 + 10 = 62
        assertTrue(hasError(Validator.validate(s), Param.WALL));
    }

    @Test
    void varciaTuriUzeitiAntIslaidos() {
        DoorSpec s = new DoorSpec();
        s.set(Param.STOP_W, 6); // užeina tik 3 mm
        assertTrue(hasError(Validator.validate(s), Param.STOP_W));
    }

    @Test
    void apvadasTuriUzdengtiMontavimoTarpa() {
        DoorSpec s = new DoorSpec();
        s.set(Param.ARCH_W, 30);
        assertTrue(hasError(Validator.validate(s), Param.ARCH_W));
        s.setArchitraves(Architraves.NONE);
        assertFalse(hasError(Validator.validate(s), Param.ARCH_W));
    }

    @Test
    void vyriaiPerArtiVienasKito() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_H, 1850);
        s.set(Param.HINGE_COUNT, 4);
        s.set(Param.HINGE_TOP, 500);
        s.set(Param.HINGE_BOTTOM, 600);
        assertTrue(hasError(Validator.validate(s), Param.HINGE_COUNT));
    }

    @Test
    void neiprastasRankenosAukstisTikIspejimas() {
        DoorSpec s = new DoorSpec();
        s.set(Param.HANDLE_H, 800);
        List<Issue> issues = Validator.validate(s);
        assertTrue(hasWarning(issues, Param.HANDLE_H));
        assertFalse(Validator.hasErrors(issues));
    }

    @Test
    void siaurasPraejimasIspejimas() {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 750); // praėjimas 602 mm
        assertTrue(hasWarning(Validator.validate(s), Param.OPENING_W));
    }

    @Test
    void perMazasStiklas() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.ISTIKLINTA);
        s.set(Param.OPENING_W, 600);
        s.set(Param.STILE_W, 250);
        assertTrue(hasError(Validator.validate(s), Param.STILE_W));
    }

    @Test
    void vyriaiTuriIslaikytiVarciosMase() {
        DoorSpec s = new DoorSpec();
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
        DoorSpec s = new DoorSpec();
        s.setHingeType(HingeType.PASLEPTI);
        s.set(Param.LEAF_T, 38);
        assertTrue(hasError(Validator.validate(s), Param.LEAF_T));
    }

    @Test
    void spynaTuriTilptiIStatramsti() {
        DoorSpec s = new DoorSpec();
        s.set(Param.STILE_W, 80); // korpusas 60 + 25 = 85 mm
        assertTrue(hasError(Validator.validate(s), Param.LOCK_BACKSET));
        s.setConstruction(Construction.AKLINA);
        assertFalse(hasError(Validator.validate(s), Param.LOCK_BACKSET));
    }

    @Test
    void nestandartinisAtstumasTarpAsiu() {
        DoorSpec s = new DoorSpec();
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
        DoorSpec s = new DoorSpec();
        s.set(Param.SECTION_Y, 2000);
        s.set(Param.OPENING_H, 2000);
        assertTrue(hasWarning(Validator.validate(s), Param.SECTION_Y));
    }
}
