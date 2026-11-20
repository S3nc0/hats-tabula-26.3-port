/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import com.google.gson.JsonElement;
import ichunport.hats.data.HatSpec.CubeSpec;
import ichunport.hats.data.HatSpec.FaceSpec;
import ichunport.hats.data.SpecSpace.Face;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblTexture;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Turns a {@link HatSpec} into Tabula projects (the hat and each accessory) and paints their textures. Everything is
 * deterministic: identifiers and noise come from hashes of the spec ids, never from the clock or a global random.
 */
public final class HatBuilder
{
    private HatBuilder() {}

    /** A built model: its .tbl project, its painted texture and where each cube's net went. */
    public record Built(String fileName, TblProject project, BufferedImage texture, Map<String, int[]> uvs, List<CubeSpec> cubes) {}

    /** The hat first, then its accessories. Throws {@link IllegalArgumentException} on a broken spec. */
    public static List<Built> build(HatSpec spec, Map<String, String> lang)
    {
        String name = lang.get(spec.nameKey());
        if(name == null)
        {
            throw new IllegalArgumentException("missing lang key " + spec.nameKey());
        }
        List<Built> out = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        notes.add("hats-rarity:" + spec.tier().toUpperCase(Locale.ROOT));
        notes.add("hats-pool:" + spec.poolsOrDefault().getFirst());
        if(spec.worth() != null) //without the note the game uses the tier's default worth (ConfigServer.rarityCost)
        {
            notes.add("hats-worth:" + spec.worth());
        }
        String description = lang.get(spec.descriptionKey());
        if(description != null)
        {
            notes.add("hats-description:" + description);
        }
        notes.add("hats-lang-key:" + spec.nameKey());
        out.add(model(spec, spec.id(), name, spec.cubes(), notes));
        for(HatSpec.AccessorySpec acc : spec.accessoriesOrEmpty())
        {
            String accName = lang.get(acc.nameKey());
            if(accName == null)
            {
                throw new IllegalArgumentException("missing lang key " + acc.nameKey());
            }
            List<String> accNotes = new ArrayList<>();
            accNotes.add("hats-accessory:" + name);
            accNotes.add("hats-rarity:" + spec.tier().toUpperCase(Locale.ROOT));
            if(acc.hideParentParts() != null)
            {
                for(String part : acc.hideParentParts())
                {
                    accNotes.add("hats-accessory-hide-parent-part:" + part);
                }
            }
            accNotes.add("hats-lang-key:" + acc.nameKey());
            out.add(model(spec, acc.id(), name + "/" + accName, acc.cubes(), accNotes));
        }
        return out;
    }

    private static Built model(HatSpec spec, String id, String fileName, List<CubeSpec> cubes, List<String> notes)
    {
        int texW = spec.texture().width(), texH = spec.texture().height();
        Map<String, int[]> uvs = packUvs(cubes, texW, texH);
        BufferedImage image = paint(spec, id, cubes, uvs);
        byte[] png = png(image);

        Map<String, List<CubeSpec>> childrenOf = new LinkedHashMap<>();
        List<CubeSpec> roots = new ArrayList<>();
        for(CubeSpec c : cubes)
        {
            if(c.parent() == null)
            {
                roots.add(c);
            }
            else
            {
                childrenOf.computeIfAbsent(c.parent(), k -> new ArrayList<>()).add(c);
            }
        }
        List<TblPart> parts = new ArrayList<>();
        for(CubeSpec root : roots)
        {
            parts.add(part(id, root, childrenOf, uvs, texW, texH));
        }
        TblProject project = new TblProject("hats_port", TblProject.PROJ_VERSION, List.copyOf(notes), 1F, 1F, 1F, texW, texH,
                "texture.png", md5(png), parts, cubes.size(), identifier(id + "#project"), fileName.substring(fileName.lastIndexOf('/') + 1),
                new TblTexture(png, texW, texH), Map.<String, JsonElement>of());
        return new Built(fileName, project, image, uvs, cubes);
    }

