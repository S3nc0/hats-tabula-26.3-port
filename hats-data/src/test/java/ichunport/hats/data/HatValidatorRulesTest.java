/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.AccessorySpec;
import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import ichunport.hats.data.HatSpec.TextureSpec;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies every validator rule in HatValidator fires on a minimal bad spec (one test per rule).
 */
class HatValidatorRulesTest
{
    private static final String GOOD_PATH = "specs/common/good_hat.json";

    private static FaceSpec solidA()
    {
        return new FaceSpec("solid", List.of("a"), null, null, null, null, null);
    }

    private static CubeSpec goodCube(String name)
    {
        return new CubeSpec(name, null, null, new float[] { -2, 0, -2 }, new int[] { 4, 2, 4 }, null, null, null, solidA(), null);
    }

    private static HatSpec goodCommonSpec()
    {
        return new HatSpec(
                "good_hat", "common", null, null,
                "hats_port.hat.good_hat", "hats_port.hat.good_hat.desc",
                new TextureSpec(32, 32, Map.of("a", "#224466", "b", "#88AABB")),
                List.of(goodCube("crown")),
                null
        );
    }

    private static HatSpec goodRareSpec(List<AccessorySpec> accessories)
    {
        List<CubeSpec> cubes = new ArrayList<>();
        for(int i = 0; i < 8; i++)
        {
            cubes.add(new CubeSpec("c" + i, null, null, new float[] { -2, i, -2 }, new int[] { 2, 1, 2 }, null, null, null, solidA(), null));
        }
        return new HatSpec(
                "good_rare", "rare", null, null,
                "hats_port.hat.good_rare", "hats_port.hat.good_rare.desc",
                new TextureSpec(64, 64, Map.of("a", "#224466", "b", "#88AABB", "c", "#AA4422", "d", "#EEDD88")),
                cubes,
                accessories
        );
    }

    private static Map<String, String> goodLang()
    {
        Map<String, String> lang = new HashMap<>();
        lang.put("hats_port.hat.good_hat", "Good Hat");
        lang.put("hats_port.hat.good_hat.desc", "A valid test hat.");
        lang.put("hats_port.hat.good_rare", "Good Rare");
        lang.put("hats_port.hat.good_rare.desc", "A valid rare test hat.");
        lang.put("hats_port.hat.good_acc", "Good Acc");
        return lang;
    }

    private static void assertSingleProblem(String path, HatSpec spec, Map<String, String> lang, Set<String> bundled, String expectedFragment)
    {
        List<String> errors = HatValidator.validate(Map.of(path, spec), lang, bundled);
        assertEquals(1, errors.size(), () -> "Expected 1 error containing '" + expectedFragment + "', got: " + errors);
        assertTrue(errors.getFirst().contains(expectedFragment), () -> "Expected '" + expectedFragment + "' in: " + errors.getFirst());
    }

    @Test
    void baselineMinimalSpecIsValid()
    {
        assertEquals(List.of(), HatValidator.validate(Map.of(GOOD_PATH, goodCommonSpec()), goodLang(), Set.of()));
        assertEquals(List.of(), HatValidator.validate(Map.of("specs/rare/good_rare.json", goodRareSpec(null)), goodLang(), Set.of()));
    }

