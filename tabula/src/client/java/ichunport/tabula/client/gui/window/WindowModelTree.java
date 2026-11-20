/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Docked part-and-box hierarchy panel (TAB-03). Mirrors 1.16 WindowModelTree: every part and box is listed
 * with indentation, clicks select through EditorSession, per-part visibility toggles showModel, and drag-and-drop
 * (plus the Root button) reparents parts and moves boxes through ProjectEdits.
 */
package ichunport.tabula.client.gui.window;

import ichunport.ichunutil.client.gui.bns.Theme;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.Window;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementButton;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextWrapper;
import ichunport.tabula.client.editor.EditorSession;
import ichunport.tabula.client.gui.WorkspaceTabula;
import ichunport.tabula.format.TblBox;
import ichunport.tabula.format.TblPart;
import ichunport.tabula.format.TblProject;
import ichunport.tabula.format.edit.ProjectEdits;
import net.minecraft.client.resources.language.I18n;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@SuppressWarnings("unchecked")
public class WindowModelTree extends Window<WorkspaceTabula, WindowModelTree.ViewModelTree>
{
    public static final String ID_WINDOW = "tabula_window_tree";
    public static final String ID_LIST = "tabula_tree_list";
    public static final String ID_BTN_ADD_PART = "tabula_tree_add_part";
    public static final String ID_BTN_ADD_BOX = "tabula_tree_add_box";
    public static final String ID_BTN_DELETE = "tabula_tree_delete";
    public static final String ID_BTN_ROOT = "tabula_tree_root";

    public record Node(String id, boolean isPart, int depth, boolean visible, String name) {}

    @SuppressWarnings("this-escape")
    public WindowModelTree(@NotNull WorkspaceTabula parent)
    {
        super(parent);
        setId(ID_WINDOW);
        setView(new ViewModelTree(this));
        size(116, 114);
        disableUndocking();
        disableDrag();
    }

    public static String itemId(String elementId)
    {
        return "tabula_tree_item_" + elementId;
    }

    public static String visibilityId(String partId)
    {
        return "tabula_tree_vis_" + partId;
    }

    public static class ViewModelTree extends View<WindowModelTree>
    {
        public final ElementList<ViewModelTree, Node> list;
        private EditorSession session;
        private final Runnable sessionListener = this::syncFromSession;
        private List<Node> lastNodes = List.of();
        private boolean suppressSelection;