    private static TblPart part(String id, CubeSpec c, Map<String, List<CubeSpec>> childrenOf, Map<String, int[]> uvs, int texW, int texH)
    {
        float[] p = SpecSpace.vec(c.pivot());
        float[] f = SpecSpace.vec(c.from());
        float[] r = SpecSpace.vec(c.rotation());
        int w = c.size()[0], h = c.size()[1], d = c.size()[2];
        float g = c.inflate() == null ? 0F : c.inflate();
        int[] uv = uvs.get(c.name());
        TblBox box = new TblBox(f[0], -(f[1] + h), -(f[2] + d), w, h, d, g, g, g, uv[0], uv[1],
                identifier(id + "#box#" + c.name()), c.name(), Map.<String, JsonElement>of());
        List<TblPart> children = new ArrayList<>();
        for(CubeSpec child : childrenOf.getOrDefault(c.name(), List.of()))
        {
            children.add(part(id, child, childrenOf, uvs, texW, texH));
        }
        return new TblPart(List.of(), texW, texH, true, 0, 0, p[0], -p[1], -p[2], r[0], -r[1], -r[2], false, true,
                List.of(box), children, identifier(id + "#part#" + c.name()), c.name(), Map.<String, JsonElement>of());
    }

    /** Explicit {@code uv}s are kept; the rest are shelf-packed in spec order. Throws if they don't fit. */
    public static Map<String, int[]> packUvs(List<CubeSpec> cubes, int texW, int texH)
    {
        Map<String, int[]> out = new LinkedHashMap<>();
        int x = 0, y = 0, rowH = 0;
        boolean[][] used = new boolean[texH][texW];
        for(CubeSpec c : cubes)
        {
            if(c.uv() != null)
            {
                out.put(c.name(), c.uv().clone());
                mark(used, c.uv()[0], c.uv()[1], SpecSpace.netSize(c));
            }
        }
        for(CubeSpec c : cubes)
        {
            if(c.uv() != null)
            {
                continue;
            }
            int[] net = SpecSpace.netSize(c);
            while(true)
            {
                if(x + net[0] > texW)
                {
                    x = 0;
                    y += Math.max(rowH, 1); // nothing placed on this row yet (explicit UVs block it): try the next pixel row
                    rowH = 0;
                }
                if(y + net[1] > texH)
                {
                    throw new IllegalArgumentException("texture " + texW + "x" + texH + " is too small for the cubes (stopped at " + c.name() + ")");
                }
                if(free(used, x, y, net))
                {
                    break;
                }
                x++;
            }
            out.put(c.name(), new int[] { x, y });
            mark(used, x, y, net);
            x += net[0];
            rowH = Math.max(rowH, net[1]);
        }
        return out;
    }

    private static boolean free(boolean[][] used, int x, int y, int[] net)
    {
        for(int j = y; j < y + net[1]; j++)
        {
            for(int i = x; i < x + net[0]; i++)
            {
                if(j >= used.length || i >= used[0].length || used[j][i])
                {
                    return false;
                }
            }
        }
        return true;
    }

    private static void mark(boolean[][] used, int x, int y, int[] net)
    {
        for(int j = Math.max(0, y); j < Math.min(used.length, y + net[1]); j++)
        {
            for(int i = Math.max(0, x); i < Math.min(used[0].length, x + net[0]); i++)
            {
                used[j][i] = true;
            }
        }
    }

    /** Paints every face of every cube into a transparent texture. */
    public static BufferedImage paint(HatSpec spec, String modelId, List<CubeSpec> cubes, Map<String, int[]> uvs)
    {
        BufferedImage image = new BufferedImage(spec.texture().width(), spec.texture().height(), BufferedImage.TYPE_INT_ARGB);
        Map<String, Integer> palette = palette(spec);
        for(CubeSpec c : cubes)
        {
            int[] uv = uvs.get(c.name());
            for(Face face : SpecSpace.faces(c, uv[0], uv[1]))
            {
                FaceSpec rule = c.faces() != null && c.faces().containsKey(face.name()) ? c.faces().get(face.name()) : c.fill();
                if(rule == null)
                {
                    throw new IllegalArgumentException("cube " + c.name() + " face " + face.name() + " has no fill rule");
                }
                long seed = hash(modelId + "#" + c.name() + "#" + face.name()) ^ (rule.seed() == null ? 0L : rule.seed());
                for(int row = 0; row < face.h(); row++)
                {
                    for(int col = 0; col < face.w(); col++)
                    {
                        int argb = pixel(rule, palette, col, row, face.w(), face.h(), new SplittableRandom(seed + (long)row * 4099L + col));
                        int tx = face.texPixelX(col), ty = face.texPixelY(row);
                        if(tx >= 0 && ty >= 0 && tx < image.getWidth() && ty < image.getHeight())
                        {
                            image.setRGB(tx, ty, argb);
                        }
                    }
                }
            }
        }
        return image;
    }

