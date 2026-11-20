/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * A value slider on a range with a step. Arrow keys move one step (Shift: ten), Home/End jump to the ends; the
 * label shows "name: value" and is what narration reads.
 */
public final class Slider extends AbstractSliderButton
{
    private final Component name;
    private final double min, max, step;
    private final DoubleConsumer onChange;
    private final DoubleFunction<String> format;

    public Slider(int x, int y, int width, Component name, double min, double max, double step, double value,
            DoubleFunction<String> format, DoubleConsumer onChange)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, Component.empty(), toUnit(value, min, max));
        this.name = name;
        this.min = min;
        this.max = max;
        this.step = step;
        this.format = format;
        this.onChange = onChange;
        this.canChangeValue = true;
        setMessage(CommonComponents.optionNameValue(name, Component.literal(format.apply(value))));
    }

    private static double toUnit(double v, double min, double max)
    {
        return max <= min ? 0 : Mth.clamp((v - min) / (max - min), 0, 1);
    }

    public double getValue()
    {
        double v = min + value * (max - min);
        if(step > 0)
        {
            v = min + Math.round((v - min) / step) * step;
        }
        return Mth.clamp(v, min, max);
    }

    public void setRealValue(double v)
    {
        setValue(toUnit(v, min, max));
    }

    @Override
    protected void updateMessage()
    {
        setMessage(CommonComponents.optionNameValue(name, Component.literal(format.apply(getValue()))));
    }

    @Override
    protected void applyValue()
    {
        onChange.accept(getValue());
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(!active)
        {
            return false;
        }
        double unitStep = step > 0 && max > min ? step / (max - min) : 0.01;
        int key = event.key();
        if(key == InputConstants.KEY_HOME || key == InputConstants.KEY_END)
        {
            setValue(key == InputConstants.KEY_HOME ? 0 : 1);
            return true;
        }
        if(event.isLeft() || event.isRight())
        {
            double d = (event.isLeft() ? -unitStep : unitStep) * (event.hasShiftDown() ? 10 : 1);
            setRealValue(getValue() + d * (max - min));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        if(isHovered() && active)
        {
            UiDraw.rect(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, t.surfaceHover());
        }
        int textY = getY() + 1;
        String valueText = format.apply(getValue());
        int vw = UiDraw.font().width(valueText);
        UiDraw.label(g, name, getX() + UiTokens.XS, textY, getWidth() - vw - 3 * UiTokens.XS, active ? t.textSecondary() : t.disabledText(), mouseX, mouseY);
        g.text(UiDraw.font(), valueText, getRight() - UiTokens.XS - vw, textY, active ? t.textPrimary() : t.disabledText(), false);
        int trackX = getX() + UiTokens.XS, trackW = getWidth() - 2 * UiTokens.XS, trackY = getBottom() - 5;
        UiDraw.rect(g, trackX, trackY, trackW, 2, 0, active ? t.border() : t.disabledFill());
        int filled = (int)Math.round(value * trackW);
        UiDraw.rect(g, trackX, trackY, filled, 2, 0, active ? t.accent() : t.disabledText());
        int knobX = trackX + filled - 2;
        UiDraw.rect(g, knobX, trackY - 2, 5, 6, 1, active ? t.textPrimary() : t.disabledText());
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
        handleCursor(g);
    }
}
