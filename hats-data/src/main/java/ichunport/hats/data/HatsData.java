/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.data;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import ichunport.tabula.format.TblWriter;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Command line for the Gradle tasks: {@code validate <specs> <lang> <bundled hats.zip>},
 * {@code generate <specs> <lang> <out.zip>}, {@code preview <specs> <lang> <outDir>}.
 */
public final class HatsData
{
    private HatsData() {}

    private static final Gson GSON = new Gson();
    public static final int PREVIEW_BACKGROUND = 0xFF2B2D33;

    public static void main(String[] args) throws IOException
    {
        if(args.length != 4)
        {
            throw new IllegalArgumentException("usage: validate|generate|preview <specs> <lang> <target>");
        }
        Path specsDir = Path.of(args[1]);
        Map<String, String> lang = loadLang(Path.of(args[2]));
        Map<String, HatSpec> specs = loadSpecs(specsDir);
        switch(args[0])
        {
            case "validate" -> {
                List<String> errors = HatValidator.validate(specs, lang, bundledNames(Path.of(args[3])));
                if(!errors.isEmpty())
                {
                    errors.forEach(System.err::println);
                    throw new IllegalStateException(errors.size() + " hat spec problem(s), see above");
                }
                System.out.println("validateHats: " + specs.size() + " hat spec(s) OK");
            }
            case "generate" -> {
                Path out = Path.of(args[3]);
                Files.createDirectories(out.toAbsolutePath().getParent());
                Files.write(out, generate(specs, lang));
                System.out.println("generateHats: " + specs.size() + " hat(s) -> " + out);
            }
            case "preview" -> preview(specs, lang, Path.of(args[3]));
            default -> throw new IllegalArgumentException("unknown command " + args[0]);
        }
    }

    /** Every {@code *.json} under the specs folder, keyed by its path relative to the folder ('/' separated), sorted. */
    public static Map<String, HatSpec> loadSpecs(Path dir) throws IOException
    {
        Map<String, HatSpec> out = new TreeMap<>();
        if(!Files.isDirectory(dir))
        {
            return out;
        }
        try(Stream<Path> walk = Files.walk(dir))
        {
            for(Path p : walk.filter(f -> f.toString().endsWith(".json")).sorted().toList())
            {
                String rel = "specs/" + dir.relativize(p).toString().replace('\\', '/');
                try
                {
                    HatSpec spec = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), HatSpec.class);
                    if(spec == null)
                    {
                        throw new JsonParseException("empty file");
                    }
                    out.put(rel, spec);
                }
                catch(JsonParseException e)
                {
                    throw new IllegalStateException(rel + ": not valid hat spec JSON: " + e.getMessage(), e);
                }
            }
        }
        return out;
    }

    public static Map<String, String> loadLang(Path file) throws IOException
    {
        Map<String, String> lang = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {}.getType());
        return lang == null ? Map.of() : lang;
    }

    /** Lower-case names of the hats in the bundled zip (file names without .tbl, accessories included). */
    public static Set<String> bundledNames(Path zip) throws IOException
    {
        Set<String> names = new HashSet<>();
        if(!Files.isRegularFile(zip))
        {
            return names;
        }
        try(InputStream in = Files.newInputStream(zip); ZipInputStream z = new ZipInputStream(in))
        {
            for(ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry())
            {
                String n = e.getName();
                if(n.endsWith(".tbl"))
                {
                    n = n.substring(n.lastIndexOf('/') + 1, n.length() - 4);
                    names.add(n.toLowerCase(Locale.ROOT));
                }
            }
        }
        return names;
    }

    /** The bundled extra hats as a zip: {@code <Name>.tbl} and {@code <Name>/<Accessory>.tbl}, sorted, fixed times. */
    public static byte[] generate(Map<String, HatSpec> specs, Map<String, String> lang) throws IOException
    {
        Map<String, byte[]> entries = new TreeMap<>();
        for(HatSpec spec : specs.values())
        {
            for(HatBuilder.Built built : HatBuilder.build(spec, lang))
            {
                ByteArrayOutputStream tbl = new ByteArrayOutputStream();
                TblWriter.write(built.project(), tbl);
                entries.put(built.fileName() + ".tbl", tbl.toByteArray());
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try(ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8))
        {
            zip.setLevel(9);
            for(Map.Entry<String, byte[]> e : entries.entrySet())
            {
                ZipEntry entry = new ZipEntry(e.getKey());
                entry.setTimeLocal(TblWriter.FIXED_TIME);
                zip.putNextEntry(entry);
                zip.write(e.getValue());
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    /** {@code <outDir>/<tier>/<id>.png} (ISO and FRONT side by side) and {@code <outDir>/sheet_<tier>.png}. */
    public static void preview(Map<String, HatSpec> specs, Map<String, String> lang, Path outDir) throws IOException
    {
        for(String tier : HatLimits.TIERS)
        {
            List<String> labels = new ArrayList<>();
            List<BufferedImage[]> views = new ArrayList<>();
            for(HatSpec spec : specs.values())
            {
                if(!tier.equals(spec.tier()))
                {
                    continue;
                }
                List<HatBuilder.Built> built = HatBuilder.build(spec, lang);
                BufferedImage[] v = HatPreview.views(built, PREVIEW_BACKGROUND);
                BufferedImage pair = new BufferedImage(HatPreview.SIZE * 2, HatPreview.SIZE, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = pair.createGraphics();
                g.drawImage(v[0], 0, 0, null);
                g.drawImage(v[1], HatPreview.SIZE, 0, null);
                g.dispose();
                writePng(pair, outDir.resolve(tier).resolve(spec.id() + ".png"));
                labels.add(lang.get(spec.nameKey()) + "\n" + spec.id() + " · " + built.getFirst().cubes().size() + " cubes"
                        + (built.size() > 1 ? " +" + (built.size() - 1) + " acc" : ""));
                views.add(v);
            }
            String title = tier.substring(0, 1).toUpperCase(Locale.ROOT) + tier.substring(1) + " (" + labels.size() + ")";
            writePng(HatPreview.sheet(title, labels, views, PREVIEW_BACKGROUND, 0xFFEDEDED), outDir.resolve("sheet_" + tier + ".png"));
        }
        System.out.println("previewHats: " + specs.size() + " hat(s) -> " + outDir);
    }

    private static void writePng(BufferedImage image, Path path) throws IOException
    {
        Files.createDirectories(path.getParent());
        try(OutputStream out = Files.newOutputStream(path))
        {
            ImageIO.write(image, "png", out);
        }
    }
}
