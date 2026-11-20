/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiAnim;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.Minecraft;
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
    private final UiAnim hover = new UiAnim(0F);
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

    /** A selected icon button (e.g. an active tool) is drawn with the accent colour. */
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

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        hover.target(active && isHovered() ? 1F : 0F);
        int fill = selected ? t.accent() : UiDraw.mix(t.surfaceHover() & 0x00FFFFFF, t.surfaceHover(), hover.get());
        if(active && isHovered() && Minecraft.getInstance().mouseHandler.isLeftPressed())
        {
            fill = t.surfacePressed();
        }
        int color = !active ? t.disabledText() : selected ? t.accentText() : t.textPrimary();
        UiDraw.rect(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, fill);
        int pad = Math.max(1, (getWidth() - 8) / 2);
        icon.draw(g, getX() + pad, getY() + pad, getWidth() - 2 * pad, getHeight() - 2 * pad, color);
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        defaultButtonNarrationText(output);
    }
}
