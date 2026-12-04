package lt.duru.braizytojas.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Info;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Options.HingeType;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;

class ProjectFileTest {
    @TempDir
    Path dir;

    @Test
    void issaugotasProjektasAtkuriamasTiksliai() throws Exception {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 950);
        s.set(Param.GAP_SIDE, 2.5);
        s.setConstruction(Construction.ISTIKLINTA);
        s.setHingeSide(HingeSide.DESININES);
        s.setArchitraves(Architraves.ONE);
        s.setHingeType(HingeType.KORTINIAI);
        s.setHandleType(HandleType.SPYNA_VIRSUJE);
        s.setLockType(LockType.WC);
        s.setInfo(Info.CLIENT, "Jonas Jonaitis, Šiauliai");
        Path f = dir.resolve("p.durys");
        ProjectFile.save(s, f);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertEquals(s, l.spec());
        assertTrue(l.warnings().isEmpty());
        assertTrue(Files.readString(f, StandardCharsets.UTF_8).contains("Šiauliai"));
    }

    @Test
    void neteisingosReiksmesPataisomosSuIspejimais() throws Exception {
        Path f = dir.resolve("blogas.durys");
        Files.writeString(f, "opening_w=99999\nwall=abc\nconstruction=NEZINOMA\nleaf_t=45,5\n", StandardCharsets.UTF_8);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertEquals(Param.OPENING_W.max, l.spec().get(Param.OPENING_W));
        assertEquals(Param.WALL.defaultValue, l.spec().get(Param.WALL));
        assertEquals(Construction.REMINE, l.spec().construction());
        assertEquals(46, l.spec().get(Param.LEAF_T)); // suapvalinta iki 1 mm žingsnio
        assertEquals(4, l.warnings().size());
    }
}
