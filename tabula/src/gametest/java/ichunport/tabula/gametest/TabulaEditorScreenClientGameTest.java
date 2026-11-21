/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Client gametest for the redesigned Cobble M3 TabulaEditorScreen:
 * title screen entry, File -> New Hat..., outliner selection/inline rename/drag-to-reparent,
 * inspector ScrubLabel/NumberField SDL3 textInputEnabled + math ("2*8"), shortcut isolation,
 * Tab traversal, gizmo/view/? shortcuts, Save As / Open / Export to Hats roundtrip, unsaved ConfirmDialog,
 * overlap & offscreen checks, and screenshots in both Classic and Dark themes across GUI scales 2/4 and 854x480.
 */
package ichunport.tabula.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.TextInputManager;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.widget.ConfirmDialog;
import ichunport.ichunutil.client.gui.ui.widget.Tabs;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.tabula.client.TabulaClient;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.editor.TabulaPaths;
import ichunport.tabula.client.ui.EditorViewport;
import ichunport.tabula.client.ui.MenuPopup;
import ichunport.tabula.client.ui.OutlinerList;
import ichunport.tabula.client.ui.OutlinerNode;
import ichunport.tabula.client.ui.TabulaEditorScreen;
import ichunport.tabula.client.ui.TabulaFileBrowserScreen;
import ichunport.tabula.client.ui.TabulaNamePromptScreen;
import ichunport.tabula.client.ui.TabulaProjectPropsScreen;
import ichunport.tabula.client.ui.TabulaShortcutsScreen;
import ichunport.tabula.client.viewport.Gizmo;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.edit.ProjectEdits;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.joml.Vector2f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class TabulaEditorScreenClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean prevLegacy = TabulaClient.configClient != null && TabulaClient.configClient.legacyEditor;
        if(TabulaClient.configClient != null)
        {
            TabulaClient.configClient.legacyEditor = false;
        }
        int originalScale = context.computeOnClient(mc -> mc.options.guiScale().get());
        TestInput input = context.getInput();

        Path savedProjectFile = TabulaPaths.projectsDir().resolve("gametest_m3_save.tbl");
        Path exportedHatFile = TabulaPaths.hatsDir().resolve("gametest_m3_hat.tbl");

        try
        {
            context.runOnClient(mc -> UiTheme.select(UiTheme.DEFAULT));
            input.resizeWindow(1920, 1080);
            setScale(context, 2);

            // 1. Open TabulaEditorScreen from TitleScreen "T" button.
            context.waitForScreen(TitleScreen.class);
            clickButtonByText(context, "T");
            context.waitForScreen(TabulaEditorScreen.class);
            context.waitTicks(2);
            checkLayout(context, "initial_classic_scale2");

            // 2. File -> New Hat... loads HatTemplate + enables hat reference.
            clickMenuAction(context, "File", Component.translatable("tabula.editor.menu.newHat").getString());
            context.waitTicks(2);
            check(context.computeOnClient(mc -> {
                TabulaEditorScreen s = editor(mc);
                return !s.session().project().parts().isEmpty()
                        && s.session().project().texture() != null
                        && s.session().file() == null
                        && s.viewport().showHatReference();
            }), "File -> New Hat... loaded HatTemplate and enabled hat reference");

            // 3. Select first box in outliner; verify SDL3 textInputEnabled, "2*8" -> 16, shortcut isolation, blur, undo.
            String firstBoxId = context.computeOnClient(mc -> editor(mc).outliner().items().stream()
                    .filter(n -> !n.isPart())
                    .map(OutlinerNode::id)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("no box in HatTemplate outliner")));
            clickOutlinerNode(context, firstBoxId);
            check(context.computeOnClient(mc -> firstBoxId.equals(editor(mc).session().selected())),
                    "outliner click selected box " + firstBoxId);
            check(context.computeOnClient(mc -> editor(mc).inspectorField("box.posX") != null),
                    "selecting box populated Box inspector");

            float origPosX = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posX());
            clickInspectorField(context, "box.posX");
            check(context.computeOnClient(TabulaEditorScreenClientGameTest::isTextInputEnabled),
                    "clicking box.posX enables SDL3 text input");

            // While EditBox is focused, R/G/S must NOT switch gizmo mode.
            input.pressKey(InputConstants.KEY_R);
            context.waitTick();
            check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.MOVE),
                    "shortcut R is ignored while EditBox has focus");

            clearFocusedField(context);
            input.typeChars("2*8");
            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
            float afterMathX = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posX());
            check(Math.abs(afterMathX - 16F) < 0.001F, "typing '2*8' + Enter set box.posX to 16 (got " + afterMathX + ")");

            // Click empty background (outside widgets, e.g. bottom of texture canvas) to blur.
            clickEmptyArea(context);
            check(!context.computeOnClient(TabulaEditorScreenClientGameTest::isTextInputEnabled),
                    "clicking empty space disables SDL3 text input");

            undo(context);
            float undonePosX = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posX());
            check(Math.abs(undonePosX - origPosX) < 0.001F, "Ctrl/Cmd+Z restored box.posX (" + undonePosX + ")");

            // 4. Tab moves focus into box.posY (NumberField), enables textInput, accepts "2*8", blur + Ctrl/Cmd+Z undoes.
            float origPosY = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posY());
            clickInspectorField(context, "box.posX");
            boolean reachedPosY = false;
            for(int i = 0; i < 4; i++)
            {
                input.pressKey(InputConstants.KEY_TAB);
                context.waitTick();
                if(context.computeOnClient(mc -> {
                    TextField py = editor(mc).inspectorField("box.posY");
                    return py != null && py.isFocused();
                }))
                {
                    reachedPosY = true;
                    break;
                }
            }
            check(reachedPosY, "Tab reached box.posY from box.posX");
            check(context.computeOnClient(TabulaEditorScreenClientGameTest::isTextInputEnabled),
                    "Tabbing onto box.posY enabled SDL3 text input");
            clearFocusedField(context);
            input.typeChars("2*8");
            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
            float afterMathY = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posY());
            check(Math.abs(afterMathY - 16F) < 0.001F, "Tab + '2*8' + Enter set box.posY to 16");
            clickEmptyArea(context);
            undo(context);
            float undonePosY = context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posY());
            check(Math.abs(undonePosY - origPosY) < 0.001F, "Ctrl/Cmd+Z restored box.posY");

            // 5. Capture screenshots of populated HatTemplate in Classic & Dark across scale 2, scale 4, and 854x480!
            captureThemeMatrix(context, firstBoxId);
            input.resizeWindow(1920, 1080);
            setScale(context, 2);
            context.runOnClient(mc -> UiTheme.select("classic"));
            context.waitTicks(2);

            // 6. Double-click inline rename in outliner: Esc cancels, Enter commits, Ctrl+Z/Y undo/redo.
            String firstPartId = context.computeOnClient(mc -> editor(mc).session().project().parts().getFirst().identifier());
            String origPartName = context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name());
            doubleClickOutlinerNode(context, firstPartId);
            check(context.computeOnClient(mc -> editor(mc).getFocused() instanceof TextField && isTextInputEnabled(mc)),
                    "double-clicking outliner part opens inline rename TextField with SDL text input");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();
            check(context.computeOnClient(mc -> mc.gui.screen() instanceof TabulaEditorScreen
                            && ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name().equals(origPartName)),
                    "Esc cancels inline rename without closing editor or changing part name");

            doubleClickOutlinerNode(context, firstPartId);
            clearFocusedField(context);
            input.typeChars("CrownBase");
            input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
            check(context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name().equals("CrownBase")),
                    "Enter commits inline rename to CrownBase");
            undo(context);
            check(context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name().equals(origPartName)),
                    "Ctrl/Cmd+Z restores original part name");

            // 6b. Blur-commit on outliner selection change & inline rename -> clicking Inspector field preserves Inspector focus.
            clickOutlinerNode(context, firstBoxId);
            clickInspectorField(context, "box.posX");
            clearFocusedField(context);
            input.typeChars("12.5");
            context.waitTick();
            clickOutlinerNode(context, firstPartId);
            check(context.computeOnClient(mc -> firstPartId.equals(editor(mc).session().selected())
                            && Math.abs(ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posX() - 12.5F) < 0.001F),
                    "clicking outliner row commits uncommitted Inspector NumberField before switching selection");
            undo(context);
            check(context.computeOnClient(mc -> Math.abs(ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).orElseThrow().posX() - origPosX) < 0.001F),
                    "Ctrl/Cmd+Z restored box.posX after selection-change commit");

            doubleClickOutlinerNode(context, firstPartId);
            clearFocusedField(context);
            input.typeChars("HeadRenamed");
            context.waitTick();
            clickInspectorField(context, "part.rotPX");
            check(context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name().equals("HeadRenamed")
                            && editor(mc).inspectorField("part.rotPX") != null
                            && editor(mc).inspectorField("part.rotPX").isFocused()),
                    "clicking Inspector field commits inline rename without stealing focus back to outliner");
            clickEmptyArea(context);
            undo(context);
            check(context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), firstPartId).orElseThrow().name().equals(origPartName)),
                    "Ctrl/Cmd+Z restored part name after inline rename blur commit");

            // 7. Drag-to-reparent in outliner + undo.
            context.runOnClient(mc -> editor(mc).session().select(null));
            clickButtonByText(context, Component.translatable("tabula.gui.tree.addPart").getString());
            context.waitTick();
            String addedPartId = context.computeOnClient(mc -> editor(mc).session().selected());
            check(addedPartId != null && !addedPartId.equals(firstPartId), "+P with no selection added root part " + addedPartId);
            int rootCountBeforeDrag = context.computeOnClient(mc -> editor(mc).session().project().parts().size());
            dragOutlinerNode(context, addedPartId, firstPartId);
            check(context.computeOnClient(mc -> editor(mc).session().project().parts().size() == rootCountBeforeDrag - 1
                            && ProjectEdits.parentOf(editor(mc).session().project(), addedPartId)
                                    .map(TblPart::identifier).orElse("").equals(firstPartId)),
                    "dragging part onto another part reparents it under target");
            undo(context);
            check(context.computeOnClient(mc -> editor(mc).session().project().parts().size() == rootCountBeforeDrag
                            && ProjectEdits.parentOf(editor(mc).session().project(), addedPartId).isEmpty()),
                    "Ctrl/Cmd+Z restores dragged part to root");

            // 8. Gizmo & view shortcuts + Help (?) modal.
            clickEmptyArea(context);
            input.pressKey(InputConstants.KEY_R);
            context.waitTick();
            check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.ROTATE), "R selects ROTATE gizmo");
            input.pressKey(InputConstants.KEY_S);
            context.waitTick();
            check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.SCALE), "S selects SCALE gizmo");
            input.pressKey(InputConstants.KEY_G);
            context.waitTick();
            check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.MOVE), "G selects MOVE gizmo");
            input.pressKey(InputConstants.KEY_F);
            context.waitTick();

            // 8b. The 3D viewport: right drag orbits, middle drag pans, and each gizmo mode edits the selection as one undo step.
            checkViewport(context, firstBoxId);

            input.holdShift();
            input.pressKey(InputConstants.KEY_SLASH);
            input.releaseShift();
            context.waitForScreen(TabulaShortcutsScreen.class);
            context.waitTicks(2);
            checkLayout(context, "shortcuts_classic");
            context.takeScreenshot("tabula_editor_shortcuts_classic");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(TabulaEditorScreen.class);

            // 8c. Lock parent part: verify child box Inspector, +B, Delete, reparent drop onto locked part, and gizmo drag are blocked.
            clickOutlinerLock(context, firstPartId);
            check(context.computeOnClient(mc -> editor(mc).isLocked(firstPartId) && editor(mc).isEffectivelyLocked(firstBoxId)),
                    "locking parent part effectively locks child box");
            clickOutlinerNode(context, firstBoxId);
            check(context.computeOnClient(mc -> editor(mc).inspectorField("box.posX") != null
                            && !editor(mc).inspectorField("box.posX").active
                            && hasDisabledButton(mc, Component.translatable("tabula.gui.tree.addBox").getString())),
                    "locked child box disables Inspector editing and +B button");
            clickEmptyArea(context);
            input.pressKey(InputConstants.KEY_DELETE);
            context.waitTick();
            check(context.computeOnClient(mc -> ProjectEdits.findBox(editor(mc).session().project(), firstBoxId).isPresent()),
                    "Delete key does not delete box under locked parent");
            dragOutlinerNode(context, addedPartId, firstPartId);
            check(context.computeOnClient(mc -> ProjectEdits.parentOf(editor(mc).session().project(), addedPartId).isEmpty()),
                    "dragging unlocked part onto locked target part is blocked");
            checkLockedGizmoBlocked(context, firstBoxId);
            clickOutlinerLock(context, firstPartId);
            check(context.computeOnClient(mc -> !editor(mc).isLocked(firstPartId)
                            && editor(mc).inspectorField("box.posX") != null
                            && editor(mc).inspectorField("box.posX").active),
                    "unlocking parent part re-enables child box Inspector");
            clickOutlinerNode(context, addedPartId);
            clickEmptyArea(context);
            input.pressKey(InputConstants.KEY_DELETE);
            context.waitTick();
            check(context.computeOnClient(mc -> ProjectEdits.findPart(editor(mc).session().project(), addedPartId).isEmpty()),
                    "cleanup removed temporary test part");
            clickOutlinerNode(context, firstBoxId);

            // 9. Project Properties modal: inspect both tabs, blur-commit on Apply, and 320x180 compact layout.
            int origTexW = context.computeOnClient(mc -> editor(mc).session().project().texWidth());
            clickMenuAction(context, "Tools", Component.translatable("tabula.editor.menu.projectProps").getString());
            context.waitForScreen(TabulaProjectPropsScreen.class);
            context.waitTicks(2);
            checkLayout(context, "project_props_project_tab");
            context.takeScreenshot("tabula_editor_props_classic");
            clickWidgetByText(context, Component.translatable("tabula.editor.props.texW").getString());
            clearFocusedField(context);
            input.typeChars("128");
            context.waitTick();
            clickButtonByText(context, Component.translatable("tabula.editor.props.apply").getString());
            context.waitForScreen(TabulaEditorScreen.class);
            context.waitTicks(2);
            check(context.computeOnClient(mc -> editor(mc).session().project().texWidth() == 128),
                    "Apply in Project Properties commits focused uncommitted NumberField");
            undo(context);
            check(context.computeOnClient(mc -> editor(mc).session().project().texWidth() == origTexW),
                    "Ctrl/Cmd+Z restores project texWidth");

            clickMenuAction(context, "Tools", Component.translatable("tabula.editor.menu.projectProps").getString());
            context.waitForScreen(TabulaProjectPropsScreen.class);
            context.waitTicks(2);
            // Switch to Hat Metadata tab and verify layout too.
            context.runOnClient(mc -> {
                if(mc.gui.screen() instanceof TabulaProjectPropsScreen props)
                {
                    for(GuiEventListener child : props.children())
                    {
                        if(child instanceof Tabs tabs)
                        {
                            tabs.select(1);
                            break;
                        }
                    }
                }
            });
            context.waitTicks(2);
            checkLayout(context, "project_props_hat_tab");
            input.resizeWindow(1280, 720);
            setScale(context, 4);
            checkLayout(context, "project_props_hat_320x180");
            context.runOnClient(mc -> {
                if(mc.gui.screen() instanceof TabulaProjectPropsScreen props)
                {
                    for(GuiEventListener child : props.children())
                    {
                        if(child instanceof Tabs tabs)
                        {
                            tabs.select(0);
                            break;
                        }
                    }
                }
            });
            context.waitTicks(2);
            checkLayout(context, "project_props_project_320x180");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(TabulaEditorScreen.class);
            input.resizeWindow(1920, 1080);
            setScale(context, 2);

            // 10. Save As + Export to Hats + New + Open roundtrip.
            clickMenuAction(context, "File", Component.translatable("tabula.editor.menu.saveAs").getString());
            context.waitForScreen(TabulaNamePromptScreen.class);
            checkLayout(context, "save_as_prompt");
            context.runOnClient(mc -> ((TabulaNamePromptScreen)mc.gui.screen()).nameField().setValue(""));
            input.typeChars("gametest_m3_save");
            context.waitTick();
            clickButtonByText(context, Component.translatable("tabula.gui.button.save").getString());
            context.waitForScreen(TabulaEditorScreen.class);
            context.waitTicks(2);
            check(Files.isRegularFile(savedProjectFile) && context.computeOnClient(mc -> !editor(mc).session().isDirty()),
                    "Save As wrote gametest_m3_save.tbl and cleared dirty flag");
            TblProject expectedProject = context.computeOnClient(mc -> editor(mc).session().project());

            clickMenuAction(context, "File", Component.translatable("tabula.editor.menu.exportHats").getString());
            context.waitForScreen(TabulaNamePromptScreen.class);
            context.runOnClient(mc -> ((TabulaNamePromptScreen)mc.gui.screen()).nameField().setValue(""));
            input.typeChars("gametest_m3_hat");
            context.waitTick();
            clickButtonByText(context, Component.translatable("tabula.gui.button.export").getString());
            context.waitForScreen(TabulaEditorScreen.class);
            context.waitTicks(2);
            TblReadResult hatRead = TblReader.read(exportedHatFile);
            check(Files.isRegularFile(exportedHatFile) && hatRead instanceof TblReadResult.Ok,
                    "Export to Hats wrote valid config/hats/gametest_m3_hat.tbl");

            clickMenuAction(context, "File", Component.translatable("tabula.editor.menu.new").getString());
            context.waitForScreen(TabulaProjectPropsScreen.class);
            clickButtonByText(context, Component.translatable("tabula.editor.props.create").getString());
            context.waitForScreen(TabulaEditorScreen.class);
            check(context.computeOnClient(mc -> editor(mc).session().project().parts().isEmpty()),
                    "New Project created blank project");

            clickMenuAction(context, "File", Component.translatable("tabula.editor.menu.open").getString());
            context.waitForScreen(TabulaFileBrowserScreen.class);
            checkLayout(context, "file_browser_open");
            context.runOnClient(mc -> {
                TabulaFileBrowserScreen browser = (TabulaFileBrowserScreen)mc.gui.screen();
                List<Path> items = browser.fileList().items();
                for(int i = 0; i < items.size(); i++)
                {
                    if(items.get(i).getFileName().toString().equals("gametest_m3_save.tbl"))
                    {
                        browser.fileList().select(i);
                        break;
                    }
                }
            });
            context.waitTick();
            clickButtonByText(context, Component.translatable("tabula.gui.button.open").getString());
            context.waitForScreen(TabulaEditorScreen.class);
            context.waitTicks(2);
            check(context.computeOnClient(mc -> editor(mc).session().project().equals(expectedProject)),
                    "File -> Open... loaded project identical to Save As");

            // 11. Dirty close opens ConfirmDialog; Esc cancels back to editor; Discard returns to TitleScreen.
            clickButtonByText(context, Component.translatable("tabula.gui.tree.addPart").getString());
            context.waitTick();
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(ConfirmDialog.class);
            checkLayout(context, "unsaved_confirm_dialog");
            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(TabulaEditorScreen.class);

            input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(ConfirmDialog.class);
            clickButtonByText(context, Component.translatable("tabula.editor.dialog.discardConfirm").getString());
            context.waitForScreen(TitleScreen.class);
            LOGGER.info("TabulaEditorScreen client gametest passed");
        }
        finally
        {
            deleteQuietly(savedProjectFile);
            deleteQuietly(exportedHatFile);
            context.runOnClient(mc -> UiTheme.select(UiTheme.DEFAULT));
            input.resizeWindow(1920, 1080);
            setScale(context, originalScale);
            if(TabulaClient.configClient != null)
            {
                TabulaClient.configClient.legacyEditor = prevLegacy;
            }
        }
    }

    private static void checkViewport(ClientGameTestContext context, String boxId)
    {
        context.runOnClient(mc -> {
            EditorViewport v = editor(mc).viewport();
            v.setView(EditorViewport.View.ISO);
            editor(mc).session().select(boxId);
            v.focusSelection();
        });
        context.waitTicks(2);
        float yawBefore = context.computeOnClient(mc -> editor(mc).viewport().camera.yaw);
        dragFromCentre(context, InputConstants.MOUSE_BUTTON_RIGHT, 40, 0);
        check(context.computeOnClient(mc -> editor(mc).viewport().camera.yaw != yawBefore && !editor(mc).viewport().capturing()),
                "right drag orbits the viewport camera and the release ends the drag");
        float panBefore = context.computeOnClient(mc -> editor(mc).viewport().camera.panX);
        dragFromCentre(context, InputConstants.MOUSE_BUTTON_MIDDLE, 30, 0);
        check(context.computeOnClient(mc -> editor(mc).viewport().camera.panX != panBefore), "middle drag pans the viewport camera");
        context.runOnClient(mc -> {
            editor(mc).viewport().setView(EditorViewport.View.ISO);
            editor(mc).viewport().focusSelection();
        });

        String partId = context.computeOnClient(mc -> ProjectEdits.parentOf(editor(mc).session().project(), boxId).orElseThrow().identifier());
        for(EditorViewport.GizmoMode mode : EditorViewport.GizmoMode.values())
        {
            context.runOnClient(mc -> {
                editor(mc).viewport().setGizmoMode(mode);
                editor(mc).session().select(boxId);
            });
            context.waitTicks(2);
            context.takeScreenshot("tabula_editor_gizmo_" + mode.name().toLowerCase(java.util.Locale.ROOT));
            String target = mode == EditorViewport.GizmoMode.ROTATE ? partId : boxId;
            float[] before = context.computeOnClient(mc -> gizmoValues(editor(mc).session().project(), mode, target));
            int undoBefore = context.computeOnClient(mc -> editor(mc).session().history().undoSize());
            double[][] handle = context.computeOnClient(mc -> {
                EditorViewport v = editor(mc).viewport();
                Gizmo.Handles h = Gizmo.handles(editor(mc).session().project(), target, v.camera);
                if(h == null)
                {
                    throw new AssertionError("no " + mode + " gizmo for " + target);
                }
                int axis = 0;
                for(int a = 1; a < 3; a++)
                {
                    if(h.perUnit()[a].length() > h.perUnit()[axis].length())
                    {
                        axis = a;
                    }
                }
                Vector2f end = new Vector2f(h.ends()[axis]).add(v.centreX(), v.centreY());
                Vector2f dir = new Vector2f(h.ends()[axis]).sub(h.origin()).normalize();
                double scale = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
                return new double[][] { toWindow(mc, end.x, end.y), { dir.x * scale, dir.y * scale } };
            });
            input(context).setCursorPos(handle[0][0], handle[0][1]);
            context.waitTick();
            input(context).holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            for(int i = 1; i <= 8; i++)
            {
                input(context).setCursorPos(handle[0][0] + handle[1][0] * 3 * i, handle[0][1] + handle[1][1] * 3 * i);
                context.waitTick();
            }
            input(context).releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            float[] after = context.computeOnClient(mc -> gizmoValues(editor(mc).session().project(), mode, target));
            int undoAfter = context.computeOnClient(mc -> editor(mc).session().history().undoSize());
            check(!java.util.Arrays.equals(before, after), mode + " gizmo drag changes the selection: " + java.util.Arrays.toString(before)
                    + " -> " + java.util.Arrays.toString(after));
            check(undoAfter == undoBefore + 1, mode + " gizmo drag is one undo step, got " + (undoAfter - undoBefore));
            undo(context);
            check(java.util.Arrays.equals(before, context.computeOnClient(mc -> gizmoValues(editor(mc).session().project(), mode, target))),
                    "Ctrl/Cmd+Z undoes the " + mode + " drag");
        }
        context.runOnClient(mc -> editor(mc).viewport().setGizmoMode(EditorViewport.GizmoMode.MOVE));
        for(EditorViewport.View view : EditorViewport.View.values())
        {
            context.runOnClient(mc -> {
                editor(mc).viewport().setView(view);
                editor(mc).viewport().focusSelection();
            });
            context.waitTicks(2);
            context.takeScreenshot("tabula_editor_view_" + view.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.runOnClient(mc -> editor(mc).viewport().setView(EditorViewport.View.ISO));
    }

    private static float[] gizmoValues(TblProject project, EditorViewport.GizmoMode mode, String id)
    {
        return switch(mode)
        {
            case MOVE -> ProjectEdits.findBox(project, id).map(b -> new float[] { b.posX(), b.posY(), b.posZ() }).orElseThrow();
            case ROTATE -> ProjectEdits.findPart(project, id).map(p -> new float[] { p.rotAX(), p.rotAY(), p.rotAZ() }).orElseThrow();
            case SCALE -> ProjectEdits.findBox(project, id).map(b -> new float[] { b.dimX(), b.dimY(), b.dimZ() }).orElseThrow();
        };
    }

    private static TestInput input(ClientGameTestContext context)
    {
        return context.getInput();
    }

    /** Holds {@code button} a little left of the viewport centre (clear of the gizmo) and drags by (dx, dy) GUI pixels. */
    private static void dragFromCentre(ClientGameTestContext context, int button, int dx, int dy)
    {
        double[][] pts = context.computeOnClient(mc -> {
            EditorViewport v = editor(mc).viewport();
            float x = v.getX() + v.getWidth() / 4F, y = v.getY() + v.getHeight() / 4F;
            return new double[][] { toWindow(mc, x, y), toWindow(mc, x + dx, y + dy) };
        });
        TestInput in = context.getInput();
        in.setCursorPos(pts[0][0], pts[0][1]);
        context.waitTick();
        in.holdMouse(button);
        context.waitTick();
        for(int i = 1; i <= 5; i++)
        {
            in.setCursorPos(pts[0][0] + (pts[1][0] - pts[0][0]) * i / 5, pts[0][1] + (pts[1][1] - pts[0][1]) * i / 5);
            context.waitTick();
        }
        in.releaseMouse(button);
        context.waitTick();
    }

    private static void captureThemeMatrix(ClientGameTestContext context, String boxId)
    {
        TestInput input = context.getInput();
        // Ensure box is selected & viewport renders cleanly.
        context.runOnClient(mc -> editor(mc).session().select(boxId));

        for(String theme : new String[] { "classic", "dark" })
        {
            context.runOnClient(mc -> UiTheme.select(theme));
            input.resizeWindow(1920, 1080);
            for(int scale : new int[] { 2, 4 })
            {
                setScale(context, scale);
                checkLayout(context, theme + "_scale" + scale);
                context.takeScreenshot("tabula_editor_" + theme + "_scale" + scale);
            }

            input.resizeWindow(854, 480);
            setScale(context, 2);
            checkLayout(context, theme + "_854x480");
            context.takeScreenshot("tabula_editor_" + theme + "_854x480");
        }

        // Compact gizmo cycle button check at 854x480 scale 2 (width 427 < 640).
        context.runOnClient(mc -> UiTheme.select("classic"));
        clickButtonByText(context, Component.translatable("tabula.editor.gizmo.move").getString());
        check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.ROTATE),
                "compact gizmo button cycles Move -> Rotate");
        clickButtonByText(context, Component.translatable("tabula.editor.gizmo.rotate").getString());
        check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.SCALE),
                "compact gizmo button cycles Rotate -> Scale");
        clickButtonByText(context, Component.translatable("tabula.editor.gizmo.scale").getString());
        check(context.computeOnClient(mc -> editor(mc).viewport().gizmoMode() == EditorViewport.GizmoMode.MOVE),
                "compact gizmo button cycles Scale -> Move");

        // Narrow breakpoint (< 420) check: 800x480 at GUI scale 2 (width = 400 < 420).
        input.resizeWindow(800, 480);
        setScale(context, 2);
        check(context.computeOnClient(mc -> mc.gui.screen().width < 420), "window entered narrow mode (< 420)");
        String[] narrowNames = { "Viewport", "Outliner", "Inspector", "Texture" };
        for(int i = 0; i < narrowNames.length; i++)
        {
            String tabName = narrowNames[i];
            if(i > 0)
            {
                context.runOnClient(mc -> {
                    for(GuiEventListener l : mc.gui.screen().children())
                    {
                        if(l instanceof Tabs tabs)
                        {
                            tabs.select(java.util.Arrays.asList(narrowNames).indexOf(tabName));
                            break;
                        }
                    }
                });
                context.waitTick();
            }
            checkLayout(context, "classic_narrow_400x240_" + tabName);
            if("Inspector".equals(tabName))
            {
                context.takeScreenshot("tabula_editor_narrow_classic");
            }
        }

        // Shortest supported screen (1280x720 at GUI scale 4 = 320x180): scrollable Inspector + all narrow tabs clean.
        input.resizeWindow(1280, 720);
        setScale(context, 4);
        for(int i = 0; i < narrowNames.length; i++)
        {
            int idx = i;
            String tabName = narrowNames[i];
            context.runOnClient(mc -> {
                for(GuiEventListener l : mc.gui.screen().children())
                {
                    if(l instanceof Tabs tabs)
                    {
                        tabs.select(idx);
                        break;
                    }
                }
            });
            context.waitTick();
            checkLayout(context, "classic_narrow_320x180_" + tabName);
        }
        context.runOnClient(mc -> {
            for(GuiEventListener l : mc.gui.screen().children())
            {
                if(l instanceof Tabs tabs)
                {
                    tabs.select(0);
                    break;
                }
            }
        });
        context.waitTick();

        // Menu popup open screenshot at 1920x1080 scale 2 Classic.
        input.resizeWindow(1920, 1080);
        setScale(context, 2);
        clickButtonByText(context, Component.translatable("tabula.editor.menu.file").getString());
        context.waitForScreen(MenuPopup.class);
        context.waitTicks(2);
        context.takeScreenshot("tabula_editor_menu_classic");
        input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitForScreen(TabulaEditorScreen.class);
    }

    private static void checkLayout(ClientGameTestContext context, String label)
    {
        String issues = context.computeOnClient(mc -> {
            Screen screen = mc.gui.screen();
            if(screen == null)
            {
                return "no active screen";
            }
            StringBuilder sb = new StringBuilder();
            int sw = screen.width;
            int sh = screen.height;
            List<AbstractWidget> visible = new ArrayList<>();
            for(GuiEventListener l : screen.children())
            {
                if(l instanceof AbstractWidget w && w.visible)
                {
                    visible.add(w);
                    if(w.getX() < 0 || w.getY() < 0 || w.getRight() > sw || w.getBottom() > sh
                            || w.getWidth() <= 0 || w.getHeight() <= 0)
                    {
                        sb.append("OFFSCREEN(").append(describe(w)).append(" in ").append(sw).append("x").append(sh).append(") ");
                    }
                }
            }
            for(int i = 0; i < visible.size(); i++)
            {
                AbstractWidget a = visible.get(i);
                for(int j = i + 1; j < visible.size(); j++)
                {
                    AbstractWidget b = visible.get(j);
                    boolean overlapX = a.getX() < b.getRight() && b.getX() < a.getRight();
                    boolean overlapY = a.getY() < b.getBottom() && b.getY() < a.getBottom();
                    if(overlapX && overlapY)
                    {
                        sb.append("OVERLAP(").append(describe(a)).append(" vs ").append(describe(b)).append(") ");
                    }
                }
            }
            return sb.toString();
        });
        check(issues.isEmpty(), "layout clean for [" + label + "]: " + issues);
    }

    private static String describe(AbstractWidget w)
    {
        return w.getClass().getSimpleName() + ":" + w.getMessage().getString()
                + "[" + w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight() + "]";
    }

    private static void clickMenuAction(ClientGameTestContext context, String menuLabel, String itemLabel)
    {
        clickButtonByText(context, menuLabel);
        context.waitForScreen(MenuPopup.class);
        double[] pos = context.computeOnClient(mc -> {
            MenuPopup popup = (MenuPopup)mc.gui.screen();
            int[] bounds = popup.rowBounds(itemLabel);
            if(bounds == null)
            {
                throw new AssertionError("missing MenuPopup item: " + itemLabel);
            }
            return toWindow(mc, bounds[0] + bounds[2] / 2D, bounds[1] + bounds[3] / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clickButtonByText(ClientGameTestContext context, String text)
    {
        double[] pos = context.computeOnClient(mc -> {
            Screen screen = mc.gui.screen();
            for(AbstractWidget w : Screens.getWidgets(screen))
            {
                if(w.visible && w.getMessage().getString().equals(text))
                {
                    return toWindow(mc, w.getX() + w.getWidth() / 2D, w.getY() + w.getHeight() / 2D);
                }
            }
            throw new AssertionError("no widget with text '" + text + "' on " + screen);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clickWidgetByText(ClientGameTestContext context, String text)
    {
        double[] pos = context.computeOnClient(mc -> {
            Screen screen = mc.gui.screen();
            for(AbstractWidget w : Screens.getWidgets(screen))
            {
                if(w.visible && w.getMessage().getString().equals(text))
                {
                    return toWindow(mc, w.getX() + 6D, w.getY() + w.getHeight() / 2D);
                }
            }
            throw new AssertionError("no widget with text '" + text + "' on " + screen);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static boolean hasDisabledButton(Minecraft mc, String text)
    {
        for(AbstractWidget w : Screens.getWidgets(mc.gui.screen()))
        {
            if(w.visible && w.getMessage().getString().equals(text))
            {
                return !w.active;
            }
        }
        return false;
    }

    private static void clickOutlinerNode(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            OutlinerList list = editor(mc).outliner();
            int[] bounds = list.rowBounds(id);
            if(bounds == null)
            {
                throw new AssertionError("outliner row missing for " + id);
            }
            return toWindow(mc, bounds[0] + bounds[2] * 0.45D, bounds[1] + bounds[3] / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clickOutlinerLock(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            OutlinerList list = editor(mc).outliner();
            int[] bounds = list.lockBounds(id);
            if(bounds == null)
            {
                throw new AssertionError("outliner lock missing for " + id);
            }
            return toWindow(mc, bounds[0] + bounds[2] / 2D, bounds[1] + bounds[3] / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void checkLockedGizmoBlocked(ClientGameTestContext context, String boxId)
    {
        context.runOnClient(mc -> {
            EditorViewport v = editor(mc).viewport();
            v.setView(EditorViewport.View.ISO);
            v.setGizmoMode(EditorViewport.GizmoMode.MOVE);
            editor(mc).session().select(boxId);
            v.focusSelection();
        });
        context.waitTicks(2);
        float[] before = context.computeOnClient(mc -> gizmoValues(editor(mc).session().project(), EditorViewport.GizmoMode.MOVE, boxId));
        int undoBefore = context.computeOnClient(mc -> editor(mc).session().history().undoSize());
        double[][] handle = context.computeOnClient(mc -> {
            EditorViewport v = editor(mc).viewport();
            Gizmo.Handles h = Gizmo.handles(editor(mc).session().project(), boxId, v.camera);
            if(h == null)
            {
                throw new AssertionError("no MOVE gizmo for locked " + boxId);
            }
            int axis = 0;
            for(int a = 1; a < 3; a++)
            {
                if(h.perUnit()[a].length() > h.perUnit()[axis].length())
                {
                    axis = a;
                }
            }
            Vector2f end = new Vector2f(h.ends()[axis]).add(v.centreX(), v.centreY());
            Vector2f dir = new Vector2f(h.ends()[axis]).sub(h.origin()).normalize();
            double scale = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
            return new double[][] { toWindow(mc, end.x, end.y), { dir.x * scale, dir.y * scale } };
        });
        input(context).setCursorPos(handle[0][0], handle[0][1]);
        context.waitTick();
        input(context).holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        for(int i = 1; i <= 5; i++)
        {
            input(context).setCursorPos(handle[0][0] + handle[1][0] * 3 * i, handle[0][1] + handle[1][1] * 3 * i);
            context.waitTick();
        }
        input(context).releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        float[] after = context.computeOnClient(mc -> gizmoValues(editor(mc).session().project(), EditorViewport.GizmoMode.MOVE, boxId));
        int undoAfter = context.computeOnClient(mc -> editor(mc).session().history().undoSize());
        check(java.util.Arrays.equals(before, after) && undoAfter == undoBefore,
                "locked selection blocks MOVE gizmo drag and adds no undo step");
    }

    private static void doubleClickOutlinerNode(ClientGameTestContext context, String id)
    {
        double[] pos = context.computeOnClient(mc -> {
            OutlinerList list = editor(mc).outliner();
            int[] bounds = list.rowBounds(id);
            if(bounds == null)
            {
                throw new AssertionError("outliner row missing for " + id);
            }
            return toWindow(mc, bounds[0] + bounds[2] * 0.45D, bounds[1] + bounds[3] / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void dragOutlinerNode(ClientGameTestContext context, String draggedId, String targetId)
    {
        double[][] pts = context.computeOnClient(mc -> {
            OutlinerList list = editor(mc).outliner();
            int[] from = list.rowBounds(draggedId);
            int[] to = list.rowBounds(targetId);
            if(from == null || to == null)
            {
                throw new AssertionError("missing outliner drag rows: " + draggedId + " -> " + targetId);
            }
            return new double[][] {
                    toWindow(mc, from[0] + from[2] * 0.45D, from[1] + from[3] / 2D),
                    toWindow(mc, to[0] + to[2] * 0.45D, to[1] + to[3] / 2D)
            };
        });
        TestInput input = context.getInput();
        input.setCursorPos(pts[0][0], pts[0][1]);
        context.waitTick();
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
        int steps = 6;
        for(int i = 1; i <= steps; i++)
        {
            double x = pts[0][0] + (pts[1][0] - pts[0][0]) * (i / (double)steps);
            double y = pts[0][1] + (pts[1][1] - pts[0][1]) * (i / (double)steps);
            input.setCursorPos(x, y);
            context.waitTick();
        }
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clickInspectorField(ClientGameTestContext context, String key)
    {
        double[] pos = context.computeOnClient(mc -> {
            TextField f = editor(mc).inspectorField(key);
            if(f == null)
            {
                throw new AssertionError("missing inspector field " + key);
            }
            return toWindow(mc, f.getX() + 6D, f.getY() + f.getHeight() / 2D);
        });
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clickEmptyArea(ClientGameTestContext context)
    {
        // Top-right corner of the toolbar background (outside any button) or panel chrome triggers UiScreen setFocused(null).
        double[] pos = context.computeOnClient(mc -> toWindow(mc, mc.gui.screen().width / 2D, mc.gui.screen().height - 3D));
        context.getInput().setCursorPos(pos[0], pos[1]);
        context.waitTick();
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTick();
    }

    private static void clearFocusedField(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        input.pressKey(InputConstants.KEY_END);
        for(int i = 0; i < 32; i++)
        {
            input.pressKey(InputConstants.KEY_BACKSPACE);
        }
        context.waitTick();
    }

    private static void undo(ClientGameTestContext context)
    {
        TestInput input = context.getInput();
        input.holdControl();
        input.pressKey(InputConstants.KEY_Z);
        input.releaseControl();
        context.waitTick();
    }

    private static void setScale(ClientGameTestContext context, int scale)
    {
        context.runOnClient(mc -> {
            mc.options.guiScale().set(scale);
            mc.resizeGui();
        });
        context.waitTicks(2);
    }

    private static TabulaEditorScreen editor(Minecraft mc)
    {
        if(mc.gui.screen() instanceof TabulaEditorScreen s)
        {
            return s;
        }
        throw new AssertionError("expected TabulaEditorScreen, got " + mc.gui.screen());
    }

    private static boolean isTextInputEnabled(Minecraft mc)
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

    private static double[] toWindow(Minecraft mc, double guiX, double guiY)
    {
        double scaleX = mc.getWindow().getScreenWidth() / (double)mc.getWindow().getGuiScaledWidth();
        double scaleY = mc.getWindow().getScreenHeight() / (double)mc.getWindow().getGuiScaledHeight();
        return new double[] { guiX * scaleX, guiY * scaleY };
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
            throw new AssertionError("TabulaEditorScreen check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
