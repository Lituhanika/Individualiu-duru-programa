package lt.duru.braizytojas.ui;

import java.io.File;
import java.util.prefs.Preferences;

/**
 * Paskutiniai failų pasirinkimo aplankai (atskirai projektams, eksportui, ornamentams ir fono paveikslėliams).
 * Įsimenama vartotojo nustatymuose, todėl išlieka ir uždarius programą. Kol aplankas neįsimintas – programos
 * pavyzdžių aplankas ({@code pavyzdziai}, ornamentams ir fonui – {@code pavyzdziai/bandymai}).
 */
final class LastDir {
    enum Kind {
        PROJECT("projektai"),
        EXPORT("eksportas"),
        ORNAMENT("ornamentai"),
        BACKGROUND("fonai");

        final String key;

        Kind(String key) {
            this.key = key;
        }
    }

    private LastDir() {
    }

    private static Preferences prefs() {
        return Preferences.userNodeForPackage(LastDir.class);
    }

    /** Aplankas, kuriame atidaryti pasirinkimo langą. */
    static File get(Kind k) {
        try {
            String v = prefs().get(k.key, null);
            if (v != null && new File(v).isDirectory()) return new File(v);
        } catch (RuntimeException e) {
            // nustatymai nepasiekiami – naudojamas numatytasis
        }
        return fallback(k);
    }

    /** Įsimena pasirinkto failo (ar aplanko) aplanką. */
    static void remember(Kind k, File chosen) {
        if (chosen == null) return;
        File d = chosen.isDirectory() ? chosen : chosen.getAbsoluteFile().getParentFile();
        if (d == null) return;
        try {
            prefs().put(k.key, d.getAbsolutePath());
        } catch (RuntimeException e) {
            // neįsiminta – nieko baisaus
        }
    }

    /**
     * Programos pavyzdžių aplankas: ieškoma darbo aplanke ir šalia programos failo (jar arba paketo „app“ aplanko
     * tėvinis); neradus – vartotojo dokumentai.
     */
    static File fallback(Kind k) {
        java.util.List<File> roots = new java.util.ArrayList<>();
        roots.add(new File(System.getProperty("user.dir")));
        try {
            File jar = new File(LastDir.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File dir = jar.isFile() ? jar.getParentFile() : jar;
            if (dir != null) {
                roots.add(dir);
                if (dir.getParentFile() != null) roots.add(dir.getParentFile());
            }
        } catch (Exception | Error e) {
            // vieta nežinoma – tik darbo aplankas
        }
        for (File r : roots) {
            File base = new File(r, "pavyzdziai");
            if (!base.isDirectory()) continue;
            File tests = new File(base, "bandymai");
            return (k == Kind.ORNAMENT || k == Kind.BACKGROUND) && tests.isDirectory() ? tests : base;
        }
        File docs = new File(System.getProperty("user.home"), "Documents");
        return docs.isDirectory() ? docs : new File(System.getProperty("user.home"));
    }
}
