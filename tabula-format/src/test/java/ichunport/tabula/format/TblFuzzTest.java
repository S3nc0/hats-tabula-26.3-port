package ichunport.tabula.format;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;

class TblFuzzTest {

    private static final long SEED = 0x544142554C415F35L; // "TABULA_5"
    private static final int TOTAL_ITERATIONS = 6_000;

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void seededFuzzingNeverThrowsAndCompletesWithinTimeLimit() throws Exception {
        List<Path> fixturePaths = TblRoundTripTest.fixturePaths().toList();
        List<byte[]> rawFixtures = new ArrayList<>(fixturePaths.size());
        List<byte[]> rawJsonPayloads = new ArrayList<>(fixturePaths.size());
        List<byte[]> rawPngPayloads = new ArrayList<>(fixturePaths.size());

        for (Path p : fixturePaths) {
            byte[] zipBytes = Files.readAllBytes(p);
            rawFixtures.add(zipBytes);
            String json = TblRoundTripTest.extractZipEntryAsString(zipBytes, "model.json");
            rawJsonPayloads.add(json.getBytes(StandardCharsets.UTF_8));
            TblReadResult.Ok ok = (TblReadResult.Ok) TblReader.read(new ByteArrayInputStream(zipBytes), p.getFileName().toString());
            rawPngPayloads.add(ok.project().texture().bytes());
        }

        Random rng = new Random(SEED);

        // 4,500 iterations mutating raw ZIP container bytes (bit flips, truncations, slices, insertions, random noise)
        for (int i = 0; i < 4_500; i++) {
            byte[] base = rawFixtures.get(rng.nextInt(rawFixtures.size()));
            byte[] mutated = mutateBytes(base, rng);
            TblReadResult result = TblReader.read(new ByteArrayInputStream(mutated), "fuzz-zip-" + i + ".tbl");
            assertNotNull(result);
        }

        // 1,500 iterations mutating inner model.json and texture.png payloads inside a valid ZIP wrapper
        for (int i = 0; i < 1_500; i++) {
            int idx = rng.nextInt(rawJsonPayloads.size());
            byte[] jsonBytes = rawJsonPayloads.get(idx);
            byte[] pngBytes = rawPngPayloads.get(idx);

            if (rng.nextBoolean()) {
                jsonBytes = mutateBytes(jsonBytes, rng);
            } else {
                pngBytes = mutateBytes(pngBytes, rng);
            }

            byte[] zipBytes = TblRoundTripTest.buildTblZip(jsonBytes, pngBytes);
            TblReadResult result = TblReader.read(new ByteArrayInputStream(zipBytes), "fuzz-inner-" + i + ".tbl");
            assertNotNull(result);
        }
    }

    private static byte[] mutateBytes(byte[] src, Random rng) {
        int strategy = rng.nextInt(5);
        switch (strategy) {
            case 0 -> {
                // Single or multi-byte random bit flips
                byte[] copy = src.clone();
                if (copy.length == 0) return copy;
                int flips = 1 + rng.nextInt(Math.min(16, copy.length));
                for (int i = 0; i < flips; i++) {
                    int pos = rng.nextInt(copy.length);
                    copy[pos] ^= (byte) (1 << rng.nextInt(8));
                }
                return copy;
            }
            case 1 -> {
                // Random truncation
                int newLen = src.length == 0 ? 0 : rng.nextInt(src.length);
                byte[] truncated = new byte[newLen];
                System.arraycopy(src, 0, truncated, 0, newLen);
                return truncated;
            }
            case 2 -> {
                // Overwrite a random chunk with random bytes
                byte[] copy = src.clone();
                if (copy.length == 0) return copy;
                int start = rng.nextInt(copy.length);
                int len = 1 + rng.nextInt(Math.min(32, copy.length - start));
                for (int i = 0; i < len; i++) {
                    copy[start + i] = (byte) rng.nextInt(256);
                }
                return copy;
            }
            case 3 -> {
                // Delete or duplicate a slice
                if (src.length < 4) return src.clone();
                int cut = rng.nextInt(src.length);
                int len = rng.nextInt(Math.min(64, src.length - cut));
                byte[] out = new byte[src.length - len];
                System.arraycopy(src, 0, out, 0, cut);
                System.arraycopy(src, cut + len, out, cut, src.length - cut - len);
                return out;
            }
            default -> {
                // Pure random byte array
                byte[] randomBytes = new byte[rng.nextInt(256)];
                rng.nextBytes(randomBytes);
                return randomBytes;
            }
        }
    }
}
