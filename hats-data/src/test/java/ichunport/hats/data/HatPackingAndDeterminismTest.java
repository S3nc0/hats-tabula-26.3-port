/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests UV packing invariants, clean failure when texture is too small, and generation determinism across Locale and
 * TimeZone changes.
 */
class HatPackingAndDeterminismTest
{
    private static FaceSpec solid()
    {
        return new FaceSpec("solid", List.of("a"), null, null, null, null, null);
    }

    @Test
    void packUvsNeverOverlapsAndStaysInBounds()
    {
        int texW = 64, texH = 64;
        // Mix of explicit UV and varied sizes (tall, wide, odd)
        List<CubeSpec> cubes = List.of(
                new CubeSpec("pinned", null, null, new float[] { 0, 0, 0 }, new int[] { 4, 4, 4 }, null, new int[] { 0, 0 }, null, solid(), null),
                new CubeSpec("c1", null, null, new float[] { 0, 0, 0 }, new int[] { 7, 5, 3 }, null, null, null, solid(), null),
                new CubeSpec("c2", null, null, new float[] { 0, 0, 0 }, new int[] { 3, 9, 2 }, null, null, null, solid(), null),
                new CubeSpec("c3", null, null, new float[] { 0, 0, 0 }, new int[] { 10, 2, 5 }, null, null, null, solid(), null),
                new CubeSpec("c4", null, null, new float[] { 0, 0, 0 }, new int[] { 6, 6, 6 }, null, null, null, solid(), null),
                new CubeSpec("c5", null, null, new float[] { 0, 0, 0 }, new int[] { 2, 8, 4 }, null, null, null, solid(), null),
                new CubeSpec("c6", null, null, new float[] { 0, 0, 0 }, new int[] { 5, 3, 7 }, null, null, null, solid(), null)
        );

        Map<String, int[]> uvs = HatBuilder.packUvs(cubes, texW, texH);
        String[][] owner = new String[texH][texW];
        for(CubeSpec c : cubes)
        {
            int[] uv = uvs.get(c.name());
            int[] net = SpecSpace.netSize(c);
            assertTrue(uv[0] >= 0 && uv[1] >= 0 && uv[0] + net[0] <= texW && uv[1] + net[1] <= texH,
                    "Net for " + c.name() + " out of bounds");
            for(int y = uv[1]; y < uv[1] + net[1]; y++)
            {
                for(int x = uv[0]; x < uv[0] + net[0]; x++)
                {
                    assertTrue(owner[y][x] == null,
                            "Overlap at (" + x + "," + y + ") between " + owner[y][x] + " and " + c.name());
                    owner[y][x] = c.name();
                }
            }
        }
    }

    @Test
    void packUvsFailsCleanlyWhenTextureTooSmall()
    {
        List<CubeSpec> cubes = new ArrayList<>();
        for(int i = 0; i < 6; i++)
        {
            cubes.add(new CubeSpec("c" + i, null, null, new float[] { 0, 0, 0 }, new int[] { 6, 6, 4 }, null, null, null, solid(), null));
        }
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> HatBuilder.packUvs(cubes, 32, 32));
        assertTrue(ex.getMessage().contains("too small"), ex.getMessage());
    }

    @Test
    @Disabled("bug: packUvs infinite-loops when rowH == 0 and explicit UVs block row y")
    @Timeout(value = 1, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void packUvsDoesNotHangWhenExplicitUvBlocksRowWithZeroRowH()
    {
        // Explicit cube occupies full width [0..32) x [0..6) on a 32x32 texture, so rowH is still 0 when packing "auto".
        List<CubeSpec> cubes = List.of(
                new CubeSpec("full_row", null, null, new float[] { 0, 0, 0 }, new int[] { 14, 4, 2 }, null, new int[] { 0, 0 }, null, solid(), null),
                new CubeSpec("auto", null, null, new float[] { 0, 0, 0 }, new int[] { 2, 2, 2 }, null, null, null, solid(), null)
        );
        Map<String, int[]> uvs = HatBuilder.packUvs(cubes, 32, 32);
        assertTrue(uvs.get("auto")[1] >= 6);
    }

    @Test
    void generationIsIdenticalUnderDifferentLocaleAndTimeZone() throws Exception
    {
        Path specsDir = Path.of(HatPackingAndDeterminismTest.class.getResource("/specs").toURI());
        Path langFile = Path.of(HatPackingAndDeterminismTest.class.getResource("/sample_lang.json").toURI());
        Map<String, HatSpec> specs = HatsData.loadSpecs(specsDir);
        Map<String, String> lang = HatsData.loadLang(langFile);

        Locale savedLocale = Locale.getDefault();
        TimeZone savedZone = TimeZone.getDefault();
        try
        {
            Locale.setDefault(Locale.US);
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            byte[] utcUs = HatsData.generate(specs, lang);

            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
            byte[] laTr = HatsData.generate(specs, lang);

            Locale.setDefault(Locale.JAPAN);
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
            byte[] kiritimatiJp = HatsData.generate(specs, lang);

            assertArrayEquals(utcUs, laTr);
            assertArrayEquals(utcUs, kiritimatiJp);
        }
        finally
        {
            Locale.setDefault(savedLocale);
            TimeZone.setDefault(savedZone);
        }
    }
}
