/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiAnim;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * A virtualised, scrollable grid of items (ADR-010 {@code Grid}; with one column it is the {@code ScrollList}). Items
 * are data, not widgets: each frame only the rows inside the viewport are drawn by the {@link CellRenderer}, so a
 * grid of thousands of items costs the same as one screenful.
 *
 * <p>Keyboard (when focused): arrows move the selection by a cell or a row, Page Up/Down by a screenful, Home/End to
 * the ends, Enter/Space activates. Mouse: click selects, double-click activates, wheel scrolls (eased), the scrollbar
 * can be dragged. Narration reads the selected item's label and its position "n of m".
 */
public class VirtualGrid<T> extends AbstractWidget
{
    public static final int SCROLLBAR_W = 6; // vanilla AbstractScrollArea.SCROLLBAR_WIDTH

    @FunctionalInterface
    public interface CellRenderer<T>
    {
        void draw(GuiGraphicsExtractor g, T item, int index, int x, int y, int w, int h, boolean hovered, boolean selected, int mouseX, int mouseY);
    }

    @FunctionalInterface
    public interface Listener<T>
    {
        void on(int index, T item);
    }

    private final List<T> items = new ArrayList<>();
    private final int cellW, cellH, gap;
    private final boolean fillWidth;
    private final CellRenderer<T> renderer;
    private final Function<T, Component> narration;
    private final UiAnim scroll = new UiAnim(0F);
    private Listener<T> onSelect = (i, t) -> {};
    private Listener<T> onActivate = (i, t) -> {};
    private int selected = -1;
    private boolean draggingBar;
    private @Nullable Component emptyText;

    /** A grid of fixed-size cells; columns follow the width. */
    public static <T> VirtualGrid<T> grid(int x, int y, int w, int h, Component name, int cellW, int cellH, int gap,
            CellRenderer<T> renderer, Function<T, Component> narration)
    {
        return new VirtualGrid<>(x, y, w, h, name, cellW, cellH, gap, false, renderer, narration);
    }

    /** A one-column list whose rows fill the width. */
    public static <T> VirtualGrid<T> list(int x, int y, int w, int h, Component name, int rowH,
            CellRenderer<T> renderer, Function<T, Component> narration)
    {
        return new VirtualGrid<>(x, y, w, h, name, 0, rowH, 0, true, renderer, narration);
    }

    protected VirtualGrid(int x, int y, int w, int h, Component name, int cellW, int cellH, int gap, boolean fillWidth,
            CellRenderer<T> renderer, Function<T, Component> narration)
    {
        super(x, y, w, h, name);
        this.cellW = cellW;
        this.cellH = cellH;
        this.gap = gap;
        this.fillWidth = fillWidth;
        this.renderer = renderer;
        this.narration = narration;
    }

    public VirtualGrid<T> onSelect(Listener<T> l)
    {
        this.onSelect = l;
        return this;
    }

    public VirtualGrid<T> onActivate(Listener<T> l)
    {
        this.onActivate = l;
        return this;
    }

    public VirtualGrid<T> emptyText(Component text)
    {
        this.emptyText = text;
        return this;
    }

    /** Replaces the items, keeping the selection on the same item when it is still there. */
    public void setItems(List<? extends T> newItems)
    {
        T keep = selectedItem();
        items.clear();
        items.addAll(newItems);
        selected = keep == null ? -1 : items.indexOf(keep);
        scroll.set(clampScroll(scroll.target()));
    }

    public List<T> items()
    {
        return List.copyOf(items);
    }

    public int selectedIndex()
    {
        return selected;
    }

    public @Nullable T selectedItem()
    {
        return selected >= 0 && selected < items.size() ? items.get(selected) : null;
    }

    public void select(int index)
    {
        if(items.isEmpty())
        {
            selected = -1;
            return;
        }
        int i = Math.max(0, Math.min(items.size() - 1, index));
        if(i != selected)
        {
            selected = i;
            onSelect.on(i, items.get(i));
        }
        ensureVisible(i);
    }

    // ---- layout ----

    public int columns()
    {
        if(fillWidth)
        {
            return 1;
        }
        return Math.max(1, (getWidth() - SCROLLBAR_W - 2 + gap) / (cellW + gap));
    }

    private int cellWidth()
    {
        return fillWidth ? getWidth() - SCROLLBAR_W - 2 : cellW;
    }

    private int rowStride()
    {
        return cellH + gap;
    }

    private int rows()
    {
        return (items.size() + columns() - 1) / columns();
    }

    public int contentHeight()
    {
        return Math.max(0, rows() * rowStride() - gap);
    }

    public int maxScroll()
    {
        return Math.max(0, contentHeight() - getHeight());
    }

    private float clampScroll(float v)
    {
        return Math.max(0, Math.min(maxScroll(), v));
    }

    public float scrollAmount()
    {
        return scroll.get();
    }

    public void scrollTo(float v)
    {
        scroll.target(clampScroll(v));
    }

    private void ensureVisible(int index)
    {
        int top = (index / columns()) * rowStride();
        float s = scroll.target();
        if(top < s)
        {
            scrollTo(top);
        }
        else if(top + cellH > s + getHeight())
        {
            scrollTo(top + cellH - getHeight());
        }
    }

