/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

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
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * An ARGB colour picker (ADR-010): a saturation/brightness square, a hue strip, an alpha strip and a hex
 * {@link TextField}. Each part is its own widget and tab stop, so every part is keyboard adjustable (arrows, Shift x10).
 * Add {@link #widgets()} to the screen; {@link #setPosition} lays them out in a {@link #WIDTH} x {@link #HEIGHT} box.
 */
public final class ColorPicker
{
    public static final int SQUARE = 64, STRIP = 10, WIDTH = SQUARE + 2 * (STRIP + UiTokens.XS), HEIGHT = SQUARE + UiTokens.XS + UiTokens.CONTROL_HEIGHT;

    private float hue, sat, bri, alpha;
    private final boolean withAlpha;
    private final IntConsumer onChange;
    private final Square square;
    private final Strip hueStrip, alphaStrip;
    private final TextField hex;

    public ColorPicker(int argb, boolean withAlpha, IntConsumer onChange)
    {
        this.withAlpha = withAlpha;
        this.onChange = onChange;
        this.square = new Square();
        this.hueStrip = new Strip(Component.translatable("ichunutil_port.ui.color.hue"), true);
        this.alphaStrip = new Strip(Component.translatable("ichunutil_port.ui.color.alpha"), false);
        this.alphaStrip.visible = this.alphaStrip.active = withAlpha;
        this.hex = new TextField(0, 0, WIDTH, UiTokens.CONTROL_HEIGHT, Component.translatable("ichunutil_port.ui.color.hex"));
        this.hex.setMaxLength(9);
        this.hex.onCommit(this::parseHex);
        set(argb);
    }

    public List<AbstractWidget> widgets()
    {
        return withAlpha ? List.of(square, hueStrip, alphaStrip, hex) : List.of(square, hueStrip, hex);
    }

    public void setPosition(int x, int y)
    {
        square.setPosition(x, y);
        hueStrip.setPosition(x + SQUARE + UiTokens.XS, y);
        alphaStrip.setPosition(x + SQUARE + UiTokens.XS + STRIP + UiTokens.XS, y);
        hex.setPosition(x, y + SQUARE + UiTokens.XS);
    }

    public int argb()
    {
        return ARGB.color(Math.round(alpha * 255), Mth.hsvToRgb(hue, sat, bri) & 0xFFFFFF);
    }

    public void set(int argb)
    {
        float[] hsv = rgbToHsv(argb);
        hue = hsv[0];
        sat = hsv[1];
        bri = hsv[2];
        alpha = withAlpha ? ARGB.alpha(argb) / 255F : 1F;
        hex.setText(hexOf(argb()));
    }

    private void changed()
    {
        hex.setText(hexOf(argb()));
        onChange.accept(argb());
    }

    private String hexOf(int argb)
    {
        return withAlpha ? String.format(Locale.ROOT, "#%08X", argb) : String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF);
    }

    private void parseHex(String text)
    {
        String s = text.trim().replace("#", "");
        if(s.matches("[0-9a-fA-F]{6}") || (withAlpha && s.matches("[0-9a-fA-F]{8}")))
        {
            int v = (int)Long.parseLong(s, 16);
            set(s.length() == 6 ? 0xFF000000 | v : v);
            onChange.accept(argb());
        }
        else
        {
            hex.setText(hexOf(argb()));
        }
    }

    static float[] rgbToHsv(int argb)
    {
        float r = ARGB.red(argb) / 255F, g = ARGB.green(argb) / 255F, b = ARGB.blue(argb) / 255F;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h;
        if(d == 0)
        {
            h = 0;
        }
        else if(max == r)
        {
            h = ((g - b) / d) % 6;
        }
        else if(max == g)
        {
            h = (b - r) / d + 2;
        }
        else
        {
            h = (r - g) / d + 4;
        }
        h /= 6;
        if(h < 0)
        {
            h += 1;
        }
        return new float[] { h, max == 0 ? 0 : d / max, max };
    }

    private static boolean big(KeyEvent e)
    {
        return e.hasShiftDown();
    }

    private final class Square extends AbstractWidget
    {
        Square()
        {
            super(0, 0, SQUARE, SQUARE, Component.translatable("ichunutil_port.ui.color.square"));
        }

        private void pick(double mx, double my)
        {
            sat = Mth.clamp((float)((mx - getX()) / (getWidth() - 1)), 0, 1);
            bri = 1F - Mth.clamp((float)((my - getY()) / (getHeight() - 1)), 0, 1);
            changed();
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick)
        {
            pick(event.x(), event.y());
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy)
        {
            pick(event.x(), event.y());
        }

        @Override
        public boolean keyPressed(KeyEvent e)
        {
            float d = big(e) ? 0.1F : 0.01F;
            if(e.isLeft() || e.isRight())
            {
                sat = Mth.clamp(sat + (e.isLeft() ? -d : d), 0, 1);
            }
            else if(e.isUp() || e.isDown())
            {
                bri = Mth.clamp(bri + (e.isDown() ? -d : d), 0, 1);
            }
            else
            {
                return false;
            }
            changed();
            return true;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
        {
            for(int i = 0; i < getWidth(); i++)
            {
                int top = 0xFF000000 | Mth.hsvToRgb(hue, i / (float)(getWidth() - 1), 1F);
                g.fillGradient(getX() + i, getY(), getX() + i + 1, getBottom(), top, 0xFF000000);
            }
            int cx = getX() + Math.round(sat * (getWidth() - 1)), cy = getY() + Math.round((1 - bri) * (getHeight() - 1));
            g.outline(cx - 2, cy - 2, 5, 5, bri > 0.5F ? 0xFF000000 : 0xFFFFFFFF);
            g.outline(getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, UiTheme.tokens().border());
            if(UiDraw.showFocus(isFocused()))
            {
                UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), 0);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output)
        {
            output.add(NarratedElementType.TITLE, Component.translatable("ichunutil_port.ui.color.square.value", getMessage(),
                    Math.round(sat * 100), Math.round(bri * 100)));
        }
    }

    private final class Strip extends AbstractWidget
    {
        private final boolean isHue;

        Strip(Component name, boolean isHue)
        {
            super(0, 0, STRIP, SQUARE, name);
            this.isHue = isHue;
        }

        private float get()
        {
            return isHue ? hue : alpha;
        }

        private void put(float v)
        {
            if(isHue)
            {
                hue = Mth.clamp(v, 0, 1);
            }
            else
            {
                alpha = Mth.clamp(v, 0, 1);
            }
            changed();
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick)
        {
            put((float)((event.y() - getY()) / (getHeight() - 1)));
        }

        @Override
        protected void onDrag(MouseButtonEvent event, double dx, double dy)
        {
            put((float)((event.y() - getY()) / (getHeight() - 1)));
        }

        @Override
        public boolean keyPressed(KeyEvent e)
        {
            if(e.isUp() || e.isDown())
            {
                float d = big(e) ? 0.1F : 0.01F;
                put(get() + (e.isUp() ? -d : d));
                return true;
            }
            return false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
        {
            int rgb = Mth.hsvToRgb(hue, sat, bri) & 0xFFFFFF;
            for(int i = 0; i < getHeight(); i++)
            {
                float t = i / (float)(getHeight() - 1);
                int y = getY() + i;
                if(isHue)
                {
                    g.fill(getX(), y, getRight(), y + 1, 0xFF000000 | Mth.hsvToRgb(t, 1F, 1F));
                }
                else
                {
                    int check = ((i / 4) % 2 == 0) ? 0xFFBFBFBF : 0xFF808080;
                    g.fill(getX(), y, getX() + getWidth() / 2, y + 1, check);
                    g.fill(getX() + getWidth() / 2, y, getRight(), y + 1, check == 0xFFBFBFBF ? 0xFF808080 : 0xFFBFBFBF);
                    g.fill(getX(), y, getRight(), y + 1, ARGB.color(Math.round(t * 255), rgb));
                }
            }
            int my = getY() + Math.round(get() * (getHeight() - 1));
            g.fill(getX() - 1, my - 1, getRight() + 1, my + 2, UiTheme.tokens().textPrimary());
            g.fill(getX(), my, getRight(), my + 1, UiTheme.tokens().surface());
            g.outline(getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, UiTheme.tokens().border());
            if(UiDraw.showFocus(isFocused()))
            {
                UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), 0);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output)
        {
            output.add(NarratedElementType.TITLE, Component.translatable("ichunutil_port.ui.color.strip.value", getMessage(), Math.round(get() * (isHue ? 360 : 100))));
        }
    }
}
