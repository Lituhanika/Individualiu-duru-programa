package lt.duru.braizytojas.model;

/** Pasirenkamos (ne skaitinės) durų savybės. */
public final class Options {
    private Options() {
    }

    /** Varčios konstrukcija. */
    public enum Construction {
        AKLINA("Aklina"),
        REMINE("Rėminė (su filingais)"),
        ISTIKLINTA("Įstiklinta"),
        DIZAINAS("Laisvas dizainas (brėžiamas)");

        public final String label;

        Construction(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Vyrių pusė, žiūrint į priekinį vaizdą. */
    public enum HingeSide {
        KAIRINES("Kairinės"),
        DESININES("Dešininės");

        public final String label;

        HingeSide(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Vyrių tipas. Apkrova – apytikslė vieno vyrio leistina apkrova, kg. */
    public enum HingeType {
        ISUKAMI("Įsukami (cilindriniai)", 20, 35, true),
        KORTINIAI("Kortiniai (užlaidiniai)", 30, 35, true),
        PASLEPTI("Paslėpti (3D reguliuojami)", 40, 40, false);

        public final String label;
        public final double capacityKg;
        /** Mažiausias varčios storis, kuriam tinka vyris, mm. */
        public final double minLeafT;
        /** Ar vyris matomas uždarius duris. */
        public final boolean visible;

        HingeType(String label, double capacityKg, double minLeafT, boolean visible) {
            this.label = label;
            this.capacityKg = capacityKg;
            this.minLeafT = minLeafT;
            this.visible = visible;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Rankenos tipas. {@code halfWidth} – pusė rozetės ar plokštelės pločio, mm. */
    public enum HandleType {
        ROZETE("Rankena ant rozetės", 27, true, false),
        SPYNA_VIRSUJE("Spyna virš rankenos", 27, true, true);

        public final String label;
        public final double halfWidth;
        /** Ar rankena turi svirtį. */
        public final boolean lever;
        /** Ar spynos cilindras virš rankenos (rankenos aukštis nekinta). */
        public final boolean lockAbove;

        HandleType(String label, double halfWidth, boolean lever, boolean lockAbove) {
            this.label = label;
            this.halfWidth = halfWidth;
            this.lever = lever;
            this.lockAbove = lockAbove;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /**
     * Įleidžiamos spynos tipas. {@code spacings} – standartiniai atstumai tarp rankenos ašies ir cilindro
     * (rakto) ašies, mm; tuščias – spyna be cilindro.
     */
    public enum LockType {
        SKLASTIS("Tik skląstis (be užrakto)", new double[0], "Įleidžiamas skląstis"),
        RAKTAS("Su raktu (BB)", new double[] {72, 90}, "Įleidžiama spyna BB"),
        CILINDRINE("Cilindrinė (PZ)", new double[] {72, 85, 90}, "Įleidžiama cilindrinė spyna PZ"),
        WC("Sanmazgo (WC)", new double[] {72, 78}, "Įleidžiama WC spyna"),
        MAGNETINE("Magnetinė", new double[0], "Įleidžiama magnetinė spyna");

        public final String label;
        private final double[] spacings;
        /** Pavadinimas detalių sąraše. */
        public final String partName;

        LockType(String label, double[] spacings, String partName) {
            this.label = label;
            this.spacings = spacings;
            this.partName = partName;
        }

        public boolean hasCylinder() {
            return spacings.length > 0;
        }

        public double[] spacings() {
            return spacings.clone();
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Slenkstis po varčia. */
    public enum Threshold {
        NONE("Be slenksčio"),
        WOOD("Medinis slenkstis"),
        WOOD_REBATE("Medinis slenkstis su išlaida"),
        DROP("Nuleidžiamas slenkstis (automatinis)");

        public final String label;

        Threshold(String label) {
            this.label = label;
        }

        /** Medinis slenkstis (su išlaida ar be jos). */
        public boolean wood() {
            return this == WOOD || this == WOOD_REBATE;
        }

        /** Slenksčio viršus po varčia nufrezuotas žemiau, varčios apačioje – išpjova atramai. */
        public boolean rebated() {
            return this == WOOD_REBATE;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Varčios krašto tipas. */
    public enum LeafType {
        LYGI("Lygi (su išlaidos juosta)"),
        FALCINE("Užlaidinė, užlaida ant staktos (falcas staktoje)"),
        STAKTOS_FALCAS("Lygi, staktos falcas įeina į varčią");

        public final String label;

        LeafType(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Apvadų sujungimo kampas viršuje. */
    public enum ArchJoint {
        MITER_45("45°", 45),
        BUTT_90("90°", 90);

        public final String label;
        public final int degrees;

        ArchJoint(String label, int degrees) {
            this.label = label;
            this.degrees = degrees;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Varčių skaičius. */
    public enum Leaves {
        SINGLE("Viengubės"),
        DOUBLE("Dvivėrės");

        public final String label;

        Leaves(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Dvivėrių durų pasyviosios varčios rankena. */
    public enum PassiveHandle {
        NONE("Be rankenos"),
        DUMMY("Netikra rankena");

        public final String label;

        PassiveHandle(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Apvadų išdėstymas. */
    public enum Architraves {
        NONE("Be apvadų"),
        ONE("Varčios pusėje"),
        BOTH("Abiejose pusėse");

        public final String label;

        Architraves(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