        @SuppressWarnings("this-escape")
        public ViewModelTree(@NotNull WindowModelTree parent)
        {
            super(parent, "tabula.gui.window.modelTree");
            WorkspaceTabula workspace = parent.parent;
            this.session = workspace.session();

            int buttonRowHeight = 16;

            ElementScrollBar sv = new ElementScrollBar(this, ElementScrollBar.Orientation.VERTICAL, 0.6F);
            sv.setWidth(14);
            sv.setConstraint(new Constraint(sv)
                    .top(this, Constraint.Property.Type.TOP, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, buttonRowHeight + 2)
                    .right(this, Constraint.Property.Type.RIGHT, 1));
            elements.add(sv);

            list = new ElementList<>(this);
            list.setId(ID_LIST);
            list.setScrollVertical(sv);
            list.setDragHandler((dragged, target) -> handleDrag(dragged.getObject(), target.getObject()));
            list.setConstraint(new Constraint(list)
                    .top(this, Constraint.Property.Type.TOP, 1)
                    .left(this, Constraint.Property.Type.LEFT, 1)
                    .right(sv, Constraint.Property.Type.LEFT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, buttonRowHeight + 2));
            elements.add(list);

            ElementButton addPart = new ElementButton(this, "tabula.gui.tree.addPart", (b, mx, my) -> session.addPart());
            addPart.setTooltip(I18n.get("tabula.gui.button.addPart"));
            addPart.setId(ID_BTN_ADD_PART);
            addPart.setSize(22, 14);
            addPart.setConstraint(new Constraint(addPart)
                    .left(this, Constraint.Property.Type.LEFT, 1)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(addPart);

            ElementButton addBox = new ElementButton(this, "tabula.gui.tree.addBox", (b, mx, my) -> session.addBox());
            addBox.setTooltip(I18n.get("tabula.gui.button.addBox"));
            addBox.setId(ID_BTN_ADD_BOX);
            addBox.setSize(22, 14);
            addBox.setConstraint(new Constraint(addBox)
                    .left(addPart, Constraint.Property.Type.RIGHT, 2)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(addBox);

            ElementButton deleteBtn = new ElementButton(this, "tabula.gui.tree.delete", (b, mx, my) -> session.deleteSelected());
            deleteBtn.setTooltip(I18n.get("tabula.gui.button.delete"));
            deleteBtn.setId(ID_BTN_DELETE);
            deleteBtn.setSize(26, 14);
            deleteBtn.setConstraint(new Constraint(deleteBtn)
                    .left(addBox, Constraint.Property.Type.RIGHT, 2)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(deleteBtn);

            ElementButton rootBtn = new ElementButton(this, "tabula.gui.tree.root", (b, mx, my) -> unparentSelected());
            rootBtn.setTooltip(I18n.get("tabula.gui.tree.root.tooltip"));
            rootBtn.setId(ID_BTN_ROOT);
            rootBtn.setSize(26, 14);
            rootBtn.setConstraint(new Constraint(rootBtn)
                    .left(deleteBtn, Constraint.Property.Type.RIGHT, 2)
                    .bottom(this, Constraint.Property.Type.BOTTOM, 1));
            elements.add(rootBtn);

            session.addListener(sessionListener);
            workspace.addSessionListener(this::rebindSession);
            rebuildList(true);
        }

        @Override
        public void init()
        {
            super.init();
            syncSelectionOnly();
        }

        private void rebindSession(EditorSession next)
        {
            session.removeListener(sessionListener);
            session = next;
            session.addListener(sessionListener);
            rebuildList(true);
        }

        @Override
        public void onClose()
        {
            if(!parent.parent.isDocked(parent))
            {
                session.removeListener(sessionListener);
            }
            super.onClose();
        }

        private void syncFromSession()
        {
            List<Node> nodes = collectNodes(session.project());
            if(!nodes.equals(lastNodes))
            {
                rebuildList(false);
            }
            else
            {
                syncSelectionOnly();
            }
        }

        private void rebuildList(boolean forceResetScroll)
        {
            List<Node> nodes = collectNodes(session.project());
            lastNodes = nodes;

            list.setFocused(null);
            list.items.clear();
            list.hasInit = false;

            String selected = session.selected();
            for(Node node : nodes)
            {
                ElementList.Item<Node> item = list.addItem(node);
                item.setId(itemId(node.id()));
                item.staySelectedOnDefocus();
                item.selected = Objects.equals(selected, node.id());

                int indent = 2 + node.depth() * 7;
                String prefix = node.isPart() ? "+ " : "  ";
                String label = node.name().isEmpty() ? (node.isPart() ? "(part)" : "(box)") : node.name();
                ElementTextWrapper text = new ElementTextWrapper(item)
                {
                    @Override
                    public int getMinWidth()
                    {
                        return 4;
                    }
                };
                text.setNoWrap().setText(prefix + label);
                if(!node.visible())
                {
                    text.setColor(Theme.getAsHex(getTheme().fontDim));
                }
                int rightReserve = node.isPart() ? 15 : 2;
                text.setConstraint(new Constraint(text)
                        .left(item, Constraint.Property.Type.LEFT, indent)
                        .right(item, Constraint.Property.Type.RIGHT, rightReserve)
                        .top(item, Constraint.Property.Type.TOP, item.getBorderSize())
                        .bottom(null, Constraint.Property.Type.BOTTOM, 0));
                item.addElement(text);

                if(node.isPart())
                {
                    ElementButton vis = new ElementButton(item, node.visible() ? "tabula.gui.tree.shown" : "tabula.gui.tree.hidden", (btn, mx, my) -> toggleVisibility(node.id()));
                    vis.setTooltip(I18n.get("tabula.gui.tree.visibility.tooltip"));
                    vis.setId(visibilityId(node.id()));
                    vis.setSize(12, 12);
                    vis.setConstraint(new Constraint(vis)
                            .right(item, Constraint.Property.Type.RIGHT, item.getBorderSize() + 1)
                            .top(item, Constraint.Property.Type.TOP, item.getBorderSize() + 1));
                    item.addElement(vis);

                    item.setRightClickConsumer((mx, my, clicked) -> toggleVisibility(node.id()));
                }

                item.setSelectionHandler(clicked -> {
                    if(suppressSelection)
                    {
                        return;
                    }
                    if(clicked.selected)
                    {
                        session.select(clicked.getObject().id());
                    }
                });
            }

            if(forceResetScroll)
            {
                ElementScrollBar scroll = findVerticalScroll();
                if(scroll != null)
                {
                    scroll.setScrollProg(0F);
                }
            }
            if(getWorkspace().hasInit())
            {
                list.init();
                syncSelectionOnly();
            }
        }

        @Nullable
        private ElementScrollBar findVerticalScroll()
        {
            for(var e : elements)
            {
                if(e instanceof ElementScrollBar bar && bar.orientation == ElementScrollBar.Orientation.VERTICAL)
                {
                    return bar;
                }
            }
            return null;
        }

        private void syncSelectionOnly()
        {
            suppressSelection = true;
            try
            {
                String selected = session.selected();
                ElementList.Item<Node> matched = null;
                for(ElementList.Item<Node> item : list.items)
                {
                    boolean isSel = Objects.equals(selected, item.getObject().id());
                    item.selected = isSel;
                    if(isSel)
                    {
                        matched = item;
                    }
                }
                if(matched == null && list.getFocused() != null)
                {
                    list.setFocused(null);
                }
            }
            finally
            {
                suppressSelection = false;
            }
        }

        private void toggleVisibility(String partId)
        {
            session.edit("Toggle visibility", p -> ProjectEdits.updatePart(p, partId, part -> new TblPart(
                    part.notes(), part.texWidth(), part.texHeight(), part.matchProject(), part.texOffX(), part.texOffY(),
                    part.rotPX(), part.rotPY(), part.rotPZ(), part.rotAX(), part.rotAY(), part.rotAZ(),
                    part.mirror(), !part.showModel(), part.boxes(), part.children(), part.identifier(), part.name(), part.unknownFields())));
        }

        private void unparentSelected()
        {
            TblPart part = session.selectedPart().orElse(null);
            if(part == null)
            {
                return;
            }
            TblProject project = session.project();
            if(ProjectEdits.parentOf(project, part.identifier()).isPresent())
            {
                session.edit("Reparent part", p -> ProjectEdits.reparent(p, part.identifier(), null));
            }
        }

        private void handleDrag(Node dragged, Node target)
        {
            TblProject project = session.project();
            String targetPartId = target.isPart()
                    ? target.id()
                    : ProjectEdits.parentOf(project, target.id()).map(TblPart::identifier).orElse(null);
            if(targetPartId == null)
            {
                return;
            }
            if(dragged.isPart())
            {
                if(dragged.id().equals(targetPartId))
                {
                    return;
                }
                if(ProjectEdits.pathTo(project, targetPartId).stream().anyMatch(p -> p.identifier().equals(dragged.id())))
                {
                    return;
                }
                session.edit("Reparent part", p -> ProjectEdits.reparent(p, dragged.id(), targetPartId));
            }
            else
            {
                String currentParent = ProjectEdits.parentOf(project, dragged.id()).map(TblPart::identifier).orElse(null);
                if(targetPartId.equals(currentParent))
                {
                    return;
                }
                session.edit("Move box", p -> ProjectEdits.moveBox(p, dragged.id(), targetPartId));
            }
        }

        private static List<Node> collectNodes(TblProject project)
        {
            List<Node> out = new ArrayList<>();
            for(TblPart part : project.parts())
            {
                appendPart(part, 0, true, out);
            }
            return List.copyOf(out);
        }

        private static void appendPart(TblPart part, int depth, boolean parentVisible, List<Node> out)
        {
            boolean visible = parentVisible && part.showModel();
            out.add(new Node(part.identifier(), true, depth, part.showModel(), part.name()));
            for(TblBox box : part.boxes())
            {
                out.add(new Node(box.identifier(), false, depth + 1, visible, box.name()));
            }
            for(TblPart child : part.children())
            {
                appendPart(child, depth + 1, visible, out);
            }
        }
    }
}
