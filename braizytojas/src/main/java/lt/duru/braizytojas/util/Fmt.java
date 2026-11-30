package lt.duru.braizytojas.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Skaičių formatavimas brėžiniams ir sąrašams. */
public final class Fmt {
    private static final DecimalFormat MM;
    private static final DecimalFormat EUR;
    private static final DecimalFormat NUM2;

    static {
        DecimalFormatSymbols sym = DecimalFormatSymbols.getInstance(Locale.forLanguageTag("lt-LT"));
        sym.setDecimalSeparator(',');
        sym.setGroupingSeparator(' ');
        MM = new DecimalFormat("0.#", sym);
        EUR = new DecimalFormat("#,##0.00", sym);
        NUM2 = new DecimalFormat("0.##", sym);
    }

    /** Pinigai: „1 234,50 €“. */
    public static synchronized String eur(double v) {
        return EUR.format(Math.round(v * 100) / 100.0 + 0.0) + " €";
    }

    /** Kiekis iki dviejų ženklų po kablelio (pvz., „0,85“). */
    public static synchronized String num(double v) {
        return NUM2.format(Math.round(v * 100) / 100.0 + 0.0);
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
