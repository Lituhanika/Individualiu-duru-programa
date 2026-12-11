package lt.duru.braizytojas.views;

import static lt.duru.braizytojas.drawing.LineStyle.CENTER;
import static lt.duru.braizytojas.drawing.LineStyle.HIDDEN;
import static lt.duru.braizytojas.drawing.LineStyle.THIN;

import lt.duru.braizytojas.drawing.Drawing;
import lt.duru.braizytojas.model.DoorGeometry;
import lt.duru.braizytojas.model.DoorGeometry.Rect;
import lt.duru.braizytojas.model.DoorSpec;
import lt.duru.braizytojas.model.Options.HandleType;
import lt.duru.braizytojas.model.Options.LockType;

/**
 * Furnitūros žymėjimas priekiniame vaizde pagal pasirinktus tipus: vyriai, rankena, cilindras arba
 * rakto anga, įleidžiamos spynos korpusas, skląstis ir sklendė (nematomi – brūkšnine linija).
 */
public final class HardwareSymbols {
    /** Rankenos svirties ilgis ir storis, mm. */
    static final double LEVER_LEN = 135, LEVER_H = 20;

    private HardwareSymbols() {
    }

    /** Vyriai tarpe tarp varčios ir staktos. */
    static void hinges(Drawing d, DoorSpec s, DoorGeometry g) {
        double gx = g.hingeLeft() ? g.profile() + g.gapSide() / 2 : g.frameW() - g.profile() - g.gapSide() / 2;
        double edge = g.hingeEdgeX();
        double inward = g.hingeLeft() ? 1 : -1;
        double len = g.hingeLen();
        for (double y : g.hingeCenters()) {
            double y0 = y - len / 2;
            switch (s.hingeType()) {
                case ISUKAMI -> {
                    // Dvi cilindrinės vyrio dalys (staktos ir varčios)
                    d.rect(gx - 7, y0, 14, len / 2 - 1, THIN);
                    d.rect(gx - 7, y + 1, 14, len / 2 - 1, THIN);
                }
                case KORTINIAI -> {
                    d.rect(gx - 5, y0, 10, len, THIN);
                    // Kortelės: viena įleidžiama į varčios kraštą, kita – į staktą
                    d.rect(Math.min(edge, edge + inward * 30), y0 + 4, 30, len - 8, HIDDEN);
                    double jamb = g.hingeLeft() ? g.profile() : g.frameW() - g.profile();
                    d.rect(Math.min(jamb, jamb - inward * 25), y0 + 4, 25, len - 8, HIDDEN);
                }
                case PASLEPTI -> d.rect(gx - 12, y0, 24, len, HIDDEN);
            }
        }
    }

    /** Įleidžiamo špingaleto korpuso ilgis ir plotis varčios krašte, strypo išsikišimas, mm. */
    public static final double BOLT_LEN = 200, BOLT_W = 20, BOLT_THROW = 15;

    /**
     * Dvivėrių durų pasyvioji varčia: du įleidžiami špingaletai susitikimo krašte (viršuje – į staktą, apačioje – į
     * grindis ar slenkstį), spynos plokštelė prieš aktyviosios spyną ir, jei pasirinkta, netikra rankena.
     */
    static void passiveHardware(Drawing d, DoorSpec s, DoorGeometry g, DoorGeometry active) {
        double edge = g.handleEdgeX();
        double in = g.hingeLeft() ? -1 : 1; // kryptis nuo susitikimo krašto į varčios vidų
        double x = in > 0 ? edge : edge - BOLT_W;
        double top = g.meetTop();
        d.rect(x, top - BOLT_LEN, BOLT_W, BOLT_LEN, HIDDEN);
        d.rect(x, g.leafBottom(), BOLT_W, BOLT_LEN, HIDDEN);
        double rod = x + BOLT_W / 2;
        d.line(rod, top, rod, top + BOLT_THROW, HIDDEN);
        d.line(rod, g.leafBottom(), rod, g.leafBottom() - BOLT_THROW, HIDDEN);
        // Spynos plokštelė – prieš aktyviosios varčios spyną
        Rect body = active.lockBody();
        d.line(edge, body.y() - 25, edge, body.top() + 25, HIDDEN);
        if (s.passiveHandle() == lt.duru.braizytojas.model.Options.PassiveHandle.DUMMY) {
            double hx = g.handleX(), hy = g.handleY(), toHinge = g.hingeLeft() ? -1 : 1;
            HandleType ht = s.handleType();
            d.circle(hx, hy, ht.halfWidth, THIN);
            if (ht.lever) {
                double end = hx + toHinge * LEVER_LEN;
                d.rect(Math.min(hx, end), hy - LEVER_H / 2, LEVER_LEN, LEVER_H, THIN);
                d.circle(hx, hy, 9, THIN);
            }
        }
    }

