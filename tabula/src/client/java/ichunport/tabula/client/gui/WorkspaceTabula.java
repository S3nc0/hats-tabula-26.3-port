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
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.window.WindowBoxInfo;
import ichunport.tabula.client.gui.window.WindowModelTree;
import ichunport.tabula.client.gui.window.WindowPartInfo;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.WindowGeneric;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
        viewport().close();
        super.onClose();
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
        }
    }

    public static class ViewToolbar extends View<WindowGeneric<WorkspaceTabula, ViewToolbar>>
    {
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
            ElementButton last = null;
            last = button(last, ID_ADD_PART, "tabula.gui.button.addPart", () -> workspace.session().addPart());
            last = button(last, ID_ADD_BOX, "tabula.gui.button.addBox", () -> workspace.session().addBox());
            last = button(last, ID_DUPLICATE, "tabula.gui.button.duplicate", () -> workspace.session().duplicateSelected());
            last = button(last, ID_DELETE, "tabula.gui.button.delete", () -> workspace.session().deleteSelected());
            last = button(last, ID_UNDO, "tabula.gui.button.undo", () -> workspace.session().undo());
            last = button(last, ID_REDO, "tabula.gui.button.redo", () -> workspace.session().redo());
            button(last, ID_GHOST, "tabula.gui.button.ghost", () -> workspace.viewport().showGhost = !workspace.viewport().showGhost);
        }

        private ElementButton button(@Nullable ElementButton after, String id, String key, Runnable action)
        {
            ElementButton button = new ElementButton(this, key, (btn, mouseX, mouseY) -> action.run());
            button.setId(id);
            button.setSize(60, 16);
            Constraint constraint = new Constraint(button).top(this, Constraint.Property.Type.TOP, 2);
            constraint = after == null ? constraint.left(this, Constraint.Property.Type.LEFT, 2) : constraint.left(after, Constraint.Property.Type.RIGHT, 2);
            button.setConstraint(constraint);
            elements.add(button);
            return button;
        }

        @Override
        public void setWindowGenericProperties(WindowGeneric<?, ?> window)
        {
            window.size(400, 32);
            window.disableUndocking();
            window.disableDrag();
            window.disableBringToFront();
        }
    }
}
