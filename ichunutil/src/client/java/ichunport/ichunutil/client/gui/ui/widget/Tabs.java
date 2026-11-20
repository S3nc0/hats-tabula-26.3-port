/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiAnim;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * A row of tabs with an animated underline. Click a tab, or Left/Right when focused (like vanilla
 * {@code TabNavigationBar}). Tabs share the width equally; labels truncate with "…".
 */
public class Tabs extends AbstractWidget
{
    private final List<Component> labels;
    private final IntConsumer onChange;
    private final UiAnim underline = new UiAnim(0F);
    private int selected;

    public Tabs(int x, int y, int width, Component name, List<Component> labels, int selected, IntConsumer onChange)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT + 2, name);
        this.labels = List.copyOf(labels);
        this.onChange = onChange;
        this.selected = Math.max(0, Math.min(labels.size() - 1, selected));
        this.underline.set(this.selected);
    }

    public int selected()
    {
        return selected;
    }

    public void select(int index)
    {
        int i = Math.floorMod(index, labels.size());
        if(i != selected)
        {
            selected = i;
            underline.target(i);
            onChange.accept(i);
        }
    }

    private int tabW()
    {
        return getWidth() / Math.max(1, labels.size());
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        int i = (int)((event.x() - getX()) / Math.max(1, tabW()));
        if(i >= 0 && i < labels.size())
        {
            select(i);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(event.isLeft() || event.isRight())
        {
            select(selected + (event.isLeft() ? -1 : 1));
            return true;
        }
        return false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        int tw = tabW();
        g.fill(getX(), getBottom() - 1, getRight(), getBottom(), t.border());
        for(int i = 0; i < labels.size(); i++)
        {
            int x = getX() + i * tw;
            boolean hover = isHovered() && mouseX >= x && mouseX < x + tw;
            if(hover && i != selected)
            {
                UiDraw.rect(g, x, getY(), tw, getHeight() - 1, UiTokens.RADIUS_CONTROL, t.surfaceHover());
            }
            String full = labels.get(i).getString();
            String shown = UiDraw.truncate(UiDraw.font(), full, tw - 2 * UiTokens.XS);
            int color = i == selected ? t.textPrimary() : t.textSecondary();
            g.text(UiDraw.font(), shown, x + (tw - UiDraw.font().width(shown)) / 2, getY() + (getHeight() - 9) / 2, color, false);
            if(hover && !shown.equals(full))
            {
                g.setTooltipForNextFrame(UiDraw.font(), labels.get(i), mouseX, mouseY);
            }
        }
        int ux = getX() + Math.round(underline.get() * tw) + UiTokens.XS;
        g.fill(ux, getBottom() - 2, ux + tw - 2 * UiTokens.XS, getBottom(), t.accent());
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX() + selected * tw, getY(), tw, getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        output.add(NarratedElementType.TITLE, Component.translatable("gui.narrate.tab", labels.get(selected)));
        output.add(NarratedElementType.POSITION, Component.translatable("narrator.position.tab", selected + 1, labels.size()));
    }
}
