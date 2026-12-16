package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.io.Recovery;
import lt.duru.braizytojas.model.Order;

/** Automatinės neišsaugoto darbo kopijos. */
class RecoveryTest {
    @TempDir
    Path dir;

    private long files() throws Exception {
        try (var s = Files.list(dir)) {
            return s.count();
        }
    }

    @Test
    void kopijaRasomaTikPasikeitusIrPasalinamaIssaugojus() throws Exception {
        Recovery r = new Recovery(dir);
        Order o = new Order();
        assertTrue(r.update(o, null));
        assertFalse(r.update(o, null), "niekas nepasikeitė");
        o.setNumber("5");
        assertTrue(r.update(o, null));
        assertTrue(r.orphans().isEmpty(), "sava kopija nesiūloma");
        r.clear();
        assertEquals(0, files());
        assertTrue(r.update(o, null), "po išsaugojimo vėl galima kopijuoti");
        r.clear();
    }

    @Test
    void veikianciosProgramosKopijaNesiulomaPoAvarijosSiuloma() throws Exception {
        Recovery first = new Recovery(dir), second = new Recovery(dir);
        Order o = new Order();
        o.setNumber("77");
        Path original = dir.resolve("aplankas").resolve("Durų projektas.durys");
        first.update(o, original);
        assertTrue(second.orphans().isEmpty(), "pirmoji programa dar veikia");
        first.clear();

        // Avarija: kopija liko, o užrakto niekas nebelaiko
        Path left = dir.resolve("avarija.durys");
        ProjectFile.saveOrder(o, left);
        Files.writeString(dir.resolve("avarija.info"), original.toString());
        Files.writeString(dir.resolve("avarija.lock"), "");
        List<Recovery.Copy> found = second.orphans();
        assertEquals(1, found.size());
        assertEquals(original, found.get(0).original());
        assertEquals(o, ProjectFile.loadOrder(found.get(0).path()).order());
        second.discard(found.get(0));
        assertEquals(0, files());

        // Niekada neišsaugotas projektas
        ProjectFile.saveOrder(o, left);
        assertNull(second.orphans().get(0).original());
    }
}
