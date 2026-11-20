/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import java.util.List;
import java.util.Map;

/** The rules from docs/HAT_PLAN.md that {@link HatValidator} enforces. Units are model pixels in spec space. */
public final class HatLimits
{
    private HatLimits() {}

    public static final List<String> TIERS = List.of("common", "uncommon", "rare", "epic", "legendary");

    /** Hard cap on cubes per model (hat or accessory). */
    public static final int MAX_CUBES = 48;

    /** Cubes per tier for the hat itself: {min, max}. */
    public static final Map<String, int[]> TIER_CUBES = Map.of(
            "common", new int[] { 1, 6 },
            "uncommon", new int[] { 4, 10 },
            "rare", new int[] { 8, 18 },
            "epic", new int[] { 14, 30 },
            "legendary", new int[] { 20, 48 });

    /** Accessories per tier: {min, max}. */
    public static final Map<String, int[]> TIER_ACCESSORIES = Map.of(
            "common", new int[] { 0, 0 },
            "uncommon", new int[] { 0, 0 },
            "rare", new int[] { 0, 1 },
            "epic", new int[] { 1, 2 },
            "legendary", new int[] { 1, 3 });

    /** Palette colours per tier (the hat's texture palette, accessories included): {min, max}. */
    public static final Map<String, int[]> TIER_PALETTE = Map.of(
            "common", new int[] { 2, 3 },
            "uncommon", new int[] { 3, 4 },
            "rare", new int[] { 4, 6 },
            "epic", new int[] { 5, 7 },
            "legendary", new int[] { 6, 8 });

    /**
     * Every corner of every cube (after rotation) must lie inside this box: {minX, minY, minZ, maxX, maxY, maxZ}.
     * The head is x -4..4, y -8..0, z -4..4.
     */
    public static final double[] BOUNDS = { -12, -8, -12, 12, 24, 12 };

    /** Allowed texture sizes {width, height}. */
    public static final List<int[]> TEXTURE_SIZES = List.of(
            new int[] { 32, 32 }, new int[] { 64, 32 }, new int[] { 64, 64 }, new int[] { 128, 64 }, new int[] { 128, 128 });

    public static final List<String> FILL_TYPES = List.of("solid", "gradient", "stripes", "checker", "noise", "pixels");
}
