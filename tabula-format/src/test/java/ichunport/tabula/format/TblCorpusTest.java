package ichunport.tabula.format;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TblCorpusTest {

    private static final Path CORPUS_ZIP_PATH = Paths.get(
            "/Users/s3nku/orca/projects/minecraft-hats-26.3-fabric-update/reference/hats-1.16/src/main/resources/hats.zip"
    );

    @Test
    void roundTripAll488ModelsFromHatsZipCorpus() throws IOException {
        Assumptions.assumeTrue(Files.isRegularFile(CORPUS_ZIP_PATH),
                "Skipping corpus test because reference hats.zip is not present at " + CORPUS_ZIP_PATH);

        int totalTblFiles = 0;
        int passedRoundTrips = 0;

        try (ZipFile hatsZip = new ZipFile(CORPUS_ZIP_PATH.toFile())) {
            Enumeration<? extends ZipEntry> entries = hatsZip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory() || !entry.getName().endsWith(".tbl")) {
                    continue;
                }
                totalTblFiles++;
                String entryName = entry.getName();
                byte[] tblBytes = hatsZip.getInputStream(entry).readAllBytes();

                // 1. Read using default TblLimits
                TblReadResult read1 = TblReader.read(new ByteArrayInputStream(tblBytes), entryName);
                TblReadResult.Ok ok1 = assertInstanceOf(TblReadResult.Ok.class, read1,
                        () -> "Failed to read corpus model " + entryName + ": " + read1);
                assertTrue(ok1.warnings().isEmpty(),
                        () -> "Unexpected warnings on corpus model " + entryName + ": " + ok1.warnings());

                TblProject project1 = ok1.project();
                assertNotNull(project1.texture(), () -> "Corpus model missing texture: " + entryName);

                String originalJson = TblRoundTripTest.extractZipEntryAsString(tblBytes, "model.json");
                JsonElement originalTree = JsonParser.parseString(originalJson);

                // 2. Write out
                ByteArrayOutputStream writtenOut = new ByteArrayOutputStream();
                TblWriter.write(project1, writtenOut);
                byte[] writtenBytes = writtenOut.toByteArray();

                String writtenJson = TblRoundTripTest.extractZipEntryAsString(writtenBytes, "model.json");
                JsonElement writtenTree = JsonParser.parseString(writtenJson);
                assertEquals(originalTree, writtenTree, () -> "Canonical JSON mismatch on " + entryName);

                // 3. Re-read
                TblReadResult read2 = TblReader.read(new ByteArrayInputStream(writtenBytes), entryName);
                TblReadResult.Ok ok2 = assertInstanceOf(TblReadResult.Ok.class, read2,
                        () -> "Failed to re-read written corpus model " + entryName + ": " + read2);
                assertEquals(project1, ok2.project(), () -> "Project record mismatch on " + entryName);
                assertArrayEquals(project1.texture().bytes(), ok2.project().texture().bytes(),
                        () -> "Texture bytes mismatch on " + entryName);

                passedRoundTrips++;
            }
        }

        System.out.println("Corpus round-trip result: " + passedRoundTrips + "/" + totalTblFiles + " models passed");
        assertEquals(488, totalTblFiles, "Expected 488 .tbl files in hats.zip");
        assertEquals(488, passedRoundTrips, "Expected 488/488 .tbl models to round-trip cleanly");
    }
}
