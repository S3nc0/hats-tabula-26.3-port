/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import java.util.List;
import java.util.Map;

/**
 * One hat as written in {@code hats-data/specs/<tier>/<id>.json} (docs/HAT_PLAN.md).
 *
 * <p><b>Spec space</b> (what spec authors write): units are model pixels (16 = one block); the origin is the top centre
 * of the head; +x is the viewer's right when looking at the wearer's face, +y is up, +z points out of the face. The
 * head itself fills x -4..4, y -8..0, z -4..4. {@link SpecSpace} converts to Tabula's model space.
 *
 * @param id             lower_snake_case, unique, equal to the file name
 * @param tier           common, uncommon, rare, epic or legendary
 * @param pools          hat pools (the first one is written as {@code hats-pool:}); default = the id
 * @param worth          the hat's worth (written as {@code hats-worth:})
 * @param nameKey        lang key of the English name, which is also the hat's file name in game
 * @param descriptionKey lang key of the one-sentence description
 * @param texture        texture size and palette
 * @param cubes          the hat's cubes
 * @param accessories    optional accessories, each its own .tbl that attaches to this hat
 */
public record HatSpec(
        String id,
        String tier,
        List<String> pools,
        Integer worth,
        String nameKey,
        String descriptionKey,
        TextureSpec texture,
        List<CubeSpec> cubes,
        List<AccessorySpec> accessories
) {
    /**
     * @param width   texture width in pixels
     * @param height  texture height in pixels
     * @param palette single-character keys to colours, {@code #RRGGBB} or {@code #RRGGBBAA}; {@code .} is reserved
     *                for transparent
     */
    public record TextureSpec(int width, int height, Map<String, String> palette) {}

    /**
     * One cube (a Tabula part holding one box).
     *
     * @param name     unique inside the hat
     * @param parent   name of the parent cube, or null; the pivot is then relative to the parent's pivot
     * @param pivot    rotation point (spec space, relative to the parent's pivot)
     * @param from     minimum corner of the cube, relative to the pivot (spec space)
     * @param size     whole-pixel width (x), height (y), depth (z); each at least 1
     * @param rotation degrees about x, then y, then z (spec axes); null = none
     * @param uv       texture offset {u, v}; null = packed automatically
     * @param inflate  grows the cube on every side without changing its texture (Tabula "expand"); null = 0
     * @param fill     rule for every face not listed in {@code faces}
     * @param faces    per-face rules keyed by {@code up, down, front, back, left (-x), right (+x)}
     */
    public record CubeSpec(
            String name,
            String parent,
            float[] pivot,
            float[] from,
            int[] size,
            float[] rotation,
            int[] uv,
            Float inflate,
            FaceSpec fill,
            Map<String, FaceSpec> faces
    ) {}

    /**
     * How one face is painted. Face pixels are addressed as seen from outside the face: column 0 is the viewer's left
     * and row 0 the top; for {@code up} the front edge is at the bottom, for {@code down} the front edge is at the
     * bottom as seen from below.
     *
     * @param type      solid, gradient, stripes, checker, noise or pixels
     * @param colors    palette keys the rule uses
     * @param direction gradient/stripes: {@code vertical} (changes down the rows) or {@code horizontal} (across the
     *                  columns); default vertical
     * @param period    stripes/checker: band or cell size in pixels; default 1
     * @param pixels    pixels: one string per row, one palette key per column, {@code .} = transparent
     * @param seed      noise: extra seed (the hat id, cube and face are always part of the seed)
     * @param outline   palette key drawn over the face's border pixels, or null
     */
    public record FaceSpec(
            String type,
            List<String> colors,
            String direction,
            Integer period,
            List<String> pixels,
            Long seed,
            String outline
    ) {}

    /**
     * An accessory: a separate .tbl that attaches to the parent hat and can be toggled in the hat menu.
     *
     * @param id              unique among all hats and accessories
     * @param nameKey         lang key of its name (also its file name)
     * @param cubes           its cubes, in the same spec space as the hat
     * @param hideParentParts names of parent cubes to hide while the accessory shows
     */
    public record AccessorySpec(String id, String nameKey, List<CubeSpec> cubes, List<String> hideParentParts) {}

    public List<String> poolsOrDefault()
    {
        return pools == null || pools.isEmpty() ? List.of(id) : pools;
    }

    public int worthOrDefault()
    {
        return worth == null ? 0 : worth;
    }

    public List<AccessorySpec> accessoriesOrEmpty()
    {
        return accessories == null ? List.of() : accessories;
    }
}
