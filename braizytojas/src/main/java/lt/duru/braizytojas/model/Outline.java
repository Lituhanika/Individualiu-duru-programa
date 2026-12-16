package lt.duru.braizytojas.model;

import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntToDoubleFunction;

/**
 * Uždaras durų kontūras iš tiesių ir lankinių kraštinių (mm, y aukštyn). Viršūnės eina prieš laikrodžio
 * rodyklę: 0 – apatinis kairysis kampas, 1 – apatinis dešinysis, 2 – dešiniojo šono viršus, …, paskutinė –
 * kairiojo šono viršus. Taigi kraštinė 0 – apačia (slenkstis), 1 – dešinysis šonas, paskutinė – kairysis.
 *
 * <p>Kraštinės lenkimas nurodomas {@code bulge} (kaip DXF): tan(lanko kampo / 4), teigiamas – lankas
 * prieš laikrodžio rodyklę, t. y. išgaubtas į išorę. Lanko pakilimas virš stygos = bulge · styga / 2.
 */
public final class Outline {
    /** Viršūnė ir iš jos išeinančios kraštinės lenkimas. */
    public record Vertex(double x, double y, double bulge) {
        public Vertex at(double nx, double ny) {
            return new Vertex(nx, ny, bulge);
        }

        public Vertex withBulge(double b) {
            return new Vertex(x, y, b);
        }
    }

    /** Viena kraštinė nuo (x1, y1) iki (x2, y2). */
    public record Seg(double x1, double y1, double x2, double y2, double bulge) {
        public boolean arc() {
            return Math.abs(bulge) > 1e-9;
        }

        public double chord() {
            return Math.hypot(x2 - x1, y2 - y1);
        }

        /** Lanko kampas radianais su ženklu (+ prieš laikrodžio rodyklę). */
        public double sweep() {
            return 4 * Math.atan(bulge);
        }

        public double radius() {
            return arc() ? chord() * (1 + bulge * bulge) / (4 * Math.abs(bulge)) : Double.POSITIVE_INFINITY;
        }

        /** Lanko pakilimas virš stygos (su ženklu). */
        public double rise() {
            return bulge * chord() / 2;
        }

        public double cx() {
            double c = chord();
            return (x1 + x2) / 2 - (y2 - y1) / c * c / 2 * (1 - bulge * bulge) / (2 * bulge);
        }

        public double cy() {
            double c = chord();
            return (y1 + y2) / 2 + (x2 - x1) / c * c / 2 * (1 - bulge * bulge) / (2 * bulge);
        }

        public double length() {
            return arc() ? radius() * Math.abs(sweep()) : chord();
        }

        public boolean vertical() {
            return !arc() && Math.abs(x2 - x1) < 1e-6;
        }

        public boolean horizontal() {
            return !arc() && Math.abs(y2 - y1) < 1e-6;
        }

        /** Taškas kraštinėje, t ∈ [0, 1]. */
        public double[] point(double t) {
            if (!arc()) return new double[] {x1 + (x2 - x1) * t, y1 + (y2 - y1) * t};
            double a = Math.atan2(y1 - cy(), x1 - cx()) + sweep() * t;
            return new double[] {cx() + radius() * Math.cos(a), cy() + radius() * Math.sin(a)};
        }

        /** Ar lanko apskritimo taškas yra pačiame lanke (tarp jo galų). */
        boolean onSweep(double px, double py) {
            double a = Math.atan2(py - cy(), px - cx()) - Math.atan2(y1 - cy(), x1 - cx());
            double turn = 2 * Math.PI, along = ((a * Math.signum(bulge)) % turn + turn) % turn;
            return along <= Math.abs(sweep()) + 1e-9 || along >= turn - 1e-9;
        }

        /** Krypties vektorius taške t (vienetinis). */
        public double[] tangent(double t) {
            if (!arc()) {
                double c = chord();
                return new double[] {(x2 - x1) / c, (y2 - y1) / c};
            }
            double a = Math.atan2(y1 - cy(), x1 - cx()) + sweep() * t;
            double s = Math.signum(bulge);
            return new double[] {-Math.sin(a) * s, Math.cos(a) * s};
        }

