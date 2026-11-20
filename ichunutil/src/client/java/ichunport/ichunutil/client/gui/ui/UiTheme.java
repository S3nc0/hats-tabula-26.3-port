/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ichunport.ichunutil.common.config.ConfigHandler;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * The active UI theme. Bundled themes are {@code /ichunutil_port/themes/ui/<name>.json} on the classpath; users can add
 * more in {@code config/ichunutil_port/themes/ui/}. A broken or unknown theme keeps the current theme with a warning. Bundled: {@code classic} (default) and {@code dark}, the two Cobble M3 themes; {@code light} is an alias of {@code classic}.
 */
public final class UiTheme
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");
    public static final String DEFAULT = "classic";

    private static volatile UiTokens tokens = loadBundled(DEFAULT);
    private static volatile boolean animations = false;

    private UiTheme() {}

    public static UiTokens tokens()
    {
        return tokens;
    }

    public static boolean animations()
    {
        return animations;
    }

    public static void setAnimations(boolean on)
    {
        animations = on;
    }

    /** Switches theme; returns false (and keeps the current one) when it can't be loaded. */
    public static boolean select(String name)
    {
        UiTokens t = load(name);
        if(t == null)
        {
            LOGGER.warn("UI theme '{}' not found or invalid, keeping '{}'", name, tokens.name());
            return false;
        }
        tokens = t;
        return true;
    }

    public static @Nullable UiTokens load(String name)
    {
        String n = name.toLowerCase(Locale.ROOT);
        if(n.equals("light"))
        {
            n = "classic"; // the pre-Cobble light theme became Classic; keep old configs working
        }
        if(!n.matches("[a-z0-9_\\-]+"))
        {
            return null;
        }
        try
        {
            Path user = ConfigHandler.getConfigDir().resolve("ichunutil_port").resolve("themes").resolve("ui").resolve(n + ".json");
            if(Files.isRegularFile(user))
            {
                try(Reader r = Files.newBufferedReader(user, StandardCharsets.UTF_8))
                {
                    return parse(r);
                }
            }
        }
        catch(IOException | RuntimeException e)
        {
            LOGGER.warn("Could not read user UI theme {}", n, e);
        }
        try
        {
            return loadBundled(n);
        }
        catch(RuntimeException e)
        {
            return null;
        }
    }

    /** A bundled theme; throws if it is missing or broken (that is a build bug, caught by UiTokensTest). */
    public static UiTokens loadBundled(String name)
    {
        try(InputStream in = UiTheme.class.getResourceAsStream("/ichunutil_port/themes/ui/" + name + ".json"))
        {
            if(in == null)
            {
                throw new IllegalArgumentException("no bundled UI theme " + name);
            }
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        catch(IOException e)
        {
            throw new IllegalStateException("could not read bundled UI theme " + name, e);
        }
    }

    private static UiTokens parse(Reader r)
    {
        JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
        return UiTokens.parse(json);
    }
}
