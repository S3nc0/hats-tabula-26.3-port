package ichunport.tabula.format;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TblHardeningTest {

    private static final String MINIMAL_VALID_V5_JSON = """
            {
              "author": "test",
              "projVersion": 5,
              "notes": [],
              "scaleX": 1.0,
              "scaleY": 1.0,
              "scaleZ": 1.0,
              "texWidth": 64,
              "texHeight": 32,
              "parts": [],
              "partCountProjectLife": 0,
              "identifier": "12345678901234567890",
              "name": "TestModel"
            }
            """;

    private static byte[] makePngHeader(int width, int height) {
        ByteBuffer buf = ByteBuffer.allocate(33);
        buf.put(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A});
        buf.putInt(13); // IHDR length
        buf.put("IHDR".getBytes(StandardCharsets.US_ASCII));
        buf.putInt(width);
        buf.putInt(height);
        buf.put((byte) 8); // bit depth
        buf.put((byte) 6); // color type RGBA
        buf.put((byte) 0);
        buf.put((byte) 0);
        buf.put((byte) 0);
        buf.putInt(0); // dummy CRC
        return buf.array();
    }

    private static byte[] makeZipWithEntries(Map<String, byte[]> entries) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue());
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../model.json",
            "foo/../model.json",
            "./model.json",
            "/model.json",
            "/etc/passwd",
            "C:/model.json",
            "C:\\model.json",
            "subdir\\model.json",
            "foo//model.json"
    })
    void rejectsZipSlipEntryNames(String badEntryName) throws IOException {
        byte[] zip = makeZipWithEntries(Map.of(
                badEntryName, MINIMAL_VALID_V5_JSON.getBytes(StandardCharsets.UTF_8)
        ));
        TblReadResult res = assertDoesNotThrow(() ->
                TblReader.read(new ByteArrayInputStream(zip), "zipslip.tbl"));
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("invalid ZIP entry name"),
                () -> "Expected zip-slip rejection reason, got: " + failed.reason());
    }

    @Test
    void rejectsEntryExceedingMaxEntryBytesWhileStreaming() throws IOException {
        TblLimits customLimits = new TblLimits(1024, 10_000, 10, 500, 10, 1024, 2048);
        byte[] oversizedData = new byte[2048];
        byte[] zip = makeZipWithEntries(Map.of(
                "model.json", oversizedData
        ));
        TblReadResult res = assertDoesNotThrow(() ->
                TblReader.read(new ByteArrayInputStream(zip), "entrybomb.tbl", customLimits));
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("exceeds maximum uncompressed entry size"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void rejectsArchiveExceedingMaxTotalUncompressedBytes() throws IOException {
        TblLimits customLimits = new TblLimits(2000, 3000, 10, 500, 10, 1024, 2048);
        byte[] zip = makeZipWithEntries(Map.of(
                "entry1.png", new byte[1800],
                "entry2.png", new byte[1800]
        ));
        TblReadResult res = assertDoesNotThrow(() ->
                TblReader.read(new ByteArrayInputStream(zip), "totalbomb.tbl", customLimits));
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("total uncompressed archive size exceeds maximum allowed"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void rejectsArchiveExceedingMaxEntryCount() throws IOException {
        TblLimits customLimits = new TblLimits(50_000, 500_000, 3, 500, 10, 1024, 2048);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            for (int i = 0; i < 4; i++) {
                zos.putNextEntry(new ZipEntry("file" + i + ".txt"));
                zos.write((byte) 'a');
                zos.closeEntry();
            }
        }
        TblReadResult res = assertDoesNotThrow(() ->
                TblReader.read(new ByteArrayInputStream(baos.toByteArray()), "manyentries.tbl", customLimits));
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("ZIP entry count exceeds maximum allowed"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void rejectsPartsAndBoxesExceedingMaxCount() throws IOException {
        TblLimits customLimits = new TblLimits(
                TblLimits.DEFAULT_MAX_ENTRY_BYTES,
                TblLimits.DEFAULT_MAX_TOTAL_BYTES,
                TblLimits.DEFAULT_MAX_ENTRIES,
                3, // max 3 parts+boxes
                10,
                1024,
                2048
        );
        // 2 parts, each with 1 box = 4 parts+boxes (> 3)
        String json = """
                {
                  "projVersion": 5,
                  "texWidth": 64,
                  "texHeight": 32,
                  "parts": [
                    { "name": "p1", "identifier": "id1", "boxes": [ { "name": "b1", "identifier": "bid1" } ], "children": [] },
                    { "name": "p2", "identifier": "id2", "boxes": [ { "name": "b2", "identifier": "bid2" } ], "children": [] }
                  ]
                }
                """;
        byte[] zip = TblRoundTripTest.buildTblZip(json.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult res = TblReader.read(new ByteArrayInputStream(zip), "tooManyParts.tbl", customLimits);
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("total parts + boxes count exceeds maximum allowed"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void rejectsPartHierarchyExceedingMaxDepth() throws IOException {
        // Build depth 11 hierarchy (default maxDepth is 10)
        StringBuilder sb = new StringBuilder();
        sb.append("{\"projVersion\":5,\"texWidth\":64,\"texHeight\":32,\"parts\":[");
        int depth = 11;
        for (int i = 1; i <= depth; i++) {
            sb.append("{\"name\":\"p").append(i).append("\",\"identifier\":\"id").append(i).append("\",\"boxes\":[],\"children\":[");
        }
        for (int i = 1; i <= depth; i++) {
            sb.append("]}");
        }
        sb.append("]}");

        byte[] zip = TblRoundTripTest.buildTblZip(sb.toString().getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult res = TblReader.read(new ByteArrayInputStream(zip), "deep.tbl");
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(failed.reason().contains("part nesting depth 11 exceeds maximum allowed (10)"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void rejectsDeepJsonNestingAndCatchesStackOverflowErrorWhileRethrowingOtherVmErrors() throws IOException {
        // 1. 10,000 nested JSON arrays: Gson 2.14.0's JsonReader nesting limit (or recursive walk) rejects it;
        // either way TblReader must return Failed without throwing.
        int nesting = 10_000;
        StringBuilder sb = new StringBuilder("{\"projVersion\":5,\"extra\":");
        sb.append("[".repeat(nesting));
        sb.append("1");
        sb.append("]".repeat(nesting));
        sb.append("}");

        byte[] zip = TblRoundTripTest.buildTblZip(sb.toString().getBytes(StandardCharsets.UTF_8), null);
        TblReadResult res = assertDoesNotThrow(() ->
                TblReader.read(new ByteArrayInputStream(zip), "stackoverflow.tbl"));
        assertInstanceOf(TblReadResult.Failed.class, res);

        // 2. Direct StackOverflowError thrown during reading is caught and converted to Failed
        java.io.InputStream soeStream = new java.io.InputStream() {
            @Override
            public int read() {
                throw new StackOverflowError("simulated deep recursion");
            }
        };
        TblReadResult soeResult = assertDoesNotThrow(() ->
                TblReader.read(soeStream, "direct-soe.tbl"));
        TblReadResult.Failed soeFailed = assertInstanceOf(TblReadResult.Failed.class, soeResult);
        assertTrue(soeFailed.reason().contains("StackOverflowError"),
                () -> "Expected StackOverflowError in failure reason, got: " + soeFailed.reason());

        // 3. Other VirtualMachineError subclasses (e.g. OutOfMemoryError) are rethrown and not swallowed
        java.io.InputStream oomStream = new java.io.InputStream() {
            @Override
            public int read() {
                throw new OutOfMemoryError("simulated OOM");
            }
        };
        org.junit.jupiter.api.Assertions.assertThrows(OutOfMemoryError.class, () ->
                TblReader.read(oomStream, "oom.tbl"));
    }

    @Test
    void rejectsJsonUvTextureDimensionsOutOfRange() throws IOException {
        String jsonOversized = """
                {
                  "projVersion": 5,
                  "texWidth": 1025,
                  "texHeight": 32,
                  "parts": []
                }
                """;
        byte[] zip1 = TblRoundTripTest.buildTblZip(jsonOversized.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult.Failed failed1 = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(zip1), "uv_oversized.tbl"));
        assertTrue(failed1.reason().contains("texWidth out of allowed range [1, 1024]: 1025"),
                () -> "Unexpected failure reason: " + failed1.reason());

        String jsonZero = """
                {
                  "projVersion": 5,
                  "texWidth": 64,
                  "texHeight": 0,
                  "parts": []
                }
                """;
        byte[] zip2 = TblRoundTripTest.buildTblZip(jsonZero.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult.Failed failed2 = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(zip2), "uv_zero.tbl"));
        assertTrue(failed2.reason().contains("texHeight out of allowed range [1, 1024]: 0"),
                () -> "Unexpected failure reason: " + failed2.reason());
    }

    @Test
    void rejectsPngIhdrDimensionsExceedingMaxTexturePixels() throws IOException {
        byte[] zip = TblRoundTripTest.buildTblZip(
                MINIMAL_VALID_V5_JSON.getBytes(StandardCharsets.UTF_8),
                makePngHeader(2049, 1024)
        );
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(zip), "png_oversized.tbl"));
        assertTrue(failed.reason().contains("texture.png IHDR width out of allowed range [1, 2048]: 2049"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void allowsNonPowerOfTwoTextureDimensionsAndWarnsOnAspectMismatch() throws IOException {
        String json = """
                {
                  "projVersion": 5,
                  "texWidth": 457,
                  "texHeight": 123,
                  "parts": []
                }
                """;
        // Matching 457x123 PNG -> Ok with 0 warnings
        byte[] zip1 = TblRoundTripTest.buildTblZip(json.getBytes(StandardCharsets.UTF_8), makePngHeader(457, 123));
        TblReadResult.Ok ok1 = assertInstanceOf(TblReadResult.Ok.class,
                TblReader.read(new ByteArrayInputStream(zip1), "npot.tbl"));
        assertEquals(457, ok1.project().texWidth());
        assertEquals(123, ok1.project().texHeight());
        assertTrue(ok1.warnings().isEmpty());

        // Mismatched aspect ratio PNG (100x100 vs 457x123) -> Ok with warning
        byte[] zip2 = TblRoundTripTest.buildTblZip(json.getBytes(StandardCharsets.UTF_8), makePngHeader(100, 100));
        TblReadResult.Ok ok2 = assertInstanceOf(TblReadResult.Ok.class,
                TblReader.read(new ByteArrayInputStream(zip2), "aspect_mismatch.tbl"));
        assertEquals(1, ok2.warnings().size());
        assertTrue(ok2.warnings().getFirst().contains("not an integer multiple with matching aspect ratio"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"projVersion\":5,\"scaleX\":NaN,\"parts\":[]}",
            "{\"projVersion\":5,\"scaleY\":Infinity,\"parts\":[]}",
            "{\"projVersion\":5,\"scaleZ\":-Infinity,\"parts\":[]}",
            "{\"projVersion\":5,\"parts\":[{\"rotPX\":NaN,\"boxes\":[],\"children\":[]}]}",
            "{\"projVersion\":5,\"parts\":[{\"rotAY\":Infinity,\"boxes\":[],\"children\":[]}]}",
            "{\"projVersion\":5,\"parts\":[{\"boxes\":[{\"posX\":NaN}],\"children\":[]}]}",
            "{\"projVersion\":5,\"parts\":[{\"boxes\":[{\"expandZ\":-Infinity}],\"children\":[]}]}"
    })
    void rejectsNaNAndInfinityWithFieldPath(String badJson) throws IOException {
        byte[] zip = TblRoundTripTest.buildTblZip(badJson.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult res = TblReader.read(new ByteArrayInputStream(zip), "nan_inf.tbl");
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertTrue(
                failed.reason().contains("scaleX")
                        || failed.reason().contains("scaleY")
                        || failed.reason().contains("scaleZ")
                        || failed.reason().contains("parts[0].rotPX")
                        || failed.reason().contains("parts[0].rotAY")
                        || failed.reason().contains("parts[0].boxes[0].posX")
                        || failed.reason().contains("parts[0].boxes[0].expandZ"),
                () -> "Expected field path in failure reason, got: " + failed.reason()
        );
    }

    @Test
    void rejectsNegativeBoxDimensionsWithFieldPath() throws IOException {
        String badJson = """
                {
                  "projVersion": 5,
                  "parts": [
                    {
                      "boxes": [
                        { "dimX": 4.0, "dimY": -0.5, "dimZ": 4.0 }
                      ],
                      "children": []
                    }
                  ]
                }
                """;
        byte[] zip = TblRoundTripTest.buildTblZip(badJson.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(zip), "neg_dim.tbl"));
        assertTrue(failed.reason().contains("parts[0].boxes[0].dimY must be non-negative"),
                () -> "Unexpected failure reason: " + failed.reason());
    }

    @Test
    void missingTextureReturnsOkWithWarning() throws IOException {
        byte[] zip = TblRoundTripTest.buildTblZip(MINIMAL_VALID_V5_JSON.getBytes(StandardCharsets.UTF_8), null);
        TblReadResult res = TblReader.read(new ByteArrayInputStream(zip), "notexture.tbl");
        TblReadResult.Ok ok = assertInstanceOf(TblReadResult.Ok.class, res);
        assertNull(ok.project().texture());
        assertEquals(1, ok.warnings().size());
        assertTrue(ok.warnings().getFirst().contains("Missing texture.png"));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 6, 0, -1})
    void rejectsUnsupportedProjVersionWithExactMessage(int version) throws IOException {
        String json = "{\"projVersion\":" + version + ",\"parts\":[]}";
        byte[] zip = TblRoundTripTest.buildTblZip(json.getBytes(StandardCharsets.UTF_8), makePngHeader(64, 32));
        TblReadResult res = TblReader.read(new ByteArrayInputStream(zip), "v" + version + ".tbl");
        TblReadResult.Failed failed = assertInstanceOf(TblReadResult.Failed.class, res);
        assertEquals("unsupported projVersion " + version + "; legacy import is TAB-08, later", failed.reason());
    }

    @Test
    void rejectsCorruptZipMissingModelJsonAndInvalidPng() throws IOException {
        // Non-zip bytes
        TblReadResult.Failed nonZip = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream("not a zip".getBytes(StandardCharsets.UTF_8)), "raw.tbl"));
        assertTrue(nonZip.reason().contains("not a valid ZIP archive"));

        // Missing model.json
        byte[] noModelZip = makeZipWithEntries(Map.of("texture.png", makePngHeader(64, 32)));
        TblReadResult.Failed noModel = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(noModelZip), "nomodel.tbl"));
        assertTrue(noModel.reason().contains("missing model.json"));

        // Corrupt PNG bytes
        byte[] badPngZip = TblRoundTripTest.buildTblZip(
                MINIMAL_VALID_V5_JSON.getBytes(StandardCharsets.UTF_8),
                "not a valid png file at all!!".getBytes(StandardCharsets.UTF_8)
        );
        TblReadResult.Failed badPng = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(new ByteArrayInputStream(badPngZip), "badpng.tbl"));
        assertTrue(badPng.reason().contains("texture.png"));

        // Non-existent Path
        TblReadResult.Failed missingPath = assertInstanceOf(TblReadResult.Failed.class,
                TblReader.read(Path.of("/nonexistent/path/to/missing.tbl")));
        assertTrue(missingPath.reason().contains("does not exist"));
    }
}
