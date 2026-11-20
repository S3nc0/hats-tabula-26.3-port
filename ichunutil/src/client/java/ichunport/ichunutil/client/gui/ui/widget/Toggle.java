/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiAnim;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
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
    public static final int SWITCH_W = 20, SWITCH_H = 10;

    private boolean on;
    private final BiConsumer<Toggle, Boolean> onChange;
    private final UiAnim knob;

    public Toggle(int x, int y, int width, Component label, boolean on, BiConsumer<Toggle, Boolean> onChange)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, label);
        this.on = on;
        this.onChange = onChange;
        this.knob = new UiAnim(on ? 1F : 0F);
    }

    public boolean value()
    {
        return on;
    }

    public void setValue(boolean value)
    {
        on = value;
        knob.target(value ? 1F : 0F);
    }

    @Override
    public void onPress(InputWithModifiers input)
    {
        setValue(!on);
        onChange.accept(this, on);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        int sx = getRight() - SWITCH_W - UiTokens.XS, sy = getY() + (getHeight() - SWITCH_H) / 2;
        if(isHovered() && active)
        {
            UiDraw.rect(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, t.surfaceHover());
        }
        UiDraw.label(g, getMessage(), getX() + UiTokens.XS, getY() + (getHeight() - 8) / 2, sx - getX() - UiTokens.SM,
                active ? t.textPrimary() : t.disabledText(), mouseX, mouseY);
        float k = knob.get();
        int track = !active ? t.disabledFill() : UiDraw.mix(t.border(), t.accent(), k);
        UiDraw.rect(g, sx, sy, SWITCH_W, SWITCH_H, UiTokens.RADIUS_CONTROL, track);
        int kx = sx + 1 + Math.round(k * (SWITCH_W - SWITCH_H));
        UiDraw.rect(g, kx, sy + 1, SWITCH_H - 2, SWITCH_H - 2, UiTokens.RADIUS_CONTROL, active ? t.textPrimary() : t.disabledText());
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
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
