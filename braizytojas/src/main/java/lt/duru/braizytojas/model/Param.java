package lt.duru.braizytojas.model;

/**
 * Skaitiniai durų techniniai parametrai (milimetrais). Iš šio sąrašo automatiškai sudaroma
 * parametrų forma, failo formatas ir įvesties ribos. Techninės taisyklės (siauresnės ribos,
 * parametrų tarpusavio priklausomybės) tikrinamos {@link lt.duru.braizytojas.check.Validator}.
 */
public enum Param {
    OPENING_W(Group.ANGA, "Angos plotis", 900, 500, 2000, 1),
    OPENING_H(Group.ANGA, "Angos aukštis", 2080, 1500, 3000, 1),
    WALL(Group.ANGA, "Sienos storis (staktos gylis)", 120, 50, 400, 1),
    ARCH_RISE(Group.ANGA, "Arkos pakilimas (0 – stačiakampės durys)", 0, 0, 1000, 1),

    PROFILE(Group.STAKTA, "Staktos profilio plotis", 28, 15, 80, 1),
    STOP_W(Group.STAKTA, "Išlaidos plotis (išfrezuota staktoje)", 12, 5, 40, 1),
    THRESHOLD_H(Group.STAKTA, "Medinio slenksčio aukštis", 20, 5, 80, 1),
    THRESHOLD_GAP(Group.STAKTA, "Tarpas tarp varčios ir slenksčio", 3, 0, 20, 0.5),
    THRESHOLD_REBATE(Group.STAKTA, "Slenksčio išlaidos gylis", 12, 3, 30, 0.5),
    THRESHOLD_STEP_GAP(Group.STAKTA, "Tarpas iki slenksčio atramos", 5, 0, 20, 0.5),
    SEAL_GROOVE_W(Group.STAKTA, "Griovelio tarpinei slenksčio atramoje plotis (0 – be)", 4, 0, 10, 0.5),
    SEAL_GROOVE_D(Group.STAKTA, "Griovelio tarpinei slenksčio atramoje gylis", 6, 0, 20, 0.5),
    FALC_W(Group.STAKTA, "Falco gylis staktoje (užlaida ant staktos, fiksuotas)", 12, 12, 12, 0.5),
    JAMB_LIP_W(Group.STAKTA, "Staktos falco plotis (įeina į varčią)", 12, 3, 40, 0.5),
    JAMB_LIP_T(Group.STAKTA, "Staktos falco storis nuo priekio (įeina į varčią)", 15, 5, 40, 0.5),

    GAP_SIDE(Group.TARPAI, "Tarpas šonuose", 3, 0, 10, 0.5),
    GAP_TOP(Group.TARPAI, "Tarpas viršuje", 3, 0, 10, 0.5),
    GAP_FLOOR(Group.TARPAI, "Tarpas iki grindų", 10, 0, 30, 0.5),
    LEAF_GAP(Group.TARPAI, "Tarpas tarp varčių (dvivėrės)", 3, 0, 10, 0.5),
    SEAL_GAP(Group.TARPAI, "Tarpas tarpinei už varčios (iki išlaidos / falco)", 5, 0, 15, 0.5),

    LEAF_T(Group.VARCIA, "Varčios storis", 40, 25, 80, 1),
    ACTIVE_LEAF_W(Group.VARCIA, "Aktyviosios varčios plotis (dvivėrės; 0 – lygiai pusiau)", 0, 0, 1500, 1),
    LEAF_LAP(Group.VARCIA, "Užlaida (varčia užeina ant staktos, fiksuota)", 12, 12, 12, 0.5),
    LIP_T(Group.VARCIA, "Užlaidos storis", 15, 5, 30, 0.5),
    PANEL_COUNT(Group.VARCIA, "Filingų skaičius", 2, 1, 2, 1),
    PANEL_T(Group.VARCIA, "Filingo storis", 12, 4, 60, 1),
    STILE_W(Group.VARCIA, "Rėmo statramsčio plotis", 120, 60, 250, 1),
    TOP_RAIL(Group.VARCIA, "Viršutinio skersinio plotis", 150, 60, 400, 1),
    MID_RAIL(Group.VARCIA, "Vidurinio skersinio plotis", 120, 60, 300, 1),
    GLASS_REBATE(Group.VARCIA, "Stiklo įleidimas į falcą (su stiklajuostėmis)", 8, 0, 30, 0.5),
    BEAD_W(Group.VARCIA, "Įstiklintos varčios stiklajuostės plotis (0 – griovelyje)", 0, 0, 60, 0.5),
    BEAD_H(Group.VARCIA, "Įstiklintos varčios stiklajuostės aukštis", 15, 0, 60, 0.5),
    BOARD_BEVEL(Group.VARCIA, "Lentų nuožulnumo plotis prie užpildo (0 – be)", 30, 0, 80, 1),
    BOTTOM_RAIL(Group.VARCIA, "Apatinio skersinio plotis", 200, 60, 600, 1),
    MID_RAIL_Y(Group.VARCIA, "Vidurinio skersinio centras nuo grindų (0 – rankenos aukštyje)", 0, 0, 2500, 1),

