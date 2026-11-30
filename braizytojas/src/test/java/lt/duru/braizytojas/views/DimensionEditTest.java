package lt.duru.braizytojas.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Param;

/** Gamybos brėžinio matmenys susieti su parametrais – juos galima keisti spustelėjus. */
class DimensionEditTest {
    static List<Prim.Text> editable(DoorSpec s) {
        return SheetLayout.build(s).drawing().prims().stream()
                .filter(p -> p instanceof Prim.Text t && t.edit() != null).map(p -> (Prim.Text) p).toList();
    }

    @Test
    void pagrindiniaiMatmenysSusieti() {
        DoorSpec s = new DoorSpec();
        Set<Param> params = editable(s).stream().map(t -> t.edit().param()).collect(Collectors.toSet());
        for (Param p : List.of(Param.OPENING_W, Param.OPENING_H, Param.HANDLE_H, Param.HINGE_BOTTOM, Param.HINGE_TOP,
                Param.HINGE_LEN, Param.MOUNT_GAP, Param.PROFILE, Param.LEAF_T, Param.WALL, Param.ARCH_W)) {
            assertTrue(params.contains(p), "nesusietas " + p + ": " + params);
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
    void išvestinisMatmuoKeičiaAngąTiekPat() {
        DoorSpec s = new DoorSpec();
        DoorGeometry g = DoorGeometry.of(s);
        Prim.Text leaf = editable(s).stream()
                .filter(t -> t.edit().param() == Param.OPENING_W && Math.abs(t.edit().shown() - g.leafW()) < 0.01)
                .findFirst().orElseThrow();
        double want = s.get(Param.OPENING_W) - 40;
        assertEquals(want, leaf.edit().apply(s.get(Param.OPENING_W), g.leafW() - 40), 1e-9);
        s.set(Param.OPENING_W, want);
        assertEquals(g.leafW() - 40, DoorGeometry.of(s).leafW(), 0.01);
    }

    @Test
    void staktosJuostaAbiejosePusėseIrFurnitūrosLapas() {
        DoorSpec s = new DoorSpec();
        Set<Param> params = editable(s).stream().map(t -> t.edit().param()).collect(Collectors.toSet());
        assertTrue(params.contains(Param.ARCH_REVEAL) && params.contains(Param.ARCH_REVEAL_B), params.toString());
        Set<Param> hw = SheetLayout.build(s).hardware().prims().stream()
                .filter(p -> p instanceof Prim.Text t && t.edit() != null).map(p -> ((Prim.Text) p).edit().param())
                .collect(Collectors.toSet());
        for (Param p : List.of(Param.GAP_FLOOR, Param.HINGE_LEN, Param.LOCK_BACKSET, Param.OPENING_H)) {
            assertTrue(hw.contains(p), "furnitūros lape nesusietas " + p + ": " + hw);
        }
    }

    @Test
    void atskiriVyriaiNesiejamiSuTolygiaisParametrais() {
        DoorSpec s = new DoorSpec();
        s.setHingeHeights(List.of(250.0, 1000.0, 1700.0));
        assertTrue(editable(s).stream().noneMatch(t -> t.edit().param() == Param.HINGE_BOTTOM
                || t.edit().param() == Param.HINGE_TOP));
    }
}
