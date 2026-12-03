package lt.duru.braizytojas.model;

import java.util.Locale;

/**
 * Vidinė karkaso lenta laisvo dizaino varčioje: horizontali (skersinis) arba vertikali (statinė lenta).
 * {@code pos} – lentos vidurio padėtis: horizontalios – aukštis nuo grindų (staktos koordinatėmis), vertikalios –
 * atstumas nuo varčios kairiojo krašto; {@code width} – lentos plotis, mm; {@code bevel} – ar lentos kraštai prie
 * užpildo su nuožulnumu (nusileidimu).
 */
public record InnerBoard(boolean vertical, double pos, double width, boolean bevel) {
    public static final double MIN_W = 20, MAX_W = 600;

    public InnerBoard {
        width = Math.max(MIN_W, Math.min(MAX_W, width));
    }

    /** Lenta su nuožulnumu. */
    public InnerBoard(boolean vertical, double pos, double width) {
        this(vertical, pos, width, true);
    }

    public InnerBoard withPos(double p) {
        return new InnerBoard(vertical, p, width, bevel);
    }

    public InnerBoard withWidth(double w) {
        return new InnerBoard(vertical, pos, w, bevel);
    }

    public InnerBoard withBevel(boolean b) {
        return new InnerBoard(vertical, pos, width, b);
    }

    /** Įrašas faile, pvz. {@code H:1000:120} (be nuožulnumo – {@code H:1000:120:0}). */
    public String encode() {
        return (vertical ? "V" : "H") + ":" + num(pos) + ":" + num(width) + (bevel ? "" : ":0");
    }

    public static InnerBoard decode(String s) {
        String[] p = s.trim().split(":");
        if (p.length < 3 || p.length > 4 || !(p[0].equals("H") || p[0].equals("V"))) throw new IllegalArgumentException(s);
        return new InnerBoard(p[0].equals("V"), Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                p.length < 4 || !p[3].equals("0"));
    }

    private static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