    HINGE_COUNT(Group.FURNITURA, "Vyrių skaičius", 2, 2, 6, 1),
    HINGE_LEN(Group.FURNITURA, "Vyrio aukštis", 100, 60, 180, 1),
    HINGE_TOP(Group.FURNITURA, "Viršutinis vyris nuo varčios viršaus", 200, 80, 500, 1),
    HINGE_BOTTOM(Group.FURNITURA, "Apatinis vyris nuo varčios apačios", 250, 80, 600, 1),
    HANDLE_H(Group.FURNITURA, "Rankenos aukštis nuo grindų", 1000, 700, 1300, 1),
    LOCK_BACKSET(Group.FURNITURA, "Spynos atstumas iki ašies (backset)", 60, 40, 80, 1),
    LOCK_OFFSET(Group.FURNITURA, "Atstumas tarp rankenos ir cilindro", 72, 0, 150, 1),

    ARCH_W(Group.APVADAI, "Apvado plotis", 70, 30, 150, 1),
    ARCH_T(Group.APVADAI, "Apvado storis (fiksuotas)", 16, 16, 16, 1),
    ARCH_REVEAL(Group.APVADAI, "Matoma staktos juosta (varčios pusėje, nenaudojama – apvadas 20 mm ant staktos)", 0, 0, 0, 1),
    ARCH_REVEAL_B(Group.APVADAI, "Matoma staktos juosta (kitoje pusėje, nenaudojama – apvadas 20 mm ant staktos)", 0, 0, 0, 1),

    FRAME_JOINT(Group.GAMYBA, "Statramsčio įleidimas į staktos skersinį", 12, 0, 40, 1),
    STILE_ALLOW(Group.GAMYBA, "Varčios statramsčio ruošinio priedas", 5, 0, 30, 0.5),
    TENON(Group.GAMYBA, "Varčios skersinio spyglio ilgis", 82.5, 0, 150, 0.5),
    PANEL_GROOVE(Group.GAMYBA, "Filingo įleidimas į griovelį", 8, 0, 40, 0.5),

    SECTION_Y(Group.BREZINYS, "Pjūvio A–A aukštis nuo grindų", 1200, 300, 2000, 10);

    /** Parametrų grupės formoje. */
    public enum Group {
        ANGA("Anga ir siena"),
        STAKTA("Stakta"),
        TARPAI("Tarpai"),
        VARCIA("Varčia"),
        FURNITURA("Furnitūra"),
        APVADAI("Apvadai"),
        GAMYBA("Gamyba (ruošiniai)"),
        BREZINYS("Brėžinys");

        public final String label;

        Group(String label) {
            this.label = label;
        }
    }

    public final Group group;
    public final String label;
    public final double defaultValue;
    public final double min;
    public final double max;
    public final double step;

    Param(Group group, String label, double defaultValue, double min, double max, double step) {
        this.group = group;
        this.label = label;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.step = step;
    }

    /** Ar parametras sveikasis skaičius be matavimo vieneto (pvz., vyrių skaičius). */
    public boolean isCount() {
        return this == HINGE_COUNT || this == PANEL_COUNT;
    }

    public String unit() {
        return isCount() ? "vnt." : "mm";
    }

    /** Ar parametras fiksuotas (nekeičiamas – formoje nerodomas). */
    public boolean fixed() {
        return min == max;
    }

    /** Raktas projekto faile. */
    public String key() {
        return name().toLowerCase();
    }

    /** Apriboja reikšmę įvesties ribose ir suapvalina iki žingsnio. */
    public double clamp(double v) {
        if (Double.isNaN(v)) return defaultValue;
        double c = Math.max(min, Math.min(max, v));
        return Math.round(c / step) * step;
    }
}
