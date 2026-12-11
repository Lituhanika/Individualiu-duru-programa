package lt.duru.braizytojas.model;

/**
 * Kainyno eilutė: medžiagų, furnitūros, apdirbimo ir darbo kainos, darbo normos ir galutinės kainos
 * procentai. Kainos – eurais be PVM; kainynas saugomas kiekviename projekte (užsakyme).
 */
public enum PriceItem {
    // Medžiagos
    WOOD(Group.MEDZIAGOS, "Mediena (stakta, apvadai, rėmas)", "€/m³", 950, 10),
    PLATE(Group.MEDZIAGOS, "Varčios plokštė (aklina, laisvas dizainas)", "€/m²", 55, 1),
    PANEL(Group.MEDZIAGOS, "Filingai (MDF)", "€/m²", 28, 1),
    GLASS(Group.MEDZIAGOS, "Grūdintas stiklas", "€/m²", 65, 1),
    PAINT(Group.MEDZIAGOS, "Dažai / alyva", "€/l", 24, 0.5),
    IMPREGNANT(Group.MEDZIAGOS, "Impregnatorius", "€/l", 9, 0.5),
    PRIMER(Group.MEDZIAGOS, "Gruntas", "€/l", 13, 0.5),
    SEAL(Group.MEDZIAGOS, "Tarpinė", "€/m", 1.2, 0.1),
    // Furnitūra
    HINGE(Group.FURNITURA, "Vyris (įsukamas, kortinis)", "€/vnt.", 6, 0.5),
    HINGE_HIDDEN(Group.FURNITURA, "Vyris paslėptas (3D)", "€/vnt.", 28, 0.5),
    HANDLE(Group.FURNITURA, "Rankenų komplektas", "€/kompl.", 28, 0.5),
    LOCK(Group.FURNITURA, "Spyna", "€/vnt.", 18, 0.5),
    CYLINDER(Group.FURNITURA, "Cilindras", "€/vnt.", 16, 0.5),
    FLUSH_BOLT(Group.FURNITURA, "Špingaletas įleidžiamas (dvivėrėms)", "€/vnt.", 14, 0.5),
    DUMMY_HANDLE(Group.FURNITURA, "Netikra rankena (dvivėrėms)", "€/vnt.", 15, 0.5),
    DROP_SEAL(Group.FURNITURA, "Nuleidžiamas slenkstis (automatinis)", "€/vnt.", 45, 0.5),
    // Apdirbimas
    CNC(Group.APDIRBIMAS, "CNC frezavimas (grioveliai, kontūras)", "€/m", 3.5, 0.1),
    CUTOUT(Group.APDIRBIMAS, "Išpjova stiklui ar filingui", "€/vnt.", 9, 0.5),
    // Darbas
    LABOR(Group.DARBAS, "Darbo valandos kaina", "€/h", 22, 0.5),
    H_FRAME(Group.DARBAS, "Staktos gamyba", "h/vnt.", 1.5, 0.1),
    H_LEAF_SOLID(Group.DARBAS, "Aklinos varčios gamyba", "h/vnt.", 2.5, 0.1),
    H_LEAF_FRAMED(Group.DARBAS, "Rėminės ar įstiklintos varčios gamyba", "h/vnt.", 6, 0.1),
    H_LEAF_DESIGN(Group.DARBAS, "Dizaino varčios gamyba (be CNC)", "h/vnt.", 3.5, 0.1),
    H_ARCHITRAVE(Group.DARBAS, "Apvadai (vienai pusei)", "h", 0.6, 0.1),
    H_FINISH(Group.DARBAS, "Apdaila (šlifavimas, dažymas)", "h/m²", 0.3, 0.05),
    H_HARDWARE(Group.DARBAS, "Furnitūros įleidimas", "h/vnt.", 0.8, 0.1),
    H_PASSIVE(Group.DARBAS, "Pasyviosios varčios furnitūra (špingaletai, priešplokštė)", "h/vnt.", 0.6, 0.1),
    H_WINDOW(Group.DARBAS, "Lango gamyba (stakta ir įstiklinimas)", "h/vnt.", 2, 0.1),
    SHAPED(Group.DARBAS, "Priemoka darbui: arkinės durys", "%", 30, 1),
    CUSTOM(Group.DARBAS, "Priemoka darbui: laisvas kontūras", "%", 50, 1),
    // Paslaugos
    INSTALL(Group.PASLAUGOS, "Montavimas objekte (0 – neįtraukti)", "€/vnt.", 0, 5),
    DELIVERY(Group.PASLAUGOS, "Pristatymas (0 – neįtraukti)", "€", 0, 5),
    // Galutinė kaina
    MARKUP(Group.KAINA, "Antkainis", "%", 35, 1),
    DISCOUNT(Group.KAINA, "Nuolaida klientui", "%", 0, 1),
    VAT(Group.KAINA, "PVM", "%", 21, 1),
    VALID_DAYS(Group.KAINA, "Pasiūlymo galiojimas", "d.", 30, 1);

    /** Kainyno skyrius. */
    public enum Group {
        MEDZIAGOS("Medžiagos"),
        FURNITURA("Furnitūra"),
        APDIRBIMAS("Apdirbimas"),
        DARBAS("Darbas"),
        PASLAUGOS("Paslaugos"),
        KAINA("Galutinė kaina");

        public final String label;

        Group(String label) {
            this.label = label;
        }
    }

    public final Group group;
    public final String label;
    public final String unit;
    public final double defaultValue;
    public final double step;

    PriceItem(Group group, String label, String unit, double defaultValue, double step) {
        this.group = group;
        this.label = label;
        this.unit = unit;
        this.defaultValue = defaultValue;
        this.step = step;
    }

    /** Raktas projekto faile. */
    public String key() {
        return "price." + name().toLowerCase();
    }
}