    /**
     * Rankena, cilindras ir spyna. {@code detail} – stambiam masteliui papildomai braižomas skląstis,
     * sklendė ir rankenos ašies linijos.
     */
    static void handleAndLock(Drawing d, DoorSpec s, DoorGeometry g, boolean detail) {
        double hx = g.handleX();
        double hy = g.handleY();
        double ly = g.lockY();
        double toHinge = g.hingeLeft() ? -1 : 1;
        LockType lt = s.lockType();
        HandleType ht = s.handleType();

        // Įleidžiamos spynos korpusas varčios krašte
        Rect body = g.lockBody();
        d.rect(body.x(), body.y(), body.w(), body.h(), HIDDEN);
        if (detail) {
            double edge = g.handleEdgeX();
            double out = -toHinge; // kryptis už varčios krašto
            // Skląstis (rankenos aukštyje) ir sklendė (cilindro aukštyje), užrakinus išsikiša į staktą
            if (lt == LockType.MAGNETINE) {
                d.rect(Math.min(edge - out * 20, edge), hy - 12, 20, 24, HIDDEN);
            } else {
                d.rect(Math.min(edge, edge + out * 12), hy - 10, 12, 20, HIDDEN);
            }
            if (lt.hasCylinder()) d.rect(Math.min(edge, edge + out * 20), ly - 12, 20, 24, HIDDEN);
            // Priekinė spynos plokštelė varčios krašte
            d.line(edge, body.y() - 25, edge, body.top() + 25, HIDDEN);
        }

        // Rankena
        d.circle(hx, hy, ht.halfWidth, THIN); // rozetė
        if (ht.lever) {
            double end = hx + toHinge * LEVER_LEN;
            d.rect(Math.min(hx, end), hy - LEVER_H / 2, LEVER_LEN, LEVER_H, THIN);
            d.circle(hx, hy, 9, THIN);
        }

        // Cilindras, rakto anga arba WC fiksatorius
        boolean escutcheon = true;
        switch (lt) {
            case CILINDRINE -> {
                if (escutcheon) d.circle(hx, ly, 25, THIN);
                d.circle(hx, ly + 4, 8.5, THIN);
                d.polyline(THIN, hx - 5, ly + 0.5, hx - 5, ly - 13, hx + 5, ly - 13, hx + 5, ly + 0.5);
            }
            case RAKTAS -> {
                if (escutcheon) d.circle(hx, ly, 25, THIN);
                d.circle(hx, ly + 5, 5, THIN);
                d.polyline(THIN, hx - 3, ly + 1, hx - 6, ly - 12, hx + 6, ly - 12, hx + 3, ly + 1);
            }
            case WC -> {
                d.circle(hx, ly, 20, THIN);
                d.rect(hx - 14, ly - 3, 28, 6, THIN);
            }
            default -> {
            }
        }

        if (detail) {
            // Ašių linijos per rankenos ir cilindro centrus
            double a = 45;
            d.line(hx - a, hy, hx + a, hy, CENTER);
            d.line(hx, Math.max(hy, ly) + a, hx, Math.min(hy, ly) - a, CENTER);
            if (lt.hasCylinder()) d.line(hx - a, ly, hx + a, ly, CENTER);
        }
    }
}
