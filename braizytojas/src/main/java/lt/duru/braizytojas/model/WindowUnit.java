package lt.duru.braizytojas.model;

import java.util.Locale;

/**
 * Langas šalia durų (viršduris, šoninis ar didesnis langas): savo stakta ({@code profile} pločio, sienos gylio) ir
 * nevarstomas stiklas su stiklajuostėmis. Koordinatės – durų staktos sistemoje: x nuo durų staktos kairiojo krašto,
 * y nuo grindų; (x, y) – lango staktos apatinis kairysis kampas. {@code rise} &gt; 0 – viršus lenktas (arka).
 */
public record WindowUnit(double x, double y, double w, double h, double rise, double profile) {
    /** Mažiausias lango staktos plotis ir aukštis, mm. */
    public static final double MIN = 150;
    /** Numatytas viršdurio ir šoninio lango dydis (aukštis / plotis), mm. */
    public static final double DEFAULT_SIZE = 400;
    /** Stiklajuostės matomas plotis, mm. */
    public static final double BEAD_W = 15;

    public WindowUnit {
        w = Math.max(MIN, w);
        h = Math.max(MIN, h);
        profile = Math.max(15, Math.min(profile, Math.min(w, h) / 3));
        rise = Math.max(0, Math.min(rise, Math.min(w / 2, h - 2 * profile)));
    }

    /** Lango staktos išorinis kontūras. */
    public Outline outline() {
        return (rise > 0 ? Outline.arch(w, h, rise) : Outline.rect(w, h)).translated(x, y);
    }

    /** Stiklo anga – staktos vidinis kontūras. */
    public Outline opening() {
        return outline().offset(profile, profile);
    }

    public WindowUnit moved(double nx, double ny) {
        return new WindowUnit(nx, ny, w, h, rise, profile);
    }

    public WindowUnit sized(double nx, double ny, double nw, double nh) {
        return new WindowUnit(nx, ny, nw, nh, rise, profile);
    }

    public WindowUnit withRise(double r) {
        return new WindowUnit(x, y, w, h, r, profile);
    }

    public WindowUnit withProfile(double p) {
        return new WindowUnit(x, y, w, h, rise, p);
    }

    /** Ar du langai (ar langas ir durų stakta) persidengia plotu (gretimi kraštai – ne). */
    public static boolean overlap(double[] a, double[] b) {
        return a[0] < b[2] - 0.5 && b[0] < a[2] - 0.5 && a[1] < b[3] - 0.5 && b[1] < a[3] - 0.5;
    }

    /** Ribos {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        return new double[] {x, y, x + w, y + h};
    }

    /** Įrašas projekto faile: „x;y;w;h;pakilimas;profilis“. */
    public String encode() {
        return String.format(Locale.ROOT, "%s;%s;%s;%s;%s;%s", n(x), n(y), n(w), n(h), n(rise), n(profile));
    }

    private static String n(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    public static WindowUnit decode(String s) {
        String[] p = s.trim().split(";");
        if (p.length < 6) throw new IllegalArgumentException("Langas: " + s);
        double[] v = new double[6];
        for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(p[i].trim().replace(',', '.'));
        return new WindowUnit(v[0], v[1], v[2], v[3], v[4], v[5]);
    }
}
