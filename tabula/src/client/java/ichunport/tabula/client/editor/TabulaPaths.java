/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Workspace directories (tabula/projects, tabula/textures, config/hats) and safe filename helpers.
 */
package ichunport.tabula.client.editor;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class TabulaPaths
{
    private TabulaPaths() {}

    public static Path projectsDir()
    {
        return ensureDir(FabricLoader.getInstance().getGameDir().resolve("tabula").resolve("projects"));
    }

    public static Path texturesDir()
    {
        return ensureDir(FabricLoader.getInstance().getGameDir().resolve("tabula").resolve("textures"));
    }

    public static Path hatsDir()
    {
        return ensureDir(FabricLoader.getInstance().getConfigDir().resolve("hats"));
    }

    private static Path ensureDir(Path dir)
    {
        try
        {
            Files.createDirectories(dir);
        }
        catch(IOException ignored)
        {
            // Callers will surface I/O errors when actually reading or writing inside the directory.
        }
        return dir;
    }

    public static boolean isValidFileName(String raw)
    {
        if(raw == null)
        {
            return false;
        }
        String trimmed = raw.trim();
        if(trimmed.isEmpty() || ".".equals(trimmed) || "..".equals(trimmed))
        {
            return false;
        }
        return !trimmed.contains("/") && !trimmed.contains("\\") && !trimmed.contains("..");
    }

    public static String sanitizeSuggestedName(String raw, String fallback)
    {
        if(raw == null)
        {
            return fallback;
        }
        String cleaned = raw.trim()
                .replace('/', '_')
                .replace('\\', '_')
                .replace("..", "_");
        while(cleaned.startsWith("."))
        {
            cleaned = cleaned.substring(1);
        }
        return cleaned.isBlank() ? fallback : cleaned;
    }

    public static String stripExtension(String name, String ext)
    {
        if(name.toLowerCase(Locale.ROOT).endsWith(ext.toLowerCase(Locale.ROOT)))
        {
            return name.substring(0, name.length() - ext.length());
        }
        return name;
    }

    public static String ensureExtension(String name, String ext)
    {
        String trimmed = name.trim();
        if(trimmed.toLowerCase(Locale.ROOT).endsWith(ext.toLowerCase(Locale.ROOT)))
        {
            return trimmed;
        }
        return trimmed + ext;
    }
}
