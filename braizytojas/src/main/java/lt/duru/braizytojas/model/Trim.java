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
 * Nestačiakampių langų kraštinės, kurios nėra lango ribų šonuose (lankai,
 * nuožulnios), – atskiros detalės lygiagrečiai kontūrui, sujungiamos įstrižai.
 */
public final class Trim {
    /** Viena apvado detalė: kontūras (vienos pusės vaizdas), ilgis ir galų pjūviai. */
    public record Piece(Outline shape, String name, double length, String ends, boolean vertical) {
    }

    private record Unit(String name, double x0, double y0, double x1, double y1, double e, Outline o) {
        /** Kraštinės {@code i} padėtis ribų šone ('L', 'R', 'T', 'B') arba 0 – ne šone. */
        char side(int i) {
            Outline.Seg s = o.seg(i);
            if (s.arc()) return 0;
            if (s.vertical() && Math.abs(s.x1() - x0) < EPS) return 'L';
            if (s.vertical() && Math.abs(s.x1() - x1) < EPS) return 'R';
            if (s.horizontal() && Math.abs(s.y1() - y0) < EPS) return 'B';
            if (s.horizontal() && Math.abs(s.y1() - y1) < EPS) return 'T';
            return 0;
        }

        /** Ribų šone gulinčių kraštinių intervalai {nuo, iki, kraštinės indeksas}. */
        List<double[]> edges(char side) {
            List<double[]> r = new ArrayList<>();
            for (int i = 0; i < o.size(); i++) {
                if (side(i) != side) continue;
                Outline.Seg s = o.seg(i);
                boolean vert = side == 'L' || side == 'R';
                double a = vert ? s.y1() : s.x1(), b = vert ? s.y2() : s.x2();
                r.add(new double[] {Math.min(a, b), Math.max(a, b), i});
            }
            r.sort((p, q) -> Double.compare(p[0], q[0]));
            return r;
        }
    }