    @Test
    void invalidIdNotLowerSnakeCase()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec("BadId", g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(), g.cubes(), null);
        assertSingleProblem("specs/common/BadId.json", bad, goodLang(), Set.of(), "id must be lower_snake_case");
    }

    @Test
    void fileNameMustMatchId()
    {
        assertSingleProblem("specs/common/wrong_file.json", goodCommonSpec(), goodLang(), Set.of(), "file name must be good_hat.json");
    }

    @Test
    void unknownTier()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), "mythic", g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "unknown tier 'mythic'");
    }

    @Test
    void specMustLiveInTierFolder()
    {
        assertSingleProblem("specs/rare/good_hat.json", goodCommonSpec(), goodLang(), Set.of(), "spec must live in specs/common/");
    }

    @Test
    void negativeWorth()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), -1, g.nameKey(), g.descriptionKey(), g.texture(), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "worth must not be negative");
    }

    @Test
    void wrongNameKey()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), "hats_port.hat.wrong", g.descriptionKey(), g.texture(), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "lang key must be hats_port.hat.good_hat");
    }

    @Test
    void missingNameKeyInLang()
    {
        Map<String, String> lang = goodLang();
        lang.remove("hats_port.hat.good_hat");
        assertSingleProblem(GOOD_PATH, goodCommonSpec(), lang, Set.of(), "missing lang key hats_port.hat.good_hat");
    }

    @Test
    void blankNameKeyInLang()
    {
        Map<String, String> lang = goodLang();
        lang.put("hats_port.hat.good_hat", "   ");
        assertSingleProblem(GOOD_PATH, goodCommonSpec(), lang, Set.of(), "missing lang key hats_port.hat.good_hat");
    }

    @Test
    void wrongDescriptionKey()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), "hats_port.hat.wrong.desc", g.texture(), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "lang key must be hats_port.hat.good_hat.desc");
    }

    @Test
    void missingDescriptionKeyInLang()
    {
        Map<String, String> lang = goodLang();
        lang.remove("hats_port.hat.good_hat.desc");
        assertSingleProblem(GOOD_PATH, goodCommonSpec(), lang, Set.of(), "missing lang key hats_port.hat.good_hat.desc");
    }

    @Test
    void missingTexture()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), null, g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "texture with width, height and palette is required");
    }

    @Test
    void disallowedTextureSize()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(),
                new TextureSpec(48, 48, g.texture().palette()), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "texture 48x48 is not an allowed size");
    }

    @Test
    void badPaletteKey()
    {
        HatSpec g = goodCommonSpec();
        Map<String, String> pal = new LinkedHashMap<>(g.texture().palette());
        pal.put("ab", "#112233");
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(),
                new TextureSpec(32, 32, pal), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "palette keys are single characters");
    }

    @Test
    void badPaletteColourHex()
    {
        HatSpec g = goodCommonSpec();
        Map<String, String> pal = new LinkedHashMap<>(g.texture().palette());
        pal.put("c", "not-hex");
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(),
                new TextureSpec(32, 32, pal), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "bad colour not-hex");
    }

    @Test
    void tierCubeCountOutOfRange()
    {
        HatSpec g = goodCommonSpec();
        TextureSpec threeColours = new TextureSpec(32, 32, Map.of("a", "#224466", "b", "#88AABB", "c", "#AA4422"));
        HatSpec bad = new HatSpec(g.id(), "uncommon", g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), threeColours, g.cubes(), null);
        assertSingleProblem("specs/uncommon/good_hat.json", bad, goodLang(), Set.of(), "uncommon hats have 4-10 cubes, this one has 1");
    }

    @Test
    void tooManyAccessoriesForTier()
    {
        HatSpec g = goodCommonSpec();
        AccessorySpec acc = new AccessorySpec("good_acc", "hats_port.hat.good_acc", List.of(goodCube("acc_cube")), null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(), g.cubes(), List.of(acc));
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "common hats have 0-0 accessories, this one has 1");
    }

    @Test
    void accessoryInvalidId()
    {
        AccessorySpec acc = new AccessorySpec("BadAcc", "hats_port.hat.BadAcc", List.of(goodCube("acc_cube")), null);
        assertSingleProblem("specs/rare/good_rare.json", goodRareSpec(List.of(acc)), goodLang(), Set.of(), "accessory id must be lower_snake_case");
    }

    @Test
    void accessoryMissingLangKey()
    {
        Map<String, String> lang = goodLang();
        lang.remove("hats_port.hat.good_acc");
        AccessorySpec acc = new AccessorySpec("good_acc", "hats_port.hat.good_acc", List.of(goodCube("acc_cube")), null);
        assertSingleProblem("specs/rare/good_rare.json", goodRareSpec(List.of(acc)), lang, Set.of(), "missing lang key hats_port.hat.good_acc");
    }

    @Test
    void accessoryHidesMissingParentCube()
    {
        AccessorySpec acc = new AccessorySpec("good_acc", "hats_port.hat.good_acc", List.of(goodCube("acc_cube")), List.of("missing_part"));
        assertSingleProblem("specs/rare/good_rare.json", goodRareSpec(List.of(acc)), goodLang(), Set.of(), "hides missing parent cube missing_part");
    }

    @Test
    void modelHasNoCubes()
    {
        AccessorySpec acc = new AccessorySpec("good_acc", "hats_port.hat.good_acc", List.of(), null);
        assertSingleProblem("specs/rare/good_rare.json", goodRareSpec(List.of(acc)), goodLang(), Set.of(), "good_acc: no cubes");
    }

    @Test
    void exceedsMaxCubes()
    {
        List<CubeSpec> tooMany = new ArrayList<>();
        for(int i = 0; i < HatLimits.MAX_CUBES + 1; i++)
        {
            tooMany.add(new CubeSpec("a" + i, null, null, new float[] { 0, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, solidA(), null));
        }
        AccessorySpec acc = new AccessorySpec("good_acc", "hats_port.hat.good_acc", tooMany, null);
        HatSpec base = goodRareSpec(List.of(acc));
        HatSpec spec = new HatSpec(base.id(), base.tier(), base.pools(), base.worth(), base.nameKey(), base.descriptionKey(),
                new TextureSpec(128, 128, base.texture().palette()), base.cubes(), base.accessories());
        assertSingleProblem("specs/rare/good_rare.json", spec, goodLang(), Set.of(), "limit is " + HatLimits.MAX_CUBES);
    }

    @Test
    void duplicateCubeName()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(
                        new CubeSpec("dup", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), null),
                        new CubeSpec("dup", null, null, new float[] { 0, 2, 0 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), null)
                ), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "cube names must be unique and not blank");
    }

    @Test
    void zeroCubeSize()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("flat", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 0, 2 }, null, null, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "size must be three whole numbers >= 1");
    }

    @Test
    void badVectorLength()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("rot2", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, new float[] { 10, 20 }, null, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "from, pivot and rotation need three numbers");
    }

    @Test
    void inflateOutOfRange()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("puffy", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, 1.5F, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "inflate must be 0..1");
    }

    @Test
    void unknownFaceKey()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("top", solidA()))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "unknown face 'top'");
    }

    @Test
    void missingFillRule()
    {
        HatSpec g = goodCommonSpec();
        Map<String, FaceSpec> onlyFive = Map.of("up", solidA(), "down", solidA(), "front", solidA(), "back", solidA(), "left", solidA());
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, null, onlyFive)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "no fill rule");
    }

    @Test
    void unknownFillType()
    {
        HatSpec g = goodCommonSpec();
        FaceSpec unknown = new FaceSpec("rainbow", List.of("a", "b"), null, null, null, null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", unknown))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "unknown fill type 'rainbow'");
    }

    @Test
    void tooFewColorsForFill()
    {
        HatSpec g = goodCommonSpec();
        FaceSpec oneColour = new FaceSpec("gradient", List.of("a"), null, null, null, null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", oneColour))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "gradient needs at least 2 colours");
    }

    @Test
    void pixelsWrongRowCount()
    {
        HatSpec g = goodCommonSpec();
        FaceSpec badPixels = new FaceSpec("pixels", null, null, null, List.of("aa"), null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", badPixels))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "pixels needs 2 rows of 2 characters");
    }

    @Test
    void pixelsWrongColumnCount()
    {
        HatSpec g = goodCommonSpec();
        FaceSpec badPixels = new FaceSpec("pixels", null, null, null, List.of("aaa", "aa"), null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", badPixels))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "pixel row 'aaa' must be 2 characters");
    }

    @Test
    void colourNotInPalette()
    {
        HatSpec g = goodCommonSpec();
        FaceSpec badColour = new FaceSpec("solid", List.of("z"), null, null, null, null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", badColour))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "colour 'z' is not in the palette");
    }

    @Test
    void missingParentReference()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", "nobody", null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "missing parent nobody");
    }

    @Test
    void circularParentChain()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(
                        new CubeSpec("a", "b", null, new float[] { 0, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, solidA(), null),
                        new CubeSpec("b", "a", null, new float[] { 0, 0, 0 }, new int[] { 1, 1, 1 }, null, null, null, solidA(), null)
                ), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "circular parent chain");
    }

    @Test
    void textureTooSmallForCubes()
    {
        HatSpec g = goodCommonSpec();
        List<CubeSpec> big = List.of(
                new CubeSpec("c1", null, null, new float[] { -4, 0, -4 }, new int[] { 8, 8, 8 }, null, null, null, solidA(), null),
                new CubeSpec("c2", null, null, new float[] { -4, 8, -4 }, new int[] { 8, 8, 8 }, null, null, null, solidA(), null),
                new CubeSpec("c3", null, null, new float[] { -4, 16, -4 }, new int[] { 8, 4, 8 }, null, null, null, solidA(), null)
        );
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(), big, null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "is too small for the cubes");
    }

    @Test
    void explicitUvOutOfBounds()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 4, 2, 4 }, null, new int[] { 28, 0 }, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "outside the 32x32 texture");
    }

    @Test
    void explicitUvOverlap()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(
                        new CubeSpec("c1", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, new int[] { 0, 0 }, null, solidA(), null),
                        new CubeSpec("c2", null, null, new float[] { -2, 2, -2 }, new int[] { 2, 2, 2 }, null, new int[] { 0, 0 }, null, solidA(), null)
                ), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "uv overlaps cube");
    }

    @Test
    void cubeOutsideAllowedBounds()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { 11, 0, 0 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "outside the allowed box");
    }

    @Test
    void cubeCompletelyInsideHead()
    {
        HatSpec g = goodCommonSpec();
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, -6, -2 }, new int[] { 4, 4, 4 }, null, null, null, solidA(), null)), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "completely inside the head");
    }

    @Test
    void duplicateIdAcrossSpecs()
    {
        Map<String, HatSpec> specs = new LinkedHashMap<>();
        specs.put("a/specs/common/good_hat.json", goodCommonSpec());
        specs.put("b/specs/common/good_hat.json", goodCommonSpec());
        List<String> errors = HatValidator.validate(specs, goodLang(), Set.of());
        assertTrue(errors.stream().anyMatch(e -> e.contains("id 'good_hat' is also used by")), () -> "Got: " + errors);
    }

    @Test
    void duplicateNameAcrossSpecs()
    {
        HatSpec other = new HatSpec(
                "other_hat", "common", null, null,
                "hats_port.hat.other_hat", "hats_port.hat.other_hat.desc",
                new TextureSpec(32, 32, Map.of("a", "#224466", "b", "#88AABB")),
                List.of(goodCube("crown")),
                null
        );
        Map<String, String> lang = goodLang();
        lang.put("hats_port.hat.other_hat", "good hat");
        lang.put("hats_port.hat.other_hat.desc", "Duplicate name test.");

        Map<String, HatSpec> specs = new LinkedHashMap<>();
        specs.put(GOOD_PATH, goodCommonSpec());
        specs.put("specs/common/other_hat.json", other);
        List<String> errors = HatValidator.validate(specs, lang, Set.of());
        assertEquals(1, errors.size(), () -> "Got: " + errors);
        assertTrue(errors.getFirst().contains("name 'good hat' is also used by"), errors.getFirst());
    }

    @Test
    void bundledNameCollision()
    {
        assertSingleProblem(GOOD_PATH, goodCommonSpec(), goodLang(), Set.of("good hat"), "already a bundled hat");
    }

    @Test
    void substringFillTypeMustFailCheckFaces()
    {
        HatSpec g = goodCommonSpec();
        // 'sol' is a substring of 'solid' in HatLimits.FILL_TYPES; with 2 colors it bypasses checkFaces completely.
        FaceSpec subType = new FaceSpec("sol", List.of("a", "b"), null, null, null, null, null);
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), g.texture(),
                List.of(new CubeSpec("c", null, null, new float[] { -2, 0, -2 }, new int[] { 2, 2, 2 }, null, null, null, solidA(), Map.of("front", subType))), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "unknown fill type 'sol'");
    }

    @Test
    void bundledNameCollisionUnderTurkishLocale()
    {
        Map<String, String> lang = goodLang();
        lang.put("hats_port.hat.good_hat", "Inhaler");
        Locale saved = Locale.getDefault();
        try
        {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertSingleProblem(GOOD_PATH, goodCommonSpec(), lang, Set.of("inhaler"), "already a bundled hat");
        }
        finally
        {
            Locale.setDefault(saved);
        }
    }

    @Test
    void epicNeedsAnAccessory()
    {
        HatSpec r = goodRareSpec(null);
        List<CubeSpec> cubes = new ArrayList<>(r.cubes());
        for(int i = cubes.size(); i < 14; i++)
        {
            cubes.add(new CubeSpec("e" + i, null, null, new float[] { -2, i, -2 }, new int[] { 2, 1, 2 }, null, null, null, solidA(), null));
        }
        Map<String, String> pal = new LinkedHashMap<>(r.texture().palette());
        pal.put("e", "#336633");
        HatSpec bad = new HatSpec("good_rare", "epic", null, null, r.nameKey(), r.descriptionKey(), new TextureSpec(64, 64, pal), cubes, null);
        assertSingleProblem("specs/epic/good_rare.json", bad, goodLang(), Set.of(), "epic hats have 1-2 accessories, this one has 0");
    }

    @Test
    void paletteSizeOutsideTierRange()
    {
        HatSpec g = goodCommonSpec();
        Map<String, String> pal = Map.of("a", "#224466", "b", "#88AABB", "c", "#AA4422", "d", "#EEDD88");
        HatSpec bad = new HatSpec(g.id(), g.tier(), g.pools(), g.worth(), g.nameKey(), g.descriptionKey(), new TextureSpec(32, 32, pal), g.cubes(), null);
        assertSingleProblem(GOOD_PATH, bad, goodLang(), Set.of(), "common hats use 2-3 palette colours, this one has 4");
    }
}
