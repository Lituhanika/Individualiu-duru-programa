package lt.duru.braizytojas.io;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import lt.duru.braizytojas.model.DesignElement;
import lt.duru.braizytojas.model.DesignTemplate;
import lt.duru.braizytojas.model.FrameBoard;
import lt.duru.braizytojas.model.InnerBoard;
import lt.duru.braizytojas.model.Options.Construction;

/**
 * Dizainų katalogas – aplankas su failais {@code *.dizainas} (tekstinis „raktas=reikšmė“ formatas UTF-8). Numatytasis
 * aplankas – „Braizytojas/Dizainų katalogas“ vartotojo kataloge; failus galima kopijuoti į kitą kompiuterį.
 */
public final class CatalogFile {
    public static final String EXTENSION = "dizainas";

    /** Katalogo įrašas: failas ir jo dizainas. */
    public record Entry(Path file, DesignTemplate template) {
    }

    private CatalogFile() {
    }

    /** Numatytasis katalogo aplankas. */
    public static Path defaultDir() {
        return Path.of(System.getProperty("user.home"), "Braizytojas", "Dizainų katalogas");
    }

    /** Visi katalogo dizainai pagal pavadinimą (neįskaitomi failai praleidžiami). */
    public static List<Entry> list(Path dir) {
        List<Entry> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.getFileName().toString().endsWith("." + EXTENSION)).toList()) {
                try {
                    out.add(new Entry(f, load(f)));
                } catch (IOException | RuntimeException e) {
                    // sugadintas failas – praleidžiamas
                }
            }
        } catch (IOException e) {
            return out;
        }
        out.sort((a, b) -> a.template().name().compareToIgnoreCase(b.template().name()));
        return out;
    }

    /** Įrašo naują dizainą į katalogą (failo vardas – pagal pavadinimą, nesikartojantis); grąžina failą. */
    public static Path add(Path dir, DesignTemplate t) throws IOException {
        Files.createDirectories(dir);
        String base = t.name().replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (base.isEmpty()) base = "Dizainas";
        Path f = dir.resolve(base + "." + EXTENSION);
        for (int i = 2; Files.exists(f); i++) f = dir.resolve(base + " (" + i + ")." + EXTENSION);
        save(t, f);
        return f;
    }

    public static void save(DesignTemplate t, Path file) throws IOException {
        Properties p = new Properties();
        p.setProperty("format", "1");
        p.setProperty("name", t.name());
        p.setProperty("construction", t.construction().name());
        p.setProperty("frame", String.valueOf(t.frame()));
        p.setProperty("bevel", num(t.bevel()));
        p.setProperty("leaf_w", num(t.leafW()));
        p.setProperty("leaf_h", num(t.leafH()));
        p.setProperty("leaf_bottom", num(t.leafBottom()));
        if (!t.inner().isEmpty()) p.setProperty("inner_boards", String.join(";", t.inner().stream().map(InnerBoard::encode).toList()));
        if (!t.flat().isEmpty()) p.setProperty("flat_boards", String.join(",", t.flat().stream().map(Enum::name).sorted().toList()));
        if (!t.fills().isEmpty()) p.setProperty("fills", String.join(",", new TreeSet<>(t.fills()).stream().map(String::valueOf).toList()));
        p.setProperty("design.count", String.valueOf(t.design().size()));
        for (int i = 0; i < t.design().size(); i++) p.setProperty("design." + (i + 1), t.design().get(i).encode());
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            p.store(w, "Duru braizytojo dizainas");
        }
    }

    public static DesignTemplate load(Path file) throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(r);
        }
        List<InnerBoard> inner = new ArrayList<>();
        String ib = p.getProperty("inner_boards", "");
        if (!ib.isBlank()) for (String part : ib.split(";")) inner.add(InnerBoard.decode(part));
        Set<FrameBoard> flat = EnumSet.noneOf(FrameBoard.class);
        String fb = p.getProperty("flat_boards", "");
        if (!fb.isBlank()) for (String part : fb.split(",")) flat.add(FrameBoard.valueOf(part.trim()));
        Set<Integer> fills = new TreeSet<>();
        String fl = p.getProperty("fills", "");
        if (!fl.isBlank()) for (String part : fl.split(",")) fills.add(Integer.parseInt(part.trim()));
        int n = Integer.parseInt(p.getProperty("design.count", "0").trim());
        List<DesignElement> design = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String v = p.getProperty("design." + i);
            if (v != null) design.add(DesignElement.decode(v));
        }
        return new DesignTemplate(p.getProperty("name", file.getFileName().toString()),
                Construction.valueOf(p.getProperty("construction", "DIZAINAS").trim()),
                Boolean.parseBoolean(p.getProperty("frame", "false").trim()), inner, flat,
                number(p, "bevel", 30), number(p, "leaf_w", 834), number(p, "leaf_h", 2039), number(p, "leaf_bottom", 10),
                design, fills);
    }

    private static double number(Properties p, String key, double def) {
        String v = p.getProperty(key);
        return v == null || v.isBlank() ? def : Double.parseDouble(v.trim().replace(',', '.'));
    }

    private static String num(double v) {
        return String.format(Locale.ROOT, "%.1f", v).replace(".0", "");
    }
}
