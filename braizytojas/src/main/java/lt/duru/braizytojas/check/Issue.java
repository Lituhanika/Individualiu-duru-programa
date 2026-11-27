package lt.duru.braizytojas.check;

import java.util.Arrays;
import java.util.List;

import lt.duru.braizytojas.model.Param;

/**
 * Patikros pranešimas.
 *
 * @param level   klaida (brėžinys netinka gamybai) arba įspėjimas
 * @param param   susijęs parametras formoje paryškinti; gali būti {@code null}
 * @param message pranešimas lietuvių kalba
 * @param target  kur brėžinyje yra problema (braižymo lange pažymima)
 * @param refs    dizaino elementų indeksai (nuo 0), kai {@code target} – {@link Target#ELEMENT}
 */
public record Issue(Level level, Param param, String message, Target target, List<Integer> refs) {
    public enum Level {
        KLAIDA("Klaida"),
        ISPEJIMAS("Įspėjimas");

        public final String label;

        Level(String label) {
            this.label = label;
        }
    }

    /** Brėžinio vieta, su kuria susijęs pranešimas. */
    public enum Target { NONE, CONTOUR, LEAF, HINGES, HANDLE, ELEMENT }

    public Issue {
        refs = List.copyOf(refs);
    }

    public Issue(Level level, Param param, String message) {
        this(level, param, message, Target.NONE, List.of());
    }

    public static Issue error(Param p, String m) {
        return new Issue(Level.KLAIDA, p, m);
    }

    public static Issue warning(Param p, String m) {
        return new Issue(Level.ISPEJIMAS, p, m);
    }

    /** Tas pats pranešimas, susietas su brėžinio vieta. */
    public Issue on(Target t, Integer... elements) {
        return new Issue(level, param, message, t, Arrays.asList(elements));
    }

    /**
     * Brėžinio vieta: nurodyta aiškiai arba numanoma pagal parametrą (vyriai, rankena ir spyna, angos
     * matmenys).
     */
    public Target where() {
        if (target != Target.NONE || param == null) return target;
        return switch (param) {
            case HINGE_COUNT, HINGE_TOP, HINGE_BOTTOM, HINGE_LEN -> Target.HINGES;
            case HANDLE_H, LOCK_OFFSET, LOCK_BACKSET -> Target.HANDLE;
            case OPENING_W, OPENING_H, ARCH_RISE -> Target.CONTOUR;
            case GAP_SIDE, GAP_TOP, GAP_FLOOR, LEAF_T, LEAF_LAP -> Target.LEAF;
            default -> Target.NONE;
        };
    }

    public boolean isError() {
        return level == Level.KLAIDA;
    }
}
