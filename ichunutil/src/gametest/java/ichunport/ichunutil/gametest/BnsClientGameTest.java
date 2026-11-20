/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 * In-game check of the BNS GUI framework with real (simulated SDL) input. Run with scripts/client-gametest.sh.
 */
package ichunport.ichunutil.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.demo.WorkspaceBnsDemo;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;

public class BnsClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestInput input = context.getInput();

        context.setScreen(() -> new WorkspaceBnsDemo(new TitleScreen()));
        context.waitForScreen(WorkspaceBnsDemo.class);
        context.waitTicks(5);
        context.takeScreenshot("bns_demo_open");

        // 1. Text field: click to focus, check SDL text input started, type, check the value reached the responder.
        clickCentre(context, WorkspaceBnsDemo.ID_TEXT);
        check(context.computeOnClient(mc -> textInputEnabled(mc.textInputManager())), "SDL text input should start when the text field gains focus");
        input.typeChars("hello bns");
        context.waitTick();
        String typed = context.computeOnClient(mc -> this.<ElementTextField>byId(mc, WorkspaceBnsDemo.ID_TEXT).getText());
        check("hello bns".equals(typed), "text field value, got '" + typed + "'");
        check("hello bns".equals(context.computeOnClient(mc -> demo(mc).lastText)), "text field responder");
        input.pressKey(InputConstants.KEY_BACKSPACE);
        typed = context.computeOnClient(mc -> this.<ElementTextField>byId(mc, WorkspaceBnsDemo.ID_TEXT).getText());
        check("hello bn".equals(typed), "backspace, got '" + typed + "'");
        context.takeScreenshot("bns_demo_typed");

        // 2. Number input has a validator (integers, 0..10): letters must be rejected, digits accepted.
        clickCentre(context, WorkspaceBnsDemo.ID_NUMBER);
        input.typeChars("x");
        String number = context.computeOnClient(mc -> this.<ElementTextField>byId(mc, WorkspaceBnsDemo.ID_NUMBER).getText());
        check("5".equals(number), "number input should reject letters, got '" + number + "'");
        check(context.computeOnClient(mc -> textInputEnabled(mc.textInputManager())), "SDL text input should stay on when focus moves between text fields");

        // 3. Checkbox click.
        clickCentre(context, WorkspaceBnsDemo.ID_CHECKBOX);
        check(context.computeOnClient(mc -> demo(mc).checkboxClicks) == 1, "checkbox callback");
        check(!context.computeOnClient(mc -> textInputEnabled(mc.textInputManager())), "SDL text input should stop when focus leaves the text fields");

        // 4. List scrolling with the mouse wheel moves the vertical scroll bar.
        moveToCentre(context, WorkspaceBnsDemo.ID_LIST);
        input.scroll(-3);
        context.waitTick();
        float prog = context.computeOnClient(mc -> this.<ElementScrollBar>byId(mc, WorkspaceBnsDemo.ID_LIST_SCROLL).scrollProg);
        check(prog > 0F, "list scroll bar should move on mouse wheel, scrollProg=" + prog);

        // 5. List selection.
        clickCentre(context, WorkspaceBnsDemo.ID_LIST);
        String selected = context.computeOnClient(mc -> demo(mc).lastSelected);
        check(selected != null && selected.startsWith("Item "), "list selection, got " + selected);
        context.takeScreenshot("bns_demo_scrolled");

        // 6. Popup window (new window + greyout, drawn in a later stratum).
        int windowsBefore = context.computeOnClient(mc -> demo(mc).windows.size());
        clickCentre(context, WorkspaceBnsDemo.ID_POPUP_BUTTON);
        context.waitTicks(2);
        check(context.computeOnClient(mc -> demo(mc).popupsOpened) == 1, "popup button callback");
        int windowsAfter = context.computeOnClient(mc -> demo(mc).windows.size());
        check(windowsAfter > windowsBefore, "popup should add windows, before=" + windowsBefore + " after=" + windowsAfter);
        context.takeScreenshot("bns_demo_popup");

        // 7. Escape closes the workspace and returns to the previous screen; text input must be released.
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(TitleScreen.class);
        check(!context.computeOnClient(mc -> textInputEnabled(mc.textInputManager())), "SDL text input released after closing");

        LOGGER.info("BNS client gametest passed");
    }

    private static WorkspaceBnsDemo demo(Minecraft mc)
    {
        if(mc.gui.screen() instanceof WorkspaceBnsDemo demo)
        {
            return demo;
        }
        throw new AssertionError("expected WorkspaceBnsDemo, current screen is " + mc.gui.screen());
    }

    private <T extends Fragment<?>> T byId(Minecraft mc, String id)
    {
        T fragment = demo(mc).getById(id);
        if(fragment == null)
        {
            throw new AssertionError("no fragment with id " + id);
        }
        return fragment;
    }

    /** Moves the cursor to the centre of a fragment. BNS works in GUI-scaled units; the cursor is in window units. */
    private void moveToCentre(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            Fragment<?> f = byId(mc, id);
            double scaleX = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
            double scaleY = mc.getWindow().getScreenHeight() / (double)mc.getWindow().getGuiScaledHeight();
            return new double[] { (f.getLeft() + f.width / 2D) * scaleX, (f.getTop() + f.height / 2D) * scaleY };
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
    }

    private void clickCentre(ClientGameTestContext context, String id)
    {
        moveToCentre(context, id);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    /** TextInputManager has no public getter; this is test-only reflection on a Mojang-named field. */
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

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("BNS check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
