package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.check.Issue;
import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.LeafType;
import lt.duru.braizytojas.model.Param;

/** Užlaidinė varčia, kurios užlaida guli ant staktos priekio, o varčia įeina į staktos falcą. */
class FalcTest {
    @TempDir
    Path dir;

    /** Matmenys iš pavyzdinio brėžinio: stakta 60, varčia 40, užlaida 12 × 14, falcas 12, tarpai 3 ir 5. */
    static DoorSpec sample() {
        DoorSpec s = new DoorSpec();
        s.setLeafType(LeafType.FALCINE);
        s.set(Param.PROFILE, 60);
        s.set(Param.LEAF_T, 40);
        s.set(Param.LIP_T, 14);
        s.set(Param.LEAF_LAP, 12);
        s.set(Param.FALC_W, 12);
        s.set(Param.SEAL_GAP, 5);
        s.set(Param.GAP_SIDE, 3);
        s.setArchitraves(Architraves.NONE);
        return s;
    }

    @Test
    void geometrijaKaipBrezinyje() {
        DoorGeometry g = DoorGeometry.of(sample());
        assertEquals(39, g.leafLeft(), 1e-9, "matoma staktos juosta iki užlaidos");
        assertEquals(-14, g.leafFrontY(), 1e-9, "užlaida išsikiša prieš staktą");
        assertEquals(31, g.stopFrontY(), 1e-9, "atrama už varčios: 26 + 5");
        assertEquals(9, g.stopOverlap(), 1e-9, "varčia į falcą už tarpo");
        assertEquals(g.frameW() - 2 * 39, g.leafW(), 1e-9);
    }

    @Test
    void patikraIrDetales() {
        DoorSpec s = sample();
        List<Issue> issues = Validator.validate(s);
        assertFalse(Validator.hasErrors(issues), issues.toString());
        List<Item> items = CutList.build(s);
        Item side = items.stream().filter(i -> i.name().equals("Staktos šonas (vyrių pusė)")).findFirst().orElseThrow();
        assertEquals(60, side.thickness(), 1e-9, "falcas išfrezuojamas profilyje – ruošinys nestorėja");
        assertTrue(side.note().contains("Falcas 12×31"), side.note());
        // Apvadas varčios pusėje statomas už užlaidos krašto: juosta 5 mm skaičiuojama nuo užlaidos
        s.setArchitraves(Architraves.BOTH);
        s.set(Param.ARCH_REVEAL, 5);
        assertEquals(5 + 12 - 3 + 12, DoorGeometry.leafSideReveal(s), 1e-9);
        DoorGeometry g = DoorGeometry.of(s);
        assertEquals(g.leafLeft() - 5, g.profile() - DoorGeometry.leafSideReveal(s), 1e-9, "apvadas 5 mm už užlaidos");
    }

    @Test
    void senaUzlaidineTampaUzlaidaAntStaktos() throws Exception {
        Path f = dir.resolve("senas.durys");
        java.nio.file.Files.writeString(f, "format=2\ndoors.count=1\ndoor.1.leaf_type=UZLAIDINE\ndoor.1.profile=60\n"
                + "door.1.leaf_lap=21\ndoor.1.gap_side=3\ndoor.1.arch_reveal=47\n", java.nio.charset.StandardCharsets.UTF_8);
        ProjectFile.LoadedOrder l = ProjectFile.loadOrder(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        DoorSpec s = l.order().position(0).spec();
        assertTrue(s.falc());
        assertEquals(12, s.get(Param.LEAF_LAP), 1e-9);
        assertEquals(26, s.get(Param.ARCH_REVEAL), 1e-9);
        // Varčios kraštas ir apvadas – ten pat, kur buvo senajame tipe (60 − 21 = 39; apvadas 47 nuo staktos krašto)
        assertEquals(39, DoorGeometry.of(s).leafLeft(), 1e-9);
        assertEquals(47, DoorGeometry.leafSideReveal(s), 1e-9);
    }

    @Test
    void issaugomaFaile() throws Exception {
        DoorSpec s = sample();
        Path f = dir.resolve("falc.durys");
        ProjectFile.save(s, f);
        DoorSpec l = ProjectFile.load(f).spec();
        assertTrue(l.falc());
        assertEquals(12, l.get(Param.FALC_W), 1e-9);
        assertEquals(5, l.get(Param.SEAL_GAP), 1e-9);
    }
}