    /** Index of the item under a screen point, or -1. */
    public int indexAt(double mx, double my)
    {
        if(!isMouseOver(mx, my) || mx >= getRight() - SCROLLBAR_W - 2)
        {
            return -1;
        }
        int cols = columns();
        int lx = (int)mx - getX(), ly = (int)(my - getY() + scroll.get());
        int col = lx / (cellWidth() + gap), row = ly / rowStride();
        if(col >= cols || lx - col * (cellWidth() + gap) >= cellWidth() || ly - row * rowStride() >= cellH)
        {
            return -1;
        }
        int i = row * cols + col;
        return i < items.size() ? i : -1;
    }

    /** First and last item index drawn this frame (for tests: virtualisation). */
    public int[] visibleRange()
    {
        int cols = columns();
        float s = scroll.get();
        int firstRow = (int)Math.floor(s / rowStride());
        int lastRow = (int)Math.floor((s + getHeight()) / rowStride());
        return new int[] { Math.min(items.size(), firstRow * cols), Math.min(items.size(), (lastRow + 1) * cols) - 1 };
    }

    // ---- input ----

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        if(maxScroll() > 0 && event.x() >= getRight() - SCROLLBAR_W - 2)
        {
            draggingBar = true;
            scrollToBar(event.y());
            return;
        }
        int i = indexAt(event.x(), event.y());
        if(i >= 0)
        {
            select(i);
            if(doubleClick)
            {
                onActivate.on(i, items.get(i));
            }
        }
    }

    private void scrollToBar(double my)
    {
        int barH = barHeight();
        double t = (my - getY() - barH / 2D) / Math.max(1, getHeight() - barH);
        scroll.set(clampScroll((float)(t * maxScroll())));
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy)
    {
        if(draggingBar)
        {
            scrollToBar(event.y());
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event)
    {
        draggingBar = false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY)
    {
        if(!visible || maxScroll() == 0)
        {
            return false;
        }
        scrollTo((float)(scroll.target() - scrollY * Math.max(12, rowStride())));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(items.isEmpty())
        {
            return false;
        }
        int cols = columns();
        int page = Math.max(1, getHeight() / rowStride()) * cols;
        int cur = Math.max(0, selected);
        int key = event.key();
        if(event.isSelection() && selected >= 0)
        {
            onActivate.on(selected, items.get(selected));
            return true;
        }
        int next;
        if(event.isLeft() && cols > 1)
        {
            next = cur - 1;
        }
        else if(event.isRight() && cols > 1)
        {
            next = cur + 1;
        }
        else if(event.isUp())
        {
            next = cur - cols;
        }
        else if(event.isDown())
        {
            next = selected < 0 ? 0 : cur + cols;
        }
        else if(key == InputConstants.KEY_PAGEUP)
        {
            next = cur - page;
        }
        else if(key == InputConstants.KEY_PAGEDOWN)
        {
            next = cur + page;
        }
        else if(key == InputConstants.KEY_HOME)
        {
            next = 0;
        }
        else if(key == InputConstants.KEY_END)
        {
            next = items.size() - 1;
        }
        else
        {
            return false;
        }
        select(next);
        return true;
    }

    // ---- drawing ----

    private int barHeight()
    {
        int ch = contentHeight();
        return ch <= 0 ? getHeight() : Math.max(16, getHeight() * getHeight() / ch);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        if(scroll.target() > maxScroll())
        {
            scroll.set(maxScroll());
        }
        if(items.isEmpty() && emptyText != null)
        {
            String s = UiDraw.truncate(UiDraw.font(), emptyText.getString(), getWidth() - 2 * UiTokens.SM);
            g.centeredText(UiDraw.font(), s, getX() + getWidth() / 2, getY() + UiTokens.LG, t.textMuted());
        }
        int cols = columns(), cw = cellWidth();
        float s = scroll.get();
        int hovered = indexAt(mouseX, mouseY);
        int[] range = visibleRange();
        g.enableScissor(getX(), getY(), getRight(), getBottom());
        for(int i = Math.max(0, range[0]); i <= range[1]; i++)
        {
            int row = i / cols, col = i % cols;
            int cx = getX() + col * (cw + gap);
            int cy = getY() + Math.round(row * rowStride() - s);
            renderer.draw(g, items.get(i), i, cx, cy, cw, cellH, i == hovered, i == selected, mouseX, mouseY);
            if(i == selected && UiDraw.showFocus(isFocused()))
            {
                UiDraw.border(g, cx, cy, cw, cellH, UiTokens.RADIUS_CONTROL, t.focusRing());
            }
        }
        g.disableScissor();
        if(maxScroll() > 0)
        {
            int bx = getRight() - SCROLLBAR_W;
            int barH = barHeight();
            int by = getY() + Math.round((getHeight() - barH) * (s / maxScroll()));
            // vanilla's scroller sprites (AbstractScrollArea), so packs restyle them
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Cobble.SCROLLER_BACKGROUND, bx, getY(), SCROLLBAR_W, getHeight());
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Cobble.SCROLLER, bx, by, SCROLLBAR_W, barH);
        }
        if(hovered >= 0)
        {
            g.requestCursor(CursorTypes.POINTING_HAND);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        T item = selectedItem();
        if(item == null)
        {
            output.add(NarratedElementType.TITLE, getMessage());
            return;
        }
        output.add(NarratedElementType.TITLE, Component.empty().append(getMessage()).append(": ").append(narration.apply(item)));
        output.add(NarratedElementType.POSITION, Component.translatable("narrator.position.list", selected + 1, items.size()));
    }
}
