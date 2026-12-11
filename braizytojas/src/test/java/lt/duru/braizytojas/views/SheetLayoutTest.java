package lt.duru.braizytojas.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import lt.duru.braizytojas.drawing.Bounds;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Sheet;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.Architraves;
import lt.duru.braizytojas.model.Options.Construction;
import lt.duru.braizytojas.model.Options.HingeSide;
import lt.duru.braizytojas.model.Param;

class SheetLayoutTest {

    @Test
    void numatytiejiMasteliaiIrLapuDydziai() {
        SheetLayout.Layout l = SheetLayout.build(new DoorSpec());
        // Gamybos brėžinys – gulsčias A4
        assertEquals(25, l.scale());
        assertEquals(2.5, l.detailScale());
        assertEquals(Sheet.A4_H, l.drawing().width());
        assertEquals(Sheet.A4_W, l.drawing().height());
        assertTrue(l.drawing().landscape());
        assertEquals(Sheet.A4_H, l.cutList().height());
    }

    static Stream<Arguments> variantai() {
        return Stream.of(
                Arguments.of("numatytasis", (Consumer<DoorSpec>) s -> { }),
                Arguments.of("dešininės", (Consumer<DoorSpec>) s -> s.setHingeSide(HingeSide.DESININES)),
                Arguments.of("įstiklintos, be apvadų", (Consumer<DoorSpec>) s -> {
                    s.setConstruction(Construction.ISTIKLINTA);
                    s.setArchitraves(Architraves.NONE);
                }),
                Arguments.of("didelės durys", (Consumer<DoorSpec>) s -> {
                    s.set(Param.OPENING_W, 1300);
                    s.set(Param.OPENING_H, 2700);
                    s.set(Param.HINGE_COUNT, 4);
                }),
                Arguments.of("stora siena, apvadai vienoje pusėje", (Consumer<DoorSpec>) s -> {
                    s.set(Param.WALL, 300);
                    s.setArchitraves(Architraves.ONE);
                }),
                Arguments.of("mažiausios durys", (Consumer<DoorSpec>) s -> {
                    s.set(Param.OPENING_W, 500);
                    s.set(Param.OPENING_H, 1500);
                    s.set(Param.WALL, 50);
                }),
                Arguments.of("su langais", (Consumer<DoorSpec>) s -> s.setWindows(java.util.List.of(
                        new lt.duru.braizytojas.model.WindowUnit(-450, 0, 450, 2480, 0, 50),
                        new lt.duru.braizytojas.model.WindowUnit(0, 2080, 900, 400, 120, 50),
                        new lt.duru.braizytojas.model.WindowUnit(900, 0, 600, 2080, 0, 50)))));
    }

    /** Visi primityvai turi tilpti lape, o vaizdai ir mazgas – rėmelio viduje. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("variantai")
    void viskasTelpaLape(String name, Consumer<DoorSpec> change) {
        DoorSpec s = new DoorSpec();
        change.accept(s);
        SheetLayout.Layout l = SheetLayout.build(s);
        for (Sheet sheet : l.sheets()) {
            Bounds b = new Bounds();
            for (Prim p : sheet.prims()) p.extend(b);
            assertTrue(b.minX >= 0 && b.minY >= 0 && b.maxX <= sheet.width() && b.maxY <= sheet.height(),
                    name + ": " + sheet.title() + " ribos " + b);
            double frameRight = sheet.width() - 5, frameTop = sheet.height() - 5;
            for (Prim p : sheet.prims()) {
                if (!(p instanceof Prim.Text t)) continue;
                Bounds tb = new Bounds();
                t.extend(tb);
                assertTrue(tb.minX >= SheetLayout.FRAME_L && tb.maxX <= frameRight
                        && tb.minY >= SheetLayout.FRAME_B && tb.maxY <= frameTop,
                        name + ": tekstas „" + t.text() + "“ už rėmelio " + tb);
            }
        }
    }
}
