package lt.duru.braizytojas.io;

import java.awt.geom.AffineTransform;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import lt.duru.braizytojas.model.Ornament;

/**
 * Ornamento (rašto) importas iš DXF ar SVG failo. Kreivės (lankai, apskritimai, elipsės, splainai, Bezier kreivės)
 * paverčiamos laužtėmis, susiliečiančios linijos sujungiamos į ištisas. DXF koordinatės – mm (y aukštyn), SVG –
 * vartotojo vienetai (y žemyn, apverčiama); tikras dydis nustatomas įdedant į varčią.
 */
public final class OrnamentImport {
    /** Kreivių skaidymo žingsnis, laipsniais. */
    private static final double STEP_DEG = 5;
    /** Taškų sutapimo leistinoji paklaida sujungiant linijas, mm. */
    private static final double JOIN = 0.05;

    private OrnamentImport() {
    }

    /** Ornamentas iš failo pagal plėtinį (.dxf arba .svg). */
    public static Ornament read(Path file) throws IOException {
        String n = file.getFileName().toString().toLowerCase(Locale.ROOT);
        Ornament o = n.endsWith(".svg") ? readSvg(file) : readDxf(file);
        if (o.isEmpty()) throw new IOException("Faile nerasta linijų, lankų ar kreivių.");
        return o;
    }

    // ---------- DXF ----------

