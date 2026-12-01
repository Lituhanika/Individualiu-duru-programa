package lt.duru.braizytojas.drawing;

/**
 * Brėžinio primityvas. Koordinatės – milimetrais, y ašis nukreipta aukštyn (kaip CAD programose).
 * Tie patys primityvai atvaizduojami ekrane, spausdinami ir eksportuojami į PDF, PNG ir DXF.
 */
public sealed interface Prim permits Prim.Line, Prim.Circle, Prim.Arc, Prim.Text, Prim.Fill, Prim.Image {

    LineStyle style();

    /** Perkelia primityvą iš modelio į lapo koordinates (mastelis ir poslinkis). */
    Prim transform(Xf t);

    void extend(Bounds b);

    /** Modelio → lapo transformacija: lapo x = x / scale + ox. */
    record Xf(double scale, double ox, double oy) {
        public static final Xf IDENTITY = new Xf(1, 0, 0);

        public double x(double x) {
            return x / scale + ox;
        }

        public double y(double y) {
            return y / scale + oy;
        }

        public double len(double v) {
            return v / scale;
        }
    }

    record Line(double x1, double y1, double x2, double y2, LineStyle style) implements Prim {
        @Override
        public Prim transform(Xf t) {
            return new Line(t.x(x1), t.y(y1), t.x(x2), t.y(y2), style);
        }

        @Override
        public void extend(Bounds b) {
            b.add(x1, y1);
            b.add(x2, y2);
        }

        public double length() {
            return Math.hypot(x2 - x1, y2 - y1);
        }
    }

    record Circle(double cx, double cy, double r, LineStyle style) implements Prim {
        @Override
        public Prim transform(Xf t) {
            return new Circle(t.x(cx), t.y(cy), t.len(r), style);
        }

        @Override
        public void extend(Bounds b) {
            b.add(cx - r, cy - r);
            b.add(cx + r, cy + r);
        }
    }

    /** Paveikslėlis (PNG baitai) stačiakampyje: (x, y) – apatinis kairysis kampas. DXF eksporte praleidžiamas. */
    record Image(double x, double y, double w, double h, byte[] png, LineStyle style) implements Prim {
        @Override
        public Prim transform(Xf t) {
            return new Image(t.x(x), t.y(y), t.len(w), t.len(h), png, style);
        }

        @Override
        public void extend(Bounds b) {
            b.add(x, y);
            b.add(x + w, y + h);
        }
    }

    /** Užpildytas stačiakampis. */
    record Fill(double x, double y, double w, double h, LineStyle style) implements Prim {
        @Override
        public Prim transform(Xf t) {
            return new Fill(t.x(x), t.y(y), t.len(w), t.len(h), style);
        }

        @Override
        public void extend(Bounds b) {
            b.add(x, y);
            b.add(x + w, y + h);
        }
    }

    /** Lankas prieš laikrodžio rodyklę nuo {@code startDeg} iki {@code endDeg}. */
    record Arc(double cx, double cy, double r, double startDeg, double endDeg, LineStyle style) implements Prim {
        @Override
        public Prim transform(Xf t) {
            return new Arc(t.x(cx), t.y(cy), t.len(r), startDeg, endDeg, style);
        }

        /** Lanko kampas laipsniais (0–360). */
        public double sweep() {
            double s = (endDeg - startDeg) % 360;
            return s <= 0 ? s + 360 : s;
        }

        @Override
        public void extend(Bounds b) {
            int n = 24;
            for (int i = 0; i <= n; i++) {
                double a = Math.toRadians(startDeg + sweep() * i / n);
                b.add(cx + r * Math.cos(a), cy + r * Math.sin(a));
            }
        }
    }

    /**
     * Tekstas. {@code height} – didžiųjų raidžių aukštis (kaip brėžiniuose), {@code rotDeg} – posūkis
     * prieš laikrodžio rodyklę apie atramos tašką.
     */
    record Text(double x, double y, double height, String text, Align align, double rotDeg, boolean bold,
                LineStyle style, Edit edit) implements Prim {
        /** Apytikslis teksto ilgio ir aukščio santykis vienam simboliui (skaičiuojant ribas). */
        public static final double CHAR_W = 0.62;

        public Text(double x, double y, double height, String text, Align align, double rotDeg, boolean bold, LineStyle style) {
            this(x, y, height, text, align, rotDeg, bold, style, null);
        }

        @Override
        public Prim transform(Xf t) {
            return new Text(t.x(x), t.y(y), t.len(height), text, align, rotDeg, bold, style, edit);
        }

        public Text withEdit(Edit e) {
            return new Text(x, y, height, text, align, rotDeg, bold, style, e);
        }

        public double approxWidth() {
            return text.length() * height * CHAR_W;
        }

        @Override
        public void extend(Bounds b) {
            double w = approxWidth();
            double start = switch (align) {
                case LEFT -> 0;
                case CENTER -> -w / 2;
                case RIGHT -> -w;
            };
            double a = Math.toRadians(rotDeg);
            double cos = Math.cos(a);
            double sin = Math.sin(a);
            double[][] pts = {{start, 0}, {start + w, 0}, {start, height}, {start + w, height}};
            for (double[] p : pts) b.add(x + p[0] * cos - p[1] * sin, y + p[0] * sin + p[1] * cos);
        }
    }

    enum Align { LEFT, CENTER, RIGHT }

    /**
     * Matmuo, kurį galima pakeisti spustelėjus brėžinyje: parodyta reikšmė {@code shown} (mm) ir parametras,
     * keičiamas tiek pat ({@code factor} = 1) – naujas parametras = senas + (įvesta − parodyta) × factor.
     */
    record Edit(lt.duru.braizytojas.model.Param param, double factor, double shown) {
        /** Naujoji parametro reikšmė įvedus {@code value}. */
        public double apply(double current, double value) {
            return current + (value - shown) * factor;
        }
    }
}
