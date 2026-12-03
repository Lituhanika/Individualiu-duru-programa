package lt.duru.braizytojas.model;

/** Kraštinės karkaso lentos (kiekvienai galima pasirinkti nuožulnumą prie užpildo). */
public enum FrameBoard {
    STILES("Statramsčiai"),
    TOP("Viršutinis skersinis"),
    BOTTOM("Apatinis skersinis");

    public final String label;

    FrameBoard(String label) {
        this.label = label;
    }
}
