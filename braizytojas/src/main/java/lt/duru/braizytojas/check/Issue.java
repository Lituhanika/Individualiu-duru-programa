package lt.duru.braizytojas.check;

import lt.duru.braizytojas.model.Param;

/**
 * Patikros pranešimas.
 *
 * @param level   klaida (brėžinys netinka gamybai) arba įspėjimas
 * @param param   susijęs parametras formoje paryškinti; gali būti {@code null}
 * @param message pranešimas lietuvių kalba
 */
public record Issue(Level level, Param param, String message) {
    public enum Level {
        KLAIDA("Klaida"),
        ISPEJIMAS("Įspėjimas");

        public final String label;

        Level(String label) {
            this.label = label;
        }
    }

    public static Issue error(Param p, String m) {
        return new Issue(Level.KLAIDA, p, m);
    }

    public static Issue warning(Param p, String m) {
        return new Issue(Level.ISPEJIMAS, p, m);
    }

    public boolean isError() {
        return level == Level.KLAIDA;
    }
}
