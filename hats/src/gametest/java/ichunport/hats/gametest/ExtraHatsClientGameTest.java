/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game check of the generated hats (HAT_PLAN.md): every hat in the bundled hats_extra.zip is extracted and loaded,
 * its hats-lang-key resolves to a translated name, and a sample is worn by the player and by mobs (screenshots).
 */
package ichunport.hats.gametest;

import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class ExtraHatsClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");
    /** Three hats for the player; two big ones for husks (they do not burn in daylight, so the hats stay readable). */
    private static final List<String> PLAYER_HATS = List.of("Bucket Hat", "Umbrella Hat", "The Weekend Fedora");
    private static final List<String> MOB_HATS = List.of("Lush Grotto", "Castle in the Clouds");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        List<String> bundled = bundledExtraHats();
        check(bundled.size() >= 30, "hats_extra.zip holds the generated hats, got " + bundled.size());
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        List<String> problems = new ArrayList<>();
        for(String name : bundled)
        {
            HatInfo info = snapshot.get(name);
            if(info == null)
            {
                problems.add(name + ": not loaded");
                continue;
            }
            String key = info.langKey();
            if(key == null)
            {
                problems.add(name + ": no hats-lang-key");
                continue;
            }
            String translated = context.computeOnClient(mc -> Language.getInstance().has(key) ? I18n.get(key) : null);
            if(!name.equals(translated))
            {
                problems.add(name + ": lang key " + key + " gives " + translated);
            }
        }
        check(problems.isEmpty(), "every generated hat loads with a translated name: " + problems);

        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> player(server).setGameMode(GameType.CREATIVE));
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
            for(String name : PLAYER_HATS)
            {
                HatPart part = snapshot.get(name).asHatPart(1).mapTree(p -> p.withShowing(true));
                check(world.getServer().computeOnServer(server -> HatHandler.setPlayerHat(player(server), part)), "player can wear " + name);
                context.waitTicks(10);
                check(context.computeOnClient(mc -> {
                    EntityHat worn = mc.player.getAttached(HatAttachments.ENTITY_HAT);
                    return worn != null && worn.hat().name().equals(name);
                }), name + " synced to the client");
                context.takeScreenshot("extra_hat_player_" + name.toLowerCase().replace(' ', '_'));
            }
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            for(int i = 0; i < MOB_HATS.size(); i++)
            {
                HatPart part = snapshot.get(MOB_HATS.get(i)).asHatPart(1).mapTree(p -> p.withShowing(true));
                double side = i == 0 ? 1.3 : -1.3;
                world.getServer().runOnServer(server -> spawnHusk(server, part, 3.5, side));
            }
            context.waitTicks(30);
            context.takeScreenshot("extra_hats_on_mobs");
        }
        LOGGER.info("Extra hats client gametest passed ({} generated hats)", bundled.size());
    }

    /** Base hat names (not accessories) in the bundled hats_extra.zip. */
    private static List<String> bundledExtraHats()
    {
        List<String> names = new ArrayList<>();
        try(InputStream in = HatResourceHandler.class.getResourceAsStream("/hats_extra.zip"))
        {
            check(in != null, "hats_extra.zip is in the jar");
            try(ZipInputStream zip = new ZipInputStream(in))
            {
                for(ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry())
                {
                    String n = e.getName();
                    if(n.endsWith(".tbl") && !n.contains("/"))
                    {
                        names.add(n.substring(0, n.length() - 4));
                    }
                }
            }
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot read hats_extra.zip", e);
        }
        return names;
    }

    private static ServerPlayer player(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void spawnHusk(MinecraftServer server, HatPart hat, double forward, double side)
    {
        ServerPlayer player = player(server);
        ServerLevel level = player.level();
        Husk zombie = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        check(zombie != null, "husk created");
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
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Extra hats check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
