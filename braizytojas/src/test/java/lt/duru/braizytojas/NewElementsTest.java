package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.check.Validator;
import lt.duru.braizytojas.cutlist.CutList;
import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.export.DesignDxf;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignElement.Attrs;
import lt.duru.braizytojas.model.DesignElement.Kind;
import lt.duru.braizytojas.model.DesignElement.Shape;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.price.Pricing;

/** Nauji dizaino elementai: juostos, profiliai, įdėklai, papildomos rankenos ir laisva forma. */
class NewElementsTest {
    static DesignElement strip() {
        return DesignElement.of(Kind.STRIP, Shape.RECT, 150, 1500, 500, 40);
    }

    static DesignElement profile() {
        return new DesignElement(Kind.PROFILE, Shape.RECT, 150, 300, 500, 600, 0, 0, 20, 4);
    }

    static DesignElement insert() {
        return new DesignElement(Kind.INSERT, Shape.RECT, 250, 1000, 300, 200, 0, 0, 8, 5);
    }

    static DesignElement handle() {
        return DesignElement.of(Kind.HANDLE, Shape.RECT, 200, 1700, 40, 250);
    }

    static DesignElement triangle() {
        // Taškai pagal laikrodžio rodyklę – išdėstomi atvirkščiai
        return DesignElement.polygon(Kind.GLASS, List.of(new double[] {200, 1250}, new double[] {400, 1450},
                new double[] {600, 1250}), Attrs.DEFAULT);
    }

    static DoorSpec spec() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(strip(), profile(), insert(), handle(), triangle()));
        return s;
    }

    @Test
    void laisvaFormaIrasomaIrTempiama() {
        DesignElement t = triangle();
        assertEquals(200, t.x(), 1e-9);
        assertEquals(1250, t.y(), 1e-9);
        assertEquals(400, t.w(), 1e-9);
        assertEquals(200, t.h(), 1e-9);
        assertEquals(400 * 200 / 2 / 1e6, t.areaM2(), 1e-9);
        assertEquals(t, DesignElement.decode(t.encode()));
        // Taško tempimas keičia ribas
        DesignElement u = t.withPolyPoint(1, 400, 1550);
        assertEquals(300, u.h(), 1e-9);
        assertEquals(3, u.polyPoints().size());
        // Dydžio keitimas mastelina taškus
        DesignElement v = t.withBox(t.x(), t.y(), 800, 200);
        assertEquals(1000, v.polyPoints().stream().mapToDouble(q -> q[0]).max().orElseThrow(), 1e-9);
        // Kita forma paverčiama laisva ir atgal
        DesignElement r = strip().with(Kind.STRIP, Shape.POLY, 150, 1500, 500, 40, 0, 0, 8, 4);
        assertEquals(4, r.polyPoints().size());
        assertEquals(null, r.with(Kind.STRIP, Shape.RECT, 150, 1500, 500, 40, 0, 0, 8, 4).poly());
    }

    @Test
    void profilisYraZiedas() {
        DesignElement p = profile();
        assertTrue(p.region().contains(160, 600), "ant profilio juostos");
        assertFalse(p.region().contains(400, 600), "vidurys tuščias");
        assertTrue(Kind.STRIP.applied() && Kind.PROFILE.applied() && Kind.HANDLE.applied());
        assertTrue(Kind.INSERT.removesMaterial() && !Kind.INSERT.cutout());
    }

    @Test
    void detaliuSarasasKainaIrCnc() {
        DoorSpec s = spec();
        assertFalse(Validator.hasErrors(Validator.validate(s)), Validator.validate(s).toString());
        List<Item> items = CutList.build(s);
        Item st = items.stream().filter(i -> i.name().startsWith("Juosta 1")).findFirst().orElseThrow();
        assertEquals(500, st.length(), 1e-9);
        assertEquals(40, st.width(), 1e-9);
        assertEquals(CutList.Kind.DECOR, st.kind());
        Item pr = items.stream().filter(i -> i.name().startsWith("Profilis 1")).findFirst().orElseThrow();
        assertEquals(2200, pr.length(), 1e-6);
        assertEquals(20, pr.width(), 1e-9);
        Item in = items.stream().filter(i -> i.name().startsWith("Įdėklas 1")).findFirst().orElseThrow();
        assertEquals(5, in.thickness(), 1e-9);
        assertTrue(items.stream().anyMatch(i -> i.name().startsWith("Papildoma rankena 1") && i.kind() == CutList.Kind.HARDWARE));
        assertTrue(items.stream().anyMatch(i -> i.name().startsWith("Stiklas") && i.note().contains("laisva forma (3 kampų)")));

        Pricing.Result r = Pricing.build(Order.single(s));
        List<Pricing.Line> lines = r.positions().get(0).groups().stream().flatMap(g -> g.lines().stream()).toList();
        assertTrue(lines.stream().anyMatch(l -> l.name().equals("CNC kišenės įdėklams") && Math.abs(l.qty() - 1.0) < 1e-9), lines.toString());
        assertTrue(lines.stream().anyMatch(l -> l.name().equals("Papildomos rankenos") && l.qty() == 1), lines.toString());

        String dxf = DesignDxf.build(s);
        assertTrue(dxf.contains("Kišenė įdėklui, gylis 5"), "įdėklo kišenė frezuojama");
        assertFalse(dxf.contains("Juosta"), "uždedami elementai CNC nefrezuojami");
    }

    @Test
    void uzdedamasDengiaIspjova() {
        DoorSpec s = new DoorSpec();
        s.setConstruction(Construction.DIZAINAS);
        s.setDesign(List.of(DesignElement.of(Kind.GLASS, Shape.RECT, 200, 1000, 400, 400),
                DesignElement.of(Kind.STRIP, Shape.RECT, 150, 1180, 500, 40)));
        assertTrue(Validator.validate(s).stream().anyMatch(i -> i.message().contains("Uždedamas elementas dengia")),
                Validator.validate(s).toString());
    }
}
