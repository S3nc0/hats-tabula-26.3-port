/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import java.util.function.BiConsumer;

/** A labelled on/off switch: the label on the left, the switch on the right. Narrates "label: On/Off". */
public class Toggle extends AbstractButton
{
    private boolean on;
    private final BiConsumer<Toggle, Boolean> onChange;

    public Toggle(int x, int y, int width, Component label, boolean on, BiConsumer<Toggle, Boolean> onChange)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, label);
        this.on = on;
        this.onChange = onChange;
    }

    public boolean value()
    {
        return on;
    }

    public void setValue(boolean value)
    {
        on = value;
    }

    @Override
    public void onPress(InputWithModifiers input)
    {
        setValue(!on);
        onChange.accept(this, on);
    }

    /** Cobble M3 CycleButton: a stone button reading "Option: ON" / "Option: OFF"; click or Enter flips it. */
    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        boolean lit = active && isHoveredOrFocused();
        UiDraw.stone(g, Cobble.BUTTON, getX(), getY(), getWidth(), getHeight(), active, lit);
        Component text = CommonComponents.optionNameValue(getMessage(), CommonComponents.optionStatus(on));
        String shown = UiDraw.truncate(UiDraw.font(), text.getString(), getWidth() - 2 * UiTokens.XS);
        g.text(UiDraw.font(), shown, getX() + (getWidth() - UiDraw.font().width(shown)) / 2, getY() + (getHeight() - 8) / 2,
                UiDraw.buttonLabelColor(active, lit), active);
        if(!shown.equals(text.getString()) && isHovered())
        {
            g.setTooltipForNextFrame(UiDraw.font(), text, mouseX, mouseY);
        }
    }

    @Override
    protected MutableComponent createNarrationMessage()
    {
        return CommonComponents.optionNameValue(getMessage(), CommonComponents.optionStatus(on));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        output.add(NarratedElementType.TITLE, createNarrationMessage());
        if(active)
        {
            output.add(NarratedElementType.USAGE, Component.translatable(isFocused() ? "narration.button.usage.focused" : "narration.button.usage.hovered"));
        }
    }
}
