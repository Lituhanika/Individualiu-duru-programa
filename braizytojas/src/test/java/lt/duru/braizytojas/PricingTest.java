package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Order;
import lt.duru.braizytojas.model.PriceItem;
import lt.duru.braizytojas.price.Pricing;
import lt.duru.braizytojas.price.Pricing.Line;
import lt.duru.braizytojas.price.Pricing.PositionPrice;
import lt.duru.braizytojas.views.PriceSheets;

class PricingTest {
    @TempDir
    Path dir;

    static Order sample() throws Exception {
        return ProjectFile.loadOrder(Path.of("pavyzdziai/uzsakymas-3536.durys")).order();
    }

    @Test
    void sumosSutampa() throws Exception {
        Order o = sample();
        o.setPrice(PriceItem.DISCOUNT, 5);
        o.setPrice(PriceItem.INSTALL, 60);
        o.setPrice(PriceItem.DELIVERY, 40);
        Pricing.Result r = Pricing.build(o);
        double goods = r.positions().stream().mapToDouble(PositionPrice::price).sum();
        assertEquals(goods, r.goods(), 0.005);
        assertEquals(60.0 * o.totalQty(), r.install(), 0.005);
        assertEquals(r.goods() + r.install() + r.delivery(), r.subtotal(), 0.005);
        assertEquals(r.subtotal() * 0.05, r.discount(), 0.006);
        assertEquals(r.subtotal() - r.discount(), r.net(), 0.005);
        assertEquals(r.net() * 0.21, r.vat(), 0.006);
        assertEquals(r.net() + r.vat(), r.total(), 0.005);
        assertTrue(r.profit() > 0 && r.hours() > 0);
    }

    @Test
    void antkainisNuoSavikainos() throws Exception {
        Order o = sample();
        o.setPrice(PriceItem.MARKUP, 40);
        for (PositionPrice pp : Pricing.build(o).positions()) {
            assertEquals(pp.unitCost() * 1.4, pp.unitPrice(), 0.006);
            double sum = pp.groups().stream().flatMap(g -> g.lines().stream()).mapToDouble(Line::sum).sum();
            assertEquals(sum, pp.unitCost(), 1e-9);
        }
    }

    @Test
    void kainaPriklausoNuoKainyno() throws Exception {
        Order o = sample();
        double before = Pricing.build(o).cost();
        o.setPrice(PriceItem.WOOD, o.price(PriceItem.WOOD) + 100);
        assertTrue(Pricing.build(o).cost() > before);
        o.setPrice(PriceItem.LABOR, 0);
        assertTrue(Pricing.build(o).positions().get(0).groups().stream().noneMatch(g -> g.name().equals("Darbas")));
    }

    @Test
    void laisvasKonturasBrangesnis() {
        DoorSpec plain = new DoorSpec();
        plain.setConstruction(Construction.DIZAINAS);
        DoorSpec shaped = plain.copy();
        shaped.setContour(ContourTest.gothic());
        double a = Pricing.build(Order.single(plain)).cost();
        double b = Pricing.build(Order.single(shaped)).cost();
        assertTrue(b > a, a + " < " + b);
        assertTrue(Pricing.build(Order.single(shaped)).positions().get(0).groups().stream()
                .anyMatch(g -> g.lines().stream().anyMatch(l -> l.name().startsWith("CNC varčios kontūras"))));
    }

    @Test
    void kainynasIssaugomasProjekte() throws Exception {
        Order o = sample();
        o.setPrice(PriceItem.MARKUP, 42.5);
        o.setPrice(PriceItem.GLASS, 77);
        Path f = dir.resolve("k.durys");
        ProjectFile.saveOrder(o, f);
        ProjectFile.LoadedOrder l = ProjectFile.loadOrder(f);
        assertTrue(l.warnings().isEmpty(), l.warnings().toString());
        assertEquals(o, l.order());
        assertEquals(42.5, l.order().price(PriceItem.MARKUP));
    }

    @Test
    void lapaiTelpaA4() throws Exception {
        Order o = sample();
        for (int i = 0; i < 12; i++) o.duplicate(0); // daug pozicijų – keli lapai
        List<Sheet> offer = PriceSheets.offer(o);
        assertTrue(offer.size() >= 2, "pasiūlymo lapų: " + offer.size());
        for (Sheet s : offer) inside(s);
    }

    @Test
    void pasiūlymeDurųEskizas() throws Exception {
        Order o = sample();
        o.setOfferDoors(Order.OfferDoors.BESIDE);
        List<Sheet> beside = PriceSheets.offer(o);
        o.setOfferDoors(Order.OfferDoors.AFTER);
        List<Sheet> after = PriceSheets.offer(o);
        for (Sheet s : beside) inside(s);
        for (Sheet s : after) inside(s);
        // Po viso pasiūlymo – atskiras lapas su eskizais (6 durys – 2 eilutės po 3)
        assertTrue(after.size() >= 2, "lapų: " + after.size());
        assertTrue(after.get(after.size() - 1).prims().size() > 100);
        // Pasirinkimas saugomas projekte; senų versijų reikšmės perskaitomos
        Path f = dir.resolve("e.durys");
        ProjectFile.saveOrder(o, f);
        assertEquals(Order.OfferDoors.AFTER, ProjectFile.loadOrder(f).order().offerDoors());
        java.nio.file.Files.writeString(f, java.nio.file.Files.readString(f).replace("offer.doors=AFTER", "offer.doors=NONE"));
        ProjectFile.LoadedOrder old = ProjectFile.loadOrder(f);
        assertEquals(Order.OfferDoors.BESIDE, old.order().offerDoors());
        assertTrue(old.warnings().isEmpty(), old.warnings().toString());
    }

    @Test
    void pasiūlymeLogotipasKiekvienameLape() throws Exception {
        Order o = sample();
        for (int i = 0; i < 6; i++) o.duplicate(0);
        List<Sheet> offer = PriceSheets.offer(o);
        for (Sheet s : offer) {
            assertTrue(s.prims().stream().anyMatch(p -> p instanceof Prim.Image), s.title() + " be logotipo");
        }
        // PDF su paveikslėliu sukuriamas
        Path f = dir.resolve("p.pdf");
        lt.duru.braizytojas.export.PdfExporter.export(offer, "Pasiūlymas", f);
        assertTrue(java.nio.file.Files.size(f) > 5000);
    }

    private static void inside(Sheet s) {
        Bounds b = new Bounds();
        for (Prim p : s.prims()) p.extend(b);
        assertTrue(b.minX >= 0 && b.minY >= 0 && b.maxX <= s.width() && b.maxY <= s.height(), s.title() + " " + b);
    }
}
