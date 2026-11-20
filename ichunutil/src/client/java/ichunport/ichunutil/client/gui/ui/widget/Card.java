/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The card look for grid cells (ADR-010 {@code Card}). Cards live inside a {@link VirtualGrid}, which owns selection,
 * keyboard activation (Enter/Space) and narration, so a card is drawing only: background by state, and an accent (or
 * custom) border when selected.
 */
public final class Card
{
    private Card() {}

    public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean selected)
    {
        draw(g, x, y, w, h, hovered, selected, UiTheme.tokens().accent());
    }

    /** As {@link #draw(GuiGraphicsExtractor, int, int, int, int, boolean, boolean)} with the selected border colour given (e.g. rarity). */
    public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean selected, int selectedBorder)
    {
        UiTokens t = UiTheme.tokens();
        int fill = selected ? t.surfacePressed() : hovered ? t.surfaceHover() : t.surfaceRaised();
        UiDraw.box(g, x, y, w, h, UiTokens.RADIUS_CONTROL, fill, selected ? selectedBorder : t.border());
        if(selected)
        {
            UiDraw.border(g, x + 1, y + 1, w - 2, h - 2, UiTokens.RADIUS_CONTROL - 1, selectedBorder);
        }
    }
}
