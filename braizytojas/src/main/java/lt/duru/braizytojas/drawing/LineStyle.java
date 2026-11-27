package lt.duru.braizytojas.drawing;

/**
 * Brėžinio linijų tipai. Storiai ir brūkšnių ilgiai – popieriaus milimetrais
 * (storos kontūro linijos, plonos pagalbinės, brūkšninės nematomos, brūkšninės taškinės ašys).
 * Kiekvienas tipas DXF faile atitinka atskirą sluoksnį.
 */
public enum LineStyle {
    CONTOUR(0.5, null, "KONTURAS", 7, "CONTINUOUS"),
    THIN(0.25, null, "PLONOS", 8, "CONTINUOUS"),
    HIDDEN(0.25, new float[] {3f, 1.5f}, "NEMATOMOS", 5, "DASHED"),
    CENTER(0.25, new float[] {8f, 1.5f, 1f, 1.5f}, "ASYS", 1, "CENTER"),
    DIM(0.18, null, "MATMENYS", 3, "CONTINUOUS"),
    HATCH(0.13, null, "BRUKSNIUOTE", 8, "CONTINUOUS"),
    FRAME(0.7, null, "REMELIS", 7, "CONTINUOUS"),
    /** Frezuojami grioveliai (CNC – atskiras sluoksnis). */
    GROOVE(0.25, null, "FREZAVIMAS", 6, "CONTINUOUS"),
    /** Išpjovos stiklams ir filingams (CNC – atskiras sluoksnis). */
    CUTOUT(0.35, null, "ISPJOVOS", 1, "CONTINUOUS"),
    TEXT(0.25, null, "TEKSTAS", 2, "CONTINUOUS");

    /** Linijos storis popieriuje, mm. */
    public final double width;
    /** Brūkšnių ir tarpų ilgiai popieriuje, mm; {@code null} – ištisinė linija. */
    private final float[] dash;
    public final String layer;
    public final int dxfColor;
    public final String dxfLinetype;

    LineStyle(double width, float[] dash, String layer, int dxfColor, String dxfLinetype) {
        this.width = width;
        this.dash = dash;
        this.layer = layer;
        this.dxfColor = dxfColor;
        this.dxfLinetype = dxfLinetype;
    }

    public float[] dash() {
        return dash == null ? null : dash.clone();
    }
}
