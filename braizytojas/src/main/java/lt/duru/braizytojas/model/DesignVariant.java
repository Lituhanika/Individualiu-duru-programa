package lt.duru.braizytojas.model;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lt.duru.braizytojas.model.Options.Construction;

/**
 * Išsaugotas durų dizaino variantas: kontūras, konstrukcija, dizaino elementai, karkaso lentos (karkasas, vidinės
 * lentos, lentos be nuožulnumo) ir varčios dizaino parametrai ({@link #PARAMS}). Projekte jų gali būti keli –
 * braižymo lange jie palyginami ir bet kurį galima įkelti kaip dabartinį. Senų failų variantai (be lentų ir parametrų)
 * įkeliami nekeičiant dabartinių lentų.
 */
public record DesignVariant(String name, Construction construction, Outline contour, List<DesignElement> design,
                            boolean frame, List<InnerBoard> inner, Set<FrameBoard> flat, Map<Param, Double> params) {
    /** Varčios dizaino parametrai, saugomi variante: lentų pločiai, vidurinis skersinis, filingai, nuožulnumas, stiklajuostės. */
    public static final List<Param> PARAMS = List.of(Param.STILE_W, Param.TOP_RAIL, Param.BOTTOM_RAIL, Param.MID_RAIL,
            Param.MID_RAIL_Y, Param.PANEL_COUNT, Param.BOARD_BEVEL, Param.BEAD_W, Param.BEAD_H, Param.GLASS_REBATE);

    public DesignVariant {
        name = name == null || name.isBlank() ? "Variantas" : name.replace('\n', ' ').replace('\r', ' ').trim();
        design = List.copyOf(design);
        inner = List.copyOf(inner);
        flat = Set.copyOf(flat);
        params = Map.copyOf(params);
    }

    /** Senas variantas: tik konstrukcija, kontūras ir elementai. */
    public DesignVariant(String name, Construction construction, Outline contour, List<DesignElement> design) {
        this(name, construction, contour, design, false, List.of(), Set.of(), Map.of());
    }

    /** Dabartinis projekto dizainas kaip variantas. */
    public static DesignVariant of(String name, DoorSpec s) {
        Map<Param, Double> p = new EnumMap<>(Param.class);
        for (Param q : PARAMS) p.put(q, s.get(q));
        return new DesignVariant(name, s.construction(), s.contour(), s.design(), s.designFrame(), s.innerBoards(),
                s.flatBoards(), p);
    }

    public DesignVariant withName(String n) {
        return new DesignVariant(n, construction, contour, design, frame, inner, flat, params);
    }

    /** Ar variantas senas (be lentų ir parametrų). */
    public boolean legacy() {
        return params.isEmpty();
    }

    /** Įkelia variantą į projektą (kiti parametrai nekeičiami). */
    public void applyTo(DoorSpec s) {
        s.setConstruction(construction);
        s.setDesign(design);
        if (!legacy()) {
            s.setDesignFrame(frame);
            s.setInnerBoards(inner);
            s.setFlatBoards(flat);
            params.forEach(s::set);
        }
        s.setContour(null);
        if (contour != null) s.setContour(contour);
    }
}
