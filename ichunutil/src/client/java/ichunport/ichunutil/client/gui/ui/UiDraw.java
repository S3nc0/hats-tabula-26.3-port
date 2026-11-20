/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.renderer.RenderPipelines;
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

    /** Filled rectangle. Cobble M3 has no rounded corners, so {@code radius} is ignored (kept for API stability). */
    public static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color)
    {
        if(w <= 0 || h <= 0 || ARGB.alpha(color) == 0)
        {
            return;
        }
        g.fill(x, y, x + w, y + h, color); // Cobble M3: pixels do not round, radius is ignored
    }

    /** A 1px outline ({@code radius} ignored, see {@link #rect}). */
    public static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int color)
    {
        if(w <= 0 || h <= 0 || ARGB.alpha(color) == 0)
        {
            return;
        }
        g.outline(x, y, w, h, color); // Cobble M3: square, radius is ignored
    }

    /** Fill plus border, the usual card/control look. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius, int fill, int border)
    {
        rect(g, x, y, w, h, radius, fill);
        border(g, x, y, w, h, radius, border);
    }

    /**
     * Hover and keyboard focus (one state in Cobble M3): a 1px white border on the control's own edge, the way vanilla
     * highlights a button. {@code radius} is ignored.
     */
    public static void focusRing(GuiGraphicsExtractor g, int x, int y, int w, int h, int radius)
    {
        g.outline(x, y, w, h, UiTheme.tokens().focusRing());
    }

    /**
     * A Cobble M3 raised surface: 1px {@code border} outline with the corner pixels notched, a 1px bevel (light
     * top-left, dark bottom-right) and the fill. Panels use {@code surface}; nested groups {@code surfaceRaised}.
     */
    public static void raised(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill)
    {
        if(w < 4 || h < 4)
        {
            rect(g, x, y, w, h, 0, fill);
            return;
        }
        UiTokens t = UiTheme.tokens();
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        g.fill(x + 1, y, x + w - 1, y + 1, t.border());
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, t.border());
        g.fill(x, y + 1, x + 1, y + h - 1, t.border());
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, t.border());
        g.fill(x + 1, y + 1, x + w - 2, y + 2, t.bevelLight());
        g.fill(x + 1, y + 2, x + 2, y + h - 2, t.bevelLight());
        g.fill(x + 2, y + h - 2, x + w - 1, y + h - 1, t.bevelDark());
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, t.bevelDark());
    }

    /** The panel look: {@link #raised} in {@code surface}. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h)
    {
        raised(g, x, y, w, h, UiTheme.tokens().surface());
    }

    /** A sunken well (slots, previews): the fill with a 1px dark top-left and light bottom-right edge. */
    public static void sunken(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill)
    {
        UiTokens t = UiTheme.tokens();
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1, t.sunkenShade());
        g.fill(x, y + 1, x + 1, y + h - 1, t.sunkenShade());
        g.fill(x + 1, y + h - 1, x + w, y + h, t.sunkenLight());
        g.fill(x + w - 1, y, x + w, y + h - 1, t.sunkenLight());
    }

    /**
     * An item-slot cell: sunken {@code slot} fill; hover/focus draw vanilla's highlight overlay, selection a white
     * 1px frame inside the bevel. Call {@link #slotOverlay} after drawing the item so the highlight sits over it.
     */
    public static void slot(GuiGraphicsExtractor g, int x, int y, int w, int h)
    {
        sunken(g, x, y, w, h, UiTheme.tokens().slot());
    }

    /** The hover highlight and selection frame of a {@link #slot}, drawn over its content. */
    public static void slotOverlay(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean selected)
    {
        UiTokens t = UiTheme.tokens();
        if(hovered || selected)
        {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, t.slotHighlight());
        }
        if(selected)
        {
            g.outline(x + 1, y + 1, w - 2, h - 2, t.focusRing());
        }
    }

    /**
     * A stone button background from vanilla-style 9-slice sprites ({@link Cobble#BUTTON} and friends), so resource
     * packs restyle it.
     */
    public static void stone(GuiGraphicsExtractor g, WidgetSprites sprites, int x, int y, int w, int h, boolean active, boolean highlighted)
    {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprites.get(active, highlighted), x, y, w, h);
    }

    /** The button label colour for a state: white, yellow when hovered or focused, gray when inactive. */
    public static int buttonLabelColor(boolean active, boolean highlighted)
    {
        return !active ? Cobble.BUTTON_LABEL_DISABLED : highlighted ? Cobble.BUTTON_LABEL_HOVER : Cobble.BUTTON_LABEL;
    }

    /** A centred button label: shadowed when active, plain gray when not, truncated to fit. */
    public static void buttonLabel(GuiGraphicsExtractor g, Component text, int x, int y, int w, int h, boolean active, boolean highlighted)
    {
        Font font = font();
        String shown = truncate(font, text.getString(), w - 6);
        g.text(font, shown, x + (w - font.width(shown)) / 2, y + (h - 8) / 2, buttonLabelColor(active, highlighted), active);
    }

    /**
     * A selection-list row (vanilla world list): hover gives a dark-gray border, selection a white border on black.
     * Returns the colour to draw the row's main text in.
     */
    public static int listRow(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean selected)
    {
        if(selected)
        {
            g.fill(x, y, x + w, y + h, Cobble.FMT_BLACK);
            g.outline(x, y, w, h, Cobble.FMT_WHITE);
            return Cobble.FMT_WHITE;
        }
        if(hovered)
        {
            g.outline(x, y, w, h, Cobble.FMT_DARK_GRAY);
        }
        return UiTheme.tokens().textPrimary();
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

    /** A tier chip: rarity colour at 25 % as fill, 1px rarity border, tier name in the rarity colour (square, Cobble M3). */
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
