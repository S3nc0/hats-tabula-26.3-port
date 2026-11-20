/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: themes only (the rest of the original is ported with Hats/Tabula when
 * needed). The original extracted /themes.zip by entry name; the port copies a fixed list of bundled files instead,
 * so a crafted entry name cannot write outside the themes folder. Missing folders or files never crash the game.
 * The Fabric loader-dependency override for other iChun mods was dropped (not relevant to this port).
 */
package ichunport.ichunutil.client.core;

import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.common.config.ConfigHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class ResourceHelper
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    /** Bundled under src/client/resources/ichunutil_port/themes/. */
    private static final List<String> BUNDLED_THEMES = List.of(
            "aztec", "blue&black", "blue&orange", "default", "grassgreen", "green&black", "lazygray",
            "monogeneric", "nightblack", "red&black", "skyblue", "whitelight");

    private static @Nullable Path workingDir;
    private static @Nullable Path themesDir;
    private static boolean init;

    private ResourceHelper() {}

    public static synchronized void init()
    {
        if(init)
        {
            return;
        }
        init = true;

        try
        {
            workingDir = ConfigHandler.getConfigDir().resolve("ichunutil_port");
            themesDir = workingDir.resolve("themes");
            Files.createDirectories(themesDir);

            for(String name : BUNDLED_THEMES)
            {
                Path target = themesDir.resolve(name + ".json");
                if(Files.exists(target))
                {
                    continue; // never overwrite a user's edited theme
                }
                try(InputStream in = ResourceHelper.class.getResourceAsStream("/ichunutil_port/themes/" + name + ".json"))
                {
                    if(in == null)
                    {
                        LOGGER.warn("Bundled theme {} is missing from the jar", name);
                        continue;
                    }
                    ConfigHandler.writeConfigAtomically(target, new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        }
        catch(IOException e)
        {
            LOGGER.warn("Could not set up the themes folder; the built-in default theme will be used", e);
            themesDir = null;
        }
    }

    /** @return the themes folder, or null if it could not be created. */
    public static @Nullable Path getThemesDir()
    {
        return themesDir;
    }

    /** Loads {@code <themes>/<name>.json}; keeps the current theme if that fails. */
    public static boolean loadTheme(String name)
    {
        Path dir = themesDir;
        if(name.isEmpty() || name.contains("/") || name.contains("\\") || name.contains(".."))
        {
            LOGGER.warn("Ignoring invalid theme name '{}'", name);
            return false;
        }
        return dir != null && Theme.loadTheme(dir.resolve(name + ".json"));
    }
}
