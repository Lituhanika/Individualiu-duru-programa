package lt.duru.braizytojas.io;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Saugus failo įrašymas: turinys pirma įrašomas į laikiną failą tame pačiame aplanke, o tada juo pakeičiamas senasis.
 * Jei įrašyti nepavyksta (dingo elektra, trūksta vietos), ankstesnis failas lieka nepaliestas.
 */
final class SafeFile {
    private SafeFile() {
    }

    /** Failo turinio rašymas. */
    interface Content {
        void write(Writer w) throws IOException;
    }

    static void write(Path file, Content content) throws IOException {
        Path target = Files.exists(file) ? file.toRealPath() : file.toAbsolutePath();
        Path tmp = Files.createTempFile(target.getParent(), ".braizytojas", ".tmp");
        try {
            try (FileChannel ch = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                Writer w = new BufferedWriter(new OutputStreamWriter(Channels.newOutputStream(ch), StandardCharsets.UTF_8));
                content.write(w);
                w.flush();
                ch.force(true); // turinys tikrai diske dar prieš pakeičiant senąjį failą
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
