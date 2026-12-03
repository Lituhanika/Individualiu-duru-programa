package lt.duru.braizytojas.model;

import java.util.List;

import lt.duru.braizytojas.model.Options.Construction;

/**
 * Išsaugotas durų dizaino variantas: kontūras, konstrukcija ir dizaino elementai. Projekte jų gali būti keli –
 * braižymo lange jie palyginami ir bet kurį galima įkelti kaip dabartinį.
 */
public record DesignVariant(String name, Construction construction, Outline contour, List<DesignElement> design) {
    public DesignVariant {
        name = name == null || name.isBlank() ? "Variantas" : name.replace('\n', ' ').replace('\r', ' ').trim();
        design = List.copyOf(design);
    }

    /** Dabartinis projekto dizainas kaip variantas. */
    public static DesignVariant of(String name, DoorSpec s) {
        return new DesignVariant(name, s.construction(), s.contour(), s.design());
    }

    /** Įkelia variantą į projektą (kiti parametrai nekeičiami). */
    public void applyTo(DoorSpec s) {
        s.setConstruction(construction);
        s.setDesign(design);
        s.setContour(null);
        if (contour != null) s.setContour(contour);
    }
}
