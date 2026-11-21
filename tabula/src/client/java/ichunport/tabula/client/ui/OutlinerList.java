/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Virtualised outliner tree for Tabula parts and boxes: indentation, expand/collapse chevrons,
 * visibility & lock icon buttons, double-click/F2 inline rename, and drag-to-reparent.
 */
package ichunport.tabula.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.VirtualGrid;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

public final class OutlinerList extends VirtualGrid<OutlinerNode>
{
    public static final int ROW_H = 16;
    private static final int ICON_SIZE = 12;

    public interface Callbacks
    {
        void onSelect(String id);

        void onToggleExpand(String partId);

        void onToggleVisibility(String partId);

        void onToggleLock(String id);

        void onRename(String id);

        void onDropOnNode(String draggedId, String targetId);

        void onDropToRoot(String draggedId);
    }

    private static final class ProxyRenderer implements CellRenderer<OutlinerNode>
    {
        @Nullable
        CellRenderer<OutlinerNode> delegate;

        @Override
        public void draw(GuiGraphicsExtractor g, OutlinerNode item, int index, int x, int y, int w, int h,
                boolean hovered, boolean selected, int mouseX, int mouseY)
        {
            if(delegate != null)
            {
                delegate.draw(g, item, index, x, y, w, h, hovered, selected, mouseX, mouseY);
            }
        }
    }

    private final Callbacks callbacks;
    private final ProxyRenderer proxy;
    private boolean suppressSelect;
    private @Nullable String dragCandidateId;
    private boolean dragActive;
    private double dragStartX;
    private double dragStartY;
    private int dragMouseX;
    private int dragMouseY;
    private @Nullable String lastClickId;
    private long lastClickTimeMs;

    private OutlinerList(int x, int y, int w, int h, Component name, Callbacks callbacks, ProxyRenderer proxy)
    {
        super(x, y, w, h, name, 0, ROW_H, 0, true, proxy,
                node -> Component.literal(node.name().isEmpty() ? fallbackLabel(node) : node.name()));
        this.callbacks = callbacks;
        this.proxy = proxy;
    }

    public static OutlinerList create(int x, int y, int w, int h, Component name, Callbacks callbacks)
    {
        ProxyRenderer proxy = new ProxyRenderer();
        OutlinerList list = new OutlinerList(x, y, w, h, name, callbacks, proxy);
        list.bind();
        return list;
    }

    private void bind()
    {
        proxy.delegate = this::drawRow;
        onSelect((idx, item) -> {
            if(!suppressSelect)
            {
                callbacks.onSelect(item.id());
            }
        });
        onActivate((idx, item) -> {
            if(item.isPart() && item.hasChildren())
            {
                callbacks.onToggleExpand(item.id());
            }
            else
            {
                callbacks.onRename(item.id());
            }
        });
    }

    public void setNodes(List<OutlinerNode> nodes, @Nullable String selectedId)
    {
        suppressSelect = true;
        try
        {
            // Clear selection first when null, or before updating so VirtualGrid keeps indices in sync cleanly.
            float savedScroll = scrollAmount();
            setItems(List.of());
            setItems(nodes);
            if(selectedId != null)
            {
                int idx = indexOf(selectedId);
                if(idx >= 0)
                {
                    select(idx);
                }
            }
            if(savedScroll > 0F && savedScroll <= maxScroll())
            {
                scrollTo(savedScroll);
            }
        }
        finally
        {
            suppressSelect = false;
        }
    }

    public void selectById(@Nullable String id)
    {
        suppressSelect = true;
        try
        {
            if(id == null)
            {
                List<OutlinerNode> copy = items();
                float savedScroll = scrollAmount();
                setItems(List.of());
                setItems(copy);
                if(savedScroll > 0F && savedScroll <= maxScroll())
                {
                    scrollTo(savedScroll);
                }
                return;
            }
            int idx = indexOf(id);
            if(idx >= 0)
            {
                select(idx);
            }
        }
        finally
        {
            suppressSelect = false;
        }
    }

    public int indexOf(String id)
    {
        List<OutlinerNode> list = items();
        for(int i = 0; i < list.size(); i++)
        {
            if(Objects.equals(list.get(i).id(), id))
            {
                return i;
            }
        }
        return -1;
    }

    public int @Nullable [] rowBounds(String id)
    {
        int idx = indexOf(id);
        if(idx < 0)
        {
            return null;
        }
        int cw = getWidth() - SCROLLBAR_W - 2;
        int cy = getY() + Math.round(idx * ROW_H - scrollAmount());
        return new int[] { getX(), cy, cw, ROW_H };
    }

    public int @Nullable [] eyeBounds(String id)
    {
        int idx = indexOf(id);
        if(idx < 0 || !items().get(idx).isPart())
        {
            return null;
        }
        int[] row = rowBounds(id);
        if(row == null)
        {
            return null;
        }
        int x = row[0] + row[2] - ICON_SIZE * 2 - 2;
        int y = row[1] + (ROW_H - ICON_SIZE) / 2;
        return new int[] { x, y, ICON_SIZE, ICON_SIZE };
    }

