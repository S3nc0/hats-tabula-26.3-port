/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiScreen;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A screen drawn over its parent (the vanilla {@code FriendsOverlayScreen} pattern): the parent is drawn with the mouse
 * at (-1, -1) so nothing in it looks hovered, then an optional scrim. Being a real screen, it owns all input, so focus
 * is trapped and Esc closes it (back to the parent). The parent is re-initialised by {@code setScreen} when it
 * returns, so parent screens must rebuild their widgets from their own state in {@code init()}.
 */
public abstract class OverlayScreen extends UiScreen
{
    protected final @Nullable Screen parent;
    private final boolean scrim;
    private final boolean drawParent;

    protected OverlayScreen(@Nullable Screen parent, Component title, boolean scrim)
    {
        this(parent, title, scrim, true);
    }

    /**
     * @param drawParent false for a full replacement screen over the dimmed background (Cobble M3 dialogs), true for
     *                   a popup over the parent (dropdown lists, cheat sheets)
     */
    protected OverlayScreen(@Nullable Screen parent, Component title, boolean scrim, boolean drawParent)
    {
        super(title);
        this.parent = parent;
        this.scrim = scrim;
        this.drawParent = drawParent;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        if(!drawParent)
        {
            super.extractBackground(g, mouseX, mouseY, a);
        }
        else if(parent != null)
        {
            parent.extractBackground(g, -1, -1, a);
            g.nextStratum();
            parent.extractRenderState(g, -1, -1, a);
            g.nextStratum();
        }
        if(scrim)
        {
            g.fill(0, 0, width, height, UiTheme.tokens().scrim());
        }
    }

    @Override
    public void resize(int width, int height)
    {
        if(parent != null)
        {
            parent.resize(width, height);
        }
        super.resize(width, height);
    }

    @Override
    public void onClose()
    {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen()
    {
        return parent == null || parent.isPauseScreen();
    }

    @Override
    public boolean isInGameUi()
    {
        return parent != null && parent.isInGameUi();
    }
}
