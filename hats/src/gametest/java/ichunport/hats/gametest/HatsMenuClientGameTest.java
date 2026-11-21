/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 * In-game UI gate for the redesigned Hats menu (HatsScreen on iChunUtil UI kit):
 * SearchBox click & Tab SDL3 text input, tier filtering, VirtualGrid selection, Wear server sync,
 * Favourite persistence, Random Owned Hat, ColorPicker + Opacity CustomiseHatPayload persistence,
 * Esc close, bounds checks (zero offscreen/overlapping widgets), and screenshots across themes & GUI scales.
 */
package ichunport.hats.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.hats.client.HatsClient;
import ichunport.hats.client.gui.screen.HatsMenuModel;
import ichunport.hats.client.gui.screen.HatsScreen;
import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.common.hats.EnumRarity;
import ichunport.hats.common.hats.HatHandler;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.widget.SearchBox;
import ichunport.ichunutil.client.gui.ui.widget.Slider;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.ichunutil.client.gui.ui.widget.Toggle;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class HatsMenuClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        HatResourceHandler.Snapshot snapshot = HatResourceHandler.awaitLoaded();
        HatInfo ownedHat1 = snapshot.get("Top Hat") != null
                ? snapshot.get("Top Hat")
                : snapshot.hats().values().stream().findFirst().orElseThrow(() -> new AssertionError("no hats loaded"));
        HatInfo ownedHat2 = snapshot.hats().values().stream()
                .filter(h -> !h.name().equals(ownedHat1.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("need at least 2 hats"));

        boolean prevLegacy = context.computeOnClient(mc -> {
            boolean prev = HatsClient.configClient.legacyHatsMenu;
            HatsClient.configClient.legacyHatsMenu = false;
            return prev;
        });
        int origScale = context.computeOnClient(mc -> mc.options.guiScale().get());
        int origWinW = context.computeOnClient(mc -> mc.getWindow().getScreenWidth());
        int origWinH = context.computeOnClient(mc -> mc.getWindow().getScreenHeight());
        String origTheme = context.computeOnClient(mc -> UiTheme.tokens().name());

        TestInput input = context.getInput();
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().get(0);
                player.setGameMode(GameType.CREATIVE);
                HatHandler.addHat(player, ownedHat1.asHatPart(1));
                HatHandler.addHat(player, ownedHat2.asHatPart(1));
            });
            context.waitTicks(5);

            input.resizeWindow(1920, 1080);
            setScale(context, 2);

            // 1. Open HatsScreen with H key.
            input.pressKey(InputConstants.KEY_H);
            context.waitForScreen(HatsScreen.class);
            context.waitTicks(5);

            int totalListed = context.computeOnClient(mc -> screen(mc).hatGrid().items().size());
            check(totalListed > 100, "menu lists full hat catalogue (" + totalListed + ")");
            check(context.computeOnClient(mc -> HatModelCache.size() > 0), "grid renders 3D hats via HatModelCache");

            int[] range = context.computeOnClient(mc -> screen(mc).hatGrid().visibleRange());
            check(range[1] - range[0] + 1 < totalListed,
                    "VirtualGrid only draws visible cells (" + range[0] + ".." + range[1] + " of " + totalListed + ")");

            // 2. Click SearchBox -> SDL3 text input enabled -> type -> clear -> click empty space -> text input off.
            HatsScreen initialScreen = context.computeOnClient(HatsMenuClientGameTest::screen);
            clickWidget(context, mc -> screen(mc).searchBox());
            check(context.computeOnClient(HatsMenuClientGameTest::textInputEnabled),
                    "clicking SearchBox enables SDL3 text input");

            input.typeChars("h");
            context.waitTick();
            check(context.computeOnClient(mc -> mc.gui.screen() == initialScreen),
                    "typing 'h' in SearchBox does not close HatsScreen");

            String searchTarget = ownedHat1.name();
            clickWidget(context, mc -> screen(mc).searchBox());
            context.runOnClient(mc -> screen(mc).searchBox().setText(""));
            input.typeChars(searchTarget);
            context.waitTicks(4); // SearchBox has 100 ms debounce
            int filteredCount = context.computeOnClient(mc -> screen(mc).hatGrid().items().size());
            boolean containsTarget = context.computeOnClient(mc ->
                    screen(mc).hatGrid().items().stream().anyMatch(h -> h.name().equals(searchTarget)));
            check(filteredCount > 0 && filteredCount < totalListed && containsTarget,
                    "live search filters grid (" + filteredCount + " of " + totalListed + ", contains " + searchTarget + ")");

            // Click empty space on top backdrop/margin to release focus & SDL text input.
            double[] empty = context.computeOnClient(mc -> toWindow(mc, mc.gui.screen().width / 2D, 2));
            input.setCursorPos(empty[0], empty[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            check(!context.computeOnClient(HatsMenuClientGameTest::textInputEnabled),
                    "clicking empty space disables SDL3 text input");

            // Clear SearchBox using its inline clear icon.
            double[] clearPos = context.computeOnClient(mc -> {
                SearchBox box = screen(mc).searchBox();
                return toWindow(mc, box.getRight() - 6, box.getY() + box.getHeight() / 2D);
            });
            input.setCursorPos(clearPos[0], clearPos[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            check(context.computeOnClient(mc -> screen(mc).hatGrid().items().size() == totalListed),
                    "clearing SearchBox restores all hats");

            // Clear focus again before Tab walk.
            context.runOnClient(mc -> mc.gui.screen().setFocused(null));

            // 3. Tab walk reaches controls and enables SDL3 text input when Tab lands on SearchBox.
            Set<String> reached = new LinkedHashSet<>();
            boolean sawTextInputOnTab = false;
            for(int i = 0; i < 32; i++)
            {
                input.pressKey(InputConstants.KEY_TAB);
                context.waitTick();
                GuiEventListener focused = context.computeOnClient(mc -> mc.gui.screen().getFocused());
                reached.add(describe(focused));
                if(focused instanceof SearchBox && context.computeOnClient(HatsMenuClientGameTest::textInputEnabled))
                {
                    sawTextInputOnTab = true;
                    break;
                }
            }
            check(sawTextInputOnTab, "reaching SearchBox via Tab enables SDL3 text input (visited: " + reached + ")");
            check(reached.size() >= 8, "Tab walk traverses filter and centre controls (" + reached.size() + ")");

            // Clear focus from SearchBox so mouse/key checks behave normally.
            context.runOnClient(mc -> mc.gui.screen().setFocused(null));

            // 4. Filter by tier: toggle off Common, verify grid count drops and Common hats disappear, toggle back on.
            clickWidget(context, mc -> screen(mc).tierToggles().get(EnumRarity.COMMON.ordinal()));
            context.waitTicks(2);
            int afterTierFilter = context.computeOnClient(mc -> screen(mc).hatGrid().items().size());
            boolean anyCommon = context.computeOnClient(mc -> screen(mc).hatGrid().items().stream().anyMatch(p -> {
                HatInfo info = snapshot.get(p.name());
                return HatsMenuModel.rarity(info) == EnumRarity.COMMON;
            }));
            check(afterTierFilter < totalListed && !anyCommon,
                    "toggling Common tier filter hides Common hats (" + afterTierFilter + " of " + totalListed + ")");
            // Restore Common tier.
            clickWidget(context, mc -> screen(mc).tierToggles().get(EnumRarity.COMMON.ordinal()));
            context.waitTicks(2);
            check(context.computeOnClient(mc -> screen(mc).hatGrid().items().size() == totalListed),
                    "re-enabling Common tier restores all hats");

            // 5. Select ownedHat1 in grid, Wear it, wait for server attachment confirmation.
            clickWidget(context, mc -> screen(mc).searchBox());
            input.typeChars(searchTarget);
            context.waitTicks(4);
            // Click the cell of the filtered grid whose hat matches searchTarget.
            double[] targetCell = context.computeOnClient(mc -> {
                VirtualGrid<HatPart> g = screen(mc).hatGrid();
                List<HatPart> items = g.items();
                int idx = -1;
                for(int i = 0; i < items.size(); i++)
                {
                    if(items.get(i).name().equals(searchTarget))
                    {
                        idx = i;
                        break;
                    }
                }
                if(idx < 0)
                {
                    throw new AssertionError(searchTarget + " not found in filtered grid: " + items);
                }
                int cols = g.columns();
                int availW = g.getWidth() - VirtualGrid.SCROLLBAR_W - 2;
                int cellW = Math.max(48, (availW - (cols - 1) * 4) / cols);
                int col = idx % cols;
                int row = idx / cols;
                return toWindow(mc, g.getX() + col * (cellW + 4) + cellW / 2D, g.getY() + row * 78 + 20);
            });
            input.setCursorPos(targetCell[0], targetCell[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
            check(context.computeOnClient(mc -> searchTarget.equals(screen(mc).model().selected().name())),
                    "clicking cell selects " + searchTarget);

            clickWidget(context, mc -> screen(mc).wearButton());
            context.waitTicks(5);
            String serverWorn = world.getServer().computeOnServer(server ->
                    HatHandler.getHatPart(server.getPlayerList().getPlayers().get(0)).name());
            check(searchTarget.equals(serverWorn), "Wear equips hat on server: " + serverWorn);

            // 6. Toggle Favourite on ownedHat1 and verify server PlayerHats persistence.
            clickWidget(context, mc -> screen(mc).favouriteButton());
            context.waitTicks(5);
            boolean favPersisted = world.getServer().computeOnServer(server -> {
                HatPart p = HatHandler.getPlayerHats(server.getPlayerList().getPlayers().get(0)).get(searchTarget);
                return p != null && p.favourite();
            });
            check(favPersisted, "Favourite button persists favourite=true to server");

            // 7. Change colour & opacity on ownedHat1 and verify CustomiseHatPayload result on server.
            double[] pickerSquare = context.computeOnClient(mc -> {
                AbstractWidget sq = screen(mc).colorPicker().widgets().get(0);
                return toWindow(mc, sq.getRight() - 4, sq.getY() + 4);
            });
            input.setCursorPos(pickerSquare[0], pickerSquare[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);

            double[] opacityPos = context.computeOnClient(mc -> {
                Slider sl = screen(mc).opacitySlider();
                return toWindow(mc, sl.getX() + sl.getWidth() * 0.35D, sl.getY() + sl.getHeight() / 2D);
            });
            input.setCursorPos(opacityPos[0], opacityPos[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(5);

            HatPart serverCustomised = world.getServer().computeOnServer(server ->
                    HatHandler.getPlayerHats(server.getPlayerList().getPlayers().get(0)).get(searchTarget));
            check(serverCustomised != null && !serverCustomised.colour().equals(HatPart.Colour.NONE)
                    && serverCustomised.colour().a() > 0.2F,
                    "ColorPicker + Opacity Slider persist customisation via CustomiseHatPayload: "
                            + (serverCustomised != null ? serverCustomised.colour() : "null"));

            // 8. Clear search, then Random Owned Hat changes selection to the other owned hat.
            double[] clearPos2 = context.computeOnClient(mc -> {
                SearchBox box = screen(mc).searchBox();
                return toWindow(mc, box.getRight() - 6, box.getY() + box.getHeight() / 2D);
            });
            input.setCursorPos(clearPos2[0], clearPos2[1]);
            context.waitTick();
            input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);

            clickWidget(context, mc -> screen(mc).randomOwnedButton());
            context.waitTicks(2);
            String afterRandom = context.computeOnClient(mc -> screen(mc).model().selected().name());
            check(ownedHat2.name().equals(afterRandom),
                    "Random Owned Hat switches selection to another owned hat (" + afterRandom + ")");

            // Re-select ownedHat1 so screenshots showcase a coloured/favourited hat with accessories.
            context.runOnClient(mc -> {
                HatsScreen s = screen(mc);
                List<HatPart> items = s.hatGrid().items();
                for(int i = 0; i < items.size(); i++)
                {
                    if(items.get(i).name().equals(searchTarget))
                    {
                        s.hatGrid().select(i);
                        break;
                    }
                }
            });
            context.waitTicks(3);

            // 9. Bounds checks & Screenshots at GUI scale 2 & 4 (1920x1080) and 854x480, across Classic and Dark themes.
            check(context.computeOnClient(mc -> screen(mc).tierProgressBars().size() == EnumRarity.values().length),
                    "footer displays per-tier Progress XP bars");
            for(String theme : new String[] { "classic", "dark" })
            {
                context.runOnClient(mc -> UiTheme.select(theme));
                input.resizeWindow(1920, 1080);
                input.setCursorPos(0, 0);
                for(int scale : new int[] { 2, 4 })
                {
                    setScale(context, scale);
                    assertCleanLayout(context, theme + "_scale" + scale);
                    context.takeScreenshot("hats_menu_" + theme + "_scale" + scale);
                }
                input.resizeWindow(854, 480);
                setScale(context, 2);
                input.setCursorPos(0, 0);
                // Check all 3 detail sub-tabs (Preview, Details, Style) fit cleanly at 854x480
                for(int dt = 1; dt <= 2; dt++)
                {
                    final int tab = dt;
                    context.runOnClient(mc -> {
                        if(screen(mc).detailTabs() != null)
                        {
                            screen(mc).detailTabs().select(tab);
                        }
                    });
                    context.waitTick();
                    assertCleanLayout(context, theme + "_854x480_detailTab" + tab);
                }
                context.runOnClient(mc -> {
                    if(screen(mc).detailTabs() != null)
                    {
                        screen(mc).detailTabs().select(0);
                    }
                });
                context.waitTick();
                assertCleanLayout(context, theme + "_854x480");
                context.takeScreenshot("hats_menu_" + theme + "_854x480");
            }

            // Restore window dimensions & scale, then verify Esc closes HatsScreen.
            context.runOnClient(mc -> UiTheme.select(origTheme));
            input.resizeWindow(origWinW, origWinH);
            setScale(context, origScale);
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            check(true, "Esc closes HatsScreen");
        }
        finally
        {
            context.runOnClient(mc -> {
                UiTheme.select(origTheme);
                HatsClient.configClient.legacyHatsMenu = prevLegacy;
            });
            input.resizeWindow(origWinW, origWinH);
            setScale(context, origScale);
        }
        LOGGER.info("Hats Menu UI kit client gametest passed");
    }

    private static void assertCleanLayout(ClientGameTestContext context, String label)
    {
        String offscreen = context.computeOnClient(HatsMenuClientGameTest::offscreenWidgets);
        check(offscreen.isEmpty(), label + " has offscreen widgets: " + offscreen);
        String overlaps = context.computeOnClient(HatsMenuClientGameTest::overlappingWidgets);
        check(overlaps.isEmpty(), label + " has overlapping widgets: " + overlaps);
    }

    private static String offscreenWidgets(Minecraft mc)
    {
        StringBuilder out = new StringBuilder();
        int w = mc.gui.screen().width;
        int h = mc.gui.screen().height;
        for(GuiEventListener l : mc.gui.screen().children())
        {
            if(l instanceof AbstractWidget wd && wd.visible && (wd.getX() < 0 || wd.getY() < 0
                    || wd.getRight() > w || wd.getBottom() > h || wd.getWidth() <= 0 || wd.getHeight() <= 0))
            {
                out.append(describe(wd)).append(" [").append(wd.getX()).append(',').append(wd.getY())
                        .append(' ').append(wd.getWidth()).append('x').append(wd.getHeight())
                        .append(" screen=").append(w).append('x').append(h).append("] ");
            }
        }
        return out.toString();
    }

    private static String overlappingWidgets(Minecraft mc)
    {
        List<AbstractWidget> widgets = new ArrayList<>();
        for(GuiEventListener l : mc.gui.screen().children())
        {
            if(l instanceof AbstractWidget wd && wd.visible)
            {
                widgets.add(wd);
            }
        }
        StringBuilder out = new StringBuilder();
        for(int i = 0; i < widgets.size(); i++)
        {
            AbstractWidget a = widgets.get(i);
            for(int j = i + 1; j < widgets.size(); j++)
            {
                AbstractWidget b = widgets.get(j);
                boolean xOverlap = a.getX() < b.getRight() && b.getX() < a.getRight();
                boolean yOverlap = a.getY() < b.getBottom() && b.getY() < a.getBottom();
                if(xOverlap && yOverlap)
                {
                    out.append(describe(a)).append(" overlaps ").append(describe(b)).append("; ");
                }
            }
        }
        return out.toString();
    }

    private static HatsScreen screen(Minecraft mc)
    {
        if(mc.gui.screen() instanceof HatsScreen s)
        {
            return s;
        }
        throw new AssertionError("expected HatsScreen, current screen is " + mc.gui.screen());
    }

    private static void setScale(ClientGameTestContext context, int scale)
    {
        context.runOnClient(mc -> {
            mc.options.guiScale().set(scale);
            mc.resizeGui();
        });
        context.waitTicks(2);
    }

    private interface WidgetGetter
    {
        AbstractWidget get(Minecraft mc);
    }

    private static void clickWidget(ClientGameTestContext context, WidgetGetter getter)
    {
        double[] pos = context.computeOnClient(mc -> {
            AbstractWidget w = getter.get(mc);
            if(w == null)
            {
                throw new AssertionError("widget missing");
            }
            int x = w instanceof TextField || w instanceof VirtualGrid<?> ? w.getX() + 6 : w.getX() + w.getWidth() / 2;
            return toWindow(mc, x, w.getY() + Math.min(8, w.getHeight() / 2D));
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

    private static String describe(GuiEventListener l)
    {
        if(l == null)
        {
            return "none";
        }
        String msg = l instanceof AbstractWidget w ? w.getMessage().getString() : "";
        return l.getClass().getSimpleName() + ":" + msg + "@"
                + (l instanceof AbstractWidget w ? w.getX() + "," + w.getY() : "");
    }

    private static boolean textInputEnabled(Minecraft mc)
    {
        try
        {
            Field field = TextInputManager.class.getDeclaredField("textInputEnabled");
            field.setAccessible(true);
            return field.getBoolean(mc.textInputManager());
        }
        catch(ReflectiveOperationException e)
        {
            throw new AssertionError("cannot read TextInputManager.textInputEnabled", e);
        }
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Hats menu check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
