/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import ichunport.hats.data.SpecSpace.Face;
import ichunport.hats.data.SpecSpace.Mat;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblWriter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Checks hat specs against {@link HatLimits}. Returns readable problems, one per line, prefixed with the spec id. */
public final class HatValidator
{
    private HatValidator() {}

    /**
     * @param specs        every spec with the path it came from
     * @param lang         en_us.json
     * @param bundledNames names of the hats that already ship (they must not be reused)
     */
    public static List<String> validate(Map<String, HatSpec> specs, Map<String, String> lang, Set<String> bundledNames)
    {
        List<String> errors = new ArrayList<>();
        Map<String, String> ids = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        for(Map.Entry<String, HatSpec> e : specs.entrySet())
        {
            String where = e.getKey();
            HatSpec spec = e.getValue();
            List<String> problems = new ArrayList<>();
            check(spec, where, lang, problems);
            for(String id : allIds(spec))
            {
                String prev = ids.put(id, where);
                if(prev != null)
                {
                    problems.add("id '" + id + "' is also used by " + prev);
                }
            }
            for(String key : allNameKeys(spec))
            {
                String name = lang.get(key);
                if(name == null)
                {
                    continue;
                }
                String prev = names.put(name.toLowerCase(Locale.ROOT), where);
                if(prev != null)
                {
                    problems.add("name '" + name + "' is also used by " + prev);
                }
                if(bundledNames.contains(name.toLowerCase(Locale.ROOT)))
                {
                    problems.add("name '" + name + "' is already a bundled hat");
                }
            }
            if(problems.isEmpty())
            {
                roundTrip(spec, lang, problems);
            }
            for(String p : problems)
            {
                errors.add(where + ": " + p);
            }
        }
        return errors;
    }

    private static void check(HatSpec spec, String where, Map<String, String> lang, List<String> problems)
    {
        if(spec.id() == null || !spec.id().matches("[a-z0-9_]+"))
        {
            problems.add("id must be lower_snake_case");
            return;
        }
        String file = where.replace('\\', '/');
        if(!file.endsWith("/" + spec.id() + ".json"))
        {
            problems.add("file name must be " + spec.id() + ".json");
        }
        if(!HatLimits.TIERS.contains(spec.tier()))
        {
            problems.add("unknown tier '" + spec.tier() + "' (use " + HatLimits.TIERS + ")");
            return;
        }
        if(!file.contains("/" + spec.tier() + "/"))
        {
            problems.add("spec must live in specs/" + spec.tier() + "/");
        }
        if(spec.worth() != null && spec.worth() < 0)
        {
            problems.add("worth must not be negative");
        }
        requireKey(lang, spec.nameKey(), "hats_port.hat." + spec.id(), problems);
        requireKey(lang, spec.descriptionKey(), "hats_port.hat." + spec.id() + ".desc", problems);
        if(spec.texture() == null || spec.texture().palette() == null)
        {
            problems.add("texture with width, height and palette is required");
            return;
        }
        boolean sizeOk = HatLimits.TEXTURE_SIZES.stream().anyMatch(s -> s[0] == spec.texture().width() && s[1] == spec.texture().height());
        if(!sizeOk)
        {
            problems.add("texture " + spec.texture().width() + "x" + spec.texture().height() + " is not an allowed size");
            return;
        }
        try
        {
            HatBuilder.palette(spec);
        }
        catch(IllegalArgumentException ex)
        {
            problems.add(ex.getMessage());
            return;
        }
        int[] range = HatLimits.TIER_CUBES.get(spec.tier());
        int count = spec.cubes() == null ? 0 : spec.cubes().size();
        if(count < range[0] || count > range[1])
        {
            problems.add(spec.tier() + " hats have " + range[0] + "-" + range[1] + " cubes, this one has " + count);
        }
        int[] accessories = HatLimits.TIER_ACCESSORIES.get(spec.tier());
        int accessoryCount = spec.accessoriesOrEmpty().size();
        if(accessoryCount < accessories[0] || accessoryCount > accessories[1])
        {
            problems.add(spec.tier() + " hats have " + accessories[0] + "-" + accessories[1] + " accessories, this one has " + accessoryCount);
        }
        int[] palette = HatLimits.TIER_PALETTE.get(spec.tier());
        int colours = spec.texture().palette().size();
        if(colours < palette[0] || colours > palette[1])
        {
            problems.add(spec.tier() + " hats use " + palette[0] + "-" + palette[1] + " palette colours, this one has " + colours);
        }
        checkModel(spec, spec.id(), spec.cubes(), problems);
        Set<String> parentCubes = new HashSet<>();
        if(spec.cubes() != null)
        {
            spec.cubes().forEach(c -> parentCubes.add(c.name()));
        }
        for(HatSpec.AccessorySpec acc : spec.accessoriesOrEmpty())
        {
            if(acc.id() == null || !acc.id().matches("[a-z0-9_]+"))
            {
                problems.add("accessory id must be lower_snake_case");
                continue;
            }
            requireKey(lang, acc.nameKey(), "hats_port.hat." + acc.id(), problems);
            checkModel(spec, acc.id(), acc.cubes(), problems);
            if(acc.hideParentParts() != null)
            {
                for(String part : acc.hideParentParts())
                {
                    if(!parentCubes.contains(part))
                    {
                        problems.add("accessory " + acc.id() + " hides missing parent cube " + part);
                    }
                }
            }
        }
    }

