package lt.duru.braizytojas.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

/**
 * Gamybos užsakymas: kelios durų pozicijos (VD1, VD2, …) su kiekiais ir užsakymo lygio duomenimis
 * (numeris, terminas, medžiagų sąnaudų normos).
 */
public final class Order {

    /** Medžiagų sąnaudų normos medžiagų suvestinei. */
    public enum Rate {
        PAINT("Dažų sąnaudos", "l/m²", 0.40, 0.01),
        IMPREGNANT("Impregnatoriaus sąnaudos", "l/m²", 0.085, 0.005),
        PRIMER("Grunto sąnaudos", "l/m²", 0.44, 0.01),
        SEAL_RESERVE("Tarpinių atsarga", "%", 17, 1),
        WOOD_YIELD("Medienos išeigos koeficientas", "", 2.27, 0.01);

        public final String label;
        public final String unit;
        public final double defaultValue;
        public final double step;

        Rate(String label, String unit, double defaultValue, double step) {
            this.label = label;
            this.unit = unit;
            this.defaultValue = defaultValue;
            this.step = step;
        }

        public String key() {
            return "order.rate." + name().toLowerCase();
        }
    }

    /** Viena užsakymo pozicija. */
    public static final class Position {
        private String mark;
        private int qty;
        private final DoorSpec spec;

        public Position(String mark, int qty, DoorSpec spec) {
            this.mark = mark;
            this.qty = Math.max(1, qty);
            this.spec = spec;
        }

        public String mark() {
            return mark;
        }

        public void setMark(String m) {
            mark = m == null || m.isBlank() ? "VD" : m.trim();
        }

        public int qty() {
            return qty;
        }

        public void setQty(int q) {
            qty = Math.max(1, q);
        }

        public DoorSpec spec() {
            return spec;
        }

        Position copy() {
            return new Position(mark, qty, spec.copy());
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Position p && p.mark.equals(mark) && p.qty == qty && p.spec.equals(spec);
        }

        @Override
        public int hashCode() {
            return Objects.hash(mark, qty);
        }
    }

    private String number = "1";
    private String deadline = "";
    private String impregnantName = "Impregnatorius";
    private String primerName = "Gruntas";
    private final EnumMap<Rate, Double> rates = new EnumMap<>(Rate.class);
    /** Projekto kainynas (eurais be PVM, procentai). */
    private final EnumMap<PriceItem, Double> prices = new EnumMap<>(PriceItem.class);
    private final List<Position> positions = new ArrayList<>();
    private OfferDoors offerDoors = OfferDoors.BESIDE;

    /** Kur komerciniame pasiūlyme rodomas durų eskizas. */
    public enum OfferDoors {
        BESIDE("Prie pozicijos (šalia aprašymo)"), AFTER("Po viso komercinio pasiūlymo");

        public final String label;

        OfferDoors(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Naujas užsakymas su viena numatytąja pozicija VD1. */
    public Order() {
        for (Rate r : Rate.values()) rates.put(r, r.defaultValue);
        for (PriceItem p : PriceItem.values()) prices.put(p, p.defaultValue);
        positions.add(new Position("VD1", 1, new DoorSpec()));
    }

    public static Order single(DoorSpec spec) {
        Order o = new Order();
        o.positions.set(0, new Position("VD1", 1, spec));
        return o;
    }

    public String number() {
        return number;
    }

    public void setNumber(String n) {
        number = n == null ? "" : n.trim();
    }

    public OfferDoors offerDoors() {
        return offerDoors;
    }

    public void setOfferDoors(OfferDoors d) {
        offerDoors = d == null ? OfferDoors.BESIDE : d;
    }

    public String deadline() {
        return deadline;
    }

    public void setDeadline(String d) {
        deadline = d == null ? "" : d.trim();
    }

    public String impregnantName() {
        return impregnantName;
    }

    public void setImpregnantName(String n) {
        impregnantName = n == null ? "" : n.trim();
    }

    public String primerName() {
        return primerName;
    }

    public void setPrimerName(String n) {
        primerName = n == null ? "" : n.trim();
    }

    public double rate(Rate r) {
        return rates.get(r);
    }

    public void setRate(Rate r, double v) {
        rates.put(r, Double.isFinite(v) && v >= 0 ? v : r.defaultValue);
    }

    public double price(PriceItem p) {
        return prices.get(p);
    }

    public void setPrice(PriceItem p, double v) {
        prices.put(p, Double.isFinite(v) && v >= 0 ? v : p.defaultValue);
    }

    public List<Position> positions() {
        return Collections.unmodifiableList(positions);
    }

    public Position position(int i) {
        return positions.get(i);
    }

    public int size() {
        return positions.size();
    }

    /** Durų vienetų skaičius (su kiekiais). */
    public int totalQty() {
        return positions.stream().mapToInt(Position::qty).sum();
    }

    /** Prideda naują poziciją su kitu laisvu žymeniu; grąžina jos indeksą. */
    public int add(DoorSpec spec) {
        positions.add(new Position(nextMark(), 1, spec));
        return positions.size() - 1;
    }

    /** Nukopijuoja poziciją (nauju žymeniu) ir grąžina kopijos indeksą. */
    public int duplicate(int i) {
        Position c = positions.get(i).copy();
        c.setMark(nextMark());
        positions.add(i + 1, c);
        return i + 1;
    }

    /** Pašalina poziciją; paskutinės pozicijos pašalinti negalima. */
    public boolean remove(int i) {
        if (positions.size() <= 1) return false;
        positions.remove(i);
        return true;
    }

    public void clearPositions() {
        positions.clear();
    }

    public void addPosition(Position p) {
        positions.add(p);
    }

    String nextMark() {
        for (int n = positions.size() + 1; ; n++) {
            String m = "VD" + n;
            if (positions.stream().noneMatch(p -> p.mark().equals(m))) return m;
        }
    }

    public Order copy() {
        Order o = new Order();
        o.number = number;
        o.deadline = deadline;
        o.impregnantName = impregnantName;
        o.primerName = primerName;
        o.rates.putAll(rates);
        o.prices.putAll(prices);
        o.offerDoors = offerDoors;
        o.positions.clear();
        for (Position p : positions) o.positions.add(p.copy());
        return o;
    }

    @Override
    public boolean equals(Object x) {
        return x instanceof Order o && o.number.equals(number) && o.deadline.equals(deadline)
                && o.impregnantName.equals(impregnantName) && o.primerName.equals(primerName)
                && o.rates.equals(rates) && o.prices.equals(prices) && o.offerDoors == offerDoors && o.positions.equals(positions);
    }

    @Override
    public int hashCode() {
        return Objects.hash(number, positions.size());
    }
}
