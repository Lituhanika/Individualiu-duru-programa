package lt.duru.braizytojas;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;

/** Pagalbinės brėžinio turinio patikros testams. */
final class Prims {
    private Prims() {
    }

    /** Ar brėžinyje yra tokia linija (kryptis nesvarbi), {@code tol} mm tikslumu. */
    static boolean hasLine(Drawing d, LineStyle style, double x1, double y1, double x2, double y2, double tol) {
        return d.prims().stream().filter(p -> p instanceof Prim.Line && p.style() == style).map(p -> (Prim.Line) p)
                .anyMatch(l -> near(l.x1(), x1, tol) && near(l.y1(), y1, tol) && near(l.x2(), x2, tol) && near(l.y2(), y2, tol)
                        || near(l.x1(), x2, tol) && near(l.y1(), y2, tol) && near(l.x2(), x1, tol) && near(l.y2(), y1, tol));
    }

    static void assertLine(Drawing d, LineStyle style, double x1, double y1, double x2, double y2, String what) {
        assertTrue(hasLine(d, style, x1, y1, x2, y2, 0.5),
                what + ": nėra " + style + " linijos (" + x1 + ", " + y1 + ") – (" + x2 + ", " + y2 + ")");
    }

    /** Stačiakampis iš keturių linijų. */
    static void assertRect(Drawing d, LineStyle style, double x1, double y1, double x2, double y2, String what) {
        assertLine(d, style, x1, y1, x2, y1, what);
        assertLine(d, style, x2, y1, x2, y2, what);
        assertLine(d, style, x2, y2, x1, y2, what);
        assertLine(d, style, x1, y2, x1, y1, what);
    }

    static List<String> texts(Drawing d) {
        return d.prims().stream().filter(p -> p instanceof Prim.Text).map(p -> ((Prim.Text) p).text()).toList();
    }

    private static boolean near(double a, double b, double tol) {
        return Math.abs(a - b) <= tol;
    }
}
