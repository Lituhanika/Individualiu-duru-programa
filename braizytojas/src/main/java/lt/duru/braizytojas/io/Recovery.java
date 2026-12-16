package lt.duru.braizytojas.io;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import lt.duru.braizytojas.model.Order;

/**
 * Automatinės neišsaugoto darbo kopijos. Naudotojo projekto failas neliečiamas: kopija rašoma į atskirą aplanką ir
 * pašalinama, kai projektas išsaugomas ar programa tvarkingai uždaroma. Po avarijos likusi kopija siūloma atkurti.
 *
 * <p>Kiekviena veikianti programa turi savo kopiją ir užrakintą {@code *.lock} failą, todėl kitos tuo pat metu
 * atidarytos programos kopija nelaikoma likusia po avarijos.
 */
public final class Recovery {
    private final Path dir;
    private final String id = UUID.randomUUID().toString();
    private FileChannel channel;
    private FileLock lock;
    private Order last;
    private Path lastFile;

    /** Po avarijos likusi kopija: failas, pradinis projekto failas ({@code null} – nebuvo išsaugotas) ir laikas. */
    public record Copy(Path path, Path original, FileTime time) {
    }

    public Recovery(Path dir) {
        this.dir = dir;
    }

    /** Numatytasis kopijų aplankas. */
    public static Path defaultDir() {
        return Path.of(System.getProperty("user.home"), "Braizytojas", "Automatines kopijos");
    }

    /** Įrašo kopiją, jei projektas nuo paskutinės kopijos pasikeitė; grąžina, ar įrašyta. */
    public boolean update(Order o, Path file) throws IOException {
        if (o.equals(last) && java.util.Objects.equals(file, lastFile)) return false;
        Files.createDirectories(dir);
        if (lock == null) {
            channel = FileChannel.open(dir.resolve(id + ".lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            lock = channel.tryLock();
        }
        Files.writeString(info(id), file == null ? "" : file.toAbsolutePath().toString(), StandardCharsets.UTF_8);
        ProjectFile.saveOrder(o, copy(id));
        last = o.copy();
        lastFile = file;
        return true;
    }

    /** Pašalina šios programos kopiją (projektas išsaugotas arba pakeitimų sąmoningai atsisakyta). */
    public void clear() {
        last = null;
        lastFile = null;
        delete(copy(id));
        delete(info(id));
        try {
            if (channel != null) channel.close(); // kartu atleidžiamas ir užraktas
        } catch (IOException e) {
            // užraktas atsilaisvins uždarius programą
        }
        channel = null;
        lock = null;
        delete(dir.resolve(id + ".lock"));
    }

    /** Kopijos, likusios po netvarkingo uždarymo (naujausia – pirma). */
    public List<Copy> orphans() {
        List<Copy> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith("." + ProjectFile.EXTENSION)).toList()) {
                String name = f.getFileName().toString();
                String other = name.substring(0, name.length() - ProjectFile.EXTENSION.length() - 1);
                if (other.equals(id) || active(other)) continue;
                String original = Files.exists(info(other)) ? Files.readString(info(other), StandardCharsets.UTF_8).trim() : "";
                out.add(new Copy(f, original.isEmpty() ? null : Path.of(original), Files.getLastModifiedTime(f)));
            }
        } catch (IOException | RuntimeException e) {
            return out;
        }
        out.sort((a, b) -> b.time().compareTo(a.time()));
        return out;
    }

    /** Pašalina po avarijos likusią kopiją. */
    public void discard(Copy c) {
        String name = c.path().getFileName().toString();
        String other = name.substring(0, name.length() - ProjectFile.EXTENSION.length() - 1);
        delete(c.path());
        delete(info(other));
        delete(dir.resolve(other + ".lock"));
    }

    /** Ar kopiją tebenaudoja veikianti programa. */
    private boolean active(String other) {
        Path l = dir.resolve(other + ".lock");
        if (!Files.exists(l)) return false;
        try (FileChannel ch = FileChannel.open(l, StandardOpenOption.WRITE); FileLock got = ch.tryLock()) {
            return got == null;
        } catch (IOException | OverlappingFileLockException e) {
            return true;
        }
    }

    private Path copy(String name) {
        return dir.resolve(name + "." + ProjectFile.EXTENSION);
    }

    private Path info(String name) {
        return dir.resolve(name + ".info");
    }

    private static void delete(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            // liks iki kito karto
        }
    }
}
