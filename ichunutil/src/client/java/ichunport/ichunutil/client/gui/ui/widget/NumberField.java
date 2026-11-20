/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.common.util.MathExpression;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.OptionalDouble;
import java.util.function.DoubleConsumer;

/**
 * A {@link TextField} for numbers. Typed text may be arithmetic ({@code 2*8}, {@code -4+1.5}); it is evaluated on
 * Enter or focus loss, clamped to the range and written back. Bad input reverts and flashes the border red. Up/Down
 * step the value (Shift: ten steps). Pair with a {@link ScrubLabel} for drag-to-scrub.
 */
public final class NumberField extends TextField
{
    private final double min, max, step;
    private final int decimals;
    private final DoubleConsumer onValue;
    private double value;
    private long errorUntil;

    public NumberField(int x, int y, int width, Component narration, double min, double max, double step, int decimals,
            double value, DoubleConsumer onValue)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, narration);
        this.min = min;
        this.max = max;
        this.step = step;
        this.decimals = decimals;
        this.onValue = onValue;
        this.value = Mth.clamp(value, min, max);
        setText(format(this.value));
    }

    public double value()
    {
        return value;
    }

    public double step()
    {
        return step;
    }

    /** Sets the value (clamped, rounded to the field's decimals) and fires the listener when it changed. */
    public void setNumber(double v)
    {
        double clamped = round(Mth.clamp(v, min, max));
        setText(format(clamped));
        if(clamped != value)
        {
            value = clamped;
            onValue.accept(clamped);
        }
    }

    private double round(double v)
    {
        return BigDecimal.valueOf(v).setScale(decimals, RoundingMode.HALF_UP).doubleValue();
    }

    public String format(double v)
    {
        String s = BigDecimal.valueOf(round(v)).stripTrailingZeros().toPlainString();
        return s.equals("-0") ? "0" : s;
    }

    @Override
    protected void commit()
    {
        OptionalDouble parsed = MathExpression.eval(getValue());
        if(parsed.isEmpty())
        {
            errorUntil = System.currentTimeMillis() + 600;
            setText(format(value));
            return;
        }
        setNumber(parsed.getAsDouble());
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(isFocused() && (event.isUp() || event.isDown()))
        {
            OptionalDouble typed = MathExpression.eval(getValue());
            double base = typed.isPresent() ? typed.getAsDouble() : value;
            setNumber(base + (event.isUp() ? step : -step) * (event.hasShiftDown() ? 10 : 1));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractWidgetRenderState(g, mouseX, mouseY, a);
        if(System.currentTimeMillis() < errorUntil)
        {
            UiDraw.border(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, UiTheme.tokens().danger());
        }
    }
}
