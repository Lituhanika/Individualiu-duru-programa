package lt.duru.braizytojas.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.io.ProjectFile;

class WindowUnitTest {
    @TempDir
    Path dir;

    @Test
    void irasasAtkuriamasTiksliai() {
        WindowUnit u = new WindowUnit(-450.5, 0, 450.5, 2080, 0, 55);
        assertEquals(u, WindowUnit.decode(u.encode()));
        assertEquals(new WindowUnit(1, 2, 300, 400, 50, 40), WindowUnit.decode("1;2;300,0;400;50;40"));
    }

    @Test
    void matmenysApribojami() {
        WindowUnit u = new WindowUnit(0, 0, 10, 10, 999, 999);
        assertEquals(WindowUnit.MIN, u.w());
        assertEquals(WindowUnit.MIN, u.h());
        assertEquals(WindowUnit.MIN / 3, u.profile());
        assertEquals(WindowUnit.MIN - 2 * u.profile(), u.rise());
    }

    @Test
    void persidengimasNeskaiciuojaGretimuKrastu() {
        double[] door = {0, 0, 900, 2080};
        assertFalse(WindowUnit.overlap(new WindowUnit(900, 0, 400, 2080, 0, 50).bounds(), door));
        assertFalse(WindowUnit.overlap(new WindowUnit(0, 2080, 900, 400, 0, 50).bounds(), door));
        assertTrue(WindowUnit.overlap(new WindowUnit(850, 0, 400, 2080, 0, 50).bounds(), door));
    }

    @Test
    void langaiSekaDuruDydi() {
        DoorSpec s = new DoorSpec();
        double w = s.get(Param.OPENING_W), h = s.get(Param.OPENING_H);
        s.setWindows(List.of(
                new WindowUnit(-400, 0, 400, h, 0, 50),     // kairėje, durų aukščio
                new WindowUnit(w, 0, 500, 1000, 0, 50),     // dešinėje, žemesnis
                new WindowUnit(0, h, w, 400, 0, 50)));      // viršdurys
        s.set(Param.OPENING_W, w + 100);
        s.set(Param.OPENING_H, h + 50);
        List<WindowUnit> r = s.windows();
        assertEquals(new WindowUnit(-400, 0, 400, h + 50, 0, 50), r.get(0));
        assertEquals(new WindowUnit(w + 100, 0, 500, 1000, 0, 50), r.get(1));
        assertEquals(new WindowUnit(0, h + 50, w + 100, 400, 0, 50), r.get(2));
    }

    @Test
    void langaiIssaugomiIrAtkuriami() throws Exception {
        DoorSpec s = new DoorSpec();
        s.setWindows(List.of(new WindowUnit(-450, 0, 450, 2480, 0, 50), new WindowUnit(0, 2080, 900, 400, 120, 45)));
        Path f = dir.resolve("langai.durys");
        ProjectFile.save(s, f);
        ProjectFile.Loaded l = ProjectFile.load(f);
        assertEquals(s.windows(), l.spec().windows());
        assertEquals(s, l.spec());
        assertTrue(l.warnings().isEmpty());
    }
}
