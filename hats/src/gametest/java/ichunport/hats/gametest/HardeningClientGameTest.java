/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * Phase 7 hardening: 100 hatted mobs on screen (frame time, no spikes) and repeated resource/hat reloads (no texture leak).
 * Frame times are logged so a person can compare machines; the limits below are loose on purpose and only catch
 * regressions like re-baking every frame or a stall per mob.
 */
package ichunport.hats.gametest;

import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class HardeningClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");
    private static final int MOBS = 100;
    private static final int FRAMES = 120;
    private static final int RELOADS = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        List<String> names = new ArrayList<>(snapshot.hats().keySet());
        names.sort(null);
        List<String> used = names.subList(0, Math.min(20, names.size()));
        check(used.size() >= 5, "at least 5 hats loaded (" + names.size() + ")");
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set midnight"); //zombies don't burn at night
                player.snapTo(player.getX(), player.getY() + 6D, player.getZ(), 0F, 30F);
            });
            context.waitTicks(5);
            List<Integer> ids = world.getServer().computeOnServer(server -> spawnGrid(server));
            context.waitTicks(20);
            check(context.computeOnClient(mc -> ids.stream().allMatch(id -> mc.level.getEntity(id) != null)), MOBS + " zombies on the client");

            long[] bare = measure(context);
            context.takeScreenshot("hardening_100_bare");

            world.getServer().runOnServer(server -> {
                ServerLevel level = server.getPlayerList().getPlayers().get(0).level();
                for(int i = 0; i < ids.size(); i++)
                {
                    level.getEntity(ids.get(i)).setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(HatPart.of(used.get(i % used.size()))));
                }
            });
            context.waitTicks(20);
            check(context.computeOnClient(mc -> ids.stream().allMatch(id -> hatted(mc.level.getEntity(id)))), "hats synced to all " + MOBS + " zombies");
            context.waitTicks(20); //let every hat bake
            long[] hatted = measure(context);
            context.takeScreenshot("hardening_100_hatted");
            LOGGER.info("frame time without hats: {}", describe(bare));
            LOGGER.info("frame time with hats:    {}", describe(hatted));
            check(median(hatted) < Math.max(median(bare) * 3, median(bare) + 8_000_000L), "median frame time with hats within 3x (or +8 ms) of without");
            check(hatted[hatted.length - 1] < Math.max(median(hatted) * 6, 50_000_000L), "no frame-time spike with hats (max < 6x median or 50 ms)");

            //Memory: F3+T and hat reloads must not grow the texture count. The first reload also drops textures earlier
            //tests in this run baked, so the steady-state count is taken after it.
            check(context.computeOnClient(mc -> HatModelCache.liveTextures()) > 0, "hat textures registered");
            check(context.computeOnClient(HardeningClientGameTest::registeredHatTextures) == context.computeOnClient(mc -> HatModelCache.liveTextures()), "texture manager holds exactly the cache's textures");
            int baseline = -1;
            for(int r = 1; r <= RELOADS; r++)
            {
                CompletableFuture<Void> packs = context.computeOnClient(Minecraft::reloadResourcePacks);
                context.waitFor(mc -> packs.isDone() && mc.gui.overlay() == null, 1200);
                HatResourceHandler.reload().join();
                context.waitTicks(30); //clear on the render thread, then re-bake
                int live = context.computeOnClient(mc -> HatModelCache.liveTextures());
                int registered = context.computeOnClient(HardeningClientGameTest::registeredHatTextures);
                LOGGER.info("reload {}: live hat textures {}, registered {}", r, live, registered);
                check(live == registered, "reload " + r + ": no orphaned hat textures (" + registered + ")");
                if(baseline < 0)
                {
                    baseline = live;
                    check(baseline >= used.size(), "every hat in view re-baked after reload (" + baseline + " textures)");
                }
                check(live == baseline, "reload " + r + " keeps " + baseline + " hat textures");
            }
            context.takeScreenshot("hardening_after_reloads");
        }
        context.waitTicks(5);
        check(context.computeOnClient(mc -> HatModelCache.liveTextures()) == 0, "leaving the world releases every hat texture");
        check(context.computeOnClient(HardeningClientGameTest::registeredHatTextures) == 0, "texture manager holds no hat textures after leaving");
        LOGGER.info("Hardening client gametest passed");
    }

    private static List<Integer> spawnGrid(net.minecraft.server.MinecraftServer server)
    {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.level();
        List<Integer> ids = new ArrayList<>();
        for(int i = 0; i < MOBS; i++)
        {
            Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            double x = player.getX() + (i % 10 - 4.5D) * 1.5D;
            double z = player.getZ() + 6D + (i / 10) * 1.5D;
            zombie.snapTo(x, player.getY() - 6D, z, 180F, 0F);
            zombie.setYHeadRot(180F);
            zombie.setYBodyRot(180F);
            zombie.setNoAi(true);
            zombie.setNoGravity(true);
            zombie.setPersistenceRequired();
            level.addFreshEntity(zombie);
            ids.add(zombie.getId());
        }
        return ids;
    }

    private static boolean hatted(Entity e)
    {
        return e != null && e.getAttached(HatAttachments.ENTITY_HAT) != null && e.getAttached(HatAttachments.ENTITY_HAT).hat().isAHat();
    }

    /** Frame times (ns) of the next FRAMES frames, sorted. One frame is rendered per test tick. */
    private static long[] measure(ClientGameTestContext context)
    {
        context.waitTicks(10);
        long[] times = new long[FRAMES];
        for(int i = 0; i < FRAMES; i++)
        {
            context.waitTick();
            times[i] = context.computeOnClient(Minecraft::getFrameTimeNs);
        }
        Arrays.sort(times);
        return times;
    }

    private static long median(long[] sorted)
    {
        return sorted[sorted.length / 2];
    }

    private static String describe(long[] sorted)
    {
        return String.format("median %.2f ms, p95 %.2f ms, max %.2f ms", median(sorted) / 1e6, sorted[(int)(sorted.length * 0.95)] / 1e6, sorted[sorted.length - 1] / 1e6);
    }

    /** Textures in the TextureManager under hats_port:dynamic/ (the map is private; test-only reflection). */
    private static int registeredHatTextures(Minecraft mc)
    {
        try
        {
            Field field = TextureManager.class.getDeclaredField("byPath");
            field.setAccessible(true);
            Map<?, ?> byPath = (Map<?, ?>)field.get(mc.getTextureManager());
            int count = 0;
            for(Object key : byPath.keySet())
            {
                Identifier id = (Identifier)key;
                if(id.getNamespace().equals("hats_port") && id.getPath().startsWith("dynamic/"))
                {
                    count++;
                }
            }
            return count;
        }
        catch(ReflectiveOperationException e)
        {
            throw new AssertionError("can't read TextureManager.byPath", e);
        }
    }

    private static void check(boolean ok, String what)
    {
        if(!ok)
        {
            throw new AssertionError("check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
