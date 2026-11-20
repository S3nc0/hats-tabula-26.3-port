/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game check of the Phase 5 GUI core: the H key opens the hat GUI, a hat picked with the mouse previews, Wear
 * reaches the server (ownership-checked), and Options opens the config editor for hats_port.
 */
package ichunport.hats.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatPart;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HatsGuiClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE));
            context.waitTicks(5);

            // 1. The H key opens the GUI from gameplay.
            input.pressKey(InputConstants.KEY_H);
            context.waitForScreen(WorkspaceHats.class);
            context.waitTicks(5);
            int listed = context.computeOnClient(mc -> list(mc).items.size());
            check(listed > 100, "creative player sees every hat, listed " + listed);

            // 2. Clicking a row selects it for the preview.
            double[] row = context.computeOnClient(mc -> {
                ElementList.Item<HatPart> item = list(mc).items.get(2);
                return toWindow(mc, item.getLeft() + item.width / 2D, item.getTop() + item.height / 2D);
            });
            input.setCursorPos(row[0], row[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            String picked = context.computeOnClient(mc -> workspace(mc).selected.name());
            String expected = context.computeOnClient(mc -> list(mc).items.get(2).getObject().name());
            check(picked.equals(expected), "clicked hat is previewed: " + picked);
            context.takeScreenshot("hats_gui_preview");

            // 3. Wear sends the request; the server applies it.
            clickId(context, WorkspaceHats.ID_WEAR);
            context.waitTicks(5);
            String worn = world.getServer().computeOnServer(server -> HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).name());
            check(picked.equals(worn), "Wear put the hat on server-side, worn=" + worn);

            // 4. Options opens the config editor for hats_port; Escape returns to the hat GUI.
            clickId(context, WorkspaceHats.ID_OPTIONS);
            context.waitForScreen(WorkspaceConfigs.class);
            context.takeScreenshot("hats_gui_options");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(WorkspaceHats.class);

            // 5. Take off clears it.
            clickId(context, WorkspaceHats.ID_TAKE_OFF);
            context.waitTicks(5);
            boolean bare = world.getServer().computeOnServer(server -> !HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).isAHat());
            check(bare, "Take off removed the hat server-side");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
        }
        LOGGER.info("Hats GUI client gametest passed");
    }

    private static WorkspaceHats workspace(Minecraft mc)
    {
        if(mc.gui.screen() instanceof WorkspaceHats ws)
        {
            return ws;
        }
        throw new AssertionError("expected WorkspaceHats, current screen is " + mc.gui.screen());
    }

    private static ElementList<?, HatPart> list(Minecraft mc)
    {
        ElementList<?, HatPart> list = workspace(mc).getById(WorkspaceHats.ID_HAT_LIST);
        if(list == null)
        {
            throw new AssertionError("no hat list");
        }
        return list;
    }

    private static void clickId(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            Fragment<?> f = workspace(mc).getById(id);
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

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Hats GUI check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
