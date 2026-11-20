/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The label of a {@link NumberField}: drag it left/right to change the value by one step per 2 GUI px (Shift: ten).
 * Not a tab stop; keyboard users step with Up/Down in the field itself.
 */
public class ScrubLabel extends AbstractWidget
{
    private final NumberField field;
    private double dragStartValue;
    private double dragX;

    public ScrubLabel(int x, int y, int width, Component label, NumberField field)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, label);
        this.field = field;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        dragStartValue = field.value();
        dragX = 0;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy)
    {
        dragX += dx;
        int steps = (int)(dragX / 2);
        field.setNumber(dragStartValue + steps * field.step() * (event.hasShiftDown() ? 10 : 1));
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigationEvent)
    {
        return null;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        UiDraw.label(g, getMessage(), getX(), getY() + (getHeight() - 8) / 2, getWidth(), isHovered() ? t.textPrimary() : t.textSecondary(), mouseX, mouseY);
        if(isHovered())
        {
            g.requestCursor(CursorTypes.RESIZE_EW);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        // The field narrates itself; the label is mouse-only.
    }
}
