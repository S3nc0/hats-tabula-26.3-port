/*
 * iChunUtil / Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: the 1.16 handler read heads.zip (class-keyed, SRG field names) and
 * resolved fields by reflection. This one reads entity-id-keyed JSON: the bundled
 * /hats_port/head_info/minecraft.json, then every config/hats_port/head_info/<namespace>.json (for mod mobs, or to
 * override vanilla entries). An entry may carry a "baby" object whose fields override the adult ones for babies.
 * Bad entries are logged and skipped; nothing here throws into the game.
 */
package ichunport.hats.common.head;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class HeadHandler
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");
    private static final Pattern PART_NAME = Pattern.compile("[a-z0-9_]{1,64}");
    private static final int MAX_ADDITIONAL_HEADS = 8;

    private static volatile Map<Identifier, HeadInfo> infos = Map.of();

    private HeadHandler() {}

    public static Path getConfigDir()
    {
        return FabricLoader.getInstance().getConfigDir().resolve("hats_port").resolve("head_info");
    }

    /** The head info for an entity type, or null when the mob has none (so it can't wear hats). */
    @Nullable
    public static HeadInfo get(EntityType<?> type)
    {
        return infos.get(EntityType.getKey(type));
    }

    @Nullable
    public static HeadInfo get(Identifier entityId)
    {
        return infos.get(entityId);
    }

    public static Map<Identifier, HeadInfo> all()
    {
        return infos;
    }

    /** (Re)loads the bundled and config head infos. Safe to call from any thread; readers see the old map until the swap. */
    public static synchronized void load()
    {
        Map<Identifier, HeadInfo> map = new HashMap<>();
        try(InputStream in = HeadHandler.class.getResourceAsStream("/hats_port/head_info/minecraft.json"))
        {
            if(in == null)
            {
                LOGGER.error("Bundled head info /hats_port/head_info/minecraft.json is missing; no mob will wear hats");
            }
            else
            {
                readFile("minecraft", new InputStreamReader(in, StandardCharsets.UTF_8), "bundled minecraft.json", map);
            }
        }
        catch(IOException | RuntimeException e)
        {
            LOGGER.error("Error reading bundled head info", e);
        }

        Path dir = getConfigDir();
        if(Files.isDirectory(dir))
        {
            try(DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.json"))
            {
                for(Path file : files)
                {
                    String fileName = file.getFileName().toString();
                    String namespace = fileName.substring(0, fileName.length() - ".json".length());
                    if(!Identifier.isValidNamespace(namespace))
                    {
                        LOGGER.warn("Head info file name {} is not a valid namespace; skipping it", fileName);
                        continue;
                    }
                    try(Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8))
                    {
                        readFile(namespace, reader, file.toString(), map);
                    }
                    catch(IOException | RuntimeException e)
                    {
                        LOGGER.warn("Error reading head info {}: {}", file, e.toString());
                    }
                }
            }
            catch(IOException e)
            {
                LOGGER.warn("Cannot list {}: {}", dir, e.toString());
            }
        }
        infos = Map.copyOf(map);
        LOGGER.info("Loaded head info for {} entity types", map.size());
    }

    private static void readFile(String namespace, Reader reader, String source, Map<Identifier, HeadInfo> into)
    {
        JsonElement root = JsonParser.parseReader(reader);
        if(!root.isJsonObject())
        {
            LOGGER.warn("Head info {} is not a JSON object; skipping it", source);
            return;
        }
        for(Map.Entry<String, JsonElement> entry : root.getAsJsonObject().entrySet())
        {
            Identifier id = Identifier.tryBuild(namespace, entry.getKey());
            if(id == null || !entry.getValue().isJsonObject())
            {
                LOGGER.warn("Bad head info entry {} in {}; skipping it", entry.getKey(), source);
                continue;
            }
            try
            {
                into.put(id, parse(entry.getValue().getAsJsonObject(), HeadInfo.DEFAULT, true));
            }
            catch(IllegalArgumentException | IllegalStateException | UnsupportedOperationException e)
            {
                LOGGER.warn("Bad head info for {} in {}: {}", id, source, e.getMessage());
            }
        }
    }

    /**
     * @param d          the values used for fields the object leaves out (the defaults, or the adult entry for "baby")
     * @param topLevel   only a top-level entry may have additionalHeads and a baby override
     */
    static HeadInfo parse(JsonObject o, HeadInfo d, boolean topLevel)
    {
        List<String> path = d.modelPath();
        if(o.has("modelPath"))
        {
            path = new ArrayList<>();
            for(JsonElement e : o.getAsJsonArray("modelPath"))
            {
                String part = e.getAsString();
                if(!PART_NAME.matcher(part).matches())
                {
                    throw new IllegalArgumentException("modelPath segment '" + part + "' is not a model part name");
                }
                path.add(part);
            }
            if(path.isEmpty() || path.size() > 16)
            {
                throw new IllegalArgumentException("modelPath must have 1 to 16 segments");
            }
        }
        List<HeadInfo> additional = new ArrayList<>();
        if(o.has("additionalHeads"))
        {
            if(!topLevel)
            {
                throw new IllegalArgumentException("additionalHeads can't be nested");
            }
            JsonArray heads = o.getAsJsonArray("additionalHeads");
            if(heads.size() > MAX_ADDITIONAL_HEADS)
            {
                throw new IllegalArgumentException("more than " + MAX_ADDITIONAL_HEADS + " additionalHeads");
            }
            for(JsonElement e : heads)
            {
                additional.add(parse(e.getAsJsonObject(), HeadInfo.DEFAULT, false));
            }
        }
        HeadInfo adult = new HeadInfo(path,
                bool(o, "isBoss", d.isBoss()),
                bool(o, "noTopInfo", d.noTopInfo()),
                bool(o, "affectedByInvisibility", d.affectedByInvisibility()),
                vec(o, "headTopCenter", d.headTopCenter()),
                num(o, "headScale", d.headScale()),
                num(o, "hatTiltPitch", d.hatTiltPitch()),
                num(o, "hatTiltYaw", d.hatTiltYaw()),
                vec(o, "headArmorOffset", d.headArmorOffset()),
                num(o, "headArmorScale", d.headArmorScale()),
                null,
                additional);
        if(o.has("baby"))
        {
            if(!topLevel)
            {
                throw new IllegalArgumentException("baby can't be nested");
            }
            HeadInfo baby = parse(o.getAsJsonObject("baby"), adult, false);
            adult = new HeadInfo(adult.modelPath(), adult.isBoss(), adult.noTopInfo(), adult.affectedByInvisibility(), adult.headTopCenter(),
                    adult.headScale(), adult.hatTiltPitch(), adult.hatTiltYaw(), adult.headArmorOffset(), adult.headArmorScale(),
                    new HeadInfo(baby.modelPath(), adult.isBoss(), baby.noTopInfo(), baby.affectedByInvisibility(), baby.headTopCenter(),
                            baby.headScale(), baby.hatTiltPitch(), baby.hatTiltYaw(), baby.headArmorOffset(), baby.headArmorScale(), null, List.of()),
                    adult.additionalHeads());
        }
        return adult;
    }

    private static boolean bool(JsonObject o, String key, boolean def)
    {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsBoolean() : def;
    }

    private static float num(JsonObject o, String key, float def)
    {
        if(!o.has(key) || o.get(key).isJsonNull())
        {
            return def;
        }
        float f = o.get(key).getAsFloat();
        if(!Float.isFinite(f) || Math.abs(f) > 1000F)
        {
            throw new IllegalArgumentException(key + " must be a finite number within +-1000");
        }
        return f;
    }

    private static float[] vec(JsonObject o, String key, float[] def)
    {
        if(!o.has(key) || o.get(key).isJsonNull())
        {
            return def;
        }
        JsonArray a = o.getAsJsonArray(key);
        if(a.size() != 3)
        {
            throw new IllegalArgumentException(key + " must have 3 numbers");
        }
        float[] v = new float[3];
        for(int i = 0; i < 3; i++)
        {
            v[i] = a.get(i).getAsFloat();
            if(!Float.isFinite(v[i]) || Math.abs(v[i]) > 1000F)
            {
                throw new IllegalArgumentException(key + " must hold finite numbers within +-1000");
            }
        }
        return v;
    }
}
