/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * Visual check of the bundled vanilla head info (HAT-14): the mobs docs/HEAD_INFO_AUDIT.md flags as unsure, adult and
 * baby, each wearing the same hat, lined up in front of the camera. One screenshot per group; a person checks the
 * pictures. The code checks that every mob got head info and that the hat reached the client.
 */
package ichunport.hats.gametest;

import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class HeadInfoClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    /** Groups of "id" or "id:baby", one screenshot each. */
    private static final String[][] GROUPS = {
            { "copper_golem", "armadillo", "armadillo:baby", "donkey:baby", "mule:baby" },
            { "chicken:baby", "hoglin:baby", "zoglin:baby", "goat", "goat:baby" },
            { "nautilus", "zombie_nautilus", "creaking", "pufferfish", "tropical_fish" },
            { "slime", "magma_cube", "sulfur_cube", "snow_golem", "bogged", "witch" },
            { "zombie:baby", "villager:baby", "wolf", "wolf:baby", "axolotl:baby", "pig:baby" },
    };

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.awaitLoaded();
        HatPart hat = HatPart.of("Top Hat");
        check(HatResourceHandler.snapshot().get("Top Hat") != null, "Top Hat is loaded");
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                ServerPlayer player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
                player.snapTo(player.getX(), player.getY(), player.getZ(), 0F, 15F);
            });
            context.waitTicks(5);
            for(int g = 0; g < GROUPS.length; g++)
            {
                String[] group = GROUPS[g];
                List<Integer> ids = world.getServer().computeOnServer(server -> spawnRow(server, group, hat));
                context.waitTicks(20);
                boolean synced = context.computeOnClient(mc -> {
                    for(int id : ids)
                    {
                        Entity e = mc.level.getEntity(id);
                        if(e == null || e.getAttached(HatAttachments.ENTITY_HAT) == null || !e.getAttached(HatAttachments.ENTITY_HAT).hat().isAHat())
                        {
                            return false;
                        }
                    }
                    return true;
                });
                check(synced, "group " + (g + 1) + " hats synced to the client: " + String.join(", ", group));
                context.takeScreenshot("head_info_group_" + (g + 1));
                world.getServer().runOnServer(server -> {
                    for(int id : ids)
                    {
                        Entity e = server.getPlayerList().getPlayers().get(0).level().getEntity(id);
                        if(e != null)
                        {
                            e.discard();
                        }
                    }
                });
                context.waitTicks(2);
            }
        }
        LOGGER.info("Head info client gametest passed");
    }

    private static List<Integer> spawnRow(MinecraftServer server, String[] group, HatPart hat)
    {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
        ServerLevel level = player.level();
        List<Integer> ids = new ArrayList<>();
        for(int i = 0; i < group.length; i++)
        {
            String[] spec = group[i].split(":");
            Identifier id = Identifier.withDefaultNamespace(spec[0]);
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(id);
            check(HeadHandler.get(id) != null && HeadHandler.get(id).canWearHat(), spec[0] + " has head info");
            Entity entity = type.create(level, EntitySpawnReason.COMMAND);
            check(entity instanceof Mob, spec[0] + " is a mob");
            Mob mob = (Mob)entity;
            if(spec.length > 1)
            {
                mob.setBaby(true);
            }
            double side = (i - (group.length - 1) / 2D) * 2.2D;
            double x = player.getX() - side; //yaw 0 looks along +z, so +x is on the screen's left
            double z = player.getZ() + 7D;
            mob.snapTo(x, player.getY(), z, 180F, 0F);
            mob.setYHeadRot(180F);
            mob.setYBodyRot(180F);
            mob.setNoAi(true);
            mob.setNoGravity(true);
            mob.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
            level.addFreshEntity(mob);
            ids.add(mob.getId());
        }
        return ids;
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