    private static void requireKey(Map<String, String> lang, String key, String expected, List<String> problems)
    {
        if(key == null || !key.equals(expected))
        {
            problems.add("lang key must be " + expected + " (got " + key + ")");
        }
        else if(!lang.containsKey(key) || lang.get(key).isBlank())
        {
            problems.add("missing lang key " + key + " in en_us.json");
        }
    }

    private static void checkModel(HatSpec spec, String id, List<CubeSpec> cubes, List<String> problems)
    {
        if(cubes == null || cubes.isEmpty())
        {
            problems.add(id + ": no cubes");
            return;
        }
        if(cubes.size() > HatLimits.MAX_CUBES)
        {
            problems.add(id + ": " + cubes.size() + " cubes, the limit is " + HatLimits.MAX_CUBES);
        }
        Set<String> names = new HashSet<>();
        for(CubeSpec c : cubes)
        {
            String at = id + "/" + c.name();
            if(c.name() == null || c.name().isBlank() || !names.add(c.name()))
            {
                problems.add(id + ": cube names must be unique and not blank (" + c.name() + ")");
            }
            if(c.size() == null || c.size().length != 3 || Arrays.stream(c.size()).anyMatch(v -> v < 1))
            {
                problems.add(at + ": size must be three whole numbers >= 1 (a 0 size makes a zero-area face)");
                return;
            }
            if(!len3(c.from()) || (c.pivot() != null && !len3(c.pivot())) || (c.rotation() != null && !len3(c.rotation())))
            {
                problems.add(at + ": from, pivot and rotation need three numbers");
                return;
            }
            if(c.inflate() != null && (c.inflate() < 0 || c.inflate() > 1))
            {
                problems.add(at + ": inflate must be 0..1");
            }
            checkFaces(spec, c, at, problems);
        }
        Map<String, Mat> world;
        try
        {
            world = SpecSpace.transforms(cubes);
        }
        catch(IllegalArgumentException ex)
        {
            problems.add(id + ": " + ex.getMessage());
            return;
        }
        Map<String, int[]> uvs;
        try
        {
            uvs = HatBuilder.packUvs(cubes, spec.texture().width(), spec.texture().height());
        }
        catch(IllegalArgumentException ex)
        {
            problems.add(id + ": " + ex.getMessage());
            return;
        }
        checkUvs(spec, id, cubes, uvs, problems);
        double[] b = HatLimits.BOUNDS;
        for(CubeSpec c : cubes)
        {
            boolean insideHead = true;
            for(Face f : SpecSpace.faces(c, 0, 0))
            {
                for(double[] corner : f.corners())
                {
                    double[] p = world.get(c.name()).apply(corner[0], corner[1], corner[2]);
                    for(int axis = 0; axis < 3; axis++)
                    {
                        if(p[axis] < b[axis] - 1e-6 || p[axis] > b[axis + 3] + 1e-6)
                        {
                            problems.add(id + "/" + c.name() + ": corner " + fmt(p) + " is outside the allowed box " + fmt(b));
                            return;
                        }
                    }
                    insideHead &= Math.abs(p[0]) < 4 - 1e-6 && p[1] > -8 + 1e-6 && p[1] < -1e-6 && Math.abs(p[2]) < 4 - 1e-6;
                }
            }
            if(insideHead)
            {
                problems.add(id + "/" + c.name() + ": cube is completely inside the head, so it is never seen");
            }
        }
    }

