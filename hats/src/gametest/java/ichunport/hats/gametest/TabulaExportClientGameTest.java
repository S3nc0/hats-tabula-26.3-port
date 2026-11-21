/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * Gate 6 integration + visual gametest: builds a small model in Tabula's GUI (part + 2 boxes, rotated ornament,
 * loaded PNG texture), exports it to Hats (invoking tabula_port:hats_exported -> TabulaExportListener reload),
 * wears the exported hat on a zombie in-world, and takes a screenshot.
 */
package ichunport.hats.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class TabulaExportClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");
    private static final String HAT_NAME = "gametest_built_hat";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.awaitLoaded();
        Path testHeadInfo = ensureHeadInfo();
        Path textureFile = FabricLoader.getInstance().getGameDir().resolve("tabula/textures/gametest_crown.png");
        Path exportedFile = HatResourceHandler.getHatsDir().resolve(HAT_NAME + ".tbl");
        try
        {
            writeCrownPng(textureFile);
            //this test drives the legacy BNS workspace; the redesigned editor's export is covered by Tabula's own gametest
            boolean previousLegacy = setTabulaLegacyEditor(true);
            try
            {
                buildAndExportInEditor(context);
            }
            finally
            {
                setTabulaLegacyEditor(previousLegacy);
            }

            HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
            HatInfo exported = snapshot.get(HAT_NAME);
            check(exported != null, "tabula_port:hats_exported reloaded exported hat into HatResourceHandler.snapshot(): " + HAT_NAME);
            check(exported.project().texture() != null
                    && exported.project().allParts().size() == 2
                    && exported.project().allBoxes().size() == 2
                    && exported.project().allBoxes().get(0).dimX() == 10,
                    "exported hat preserved GUI-loaded texture, 2 parts, and edited box dimensions");

            context.runOnClient(mc -> mc.gui.setScreen(new TitleScreen()));
            context.waitForScreen(TitleScreen.class);

            try(TestSingleplayerContext world = context.worldBuilder().create())
            {
                world.getConnection().waitForChunksRender();
                HatPart wornHat = HatPart.of(HAT_NAME).withShowing(true);
                int zombieId = world.getServer().computeOnServer(server -> spawnZombie(server, wornHat, 2.8, 0.0).getId());
                context.waitTicks(20);
                check(context.computeOnClient(mc -> {
                    var entity = mc.level.getEntity(zombieId);
                    EntityHat attached = entity != null ? entity.getAttached(HatAttachments.ENTITY_HAT) : null;
                    return attached != null && HAT_NAME.equals(attached.hat().name());
                }), "zombie wears exported custom hat on client");
                check(context.computeOnClient(mc -> HatModelCache.size() > 0), "HatModelCache baked the exported hat");
                context.takeScreenshot("hats_exported_on_zombie");
            }

            context.waitForScreen(TitleScreen.class);
            LOGGER.info("Tabula export -> Hats gametest passed");
        }
        finally
        {
            deleteQuietly(textureFile);
            deleteQuietly(exportedFile);
            HatResourceHandler.reload();
            if(testHeadInfo != null)
            {
                deleteQuietly(testHeadInfo);
                HeadHandler.load();
            }
        }
    }

    /** Sets Tabula's legacyEditor switch (Tabula is only on the runtime classpath, hence reflection); returns the old value. */
    private static boolean setTabulaLegacyEditor(boolean legacy)
    {
        try
        {
            Object config = Class.forName("ichunport.tabula.client.TabulaClient").getField("configClient").get(null);
            if(config == null)
            {
                throw new AssertionError("Tabula client config is not loaded");
            }
            java.lang.reflect.Field field = config.getClass().getField("legacyEditor");
            boolean previous = field.getBoolean(config);
            field.setBoolean(config, legacy);
            return previous;
        }
        catch(ReflectiveOperationException e)
        {
            throw new AssertionError("cannot switch Tabula's legacyEditor", e);
        }
    }

    private static void buildAndExportInEditor(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        context.waitForScreen(TitleScreen.class);
        double[] t = context.computeOnClient(mc -> {
            for(AbstractWidget widget : Screens.getWidgets(mc.gui.screen()))
            {
                if(widget.getMessage().getString().equals("T"))
                {
                    return toWindow(mc, widget.getX() + widget.getWidth() / 2D, widget.getY() + widget.getHeight() / 2D);
                }
            }
            throw new AssertionError("no T button on title screen");
        });
        input.setCursorPos(t[0], t[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> mc.gui.screen() instanceof Workspace<?>), "opened Tabula workspace from Hats run");

        // Load a vibrant 64x32 texture for the hat.
        clickId(context, "tabula_tex_load");
        clickId(context, "tabula_browser_item_gametest_crown.png");
        clickId(context, "tabula_browser_ok");
        context.waitTicks(2);

        // Base part + Box 1 (brim sitting flush on top of the head: y = -2..0).
        clickId(context, "tabula_add_part");
        clickTreeIndex(context, 1);
        typeField(context, "tabula_box_dx", "10", true);
        typeField(context, "tabula_box_dy", "2", true);
        typeField(context, "tabula_box_dz", "10", true);
        typeField(context, "tabula_box_px", "-5", true);
        typeField(context, "tabula_box_py", "-2", true);
        typeField(context, "tabula_box_pz", "-5", true);

        // Child part + Box 2 (rotated crest/spire on top of the brim).
        clickId(context, "tabula_add_part");
        typeField(context, "tabula_part_py", "-2", true);
        typeField(context, "tabula_part_ry", "35", true);
        typeField(context, "tabula_part_rz", "15", true);
        clickTreeIndex(context, 3);
        typeField(context, "tabula_box_dx", "5", true);
        typeField(context, "tabula_box_dy", "6", true);
        typeField(context, "tabula_box_dz", "5", true);
        typeField(context, "tabula_box_px", "-2.5", true);
        typeField(context, "tabula_box_py", "-6", true);
        typeField(context, "tabula_box_pz", "-2.5", true);
        context.waitTicks(2);

        // Export to Hats via GUI.
        clickId(context, "tabula_export_hats");
        typeField(context, "tabula_prompt_name", HAT_NAME, false);
        clickId(context, "tabula_prompt_ok");
        context.waitTicks(5);
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTick();
    }

    private static void clickTreeIndex(ClientGameTestContext context, int index)
    {
        double[] pos = context.computeOnClient(mc -> {
            if(!(mc.gui.screen() instanceof Workspace<?> ws))
            {
                throw new AssertionError("expected Workspace screen, got " + mc.gui.screen());
            }
            Fragment<?> f = ws.getById("tabula_tree_list");
            if(!(f instanceof ElementList<?, ?> list) || index < 0 || index >= list.items.size())
            {
                throw new AssertionError("missing tree item at index " + index);
            }
            ElementList.Item<?> item = list.items.get(index);
            return toWindow(mc, item.getLeft() + 18D, item.getTop() + item.height / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void typeField(ClientGameTestContext context, String fieldId, String value, boolean pressEnter)
    {
        TestInput input = context.getInput();
        clickId(context, fieldId);
        input.pressKey(InputConstants.KEY_END);
        for(int i = 0; i < 24; i++)
        {
            input.pressKey(InputConstants.KEY_BACKSPACE);
        }
        context.waitTick();
        input.typeChars(value);
        context.waitTick();
        if(pressEnter)
        {
            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
        }
    }

    private static void clickId(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            if(!(mc.gui.screen() instanceof Workspace<?> ws))
            {
                throw new AssertionError("expected Workspace screen, got " + mc.gui.screen());
            }
            Fragment<?> f = ws.getById(id);
            if(f == null)
            {
                throw new AssertionError("no fragment " + id);
            }
            return toWindow(mc, f.getLeft() + f.width / 2D, f.getTop() + f.height / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static double[] toWindow(Minecraft mc, double guiX, double guiY)
    {
        double scaleX = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
        double scaleY = mc.getWindow().getScreenHeight() / (double)mc.getWindow().getGuiScaledHeight();
        return new double[] { guiX * scaleX, guiY * scaleY };
    }

    private static void writeCrownPng(Path path)
    {
        try
        {
            Files.createDirectories(path.getParent());
            try(NativeImage image = new NativeImage(64, 32, false))
            {
                for(int x = 0; x < 64; x++)
                {
                    for(int y = 0; y < 32; y++)
                    {
                        boolean band = ((x / 4) + (y / 4)) % 2 == 0;
                        image.setPixel(x, y, band ? 0xFFFFD000 : 0xFFCC2244);
                    }
                }
                image.writeToFile(path);
            }
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot write crown PNG", e);
        }
    }

    private static Zombie spawnZombie(MinecraftServer server, HatPart hat, double forward, double side)
    {
        ServerPlayer player = server.getPlayerList().getPlayers().get(0);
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
        zombie.clearFire();
        var shadePos = zombie.blockPosition().above(8);
        for(int dx = -1; dx <= 1; dx++)
        {
            for(int dz = -1; dz <= 1; dz++)
            {
                level.setBlockAndUpdate(shadePos.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            }
        }
        zombie.setAttached(HatAttachments.ENTITY_HAT, EntityHat.of(hat));
        level.addFreshEntity(zombie);
        return zombie;
    }

    private static Path ensureHeadInfo()
    {
        if(HeadHandler.get(EntityTypes.ZOMBIE) != null)
        {
            return null;
        }
        Path file = HeadHandler.getConfigDir().resolve("minecraft.json");
        try
        {
            Files.createDirectories(file.getParent());
            Files.writeString(file, "{ \"zombie\": { \"modelPath\": [\"head\"] } }", StandardCharsets.UTF_8);
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot write test head info", e);
        }
        HeadHandler.load();
        return file;
    }

    private static void deleteQuietly(Path path)
    {
        try
        {
            Files.deleteIfExists(path);
        }
        catch(IOException e)
        {
            LOGGER.warn("cannot delete {}", path, e);
        }
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Tabula->Hats check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
