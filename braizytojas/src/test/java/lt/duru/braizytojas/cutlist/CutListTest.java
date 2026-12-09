package lt.duru.braizytojas.cutlist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.cutlist.CutList.Item;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.LockType;
import lt.duru.braizytojas.model.Param;

class CutListTest {

    /** Projektas su stakta 870 × 2065 (anga be montavimo tarpo). */
    static DoorSpec std() {
        DoorSpec s = new DoorSpec();
        s.set(Param.PROFILE, 30);
        s.set(Param.STOP_W, 15);
        s.set(lt.duru.braizytojas.model.Param.OPENING_W, 870);
        s.set(lt.duru.braizytojas.model.Param.OPENING_H, 2065);
        return s;
    }

    private static Item find(List<Item> items, String name) {
        return items.stream().filter(i -> i.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("Nėra pozicijos: " + name));
    }

    @Test
    void staktosDaliuIlgiai() {
        List<Item> items = CutList.build(std());
        assertEquals(18, items.size());
        // Viršus per visą staktos plotį, šonai įleidžiami į jį 12 mm: 2065 − 30 + 12
        Item side = find(items, "Staktos šonas (vyrių pusė)");
        assertEquals(2047, side.length());
        assertEquals(870, find(items, "Staktos viršus").length());
        // Išlaida išfrezuota staktoje: ruošinys 30 + 15 mm storio, atskirų juostų nėra
        assertEquals(45, side.thickness());
        assertEquals(45, find(items, "Staktos viršus").thickness());
        assertTrue(side.note().contains("Išlaida išfrezuota") && side.note().contains("tarpinės griovelis"), side.note());
        assertTrue(items.stream().noneMatch(i -> i.name().startsWith("Išlaidos juosta")));
    }

    @Test
    void varciaIrFilingai() {
        List<Item> items = CutList.build(std());
        Item leaf = find(items, "Varčia");
        assertEquals(2022, leaf.length());
        assertEquals(804, leaf.width());
        assertEquals(40, leaf.thickness());
        // Filingas su įleidimu į griovelį po 8 mm: 564 + 16
        assertEquals(580, find(items, "Filingas viršutinis").width());
    }

    @Test
    void apvadaiPjaunami45Kampu() {
        List<Item> items = CutList.build(std());
        Item v = find(items, "Apvadas vertikalus");
        assertEquals(4, v.qty());
        // Apvadas užeina 20 mm ant staktos (profilis 30 – juosta 10)
        assertEquals(2065 - 30 + 10 + 70, v.length());
        Item h = find(items, "Apvadas horizontalus");
        assertEquals(2, h.qty());
        assertEquals(810 + 20 + 140, h.length());
    }

    @Test
    void furnituraPagalSpynosTipa() {
        DoorSpec s = std();
        List<Item> pz = CutList.build(s);
        assertEquals(1, find(pz, "Cilindras (įdėklas) 30/30").qty());
        find(pz, "Sklendės plokštelė (staktoje)");

        s.setLockType(LockType.WC);
        List<Item> wc = CutList.build(s);
        find(wc, "WC suktukas su indikatoriumi");
        assertTrue(wc.stream().noneMatch(i -> i.name().startsWith("Cilindras")));

        s.setLockType(LockType.MAGNETINE);
        find(CutList.build(s), "Magnetinė priešplokštė (staktoje)");
    }

    @Test
    void remineVarciaIsskaidomaIRuosinius() {
        List<Item> items = CutList.build(std());
        Item stile = find(items, "Varčios šonas");
        assertEquals(2, stile.qty());
        assertEquals(2022 + 5, stile.length());
        // Skersinis: 804 − 2·120 + 2·82,5 = 729
        assertEquals(729, find(items, "Varčios viršus").length());
        assertEquals(729, find(items, "Varčios vidurys").length());
        assertEquals(729, find(items, "Varčios apačia").length());
        assertEquals(CutList.Kind.LEAF, find(items, "Varčia").kind());
    }

    @Test
    void apvadai90IrKitojePusėje45Laipsniu() {
        DoorSpec s = std();
        s.setJointA(lt.duru.braizytojas.model.Options.ArchJoint.BUTT_90);
        List<Item> items = CutList.build(s);
        // 90°: horizontalus tarp vertikalių – 870 − 60 + 2·10 = 830
        assertEquals(830, find(items, "Apvadas horizontalus (varčios pusė)").length());
        // 45°: 870 − 60 + 20 + 140 = 970
        assertEquals(970, find(items, "Apvadas horizontalus (kita pusė)").length());
        assertEquals(2065 - 30 + 10 + 70, find(items, "Apvadas vertikalus (kita pusė)").length());
    }

    @Test
    void cilindroIlgisPagalVarciosStori() {
        assertEquals(30, CutList.cylinderHalf(40));
        assertEquals(35, CutList.cylinderHalf(45));
        assertEquals(40, CutList.cylinderHalf(60));
    }

    @Test
    void beApvaduIrSuStiklu() {
        DoorSpec s = std();
        s.setArchitraves(Architraves.NONE);
        s.setConstruction(Construction.ISTIKLINTA);
        s.set(Param.HINGE_COUNT, 3);
        List<Item> items = CutList.build(s);
        assertTrue(items.stream().noneMatch(i -> i.name().startsWith("Apvadas")));
        Item glass = find(items, "Stiklas");
        assertEquals(564 + 16, glass.width());
        assertEquals(CutList.GLASS_T, glass.thickness());
        assertEquals(3, find(items, "Vyriai – įsukami (cilindriniai)").qty());
        // Pozicijos numeruojamos iš eilės
        for (int i = 0; i < items.size(); i++) assertEquals(i + 1, items.get(i).pos());
    }
}
