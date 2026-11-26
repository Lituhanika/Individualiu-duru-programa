package lt.duru.braizytojas.drawing;

import java.util.List;

/**
 * Brėžinio lapas: primityvai lapo koordinatėmis (mm nuo apatinio kairiojo kampo).
 *
 * @param title lapo pavadinimas (pvz., „Gamybos brėžinys“)
 */
public record Sheet(String title, double width, double height, List<Prim> prims) {
    public static final double A3_W = 420;
    public static final double A3_H = 297;
    public static final double A4_W = 210;
    public static final double A4_H = 297;

    public Sheet {
        prims = List.copyOf(prims);
    }

    public boolean landscape() {
        return width > height;
    }
}