    public int @Nullable [] lockBounds(String id)
    {
        int[] row = rowBounds(id);
        if(row == null)
        {
            return null;
        }
        int x = row[0] + row[2] - ICON_SIZE - 1;
        int y = row[1] + (ROW_H - ICON_SIZE) / 2;
        return new int[] { x, y, ICON_SIZE, ICON_SIZE };
    }

    public int @Nullable [] chevronBounds(String id)
    {
        int idx = indexOf(id);
        if(idx < 0)
        {
            return null;
        }
        OutlinerNode node = items().get(idx);
        int[] row = rowBounds(id);
        if(row == null)
        {
            return null;
        }
        int indent = 3 + node.depth() * 8;
        return new int[] { row[0] + indent, row[1] + (ROW_H - ICON_SIZE) / 2, 10, ICON_SIZE };
    }

    public int labelStartOffset(OutlinerNode node)
    {
        int indent = 3 + node.depth() * 8;
        return node.isPart() ? indent + 11 : indent + 6;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        dragCandidateId = null;
        dragActive = false;
        if(maxScroll() > 0 && event.x() >= getRight() - SCROLLBAR_W - 2)
        {
            super.onClick(event, doubleClick);
            return;
        }
        int i = indexAt(event.x(), event.y());
        if(i < 0)
        {
            return;
        }
        OutlinerNode node = items().get(i);
        double mx = event.x();
        double my = event.y();

        int[] lockBox = lockBounds(node.id());
        if(hit(lockBox, mx, my))
        {
            callbacks.onToggleLock(node.id());
            return;
        }
        if(node.isPart())
        {
            int[] eyeBox = eyeBounds(node.id());
            if(hit(eyeBox, mx, my))
            {
                callbacks.onToggleVisibility(node.id());
                return;
            }
            if(node.hasChildren())
            {
                int[] chevBox = chevronBounds(node.id());
                if(hit(chevBox, mx, my))
                {
                    select(i);
                    callbacks.onToggleExpand(node.id());
                    return;
                }
            }
        }

        select(i);
        long now = System.currentTimeMillis();
        boolean isDouble = Objects.equals(lastClickId, node.id()) && (now - lastClickTimeMs) <= 450L;
        if(isDouble)
        {
            lastClickId = null;
            lastClickTimeMs = 0L;
            callbacks.onRename(node.id());
        }
        else
        {
            lastClickId = node.id();
            lastClickTimeMs = now;
            dragCandidateId = node.id();
            dragStartX = mx;
            dragStartY = my;
            dragMouseX = (int)mx;
            dragMouseY = (int)my;
        }
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy)
    {
        if(dragCandidateId != null)
        {
            dragMouseX = (int)event.x();
            dragMouseY = (int)event.y();
            if(!dragActive && (Math.abs(event.x() - dragStartX) >= 3D || Math.abs(event.y() - dragStartY) >= 3D))
            {
                dragActive = true;
            }
            return;
        }
        super.onDrag(event, dx, dy);
    }

