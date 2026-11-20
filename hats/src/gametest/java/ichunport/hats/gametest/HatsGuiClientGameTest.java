/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game check of the Phase 5 GUI core: the H key opens the hat GUI, a hat picked with the mouse previews, Wear
 * reaches the server (ownership-checked), and Options opens the config editor for hats_port.
 */
package ichunport.hats.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.hats.client.gui.WorkspaceHats;
import ichunport.hats.client.gui.element.ElementHatRender;
import ichunport.hats.client.gui.element.ElementHatsScrollView;
import ichunport.hats.client.gui.window.WindowHatOptions;
import ichunport.hats.client.gui.window.WindowHatSorter;
import ichunport.hats.client.gui.window.WindowSetAccessory;
import ichunport.hats.client.gui.window.WindowSetColouriser;
import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.WindowGreyout;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementClickable;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class HatsGuiClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        HatInfo ownedHat = snapshot.get("Top Hat") != null && !snapshot.get("Top Hat").accessories().isEmpty() ? snapshot.get("Top Hat")
                : snapshot.hats().values().stream().filter(h -> !h.accessories().isEmpty()).findFirst()
                .orElseThrow(() -> new AssertionError("no hat with accessories"));
        HatInfo unownedHat = snapshot.hats().values().stream()
                .filter(h -> !h.name().equals(ownedHat.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("need at least 2 hats"));
        String ownedName = ownedHat.name();
        String unownedName = unownedHat.name();

        Path testHeadInfo = ensureHeadInfo();
        try
        {
            runGuiChecks(context, ownedHat, unownedName);
        }
        finally
        {
            if(testHeadInfo != null)
            {
                try
                {
                    Files.deleteIfExists(testHeadInfo);
                }
                catch(IOException e)
                {
                    LOGGER.warn("cannot delete {}", testHeadInfo, e);
                }
                HeadHandler.load();
            }
        }
        LOGGER.info("Hats GUI client gametest passed");
    }

    private void runGuiChecks(ClientGameTestContext context, HatInfo ownedHat, String unownedName)
    {
        String ownedName = ownedHat.name();
        TestInput input = context.getInput();
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
                HatHandler.addHat(player, ownedHat.asHatPart(1));
            });
            context.waitTicks(5);

            // 1. Open GUI with H and verify full hat grid + baked models in HatModelCache.
            input.pressKey(InputConstants.KEY_H);
            context.waitForScreen(WorkspaceHats.class);
            context.waitTicks(5);
            int totalListed = context.computeOnClient(mc -> grid(mc).elements.size());
            check(totalListed > 100, "creative player sees every hat in grid, listed " + totalListed);
            check(context.computeOnClient(mc -> HatModelCache.size() > 0), "hat grid baked and rendered hats into HatModelCache");

            // 2. Keyboard-only navigation: Tab into grid -> Arrow -> Enter selects -> Tab to Wear -> Enter equips.
            input.pressKey(InputConstants.KEY_TAB);
            context.waitTick();
            String firstFocused = context.computeOnClient(mc ->
                    grid(mc).getFocused() instanceof ElementHatRender r ? r.hatOrigin.name() : null);
            check(firstFocused != null, "keyboard Tab focuses hat grid cell (" + firstFocused + ")");

            input.pressKey(InputConstants.KEY_RIGHT);
            context.waitTick();
            String secondFocused = context.computeOnClient(mc ->
                    grid(mc).getFocused() instanceof ElementHatRender r ? r.hatOrigin.name() : null);
            check(secondFocused != null && !secondFocused.equals(firstFocused),
                    "keyboard arrow moves grid focus from " + firstFocused + " to " + secondFocused);

            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
            String kbSelected = context.computeOnClient(mc -> workspace(mc).selected.name());
            check(secondFocused.equals(kbSelected), "keyboard Enter selects focused hat: " + kbSelected);

            boolean wearFocused = false;
            for(int i = 0; i < 16; i++)
            {
                input.pressKey(InputConstants.KEY_TAB);
                context.waitTick();
                wearFocused = context.computeOnClient(mc -> {
                    Fragment<?> wear = workspace(mc).getById(WorkspaceHats.ID_WEAR);
                    return wear instanceof ElementClickable<?> c && c.isFocused();
                });
                if(wearFocused)
                {
                    break;
                }
            }
            check(wearFocused, "keyboard Tab reaches Wear button");
            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTicks(5);
            String kbWorn = world.getServer().computeOnServer(server ->
                    HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).name());
            check(kbSelected.equals(kbWorn), "keyboard-only Enter on Wear equips hat on server: " + kbWorn);

            // Close and reopen via H key to start clean mouse + typing checks.
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            input.pressKey(InputConstants.KEY_H);
            context.waitForScreen(WorkspaceHats.class);
            context.waitTicks(5);

            // 3. Search typing test: focus search, type characters including 'h', ensure GUI stays open and filters.
            WorkspaceHats openedScreen = context.computeOnClient(HatsGuiClientGameTest::workspace);
            clickId(context, WorkspaceHats.ID_SEARCH);
            String searchDiag = context.computeOnClient(mc -> {
                ElementTextField search = workspace(mc).getById(WorkspaceHats.ID_SEARCH);
                if(search == null)
                {
                    return "search=null";
                }
                boolean foc = search.isFocused();
                boolean cap = search.capturesInput();
                boolean sdl = textInputEnabled(mc.textInputManager());
                if(foc && cap && sdl)
                {
                    return null;
                }
                var view = (WorkspaceHats.ViewHatList)search.parent;
                var win = view.parent;
                double cx = search.getLeft() + search.width / 2D;
                double cy = search.getTop() + search.height / 2D;
                return "isFocused=" + foc + " capturesInput=" + cap + " sdl=" + sdl
                        + " rect=[" + search.getLeft() + "," + search.getTop() + ".." + search.getRight() + "," + search.getBottom() + "]"
                        + " viewRect=[" + view.getLeft() + "," + view.getTop() + ".." + view.getRight() + "," + view.getBottom() + "]"
                        + " winFocused=" + win.getFocused()
                        + " viewFocused=" + view.getFocused()
                        + " viewOver=" + view.isMouseOver(cx, cy)
                        + " childAt=" + view.getChildAt(cx, cy)
                        + " screenFocused=" + workspace(mc).getFocused()
                        + " isListWin=" + (workspace(mc).getFocused() == win);
            });
            check(searchDiag == null, "clicking search focuses field and enables SDL text input (" + searchDiag + ")");

            input.pressKey(InputConstants.KEY_H);
            input.typeChars("h");
            context.waitTick();
            check(context.computeOnClient(mc -> mc.gui.screen() == openedScreen),
                    "typing 'h' in search box does not close or reopen WorkspaceHats");
            rightClickId(context, WorkspaceHats.ID_SEARCH); // clears search text
            context.waitTick();
            input.typeChars(ownedName);
            context.waitTick();
            int filteredCount = context.computeOnClient(mc -> grid(mc).elements.size());
            boolean containsOwned = context.computeOnClient(mc -> findCell(grid(mc), ownedName) != null);
            check(filteredCount > 0 && filteredCount < totalListed && containsOwned,
                    "search filters grid cleanly (filtered=" + filteredCount + ", total=" + totalListed + ", contains=" + ownedName + ")");
            check(context.computeOnClient(mc -> mc.gui.screen() == openedScreen),
                    "search typing kept exact same WorkspaceHats screen instance");

            // 4. Sorter modal test.
            rightClickId(context, WorkspaceHats.ID_SEARCH);
            context.waitTick();
            clickId(context, WorkspaceHats.ID_SORTER);
            context.waitTick();
            check(context.computeOnClient(mc -> workspace(mc).getByWindowType(WindowHatSorter.class) != null),
                    "Sorter button opens WindowHatSorter");
            context.takeScreenshot("hats_gui_sorter");
            clickId(context, WindowHatSorter.ID_OK);
            context.waitTick();
            check(context.computeOnClient(mc -> workspace(mc).getByWindowType(WindowHatSorter.class) == null),
                    "Sorter OK saves and closes WindowHatSorter");

            // 5. Unowned hat options gating check.
            clickId(context, WorkspaceHats.ID_SEARCH);
            input.typeChars(unownedName);
            context.waitTick();
            rightClickCell(context, unownedName);
            context.waitTick();
            check(context.computeOnClient(mc -> {
                WindowHatOptions opt = workspace(mc).getByWindowType(WindowHatOptions.class);
                Fragment<?> colBtn = workspace(mc).getById(WindowHatOptions.ID_COLOURISE);
                Fragment<?> favBtn = workspace(mc).getById(WindowHatOptions.ID_FAVOURITE);
                return opt != null
                        && colBtn instanceof ElementClickable<?> c && c.disabled
                        && favBtn instanceof ElementClickable<?> f && f.disabled;
            }), "unowned hat disables Colourise and Favourite in WindowHatOptions");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();

            // 6. Mouse-only selection, Wear, Favourite, Colouriser RGB/HSB/Glint + Save persistence.
            rightClickId(context, WorkspaceHats.ID_SEARCH);
            input.typeChars(ownedName);
            context.waitTick();
            clickCell(context, ownedName);
            context.waitTicks(2);
            check(context.computeOnClient(mc -> ownedName.equals(workspace(mc).selected.name())),
                    "clicking grid cell previews owned hat: " + ownedName);
            clickId(context, WorkspaceHats.ID_WEAR);
            context.waitTicks(5);
            String mouseWorn = world.getServer().computeOnServer(server ->
                    HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).name());
            check(ownedName.equals(mouseWorn), "Wear equips clicked hat on server: " + mouseWorn);
            context.takeScreenshot("hats_gui_preview");

            rightClickCell(context, ownedName);
            context.waitTick();
            check(context.computeOnClient(mc -> workspace(mc).getByWindowType(WindowHatOptions.class) != null),
                    "right-clicking cell opens WindowHatOptions");
            clickId(context, WindowHatOptions.ID_FAVOURITE);
            context.waitTicks(5);
            boolean favPersisted = world.getServer().computeOnServer(server -> {
                HatPart p = HatHandler.getPlayerHats(server.getPlayerList().getPlayers().get(0)).get(ownedName);
                return p != null && p.favourite();
            });
            check(favPersisted, "Favourite toggle persists to server HatPart");

            clickId(context, WindowHatOptions.ID_COLOURISE);
            context.waitTick();
            check(context.computeOnClient(mc -> workspace(mc).getByWindowType(WindowSetColouriser.class) != null),
                    "WindowHatOptions Colourise opens WindowSetColouriser");
            clickId(context, WindowSetColouriser.ID_TOGGLE_GLINT);
            context.waitTick();
            clickId(context, WindowSetColouriser.ID_TOGGLE_MODE);
            context.waitTick();
            // Click left side (20%) of red slider -> scrollProg ~0.2 -> red reduction r ~0.8 > 0.2.
            double[] rPos = context.computeOnClient(mc -> {
                Fragment<?> rSlider = workspace(mc).getById(WindowSetColouriser.ID_SLIDER_R);
                if(rSlider == null)
                {
                    throw new AssertionError("no R slider");
                }
                return toWindow(mc, rSlider.getLeft() + rSlider.width * 0.2D, rSlider.getTop() + rSlider.height / 2D);
            });
            input.setCursorPos(rPos[0], rPos[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            context.takeScreenshot("hats_gui_colouriser");

            clickId(context, WindowSetColouriser.ID_SAVE);
            context.waitTicks(5);
            boolean colourPersisted = world.getServer().computeOnServer(server -> {
                HatPart p = HatHandler.getPlayerHats(server.getPlayerList().getPlayers().get(0)).get(ownedName);
                return p != null && p.colour().r() > 0.2F && p.enchanted();
            });
            check(colourPersisted, "Colouriser Save persists RGB colour and glint to server HatPart");

            // 7. Accessory window test: toggle an accessory showing, Wear sends tree.
            rightClickCell(context, ownedName);
            context.waitTick();
            clickId(context, WindowHatOptions.ID_ACCESSORISE);
            context.waitTick();
            check(context.computeOnClient(mc -> workspace(mc).getByWindowType(WindowSetAccessory.class) != null),
                    "WindowHatOptions Accessorise opens WindowSetAccessory");
            double[] accPos = context.computeOnClient(mc -> {
                ElementHatsScrollView accList = workspace(mc).getById(WindowSetAccessory.ID_LIST);
                if(accList == null || accList.elements.isEmpty())
                {
                    throw new AssertionError("no accessories in WindowSetAccessory");
                }
                for(Element<?> el : accList.elements)
                {
                    if(el instanceof ElementHatRender r && !(r.disabled || r.hasConflict))
                    {
                        return toWindow(mc, r.getLeft() + r.width / 2D, r.getTop() + r.height / 2D);
                    }
                }
                throw new AssertionError("no enabled accessory cell");
            });
            input.setCursorPos(accPos[0], accPos[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            context.takeScreenshot("hats_gui_accessory");
            clickId(context, WindowSetAccessory.ID_WEAR);
            context.waitTicks(5);
            boolean accWorn = world.getServer().computeOnServer(server -> {
                HatPart worn = HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0));
                return worn.name().equals(ownedName) && worn.children().stream().anyMatch(HatPart::showing);
            });
            check(accWorn, "Accessory Wear equips accessory showing on server");
            clickId(context, WindowSetAccessory.ID_DONE);
            context.waitTick();

            // 8. Options & Take off checks.
            rightClickId(context, WorkspaceHats.ID_SEARCH);
            context.waitTick();
            clickId(context, WorkspaceHats.ID_OPTIONS);
            context.waitForScreen(WorkspaceConfigs.class);
            context.takeScreenshot("hats_gui_options");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(WorkspaceHats.class);

            clickId(context, WorkspaceHats.ID_TAKE_OFF);
            context.waitTicks(5);
            boolean bare = world.getServer().computeOnServer(server ->
                    !HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).isAHat());
            check(bare, "Take off cleared worn hat on server");

            // 9. GUI scales 1, 2, 3, 4 and 640x360 small-window bounds checks + screenshots.
            int origScale = context.computeOnClient(mc -> mc.options.guiScale().get());
            int origWinW = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
            int origWinH = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());

            for(int scale = 1; scale <= 4; scale++)
            {
                if(scale >= 3)
                {
                    input.resizeWindow(1280, 960);
                }
                final int s = scale;
                context.runOnClient(mc -> {
                    mc.options.guiScale().set(s);
                    mc.resizeGui();
                });
                context.waitTicks(2);
                int actualScale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
                check(actualScale == scale, "window supports GUI scale " + scale + " (actual=" + actualScale + ")");
                assertAllWindowsAndControlsInBounds(context, "scale " + scale);
                context.takeScreenshot("hats_gui_scale_" + scale);
            }
            check(true, "GUI scales 1, 2, 3, 4 keep all buttons and windows within screen bounds");

            input.resizeWindow(640, 360);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(2);
                mc.resizeGui();
            });
            context.waitTicks(2);
            assertAllWindowsAndControlsInBounds(context, "640x360 main");
            clickId(context, WorkspaceHats.ID_SORTER);
            context.waitTick();
            assertAllWindowsAndControlsInBounds(context, "640x360 sorter");
            clickId(context, WindowHatSorter.ID_CANCEL);
            context.waitTick();

            clickId(context, WorkspaceHats.ID_SEARCH);
            input.typeChars(ownedName);
            context.waitTick();
            rightClickCell(context, ownedName);
            context.waitTick();
            assertAllWindowsAndControlsInBounds(context, "640x360 hatOptions");
            clickId(context, WindowHatOptions.ID_COLOURISE);
            context.waitTick();
            assertAllWindowsAndControlsInBounds(context, "640x360 colouriser");
            context.takeScreenshot("hats_gui_640x360");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();
            check(true, "640x360 small window keeps main, sorter, options, and colouriser controls within screen bounds");

            // Restore window dimensions & GUI scale, then close GUI.
            input.resizeWindow(origWinW, origWinH);
            context.runOnClient(mc -> {
                mc.options.guiScale().set(origScale);
                mc.resizeGui();
            });
            context.waitTicks(2);
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
        }
    }

    private static WorkspaceHats workspace(Minecraft mc)
    {
        if(mc.gui.screen() instanceof WorkspaceHats ws)
        {
            return ws;
        }
        throw new AssertionError("expected WorkspaceHats, current screen is " + mc.gui.screen());
    }

    private static ElementHatsScrollView grid(Minecraft mc)
    {
        ElementHatsScrollView view = workspace(mc).getById(WorkspaceHats.ID_HAT_LIST);
        if(view == null)
        {
            throw new AssertionError("no hat grid with id " + WorkspaceHats.ID_HAT_LIST);
        }
        return view;
    }

    private static ElementHatRender findCell(ElementHatsScrollView grid, String hatName)
    {
        for(Element<?> el : grid.elements)
        {
            if(el instanceof ElementHatRender r && r.hatOrigin.name().equals(hatName))
            {
                return r;
            }
        }
        return null;
    }

    private static void clickId(ClientGameTestContext context, String id)
    {
        mouseClickId(context, id, InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void rightClickId(ClientGameTestContext context, String id)
    {
        mouseClickId(context, id, InputConstants.MOUSE_BUTTON_RIGHT);
    }

    private static void mouseClickId(ClientGameTestContext context, String id, int button)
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
        context.getInput().pressMouse(button);
        context.waitTick();
    }

    private static void clickCell(ClientGameTestContext context, String hatName)
    {
        mouseClickCell(context, hatName, InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void rightClickCell(ClientGameTestContext context, String hatName)
    {
        mouseClickCell(context, hatName, InputConstants.MOUSE_BUTTON_RIGHT);
    }

    private static void mouseClickCell(ClientGameTestContext context, String hatName, int button)
    {
        double[] pos = context.computeOnClient(mc -> {
            ElementHatsScrollView view = grid(mc);
            ElementHatRender cell = findCell(view, hatName);
            if(cell == null)
            {
                throw new AssertionError("no cell for hat " + hatName);
            }
            view.ensureVisible(cell);
            return toWindow(mc, cell.getLeft() + cell.width / 2D, cell.getTop() + cell.height / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(button);
        context.waitTick();
    }

    private static void assertAllWindowsAndControlsInBounds(ClientGameTestContext context, String label)
    {
        String violation = context.computeOnClient(mc -> {
            WorkspaceHats ws = workspace(mc);
            int guiW = mc.getWindow().getGuiScaledWidth();
            int guiH = mc.getWindow().getGuiScaledHeight();
            for(Window<WorkspaceHats, ?> window : ws.windows)
            {
                if(window instanceof WindowGreyout<?>)
                {
                    continue;
                }
                if(ws.canDockWindows() && window == ws.getDock())
                {
                    continue;
                }
                if(window.getLeft() < 0 || window.getTop() < 0 || window.getRight() > guiW || window.getBottom() > guiH)
                {
                    return window.getClass().getSimpleName() + " out of bounds: ["
                            + window.getLeft() + "," + window.getTop() + ".." + window.getRight() + "," + window.getBottom()
                            + "] screen=" + guiW + "x" + guiH;
                }
                View<?> view = window.getCurrentView();
                if(view != null)
                {
                    for(Element<?> el : view.elements)
                    {
                        if(el.getLeft() < 0 || el.getTop() < 0 || el.getRight() > guiW || el.getBottom() > guiH)
                        {
                            return window.getClass().getSimpleName() + " element " + el.id + " (" + el.getClass().getSimpleName()
                                    + ") out of screen: [" + el.getLeft() + "," + el.getTop() + ".." + el.getRight() + "," + el.getBottom()
                                    + "] screen=" + guiW + "x" + guiH;
                        }
                    }
                }
            }
            return null;
        });
        if(violation != null)
        {
            throw new AssertionError(label + ": " + violation);
        }
    }

    private static double[] toWindow(Minecraft mc, double guiX, double guiY)
    {
        double scaleX = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
        double scaleY = mc.getWindow().getScreenHeight() / (double)mc.getWindow().getGuiScaledHeight();
        return new double[] { guiX * scaleX, guiY * scaleY };
    }

    private static boolean textInputEnabled(TextInputManager manager)
    {
        try
        {
            Field field = TextInputManager.class.getDeclaredField("textInputEnabled");
            field.setAccessible(true);
            return field.getBoolean(manager);
        }
        catch(ReflectiveOperationException e)
        {
            throw new AssertionError("cannot read TextInputManager.textInputEnabled", e);
        }
    }

    /** Until the vanilla head info table is merged (task P4-HEADINFO), give the player one from the config dir. */
    private static Path ensureHeadInfo()
    {
        if(HeadHandler.get(EntityTypes.PLAYER) != null)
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
        check(HeadHandler.get(EntityTypes.PLAYER) != null, "stand-in player head info loaded");
        return file;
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
