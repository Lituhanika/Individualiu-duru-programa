package lt.duru.braizytojas.model;

import java.util.ArrayList;
import java.util.List;

import lt.duru.braizytojas.model.Options.ArchJoint;
import lt.duru.braizytojas.model.Options.Architraves;

/**
 * Durų su langais apvadai (vienoje pusėje). Durys ir kiekvienas langas turi savo apvadus išoriniame krašte
 * ({@link DoorGeometry#ARCH_ON_FRAME} ant staktos, likusi dalis – ant sienos). Kur dvi staktos susiglaudžia
 * (siūlė), dedamas vienas apvadas, centruotas per siūlę (po pusę pločio ant abiejų staktų).
 * <p>
 * Sandūros: išoriniuose kampuose – pagal durų apvadų sujungimą (45° arba 90°); kitur horizontalus apvadas eina
 * per sandūrą, o vertikalus baigiasi ties juo; jei per sandūrą ištisai eina vertikalus siūlės apvadas –
 * atvirkščiai; du vienas priešais kitą einantys horizontalūs apvadai sueina sandūros ašyje.
 * Kol kas tik stačiakampėms durims; arkinių langų viršus – lenkta detalė.
 */
public final class Trim {
    /** Viena apvado detalė: kontūras (vienos pusės vaizdas), ilgis ir galų pjūviai. */
    public record Piece(Outline shape, String name, double length, String ends, boolean vertical) {
    }

    private record Unit(String name, double x0, double y0, double x1, double y1, double e, WindowUnit win) {
        boolean arched() {
            return win != null && win.rise() > EPS;
        }
    }

    /** Galo tipai. */
    private static final int FIXED = 0, JUNCTION = 1, MITER = 2, ARCH = 3;

    /**
     * Juosta: ašis [{@code a}, {@code b}] (vertikaliai – y, horizontaliai – x), skersai [{@code p0}, {@code p1}].
     * Įstrižam galui {@code ai/ao} ({@code bi/bo}) – vidinio ir išorinio krašto ašies koordinatės.
     */
    private static final class Strip {
        final boolean vertical, seam;
        final String name;
        final Unit unit;
        final double p0, p1, inner; // inner – vidinio krašto skersinė koordinatė (išoriniams apvadams)
        double a, b, ai, ao, bi, bo;
        int ta, tb;

        Strip(boolean vertical, boolean seam, String name, Unit unit, double p0, double p1, double inner) {
            this.vertical = vertical;
            this.seam = seam;
            this.name = name;
            this.unit = unit;
            this.p0 = Math.min(p0, p1);
            this.p1 = Math.max(p0, p1);
            this.inner = inner;
        }
    }

    private static final double EPS = 0.5;

    private Trim() {
    }

    /** Ar apvadai skaičiuojami šia (bendra durims ir langams) taisykle. */
    public static boolean active(DoorSpec s) {
        return !s.windows().isEmpty() && s.architraves() != Architraves.NONE && !DoorGeometry.of(s).shaped();
    }

    /** Apvado plotis ant staktos (išorinėje pusėje), mm: ne daugiau nei staktos profilis. */
    static double onFrame(double profile) {
        return Math.min(profile, DoorGeometry.ARCH_ON_FRAME);
    }

    public static List<Piece> pieces(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Unit> units = new ArrayList<>();
        units.add(new Unit("durys", 0, 0, g.frameW(), g.frameH(), onFrame(g.profile()), null));
        for (int i = 0; i < s.windows().size(); i++) {
            WindowUnit u = s.windows().get(i);
            double[] b = u.bounds();
            units.add(new Unit("L" + (i + 1), b[0], b[1], b[2], b[3], onFrame(u.profile()), u));
        }
        return new Builder(units, s.get(Param.ARCH_W), s.jointA() == ArchJoint.MITER_45).build();
    }

    private static final class Builder {
        final List<Unit> units;
        final double aw;
        final boolean miter;
        final List<Strip> strips = new ArrayList<>();
        final List<Piece> arcs = new ArrayList<>();

        Builder(List<Unit> units, double aw, boolean miter) {
            this.units = units;
            this.aw = aw;
            this.miter = miter;
        }

