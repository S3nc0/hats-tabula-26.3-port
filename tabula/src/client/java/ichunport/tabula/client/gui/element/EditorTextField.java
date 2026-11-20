/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * ElementTextField with a focus-loss callback and editable/focus helpers for Tabula's inspector panels.
 */
package ichunport.tabula.client.gui.element;

import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementTextField;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class EditorTextField extends ElementTextField
{
    @Nullable
    private Runnable focusLostHandler;
    private boolean editable = true;

    public EditorTextField(@NotNull Fragment<?> parent)
    {
        super(parent);
    }

    public EditorTextField setFocusLostHandler(@Nullable Runnable handler)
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
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(!editable)
        {
            return false;
        }
        return super.mouseClicked(event, doubleClick);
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
    public void unfocus(@Nullable GuiEventListener guiReplacing)
    {
        super.unfocus(guiReplacing);
        if(focusLostHandler != null)
        {
            focusLostHandler.run();
        }
    }
}
