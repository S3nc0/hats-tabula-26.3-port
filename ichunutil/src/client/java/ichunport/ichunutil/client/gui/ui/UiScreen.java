/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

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

    // The background is vanilla's (blurred, dimmed world in game; panorama on the title screen): Cobble M3's
    // "backdrop" stands in for exactly that. Text drawn straight on it is white with the drop shadow.
}
