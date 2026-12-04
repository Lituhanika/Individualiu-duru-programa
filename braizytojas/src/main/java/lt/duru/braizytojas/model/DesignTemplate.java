package lt.duru.braizytojas.model;

import java.util.List;
import java.util.Set;

import lt.duru.braizytojas.model.Options.Construction;

/**
 * Dizaino katalogo įrašas: varčios dizainas, kurį galima pritaikyti bet kurio dydžio durims. Saugoma konstrukcija,
 * karkaso lentos (vidinės lentos, nuožulnumas), elementai ir varčios, kuriai dizainas nupieštas, matmenys – pagal juos
 * elementai pritaikomi kitam dydžiui. {@code fills} – elementų, kurie užpildo visą lauką tarp lentų, indeksai: jie
 * pritaikant užpildo atitinkamą naujos varčios lauką.
 */
public record DesignTemplate(String name, Construction construction, boolean frame, List<InnerBoard> inner,
                             Set<FrameBoard> flat, double bevel, double leafW, double leafH, double leafBottom,
                             List<DesignElement> design, Set<Integer> fills) {
    public DesignTemplate {
        name = name == null || name.isBlank() ? "Dizainas" : name.replace('\n', ' ').replace('\r', ' ').trim();
        inner = List.copyOf(inner);
        flat = Set.copyOf(flat);
        design = List.copyOf(design);
        fills = Set.copyOf(fills);
    }

    public DesignTemplate withName(String n) {
        return new DesignTemplate(n, construction, frame, inner, flat, bevel, leafW, leafH, leafBottom, design, fills);
    }
}
