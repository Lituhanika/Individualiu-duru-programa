package lt.duru.braizytojas.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Skaičių formatavimas brėžiniams ir sąrašams. */
public final class Fmt {
    private static final DecimalFormat MM;

    static {
        DecimalFormatSymbols sym = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("lt-LT"));
        sym.setDecimalSeparator(',');
        MM = new DecimalFormat("0.#", sym);
    }

    private Fmt() {
    }

    /** Pirmoji raidė mažoji, kitos nekeičiamos (pvz., „Cilindrinė (PZ)“ → „cilindrinė (PZ)“). */
    public static String lowerFirst(String s) {
        return s == null || s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    /** Milimetrai: sveikieji be trupmenos, kitaip – vienas ženklas po kablelio (pvz., „2,5“). */
    public static synchronized String mm(double v) {
        return MM.format(Math.round(v * 10) / 10.0);
    }
}
