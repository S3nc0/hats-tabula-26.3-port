/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Client-only subset of iChunUtil 1.21.5 StringUtil used by BNS lists. It lives here because the original's
 * getInterpretedInfo referenced the client-only Theme class from common code.
 */
package ichunport.ichunutil.client.gui.bns;

import com.google.gson.Gson;
import net.minecraft.world.entity.Entity;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public final class BnsText
{
    public static final Gson GSON = new Gson();

    private BnsText() {}

    public static String readableFileSize(long size)
    {
        if(size <= 0)
        {
            return "0";
        }
        final String[] units = { "B", "kB", "MB", "GB", "TB", "PB" };
        int digitGroups = Math.min(units.length - 1, (int)(Math.log10(size) / Math.log10(1024)));
        return new DecimalFormat("#,##0.#").format(size / Math.pow(1024, digitGroups)) + " " + units[digitGroups];
    }

    /** Same output as the original's interpreter table, most specific type first. */
    public static List<String> getInterpretedInfo(Object o)
    {
        if(o == null)
        {
            return List.of("");
        }
        if(o instanceof Path path)
        {
            return Files.isDirectory(path) ? List.of(String.valueOf(path.getFileName()), "Folder") : getInterpretedInfo(path.toFile());
        }
        if(o instanceof File file)
        {
            return List.of(file.getName(), new SimpleDateFormat().format(new Date(file.lastModified())), readableFileSize(file.length()));
        }
        if(o instanceof Theme theme)
        {
            return List.of(theme.name + " - " + theme.author);
        }
        if(o instanceof Entity entity)
        {
            return List.of(entity.getDisplayName().getString());
        }
        if(o instanceof Class<?> clz)
        {
            return List.of(clz.getSimpleName());
        }
        return List.of(o.toString());
    }
}
