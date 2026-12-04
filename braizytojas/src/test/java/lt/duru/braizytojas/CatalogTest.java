package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.io.CatalogFile;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DesignTemplate;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.InnerBoard;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Param;
import lt.duru.braizytojas.views.DesignAdapter;
import lt.duru.braizytojas.views.LeafFrame;

/** Dizainų katalogas: įrašymas, įkėlimas ir pritaikymas kito dydžio durims. */
class CatalogTest {
    @TempDir
    Path dir;

    private static double[] cellBounds(List<double[]> c) {
        double[] b = {1e9, 1e9, -1e9, -1e9};
        for (double[] q : c) {
            b[0] = Math.min(b[0], q[0]);
            b[1] = Math.min(b[1], q[1]);
            b[2] = Math.max(b[2], q[0]);
            b[3] = Math.max(b[3], q[1]);
        }
        return b;
    }

    @Test
    void dizainasPritaikomasKitomsDurims() throws Exception {
        DoorSpec s = new DoorSpec();
        s.set(Param.OPENING_W, 860);
        s.setConstruction(Construction.DIZAINAS);
        s.setDesignFrame(true);
        s.setInnerBoards(List.of(new InnerBoard(false, 1000, 100)));
        DoorGeometry g = DoorGeometry.of(s);
        List<List<double[]>> cells = LeafFrame.cells(s, g);
        // Abu laukai užpildyti (stiklas viršuje su stiklajuostėmis, filingas apačioje) + apskritimas + griovelis prie krašto
        List<DesignElement> d = new java.util.ArrayList<>();
        for (List<double[]> c : cells) {
            double[] b = cellBounds(c);
            boolean upper = b[1] > 1000;
            d.add(DesignAdapter.cellElement(c, g, upper ? Kind.GLASS : Kind.PANEL,
                    upper ? Attrs.DEFAULT.withBeads(15, 12) : Attrs.DEFAULT));
        }
        d.add(DesignElement.of(Kind.GLASS, Shape.CIRCLE, 300, 1700, 150, 150));
        d.add(new DesignElement(Kind.GROOVE, Shape.LINE, 60, 400, 0, 600, 0, 0, 8, 4));
        s.setDesign(d);

        DesignTemplate t = DesignAdapter.capture("Stiklas ir filingas", s);
        assertEquals(2, t.fills().size());
        Path f = CatalogFile.add(dir, t);
        assertEquals(t, CatalogFile.load(f));
        assertEquals(1, CatalogFile.list(dir).size());

        // Kitos durys: plonesnės ir aukštesnės, aklina
        DoorSpec o = new DoorSpec();
        o.set(Param.OPENING_W, 760);
        o.set(Param.OPENING_H, 2200);
        o.setConstruction(Construction.AKLINA);
        DesignAdapter.apply(CatalogFile.load(f), o);
        DoorGeometry g2 = DoorGeometry.of(o);
        assertEquals(Construction.DIZAINAS, o.construction());
        assertTrue(o.designFrame());
        assertEquals(4, o.design().size());
        // Užpildai – tiksliai naujų laukų dydžio
        List<List<double[]>> c2 = LeafFrame.cells(o, g2);
        assertEquals(2, c2.size());
        for (int i = 0; i < 2; i++) {
            double[] fp = o.design().get(i).footprint();
            boolean ok = false;
            for (List<double[]> c : c2) {
                double[] b = cellBounds(c);
                ok |= Math.abs(fp[0] + g2.leafLeft() - b[0]) < 0.2 && Math.abs(fp[2] + g2.leafLeft() - b[2]) < 0.2
                        && Math.abs(fp[1] + g2.leafBottom() - b[1]) < 0.2 && Math.abs(fp[3] + g2.leafBottom() - b[3]) < 0.2;
            }
            assertTrue(ok, "užpildas " + i + " sutampa su lauku");
        }
        assertTrue(o.design().get(0).attrs().beads() || o.design().get(1).attrs().beads(), "stiklajuostės išliko");
        // Apskritimas – tas pats dydis; griovelis prie krašto – tas pats atstumas nuo kairės
        DesignElement circle = o.design().get(2), groove = o.design().get(3);
        assertEquals(150, circle.width(), 1e-9);
        assertEquals(60, groove.x(), 1e-9);
        // Vidinė lenta perkelta proporcingai varčios aukščiui
        double mid = o.innerBoards().get(0).pos();
        assertTrue(mid > 1000 && mid < g2.leafTop(), "lenta " + mid);
    }

    @Test
    void rėminėLiekaRėmine() {
        DoorSpec s = new DoorSpec(); // rėminė, 2 filingai
        DesignTemplate t = DesignAdapter.capture("Klasika", s);
        DoorSpec o = new DoorSpec();
        o.setConstruction(Construction.AKLINA);
        o.set(Param.OPENING_H, 2300);
        DesignAdapter.apply(t, o);
        assertEquals(Construction.REMINE, o.construction());
        assertEquals(2, o.panelCount());
    }
}