    private static void checkFaces(HatSpec spec, CubeSpec c, String at, List<String> problems)
    {
        Map<String, Integer> palette = HatBuilder.palette(spec);
        if(c.faces() != null)
        {
            for(String key : c.faces().keySet())
            {
                if(!Arrays.asList(SpecSpace.FACES).contains(key))
                {
                    problems.add(at + ": unknown face '" + key + "' (use " + String.join(", ", SpecSpace.FACES) + ")");
                }
            }
        }
        for(Face face : SpecSpace.faces(c, 0, 0))
        {
            FaceSpec rule = c.faces() != null && c.faces().containsKey(face.name()) ? c.faces().get(face.name()) : c.fill();
            String fat = at + " " + face.name();
            if(rule == null)
            {
                problems.add(fat + ": no fill rule (set fill or faces." + face.name() + ")");
                continue;
            }
            if(rule.type() == null || !HatLimits.FILL_TYPES.contains(rule.type()))
            {
                problems.add(fat + ": unknown fill type '" + rule.type() + "' (" + String.join(", ", HatLimits.FILL_TYPES) + ")");
                continue;
            }
            int need = switch(rule.type())
            {
                case "solid", "noise", "pixels" -> 1;
                default -> 2;
            };
            if(!rule.type().equals("pixels") && (rule.colors() == null || rule.colors().size() < need))
            {
                problems.add(fat + ": " + rule.type() + " needs at least " + need + " colours");
            }
            List<String> keys = new ArrayList<>(rule.colors() == null ? List.of() : rule.colors());
            if(rule.outline() != null)
            {
                keys.add(rule.outline());
            }
            if(rule.type().equals("pixels"))
            {
                if(rule.pixels() == null || rule.pixels().size() != face.h())
                {
                    problems.add(fat + ": pixels needs " + face.h() + " rows of " + face.w() + " characters");
                    continue;
                }
                for(String row : rule.pixels())
                {
                    if(row.length() != face.w())
                    {
                        problems.add(fat + ": pixel row '" + row + "' must be " + face.w() + " characters");
                    }
                    row.chars().forEach(ch -> keys.add(String.valueOf((char)ch)));
                }
            }
            for(String k : keys)
            {
                if(!k.equals(".") && !palette.containsKey(k))
                {
                    problems.add(fat + ": colour '" + k + "' is not in the palette");
                    break;
                }
            }
        }
    }

    private static void checkUvs(HatSpec spec, String id, List<CubeSpec> cubes, Map<String, int[]> uvs, List<String> problems)
    {
        int w = spec.texture().width(), h = spec.texture().height();
        String[][] owner = new String[h][w];
        for(CubeSpec c : cubes)
        {
            int[] uv = uvs.get(c.name());
            for(Face f : SpecSpace.faces(c, uv[0], uv[1]))
            {
                for(int r = 0; r < f.h(); r++)
                {
                    for(int col = 0; col < f.w(); col++)
                    {
                        int x = f.texPixelX(col), y = f.texPixelY(r);
                        if(x < 0 || y < 0 || x >= w || y >= h)
                        {
                            problems.add(id + "/" + c.name() + ": uv " + Arrays.toString(uv) + " puts face " + f.name() + " outside the " + w + "x" + h + " texture");
                            return;
                        }
                        if(owner[y][x] != null && !owner[y][x].equals(c.name()))
                        {
                            problems.add(id + "/" + c.name() + ": uv overlaps cube " + owner[y][x] + " at " + x + "," + y);
                            return;
                        }
                        owner[y][x] = c.name();
                    }
                }
            }
        }
    }

    /** Builds, writes, reads back and writes again: the project must survive and the bytes must not change. */
    private static void roundTrip(HatSpec spec, Map<String, String> lang, List<String> problems)
    {
        try
        {
            for(HatBuilder.Built built : HatBuilder.build(spec, lang))
            {
                ByteArrayOutputStream first = new ByteArrayOutputStream();
                TblWriter.write(built.project(), first);
                TblReadResult read = TblReader.read(new ByteArrayInputStream(first.toByteArray()), built.fileName() + ".tbl");
                if(!(read instanceof TblReadResult.Ok ok))
                {
                    problems.add(built.fileName() + ": tabula-format can't read the generated file: " + read);
                    continue;
                }
                if(!ok.warnings().isEmpty())
                {
                    problems.add(built.fileName() + ": tabula-format warnings: " + ok.warnings());
                }
                if(!ok.project().equals(built.project()))
                {
                    problems.add(built.fileName() + ": the project changed in the tabula-format round-trip");
                }
                ByteArrayOutputStream second = new ByteArrayOutputStream();
                TblWriter.write(ok.project(), second);
                if(!Arrays.equals(first.toByteArray(), second.toByteArray()))
                {
                    problems.add(built.fileName() + ": writing the read-back project gives different bytes");
                }
            }
        }
        catch(IllegalArgumentException | IOException ex)
        {
            problems.add("can't build: " + ex.getMessage());
        }
    }

    private static List<String> allIds(HatSpec spec)
    {
        List<String> ids = new ArrayList<>();
        ids.add(spec.id());
        spec.accessoriesOrEmpty().forEach(a -> ids.add(a.id()));
        return ids;
    }

    private static List<String> allNameKeys(HatSpec spec)
    {
        List<String> keys = new ArrayList<>();
        keys.add(spec.nameKey());
        spec.accessoriesOrEmpty().forEach(a -> keys.add(a.nameKey()));
        return keys;
    }

    private static boolean len3(float[] v)
    {
        return v != null && v.length == 3;
    }

    private static String fmt(double[] v)
    {
        StringBuilder sb = new StringBuilder("(");
        for(int i = 0; i < v.length; i++)
        {
            sb.append(i == 0 ? "" : ", ").append(Math.round(v[i] * 100) / 100.0);
        }
        return sb.append(')').toString();
    }
}
