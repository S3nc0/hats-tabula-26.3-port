/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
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

    /**
     * A grid cell in the Cobble M3 slot look: a sunken slot with vanilla's hover highlight, a white frame when selected
     * and a 1px strip in {@code accentColor} (e.g. the tier's rarity colour) along the bottom.
     */
    public static void draw(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hovered, boolean selected, int accentColor)
    {
        UiDraw.slot(g, x, y, w, h);
        UiDraw.slotOverlay(g, x, y, w, h, hovered, selected);
        if(!selected)
        {
            g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, accentColor);
        }
    }
}