        List<Piece> build() {
            seams();
            for (Unit u : units) {
                for (char side : new char[] {'L', 'R', 'T', 'B'}) {
                    if (side == 'B' && u.y0 < EPS) continue; // prie grindų apvado nėra
                    if (side == 'T' && u.arched()) {
                        arcTop(u);
                        continue;
                    }
                    for (double[] iv : free(u, side)) perimeter(u, side, iv[0], iv[1]);
                }
            }
            // Pirma horizontalūs, paskui vertikalūs galai sandūrose
            for (Strip st : strips) if (!st.vertical) resolveH(st);
            for (Strip st : strips) if (st.vertical) resolveV(st);
            List<Piece> out = new ArrayList<>();
            for (Strip st : strips) out.add(piece(st));
            out.addAll(arcs);
            return out;
        }

        /** Siūlės (pagal dešinįjį ir viršutinį kraštus), sujungtos išilgai. */
        private void seams() {
            List<double[]> v = new ArrayList<>(), h = new ArrayList<>(); // {c, a, b}
            for (Unit u : units) {
                for (double[] iv : shared(u, 'R')) merge(v, u.x1, iv[0], iv[1]);
                for (double[] iv : shared(u, 'T')) merge(h, u.y1, iv[0], iv[1]);
            }
            for (double[] sm : v) {
                Strip st = new Strip(true, true, "Apvadas siūlėje vertikalus", null, sm[0] - aw / 2, sm[0] + aw / 2, sm[0]);
                st.a = sm[1];
                st.b = sm[2];
                st.ta = sm[1] < EPS ? FIXED : JUNCTION;
                st.tb = JUNCTION;
                strips.add(st);
            }
            for (double[] sm : h) {
                Strip st = new Strip(false, true, "Apvadas siūlėje horizontalus", null, sm[0] - aw / 2, sm[0] + aw / 2, sm[0]);
                st.a = sm[1];
                st.b = sm[2];
                st.ta = st.tb = JUNCTION;
                strips.add(st);
            }
        }

        private static void merge(List<double[]> list, double c, double a, double b) {
            for (double[] o : list) {
                if (Math.abs(o[0] - c) < EPS && a <= o[2] + EPS && b >= o[1] - EPS) {
                    o[1] = Math.min(o[1], a);
                    o[2] = Math.max(o[2], b);
                    return;
                }
            }
            list.add(new double[] {c, a, b});
        }

        /** Krašto intervalai, kuriuose prie jo glaudžiasi kitas gaminio elementas. */
        private List<double[]> shared(Unit u, char side) {
            List<double[]> r = new ArrayList<>();
            for (Unit v : units) {
                if (v == u) continue;
                double lo, hi;
                switch (side) {
                    case 'R' -> {
                        if (Math.abs(v.x0 - u.x1) > EPS) continue;
                        lo = Math.max(u.y0, v.y0);
                        hi = Math.min(u.y1, v.y1);
                    }
                    case 'L' -> {
                        if (Math.abs(v.x1 - u.x0) > EPS) continue;
                        lo = Math.max(u.y0, v.y0);
                        hi = Math.min(u.y1, v.y1);
                    }
                    case 'T' -> {
                        if (Math.abs(v.y0 - u.y1) > EPS) continue;
                        lo = Math.max(u.x0, v.x0);
                        hi = Math.min(u.x1, v.x1);
                    }
                    default -> {
                        if (Math.abs(v.y1 - u.y0) > EPS) continue;
                        lo = Math.max(u.x0, v.x0);
                        hi = Math.min(u.x1, v.x1);
                    }
                }
                if (hi - lo > EPS) r.add(new double[] {lo, hi});
            }
            r.sort((p, q) -> Double.compare(p[0], q[0]));
            return r;
        }

        private List<double[]> free(Unit u, char side) {
            boolean vert = side == 'L' || side == 'R';
            double lo = vert ? u.y0 : u.x0, hi = vert ? u.y1 : u.x1;
            List<double[]> r = new ArrayList<>();
            double at = lo;
            for (double[] iv : shared(u, side)) {
                if (iv[0] - at > EPS) r.add(new double[] {at, iv[0]});
                at = Math.max(at, iv[1]);
            }
            if (hi - at > EPS) r.add(new double[] {at, hi});
            return r;
        }

        /** Ar gretimo krašto {@code side} pradžia ties kampu ({@code along}, žiūrint {@code inward} kryptimi) – siūlė. */
        private boolean seamAt(Unit u, char side, double along, double inward) {
            double p = along + inward;
            for (double[] iv : shared(u, side)) {
                if (p > iv[0] && p < iv[1]) return true;
            }
            return false;
        }

