/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

/**
 * Base for UI kit screens. Two differences from a plain vanilla {@link Screen}:
 * <ul>
 * <li>A click on empty space clears focus (vanilla keeps it), so a text field stops capturing keys and SDL3 text input
 * ends as soon as the user clicks away, and screen shortcuts work again.</li>
 * <li>The background is the theme's {@code background} token over the vanilla blur/panorama.</li>
 * </ul>
 */
public abstract class UiScreen extends Screen
{
    protected UiScreen(Component title)
    {
        super(title);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(super.mouseClicked(event, doubleClick))
        {
            return true;
        }
        setFocused(null);
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractBackground(g, mouseX, mouseY, a);
        g.fill(0, 0, width, height, ARGB.color(0xD8, UiTheme.tokens().background() & 0xFFFFFF));
    }
}
