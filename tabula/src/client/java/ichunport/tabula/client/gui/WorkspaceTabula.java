/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * The editor screen. Opus's Phase 6 core: the viewport, a toolbar with the editing actions, the editor shortcuts and
 * mouse capture for the viewport. Panels (model tree, part/box info, texture, file dialogs, import/export) are built
 * on top of this, as 1.16 WorkspaceTabula had them.
 * Shortcuts (only when no focused element took the key, so typing in a text box never triggers them):
 *   Ctrl/Cmd+Z undo, Ctrl/Cmd+Y or Ctrl/Cmd+Shift+Z redo, Delete/Backspace delete, Ctrl/Cmd+D duplicate,
 *   Home reset the camera.
 */
package ichunport.tabula.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.WindowDock;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.WindowGreyout;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewConfirmation;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewPopup;
import ichunport.ichunutil.client.gui.bns.window.view.impl.ViewYesNoCancel;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.editor.TabulaPaths;
import ichunport.tabula.client.gui.window.WindowBoxInfo;
import ichunport.tabula.client.gui.window.WindowFileBrowser;
import ichunport.tabula.client.gui.window.WindowModelTree;
import ichunport.tabula.client.gui.window.WindowNamePrompt;
import ichunport.tabula.client.gui.window.WindowPartInfo;
import ichunport.tabula.client.gui.window.WindowProjectProps;
import ichunport.tabula.client.gui.window.WindowTexture;
import ichunport.tabula.format.TblReadResult;
import ichunport.tabula.format.TblReader;
import ichunport.tabula.format.TblWriter;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@SuppressWarnings("unchecked") // inherits getWorkspace, which implements Rectangle's raw generic <W extends Workspace> W getWorkspace() (original BNS design)
public class WorkspaceTabula extends Workspace<WorkspaceTabula>
{
    public static final String ID_VIEWPORT = "tabula_viewport";

    private EditorSession session;
    private final List<Consumer<EditorSession>> sessionListeners = new ArrayList<>();
    private final WindowGeneric<WorkspaceTabula, ViewViewport> viewportWindow;
    private final WindowGeneric<WorkspaceTabula, ViewToolbar> toolbarWindow;
    private final WindowModelTree modelTreeWindow;
    private final WindowTexture textureWindow;
    private final WindowPartInfo partInfoWindow;
    private final WindowBoxInfo boxInfoWindow;
    /** The viewport while a mouse button that was pressed on it is held. */
    @Nullable
    private ElementViewport<?> captured;
    private boolean viewportInit;

    @SuppressWarnings("this-escape") // BNS builds child windows in the constructor (original design)
    public WorkspaceTabula(@Nullable Screen lastScreen, EditorSession session)
    {
        super(lastScreen, Component.translatable("tabula.gui.title"));
        this.session = session;
        viewportWindow = WindowGeneric.create(this, ViewViewport::new);
        //The viewport is not in the window list: it is the workspace background (as in 1.16, which drew the model
        //behind the windows), drawn in extractBackground and given mouse input only where no window is.
        toolbarWindow = WindowGeneric.create(this, ViewToolbar::new);
        addToDock(toolbarWindow, Constraint.Property.Type.TOP);
        modelTreeWindow = new WindowModelTree(this);
        addToDock(modelTreeWindow, Constraint.Property.Type.LEFT);
        textureWindow = new WindowTexture(this);
        addToDocked(modelTreeWindow, textureWindow);
        partInfoWindow = new WindowPartInfo(this);
        addToDock(partInfoWindow, Constraint.Property.Type.RIGHT);
        boxInfoWindow = new WindowBoxInfo(this);
        addToDocked(partInfoWindow, boxInfoWindow);
    }

    public EditorSession session()
    {
        return session;
    }

    /** Switches to another project (after open/new). Panels listening through {@link #addSessionListener} rebind. */
    public void setSession(EditorSession next)
    {
        session = next;
        viewport().camera.reset();
        for(Consumer<EditorSession> listener : sessionListeners)
        {
            listener.accept(next);
        }
    }

    public void addSessionListener(Consumer<EditorSession> listener)
    {
        sessionListeners.add(listener);
    }

