/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * A {@link TextField} with a search icon and a clear button on the right. {@code onSearch} fires 100 ms after the
 * last keystroke (debounced; checked each frame), and at once on Enter or clear.
 */
public final class SearchBox extends TextField
{
    public static final long DEBOUNCE_MS = 100;
    private static final int ICON_W = 12;

    private final Consumer<String> onSearch;
    private String fired = "";
    private long changedAt = -1;

    public SearchBox(int x, int y, int width, Component narration, Consumer<String> onSearch)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, narration);
        this.onSearch = onSearch;
        setResponder(v -> changedAt = System.currentTimeMillis());
    }

    private void fire()
    {
        changedAt = -1;
        if(!getValue().equals(fired))
        {
            fired = getValue();
            onSearch.accept(fired);
        }
    }

    @Override
    protected void commit()
    {
        fire();
    }

    @Override
    public int getInnerWidth()
    {
        return getWidth() - 8 - ICON_W;
    }

    private boolean overClear(double mx, double my)
    {
        return !getValue().isEmpty() && mx >= getRight() - ICON_W - 2 && mx < getRight() && my >= getY() && my < getBottom();
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick)
    {
        if(overClear(event.x(), event.y()))
        {
            setValue("");
            fire();
            return;
        }
        super.onClick(event, doubleClick);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        if(changedAt >= 0 && System.currentTimeMillis() - changedAt >= DEBOUNCE_MS)
        {
            fire();
        }
        super.extractWidgetRenderState(g, mouseX, mouseY, a);
        UiTokens t = UiTheme.tokens();
        int ix = getRight() - ICON_W - 1, iy = getY() + (getHeight() - 8) / 2;
        if(getValue().isEmpty())
        {
            UiIcon.SEARCH.draw(g, ix, iy, 8, 8, t.textMuted());
        }
        else
        {
            UiIcon.CLOSE.draw(g, ix, iy, 8, 8, overClear(mouseX, mouseY) ? t.textPrimary() : t.textMuted());
        }
    }
}
