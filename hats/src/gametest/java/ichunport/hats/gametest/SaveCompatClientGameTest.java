/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * HAT_PLAN.md compatibility gates for the 100 extra hats:
 *  1. Old saves: player hat data written in the 1.0.0-alpha.2 format (the PlayerHats/HatPart codecs are unchanged since
 *     that tag) is put into a real world save, the world is reopened, and the loaded inventory must encode back to
 *     exactly the same NBT: nothing lost or changed, including a hat that no longer exists in the pack.
 *  2. Extraction toggle: bundledExtraHats=false plus /hats reload removes the extra hats from the loaded set (files stay
 *     on disk, owned extra hats stay in the inventory); switching it back and reloading restores them.
 */
package ichunport.hats.gametest;

import com.mojang.serialization.Dynamic;
import ichunport.hats.HatsMod;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class SaveCompatClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");
    private static final String ATTACHMENT_KEY = "hats_port:player_hats";
    /** A hat the pack does not have: the inventory must keep it anyway. */
    private static final String GONE_HAT = "Hat Removed From The Pack";
    /**
     * Player hat data in the 1.0.0-alpha.2 format (HatPart.CODEC at tag v1.0.0-alpha.2): only non-default fields, as the
     * codec writes them. Counts, every flag, colour, HSB, a nested accessory tree, and an unknown hat.
     */
    private static final String ALPHA2_PLAYER_HATS = "{inventory:["
            + "{name:\"Top Hat\",count:3,favourite:1b,showing:1b,colour:[0.25f,0.5f,0.0f,0.1f],hsb:[0.5f,0.2f,0.1f],enchanted:1b,"
            + "children:[{name:\"Arrowed Top Hat\",count:1,showing:1b},"
            + "{name:\"One Man Army\",count:1,children:[{name:\"Minigun\",count:2,new:1b},{name:\"Missile Launcher\",count:1}]}]},"
            + "{name:\"Sombrero\",count:1,new:1b},"
            + "{name:\"Crown\",count:12,favourite:1b},"
            + "{name:\"" + GONE_HAT + "\",count:4,colour:[0.0f,0.0f,1.0f,0.0f]}"
            + "]}";
    private static final String MARKER_HAT = "Gametest Marker";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.awaitLoaded();
        oldSaveLoadsUnchanged(context);
        extraHatsToggle(context);
    }

    private static void oldSaveLoadsUnchanged(ClientGameTestContext context)
    {
        CompoundTag fixture = parse(ALPHA2_PLAYER_HATS);
        TestWorldSave save;
        // 1. A world whose player has some hat data, so the save has a hats_port:player_hats entry to replace.
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> player(server).setAttached(HatAttachments.PLAYER_HATS,
                    new PlayerHats(PlayerHats.CURRENT_VERSION, List.of(HatPart.of(MARKER_HAT)))));
            save = world.getWorldSave();
        }
        // 2. Swap the saved player hats for the alpha.2 data.
        int replaced = replaceInSave(save.getSaveDirectory(), fixture);
        check(replaced > 0, "found the saved " + ATTACHMENT_KEY + " entry to replace");
        // 3. Reopen and compare.
        try(TestSingleplayerContext world = save.open())
        {
            world.getConnection().waitForChunksRender();
            Tag loaded = world.getServer().computeOnServer(server -> PlayerHats.CODEC
                    .encodeStart(NbtOps.INSTANCE, HatHandler.getPlayerHats(player(server))).getOrThrow());
            check(fixture.equals(loaded), "alpha.2 player hats load unchanged:\n  saved  " + fixture + "\n  loaded " + loaded);
            boolean gone = world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)).get(GONE_HAT) != null);
            check(gone, "a hat missing from the pack stays in the inventory");
            // the 100 extra hats are only new names: none of them collides with an owned hat
            for(String name : List.of("Top Hat", "Sombrero", "Crown"))
            {
                check(HatResourceHandler.snapshot().get(name) != null, name + " still loads next to the extra hats");
            }
        }
        LOGGER.info("Old save check passed ({} owned hats, {} replaced entry)", fixture.getListOrEmpty("inventory").size(), replaced);
    }

    private static void extraHatsToggle(ClientGameTestContext context)
    {
        Path extraDir = HatResourceHandler.getHatsDir().resolve(HatResourceHandler.EXTRA_DIR);
        check(HatResourceHandler.snapshot().get("Bucket Hat") != null, "extra hats load by default");
        int withExtra = HatResourceHandler.snapshot().hats().size();
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> HatHandler.addHat(player(server), HatPart.of("Bucket Hat")));

            HatsMod.configServer.bundledExtraHats = false;
            try
            {
                int before = HatResourceHandler.snapshot().generation();
                world.getServer().runCommand("hats reload");
                context.waitFor(mc -> HatResourceHandler.snapshot().generation() > before, 400);
                HatResourceHandler.Snapshot off = HatResourceHandler.snapshot();
                check(off.get("Bucket Hat") == null && off.get("Lush Grotto") == null, "bundledExtraHats=false + /hats reload drops the extra hats");
                check(off.get("Top Hat") != null && off.get("Sombrero") != null, "the original hats stay loaded");
                check(withExtra - off.hats().size() >= 100, "about 100 hats fewer with the extra set off: " + withExtra + " -> " + off.hats().size());
                check(Files.isDirectory(extraDir) && hasTbl(extraDir), "the extracted extra hat files stay on disk");
                check(world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)).get("Bucket Hat") != null),
                        "an owned extra hat stays in the inventory while the set is off");
            }
            finally
            {
                HatsMod.configServer.bundledExtraHats = true;
            }
            int before = HatResourceHandler.snapshot().generation();
            world.getServer().runCommand("hats reload");
            context.waitFor(mc -> HatResourceHandler.snapshot().generation() > before, 400);
            check(HatResourceHandler.snapshot().get("Bucket Hat") != null && HatResourceHandler.snapshot().hats().size() == withExtra,
                    "switching it back on and reloading restores every extra hat");
        }
        LOGGER.info("Extra hats toggle check passed ({} hats with the extra set)", withExtra);
    }

    /** Replaces every {@value #ATTACHMENT_KEY} entry in the save's .dat files; returns how many were replaced. */
    private static int replaceInSave(Path saveDir, CompoundTag value)
    {
        int count = 0;
        List<Path> dats;
        try(Stream<Path> walk = Files.walk(saveDir))
        {
            dats = walk.filter(p -> p.toString().endsWith(".dat")).toList();
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot list " + saveDir, e);
        }
        for(Path dat : dats)
        {
            try
            {
                CompoundTag root = NbtIo.readCompressed(dat, NbtAccounter.unlimitedHeap());
                int n = replace(root, value);
                if(n > 0)
                {
                    NbtIo.writeCompressed(root, dat);
                    LOGGER.info("Put alpha.2 player hats into {}", saveDir.relativize(dat));
                    count += n;
                }
            }
            catch(IOException e)
            {
                LOGGER.debug("skipping {}: {}", dat, e.toString());
            }
        }
        return count;
    }

    private static int replace(Tag tag, CompoundTag value)
    {
        int n = 0;
        if(tag instanceof CompoundTag c)
        {
            for(String key : new ArrayList<>(c.keySet()))
            {
                if(key.equals(ATTACHMENT_KEY))
                {
                    c.put(key, value.copy());
                    n++;
                }
                else
                {
                    n += replace(c.get(key), value);
                }
            }
        }
        else if(tag instanceof ListTag l)
        {
            for(Tag t : l)
            {
                n += replace(t, value);
            }
        }
        return n;
    }

    private static boolean hasTbl(Path dir)
    {
        try(Stream<Path> walk = Files.walk(dir))
        {
            return walk.anyMatch(p -> p.toString().endsWith(".tbl"));
        }
        catch(IOException e)
        {
            return false;
        }
    }

    private static CompoundTag parse(String snbt)
    {
        try
        {
            CompoundTag tag = TagParser.parseCompoundFully(snbt);
            // sanity: the fixture must be readable by the codec as it stood at alpha.2 (unchanged since)
            PlayerHats.CODEC.parse(new Dynamic<>(NbtOps.INSTANCE, tag)).getOrThrow();
            return tag;
        }
        catch(Exception e)
        {
            throw new AssertionError("bad alpha.2 fixture", e);
        }
    }

    private static ServerPlayer player(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Save compat check failed: " + what);
        }
    }
}