    public ElementViewport<?> viewport()
    {
        return viewportWindow.getCurrentView().viewport;
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    protected void init()
    {
        if(!viewportInit)
        {
            viewportInit = true;
            viewportWindow.init();
        }
        super.init();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.nextStratum();
        viewportWindow.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    /** True when (x, y) is on the viewport and no window covers it. */
    public boolean isOverViewport(double x, double y)
    {
        return viewport().isMouseOver(x, y);
    }

    /** The viewport window is not in the window list; it is obstructed wherever any listed window is. */
    @Override
    public boolean isObstructed(Window<WorkspaceTabula, ?> window, double mouseX, double mouseY)
    {
        if(window == viewportWindow)
        {
            for(Window<WorkspaceTabula, ?> other : children())
            {
                if(Fragment.isMouseBetween(mouseX, other.getLeft(), other.getLeft() + other.width) && Fragment.isMouseBetween(mouseY, other.getTop(), other.getTop() + other.height))
                {
                    return true;
                }
            }
            return false;
        }
        return super.isObstructed(window, mouseX, mouseY);
    }

    /** The viewport fills the whole screen behind the docked panels. */
    @Override
    public void resize(int width, int height)
    {
        super.resize(width, height);
        viewportWindow.pos(0, 0);
        viewportWindow.size(width, height);
        viewportWindow.resize(minecraft, width, height);
    }

    // ---- input -------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        ElementViewport<?> viewport = viewport();
        if(isOverViewport(event.x(), event.y()))
        {
            setFocused(null); //leave any text field, so its edit is committed and keys go to the shortcuts
            captured = viewport;
            viewport.press(event);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double distX, double distY)
    {
        if(captured != null)
        {
            captured.dragged(event, distX, distY);
            return true;
        }
        return super.mouseDragged(event, distX, distY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if(captured != null)
        {
            captured.released(event);
            captured = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(isOverViewport(mouseX, mouseY))
        {
            viewport().scrolled(mouseX, mouseY, scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(super.keyPressed(event)) //a focused element (text field) or Escape had it
        {
            return true;
        }
        if(hasModalWindow())
        {
            return false;
        }
        boolean ctrl = event.hasControlDownWithQuirk() || shortcutModifierDown();
        boolean shift = event.hasShiftDown() || minecraft.hasShiftDown();
        int key = event.shortcutKey();
        if(ctrl && (key == 'z' || key == 'Z'))
        {
            if(shift)
            {
                session.redo();
            }
            else
            {
                session.undo();
            }
            return true;
        }
        if(ctrl && (key == 'y' || key == 'Y'))
        {
            session.redo();
            return true;
        }
        if(ctrl && (key == 's' || key == 'S'))
        {
            if(shift)
            {
                onSaveAs();
            }
            else
            {
                onSave();
            }
            return true;
        }
        if(ctrl && (key == 'd' || key == 'D'))
        {
            session.duplicateSelected();
            return true;
        }
        if(event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE)
        {
            session.deleteSelected();
            return true;
        }
        if(event.key() == InputConstants.KEY_HOME)
        {
            viewport().camera.reset();
            return true;
        }
        return false;
    }

    /**
     * The platform's edit-shortcut key (Cmd on macOS, Ctrl elsewhere) held right now. The key event's modifiers say the
     * same for real keyboards; this also covers input that arrives without modifier bits (Fabric's gametest input).
     */
    private static boolean shortcutModifierDown()
    {
        return InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY
                ? InputConstants.isKeyDown(InputConstants.KEY_LGUI) || InputConstants.isKeyDown(InputConstants.KEY_RGUI)
                : InputConstants.isKeyDown(InputConstants.KEY_LCONTROL) || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
    }

    @Override
    public void onClose()
    {
        Window<WorkspaceTabula, ?> modal = topModalWindow();
        if(modal != null)
        {
            closeModalWindow(modal);
            return;
        }
        if(session.isDirty())
        {
            promptUnsavedChanges(this::forceClose);
            return;
        }
        forceClose();
    }

    public void forceClose()
    {
        viewport().close();
        super.onClose();
    }

    @Nullable
    public Window<WorkspaceTabula, ?> topModalWindow()
    {
        for(Window<WorkspaceTabula, ?> window : windows)
        {
            if(!(window instanceof WindowDock) && !(window instanceof WindowGreyout))
            {
                return window;
            }
        }
        return null;
    }

    public boolean hasModalWindow()
    {
        return topModalWindow() != null;
    }

    public void closeModalWindow(Window<WorkspaceTabula, ?> modal)
    {
        removeWindow(modal);
        for(int i = windows.size() - 1; i >= 0; i--)
        {
            Window<WorkspaceTabula, ?> w = windows.get(i);
            if(w instanceof WindowGreyout<?> greyout && greyout.attachedWindow == modal)
            {
                removeWindow(w);
            }
        }
        setFocused(null);
    }

    public void confirmDiscardThen(Runnable action)
    {
        session.endMerge();
        if(!session.isDirty())
        {
            action.run();
            return;
        }
        promptUnsavedChanges(action);
    }

    private void promptUnsavedChanges(Runnable afterSaveOrDiscard)
    {
        ViewYesNoCancel.popup(this, 270, 124, "tabula.gui.popup.unsavedTitle", I18n.get("tabula.gui.popup.unsavedBody"),
                w -> w.saveCurrentOrPrompt(afterSaveOrDiscard),
                w -> afterSaveOrDiscard.run(),
                null);
    }

    public void onNewProject()
    {
        confirmDiscardThen(() -> WindowProjectProps.open(this, false));
    }

    public void onEditProject()
    {
        session.endMerge();
        WindowProjectProps.open(this, true);
    }

    public void onOpenProject()
    {
        confirmDiscardThen(() -> WindowFileBrowser.open(
                this,
                "tabula.gui.window.openProject",
                TabulaPaths.projectsDir(),
                ".tbl",
                "tabula/projects/",
                "tabula.gui.button.open",
                null,
                false,
                (file, flag) -> openProjectFile(file)
        ));
    }

    public void openProjectFile(Path file)
    {
        try
        {
            EditorSession loaded = EditorSession.open(file);
            setSession(loaded);
        }
        catch(IOException e)
        {
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
            ViewPopup.popup(this, 280, 130, "tabula.gui.popup.openFailed", null, msg);
        }
    }

    public void onSave()
    {
        saveCurrentOrPrompt(null);
    }

    public void saveCurrentOrPrompt(@Nullable Runnable afterSave)
    {
        session.endMerge();
        Path currentFile = session.file();
        if(currentFile != null)
        {
            saveToPath(currentFile, afterSave);
        }
        else
        {
            promptSaveAs(afterSave);
        }
    }

    public void onSaveAs()
    {
        session.endMerge();
        promptSaveAs(null);
    }

    private void promptSaveAs(@Nullable Runnable afterSave)
    {
        Path existing = session.file();
        String suggested = existing != null
                ? TabulaPaths.stripExtension(existing.getFileName().toString(), ".tbl")
                : TabulaPaths.sanitizeSuggestedName(session.project().name(), "model");
        WindowNamePrompt.open(
                this,
                "tabula.gui.window.saveAs",
                "tabula.gui.prompt.saveAs",
                suggested,
                "tabula.gui.button.save",
                rawName -> {
                    Path target = TabulaPaths.projectsDir().resolve(TabulaPaths.ensureExtension(rawName, ".tbl"));
                    if(Files.exists(target))
                    {
                        ViewConfirmation.popup(this, 270, 124, "tabula.gui.popup.overwriteTitle",
                                I18n.get("tabula.gui.popup.overwriteBody", target.getFileName().toString()),
                                w -> w.saveToPath(target, afterSave),
                                null);
                    }
                    else
                    {
                        saveToPath(target, afterSave);
                    }
                }
        );
    }

    private void saveToPath(Path target, @Nullable Runnable afterSave)
    {
        try
        {
            Files.createDirectories(target.getParent());
            session.save(target);
            if(afterSave != null)
            {
                afterSave.run();
            }
        }
        catch(IOException e)
        {
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
            ViewPopup.popup(this, 280, 130, "tabula.gui.popup.saveFailed", null, msg);
        }
    }

    public void onNewHat()
    {
        confirmDiscardThen(this::loadHatTemplate);
    }

    private void loadHatTemplate()
    {
        try(InputStream in = WorkspaceTabula.class.getResourceAsStream("/tabula_port/HatTemplate.tbl"))
        {
            if(in == null)
            {
                ViewPopup.popup(this, 270, 124, "tabula.gui.popup.error", null,
                        I18n.get("tabula.gui.error.hatTemplateMissing"));
                return;
            }
            TblReadResult result = TblReader.read(in, "HatTemplate.tbl");
            if(result instanceof TblReadResult.Ok ok)
            {
                setSession(new EditorSession(ok.project(), null));
            }
            else
            {
                String reason = ((TblReadResult.Failed)result).reason();
                ViewPopup.popup(this, 280, 130, "tabula.gui.popup.openFailed", null, reason);
            }
        }
        catch(IOException e)
        {
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
            ViewPopup.popup(this, 280, 130, "tabula.gui.popup.openFailed", null, msg);
        }
    }

    public void onExportToHats()
    {
        session.endMerge();
        Path existing = session.file();
        String suggested = existing != null
                ? TabulaPaths.stripExtension(existing.getFileName().toString(), ".tbl")
                : TabulaPaths.sanitizeSuggestedName(session.project().name(), "hat");
        WindowNamePrompt.open(
                this,
                "tabula.gui.window.exportHats",
                "tabula.gui.prompt.exportHats",
                suggested,
                "tabula.gui.button.export",
                rawName -> {
                    String hatName = TabulaPaths.stripExtension(rawName.trim(), ".tbl");
                    if(!TabulaPaths.isValidFileName(hatName))
                    {
                        ViewPopup.popup(this, 260, 120, "tabula.gui.popup.error", null,
                                I18n.get("tabula.gui.error.invalidFilename"));
                        return;
                    }
                    Path target = TabulaPaths.hatsDir().resolve(hatName + ".tbl");
                    if(Files.exists(target))
                    {
                        ViewConfirmation.popup(this, 270, 124, "tabula.gui.popup.overwriteTitle",
                                I18n.get("tabula.gui.popup.overwriteBody", target.getFileName().toString()),
                                w -> w.exportHatToPath(target),
                                null);
                    }
                    else
                    {
                        exportHatToPath(target);
                    }
                }
        );
    }

    private void exportHatToPath(Path target)
    {
        try
        {
            Files.createDirectories(target.getParent());
            Path temp = target.resolveSibling(target.getFileName() + ".tmp");
            TblWriter.write(session.project(), temp);
            try
            {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch(AtomicMoveNotSupportedException e)
            {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            for(Runnable listener : FabricLoader.getInstance().getEntrypoints("tabula_port:hats_exported", Runnable.class))
            {
                listener.run();
            }
            ViewPopup.popup(this, 270, 124, "tabula.gui.popup.exportedTitle", null,
                    I18n.get("tabula.gui.popup.exportedBody", target.getFileName().toString()));
        }
        catch(IOException e)
        {
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getSimpleName();
            ViewPopup.popup(this, 280, 130, "tabula.gui.popup.exportFailed", null, msg);
        }
    }

    // ---- views -------------------------------------------------------------------------------------------------------

    public static class ViewViewport extends View<WindowGeneric<WorkspaceTabula, ViewViewport>>
    {
        public final ElementViewport<ViewViewport> viewport;

        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewViewport(@NotNull WindowGeneric<WorkspaceTabula, ViewViewport> parent)
        {
            super(parent, "tabula.gui.window.viewport");
            WorkspaceTabula workspace = parent.parent;
            viewport = new ElementViewport<>(this, workspace::session);
            viewport.setId(ID_VIEWPORT);
            viewport.setConstraint(Constraint.matchParent(viewport, this, 0));
            elements.add(viewport);
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.disableDocking();
            window.disableDrag();
            window.disableBringToFront();
            window.disableTitle();
            window.setBorderSize(() -> 0);
            this.constraint = Constraint.matchParent(this, window, 0);
        }
    }

    public static class ViewToolbar extends View<WindowGeneric<WorkspaceTabula, ViewToolbar>>
    {
        public static final String ID_NEW = "tabula_new";
        public static final String ID_NEW_HAT = "tabula_new_hat";
        public static final String ID_OPEN = "tabula_open";
        public static final String ID_SAVE = "tabula_save";
        public static final String ID_SAVE_AS = "tabula_save_as";
        public static final String ID_EDIT_PROJECT = "tabula_edit_project";
        public static final String ID_EXPORT_HATS = "tabula_export_hats";

        public static final String ID_ADD_PART = "tabula_add_part";
        public static final String ID_ADD_BOX = "tabula_add_box";
        public static final String ID_DUPLICATE = "tabula_duplicate";
        public static final String ID_DELETE = "tabula_delete";
        public static final String ID_UNDO = "tabula_undo";
        public static final String ID_REDO = "tabula_redo";
        public static final String ID_GHOST = "tabula_ghost";

        @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
        public ViewToolbar(@NotNull WindowGeneric<WorkspaceTabula, ViewToolbar> parent)
        {
            super(parent, "tabula.gui.window.toolbar");
            WorkspaceTabula workspace = parent.parent;

            // Row 1: File / Project / Export actions
            ElementButton row1 = null;
            row1 = button(row1, 2, 36, ID_NEW, "tabula.gui.button.new", workspace::onNewProject);
            row1 = button(row1, 2, 52, ID_NEW_HAT, "tabula.gui.button.newHat", workspace::onNewHat);
            row1 = button(row1, 2, 40, ID_OPEN, "tabula.gui.button.open", workspace::onOpenProject);
            row1 = button(row1, 2, 40, ID_SAVE, "tabula.gui.button.save", workspace::onSave);
            row1 = button(row1, 2, 52, ID_SAVE_AS, "tabula.gui.button.saveAs", workspace::onSaveAs);
            row1 = button(row1, 2, 52, ID_EDIT_PROJECT, "tabula.gui.button.project", workspace::onEditProject);
            button(row1, 2, 74, ID_EXPORT_HATS, "tabula.gui.button.exportHats", workspace::onExportToHats);

            // Row 2: Model edit & viewport actions
            ElementButton row2 = null;
            row2 = button(row2, 18, 56, ID_ADD_PART, "tabula.gui.button.addPart", () -> workspace.session().addPart());
            row2 = button(row2, 18, 52, ID_ADD_BOX, "tabula.gui.button.addBox", () -> workspace.session().addBox());
            row2 = button(row2, 18, 60, ID_DUPLICATE, "tabula.gui.button.duplicate", () -> workspace.session().duplicateSelected());
            row2 = button(row2, 18, 46, ID_DELETE, "tabula.gui.button.delete", () -> workspace.session().deleteSelected());
            row2 = button(row2, 18, 40, ID_UNDO, "tabula.gui.button.undo", () -> workspace.session().undo());
            row2 = button(row2, 18, 40, ID_REDO, "tabula.gui.button.redo", () -> workspace.session().redo());
            button(row2, 18, 44, ID_GHOST, "tabula.gui.button.ghost", () -> workspace.viewport().showGhost = !workspace.viewport().showGhost);
        }

        private ElementButton button(@Nullable ElementButton after, int top, int width, String id, String key, Runnable action)
        {
            ElementButton button = new ElementButton(this, key, (btn, mouseX, mouseY) -> action.run());
            button.setId(id);
            button.setSize(width, 14);
            Constraint constraint = new Constraint(button).top(this, Constraint.Property.Type.TOP, top);
            constraint = after == null ? constraint.left(this, Constraint.Property.Type.LEFT, 2) : constraint.left(after, Constraint.Property.Type.RIGHT, 2);
            button.setConstraint(constraint);
            elements.add(button);
            return button;
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.size(420, 36);
            window.disableTitle();
            window.setBorderSize(() -> 1);
            window.disableUndocking();
            window.disableDrag();
            window.disableBringToFront();
            this.constraint = Constraint.matchParent(this, window, 1);
        }
    }
}