        /** Lanko kampai laipsniais prieš laikrodžio rodyklę: {pradžia, pabaiga} (CAD lankui). */
        public double[] ccwAngles() {
            double a1 = Math.toDegrees(Math.atan2(y1 - cy(), x1 - cx()));
            double a2 = Math.toDegrees(Math.atan2(y2 - cy(), x2 - cx()));
            return bulge > 0 ? new double[] {a1, a2} : new double[] {a2, a1};
        }

        /** Atstumas nuo taško iki kraštinės (apytiksliai lankui – iki suskaidytos linijos). */
        public double distance(double px, double py) {
            int n = arc() ? 24 : 1;
            double best = Double.MAX_VALUE;
            double[] a = point(0);
            for (int i = 1; i <= n; i++) {
                double[] b = point((double) i / n);
                best = Math.min(best, segDist(px, py, a[0], a[1], b[0], b[1]));
                a = b;
            }
            return best;
        }
    }

    private final List<Vertex> v;

    public Outline(List<Vertex> vertices) {
        if (vertices.size() < 3) throw new IllegalArgumentException("Kontūrui reikia bent 3 viršūnių");
        v = List.copyOf(vertices);
    }

    /** Stačiakampis nuo (0, 0). */
    public static Outline rect(double w, double h) {
        return new Outline(List.of(new Vertex(0, 0, 0), new Vertex(w, 0, 0), new Vertex(w, h, 0), new Vertex(0, h, 0)));
    }

    /** Stačiakampis su apskritimo lanku viršuje; {@code h} – bendras aukštis iki viršūnės. */
    public static Outline arch(double w, double h, double rise) {
        double side = h - rise;
        return new Outline(List.of(new Vertex(0, 0, 0), new Vertex(w, 0, 0), new Vertex(w, side, 2 * rise / w),
                new Vertex(0, side, 0)));
    }

    public List<Vertex> vertices() {
        return v;
    }

    public int size() {
        return v.size();
    }

    public Vertex vertex(int i) {
        return v.get(Math.floorMod(i, v.size()));
    }

    public Seg seg(int i) {
        Vertex a = vertex(i), b = vertex(i + 1);
        return new Seg(a.x, a.y, b.x, b.y, a.bulge);
    }

    public List<Seg> segs() {
        List<Seg> out = new ArrayList<>();
        for (int i = 0; i < v.size(); i++) out.add(seg(i));
        return out;
    }

    /** Ar tai paprastas stačiakampis (4 tiesios kraštinės, ašiai lygiagrečios). */
    public boolean isRect() {
        if (v.size() != 4) return false;
        for (int i = 0; i < 4; i++) {
            Seg s = seg(i);
            if (!(s.vertical() || s.horizontal())) return false;
        }
        return true;
    }

    /** Ar kontūras tinka durims: apačia horizontali, šonai prie apačios vertikalūs ir yra ribose. */
    public String doorProblem() {
        Seg bottom = seg(0), right = seg(1), left = seg(size() - 1);
        if (!bottom.horizontal() || bottom.x2 <= bottom.x1) return "apačia turi būti tiesi ir horizontali";
        if (!right.vertical() || right.y2 <= right.y1) return "dešinysis šonas prie apačios turi būti vertikalus";
        if (!left.vertical() || left.y1 <= left.y2) return "kairysis šonas prie apačios turi būti vertikalus";
        double[] b = bounds();
        if (b[0] < bottom.x1 - 0.5 || b[2] > bottom.x2 + 0.5) return "kontūras negali būti platesnis už apačią";
        if (b[1] < bottom.y1 - 0.5) return "kontūras negali būti žemiau slenksčio";
        if (selfIntersects()) return "kraštinės kertasi";
        return null;
    }

    public Outline translated(double dx, double dy) {
        List<Vertex> out = new ArrayList<>();
        for (Vertex p : v) out.add(new Vertex(p.x + dx, p.y + dy, p.bulge));
        return new Outline(out);
    }

