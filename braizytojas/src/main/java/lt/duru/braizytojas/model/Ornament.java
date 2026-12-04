package lt.duru.braizytojas.model;

import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Ornamentas (importuotas raštas): kelios laužtės – atviros (garbanos, linijos) arba uždaros (kontūrai). Koordinatės –
 * mm, apvalinamos iki 0,01 mm. Elemente ({@link DesignElement.Shape#PATH}) ornamentas laikomas nuo (0, 0) ir
 * ištempiamas iki elemento pločio ir aukščio.
 */
public final class Ornament {
    /** Viena laužtė: taškai {@code x0, y0, x1, y1, …}; {@code closed} – uždara. */
    public record Stroke(double[] xy, boolean closed) {
        public Stroke {
            xy = xy.clone();
        }

        public int size() {
            return xy.length / 2;
        }

        public double length() {
            double l = 0;
            for (int i = 2; i < xy.length; i += 2) l += Math.hypot(xy[i] - xy[i - 2], xy[i + 1] - xy[i - 1]);
            if (closed && xy.length >= 4) l += Math.hypot(xy[0] - xy[xy.length - 2], xy[1] - xy[xy.length - 1]);
            return l;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Stroke s && closed == s.closed && Arrays.equals(xy, s.xy);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(xy) * 31 + (closed ? 1 : 0);
        }

        @Override
        public String toString() {
            return (closed ? "Z" : "O") + size();
        }
    }

    private final List<Stroke> strokes;

    public Ornament(List<Stroke> strokes) {
        List<Stroke> out = new ArrayList<>();
        for (Stroke s : strokes) {
            if (s.size() < 2) continue;
            double[] r = new double[s.xy().length];
            for (int i = 0; i < r.length; i++) r[i] = Math.round(s.xy()[i] * 100) / 100.0;
            out.add(new Stroke(r, s.closed() && s.size() >= 3));
        }
        this.strokes = List.copyOf(out);
    }

    public List<Stroke> strokes() {
        return strokes;
    }

    public boolean isEmpty() {
        return strokes.isEmpty();
    }

    public int pointCount() {
        int n = 0;
        for (Stroke s : strokes) n += s.size();
        return n;
    }

    /** {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Stroke s : strokes) {
            for (int i = 0; i < s.xy().length; i += 2) {
                b[0] = Math.min(b[0], s.xy()[i]);
                b[1] = Math.min(b[1], s.xy()[i + 1]);
                b[2] = Math.max(b[2], s.xy()[i]);
                b[3] = Math.max(b[3], s.xy()[i + 1]);
            }
        }
        return strokes.isEmpty() ? new double[4] : b;
    }

    /** Visų linijų ilgis (frezavimo kelias), mm. */
    public double length() {
        double l = 0;
        for (Stroke s : strokes) l += s.length();
        return l;
    }

    /** Taškai pertvarkomi: {@code x' = x·sx + dx}, {@code y' = y·sy + dy}. */
    public Ornament transformed(double sx, double sy, double dx, double dy) {
        List<Stroke> out = new ArrayList<>();
        for (Stroke s : strokes) {
            double[] r = new double[s.xy().length];
            for (int i = 0; i < r.length; i += 2) {
                r[i] = s.xy()[i] * sx + dx;
                r[i + 1] = s.xy()[i + 1] * sy + dy;
            }
            out.add(new Stroke(r, s.closed()));
        }
        return new Ornament(out);
    }

    /** Linijos kaip Java2D kelias, pastumtas per (ox, oy). */
    public Path2D.Double path(double ox, double oy) {
        Path2D.Double p = new Path2D.Double();
        for (Stroke s : strokes) {
            p.moveTo(ox + s.xy()[0], oy + s.xy()[1]);
            for (int i = 2; i < s.xy().length; i += 2) p.lineTo(ox + s.xy()[i], oy + s.xy()[i + 1]);
            if (s.closed()) p.closePath();
        }
        return p;
    }

    /** Įrašas: laužtės per „/“, kiekviena – „Z“ (uždara) arba „O“ ir taškai „x,y“ per tarpą. */
    public String encode() {
        StringBuilder b = new StringBuilder();
        for (Stroke s : strokes) {
            if (b.length() > 0) b.append('/');
            b.append(s.closed() ? 'Z' : 'O');
            for (int i = 0; i < s.xy().length; i += 2) {
                b.append(i == 0 ? "" : " ").append(num(s.xy()[i])).append(',').append(num(s.xy()[i + 1]));
            }
        }
        return b.toString();
    }

    public static Ornament decode(String t) {
        List<Stroke> out = new ArrayList<>();
        for (String part : t.trim().split("/")) {
            if (part.isEmpty()) continue;
            boolean closed = part.charAt(0) == 'Z';
            String[] pts = part.substring(1).trim().split(" ");
            double[] xy = new double[pts.length * 2];
            for (int i = 0; i < pts.length; i++) {
                String[] c = pts[i].split(",");
                xy[2 * i] = Double.parseDouble(c[0]);
                xy[2 * i + 1] = Double.parseDouble(c[1]);
            }
            out.add(new Stroke(xy, closed));
        }
        return new Ornament(out);
    }

    private static String num(double v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ornament r && strokes.equals(r.strokes);
    }

    @Override
    public int hashCode() {
        return strokes.hashCode();
    }

    @Override
    public String toString() {
        return "Ornament" + strokes;
    }
}
