package lt.duru.braizytojas.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;

import lt.duru.braizytojas.io.ProjectFile;
import lt.duru.braizytojas.model.Order;

/** Komercinis pasiūlymas Word dokumentu: taisyklingas .docx su visomis dalimis. */
class WordOfferTest {
    @Test
    void pasiulymasWord() throws Exception {
        Order o = ProjectFile.loadOrder(Path.of("pavyzdziai", "uzsakymas-3536.durys")).order();
        Map<String, byte[]> parts = new HashMap<>();
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(WordOffer.build(o)))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null;) parts.put(e.getName(), z.readAllBytes());
        }
        for (String p : new String[] {"[Content_Types].xml", "_rels/.rels", "word/document.xml", "word/_rels/document.xml.rels",
            "word/styles.xml", "word/footer1.xml"}) {
            assertTrue(parts.containsKey(p), p);
            if (p.endsWith(".xml") || p.endsWith(".rels")) {
                DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(parts.get(p)));
            }
        }
        String doc = new String(parts.get("word/document.xml"), StandardCharsets.UTF_8);
        assertTrue(doc.contains("KOMERCINIS PASIŪLYMAS"));
        assertTrue(doc.contains("Pasiūlymo nr. 3536"));
        assertTrue(doc.contains("IŠ VISO SU PVM:"));
        assertTrue(doc.contains("VD6 – "));
        // Logotipas, sertifikatai, QR ir 6 durų eskizai
        assertEquals(3 + 6, parts.keySet().stream().filter(k -> k.startsWith("word/media/")).count());
        String rels = new String(parts.get("word/_rels/document.xml.rels"), StandardCharsets.UTF_8);
        for (int i = 1; i <= 9; i++) assertTrue(rels.contains("media/image" + i + ".png") && doc.contains("rIdImg" + i + "\""), "paveikslas " + i);
        assertTrue(new String(parts.get("word/footer1.xml"), StandardCharsets.UTF_8).contains("www.varkojis.com"));
    }
}
