/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * ElementNumberInput with a focus-loss callback and editable/focus helpers for Tabula's inspector panels.
 */
package ichunport.tabula.client.gui.element;

import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementNumberInput;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class EditorNumberInput extends ElementNumberInput
{
    @Nullable
    private Runnable focusLostHandler;
    private boolean editable = true;

    public EditorNumberInput(@NotNull Fragment<?> parent, boolean isDouble)
    {
        super(parent, isDouble);
    }

    public EditorNumberInput setFocusLostHandler(@Nullable Runnable handler)
    {
        this.focusLostHandler = handler;
        return this;
    }

    public void setEditable(boolean editable)
    {
        this.editable = editable;
        if(widget != null)
        {
            widget.setEditable(editable);
        }
    }

    public boolean isEditable()
    {
        return editable;
    }

    public boolean isFieldFocused()
    {
        return widget != null && widget.isFocused();
    }

    @Override
    public void init()
    {
        super.init();
        if(widget != null)
        {
            widget.setEditable(editable);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(!editable)
        {
            return false;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(!editable)
        {
            return false;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void unfocus(@Nullable GuiEventListener guiReplacing)
    {
        super.unfocus(guiReplacing);
        if(focusLostHandler != null)
        {
            focusLostHandler.run();
        }
    }
}
