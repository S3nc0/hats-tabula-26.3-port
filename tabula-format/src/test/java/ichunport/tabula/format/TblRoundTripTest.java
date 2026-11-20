package ichunport.tabula.format;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TblRoundTripTest {

    static Path fixturesRoot() throws URISyntaxException {
        URL url = TblRoundTripTest.class.getResource("/fixtures");
        assertNotNull(url, "fixtures resource directory must exist");
        return Paths.get(url.toURI());
    }

    static Stream<Path> fixturePaths() throws IOException, URISyntaxException {
        Path root = fixturesRoot();
        try (Stream<Path> walk = Files.walk(root)) {
            List<Path> files = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".tbl"))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
            assertEquals(26, files.size(), "Expected 26 fixture .tbl files (25 base + PlumBob.tbl)");
            return files.stream();
        }
    }

    @ParameterizedTest(name = "{index}: {0}")
    @MethodSource("fixturePaths")
    void roundTripFixturePreservesRecordAndCanonicalJson(Path fixturePath) throws IOException {
        // 1. Read original fixture
        TblReadResult firstResult = TblReader.read(fixturePath);
        TblReadResult.Ok firstOk = assertInstanceOf(TblReadResult.Ok.class, firstResult,
                () -> "Failed to read fixture " + fixturePath + ": " + firstResult);
        assertTrue(firstOk.warnings().isEmpty(),
                () -> "Expected zero warnings on valid fixture " + fixturePath + ", got: " + firstOk.warnings());
        TblProject firstProject = firstOk.project();
        assertNotNull(firstProject.texture(), "All 26 fixtures have a texture.png");

        // Extract original raw model.json from the fixture zip
        String originalJsonStr = extractZipEntryAsString(Files.readAllBytes(fixturePath), "model.json");
        JsonElement originalJsonTree = JsonParser.parseString(originalJsonStr);

        // 2. Write out via TblWriter
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TblWriter.write(firstProject, out);
        byte[] writtenZipBytes = out.toByteArray();

        // Check deterministic ZIP entry order: model.json first, then texture.png
        List<String> writtenEntries = listZipEntryNames(writtenZipBytes);
        assertEquals(List.of("model.json", "texture.png"), writtenEntries,
                "TblWriter must write model.json and texture.png in deterministic order");

        // Compare written JSON tree and string with original
        String writtenJsonStr = extractZipEntryAsString(writtenZipBytes, "model.json");
        JsonElement writtenJsonTree = JsonParser.parseString(writtenJsonStr);
        assertEquals(originalJsonTree, writtenJsonTree, "Canonical JSON tree mismatch for " + fixturePath);
        assertEquals(originalJsonStr, writtenJsonStr, "Exact JSON string mismatch for " + fixturePath);

        // 3. Re-read written bytes
        TblReadResult secondResult = TblReader.read(new ByteArrayInputStream(writtenZipBytes), fixturePath.getFileName().toString());
        TblReadResult.Ok secondOk = assertInstanceOf(TblReadResult.Ok.class, secondResult);
        TblProject secondProject = secondOk.project();

        // Compare full immutable records (includes notes order, parts order, boxes order, texture bytes & dims)
        assertEquals(firstProject, secondProject, "Round-trip TblProject record mismatch for " + fixturePath);
        assertArrayEquals(firstProject.texture().bytes(), secondProject.texture().bytes());
    }

    @Test
    void unknownJsonFieldsArePreservedLosslesslyInRoundTrip() throws IOException {
        Path templatePath;
        try {
            templatePath = fixturesRoot().resolve("HatTemplate.tbl");
        } catch (URISyntaxException e) {
            throw new IOException(e);
        }

        TblReadResult.Ok ok = assertInstanceOf(TblReadResult.Ok.class, TblReader.read(templatePath));
        JsonObject rootObj = TblWriter.toJsonObject(ok.project());
        rootObj.addProperty("customRootFlag", "preserved-value");
        rootObj.addProperty("customRootNum", 42);

        JsonObject firstPart = rootObj.getAsJsonArray("parts").get(0).getAsJsonObject();
        firstPart.addProperty("customPartTag", true);

        JsonObject firstBox = firstPart.getAsJsonArray("boxes").get(0).getAsJsonObject();
        firstBox.addProperty("customBoxTag", "voxel-extra");

        byte[] customTbl = buildTblZip(rootObj.toString().getBytes(StandardCharsets.UTF_8), ok.project().texture().bytes());

        TblReadResult.Ok read1 = assertInstanceOf(TblReadResult.Ok.class,
                TblReader.read(new ByteArrayInputStream(customTbl), "custom.tbl"));
        assertEquals("preserved-value", read1.project().unknownFields().get("customRootFlag").getAsString());
        assertEquals(42, read1.project().unknownFields().get("customRootNum").getAsInt());
        assertTrue(read1.project().parts().getFirst().unknownFields().get("customPartTag").getAsBoolean());
        assertEquals("voxel-extra",
                read1.project().parts().getFirst().boxes().getFirst().unknownFields().get("customBoxTag").getAsString());

        ByteArrayOutputStream rewritten = new ByteArrayOutputStream();
        TblWriter.write(read1.project(), rewritten);

        TblReadResult.Ok read2 = assertInstanceOf(TblReadResult.Ok.class,
                TblReader.read(new ByteArrayInputStream(rewritten.toByteArray()), "custom-rewritten.tbl"));
        assertEquals(read1.project(), read2.project());
        assertEquals(
                JsonParser.parseString(rootObj.toString()),
                JsonParser.parseString(TblWriter.toJsonString(read2.project()))
        );
    }

    @Test
    void hdTextureFixturePlumBobLoadsWith2048x1024PngAnd64x32Uv() throws Exception {
        Path plumBobPath = fixturesRoot().resolve("PlumBob.tbl");
        TblReadResult result = TblReader.read(plumBobPath);
        TblReadResult.Ok ok = assertInstanceOf(TblReadResult.Ok.class, result);
        assertTrue(ok.warnings().isEmpty(), "PlumBob is 32x integer scale with same 2:1 aspect, so 0 warnings expected");
        assertEquals(64, ok.project().texWidth());
        assertEquals(32, ok.project().texHeight());
        assertNotNull(ok.project().texture());
        assertEquals(2048, ok.project().texture().width());
        assertEquals(1024, ok.project().texture().height());
    }

    static byte[] buildTblZip(byte[] modelJson, byte[] texturePng) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            if (modelJson != null) {
                zos.putNextEntry(new ZipEntry("model.json"));
                zos.write(modelJson);
                zos.closeEntry();
            }
            if (texturePng != null) {
                zos.putNextEntry(new ZipEntry("texture.png"));
                zos.write(texturePng);
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }

    static String extractZipEntryAsString(byte[] zipBytes, String targetEntry) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (targetEntry.equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError("Entry " + targetEntry + " not found in zip");
    }

    static List<String> listZipEntryNames(byte[] zipBytes) throws IOException {
        List<String> names = new ArrayList<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                names.add(entry.getName());
            }
        }
        return names;
    }

    /** The same project always gives the same .tbl bytes: entries carry {@link TblWriter#FIXED_TIME}, not the clock. */
    @Test
    void writingIsDeterministic() throws IOException, URISyntaxException, InterruptedException {
        List<Path> fixtures = fixturePaths().toList();
        List<byte[]> first = new ArrayList<>();
        for (Path fixture : fixtures) {
            first.add(write(((TblReadResult.Ok) TblReader.read(fixture)).project()));
        }
        Thread.sleep(2100); // zip times have 2 s resolution; a clock-based timestamp would differ now
        for (int i = 0; i < fixtures.size(); i++) {
            byte[] again = write(((TblReadResult.Ok) TblReader.read(fixtures.get(i))).project());
            assertArrayEquals(first.get(i), again, "Two writes differ for " + fixtures.get(i));
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(again))) {
                for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                    assertEquals(TblWriter.FIXED_TIME, e.getTimeLocal(), e.getName() + " timestamp in " + fixtures.get(i));
                }
            }
        }
    }

    private static byte[] write(TblProject project) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        TblWriter.write(project, out);
        return out.toByteArray();
    }
}
