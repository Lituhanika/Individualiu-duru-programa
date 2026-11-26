package lt.duru.braizytojas.drawing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class DrawingTest {

    @Test
    void linijosApkarpymas() {
        assertArrayEquals(new double[] {0, 5, 10, 5}, Drawing.clipLine(-5, 5, 15, 5, 0, 0, 10, 10), 1e-9);
        assertNull(Drawing.clipLine(-5, 20, 15, 20, 0, 0, 10, 10));
        assertArrayEquals(new double[] {2, 2, 3, 3}, Drawing.clipLine(2, 2, 3, 3, 0, 0, 10, 10), 1e-9);
    }

    @Test
    void bruksniuoteLiekaStaciakampyje() {
        Drawing d = new Drawing(1);
        d.hatch(10, 20, 30, 15, 2, 45);
        d.hatch(10, 20, 30, 15, 2, 135);
        assertFalse(d.prims().isEmpty());
        for (Prim p : d.prims()) {
            Prim.Line l = (Prim.Line) p;
            assertEquals(LineStyle.HATCH, l.style());
            for (double x : new double[] {l.x1(), l.x2()}) assertTrue(x >= 10 - 1e-9 && x <= 40 + 1e-9);
            for (double y : new double[] {l.y1(), l.y2()}) assertTrue(y >= 20 - 1e-9 && y <= 35 + 1e-9);
        }
    }

    @Test
    void matmuoSuReiksmeIrPopieriausDydziais() {
        Drawing d = new Drawing(20);
        d.dimH(0, 804, 0, -200);
        List<Prim.Text> texts = d.prims().stream().filter(p -> p instanceof Prim.Text).map(p -> (Prim.Text) p).toList();
        assertEquals(1, texts.size());
        assertEquals("804", texts.get(0).text());
        // 2,5 mm popieriuje masteliu 1:20 = 50 mm modelyje
        assertEquals(Drawing.DIM_TEXT * 20, texts.get(0).height(), 1e-9);
        assertEquals(402, texts.get(0).x(), 1e-9);
    }

    @Test
    void transformacijaIRibos() {
        Drawing d = new Drawing(10);
        d.rect(0, 0, 1000, 2000, LineStyle.CONTOUR);
        Bounds b = new Bounds();
        for (Prim p : d.transformed(new Prim.Xf(10, 5, 7))) p.extend(b);
        assertEquals(5, b.minX, 1e-9);
        assertEquals(7, b.minY, 1e-9);
        assertEquals(105, b.maxX, 1e-9);
        assertEquals(207, b.maxY, 1e-9);
    }

    @Test
    void ikarpaPalciaTikTelpanciusPrimityvus() {
        Drawing d = new Drawing(1);
        d.line(-10, 5, 30, 5, LineStyle.THIN);
        d.circle(5, 5, 2, LineStyle.THIN);
        d.circle(50, 50, 2, LineStyle.THIN);
        Drawing c = d.clip(0, 0, 20, 20);
        assertEquals(2, c.prims().size());
        Prim.Line l = (Prim.Line) c.prims().get(0);
        assertEquals(0, l.x1(), 1e-9);
        assertEquals(20, l.x2(), 1e-9);
    }
}
