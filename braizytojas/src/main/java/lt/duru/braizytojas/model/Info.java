package lt.duru.braizytojas.model;

import java.time.LocalDate;

/** Tekstiniai projekto duomenys, rodomi brėžinio spaude ir detalių sąraše. */
public enum Info {
    PROJECT("Projektas", "Butas, miegamasis"),
    DOOR_TYPE("Tipas", "Vidaus durys"),
    SPECIES("Mediena", "Pušis"),
    CLIENT("Užsakovas", ""),
    DRAWING_NO("Brėžinio Nr.", "D-001"),
    DRAFTER("Braižė", ""),
    CHECKER("Tikrino", ""),
    DATE("Data", null),
    FINISH("Varčios apdaila", "Ąžuolo lukštas"),
    FRAME_MATERIAL("Staktos medžiaga", "Klijuota pušies mediena"),
    FITTINGS_FINISH("Furnitūros apdaila", "Matinis nikelis"),
    PANEL_DESC("Filingo aprašymas", ""),
    SEALS("Tarpinės", "Baltos tarpinės"),
    HINGE_MODEL("Vyrių modelis", ""),
    LOCK_MODEL("Spynos modelis", ""),
    HANDLE_MODEL("Rankenų modelis", ""),
    NOTES("Pastabos (skirti „;“)", "");

    public final String label;
    private final String defaultValue;

    Info(String label, String defaultValue) {
        this.label = label;
        this.defaultValue = defaultValue;
    }

    public String defaultValue() {
        return defaultValue != null ? defaultValue : LocalDate.now().toString();
    }

    public String key() {
        return "info." + name().toLowerCase();
    }
}
