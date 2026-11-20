/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game check of the /hats command suite (HAT-12): setHat, getHat, addCount, remove, clear, reload,
 * reextract hats, and hat-name tab-completion suggestions.
 * Run with scripts/client-gametest.sh hats.
 */
package ichunport.hats.gametest;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import ichunport.hats.common.command.CommandHats;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.data.PlayerHats;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

public class CommandsClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        HatInfo baseHat = snapshot.get("Top Hat") != null && !snapshot.get("Top Hat").accessories().isEmpty()
                ? snapshot.get("Top Hat")
                : snapshot.hats().values().stream().filter(h -> !h.accessories().isEmpty()).findFirst()
                        .orElseThrow(() -> new AssertionError("no hat with accessories"));
        String hatName = baseHat.name();
        String accName = baseHat.accessories().get(0).name();
        String otherHat = snapshot.get("Sombrero") != null ? "Sombrero"
                : snapshot.hats().keySet().stream().filter(n -> !n.equals(hatName)).findFirst()
                        .orElseThrow(() -> new AssertionError("need a second hat"));

        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();

            // 1. setHat on player (survival, without owning it) and with an accessory
            world.getServer().runOnServer(server -> player(server).setGameMode(GameType.SURVIVAL));
            world.getServer().runCommand("hats setHat @p \"" + hatName + ":" + accName + "\"");
            HatPart worn = world.getServer().computeOnServer(server -> HatHandler.getHatPart(player(server)));
            check(worn.name().equals(hatName) && worn.showing() && worn.count() == 1
                    && worn.children().size() == 1 && worn.children().get(0).name().equals(accName),
                    "setHat sets worn hat and accessory on player");

            context.waitTicks(5);
            check(context.computeOnClient(mc -> {
                EntityHat clientWorn = mc.player.getAttached(HatAttachments.ENTITY_HAT);
                return clientWorn != null && clientWorn.hat().name().equals(hatName)
                        && clientWorn.hat().children().size() == 1;
            }), "setHat synced worn hat to client");

            // 2. setHat silent on a spawned zombie (unquoted single-word hat if Sombrero, else quoted)
            int zombieId = world.getServer().computeOnServer(server -> {
                ServerPlayer player = player(server);
                ServerLevel level = player.level();
                Zombie z = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                check(z != null, "zombie created for command test");
                z.snapTo(player.getX() + 2, player.getY(), player.getZ(), 0F, 0F);
                z.setNoAi(true);
                level.addFreshEntity(z);
                return z.getId();
            });
            String otherArg = otherHat.contains(" ") ? "\"" + otherHat + "\"" : otherHat;
            world.getServer().runCommand("hats setHat @e[type=minecraft:zombie,limit=1,sort=nearest] silent " + otherArg);
            HatPart zombieHat = world.getServer().computeOnServer(server -> {
                Zombie z = (Zombie)player(server).level().getEntity(zombieId);
                return HatHandler.getHatPart(z);
            });
            check(zombieHat.name().equals(otherHat), "setHat silent sets worn hat on mob");

            // 3. setHat rejects unknown hat and unknown/mismatched accessory
            world.getServer().runCommand("hats setHat @p \"NoSuchHat_XYZ\"");
            world.getServer().runCommand("hats setHat @p \"" + hatName + ":NoSuchAccessory_XYZ\"");
            HatPart stillWorn = world.getServer().computeOnServer(server -> HatHandler.getHatPart(player(server)));
            check(stillWorn.name().equals(hatName), "setHat rejects unknown hat and accessory names");

            // 4. getHat runs cleanly on hatted player and unhatted zombie, and formats tree with colour
            world.getServer().runCommand("hats getHat @p");
            world.getServer().runOnServer(server -> {
                Zombie z = (Zombie)player(server).level().getEntity(zombieId);
                z.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(HatPart.EMPTY));
            });
            world.getServer().runCommand("hats getHat @e[type=minecraft:zombie,limit=1,sort=nearest]");
            String formatted = CommandHats.formatHatPart(
                    worn.withColour(new HatPart.Colour(0.5F, 0F, 0F, 0F), HatPart.Hsb.NONE, true));
            check(formatted.contains(hatName) && formatted.contains(accName) && formatted.contains("colour=") && formatted.contains("enchanted"),
                    "getHat formats hat name, accessory, and colour: " + formatted);

            // 5. addCount: positive, negative, clamp at 0, cap at MAX_COUNT, accessory count, unowned negative
            world.getServer().runCommand("hats clear @p");
            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" 5");
            check(inventory(world, hatName).count() == 5, "addCount adds positive count");

            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" -2");
            check(inventory(world, hatName).count() == 3, "addCount subtracts negative count");

            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" -10");
            check(inventory(world, hatName).count() == 0, "addCount clamps count at 0");

            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" " + HatHandler.MAX_COUNT);
            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" 10");
            check(inventory(world, hatName).count() == HatHandler.MAX_COUNT, "addCount caps count at MAX_COUNT");

            world.getServer().runCommand("hats addCount @p \"" + hatName + ":" + accName + "\" 4");
            HatPart afterAcc = inventory(world, hatName);
            check(afterAcc.count() == HatHandler.MAX_COUNT && afterAcc.child(accName) != null && afterAcc.child(accName).count() == 4,
                    "addCount adds accessory count without altering base count");

            world.getServer().runCommand("hats addCount @p " + otherArg + " -5");
            check(inventory(world, otherHat) == null, "addCount ignores negative delta for unowned hat");

            // 6. remove: accessory only, then base hat
            world.getServer().runCommand("hats remove @p \"" + hatName + ":" + accName + "\"");
            HatPart afterAccRemove = inventory(world, hatName);
            check(afterAccRemove != null && afterAccRemove.child(accName) == null, "remove removes accessory from inventory hat");

            world.getServer().runCommand("hats remove @p \"" + hatName + "\"");
            check(inventory(world, hatName) == null, "remove removes base hat from inventory");

            // 7. clear
            world.getServer().runCommand("hats addCount @p \"" + hatName + "\" 1");
            world.getServer().runCommand("hats addCount @p " + otherArg + " 2");
            check(world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)).inventory().size()) == 2,
                    "inventory has 2 hats before clear");
            world.getServer().runCommand("hats clear @p");
            check(world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)).inventory().isEmpty()),
                    "clear empties player inventory");
            context.waitTicks(5);
            check(context.computeOnClient(mc -> {
                PlayerHats clientHats = mc.player.getAttached(HatAttachments.PLAYER_HATS);
                return clientHats != null && clientHats.inventory().isEmpty();
            }), "clear synced empty inventory to client");

            // 8. Suggestions
            List<String> suggestions = world.getServer().computeOnServer(server -> {
                CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
                ParseResults<CommandSourceStack> parsed = dispatcher.parse("hats setHat @p \"" + hatName, server.createCommandSourceStack());
                Suggestions s = dispatcher.getCompletionSuggestions(parsed).join();
                return s.getList().stream().map(Suggestion::getText).toList();
            });
            check(suggestions.stream().anyMatch(s -> s.contains(hatName + ":" + accName)),
                    "hat-name suggestions include quoted base:accessory from snapshot");

            // 9. reload
            int genBeforeReload = HatResourceHandler.snapshot().generation();
            world.getServer().runCommand("hats reload");
            world.getServer().waitFor(server -> HatResourceHandler.snapshot().generation() > genBeforeReload);
            check(HatResourceHandler.snapshot().hats().size() > 100, "reload refreshed hat snapshot");

            // 10. reextract hats (restores missing file without overwriting existing files)
            testReextract(world, otherHat);
        }
        LOGGER.info("Commands client gametest passed");
    }

    private static void testReextract(TestSingleplayerContext world, String targetHatName)
    {
        Path hatsDir = HatResourceHandler.getHatsDir();
        Path missingCandidate = hatsDir.resolve(targetHatName + ".tbl");
        if(!Files.isRegularFile(missingCandidate))
        {
            missingCandidate = hatsDir.resolve(targetHatName).resolve(targetHatName + ".tbl");
        }
        Path existingCandidate = hatsDir.resolve("Top Hat").resolve("Top Hat.tbl");
        if(!Files.isRegularFile(missingCandidate) || !Files.isRegularFile(existingCandidate))
        {
            throw new AssertionError("expected bundled .tbl files under " + hatsDir);
        }
        byte[] backup;
        FileTime existingTimeBefore;
        try
        {
            backup = Files.readAllBytes(missingCandidate);
            existingTimeBefore = Files.getLastModifiedTime(existingCandidate);
            Files.delete(missingCandidate);
        }
        catch(IOException e)
        {
            throw new AssertionError("failed preparing reextract test", e);
        }

        try
        {
            int genBefore = HatResourceHandler.snapshot().generation();
            world.getServer().runCommand("hats reextract hats");
            world.getServer().waitFor(server -> HatResourceHandler.snapshot().generation() > genBefore);

            check(Files.isRegularFile(missingCandidate), "reextract hats restored missing bundled file");
            check(Files.getLastModifiedTime(existingCandidate).equals(existingTimeBefore),
                    "reextract hats did not overwrite existing file");
            check(HatResourceHandler.snapshot().get(targetHatName) != null,
                    "reextract hats reloaded restored hat into snapshot");
        }
        catch(IOException e)
        {
            throw new AssertionError("failed verifying reextract test", e);
        }
        finally
        {
            if(!Files.isRegularFile(missingCandidate))
            {
                try
                {
                    Files.write(missingCandidate, backup);
                }
                catch(IOException e)
                {
                    LOGGER.warn("could not restore {}", missingCandidate, e);
                }
            }
        }
    }

    private static HatPart inventory(TestSingleplayerContext world, String name)
    {
        return world.getServer().computeOnServer(server -> HatHandler.getPlayerHats(player(server)).get(name));
    }

    private static ServerPlayer player(MinecraftServer server)
    {
        return server.getPlayerList().getPlayers().get(0);
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Commands check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
