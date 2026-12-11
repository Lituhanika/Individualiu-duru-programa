package lt.duru.braizytojas.model;

import java.util.List;
import java.util.Set;

import lt.duru.braizytojas.model.Options.Construction;

/**
 * Vienos varčios dizainas (dvivėrėse duryse kiekviena varčia turi savo): konstrukcija, laisvo dizaino elementai
 * varčios koordinatėmis, karkasas, vidinės lentos ir lentos bei laukai be nuožulnumo.
 */
public record LeafDesign(Construction construction, List<DesignElement> design, boolean frame,
                         List<InnerBoard> innerBoards, Set<FrameBoard> flatBoards, String flatCells) {

    /** Numatytoji (naujos durų varčios) – rėminė, be elementų. */
    public static final LeafDesign DEFAULT = new LeafDesign(Construction.REMINE, List.of(), false, List.of(), Set.of(), "");

    public LeafDesign {
        design = List.copyOf(design);
        innerBoards = List.copyOf(innerBoards);
        flatBoards = Set.copyOf(flatBoards);
        flatCells = flatCells == null ? "" : flatCells;
    }

    /** Ta pati konstrukcija ir karkaso nustatymai, bet be elementų ir lentų padėčių (kitai varčiai pradėti). */
    public LeafDesign blank() {
        return new LeafDesign(construction, List.of(), frame, List.of(), flatBoards, "");
    }
}
