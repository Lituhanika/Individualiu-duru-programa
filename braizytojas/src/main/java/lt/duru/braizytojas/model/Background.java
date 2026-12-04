package lt.duru.braizytojas.model;

/**
 * Fono paveikslėlis braižymo lange (kliento eskizas ar nuotrauka) – tik pagalba braižant, brėžiniuose nerodomas.
 * {@code x, y} – apatinis kairysis kampas varčios koordinatėmis (mm), {@code w} – plotis mm (aukštis pagal
 * paveikslėlio proporcijas), {@code opacity} – nepermatomumas 0–1.
 */
public record Background(String path, double x, double y, double w, double opacity, boolean visible) {
    public Background {
        w = Math.max(10, w);
        opacity = Math.max(0.05, Math.min(1, opacity));
    }

    public Background moved(double nx, double ny) {
        return new Background(path, nx, ny, w, opacity, visible);
    }

    public Background placed(double nx, double ny, double nw) {
        return new Background(path, nx, ny, nw, opacity, visible);
    }

    public Background withOpacity(double o) {
        return new Background(path, x, y, w, o, visible);
    }

    public Background withVisible(boolean v) {
        return new Background(path, x, y, w, opacity, v);
    }

    /** Įrašas projekto faile: {@code x|y|w|nepermatomumas|rodomas|kelias}. */
    public String encode() {
        return x + "|" + y + "|" + w + "|" + opacity + "|" + (visible ? "1" : "0") + "|" + path;
    }

    public static Background decode(String s) {
        String[] p = s.split("\\|", 6);
        if (p.length < 6) throw new IllegalArgumentException(s);
        return new Background(p[5], Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2]),
                Double.parseDouble(p[3]), "1".equals(p[4].trim()));
    }
}
