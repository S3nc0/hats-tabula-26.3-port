/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 * In-game check of the config editor (WorkspaceConfigs) with real input: edit a number, pick a theme from a
 * dropdown, close, and check that the TOML file and the live BNS settings changed.
 */
package ichunport.ichunutil.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.ichunutil.client.IChunUtilClient;
import ichunport.ichunutil.client.gui.bns.BnsSettings;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.client.gui.bns.window.WindowContextMenu;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.config.WorkspaceConfigs;
import ichunport.ichunutil.client.gui.config.view.ViewValues;
import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class ConfigEditorClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        Path file = context.computeOnClient(mc -> ConfigHandler.getPathForConfig(IChunUtilClient.configClient));
        check(Files.isRegularFile(file), "client config file exists at " + file);
        int originalBorder = context.computeOnClient(mc -> IChunUtilClient.configClient.bnsDockBorder);
        check(originalBorder == 8, "default bnsDockBorder is 8, got " + originalBorder);

        context.setScreen(() -> new WorkspaceConfigs(new TitleScreen(), "ichunutil_port"));
        context.waitForScreen(WorkspaceConfigs.class);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> workspace(mc).viewValues != null), "selecting ichunutil_port opens its values window");
        context.takeScreenshot("config_editor_open");

        // 1. Number input: replace "8" with "12".
        clickControl(context, "bnsDockBorder");
        input.pressKey(InputConstants.KEY_BACKSPACE);
        input.typeChars("12");
        context.waitTick();
        check(context.computeOnClient(mc -> textInputEnabled(mc)), "focusing a number field in a list row starts SDL text input");

        // 1b. Review MAJOR-1: focus moving outside the list (the CLIENT tab) must release SDL text input.
        double[] tab = context.computeOnClient(mc -> {
            ViewValues values = workspace(mc).viewValues;
            Fragment<?> t = values.elements.stream().filter(e -> ViewValues.ID_CONFIG_TYPE.equals(e.id)).findFirst()
                    .orElseThrow(() -> new AssertionError("no config type tab"));
            return toWindow(mc, t.getLeft() + t.width / 2D, t.getTop() + t.height / 2D);
        });
        input.setCursorPos(tab[0], tab[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        check(!context.computeOnClient(mc -> textInputEnabled(mc)), "clicking outside the list releases SDL text input");

        // 2. Theme dropdown: open it and pick the first theme (sorted: aztec).
        clickControl(context, "bnsTheme");
        context.waitTicks(2);
        context.takeScreenshot("config_editor_dropdown");
        // The menu opens below the dropdown, or above it when there is no room; its first row is "aztec".
        double[] below = context.computeOnClient(mc -> {
            WindowContextMenu<?, ?> menu = workspace(mc).windows.stream()
                    .filter(w -> w instanceof WindowContextMenu<?, ?>).map(w -> (WindowContextMenu<?, ?>)w).findFirst()
                    .orElseThrow(() -> new AssertionError("clicking the dropdown should open a context menu window"));
            return toWindow(mc, menu.getLeft() + menu.width / 3D, menu.getTop() + menu.borderSize.get() + 8);
        });
        input.setCursorPos(below[0], below[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        String themeName = context.computeOnClient(mc -> Theme.getInstance().name);
        check("Aztec".equals(themeName), "picking a theme loads it live, got " + themeName);
        context.takeScreenshot("config_editor_theme");

        // 3. Close with a list-row text field focused (review MAJOR-1): the workspace saves on close and text input stops.
        clickControl(context, "bnsDockBorder");
        check(context.computeOnClient(mc -> textInputEnabled(mc)), "number field focused again before closing");
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(TitleScreen.class);
        check(!context.computeOnClient(mc -> textInputEnabled(mc)), "closing the editor releases SDL text input");
        int border = context.computeOnClient(mc -> IChunUtilClient.configClient.bnsDockBorder);
        check(border == 12, "config field updated, bnsDockBorder=" + border);
        check(context.computeOnClient(mc -> BnsSettings.dockBorder) == 12, "BnsSettings.dockBorder follows the config");
        String toml = read(file);
        check(toml.contains("bnsDockBorder = 12"), "TOML file saved with the new value");
        check(toml.contains("bnsTheme = \"aztec\""), "TOML file saved the theme");

        // Leave the run directory as we found it for the next run.
        context.runOnClient(mc -> {
            ConfigBase config = IChunUtilClient.configClient;
            config.resetToDefaults();
            config.onConfigLoaded();
            config.save();
        });
        check(read(file).contains("bnsDockBorder = 8"), "reset to defaults");

        LOGGER.info("Config editor client gametest passed");
    }

    /** TextInputManager has no public getter; test-only reflection on a Mojang-named field. */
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

    private static String read(Path file)
    {
        try
        {
            return Files.readString(file, StandardCharsets.UTF_8);
        }
        catch(IOException e)
        {
            throw new AssertionError("cannot read " + file, e);
        }
    }

    private static WorkspaceConfigs workspace(Minecraft mc)
    {
        if(mc.gui.screen() instanceof WorkspaceConfigs ws)
        {
            return ws;
        }
        throw new AssertionError("expected WorkspaceConfigs, current screen is " + mc.gui.screen());
    }

    /** The control element (number input, dropdown...) of the config row for a field. */
    private static Element<?> control(Minecraft mc, String fieldName)
    {
        ViewValues values = workspace(mc).viewValues;
        if(values == null)
        {
            throw new AssertionError("no values view");
        }
        for(ElementList.Item<ConfigBase.ConfigItem> item : values.list.items)
        {
            if(fieldName.equals(item.id))
            {
                Element<?> e = values.getControlElement(item);
                if(e == null)
                {
                    throw new AssertionError("row " + fieldName + " has no control");
                }
                return e;
            }
        }
        throw new AssertionError("no config row for " + fieldName);
    }

    private static double[] toWindow(Minecraft mc, double guiX, double guiY)
    {
        double scaleX = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
        double scaleY = mc.getWindow().getScreenHeight() / (double)mc.getWindow().getGuiScaledHeight();
        return new double[] { guiX * scaleX, guiY * scaleY };
    }

    private static void clickControl(ClientGameTestContext context, String fieldName)
    {
        double[] pos = context.computeOnClient(mc -> {
            Fragment<?> f = control(mc, fieldName);
            // number inputs have +/- buttons on the right; click the text part
            return toWindow(mc, f.getLeft() + Math.min(20, f.width / 2D), f.getTop() + f.height / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Config editor check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
