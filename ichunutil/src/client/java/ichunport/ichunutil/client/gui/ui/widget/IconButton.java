/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

/** A square icon-only button. The label is required: it is the tooltip and what narration reads. */
public final class IconButton extends AbstractButton
{
    private UiIcon icon;
    private final Consumer<IconButton> action;
    private boolean selected;

    public IconButton(int x, int y, int size, UiIcon icon, Component label, Consumer<IconButton> action)
    {
        super(x, y, size, size, label);
        this.icon = icon;
        this.action = action;
        setTooltip(Tooltip.create(label));
    }

    public IconButton setIcon(UiIcon icon)
    {
        this.icon = icon;
        return this;
    }

    /** A selected icon button (an active tool, a favourite) draws its glyph in gold. */
    public IconButton setSelected(boolean selected)
    {
        this.selected = selected;
        return this;
    }

    public boolean selected()
    {
        return selected;
    }

    @Override
    public void onPress(InputWithModifiers input)
    {
        action.accept(this);
    }

    /**
     * Cobble M3 IconButton: a square stone button with a white pixel glyph. Selected (a toggled tool or a favourite)
     * draws the glyph in gold; hover/focus is the stone button's white border.
     */
    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        boolean lit = active && isHoveredOrFocused();
        UiDraw.stone(g, Cobble.BUTTON, getX(), getY(), getWidth(), getHeight(), active, lit);
        int color = !active ? Cobble.BUTTON_LABEL_DISABLED : selected ? Cobble.FMT_GOLD : Cobble.BUTTON_LABEL;
        int pad = Math.max(1, (getWidth() - 8) / 2);
        if(active)
        {
            icon.draw(g, getX() + pad + 1, getY() + pad + 1, getWidth() - 2 * pad, getHeight() - 2 * pad, 0xFF3F3F3F); // text-drop
        }
        icon.draw(g, getX() + pad, getY() + pad, getWidth() - 2 * pad, getHeight() - 2 * pad, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        defaultButtonNarrationText(output);
    }
}
