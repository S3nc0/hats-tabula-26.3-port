/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/**
 * Drawing helpers for the UI kit. Pixel-art shapes only: a "rounded" rectangle has its corners stepped off pixel by
 * pixel with {@code fill} (radius 0, 2 or 3 GUI px), so no textures are involved and any token colour works.
 */
public final class UiDraw
{
    public static final String ELLIPSIS = "…";

    private UiDraw() {}

    public static Font font()
    {
        return Minecraft.getInstance().font;
    }

    /** Filled rectangle with stepped corners. */
    public static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color)
    {
        if(w <= 0 || h <= 0 || ARGB.alpha(color) == 0)
        {
            return;
        }
        int r = Math.min(radius, Math.min(w, h) / 2);
        if(r <= 0)
        {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x, y + r, x + w, y + h - r, color);
        for(int i = 0; i < r; i++)
        {
            int inset = r - i; // row 0 is inset r, row r-1 is inset 1
            g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    /** A 1px outline following the same stepped corners as {@link #rect}. */
    public static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color)
    {
        if(w <= 0 || h <= 0 || ARGB.alpha(color) == 0)
        {
            return;
        }
        int r = Math.min(radius, Math.min(w, h) / 2);
        if(r <= 0)
        {
            g.outline(x, y, w, h, color);
            return;
        }
        g.fill(x + r, y, x + w - r, y + 1, color);
        g.fill(x + r, y + h - 1, x + w - r, y + h, color);
        g.fill(x, y + r, x + 1, y + h - r, color);
        g.fill(x + w - 1, y + r, x + w, y + h - r, color);
        for(int i = 1; i < r; i++) // the diagonal steps
        {
            int inset = r - i;
            g.fill(x + inset, y + i, x + inset + 1, y + i + 1, color);
            g.fill(x + w - inset - 1, y + i, x + w - inset, y + i + 1, color);
            g.fill(x + inset, y + h - 1 - i, x + inset + 1, y + h - i, color);
            g.fill(x + w - inset - 1, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    /** Fill plus border, the usual card/control look. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int fill, int border)
    {
        rect(g, x, y, w, h, radius, fill);
        border(g, x, y, w, h, radius, border);
    }

    /** The keyboard focus ring: 1px {@code focusRing} outline 1px outside the control. */
    public static void focusRing(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius)
    {
        border(g, x - 2, y - 2, w + 4, h + 4, radius + 1, UiTheme.tokens().focusRing());
    }

    /** True when the focus ring should show: focused and the last input was the keyboard (vanilla behaviour). */
    public static boolean showFocus(boolean focused)
    {
        return focused && Minecraft.getInstance().getLastInputType().isKeyboard();
    }

    /** Linear blend of two ARGB colours, t in 0..1. */
    public static int mix(int a, int b, float t)
    {
        return ARGB.srgbLerp(Math.max(0F, Math.min(1F, t)), a, b);
    }

    /** The text cut to {@code width} with "…" when it does not fit. */
    public static String truncate(Font font, String text, int width)
    {
        if(font.width(text) <= width)
        {
            return text;
        }
        int room = Math.max(0, width - font.width(ELLIPSIS));
        return font.plainSubstrByWidth(text, room) + ELLIPSIS;
    }

    /**
     * Single-line text that never leaves its box: truncated with "…", and the full text becomes the tooltip when the
     * mouse is over a truncated label. Returns true when it was truncated.
     */
    public static boolean label(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color, int mouseX, int mouseY)
    {
        Font font = font();
        String full = text.getString();
        String shown = truncate(font, full, width);
        g.text(font, shown, x, y, color, false);
        boolean cut = !shown.equals(full);
        if(cut && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + UiTokens.LINE_HEIGHT)
        {
            g.setTooltipForNextFrame(font, text, mouseX, mouseY);
        }
        return cut;
    }

    /** A tier chip (ADR-010): rarity colour at 25 % as fill, 1px rarity border, tier name in the rarity colour. */
    public static int chip(GuiGraphicsExtractor g, Component text, int x, int y, int color)
    {
        Font font = font();
        int w = font.width(text) + 2 * UiTokens.XS;
        int h = UiTokens.LINE_HEIGHT + 4;
        box(g, x, y, w, h, UiTokens.RADIUS_CONTROL, ARGB.color(0x40, color), color);
        g.text(font, text, x + UiTokens.XS, y + 3, color, false);
        return w;
    }
}