    public static Ornament readDxf(Path file) throws IOException {
        byte[] bytes = Files.readAllBytes(file);
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.contains("�")) text = new String(bytes, Charset.forName("windows-1257"));
        String[] lines = text.split("\r\n|\n|\r");
        List<String[]> pairs = new ArrayList<>();
        for (int i = 0; i + 1 < lines.length; i += 2) pairs.add(new String[] {lines[i].trim(), lines[i + 1].trim()});
        List<Ornament.Stroke> out = new ArrayList<>();
        boolean entities = false;
        for (int i = 0; i < pairs.size(); i++) {
            String code = pairs.get(i)[0], val = pairs.get(i)[1];
            if (code.equals("2") && val.equals("ENTITIES")) entities = true;
            if (code.equals("0") && val.equals("ENDSEC")) entities = false;
            if (!entities || !code.equals("0")) continue;
            // Entitės grupės kodai iki kitos entitės
            int j = i + 1;
            while (j < pairs.size() && !pairs.get(j)[0].equals("0")) j++;
            List<String[]> g = pairs.subList(i + 1, j);
            switch (val) {
                case "LINE" -> out.add(new Ornament.Stroke(new double[] {num(g, "10"), num(g, "20"), num(g, "11"), num(g, "21")}, false));
                case "LWPOLYLINE" -> out.add(lwPolyline(g));
                case "POLYLINE" -> {
                    // Viršūnės – VERTEX entitės iki SEQEND
                    boolean closed = ((int) num(g, "70") & 1) != 0;
                    List<double[]> pts = new ArrayList<>();
                    int k = j;
                    while (k < pairs.size() && !(pairs.get(k)[0].equals("0") && pairs.get(k)[1].equals("SEQEND"))) {
                        if (pairs.get(k)[0].equals("0") && pairs.get(k)[1].equals("VERTEX")) {
                            int e = k + 1;
                            while (e < pairs.size() && !pairs.get(e)[0].equals("0")) e++;
                            List<String[]> vg = pairs.subList(k + 1, e);
                            pts.add(new double[] {num(vg, "10"), num(vg, "20"), num(vg, "42")});
                        }
                        k++;
                    }
                    out.add(bulgePolyline(pts, closed));
                    j = k;
                }
                case "ARC" -> out.add(arc(num(g, "10"), num(g, "20"), num(g, "40"), num(g, "50"), num(g, "51"), false));
                case "CIRCLE" -> out.add(arc(num(g, "10"), num(g, "20"), num(g, "40"), 0, 360, true));
                case "ELLIPSE" -> out.add(ellipse(num(g, "10"), num(g, "20"), num(g, "11"), num(g, "21"), num(g, "40"),
                        has(g, "41") ? num(g, "41") : 0, has(g, "42") ? num(g, "42") : 2 * Math.PI));
                case "SPLINE" -> {
                    Ornament.Stroke s = spline(g);
                    if (s != null) out.add(s);
                }
                default -> {
                }
            }
            i = j - 1;
        }
        return new Ornament(join(out));
    }

    private static boolean has(List<String[]> g, String code) {
        for (String[] p : g) if (p[0].equals(code)) return true;
        return false;
    }

    private static double num(List<String[]> g, String code) {
        for (String[] p : g) if (p[0].equals(code)) return Double.parseDouble(p[1].replace(',', '.'));
        return 0;
    }

    private static Ornament.Stroke lwPolyline(List<String[]> g) {
        boolean closed = ((int) num(g, "70") & 1) != 0;
        List<double[]> pts = new ArrayList<>();
        double[] cur = null;
        for (String[] p : g) {
            switch (p[0]) {
                case "10" -> {
                    cur = new double[] {Double.parseDouble(p[1]), 0, 0};
                    pts.add(cur);
                }
                case "20" -> {
                    if (cur != null) cur[1] = Double.parseDouble(p[1]);
                }
                case "42" -> {
                    if (cur != null) cur[2] = Double.parseDouble(p[1]);
                }
                default -> {
                }
            }
        }
        return bulgePolyline(pts, closed);
    }

    /** Laužtė su lenkimais (bulge) tarp viršūnių: lankai išskaidomi. */
    private static Ornament.Stroke bulgePolyline(List<double[]> pts, boolean closed) {
        List<Double> xy = new ArrayList<>();
        int n = pts.size();
        for (int i = 0; i < n; i++) {
            double[] a = pts.get(i);
            xy.add(a[0]);
            xy.add(a[1]);
            if (i == n - 1 && !closed) break;
            double[] b = pts.get((i + 1) % n);
            if (Math.abs(a[2]) > 1e-9) {
                // Lankas pagal bulge = tan(θ/4) – kaip programos kontūruose
                lt.duru.braizytojas.model.Outline.Seg sg = new lt.duru.braizytojas.model.Outline.Seg(a[0], a[1], b[0], b[1], a[2]);
                if (sg.chord() < 1e-9) continue;
                double cx = sg.cx(), cy = sg.cy(), r = sg.radius(), theta = sg.sweep();
                double a0 = Math.atan2(a[1] - cy, a[0] - cx);
                int steps = Math.max(2, (int) Math.ceil(Math.toDegrees(Math.abs(theta)) / STEP_DEG));
                for (int k = 1; k < steps; k++) {
                    double t = a0 + theta * k / steps;
                    xy.add(cx + r * Math.cos(t));
                    xy.add(cy + r * Math.sin(t));
                }
            }
        }
        double[] arr = new double[xy.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = xy.get(i);
        return new Ornament.Stroke(arr, closed);
    }

    /** Apskritimo lankas prieš laikrodžio rodyklę nuo {@code a0} iki {@code a1} laipsnių. */
    private static Ornament.Stroke arc(double cx, double cy, double r, double a0, double a1, boolean full) {
        double sweep = full ? 360 : ((a1 - a0) % 360 + 360) % 360;
        if (!full && sweep < 1e-9) sweep = 360;
        int steps = Math.max(3, (int) Math.ceil(sweep / STEP_DEG));
        int n = full ? steps : steps + 1;
        double[] xy = new double[2 * n];
        for (int k = 0; k < n; k++) {
            double t = Math.toRadians(a0 + sweep * k / steps);
            xy[2 * k] = cx + r * Math.cos(t);
            xy[2 * k + 1] = cy + r * Math.sin(t);
        }
        return new Ornament.Stroke(xy, full);
    }

    private static Ornament.Stroke ellipse(double cx, double cy, double mx, double my, double ratio, double t0, double t1) {
        double sweep = t1 - t0;
        if (sweep <= 0) sweep += 2 * Math.PI;
        boolean full = Math.abs(sweep - 2 * Math.PI) < 1e-6;
        int steps = Math.max(8, (int) Math.ceil(Math.toDegrees(sweep) / STEP_DEG));
        int n = full ? steps : steps + 1;
        double[] xy = new double[2 * n];
        for (int k = 0; k < n; k++) {
            double t = t0 + sweep * k / steps;
            double u = Math.cos(t), v = Math.sin(t) * ratio;
            xy[2 * k] = cx + mx * u - my * v;
            xy[2 * k + 1] = cy + my * u + mx * v;
        }
        return new Ornament.Stroke(xy, full);
    }

    /** Splainas: per derinimo taškus (11/21), jei jų nėra – B splainas pagal valdymo taškus (10/20). */
    private static Ornament.Stroke spline(List<String[]> g) {
        List<double[]> fit = points(g, "11", "21"), ctrl = points(g, "10", "20");
        boolean closed = ((int) num(g, "70") & 1) != 0;
        if (fit.size() >= 2) return stroke(fit, closed);
        if (ctrl.size() < 2) return null;
        int deg = Math.max(1, (int) num(g, "71"));
        List<Double> knots = new ArrayList<>();
        for (String[] p : g) if (p[0].equals("40")) knots.add(Double.parseDouble(p[1]));
        if (knots.size() != ctrl.size() + deg + 1) return stroke(ctrl, closed);
        List<double[]> pts = new ArrayList<>();
        double lo = knots.get(deg), hi = knots.get(ctrl.size());
        int n = Math.max(16, ctrl.size() * 8);
        for (int k = 0; k <= n; k++) pts.add(deBoor(deg, knots, ctrl, lo + (hi - lo) * k / n));
        return stroke(pts, closed);
    }

    private static double[] deBoor(int p, List<Double> t, List<double[]> c, double x) {
        int k = p;
        while (k < c.size() - 1 && x >= t.get(k + 1)) k++;
        double[][] d = new double[p + 1][];
        for (int j = 0; j <= p; j++) d[j] = c.get(j + k - p).clone();
        for (int r = 1; r <= p; r++) {
            for (int j = p; j >= r; j--) {
                double den = t.get(j + 1 + k - r) - t.get(j + k - p);
                double a = den == 0 ? 0 : (x - t.get(j + k - p)) / den;
                d[j][0] = (1 - a) * d[j - 1][0] + a * d[j][0];
                d[j][1] = (1 - a) * d[j - 1][1] + a * d[j][1];
            }
        }
        return d[p];
    }

    private static List<double[]> points(List<String[]> g, String cx, String cy) {
        List<double[]> pts = new ArrayList<>();
        double[] cur = null;
        for (String[] p : g) {
            if (p[0].equals(cx)) {
                cur = new double[] {Double.parseDouble(p[1]), 0};
                pts.add(cur);
            } else if (p[0].equals(cy) && cur != null) {
                cur[1] = Double.parseDouble(p[1]);
            }
        }
        return pts;
    }

    private static Ornament.Stroke stroke(List<double[]> pts, boolean closed) {
        double[] xy = new double[pts.size() * 2];
        for (int i = 0; i < pts.size(); i++) {
            xy[2 * i] = pts.get(i)[0];
            xy[2 * i + 1] = pts.get(i)[1];
        }
        return new Ornament.Stroke(xy, closed);
    }

    // ---------- SVG ----------

    public static Ornament readSvg(Path file) throws IOException {
        org.w3c.dom.Document doc;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            f.setExpandEntityReferences(false);
            doc = f.newDocumentBuilder().parse(file.toFile());
        } catch (Exception e) {
            throw new IOException("Netinkamas SVG failas: " + e.getMessage(), e);
        }
        List<Ornament.Stroke> out = new ArrayList<>();
        walk(doc.getDocumentElement(), new AffineTransform(), out);
        // SVG y – žemyn: apverčiama
        List<Ornament.Stroke> flipped = new ArrayList<>();
        for (Ornament.Stroke s : out) {
            double[] xy = s.xy().clone();
            for (int i = 1; i < xy.length; i += 2) xy[i] = -xy[i];
            flipped.add(new Ornament.Stroke(xy, s.closed()));
        }
        return new Ornament(join(flipped));
    }

    private static void walk(Element el, AffineTransform parent, List<Ornament.Stroke> out) {
        String tag = el.getLocalName() != null ? el.getLocalName() : el.getTagName();
        if (tag.contains(":")) tag = tag.substring(tag.indexOf(':') + 1);
        if (tag.equals("defs") || tag.equals("clipPath") || tag.equals("mask") || tag.equals("symbol")
                || tag.equals("metadata") || tag.equals("title") || tag.equals("desc") || tag.equals("style")) return;
        AffineTransform t = new AffineTransform(parent);
        if (el.hasAttribute("transform")) t.concatenate(transform(el.getAttribute("transform")));
        List<Ornament.Stroke> local = new ArrayList<>();
        switch (tag) {
            case "path" -> local.addAll(path(el.getAttribute("d")));
            case "line" -> local.add(new Ornament.Stroke(new double[] {attr(el, "x1"), attr(el, "y1"), attr(el, "x2"), attr(el, "y2")}, false));
            case "polyline", "polygon" -> {
                double[] n = numbers(el.getAttribute("points"));
                if (n.length >= 4) local.add(new Ornament.Stroke(java.util.Arrays.copyOf(n, n.length / 2 * 2), tag.equals("polygon")));
            }
            case "rect" -> {
                double x = attr(el, "x"), y = attr(el, "y"), w = attr(el, "width"), h = attr(el, "height");
                if (w > 0 && h > 0) local.add(new Ornament.Stroke(new double[] {x, y, x + w, y, x + w, y + h, x, y + h}, true));
            }
            case "circle" -> local.add(ellipseSvg(attr(el, "cx"), attr(el, "cy"), attr(el, "r"), attr(el, "r")));
            case "ellipse" -> local.add(ellipseSvg(attr(el, "cx"), attr(el, "cy"), attr(el, "rx"), attr(el, "ry")));
            default -> {
            }
        }
        for (Ornament.Stroke s : local) {
            double[] xy = s.xy().clone();
            t.transform(xy, 0, xy, 0, xy.length / 2);
            out.add(new Ornament.Stroke(xy, s.closed()));
        }
        for (Node c = el.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (c instanceof Element ce) walk(ce, t, out);
        }
    }

    private static double attr(Element el, String name) {
        String v = el.getAttribute(name).trim().replaceAll("[a-z%]+$", "");
        return v.isEmpty() ? 0 : Double.parseDouble(v);
    }

    private static Ornament.Stroke ellipseSvg(double cx, double cy, double rx, double ry) {
        int n = 72;
        double[] xy = new double[2 * n];
        for (int k = 0; k < n; k++) {
            double t = 2 * Math.PI * k / n;
            xy[2 * k] = cx + rx * Math.cos(t);
            xy[2 * k + 1] = cy + ry * Math.sin(t);
        }
        return new Ornament.Stroke(xy, true);
    }

    private static final Pattern NUM = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

    private static double[] numbers(String s) {
        Matcher m = NUM.matcher(s);
        List<Double> v = new ArrayList<>();
        while (m.find()) v.add(Double.parseDouble(m.group()));
        double[] a = new double[v.size()];
        for (int i = 0; i < a.length; i++) a[i] = v.get(i);
        return a;
    }

    /** SVG „transform“: matrix, translate, scale, rotate, skewX, skewY (iš kairės į dešinę). */
    static AffineTransform transform(String s) {
        AffineTransform t = new AffineTransform();
        Matcher m = Pattern.compile("(matrix|translate|scale|rotate|skewX|skewY)\\s*\\(([^)]*)\\)").matcher(s);
        while (m.find()) {
            double[] a = numbers(m.group(2));
            AffineTransform k = switch (m.group(1)) {
                case "matrix" -> a.length >= 6 ? new AffineTransform(a[0], a[1], a[2], a[3], a[4], a[5]) : new AffineTransform();
                case "translate" -> AffineTransform.getTranslateInstance(a.length > 0 ? a[0] : 0, a.length > 1 ? a[1] : 0);
                case "scale" -> AffineTransform.getScaleInstance(a.length > 0 ? a[0] : 1, a.length > 1 ? a[1] : (a.length > 0 ? a[0] : 1));
                case "rotate" -> a.length >= 3 ? AffineTransform.getRotateInstance(Math.toRadians(a[0]), a[1], a[2])
                        : AffineTransform.getRotateInstance(Math.toRadians(a.length > 0 ? a[0] : 0));
                case "skewX" -> new AffineTransform(1, 0, Math.tan(Math.toRadians(a[0])), 1, 0, 0);
                default -> new AffineTransform(1, Math.tan(Math.toRadians(a[0])), 0, 1, 0, 0);
            };
            t.concatenate(k);
        }
        return t;
    }

    /** SVG kelio „d“ – laužtės (kreivės išskaidomos). */
    static List<Ornament.Stroke> path(String d) {
        List<Ornament.Stroke> out = new ArrayList<>();
        Matcher m = Pattern.compile("([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)").matcher(d);
        List<Double> cur = new ArrayList<>();
        double x = 0, y = 0, sx = 0, sy = 0, lcx = 0, lcy = 0;
        char prev = ' ';
        while (m.find()) {
            char c = m.group(1).charAt(0);
            double[] a = numbers(m.group(2));
            boolean rel = Character.isLowerCase(c);
            char C = Character.toUpperCase(c);
            if (C == 'Z') {
                if (cur.size() >= 4) out.add(toStroke(cur, true));
                cur = new ArrayList<>();
                x = sx;
                y = sy;
                prev = 'Z';
                continue;
            }
            int per = switch (C) {
                case 'M', 'L', 'T' -> 2;
                case 'H', 'V' -> 1;
                case 'C' -> 6;
                case 'S', 'Q' -> 4;
                default -> 7; // A
            };
            for (int i = 0; i + per <= a.length; i += per) {
                double bx = rel ? x : 0, by = rel ? y : 0;
                switch (C) {
                    case 'M' -> {
                        if (i == 0) {
                            if (cur.size() >= 4) out.add(toStroke(cur, false));
                            cur = new ArrayList<>();
                            x = a[i] + bx;
                            y = a[i + 1] + by;
                            sx = x;
                            sy = y;
                            add(cur, x, y);
                        } else {
                            x = a[i] + bx;
                            y = a[i + 1] + by;
                            add(cur, x, y);
                        }
                        lcx = x;
                        lcy = y;
                    }
                    case 'L' -> {
                        x = a[i] + bx;
                        y = a[i + 1] + by;
                        add(cur, x, y);
                        lcx = x;
                        lcy = y;
                    }
                    case 'H' -> {
                        x = a[i] + (rel ? x : 0);
                        add(cur, x, y);
                        lcx = x;
                        lcy = y;
                    }
                    case 'V' -> {
                        y = a[i] + (rel ? y : 0);
                        add(cur, x, y);
                        lcx = x;
                        lcy = y;
                    }
                    case 'C', 'S' -> {
                        double x1, y1, x2, y2, ex, ey;
                        if (C == 'C') {
                            x1 = a[i] + bx;
                            y1 = a[i + 1] + by;
                            x2 = a[i + 2] + bx;
                            y2 = a[i + 3] + by;
                            ex = a[i + 4] + bx;
                            ey = a[i + 5] + by;
                        } else {
                            boolean refl = prev == 'C' || prev == 'S';
                            x1 = refl ? 2 * x - lcx : x;
                            y1 = refl ? 2 * y - lcy : y;
                            x2 = a[i] + bx;
                            y2 = a[i + 1] + by;
                            ex = a[i + 2] + bx;
                            ey = a[i + 3] + by;
                        }
                        for (int k = 1; k <= 16; k++) {
                            double t = k / 16.0, u = 1 - t;
                            add(cur, u * u * u * x + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * ex,
                                    u * u * u * y + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * ey);
                        }
                        lcx = x2;
                        lcy = y2;
                        x = ex;
                        y = ey;
                    }
                    case 'Q', 'T' -> {
                        double qx, qy, ex, ey;
                        if (C == 'Q') {
                            qx = a[i] + bx;
                            qy = a[i + 1] + by;
                            ex = a[i + 2] + bx;
                            ey = a[i + 3] + by;
                        } else {
                            boolean refl = prev == 'Q' || prev == 'T';
                            qx = refl ? 2 * x - lcx : x;
                            qy = refl ? 2 * y - lcy : y;
                            ex = a[i] + bx;
                            ey = a[i + 1] + by;
                        }
                        for (int k = 1; k <= 12; k++) {
                            double t = k / 12.0, u = 1 - t;
                            add(cur, u * u * x + 2 * u * t * qx + t * t * ex, u * u * y + 2 * u * t * qy + t * t * ey);
                        }
                        lcx = qx;
                        lcy = qy;
                        x = ex;
                        y = ey;
                    }
                    default -> { // A
                        double ex = a[i + 5] + bx, ey = a[i + 6] + by;
                        arcSvg(cur, x, y, a[i], a[i + 1], a[i + 2], a[i + 3] != 0, a[i + 4] != 0, ex, ey);
                        x = ex;
                        y = ey;
                        lcx = x;
                        lcy = y;
                    }
                }
                prev = C;
                if (C == 'M') prev = 'L';
            }
            if (per == 0) prev = C;
        }
        if (cur.size() >= 4) out.add(toStroke(cur, false));
        return out;
    }

    private static void add(List<Double> l, double x, double y) {
        l.add(x);
        l.add(y);
    }

    private static Ornament.Stroke toStroke(List<Double> l, boolean closed) {
        double[] a = new double[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return new Ornament.Stroke(a, closed);
    }

    /** SVG lankas (galinių taškų parametrizacija, SVG 1.1 F.6.5). */
    private static void arcSvg(List<Double> cur, double x1, double y1, double rx, double ry, double phiDeg, boolean large,
                               boolean sweep, double x2, double y2) {
        if (rx == 0 || ry == 0) {
            add(cur, x2, y2);
            return;
        }
        rx = Math.abs(rx);
        ry = Math.abs(ry);
        double phi = Math.toRadians(phiDeg), cos = Math.cos(phi), sin = Math.sin(phi);
        double dx = (x1 - x2) / 2, dy = (y1 - y2) / 2;
        double xp = cos * dx + sin * dy, yp = -sin * dx + cos * dy;
        double lam = xp * xp / (rx * rx) + yp * yp / (ry * ry);
        if (lam > 1) {
            rx *= Math.sqrt(lam);
            ry *= Math.sqrt(lam);
        }
        double num = rx * rx * ry * ry - rx * rx * yp * yp - ry * ry * xp * xp;
        double den = rx * rx * yp * yp + ry * ry * xp * xp;
        double co = Math.sqrt(Math.max(0, num / den)) * (large == sweep ? -1 : 1);
        double cxp = co * rx * yp / ry, cyp = -co * ry * xp / rx;
        double cx = cos * cxp - sin * cyp + (x1 + x2) / 2, cy = sin * cxp + cos * cyp + (y1 + y2) / 2;
        double t1 = Math.atan2((yp - cyp) / ry, (xp - cxp) / rx);
        double t2 = Math.atan2((-yp - cyp) / ry, (-xp - cxp) / rx);
        double dt = t2 - t1;
        if (sweep && dt < 0) dt += 2 * Math.PI;
        if (!sweep && dt > 0) dt -= 2 * Math.PI;
        int steps = Math.max(4, (int) Math.ceil(Math.toDegrees(Math.abs(dt)) / STEP_DEG));
        for (int k = 1; k <= steps; k++) {
            double t = t1 + dt * k / steps;
            add(cur, cx + rx * Math.cos(t) * cos - ry * Math.sin(t) * sin, cy + rx * Math.cos(t) * sin + ry * Math.sin(t) * cos);
        }
    }

    // ---------- Sujungimas ----------

    /** Atviros laužtės, kurių galai sutampa, sujungiamos; sujungus į ratą – uždara (galų paieška – pagal tinklelį). */
    static List<Ornament.Stroke> join(List<Ornament.Stroke> in) {
        List<List<double[]>> open = new ArrayList<>();
        List<Ornament.Stroke> out = new ArrayList<>();
        for (Ornament.Stroke s : in) {
            if (s.size() < 2) continue;
            if (s.closed()) {
                out.add(s);
                continue;
            }
            List<double[]> p = new ArrayList<>();
            for (int i = 0; i < s.xy().length; i += 2) p.add(new double[] {s.xy()[i], s.xy()[i + 1]});
            open.add(p);
        }
        // Galų rodyklė: tinklelio langelis → laužčių indeksai
        java.util.Map<Long, List<Integer>> ends = new java.util.HashMap<>();
        for (int i = 0; i < open.size(); i++) {
            for (double[] e : new double[][] {open.get(i).get(0), last(open.get(i))}) ends.computeIfAbsent(key(e), k -> new ArrayList<>()).add(i);
        }
        boolean[] used = new boolean[open.size()];
        for (int i = 0; i < open.size(); i++) {
            if (used[i]) continue;
            used[i] = true;
            List<double[]> chain = new ArrayList<>(open.get(i));
            for (int side = 0; side < 2; side++) {
                while (true) {
                    double[] tip = last(chain);
                    int found = -1;
                    for (long k : neighbours(tip)) {
                        for (int j : ends.getOrDefault(k, List.of())) {
                            if (!used[j] && (near(open.get(j).get(0), tip) || near(last(open.get(j)), tip))) {
                                found = j;
                                break;
                            }
                        }
                        if (found >= 0) break;
                    }
                    if (found < 0) break;
                    used[found] = true;
                    List<double[]> nx = open.get(found);
                    if (!near(nx.get(0), tip)) nx = reversed(nx);
                    chain.addAll(nx.subList(1, nx.size()));
                }
                chain = reversed(chain);
            }
            boolean closed = chain.size() > 3 && near(chain.get(0), last(chain));
            if (closed) chain = chain.subList(0, chain.size() - 1);
            double[] xy = new double[chain.size() * 2];
            for (int k = 0; k < chain.size(); k++) {
                xy[2 * k] = chain.get(k)[0];
                xy[2 * k + 1] = chain.get(k)[1];
            }
            out.add(new Ornament.Stroke(xy, closed));
        }
        return out;
    }

    private static long key(double[] p) {
        long gx = Math.round(p[0] / (JOIN * 4)), gy = Math.round(p[1] / (JOIN * 4));
        return gx * 1_000_003L + gy;
    }

    private static long[] neighbours(double[] p) {
        long gx = Math.round(p[0] / (JOIN * 4)), gy = Math.round(p[1] / (JOIN * 4));
        long[] k = new long[9];
        int n = 0;
        for (long dx = -1; dx <= 1; dx++) for (long dy = -1; dy <= 1; dy++) k[n++] = (gx + dx) * 1_000_003L + gy + dy;
        return k;
    }

    private static double[] last(List<double[]> p) {
        return p.get(p.size() - 1);
    }

    private static boolean near(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) <= JOIN && Math.abs(a[1] - b[1]) <= JOIN;
    }

    private static List<double[]> reversed(List<double[]> p) {
        List<double[]> r = new ArrayList<>(p);
        java.util.Collections.reverse(r);
        return r;
    }

}
