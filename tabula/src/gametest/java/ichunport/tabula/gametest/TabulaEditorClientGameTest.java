/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * In-game check of the Phase 6 editor core with real mouse and key input: the title screen T button opens the editor,
 * toolbar buttons add parts and boxes, clicking a box in the viewport selects it, dragging a gizmo handle moves it
 * as one undo step, right drag orbits, the wheel zooms, Ctrl/Cmd+Z and Ctrl/Cmd+Y undo and redo, and a saved project
 * reads back identical.
 */
package ichunport.tabula.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.client.viewport.Gizmo;
import ichunport.tabula.client.viewport.ModelSpace;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import ichunport.ichunutil.client.gui.bns.Fragment;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class TabulaEditorClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestInput input = context.getInput();

        // 1. The T button on the title screen opens the editor.
        context.waitForScreen(TitleScreen.class);
        double[] t = context.computeOnClient(mc -> {
            for(AbstractWidget widget : Screens.getWidgets(mc.gui.screen()))
            {
                if(widget.getMessage().getString().equals("T"))
                {
                    return toWindow(mc, widget.getX() + widget.getWidth() / 2D, widget.getY() + widget.getHeight() / 2D);
                }
            }
            throw new AssertionError("no T button on the title screen");
        });
        input.setCursorPos(t[0], t[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitForScreen(WorkspaceTabula.class);
        check(true, "title screen T button opens the editor");

        // 2. Toolbar: add a part, then a child part (the new part is selected, so it becomes the parent).
        clickId(context, WorkspaceTabula.ViewToolbar.ID_ADD_PART);
        clickId(context, WorkspaceTabula.ViewToolbar.ID_ADD_PART);
        TblProject twoParts = context.computeOnClient(mc -> session(mc).project());
        check(twoParts.parts().size() == 1 && twoParts.allParts().size() == 2 && twoParts.allBoxes().size() == 2, "Add part made a root part and a child part");
        // make the boxes big enough to click, and move the child to the side (direct edits, each undoable)
        context.runOnClient(mc -> {
            EditorSession s = session(mc);
            TblPart root = s.project().parts().getFirst();
            TblPart child = root.children().getFirst();
            s.edit("setup", p -> resize(p, root.boxes().getFirst().identifier(), -4F, -8F, -4F, 8F, 8F, 8F));
            s.edit("setup", p -> resize(p, child.boxes().getFirst().identifier(), -2F, -2F, -2F, 4F, 4F, 4F));
            s.edit("setup", p -> ProjectEdits.updatePart(p, child.identifier(), x -> new TblPart(x.notes(), x.texWidth(), x.texHeight(), x.matchProject(),
                    x.texOffX(), x.texOffY(), 10F, 4F, 0F, x.rotAX(), 30F, x.rotAZ(), x.mirror(), x.showModel(), x.boxes(), x.children(), x.identifier(), x.name(), x.unknownFields())));
            s.select(null);
        });
        context.waitTicks(2);
        context.takeScreenshot("tabula_editor_model");

        // 3. Clicking the child's box in the viewport selects it.
        String childBox = context.computeOnClient(mc -> session(mc).project().parts().getFirst().children().getFirst().boxes().getFirst().identifier());
        double[] boxCentre = context.computeOnClient(mc -> {
            TblProject p = session(mc).project();
            TblPart child = p.parts().getFirst().children().getFirst();
            Matrix4f m = ModelSpace.partMatrix(p, ProjectEdits.pathTo(p, child.identifier()));
            Vector2f screen = workspace(mc).viewport().toScreen(m.transformPosition(new Vector3f(0F, 0F, 0F)));
            return toWindow(mc, screen.x, screen.y);
        });
        input.setCursorPos(boxCentre[0], boxCentre[1]);
        context.waitTick();
        input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        String selected = context.computeOnClient(mc -> session(mc).selected());
        check(childBox.equals(selected), "clicking the child's box in the viewport selects it");
        context.takeScreenshot("tabula_editor_selected");

        // 4. Dragging the X handle of the gizmo moves the box as one undo step.
        int undoBefore = context.computeOnClient(mc -> session(mc).history().undoSize());
        float posXBefore = context.computeOnClient(mc -> ProjectEdits.findBox(session(mc).project(), childBox).orElseThrow().posX());
        double[][] handle = context.computeOnClient(mc -> {
            WorkspaceTabula w = workspace(mc);
            Gizmo.Handles h = Gizmo.handles(session(mc).project(), childBox, w.viewport().camera);
            if(h == null)
            {
                throw new AssertionError("no gizmo for the selected box");
            }
            Vector2f end = new Vector2f(h.ends()[0]).add(w.viewport().centreX(), w.viewport().centreY());
            Vector2f dir = new Vector2f(h.ends()[0]).sub(h.origin()).normalize();
            double scale = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
            return new double[][] { toWindow(mc, end.x, end.y), { dir.x * scale, dir.y * scale } };
        });
        input.setCursorPos(handle[0][0], handle[0][1]);
        context.waitTick();
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        for(int i = 1; i <= 10; i++)
        {
            input.setCursorPos(handle[0][0] + handle[1][0] * 4 * i, handle[0][1] + handle[1][1] * 4 * i);
            context.waitTick();
        }
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        float posXAfter = context.computeOnClient(mc -> ProjectEdits.findBox(session(mc).project(), childBox).orElseThrow().posX());
        int undoAfter = context.computeOnClient(mc -> session(mc).history().undoSize());
        check(posXAfter > posXBefore + 0.5F, "gizmo drag moved the box along +X: " + posXBefore + " -> " + posXAfter);
        check(undoAfter == undoBefore + 1, "the whole drag is one undo step (" + undoBefore + " -> " + undoAfter + ")");
        context.takeScreenshot("tabula_editor_moved");

        // 5. Ctrl/Cmd+Z undoes the drag, Ctrl/Cmd+Y redoes it.
        input.holdControl();
        input.pressKey(InputConstants.KEY_Z);
        input.releaseControl();
        context.waitTick();
        float undone = context.computeOnClient(mc -> ProjectEdits.findBox(session(mc).project(), childBox).orElseThrow().posX());
        check(undone == posXBefore, "Ctrl/Cmd+Z undid the drag");
        input.holdControl();
        input.pressKey(InputConstants.KEY_Y);
        input.releaseControl();
        context.waitTick();
        float redone = context.computeOnClient(mc -> ProjectEdits.findBox(session(mc).project(), childBox).orElseThrow().posX());
        check(redone == posXAfter, "Ctrl/Cmd+Y redid it");

        // 6. Right drag orbits, the wheel zooms.
        float yawBefore = context.computeOnClient(mc -> workspace(mc).viewport().camera.yaw);
        float zoomBefore = context.computeOnClient(mc -> workspace(mc).viewport().camera.zoom);
        double[] empty = context.computeOnClient(mc -> toWindow(mc, mc.getWindow().getGuiScaledWidth() * 0.35D, mc.getWindow().getGuiScaledHeight() * 0.8D));
        input.setCursorPos(empty[0], empty[1]);
        context.waitTick();
        input.holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTick();
        for(int i = 1; i <= 5; i++)
        {
            input.setCursorPos(empty[0] + i * 20, empty[1]);
            context.waitTick();
        }
        input.releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTick();
        input.scroll(2);
        context.waitTick();
        float yawAfter = context.computeOnClient(mc -> workspace(mc).viewport().camera.yaw);
        float zoomAfter = context.computeOnClient(mc -> workspace(mc).viewport().camera.zoom);
        check(yawAfter != yawBefore, "right drag orbits the camera: yaw " + yawBefore + " -> " + yawAfter);
        check(zoomAfter > zoomBefore, "the wheel zooms in: " + zoomBefore + " -> " + zoomAfter);
        check(context.computeOnClient(mc -> session(mc).selected()) != null, "orbiting kept the selection");
        context.takeScreenshot("tabula_editor_orbited");

        // 7. Delete removes the selection; a saved project reads back identical.
        input.pressKey(InputConstants.KEY_DELETE);
        context.waitTick();
        check(context.computeOnClient(mc -> ProjectEdits.findBox(session(mc).project(), childBox).isEmpty()), "Delete removed the selected box");
        Path file = FabricLoader.getInstance().getGameDir().resolve("tabula_gametest.tbl");
        boolean identical = context.computeOnClient(mc -> {
            try
            {
                EditorSession s = session(mc);
                s.save(file);
                EditorSession reopened = EditorSession.open(file);
                return reopened.project().equals(s.project()) && !s.isDirty();
            }
            catch(IOException e)
            {
                throw new AssertionError("save/open failed", e);
            }
        });
        check(identical, "saved project reads back identical and the session is clean");
        try
        {
            Files.deleteIfExists(file);
        }
        catch(IOException e)
        {
            LOGGER.warn("cannot delete {}", file, e);
        }

        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(TitleScreen.class);
        check(true, "Escape returns to the title screen");
        LOGGER.info("Tabula editor client gametest passed");
    }

    private static TblProject resize(TblProject p, String boxId, float x, float y, float z, float w, float h, float d)
    {
        return ProjectEdits.updateBox(p, boxId, b -> new TblBox(x, y, z, w, h, d, b.expandX(), b.expandY(), b.expandZ(), b.texOffX(), b.texOffY(),
                b.identifier(), b.name(), b.unknownFields()));
    }

    private static WorkspaceTabula workspace(Minecraft mc)
    {
        if(mc.gui.screen() instanceof WorkspaceTabula w)
        {
            return w;
        }
        throw new AssertionError("the editor is not open");
    }

    private static EditorSession session(Minecraft mc)
    {
        return workspace(mc).session();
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
            throw new AssertionError("Tabula editor check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