        private void perimeter(Unit u, char side, double a, double b) {
            boolean vert = side == 'L' || side == 'R';
            double edge = switch (side) {
                case 'L' -> u.x0;
                case 'R' -> u.x1;
                case 'T' -> u.y1;
                default -> u.y0;
            };
            double out = side == 'L' || side == 'B' ? -1 : 1;
            double in = edge - out * u.e, o = in + out * aw;
            Strip st = new Strip(vert, false, "Apvadas " + (vert ? "vertikalus" : "horizontalus") + " (" + u.name + ")", u,
                    in, o, in);
            st.a = a;
            st.b = b;
            double lo = vert ? u.y0 : u.x0, hi = vert ? u.y1 : u.x1;
            endType(st, side, true, Math.abs(a - lo) < EPS);
            endType(st, side, false, Math.abs(b - hi) < EPS);
            strips.add(st);
        }

        /** Išorinio apvado galo tipas: grindys, įstrižas kampas, arka arba sandūra. */
        private void endType(Strip st, char side, boolean start, boolean atCorner) {
            Unit u = st.unit;
            boolean vert = st.vertical;
            double c = start ? st.a : st.b;
            int dir = start ? -1 : 1;
            int type = JUNCTION;
            double ci = c, co = c;
            if (atCorner) {
                char adj = vert ? (start ? 'B' : 'T') : (start ? 'L' : 'R');
                double along = vert ? (side == 'L' ? u.x0 : u.x1) : (side == 'B' ? u.y0 : u.y1);
                double inward = vert ? (side == 'L' ? 1 : -1) : (side == 'B' ? 1 : -1);
                if (adj == 'B' && u.y0 < EPS) {
                    type = FIXED;
                    ci = co = 0;
                } else if (adj == 'T' && u.arched()) {
                    type = ARCH;
                } else if (miter && !seamAt(u, adj, along, inward)) {
                    type = MITER;
                    ci = c - dir * u.e;
                    co = ci + dir * aw;
                }
            }
            if (start) {
                st.ta = type;
                st.ai = ci;
                st.ao = co;
            } else {
                st.tb = type;
                st.bi = ci;
                st.bo = co;
            }
        }

        /** Horizontalaus apvado galas sandūroje. */
        private void resolveH(Strip h) {
            for (int k = 0; k < 2; k++) {
                boolean start = k == 0;
                if ((start ? h.ta : h.tb) != JUNCTION) continue;
                double c = start ? h.a : h.b;
                List<Strip> vs = new ArrayList<>();
                boolean through = false;
                double near = start ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
                for (Strip v : strips) {
                    if (!v.vertical || c < v.p0 - EPS || c > v.p1 + EPS) continue;
                    if (v.a > h.p1 + EPS || v.b < h.p0 - EPS) continue;
                    vs.add(v);
                    if (v.seam && v.a < h.p0 - EPS && v.b > h.p1 + EPS) {
                        through = true;
                        near = start ? Math.max(near, v.p1) : Math.min(near, v.p0);
                    }
                }
                double to = c;
                if (through) {
                    to = near;
                } else if (!opposite(h, c, start)) {
                    for (Strip v : vs) to = start ? Math.min(to, v.p0) : Math.max(to, v.p1);
                }
                set(h, start, to);
            }
        }

        /** Ar sandūroje iš kitos pusės ateina kitas horizontalus apvadas. */
        private boolean opposite(Strip h, double c, boolean start) {
            for (Strip o : strips) {
                if (o == h || o.vertical || o.p0 > h.p1 - EPS || o.p1 < h.p0 + EPS) continue;
                double oc = start ? o.b : o.a;
                if (Math.abs(oc - c) < EPS && (start ? o.tb : o.ta) == JUNCTION) return true;
            }
            return false;
        }

