/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game check of Phase 4 (Gate 4): hats load, mobs and players render hats, killing a hatted mob unlocks the hat,
 * wearing is ownership-checked, attachments sync to the client and persist across a world reload.
 * Run with scripts/client-gametest.sh hats. Screenshots land in hats/build/run/clientGameTest/screenshots/.
 */
package ichunport.hats.gametest;

import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

public class HatsClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        check(snapshot.hats().size() > 100, "bundled hats extracted and loaded, got " + snapshot.hats().size());
        HatInfo hat = snapshot.get("Top Hat") != null && !snapshot.get("Top Hat").accessories().isEmpty() ? snapshot.get("Top Hat")
                : snapshot.hats().values().stream().filter(h -> !h.accessories().isEmpty()).findFirst().orElseThrow(() -> new AssertionError("no hat with accessories"));
        LOGGER.info("using hat {} with {} accessories", hat.name(), hat.accessories().size());
        Path testHeadInfo = ensureHeadInfo();
        try
        {
            run(context, hat);
        }
        finally
        {
            if(testHeadInfo != null)
            {
                try
                {
                    Files.deleteIfExists(testHeadInfo); //don't let the stand-in table shadow the real one in later runs
                }
                catch(IOException e)
                {
                    LOGGER.warn("cannot delete {}", testHeadInfo, e);
                }
                HeadHandler.load();
            }
        }
        LOGGER.info("Hats client gametest passed");
    }

    private void run(ClientGameTestContext context, HatInfo hat)
    {
        String name = hat.name();

        TestWorldSave save;
        int zombieId;
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            world.getConnection().waitForChunksRender();

            // 1. Survival: wearing a hat that isn't owned is refused.
            boolean refused = world.getServer().computeOnServer(server -> {
                ServerPlayer player = player(server);
                player.setGameMode(GameType.SURVIVAL);
                return !HatHandler.setPlayerHat(player, HatPart.of(name));
            });
            check(refused, "survival player can't wear a hat they don't own");

            // 2. Killing a hatted mob unlocks the hat and its accessories.
            HatPart mobHat = hat.asHatPart(1).mapTree(p -> p.withShowing(true));
            int victim = world.getServer().computeOnServer(server -> spawnZombie(server, mobHat, -4, 0)).getId(); //behind the player, so its death puff stays out of the screenshots
            world.getServer().runOnServer(server -> {
                ServerPlayer player = player(server);
                ServerLevel level = player.level();
                Entity zombie = level.getEntity(victim);
                check(zombie instanceof Zombie, "test zombie spawned");
                ((Zombie)zombie).hurtServer(level, level.damageSources().playerAttack(player), 1000F);
            });
            context.waitTicks(2);
            PlayerHats owned = world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)));
            check(owned.get(name) != null && owned.get(name).count() == 1, "kill unlocked the hat, inventory " + owned.inventory());
            check(owned.get(name).children().size() == hat.accessories().size(), "kill unlocked the accessories too");

            // 3. Now wearing it is allowed, with one accessory showing.
            HatPart wear = HatPart.of(name).withChildren(List.of(HatPart.of(hat.accessories().get(0).name())));
            check(world.getServer().computeOnServer(server -> HatHandler.setPlayerHat(player(server), wear)), "owned hat can be worn");

            // 4. The inventory (owner only) and worn hat (everyone) reached the client through attachment sync.
            context.waitTicks(5);
            check(context.computeOnClient(mc -> {
                PlayerHats clientHats = mc.player.getAttached(HatAttachments.PLAYER_HATS);
                return clientHats != null && clientHats.get(name) != null;
            }), "inventory synced to the client");
            check(context.computeOnClient(mc -> {
                EntityHat worn = mc.player.getAttached(HatAttachments.ENTITY_HAT);
                return worn != null && worn.hat().name().equals(name) && worn.hat().children().size() == 1;
            }), "worn hat synced to the client");

            // 5. Rendering: a hatted zombie in front of the player, and the player in third person.
            zombieId = world.getServer().computeOnServer(server -> spawnZombie(server, mobHat, 3, 1.2)).getId();
            context.waitTicks(30);
            check(context.computeOnClient(mc -> {
                Entity e = mc.level.getEntity(zombieId);
                return e != null && e.getAttached(HatAttachments.ENTITY_HAT) != null && e.getAttached(HatAttachments.ENTITY_HAT).hat().isAHat();
            }), "mob hat synced to the client");
            check(context.computeOnClient(mc -> HatModelCache.size() > 0), "the hat layer baked a hat while rendering");
            context.takeScreenshot("hats_on_zombie");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(5);
            context.takeScreenshot("hats_on_player");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        }

        // 6. Persistence: inventory, worn hat and the mob's hat survive a save and reload.
        try(TestSingleplayerContext world = save.open())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                ServerPlayer player = player(server);
                check(HatHandler.getPlayerHats(player).get(name) != null, "inventory persisted across reload");
                check(HatHandler.getHatPart(player).name().equals(name), "worn hat persisted across reload");
            });
            int found = world.getServer().computeOnServer(server -> {
                int n = 0;
                for(Entity e : player(server).level().getAllEntities())
                {
                    if(e instanceof Zombie z && HatHandler.getHatPart(z).name().equals(name))
                    {
                        n++;
                    }
                }
                return n;
            });
            check(found >= 1, "mob hat persisted across reload, found " + found);
        }

        // 7. Dedicated server (real network path): a mob's hat reaches a connected client.
        Properties props = new Properties();
        props.setProperty("online-mode", "false");
        try(TestDedicatedServerContext server = context.worldBuilder().createServer(props))
        {
            try(TestDedicatedServerConnection connection = server.connect())
            {
                connection.waitForChunksRender();
                HatPart mobHat = hat.asHatPart(1).mapTree(p -> p.withShowing(true));
                int id = server.computeOnServer(srv -> spawnZombie(srv, mobHat, 3, 0)).getId();
                context.waitTicks(20);
                String seen = context.computeOnClient(mc -> {
                    Entity e = mc.level.getEntity(id);
                    EntityHat h = e != null ? e.getAttached(HatAttachments.ENTITY_HAT) : null;
                    return h != null ? h.hat().name() : null;
                });
                check(name.equals(seen), "dedicated server synced the mob hat to the client, got " + seen);
                context.takeScreenshot("hats_dedicated_server");
            }
        }
    }

    private static ServerPlayer player(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers().get(0);
    }

    /** A no-AI zombie {@code forward} blocks ahead of and {@code side} blocks left of the player, facing them, wearing {@code hat}. */
    private static Zombie spawnZombie(MinecraftServer server, HatPart hat, double forward, double side)
    {
        ServerPlayer player = player(server);
        ServerLevel level = player.level();
        Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        check(zombie != null, "zombie created");
        double yaw = Math.toRadians(player.getYRot());
        double x = player.getX() - Math.sin(yaw) * forward + Math.cos(yaw) * side;
        double z = player.getZ() + Math.cos(yaw) * forward + Math.sin(yaw) * side;
        float facing = player.getYRot() + 180F;
        zombie.snapTo(x, player.getY(), z, facing, 0F);
        zombie.setYHeadRot(facing);
        zombie.setYBodyRot(facing);
        zombie.setNoAi(true);
        zombie.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
        level.addFreshEntity(zombie);
        return zombie;
    }

    /** Until the vanilla head info table is merged (task P4-HEADINFO), give the zombie and player one from the config dir. */
    private static Path ensureHeadInfo()
    {
        if(HeadHandler.get(EntityTypes.ZOMBIE) != null && HeadHandler.get(EntityTypes.PLAYER) != null)
        {
            return null;
        }
        Path file = HeadHandler.getConfigDir().resolve("minecraft.json");
        try
        {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "{ \"zombie\": { \"modelPath\": [\"head\"] }, \"player\": { \"modelPath\": [\"head\"] } }", StandardCharsets.UTF_8);
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot write test head info", e);
        }
        HeadHandler.load();
        check(HeadHandler.get(EntityTypes.ZOMBIE) != null, "test head info loaded");
        return file;
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Hats check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
