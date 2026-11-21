/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A surface behind a group of controls, with an optional title bar. Decoration only (add it with
 * {@code addRenderableOnly} before its controls); the controls stay ordinary screen children, so focus and tab order
 * are vanilla. Radius 3, or 0 when {@code docked} to a screen edge.
 */
public final class Panel implements Renderable
{
    public static final int TITLE_H = 16;

    private int x, y, w, h;
    private @Nullable Component title;
    private boolean docked;

    public Panel(int x, int y, int w, int h, @Nullable Component title)
    {
        setBounds(x, y, w, h);
        this.title = title;
    }

    public Panel setBounds(int x, int y, int w, int h)
    {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        return this;
    }

    public Panel setTitle(@Nullable Component title)
    {
        this.title = title;
        return this;
    }

    public Panel setDocked(boolean docked)
    {
        this.docked = docked;
        return this;
    }

    /** The area inside the padding and below the title, where controls go. */
    public ScreenRectangle content()
    {
        int top = title == null ? UiTokens.SM : TITLE_H + UiTokens.XS;
        return new ScreenRectangle(x + UiTokens.SM, y + top, Math.max(0, w - 2 * UiTokens.SM), Math.max(0, h - top - UiTokens.SM));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        // Cobble M3 Panel: raised surface with the 1px notch and bevel; the title flat in on-surface, the way vanilla
        // draws container titles (no bold, no shadow), with an outline-variant divider under it.
        UiTokens t = UiTheme.tokens();
        UiDraw.panel(g, x, y, w, h);
        if(title != null)
        {
            UiDraw.label(g, title, x + UiTokens.SM, y + (TITLE_H - 8) / 2 + 1, w - 2 * UiTokens.SM, t.textPrimary(), mouseX, mouseY);
            g.fill(x + 2, y + TITLE_H, x + w - 2, y + TITLE_H + 1, t.outlineVariant());
        }
    }
}
