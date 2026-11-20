package ichunport.hats.client.gui.element;

import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementScrollBar;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Horizontal slider extending BNS {@link ElementScrollBar} with click-on-track jumping and keyboard arrow adjustment.
 */
public class ElementColourSlider extends ElementScrollBar
{
    public boolean disabled;
    private boolean focused;

    public ElementColourSlider(@NotNull Fragment<?> parent, float scrollBarSize)
    {
        super(parent, Orientation.HORIZONTAL, scrollBarSize);
    }

    @Override
    public boolean isFocused()
    {
        return focused;
    }

    @Override
    public void setFocused(boolean focused)
    {
        this.focused = focused;
    }

    @Override
    public @Nullable ComponentPath getCurrentFocusPath()
    {
        return focused ? ComponentPath.leaf(this) : null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(disabled)
        {
            return false;
        }
        if(isMouseOver(event.x(), event.y()))
        {
            pos = new MousePos((int)event.x(), (int)event.y());
            setFromMouseX(event.x());
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double distX, double distY)
    {
        if(disabled || pos == null)
        {
            return false;
        }
        setFromMouseX(event.x());
        pos.x = (int)event.x();
        pos.y = (int)event.y();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(disabled)
        {
            return false;
        }
        if(event.isLeft())
        {
            setScrollProg(scrollProg - 0.05F);
            return true;
        }
        if(event.isRight())
        {
            setScrollProg(scrollProg + 0.05F);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event)
    {
        return !disabled && !isFocused() ? ComponentPath.leaf(this) : null;
    }

    private void setFromMouseX(double mouseX)
    {
        int thumbW = Math.max(8, (int)(width * getScrollbarSize()));
        double space = Math.max(1.0, width - thumbW);
        double frac = (mouseX - getLeft() - thumbW * 0.5) / space;
        setScrollProg(Mth.clamp((float)frac, 0F, 1F));
    }
}