    /** Ištempimas (lankų kampai išlaikomi). */
    public Outline scaled(double sx, double sy) {
        List<Vertex> out = new ArrayList<>();
        for (Vertex p : v) out.add(new Vertex(p.x * sx, p.y * sy, p.bulge));
        return new Outline(out);
    }

    public Outline with(int i, Vertex nv) {
        List<Vertex> out = new ArrayList<>(v);
        out.set(Math.floorMod(i, v.size()), nv);
        return new Outline(out);
    }

    /** Įterpia viršūnę kraštinėje {@code i} taške t (lankas padalijamas į du to paties spindulio). */
    public Outline split(int i, double t) {
        Seg s = seg(i);
        double[] p = s.point(t);
        double b1 = 0, b2 = 0;
        if (s.arc()) {
            b1 = Math.tan(s.sweep() * t / 4);
            b2 = Math.tan(s.sweep() * (1 - t) / 4);
        }
        List<Vertex> out = new ArrayList<>(v);
        out.set(i, vertex(i).withBulge(b1));
        out.add(i + 1, new Vertex(p[0], p[1], b2));
        return new Outline(out);
    }

    /**
     * Kontūro dalis tarp vertikalių tiesių {@code x0} ir {@code x1} (pvz. dvivėrių durų varčia po bendra arka):
     * kraštinės, kertančios tieses, padalijamos (lankai – į to paties spindulio lankus), pjūvio vietos – tiesios
     * vertikalios kraštinės. Tinka kontūrams, kuriuos kiekviena vertikali tiesė kerta ne daugiau kaip dviejuose taškuose
     * (durų angos). Pirmoji viršūnė – apatinis kairysis kampas.
     */
    public Outline clipX(double x0, double x1) {
        double eps = 1e-6;
        Outline o = splitAtX(x0).splitAtX(x1);
        int n = o.size();
        List<Vertex> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Vertex a = o.vertex(i), b = o.vertex(i + 1);
            if (a.x < x0 - eps || a.x > x1 + eps) continue;
            double mx = o.seg(i).point(0.5)[0];
            boolean inside = b.x >= x0 - eps && b.x <= x1 + eps && mx >= x0 - eps && mx <= x1 + eps;
            Vertex k = inside ? a : a.withBulge(0);
            if (!out.isEmpty() && Math.hypot(out.get(out.size() - 1).x - k.x, out.get(out.size() - 1).y - k.y) < 1e-6) {
                out.set(out.size() - 1, k);
                continue;
            }
            out.add(k);
        }
        if (out.size() > 1 && Math.hypot(out.get(0).x - out.get(out.size() - 1).x, out.get(0).y - out.get(out.size() - 1).y) < 1e-6) {
            out.remove(out.size() - 1);
        }
        // Pradžia – apatinis kairysis kampas
        int start = 0;
        for (int i = 1; i < out.size(); i++) {
            Vertex c = out.get(i), s0 = out.get(start);
            if (c.y < s0.y - 1e-6 || Math.abs(c.y - s0.y) < 1e-6 && c.x < s0.x) start = i;
        }
        List<Vertex> r = new ArrayList<>();
        for (int i = 0; i < out.size(); i++) r.add(out.get((start + i) % out.size()));
        return new Outline(r);
    }

    /** Padalija kraštines, kertančias vertikalią tiesę {@code x} (viršūnė įterpiama kirtimo taške). */
    private Outline splitAtX(double x) {
        Outline o = this;
        for (int i = 0; i < o.size(); i++) {
            Seg s = o.seg(i);
            double ax = s.x1() - x, bx = s.x2() - x;
            if (Math.abs(ax) < 1e-6 || Math.abs(bx) < 1e-6 || ax * bx > 0) continue;
            // Kirtimo vieta – dalijant pusiau (kraštinės x kinta monotoniškai)
            double lo = 0, hi = 1;
            for (int k = 0; k < 60; k++) {
                double m = (lo + hi) / 2;
                if ((s.point(m)[0] - x) * ax > 0) lo = m;
                else hi = m;
            }
            double t = (lo + hi) / 2;
            double[] p = s.point(t);
            o = o.split(i, t);
            // Tiksli x (dalijimo paklaida)
            Vertex nv = o.vertex(i + 1);
            o = o.with(i + 1, new Vertex(x, p[1], nv.bulge()));
            i++;
        }
        return o;
    }

    /** Pašalina viršūnę (gretimos kraštinės sujungiamos į tiesią). */
    public Outline remove(int i) {
        List<Vertex> out = new ArrayList<>(v);
        out.remove(Math.floorMod(i, v.size()));
        int prev = Math.floorMod(i - 1, out.size());
        out.set(prev, out.get(prev).withBulge(0));
        return new Outline(out);
    }

    /** Ribos {minX, minY, maxX, maxY}. */
    public double[] bounds() {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Seg s : segs()) {
            List<double[]> pts = new ArrayList<>();
            pts.add(new double[] {s.x1(), s.y1()});
            if (s.arc()) {
                // Lanko kraštutiniai taškai ties 0°, 90°, 180°, 270°, jei jie lanko ribose
                double a0 = Math.atan2(s.y1() - s.cy(), s.x1() - s.cx()), sw = s.sweep();
                for (int q = 0; q < 4; q++) {
                    double a = q * Math.PI / 2;
                    double rel = sw > 0 ? norm(a - a0) : norm(a0 - a);
                    if (rel < Math.abs(sw)) pts.add(new double[] {s.cx() + s.radius() * Math.cos(a), s.cy() + s.radius() * Math.sin(a)});
                }
            }
            for (double[] p : pts) {
                b[0] = Math.min(b[0], p[0]);
                b[1] = Math.min(b[1], p[1]);
                b[2] = Math.max(b[2], p[0]);
                b[3] = Math.max(b[3], p[1]);
            }
        }
        return b;
    }

    public double width() {
        double[] b = bounds();
        return b[2] - b[0];
    }

    public double height() {
        double[] b = bounds();
        return b[3] - b[1];
    }

    /** Ar viršūnės išdėstytos prieš laikrodžio rodyklę (teigiamas plotas). */
    public boolean ccw() {
        List<double[]> pts = flatten(1);
        double a = 0;
        for (int i = 0; i < pts.size(); i++) {
            double[] p = pts.get(i), q = pts.get((i + 1) % pts.size());
            a += p[0] * q[1] - q[0] * p[1];
        }
        return a >= 0;
    }

    /** Tas pats kontūras priešinga kryptimi (lankai išlaiko formą). */
    public Outline reversed() {
        int n = v.size();
        List<Vertex> out = new ArrayList<>();
        for (int j = 0; j < n; j++) {
            Vertex p = v.get(n - 1 - j);
            out.add(new Vertex(p.x, p.y, -v.get(Math.floorMod(n - 2 - j, n)).bulge));
        }
        return new Outline(out);
    }

    /** Plotas, mm². */
    public double area() {
        return Math.abs(signedArea());
    }

    /** Ploto centras {x, y} – trikampio ar nuožulnaus kontūro vidurys pagal plotą, ne pagal gabaritus. */
    public double[] centroid() {
        List<double[]> pts = flatten(1);
        double x0 = pts.get(0)[0], y0 = pts.get(0)[1], a = 0, x = 0, y = 0;
        for (int i = 0; i < pts.size(); i++) {
            double[] p = pts.get(i), q = pts.get((i + 1) % pts.size());
            double px = p[0] - x0, py = p[1] - y0, qx = q[0] - x0, qy = q[1] - y0, c = px * qy - qx * py;
            a += c;
            x += (px + qx) * c;
            y += (py + qy) * c;
        }
        return new double[] {x0 + x / (3 * a), y0 + y / (3 * a)};
    }

    private double signedArea() {
        List<double[]> pts = flatten(1);
        double a = 0;
        for (int i = 0; i < pts.size(); i++) {
            double[] p = pts.get(i), q = pts.get((i + 1) % pts.size());
            a += p[0] * q[1] - q[0] * p[1];
        }
        return a / 2;
    }

    public double perimeter() {
        double l = 0;
        for (Seg s : segs()) l += s.length();
        return l;
    }

    /** Kontūro taškai (lankai suskaidyti kas {@code stepDeg} laipsnių). */
    public List<double[]> flatten(double stepDeg) {
        List<double[]> out = new ArrayList<>();
        for (Seg s : segs()) {
            int n = s.arc() ? Math.max(4, (int) Math.ceil(Math.toDegrees(Math.abs(s.sweep())) / stepDeg)) : 1;
            for (int k = 0; k < n; k++) out.add(s.point((double) k / n));
        }
        return out;
    }

    /** AWT kontūras modelio koordinatėmis (y aukštyn). */
    public Path2D.Double path() {
        Path2D.Double p = new Path2D.Double();
        boolean first = true;
        for (double[] q : flatten(1.5)) {
            if (first) p.moveTo(q[0], q[1]);
            else p.lineTo(q[0], q[1]);
            first = false;
        }
        p.closePath();
        return p;
    }

    /**
     * Kontūro {min, max} išilgai linijos: {@code horizontal} – linija y = {@code at} (grąžinami x), kitaip x = {@code at}
     * (grąžinami y). Skaičiuojama tiksliai pagal kraštines ir lankus; {@code null}, jei linija kontūro nekerta.
     */
    public double[] span(double at, boolean horizontal) {
        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        for (Seg s : segs()) {
            // a – skersai linijos, b – išilgai jos
            double a1 = horizontal ? s.y1() : s.x1(), a2 = horizontal ? s.y2() : s.x2();
            double b1 = horizontal ? s.x1() : s.y1(), b2 = horizontal ? s.x2() : s.y2();
            double[] hits;
            if (s.arc()) {
                double da = at - (horizontal ? s.cy() : s.cx()), r = s.radius();
                if (Math.abs(da) > r) continue;
                double half = Math.sqrt(r * r - da * da), c = horizontal ? s.cx() : s.cy();
                hits = new double[] {c - half, c + half};
                for (int i = 0; i < 2; i++) {
                    if (!(horizontal ? s.onSweep(hits[i], at) : s.onSweep(at, hits[i]))) hits[i] = Double.NaN;
                }
            } else if (Math.abs(a1 - at) < 1e-9 && Math.abs(a2 - at) < 1e-9) {
                hits = new double[] {b1, b2};
            } else if (at < Math.min(a1, a2) || at > Math.max(a1, a2)) {
                continue;
            } else {
                hits = new double[] {b1 + (b2 - b1) * (at - a1) / (a2 - a1)};
            }
            for (double v : hits) {
                if (Double.isNaN(v)) continue;
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
        }
        return hi - lo > 1e-6 ? new double[] {lo, hi} : null;
    }

    public boolean contains(double x, double y) {
        return path().contains(x, y);
    }

    /** Ar nesusikertančios kraštinės kertasi (tikrinama suskaidžius lankus). */
    public boolean selfIntersects() {
        List<double[]> pts = new ArrayList<>();
        List<Integer> owner = new ArrayList<>();
        List<Seg> ss = segs();
        for (int i = 0; i < ss.size(); i++) {
            Seg s = ss.get(i);
            int n = s.arc() ? Math.max(4, (int) Math.ceil(Math.toDegrees(Math.abs(s.sweep())) / 4)) : 1;
            for (int k = 0; k < n; k++) {
                pts.add(s.point((double) k / n));
                owner.add(i);
            }
        }
        int m = pts.size();
        for (int i = 0; i < m; i++) {
            double[] a = pts.get(i), b = pts.get((i + 1) % m);
            for (int j = i + 2; j < m; j++) {
                if (i == 0 && j == m - 1) continue;
                double[] c = pts.get(j), d = pts.get((j + 1) % m);
                if (properCross(a, b, c, d)) return true;
            }
        }
        return false;
    }

    // ---------- Lygiagretus poslinkis ----------

    /**
     * Lygiagretus kontūras: kraštinė {@code i} pastumiama į vidų per {@code dist(i)} (neigiamas – į išorę).
     * Kampai sujungiami gretimų kraštinių (tiesių ar apskritimų) susikirtimo tašku.
     */
    public Outline offset(IntToDoubleFunction dist) {
        int n = v.size();
        Curve[] c = new Curve[n];
        for (int i = 0; i < n; i++) c[i] = Curve.of(seg(i), dist.applyAsDouble(i));
        double[][] joins = new double[n][];
        for (int k = 0; k < n; k++) {
            Curve a = c[Math.floorMod(k - 1, n)], b = c[k];
            Seg sa = seg(k - 1), sb = seg(k);
            // Atskaitos taškas – viršūnė, pastumta abiejų kraštinių normalėmis
            double[] ta = sa.tangent(1), tb = sb.tangent(0);
            double da = dist.applyAsDouble(Math.floorMod(k - 1, n)), db = dist.applyAsDouble(k);
            Vertex p = vertex(k);
            double[] ref = {p.x - (ta[1] * da + tb[1] * db) / 2, p.y + (ta[0] * da + tb[0] * db) / 2};
            joins[k] = a.intersect(b, ref);
        }
        List<Vertex> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double[] p = joins[i], q = joins[(i + 1) % n];
            out.add(new Vertex(p[0], p[1], c[i].bulge(p, q)));
        }
        return new Outline(out);
    }

    /** Vienodas poslinkis visoms kraštinėms, išskyrus apačią ({@code bottom}). */
    public Outline offset(double sides, double bottom) {
        return offset(i -> i == 0 ? bottom : sides);
    }

    /** Pastumtos kraštinės kreivė: tiesė arba apskritimas. */
    private record Curve(boolean circle, double px, double py, double ux, double uy, double cx, double cy, double r,
                         double dir) {
        static Curve of(Seg s, double d) {
            if (s.arc()) {
                double r = s.radius() - Math.signum(s.bulge()) * d;
                return new Curve(true, 0, 0, 0, 0, s.cx(), s.cy(), Math.max(r, 1e-6), Math.signum(s.bulge()));
            }
            double c = s.chord();
            double ux = (s.x2() - s.x1()) / c, uy = (s.y2() - s.y1()) / c;
            // Į vidų – kairėn nuo krypties (kontūras prieš laikrodžio rodyklę)
            return new Curve(false, s.x1() - uy * d, s.y1() + ux * d, ux, uy, 0, 0, 0, 0);
        }

        /** Lenkimas tarp dviejų šios kreivės taškų. */
        double bulge(double[] p, double[] q) {
            if (!circle) return 0;
            double a1 = Math.atan2(p[1] - cy, p[0] - cx), a2 = Math.atan2(q[1] - cy, q[0] - cx);
            double sw = dir > 0 ? norm(a2 - a1) : -norm(a1 - a2);
            if (Math.abs(sw) > 2 * Math.PI - 1e-6) sw = 0;
            return Math.tan(sw / 4);
        }

        /** Susikirtimo taškas, artimiausias {@code ref}; nesikertant – {@code ref} projekcija. */
        double[] intersect(Curve o, double[] ref) {
            List<double[]> pts = new ArrayList<>();
            if (!circle && !o.circle) {
                double den = ux * o.uy - uy * o.ux;
                if (Math.abs(den) > 1e-9) {
                    double t = ((o.px - px) * o.uy - (o.py - py) * o.ux) / den;
                    pts.add(new double[] {px + ux * t, py + uy * t});
                }
            } else if (circle && o.circle) {
                circleCircle(cx, cy, r, o.cx, o.cy, o.r, pts);
            } else {
                Curve l = circle ? o : this, k = circle ? this : o;
                lineCircle(l, k, pts);
            }
            if (pts.isEmpty()) return project(ref);
            double[] best = pts.get(0);
            for (double[] p : pts) if (dist2(p, ref) < dist2(best, ref)) best = p;
            return best;
        }

        double[] project(double[] q) {
            if (circle) {
                double a = Math.atan2(q[1] - cy, q[0] - cx);
                return new double[] {cx + r * Math.cos(a), cy + r * Math.sin(a)};
            }
            double t = (q[0] - px) * ux + (q[1] - py) * uy;
            return new double[] {px + ux * t, py + uy * t};
        }

        private static void lineCircle(Curve l, Curve k, List<double[]> out) {
            double fx = l.px - k.cx, fy = l.py - k.cy;
            double b = fx * l.ux + fy * l.uy;
            double c = fx * fx + fy * fy - k.r * k.r;
            double disc = b * b - c;
            if (disc < 0 && disc > -1e-6 * k.r * k.r) disc = 0; // liestinė
            if (disc < 0) return;
            double sq = Math.sqrt(disc);
            for (double t : new double[] {-b - sq, -b + sq}) out.add(new double[] {l.px + l.ux * t, l.py + l.uy * t});
        }

        private static void circleCircle(double x0, double y0, double r0, double x1, double y1, double r1, List<double[]> out) {
            double dx = x1 - x0, dy = y1 - y0, d = Math.hypot(dx, dy);
            if (d < 1e-9) return;
            double a = (r0 * r0 - r1 * r1 + d * d) / (2 * d);
            double h2 = r0 * r0 - a * a;
            if (h2 < 0 && h2 > -1e-6 * r0 * r0) h2 = 0;
            if (h2 < 0) return;
            double h = Math.sqrt(h2);
            double mx = x0 + a * dx / d, my = y0 + a * dy / d;
            out.add(new double[] {mx + h * dy / d, my - h * dx / d});
            out.add(new double[] {mx - h * dy / d, my + h * dx / d});
        }
    }

    private static double norm(double a) {
        double t = a % (2 * Math.PI);
        return t <= 1e-12 ? t + 2 * Math.PI : t;
    }

    private static double dist2(double[] a, double[] b) {
        return (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]);
    }

    static double segDist(double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay, l2 = dx * dx + dy * dy;
        double t = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / l2));
        return Math.hypot(px - ax - t * dx, py - ay - t * dy);
    }

    private static boolean properCross(double[] a, double[] b, double[] c, double[] d) {
        double d1 = cross(c, d, a), d2 = cross(c, d, b), d3 = cross(a, b, c), d4 = cross(a, b, d);
        double eps = 1e-7;
        return ((d1 > eps && d2 < -eps) || (d1 < -eps && d2 > eps)) && ((d3 > eps && d4 < -eps) || (d3 < -eps && d4 > eps));
    }

    private static double cross(double[] o, double[] a, double[] b) {
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
    }

    // ---------- Įrašas faile ----------

    /** "x,y,bulge x,y,bulge …" */
    public String encode() {
        StringBuilder b = new StringBuilder();
        for (Vertex p : v) {
            if (b.length() > 0) b.append(' ');
            b.append(num(p.x)).append(',').append(num(p.y)).append(',').append(String.format(Locale.ROOT, "%.6f", p.bulge)
                    .replaceAll("0+$", "").replaceAll("\\.$", ""));
        }
        return b.toString();
    }

    public static Outline decode(String s) {
        List<Vertex> out = new ArrayList<>();
        for (String part : s.trim().split("\\s+")) {
            String[] f = part.split(",");
            if (f.length != 3) throw new IllegalArgumentException("Bloga kontūro viršūnė: " + part);
            out.add(new Vertex(Double.parseDouble(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2])));
        }
        return new Outline(out);
    }

    private static String num(double d) {
        String s = String.format(Locale.ROOT, "%.2f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
        return s.equals("-0") ? "0" : s;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Outline other && other.v.equals(v);
    }

    @Override
    public int hashCode() {
        return v.hashCode();
    }

    @Override
    public String toString() {
        return "Outline[" + encode() + "]";
    }
}
