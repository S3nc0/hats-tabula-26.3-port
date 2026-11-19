/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * New in the port: 26.3 removed EditBox.setFilter. BNS number/text fields rely on a filter to reject edits
 * (for example letters in a number field), so this restores the old behaviour: an edit whose result fails the
 * filter is undone, and the responder only ever sees accepted values.
 */
package ichunport.ichunutil.client.gui.bns.window.view.element;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Predicate;

public final class FilteredEditBox extends EditBox
{
    private Predicate<String> filter = s -> true;
    private Consumer<String> responder = s -> {};
    private boolean reverting;

    public FilteredEditBox(Font font, int x, int y, int width, int height, Component narration)
    {
        super(font, x, y, width, height, narration);
        super.setResponder(this::onChanged);
    }

    public void setFilter(Predicate<String> filter)
    {
        this.filter = filter != null ? filter : s -> true;
    }

    @Override
    public void setResponder(Consumer<String> responder)
    {
        this.responder = responder != null ? responder : s -> {};
    }

    private void onChanged(String value)
    {
        if(!reverting)
        {
            responder.accept(value);
        }
    }

    /** Matches the removed vanilla behaviour: a value that fails the filter is ignored. */
    @Override
    public void setValue(String value)
    {
        if(filter.test(value))
        {
            super.setValue(value);
        }
    }

    @Override
    public void insertText(String input)
    {
        guarded(() -> super.insertText(input));
    }

    @Override
    public void deleteCharsToPos(int pos)
    {
        guarded(() -> super.deleteCharsToPos(pos));
    }

    /**
     * Runs a vanilla edit with the responder muted, then either reports the new value or restores the old one.
     * (The selection collapses on a rejected edit; vanilla's highlight position isn't exposed.)
     */
    private void guarded(Runnable edit)
    {
        String before = getValue();
        int cursor = getCursorPosition();
        reverting = true;
        try
        {
            edit.run();
        }
        finally
        {
            reverting = false;
        }
        String after = getValue();
        if(after.equals(before))
        {
            return;
        }
        if(filter.test(after))
        {
            responder.accept(after);
        }
        else
        {
            reverting = true;
            try
            {
                super.setValue(before);
                setCursorPosition(cursor);
                setHighlightPos(cursor);
            }
            finally
            {
                reverting = false;
            }
        }
    }
}