        /** Vertikalaus apvado galas sandūroje – ties horizontaliu apvadu arba (be jo) sandūros ašyje. */
        private void resolveV(Strip v) {
            for (int k = 0; k < 2; k++) {
                boolean start = k == 0;
                if ((start ? v.ta : v.tb) != JUNCTION) continue;
                double c = start ? v.a : v.b;
                double to = start ? Double.POSITIVE_INFINITY : Double.NEGATIVE_INFINITY;
                boolean any = false;
                for (Strip h : strips) {
                    if (h.vertical || Math.min(h.a, h.b) > v.p1 - EPS || Math.max(h.a, h.b) < v.p0 + EPS) continue;
                    // Viršutinis galas – ties žemiau (arba ties sandūra) prasidedančiu horizontaliu apvadu; apatinis – atvirkščiai
                    if (start ? (h.p1 < c - EPS || h.p0 > c + aw) : (h.p0 > c + EPS || h.p1 < c - aw)) continue;
                    any = true;
                    to = start ? Math.min(to, h.p1) : Math.max(to, h.p0); // persidengia, bet be tarpų
                }
                set(v, start, any ? to : c);
            }
        }

        private static void set(Strip st, boolean start, double to) {
            if (start) {
                st.a = st.ai = st.ao = to;
            } else {
                st.b = st.bi = st.bo = to;
            }
        }

        private void arcTop(Unit u) {
            WindowUnit w = u.win;
            Outline inner = w.outline().offset(u.e, u.e), outer = w.outline().offset(u.e - aw, u.e - aw);
            // Arkos kontūro viršūnės: 2 – dešinė lanko pradžia, 3 – kairė
            Outline.Vertex o2 = outer.vertex(2), o3 = outer.vertex(3), i2 = inner.vertex(2), i3 = inner.vertex(3);
            Outline shape = new Outline(List.of(new Outline.Vertex(o2.x(), o2.y(), o2.bulge()), new Outline.Vertex(o3.x(), o3.y(), 0),
                    new Outline.Vertex(i3.x(), i3.y(), -i2.bulge()), new Outline.Vertex(i2.x(), i2.y(), 0)));
            arcs.add(new Piece(shape, "Apvadas lenktas (" + u.name + ")", Math.round(outer.seg(2).length()),
                    "išorinio lanko ilgis, spindulys " + Math.round(outer.seg(2).radius()), false));
        }

        private Piece piece(Strip st) {
            double[][] pts;
            double in = st.inner, out = st.seam ? st.p1 : (Math.abs(st.p0 - in) < 1e-6 ? st.p1 : st.p0);
            double lo = st.seam ? st.p0 : in;
            if (st.seam) {
                pts = new double[][] {{st.a, lo}, {st.b, lo}, {st.b, out}, {st.a, out}};
            } else {
                pts = new double[][] {{st.ao, out}, {st.ai, in}, {st.bi, in}, {st.bo, out}};
            }
            String ends = "galai " + endLabel(st.ta) + " / " + endLabel(st.tb);
            if (st.tb == ARCH) {
                // Arkinio lango šonas – iki lanko pradžios, įstrižai pagal kontūrą
                Unit u = st.unit;
                Outline inner = u.win.outline().offset(u.e, u.e), outer = u.win.outline().offset(u.e - aw, u.e - aw);
                boolean left = st.p1 <= u.x0 + u.e + EPS;
                Outline.Vertex vi = inner.vertex(left ? 3 : 2), vo = outer.vertex(left ? 3 : 2);
                double[][] xy = {{pts[0][1], pts[0][0]}, {pts[1][1], pts[1][0]}, {vi.x(), vi.y()}, {vo.x(), vo.y()}};
                double len = Math.max(Math.abs(xy[3][1] - xy[0][1]), Math.abs(xy[2][1] - xy[1][1]));
                return new Piece(poly(xy, false), st.name, len, ends, true);
            }
            double len = st.seam ? Math.abs(st.b - st.a)
                    : Math.max(Math.abs(st.bo - st.ao), Math.abs(st.bi - st.ai));
            return new Piece(poly(pts, st.vertical), st.name, len, ends, st.vertical);
        }

        private static String endLabel(int t) {
            return t == MITER ? "45°" : t == ARCH ? "pagal lanką" : "90°";
        }

        /** Taškai {ašis, skersai} → kontūras (vertikaliai sukeičiama į {x, y}). */
        private static Outline poly(double[][] pts, boolean swap) {
            List<Outline.Vertex> v = new ArrayList<>();
            for (double[] p : pts) v.add(swap ? new Outline.Vertex(p[1], p[0], 0) : new Outline.Vertex(p[0], p[1], 0));
            return new Outline(v);
        }
    }
}
