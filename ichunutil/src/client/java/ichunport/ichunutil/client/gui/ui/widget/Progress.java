/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Cobble M3 Progress: the experience-bar style linear indicator (xp-track with a 1px black border, xp fill), with an
 * optional label line above it ("Common 12/30") drawn in {@code textPrimary} on a Panel. {@link Style#LOADING} is the
 * white resource-reload bar. Fills move in whole pixels; no easing. Not focusable; narrates its label and value.
 */
public final class Progress extends AbstractWidget
{
    public enum Style { XP, LOADING }

    /** Bar height (5 GUI px, like the experience bar). */
    public static final int BAR_H = 5;

    private final Style style;
    private int current;
    private int total;
    private int fillColor;

    /**
     * @param label the line above the bar, or empty for the bar alone; the widget is {@code BAR_H} tall without a
     *              label and {@code LINE_HEIGHT + 2 + BAR_H} with one
     */
    public Progress(int x, int y, int width, Component label, Style style)
    {
        super(x, y, width, label.getString().isEmpty() ? BAR_H : UiTokens.LINE_HEIGHT + 2 + BAR_H, label);
        this.style = style;
        this.fillColor = style == Style.XP ? Cobble.XP : Cobble.FMT_WHITE;
        this.active = false; // never takes focus or clicks
    }

    public Progress setValue(int current, int total)
    {
        this.total = Math.max(0, total);
        this.current = Mth.clamp(current, 0, this.total);
        return this;
    }

    /** The fill colour; XP green by default. Use a tier's rarity colour for a per-tier bar. */
    public Progress setFillColor(int color)
    {
        this.fillColor = color;
        return this;
    }

    public int current()
    {
        return current;
    }

    public int total()
    {
        return total;
    }

    /** Filled width in whole pixels for a bar {@code inner} pixels wide. */
    public static int filled(int current, int total, int inner)
    {
        return total <= 0 ? 0 : (int)((long)inner * current / total);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        int barY = getBottom() - BAR_H;
        if(getHeight() > BAR_H)
        {
            String count = current + "/" + total;
            int cw = UiDraw.font().width(count);
            UiTokens t = UiTheme.tokens();
            UiDraw.label(g, getMessage(), getX(), getY(), getWidth() - cw - UiTokens.XS, t.textPrimary(), mouseX, mouseY);
            g.text(UiDraw.font(), count, getRight() - cw, getY(), t.textSecondary(), false);
        }
        int inner = getWidth() - 2;
        if(style == Style.XP)
        {
            g.fill(getX(), barY, getRight(), barY + BAR_H, Cobble.FMT_BLACK);
            g.fill(getX() + 1, barY + 1, getRight() - 1, barY + BAR_H - 1, Cobble.XP_TRACK);
        }
        else
        {
            g.outline(getX(), barY, getWidth(), BAR_H, Cobble.FMT_WHITE);
        }
        int f = filled(current, total, inner);
        if(f > 0)
        {
            g.fill(getX() + 1, barY + 1, getX() + 1 + f, barY + BAR_H - 1, fillColor);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        output.add(NarratedElementType.TITLE, Component.translatable("ichunutil_port.ui.progress.narration", getMessage(), current, total));
    }
}
