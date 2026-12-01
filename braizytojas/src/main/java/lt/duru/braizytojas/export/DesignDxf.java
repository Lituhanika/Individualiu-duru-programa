package lt.duru.braizytojas.export;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import lt.duru.braizytojas.drawing.DesignShapes;
import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.drawing.LineStyle;
import lt.duru.braizytojas.drawing.Prim;
import lt.duru.braizytojas.drawing.Prim.Align;
import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.util.Fmt;

/**
 * Varčios frezavimo DXF CNC staklėms: varčia tikru dydžiu (1:1, mm), koordinačių pradžia – kairysis
 * apatinis varčios kampas. Sluoksniai: KONTURAS – varčios kontūras, ISPJOVOS – stiklų ir filingų išpjovos,
 * FREZAVIMAS – griovelių centro linijos (frezos skersmuo ir gylis – užrašuose TEKSTAS sluoksnyje).
 */
public final class DesignDxf {
    private DesignDxf() {
    }

    public static Drawing drawing(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        Drawing d = new Drawing(1);
        double w = g.leafW();
        // Varčios kontūras
        d.outline(g.leafLocal(), LineStyle.CONTOUR, false);
        // Išpjovos ir grioveliai
        for (DesignElement e : s.design()) {
            if (e.kind() == DesignElement.Kind.GROOVE) {
                DesignShapes.outline(d, e, 0, 0, 0, LineStyle.GROOVE);
                double[] b = e.footprint();
                d.text(b[0], b[3] + 6, 5, "Freza " + Fmt.mm(e.tool()) + ", gylis " + Fmt.mm(e.depth()), Align.LEFT);
            } else if (e.kind() == DesignElement.Kind.INSERT) {
                // Įdėklo kišenė – frezavimo sluoksnyje, su gyliu
                DesignShapes.outline(d, e, 0, 0, 0, LineStyle.GROOVE);
                double[] b = e.footprint();
                d.text(b[0], b[3] + 6, 5, "Kišenė įdėklui, gylis " + Fmt.mm(e.depth()), Align.LEFT);
            } else if (e.kind().cutout()) {
                DesignShapes.outline(d, e, 0, 0, 0, LineStyle.CUTOUT);
            }
            // Juostos, profiliai ir rankenos uždedami ant paviršiaus – CNC nefrezuojami
        }
        d.text(0, -20, 5, "Varčia " + Fmt.mm(g.leafFullH()) + " × " + Fmt.mm(w) + " × " + Fmt.mm(g.leafT())
                + " mm, M 1:1, pradžia – kairysis apatinis kampas", Align.LEFT);
        return d;
    }

    public static String build(DoorSpec s) {
        List<Prim> prims = drawing(s).prims();
        return DxfExporter.fromPrims(prims, 1);
    }

    public static void export(DoorSpec s, Path file) throws IOException {
        Files.write(file, DxfExporter.encode(build(s)));
    }
}
