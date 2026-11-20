package ichunport.hats.client.gui.element;

import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.Element;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementFertile;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenDirection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ElementHatsScrollView extends ElementFertile<Fragment<?>>
{
    private static final int CELL_PADDING = 3;
    private static final int MIN_CELL_WIDTH = 50;
    private static final int CELL_HEIGHT = 70;

    public List<Element<?>> elements = new ArrayList<>();
    private @Nullable ElementScrollBar scrollVert;
    public boolean hasInit;

    public ElementHatsScrollView(@NotNull Fragment<?> parent)
    {
        super(parent);
    }

    public ElementHatsScrollView setScrollVertical(ElementScrollBar scroll)
    {
        scrollVert = scroll;
        scrollVert.setCallback(scr -> alignItems());
        return this;
    }

    public Element<?> addElement(Element<?> e)
    {
        elements.add(e);
        if(hasInit)
        {
            scrollToSelectedElement();
            alignItems();
            updateScrollBarSizes();
        }
        return e;
    }

    @Override
    public void init()
    {
        super.init();
        hasInit = true;
        scrollToSelectedElement();
        alignItems();
        updateScrollBarSizes();
    }

    @Override
    public void resize(Minecraft mc, int width, int height)
    {
        super.resize(mc, width, height);
        scrollToSelectedElement();
        alignItems();
        super.resize(mc, width, height);
        scrollToSelectedElement();
        alignItems();
        updateScrollBarSizes();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        if(renderMinecraftStyle() > 0)
        {
            cropAndStitch(resourceHorse(), graphics, getLeft() - 1, getTop() - 1, width + 2, height + 2, 2, 79, 17, 90, 54, 256, 256);
        }
        else
        {
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getTop() - 1, width + 2, 1, 0);
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getTop() - 1, 1, height + 2, 0);
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getBottom(), width + 2, 1, 0);
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getRight(), getTop() - 1, 1, height + 2, 0);
        }

        setScissor(graphics);
        try
        {
            for(Element<?> item : elements)
            {
                if(item.getBottom() >= getTop() && item.getTop() < getBottom())
                {
                    item.extractRenderState(graphics, mouseX, mouseY, partialTick);
                }
            }
        }
        finally
        {
            resetScissorToParent(graphics);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(isMouseOver(mouseX, mouseY))
        {
            if(super.mouseScrolled(mouseX, mouseY, scrollX, scrollY))
            {
                return true;
            }
            if(scrollVert != null && scrollVert.getScrollbarSize() < 1F)
            {
                int total = Math.max(1, getTotalItemHeight());
                scrollVert.secondHandScroll((scrollY * CELL_HEIGHT / total) * 2D);
                return true;
            }
        }
        return false;
    }

    private int computeColumns()
    {
        int useableWidth = Math.max(20, getWidth() - CELL_PADDING);
        int rawCols = Math.max(1, useableWidth / MIN_CELL_WIDTH);
        return Math.max(1, Math.min(elements.isEmpty() ? 1 : elements.size(), rawCols));
    }

    public int getTotalItemHeight()
    {
        if(elements.isEmpty())
        {
            return CELL_PADDING * 2;
        }
        int maxPerRow = computeColumns();
        int rowCount = (int)Math.ceil(elements.size() / (float)maxPerRow);
        return (CELL_HEIGHT + CELL_PADDING) * rowCount + CELL_PADDING;
    }

    public void scrollToSelectedElement()
    {
        if(scrollVert != null && !elements.isEmpty())
        {
            int maxPerRow = computeColumns();
            int totalItemHeight = getTotalItemHeight();
            for(int i = 0; i < elements.size(); i++)
            {
                if(elements.get(i) instanceof ElementHatRender hatRender && hatRender.toggleState)
                {
                    int thisRow = i / maxPerRow;
                    float denom = (float)Math.max(1, totalItemHeight - height);
                    scrollVert.setScrollProg(((CELL_HEIGHT + CELL_PADDING) * thisRow) / denom);
                    break;
                }
            }
        }
    }

    public void ensureVisible(Element<?> target)
    {
        int idx = elements.indexOf(target);
        if(scrollVert == null || idx < 0 || scrollVert.getScrollbarSize() >= 1F)
        {
            return;
        }
        int maxPerRow = computeColumns();
        int row = idx / maxPerRow;
        int itemTop = CELL_PADDING + row * (CELL_HEIGHT + CELL_PADDING);
        int itemBottom = itemTop + CELL_HEIGHT;
        int totalItemHeight = getTotalItemHeight();
        int maxOffset = Math.max(1, totalItemHeight - height);
        int offsetY = (int)(maxOffset * scrollVert.scrollProg);

        if(itemTop < offsetY)
        {
            scrollVert.setScrollProg(Math.max(0, itemTop - CELL_PADDING) / (float)maxOffset);
            alignItems();
        }
        else if(itemBottom > offsetY + height)
        {
            scrollVert.setScrollProg((itemBottom + CELL_PADDING - height) / (float)maxOffset);
            alignItems();
        }
    }

    public void alignItems()
    {
        int useableWidth = Math.max(20, getWidth() - CELL_PADDING);
        int maxPerRow = computeColumns();
        int totalItemHeight = getTotalItemHeight();

        int offsetY = 0;
        if(scrollVert != null)
        {
            offsetY = (int)(Math.max(0, totalItemHeight - height) * scrollVert.scrollProg);
        }

        int widthPerItem = Math.max(16, (int)Math.floor(useableWidth / (float)maxPerRow) - CELL_PADDING);
        int currentWidth = 0;
        int currentHeight = CELL_PADDING;
        for(Element<?> item : elements)
        {
            currentWidth += CELL_PADDING;
            item.posX = currentWidth;
            item.posY = currentHeight - offsetY;
            item.width = widthPerItem;
            item.height = CELL_HEIGHT;

            currentWidth += item.width;
            if(currentWidth + CELL_PADDING + widthPerItem > useableWidth)
            {
                currentWidth = 0;
                currentHeight += CELL_PADDING + CELL_HEIGHT;
            }
        }
    }

    public void updateScrollBarSizes()
    {
        if(scrollVert != null)
        {
            scrollVert.setScrollBarSize(height / (float)Math.max(1, getTotalItemHeight()));
        }
    }

    @Override
    public List<? extends Element<?>> children()
    {
        return elements;
    }

    @Override
    public boolean requireScissor()
    {
        return true;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event)
    {
        if(elements.isEmpty())
        {
            return null;
        }
        if(event instanceof FocusNavigationEvent.TabNavigation tab)
        {
            if(getFocused() == null)
            {
                Element<?> candidate = findEdgeFocusable(tab.forward());
                if(candidate != null)
                {
                    ensureVisible(candidate);
                    return ComponentPath.path(this, ComponentPath.leaf(candidate));
                }
            }
            return null;
        }
        if(event instanceof FocusNavigationEvent.ArrowNavigation arrow)
        {
            int cols = computeColumns();
            if(!(getFocused() instanceof Element<?> focusedItem))
            {
                Element<?> first = findEdgeFocusable(arrow.direction() == ScreenDirection.RIGHT || arrow.direction() == ScreenDirection.DOWN);
                if(first != null)
                {
                    ensureVisible(first);
                    return ComponentPath.path(this, ComponentPath.leaf(first));
                }
                return null;
            }
            int idx = elements.indexOf(focusedItem);
            if(idx < 0)
            {
                return null;
            }
            int delta = switch(arrow.direction())
            {
                case RIGHT -> 1;
                case LEFT -> -1;
                case DOWN -> cols;
                case UP -> -cols;
            };
            int nextIdx = idx + delta;
            while(nextIdx >= 0 && nextIdx < elements.size())
            {
                Element<?> candidate = elements.get(nextIdx);
                if(candidate.nextFocusPath(arrow) != null)
                {
                    ensureVisible(candidate);
                    return ComponentPath.path(this, ComponentPath.leaf(candidate));
                }
                nextIdx += delta;
            }
            return null;
        }
        return null;
    }

    private @Nullable Element<?> findEdgeFocusable(boolean forward)
    {
        if(forward)
        {
            for(Element<?> element : elements)
            {
                if(element instanceof ElementHatRender render && render.toggleState && !(render.disabled || render.hasConflict))
                {
                    return render;
                }
            }
            for(Element<?> element : elements)
            {
                if(!(element instanceof ElementHatRender render) || !(render.disabled || render.hasConflict))
                {
                    return element;
                }
            }
        }
        else
        {
            for(int i = elements.size() - 1; i >= 0; i--)
            {
                Element<?> element = elements.get(i);
                if(!(element instanceof ElementHatRender render) || !(render.disabled || render.hasConflict))
                {
                    return element;
                }
            }
        }
        return null;
    }

    @Override
    public int getMinWidth()
    {
        return 58;
    }

    @Override
    public int getMinHeight()
    {
        if(scrollVert != null)
        {
            return 14;
        }
        return super.getMinHeight();
    }

    @Override
    public int getBorderSize()
    {
        return 0;
    }
}
