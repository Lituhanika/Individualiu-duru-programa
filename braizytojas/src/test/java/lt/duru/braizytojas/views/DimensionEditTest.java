package lt.duru.braizytojas.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;

/** Gamybos brėžinio matmenys susieti su parametrais – juos galima keisti spustelėjus. */
class DimensionEditTest {
    static List<Prim.Text> editable(DoorSpec s) {
        return SheetLayout.build(s).drawing().prims().stream()
                .filter(p -> p instanceof Prim.Text t && t.edit() != null).map(p -> (Prim.Text) p).toList();
    }

    @Test
    void pirmameLapeSusietiTikPagrindiniai() {
        for (lt.duru.braizytojas.model.Options.LeafType type : lt.duru.braizytojas.model.Options.LeafType.values()) {
            DoorSpec s = new DoorSpec();
            s.changeLeafType(type);
            List<Param> params = editable(s).stream().map(t -> t.edit().param()).toList();
            // Anga (priekinis vaizdas), staktos plotis, siena, varčios storis, apvado plotis, tarpas iki grindų – po vieną
            assertEquals(List.of(Param.ARCH_W, Param.GAP_FLOOR, Param.LEAF_T, Param.OPENING_H, Param.OPENING_W,
                    Param.PROFILE, Param.WALL),
                    params.stream().sorted(java.util.Comparator.comparing(Enum::name)).toList(), type.name());
        }
    }

    @Test
    void mazgoCMatmenysPagalSlenkstį() {
        DoorSpec s = new DoorSpec();
        s.setThreshold(lt.duru.braizytojas.model.Options.Threshold.DROP);
        assertTrue(editable(s).stream().anyMatch(t -> t.edit().param() == Param.GAP_FLOOR));
        s.setThreshold(lt.duru.braizytojas.model.Options.Threshold.WOOD);
        List<Param> wood = editable(s).stream().map(t -> t.edit().param()).toList();
        assertTrue(wood.contains(Param.THRESHOLD_H) && wood.contains(Param.THRESHOLD_GAP), wood.toString());
        assertFalse(wood.contains(Param.GAP_FLOOR), wood.toString());
        s.setThreshold(lt.duru.braizytojas.model.Options.Threshold.WOOD_REBATE);
        List<Param> reb = editable(s).stream().map(t -> t.edit().param()).toList();
        assertTrue(reb.contains(Param.THRESHOLD_H), reb.toString());
        for (Param p : List.of(Param.THRESHOLD_GAP, Param.THRESHOLD_REBATE, Param.THRESHOLD_STEP_GAP,
                Param.SEAL_GROOVE_W, Param.SEAL_GROOVE_D, Param.GAP_FLOOR)) {
            assertFalse(reb.contains(p), reb.toString());
        }
    }

    @Test
    void rodomaReikšmėSutampaSuTekstu() {
        for (Prim.Text t : editable(new DoorSpec())) {
            double shown = Double.parseDouble(t.text().replace(" ", "").replace(',', '.'));
            assertEquals(Math.round(t.edit().shown()), shown, 0.6, t.edit().param() + " „" + t.text() + "“");
        }
    }

    @Test
    void visasStaktosPlotisKeičiaProfilįTiekPat() {
        DoorSpec s = new DoorSpec(); // lygi: profilis 28 + išlaida 12 = 40
        Prim.Text whole = editable(s).stream().filter(t -> t.edit().param() == Param.PROFILE).findFirst().orElseThrow();
        assertEquals(40, whole.edit().shown(), 1e-9);
        assertEquals(33, whole.edit().apply(s.get(Param.PROFILE), 45), 1e-9);
    }

    @Test
    void furnitūrosLapoMatmenysTikPeržiūrai() {
        DoorSpec s = new DoorSpec();
        assertTrue(SheetLayout.build(s).hardware().prims().stream()
                .noneMatch(p -> p instanceof Prim.Text t && t.edit() != null));
    }
}
