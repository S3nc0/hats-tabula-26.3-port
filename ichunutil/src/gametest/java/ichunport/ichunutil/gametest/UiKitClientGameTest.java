/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 * The ADR-010 UI gate for the kit itself: every component on UiKitDemoScreen, keyboard walk, text input after a click
 * and after Tab (SDL3), number math, the grid's virtualisation, the confirm dialog, and screenshots in dark and light
 * at GUI scales 1-4 (1920x1080) and in an 854x480 window, with a check that no widget leaves the screen.
 */
package ichunport.ichunutil.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.demo.UiKitDemoScreen;
import ichunport.ichunutil.client.gui.ui.widget.ConfirmDialog;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Set;

public class UiKitClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        int originalScale = context.computeOnClient(mc -> mc.options.guiScale().get());
        input.resizeWindow(1920, 1080);
        setScale(context, 2);
        context.setScreen(() -> new UiKitDemoScreen(new TitleScreen()));
        context.waitForScreen(UiKitDemoScreen.class);
        context.waitTicks(3);

        // 1. Text input after a click: SDL text input on, typed text lands, clicking empty space releases it.
        clickWidget(context, mc -> demo(mc).nameField());
        check(context.computeOnClient(UiKitClientGameTest::textInputEnabled), "clicking the name field starts SDL text input");
        input.typeChars("Felt Hat");
        context.waitTick();
        check("Felt Hat".equals(context.computeOnClient(mc -> demo(mc).name())), "typed text reaches the field");
        double[] empty = context.computeOnClient(mc -> toWindow(mc, mc.gui.screen().width / 2D, mc.gui.screen().height - 3));
        input.setCursorPos(empty[0], empty[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        check(!context.computeOnClient(UiKitClientGameTest::textInputEnabled), "clicking empty space releases SDL text input");

        // 2. Keyboard walk: Tab reaches every control; text input follows focus onto the name field.
        Set<String> reached = new LinkedHashSet<>();
        boolean sawTextInputOnTab = false;
        for(int i = 0; i < 24; i++)
        {
            input.pressKey(InputConstants.KEY_TAB);
            context.waitTick();
            String focused = context.computeOnClient(mc -> describe(mc.gui.screen().getFocused()));
            reached.add(focused);
            if(focused.startsWith("TextField") && context.computeOnClient(UiKitClientGameTest::textInputEnabled))
            {
                sawTextInputOnTab = true;
            }
            if(i == 6)
            {
                context.takeScreenshot("ui_kit_focus_ring");
            }
        }
        LOGGER.info("UI kit Tab order: {}", reached);
        check(reached.size() >= 14, "Tab reaches at least 14 controls, got " + reached.size() + ": " + reached);
        check(sawTextInputOnTab, "reaching the name field with Tab starts SDL text input");

        // 3. Number field math: 2*8 then Enter gives 16; Up adds a step.
        clickWidget(context, mc -> demo(mc).widthField());
        context.runOnClient(mc -> demo(mc).widthField().setValue(""));
        input.typeChars("2*8");
        input.pressKey(InputConstants.KEY_RETURN);
        context.waitTick();
        check(context.computeOnClient(mc -> demo(mc).widthValue()) == 16D, "'2*8' commits 16");
        input.pressKey(InputConstants.KEY_UP);
        context.waitTick();
        check(context.computeOnClient(mc -> demo(mc).widthValue()) == 16.5D, "Up steps by 0.5");

        // 4. Confirm dialog: Esc cancels and returns to the demo.
        context.runOnClient(mc -> mc.gui.setScreen(new ConfirmDialog(mc.gui.screen(), Component.literal("t"),
                Component.literal("m"), Component.literal("ok"), true, ok -> {})));
        context.waitForScreen(ConfirmDialog.class);
        context.takeScreenshot("ui_kit_dialog");
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(UiKitDemoScreen.class);

        // 5. Lists page: 500 items, End selects the last, only a screenful is drawn.
        context.runOnClient(mc -> demo(mc).tabs().select(1));
        context.waitTicks(2);
        clickWidget(context, mc -> demo(mc).grid());
        input.pressKey(InputConstants.KEY_END);
        context.waitTicks(10);
        int[] range = context.computeOnClient(mc -> demo(mc).grid().visibleRange());
        int selected = context.computeOnClient(mc -> demo(mc).grid().selectedIndex());
        check(selected == UiKitDemoScreen.ITEMS - 1, "End selects the last item, got " + selected);
        int fits = context.computeOnClient(mc -> {
            VirtualGrid<Integer> g = demo(mc).grid();
            return g.columns() * (g.getHeight() / (40 + 4) + 2); // cell 40 + gap 4; a partial row at each edge
        });
        check(range[1] == UiKitDemoScreen.ITEMS - 1 && range[1] - range[0] + 1 <= fits && fits < UiKitDemoScreen.ITEMS,
                "grid draws only visible cells: range " + range[0] + ".." + range[1] + ", a screenful is " + fits);
        input.pressKey(InputConstants.KEY_HOME);
        context.waitTicks(10);

        // 6. Screenshots: every page, Classic and Dark (Cobble M3), scales 1-4 at 1920x1080, then 854x480; nothing off screen.
        for(String theme : new String[] { "classic", "dark" })
        {
            context.runOnClient(mc -> UiTheme.select(theme));
            for(int scale = 1; scale <= 4; scale++)
            {
                setScale(context, scale);
                shootPages(context, theme + "_scale" + scale);
            }
        }
        input.resizeWindow(854, 480);
        setScale(context, 2);
        context.runOnClient(mc -> UiTheme.select("dark"));
        shootPages(context, "dark_854x480");
        context.runOnClient(mc -> UiTheme.select("classic"));
        shootPages(context, "classic_854x480");

        // Restore.
        context.runOnClient(mc -> UiTheme.select(UiTheme.DEFAULT));
        input.resizeWindow(1920, 1080);
        setScale(context, originalScale);
        context.setScreen(TitleScreen::new);
        context.waitForScreen(TitleScreen.class);
    }

    private static void shootPages(ClientGameTestContext context, String suffix)
    {
        String[] names = { "controls", "lists", "colour" };
        for(int p = 0; p < 3; p++)
        {
            int page = p;
            context.runOnClient(mc -> demo(mc).tabs().select(page));
            context.waitTicks(4);
            String offscreen = context.computeOnClient(UiKitClientGameTest::offscreenWidgets);
            check(offscreen.isEmpty(), "page " + names[p] + " at " + suffix + " has widgets off screen: " + offscreen);
            context.takeScreenshot("ui_kit_" + names[p] + "_" + suffix);
        }
    }

    private static String offscreenWidgets(Minecraft mc)
    {
        StringBuilder out = new StringBuilder();
        int w = mc.gui.screen().width, h = mc.gui.screen().height;
        for(GuiEventListener l : mc.gui.screen().children())
        {
            if(l instanceof AbstractWidget wd && wd.visible && (wd.getX() < 0 || wd.getY() < 0 || wd.getRight() > w || wd.getBottom() > h
                    || wd.getWidth() <= 0 || wd.getHeight() <= 0))
            {
                out.append(describe(wd)).append(" [").append(wd.getX()).append(',').append(wd.getY()).append(' ')
                        .append(wd.getWidth()).append('x').append(wd.getHeight()).append("] ");
            }
        }
        return out.toString();
    }

    private static void setScale(ClientGameTestContext context, int scale)
    {
        context.runOnClient(mc -> {
            mc.options.guiScale().set(scale);
            mc.resizeGui();
        });
        context.waitTicks(2);
    }

    private static String describe(GuiEventListener l)
    {
        if(l == null)
        {
            return "none";
        }
        String msg = l instanceof AbstractWidget w ? w.getMessage().getString() : "";
        return l.getClass().getSimpleName() + ":" + msg + "@" + (l instanceof AbstractWidget w ? w.getX() + "," + w.getY() : "");
    }

    private static UiKitDemoScreen demo(Minecraft mc)
    {
        if(mc.gui.screen() instanceof UiKitDemoScreen s)
        {
            return s;
        }
        throw new AssertionError("expected UiKitDemoScreen, current screen is " + mc.gui.screen());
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
            throw new AssertionError("UI kit check failed: " + what);
        }
    }
}