    static int pixel(FaceSpec rule, Map<String, Integer> palette, int col, int row, int w, int h, SplittableRandom random)
    {
        List<String> colors = rule.colors() == null ? List.of() : rule.colors();
        boolean horizontal = "horizontal".equals(rule.direction());
        int period = rule.period() == null || rule.period() < 1 ? 1 : rule.period();
        int argb = switch(rule.type() == null ? "" : rule.type())
        {
            case "solid" -> colour(palette, colors, 0);
            case "gradient" -> {
                int steps = horizontal ? w : h;
                double t = steps <= 1 ? 0 : (double)(horizontal ? col : row) / (steps - 1);
                yield lerp(colour(palette, colors, 0), colour(palette, colors, 1), t);
            }
            case "stripes" -> colour(palette, colors, ((horizontal ? col : row) / period) % Math.max(1, colors.size()));
            case "checker" -> colour(palette, colors, ((col / period) + (row / period)) % 2);
            case "noise" -> colour(palette, colors, random.nextInt(Math.max(1, colors.size())));
            case "pixels" -> {
                String line = rule.pixels().get(row);
                yield key(palette, String.valueOf(line.charAt(col)));
            }
            default -> throw new IllegalArgumentException("unknown fill type " + rule.type());
        };
        if(rule.outline() != null && (col == 0 || row == 0 || col == w - 1 || row == h - 1))
        {
            argb = key(palette, rule.outline());
        }
        return argb;
    }

    private static int colour(Map<String, Integer> palette, List<String> colors, int index)
    {
        if(index >= colors.size())
        {
            throw new IllegalArgumentException("fill needs at least " + (index + 1) + " colours");
        }
        return key(palette, colors.get(index));
    }

    private static int key(Map<String, Integer> palette, String key)
    {
        if(".".equals(key))
        {
            return 0;
        }
        Integer c = palette.get(key);
        if(c == null)
        {
            throw new IllegalArgumentException("palette has no colour '" + key + "'");
        }
        return c;
    }

    private static int lerp(int a, int b, double t)
    {
        int out = 0;
        for(int shift = 0; shift <= 24; shift += 8)
        {
            int ca = (a >>> shift) & 0xFF, cb = (b >>> shift) & 0xFF;
            out |= ((int)Math.round(ca + (cb - ca) * t) & 0xFF) << shift;
        }
        return out;
    }

    /** Palette keys to ARGB. {@code #RRGGBB} is opaque, {@code #RRGGBBAA} carries alpha. */
    public static Map<String, Integer> palette(HatSpec spec)
    {
        Map<String, Integer> out = new LinkedHashMap<>();
        for(Map.Entry<String, String> e : spec.texture().palette().entrySet())
        {
            String hex = e.getValue();
            if(e.getKey().length() != 1 || ".".equals(e.getKey()))
            {
                throw new IllegalArgumentException("palette keys are single characters other than '.': '" + e.getKey() + "'");
            }
            if(!hex.matches("#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?"))
            {
                throw new IllegalArgumentException("bad colour " + hex + " for '" + e.getKey() + "'");
            }
            int rgb = Integer.parseInt(hex.substring(1, 7), 16);
            int a = hex.length() == 9 ? Integer.parseInt(hex.substring(7, 9), 16) : 0xFF;
            out.put(e.getKey(), (a << 24) | rgb);
        }
        return out;
    }

    static byte[] png(BufferedImage image)
    {
        try
        {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        }
        catch(IOException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static String md5(byte[] bytes)
    {
        try
        {
            return HexFormat.of().formatHex(MessageDigest.getInstance("MD5").digest(bytes));
        }
        catch(NoSuchAlgorithmException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** 20-character Tabula identifier derived from a stable string. */
    static String identifier(String s)
    {
        try
        {
            String hex = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
            return hex.substring(0, TblProject.IDENTIFIER_LENGTH);
        }
        catch(NoSuchAlgorithmException e)
        {
            throw new IllegalStateException(e);
        }
    }

    static long hash(String s)
    {
        long h = 1125899906842597L;
        for(int i = 0; i < s.length(); i++)
        {
            h = 31 * h + s.charAt(i);
        }
        return h;
    }
}