    /** Galo tipai: CONTOUR – įstrižai pagal kontūrą (viršūnėje su lanku ar nuožulnia kraštine). */
    private static final int FIXED = 0, JUNCTION = 1, MITER = 2, CONTOUR = 3;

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
        /** CONTOUR galų viršūnės. */
        int va = -1, vb = -1;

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
        return !s.windows().isEmpty() && s.architraves() != Architraves.NONE;
    }

    /** Apvado plotis ant staktos (išorinėje pusėje), mm: ne daugiau nei staktos profilis. */
    static double onFrame(double profile) {
        return Math.min(profile, DoorGeometry.ARCH_ON_FRAME);
    }

    public static List<Piece> pieces(DoorSpec s) {
        DoorGeometry g = DoorGeometry.of(s);
        List<Unit> units = new ArrayList<>();
        units.add(new Unit("durys", 0, 0, g.frameW(), g.frameH(), onFrame(g.profile()),
                g.shaped() ? g.frameOutline() : Outline.rect(g.frameW(), g.frameH())));
        for (int i = 0; i < s.windows().size(); i++) {
            WindowUnit u = s.windows().get(i);
            double[] b = u.bounds();
            units.add(new Unit("L" + (i + 1), b[0], b[1], b[2], b[3], onFrame(u.profile()), u.outline()));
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
                    for (double[] e : u.edges(side)) {
                        for (double[] iv : free(u, side, e[0], e[1])) perimeter(u, side, iv[0], iv[1], e);
                    }
                }
                for (int i = 0; i < u.o.size(); i++) {
                    if (u.side(i) != 0) continue;
                    // Bendra su kitu elementu lenkta ar nuožulni kraštinė – vienas siūlės apvadas (pirmojo elemento)
                    Unit other = sharedCurve(u, i);
                    if (other == null) contourPiece(u, i);
                    else if (units.indexOf(u) < units.indexOf(other)) seamCurve(u, i);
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

        /** Krašto intervalai, kuriuose prie jo glaudžiasi kitas gaminio elementas (abiejų kraštinės ribų šonuose). */
        private List<double[]> shared(Unit u, char side) {
            List<double[]> r = new ArrayList<>();
            char opp = switch (side) {
                case 'R' -> 'L';
                case 'L' -> 'R';
                case 'T' -> 'B';
                default -> 'T';
            };
            for (Unit v : units) {
                if (v == u) continue;
                boolean match = switch (side) {
                    case 'R' -> Math.abs(v.x0 - u.x1) <= EPS;
                    case 'L' -> Math.abs(v.x1 - u.x0) <= EPS;
                    case 'T' -> Math.abs(v.y0 - u.y1) <= EPS;
                    default -> Math.abs(v.y1 - u.y0) <= EPS;
                };
                if (!match) continue;
                for (double[] eu : u.edges(side)) {
                    for (double[] ev : v.edges(opp)) {
                        double lo = Math.max(eu[0], ev[0]), hi = Math.min(eu[1], ev[1]);
                        if (hi - lo > EPS) r.add(new double[] {lo, hi});
                    }
                }
            }
            r.sort((p, q) -> Double.compare(p[0], q[0]));
            return r;
        }

        private List<double[]> free(Unit u, char side, double lo, double hi) {
            List<double[]> r = new ArrayList<>();
            double at = lo;
            for (double[] iv : shared(u, side)) {
                if (iv[1] < lo + EPS || iv[0] > hi - EPS) continue;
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

        private void perimeter(Unit u, char side, double a, double b, double[] seg) {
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
            // Kraštinės galų viršūnės ir gretimos kraštinės
            int i = (int) seg[2], n = u.o.size();
            Outline.Seg s = u.o.seg(i);
            boolean firstLow = (vert ? s.y1() : s.x1()) < (vert ? s.y2() : s.x2());
            int vLo = firstLow ? i : (i + 1) % n, vHi = firstLow ? (i + 1) % n : i;
            int adjLo = firstLow ? Math.floorMod(i - 1, n) : (i + 1) % n, adjHi = firstLow ? (i + 1) % n : Math.floorMod(i - 1, n);
            endType(st, side, true, Math.abs(a - seg[0]) < EPS, vLo, adjLo);
            endType(st, side, false, Math.abs(b - seg[1]) < EPS, vHi, adjHi);
            strips.add(st);
        }

        /** Kraštinė ne ribų šone (lankas, nuožulni): atskira detalė tarp lygiagrečių kontūrų, galai – įstrižai. */
        private void contourPiece(Unit u, int i) {
            int n = u.o.size(), j = (i + 1) % n;
            // Galas prie siūlės – ties siūlės apvado kraštu, prie grindų – ties grindimis; kitur – įstrižai
            int pa = Math.floorMod(i - 1, n), na = j;
            double ca = endCut(u, pa, i), cb = endCut(u, na, j);
            Outline inner = u.o.offset(k -> k == pa && !Double.isNaN(ca) ? ca : k == na && !Double.isNaN(cb) ? cb : u.e);
            Outline outer = u.o.offset(k -> k == pa && !Double.isNaN(ca) ? ca : k == na && !Double.isNaN(cb) ? cb : u.e - aw);
            Outline.Vertex oi = outer.vertex(i), oj = outer.vertex(j), ii = inner.vertex(i), ij = inner.vertex(j);
            Outline shape = new Outline(List.of(new Outline.Vertex(oi.x(), oi.y(), oi.bulge()), new Outline.Vertex(oj.x(), oj.y(), 0),
                    new Outline.Vertex(ij.x(), ij.y(), -ii.bulge()), new Outline.Vertex(ii.x(), ii.y(), 0)));
            Outline.Seg s = u.o.seg(i), os = outer.seg(i);
            if (s.arc()) {
                arcs.add(new Piece(shape, "Apvadas lenktas (" + u.name + ")", Math.round(os.length()),
                        "išorinio lanko ilgis, spindulys " + Math.round(os.radius()), false));
                return;
            }
            String kind = s.vertical() ? "vertikalus" : s.horizontal() ? "horizontalus" : "nuožulnus";
            arcs.add(new Piece(shape, "Apvadas " + kind + " (" + u.name + ")", os.length(),
                    "galai įstrižai " + fmt(miter(u.o, i)) + "° / " + fmt(miter(u.o, j)) + "°", s.vertical()));
        }

        /** Elementas, kurio kontūre yra ta pati (priešinga kryptimi) kraštinė {@code i}, arba {@code null}. */
        private Unit sharedCurve(Unit u, int i) {
            Outline.Seg s = u.o.seg(i);
            for (Unit v : units) {
                if (v == u) continue;
                for (int j = 0; j < v.o.size(); j++) {
                    Outline.Seg t = v.o.seg(j);
                    if (Math.hypot(t.x1() - s.x2(), t.y1() - s.y2()) < EPS && Math.hypot(t.x2() - s.x1(), t.y2() - s.y1()) < EPS
                            && Math.abs(t.bulge() + s.bulge()) < 1e-3) return v;
                }
            }
            return null;
        }

        /** Lenkta ar nuožulni siūlė: apvadas centruotas per ją, galai – ties gretimų siūlių apvadais ar įstrižai. */
        private void seamCurve(Unit u, int i) {
            int n = u.o.size(), j = (i + 1) % n;
            int pa = Math.floorMod(i - 1, n), na = j;
            double ca = endCut(u, pa, i), cb = endCut(u, na, j);
            Outline inner = u.o.offset(k -> k == i ? aw / 2 : k == pa && !Double.isNaN(ca) ? ca
                    : k == na && !Double.isNaN(cb) ? cb : u.e);
            Outline outer = u.o.offset(k -> k == i ? -aw / 2 : k == pa && !Double.isNaN(ca) ? ca
                    : k == na && !Double.isNaN(cb) ? cb : u.e - aw);
            Outline.Vertex oi = outer.vertex(i), oj = outer.vertex(j), ii = inner.vertex(i), ij = inner.vertex(j);
            Outline shape = new Outline(List.of(new Outline.Vertex(oi.x(), oi.y(), oi.bulge()), new Outline.Vertex(oj.x(), oj.y(), 0),
                    new Outline.Vertex(ij.x(), ij.y(), -ii.bulge()), new Outline.Vertex(ii.x(), ii.y(), 0)));
            Outline.Seg s = u.o.seg(i);
            if (s.arc()) {
                arcs.add(new Piece(shape, "Apvadas siūlėje lenktas", Math.round(Math.max(outer.seg(i).length(), inner.seg(i).length())),
                        "ilgesniojo krašto lanko ilgis, siūlės spindulys " + Math.round(s.radius()), false));
            } else {
                arcs.add(new Piece(shape, "Apvadas siūlėje nuožulnus", s.length(), "galai pagal gretimus apvadus", s.vertical()));
            }
        }

        /**
         * Kontūrinės detalės galo nukirpimas viršūnėje {@code v} prie gretimos kraštinės {@code adj}: siūlėje – per pusę
         * apvado pločio nuo jos (į lango pusę), ant grindų – ties grindimis; {@code NaN} – įprastas įstrižas sujungimas.
         */
        private double endCut(Unit u, int adj, int v) {
            char side = u.side(adj);
            if (side == 0) return Double.NaN;
            if (side == 'B' && u.y0 < EPS) return 0;
            boolean vert = side == 'L' || side == 'R';
            double c = vert ? u.o.vertex(v).y() : u.o.vertex(v).x();
            for (double[] iv : shared(u, side)) {
                if (c >= iv[0] - EPS && c <= iv[1] + EPS) return aw / 2;
            }
            return Double.NaN;
        }

        /** Įstrižo sujungimo kampas viršūnėje {@code k} (nuo statmens): pusė krypties pokyčio. */
        private static double miter(Outline o, int k) {
            double[] a = o.seg(k - 1).tangent(1), b = o.seg(k).tangent(0);
            double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1]))));
            return Math.round(turn / 2 * 10) / 10.0;
        }

        private static String fmt(double v) {
            return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v).replace('.', ',');
        }

        /** Išorinio apvado galo tipas: grindys, įstrižas kampas, arka arba sandūra. */
        private void endType(Strip st, char side, boolean start, boolean atCorner, int vertex, int adjSeg) {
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
                if (u.side(adjSeg) != adj) {
                    // Gretima kraštinė – ne ribų šone (lankas, nuožulni ar įlinkis): įstrižai pagal kontūrą
                    type = CONTOUR;
                    if (start) st.va = vertex;
                    else st.vb = vertex;
                } else if (adj == 'B' && u.y0 < EPS) {
                    type = FIXED;
                    ci = co = 0;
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

        private Piece piece(Strip st) {
            double[][] pts;
            double in = st.inner, out = st.seam ? st.p1 : (Math.abs(st.p0 - in) < 1e-6 ? st.p1 : st.p0);
            double lo = st.seam ? st.p0 : in;
            if (st.seam) {
                pts = new double[][] {{st.a, lo}, {st.b, lo}, {st.b, out}, {st.a, out}};
            } else {
                pts = new double[][] {{st.ao, out}, {st.ai, in}, {st.bi, in}, {st.bo, out}};
            }
            String ends = "galai " + endLabel(st, true) + " / " + endLabel(st, false);
            if (st.ta == CONTOUR || st.tb == CONTOUR) {
                // Galas prie lanko ar nuožulnios kraštinės – įstrižai pagal kontūrą (lygiagrečių kontūrų viršūnės)
                Unit u = st.unit;
                Outline inner = u.o.offset(u.e, u.e), outer = u.o.offset(u.e - aw, u.e - aw);
                double[][] xy = new double[4][];
                for (int k = 0; k < 4; k++) xy[k] = st.vertical ? new double[] {pts[k][1], pts[k][0]} : new double[] {pts[k][0], pts[k][1]};
                if (st.ta == CONTOUR) {
                    xy[0] = new double[] {outer.vertex(st.va).x(), outer.vertex(st.va).y()};
                    xy[1] = new double[] {inner.vertex(st.va).x(), inner.vertex(st.va).y()};
                }
                if (st.tb == CONTOUR) {
                    xy[2] = new double[] {inner.vertex(st.vb).x(), inner.vertex(st.vb).y()};
                    xy[3] = new double[] {outer.vertex(st.vb).x(), outer.vertex(st.vb).y()};
                }
                int ax = st.vertical ? 1 : 0;
                double len = Math.max(Math.abs(xy[3][ax] - xy[0][ax]), Math.abs(xy[2][ax] - xy[1][ax]));
                return new Piece(poly(xy, false), st.name, len, ends, st.vertical);
            }
            double len = st.seam ? Math.abs(st.b - st.a)
                    : Math.max(Math.abs(st.bo - st.ao), Math.abs(st.bi - st.ai));
            return new Piece(poly(pts, st.vertical), st.name, len, ends, st.vertical);
        }

        private String endLabel(Strip st, boolean start) {
            int t = start ? st.ta : st.tb;
            if (t != CONTOUR) return t == MITER ? "45°" : "90°";
            Outline o = st.unit.o;
            int v = start ? st.va : st.vb;
            if (o.seg(v).arc() || o.seg(v - 1).arc()) return "pagal lanką";
            return "įstrižai " + fmt(miter(o, v)) + "°";
        }

        /** Taškai {ašis, skersai} → kontūras (vertikaliai sukeičiama į {x, y}). */
        private static Outline poly(double[][] pts, boolean swap) {
            List<Outline.Vertex> v = new ArrayList<>();
            for (double[] p : pts) v.add(swap ? new Outline.Vertex(p[1], p[0], 0) : new Outline.Vertex(p[0], p[1], 0));
            return new Outline(v);
        }
    }
}