    @Override
    public void onRelease(MouseButtonEvent event)
    {
        if(dragActive && dragCandidateId != null)
        {
            String dragged = dragCandidateId;
            if(isMouseOver(event.x(), event.y()))
            {
                int targetIdx = indexAt(event.x(), event.y());
                if(targetIdx >= 0)
                {
                    callbacks.onDropOnNode(dragged, items().get(targetIdx).id());
                }
                else
                {
                    callbacks.onDropToRoot(dragged);
                }
            }
        }
        dragCandidateId = null;
        dragActive = false;
        super.onRelease(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        OutlinerNode sel = selectedItem();
        if(sel != null)
        {
            if(event.key() == InputConstants.KEY_F2)
            {
                callbacks.onRename(sel.id());
                return true;
            }
            if(event.isLeft())
            {
                if(sel.isPart() && sel.hasChildren() && sel.expanded())
                {
                    callbacks.onToggleExpand(sel.id());
                    return true;
                }
                if(sel.parentPartId() != null)
                {
                    int parentIdx = indexOf(sel.parentPartId());
                    if(parentIdx >= 0)
                    {
                        select(parentIdx);
                        return true;
                    }
                }
            }
            if(event.isRight() && sel.isPart() && sel.hasChildren() && !sel.expanded())
            {
                callbacks.onToggleExpand(sel.id());
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractWidgetRenderState(g, mouseX, mouseY, a);
        if(dragActive && dragCandidateId != null && isMouseOver(dragMouseX, dragMouseY))
        {
            UiTokens t = UiTheme.tokens();
            int targetIdx = indexAt(dragMouseX, dragMouseY);
            if(targetIdx < 0)
            {
                int listBottomY = getY() + Math.min(getHeight(), Math.round(contentHeight() - scrollAmount()));
                int lineY = Math.max(getY() + 1, Math.min(getBottom() - 2, listBottomY));
                g.fill(getX() + 4, lineY, getRight() - SCROLLBAR_W - 4, lineY + 2, t.accent());
            }
            int idx = indexOf(dragCandidateId);
            if(idx >= 0)
            {
                String title = items().get(idx).name();
                if(title.isEmpty())
                {
                    title = fallbackLabel(items().get(idx));
                }
                int badgeW = Math.min(getWidth() - 8, UiDraw.font().width(title) + 8);
                int bx = Math.max(getX(), Math.min(dragMouseX + 8, getRight() - badgeW));
                int by = Math.max(getY(), Math.min(dragMouseY - 6, getBottom() - 14));
                UiDraw.box(g, bx, by, badgeW, 13, UiTokens.RADIUS_CONTROL, ARGB.color(220, t.surfaceRaised() & 0xFFFFFF), t.accent());
                UiDraw.label(g, Component.literal(title), bx + 4, by + 2, badgeW - 8, t.textPrimary(), -1, -1);
            }
        }
    }

    private void drawRow(GuiGraphicsExtractor g, OutlinerNode node, int index, int cx, int cy, int cw, int ch,
            boolean hovered, boolean selected, int mouseX, int mouseY)
    {
        UiTokens t = UiTheme.tokens();
        boolean dropTarget = dragActive && hovered && !Objects.equals(dragCandidateId, node.id());

        int rowText = UiDraw.listRow(g, cx, cy, cw, ch, hovered, selected);
        if(dropTarget)
        {
            g.outline(cx, cy, cw, ch, t.accent());
        }

        int indent = 3 + node.depth() * 8;
        if(node.isPart() && node.hasChildren())
        {
            UiIcon chev = node.expanded() ? UiIcon.CHEVRON_DOWN : UiIcon.CHEVRON_RIGHT;
            chev.draw(g, cx + indent + 1, cy + (ch - 8) / 2, 8, 8, selected ? Cobble.FMT_GRAY : t.textSecondary());
        }

        int labelX = cx + labelStartOffset(node);
        int rightIconsW = node.isPart() ? ICON_SIZE * 2 + 4 : ICON_SIZE + 3;
        int labelW = Math.max(8, cw - (labelX - cx) - rightIconsW);
        String display = node.name().isEmpty() ? fallbackLabel(node) : node.name();
        int textColor = node.visible() ? rowText : (selected ? Cobble.FMT_GRAY : t.textMuted());
        UiDraw.label(g, Component.literal(display), labelX, cy + (ch - 8) / 2, labelW, textColor, mouseX, mouseY);

        if(node.isPart())
        {
            int ex = cx + cw - ICON_SIZE * 2 - 2;
            int ey = cy + (ch - ICON_SIZE) / 2;
            boolean eyeHover = mouseX >= ex && mouseX < ex + ICON_SIZE && mouseY >= ey && mouseY < ey + ICON_SIZE;
            if(eyeHover)
            {
                UiDraw.rect(g, ex, ey, ICON_SIZE, ICON_SIZE, UiTokens.RADIUS_CONTROL, t.surfaceHover());
                g.setTooltipForNextFrame(UiDraw.font(), Component.translatable("tabula.editor.outliner.visibility"), mouseX, mouseY);
            }
            int eyeColor = node.selfVisible() ? (selected ? Cobble.FMT_WHITE : t.textPrimary()) : (selected ? Cobble.FMT_DARK_GRAY : t.textMuted());
            UiIcon.EYE.draw(g, ex + 2, ey + 2, 8, 8, eyeColor);
        }

        int lx = cx + cw - ICON_SIZE - 1;
        int ly = cy + (ch - ICON_SIZE) / 2;
        boolean lockHover = mouseX >= lx && mouseX < lx + ICON_SIZE && mouseY >= ly && mouseY < ly + ICON_SIZE;
        if(lockHover || node.locked())
        {
            UiDraw.rect(g, lx, ly, ICON_SIZE, ICON_SIZE, UiTokens.RADIUS_CONTROL, lockHover ? t.surfaceHover() : t.surfaceRaised());
        }
        if(lockHover)
        {
            g.setTooltipForNextFrame(UiDraw.font(), Component.translatable("tabula.editor.outliner.lock"), mouseX, mouseY);
        }
        int lockColor = node.locked() ? t.accent() : (selected ? Cobble.FMT_GRAY : hovered ? t.textSecondary() : t.textMuted());
        UiIcon.LOCK.draw(g, lx + 2, ly + 2, 8, 8, lockColor);
    }

    private static boolean hit(int @Nullable [] box, double mx, double my)
    {
        return box != null && mx >= box[0] && mx < box[0] + box[2] && my >= box[1] && my < box[1] + box[3];
    }

    private static String fallbackLabel(OutlinerNode node)
    {
        return node.isPart() ? "(part)" : "(box)";
    }
}
