/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiIcon;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * A button showing the chosen option; pressing it opens a popup list over the screen (an {@link OverlayScreen}, so
 * the popup owns input). In the popup: Up/Down/Page/Home/End move, Enter or a click chooses, Esc or a click outside
 * closes. Up/Down on the closed dropdown also change the choice.
 */
public class Dropdown<T> extends AbstractButton
{
    private static final int ROW_H = 14, MAX_ROWS = 8;

    private final Component name;
    private final List<T> options;
    private final Function<T, Component> label;
    private final BiConsumer<Integer, T> onChange;
    private int selected;

    public Dropdown(int x, int y, int width, Component name, List<T> options, int selected, Function<T, Component> label, BiConsumer<Integer, T> onChange)
    {
        super(x, y, width, UiTokens.CONTROL_HEIGHT, name);
        this.name = name;
        this.options = List.copyOf(options);
        this.label = label;
        this.onChange = onChange;
        this.selected = Math.max(0, Math.min(options.size() - 1, selected));
    }

    public int selectedIndex()
    {
        return selected;
    }

    public T selectedOption()
    {
        return options.get(selected);
    }

    public void choose(int index)
    {
        int i = Math.max(0, Math.min(options.size() - 1, index));
        if(i != selected)
        {
            selected = i;
            onChange.accept(i, options.get(i));
        }
    }

    @Override
    public void onPress(InputWithModifiers input)
    {
        if(!options.isEmpty())
        {
            Minecraft mc = Minecraft.getInstance();
            mc.gui.setScreen(new Popup(mc.gui.screen()));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(active && (event.isUp() || event.isDown()))
        {
            choose(selected + (event.isUp() ? -1 : 1));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        int fill = !active ? t.disabledFill() : isHovered() ? t.surfaceHover() : t.surfaceRaised();
        UiDraw.box(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, fill, active ? t.border() : t.disabledFill());
        Component text = options.isEmpty() ? Component.empty() : label.apply(options.get(selected));
        UiDraw.label(g, text, getX() + UiTokens.XS + 1, getY() + (getHeight() - 8) / 2, getWidth() - 2 * UiTokens.XS - 12,
                active ? t.textPrimary() : t.disabledText(), mouseX, mouseY);
        UiIcon.CHEVRON_DOWN.draw(g, getRight() - 12, getY() + (getHeight() - 8) / 2, 8, 8, active ? t.textSecondary() : t.disabledText());
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }

    @Override
    protected MutableComponent createNarrationMessage()
    {
        return CommonComponents.optionNameValue(name, options.isEmpty() ? Component.empty() : label.apply(options.get(selected)));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        defaultButtonNarrationText(output);
        output.add(NarratedElementType.POSITION, Component.translatable("narrator.position.list", selected + 1, options.size()));
    }

    /** The open list. */
    private final class Popup extends OverlayScreen
    {
        private VirtualGrid<T> list;

        private Popup(Screen parent)
        {
            super(parent, name, false);
        }

        @Override
        protected void init()
        {
            int rows = Math.min(MAX_ROWS, options.size());
            int h = rows * ROW_H + 2;
            int w = Math.max(Dropdown.this.getWidth(), 60);
            int x = Math.min(Dropdown.this.getX(), width - w - UiTokens.XS);
            int y = Dropdown.this.getBottom() + 1;
            if(y + h > height - UiTokens.XS)
            {
                y = Math.max(UiTokens.XS, Dropdown.this.getY() - 1 - h);
            }
            list = VirtualGrid.list(x + 1, y + 1, w - 2, h - 2, name, ROW_H, (g, item, i, cx, cy, cw, ch, hovered, sel, mx, my) -> {
                UiTokens t = UiTheme.tokens();
                if(sel || hovered)
                {
                    UiDraw.rect(g, cx, cy, cw, ch, UiTokens.RADIUS_CONTROL, sel ? t.surfacePressed() : t.surfaceHover());
                }
                UiDraw.label(g, label.apply(item), cx + UiTokens.XS, cy + (ch - 8) / 2, cw - 2 * UiTokens.XS,
                        i == selected ? t.accent() : t.textPrimary(), mx, my);
            }, label).onActivate((i, item) -> pick(i));
            list.setItems(options);
            list.select(selected);
            addRenderableWidget(list);
            setInitialFocus(list);
        }

        private void pick(int index)
        {
            onClose();
            choose(index);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
        {
            if(!list.isMouseOver(event.x(), event.y()))
            {
                onClose();
                return true;
            }
            int i = list.indexAt(event.x(), event.y());
            if(i >= 0)
            {
                pick(i);
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
        {
            UiTokens t = UiTheme.tokens();
            UiDraw.box(g, list.getX() - 1, list.getY() - 1, list.getWidth() + 2, list.getHeight() + 2, UiTokens.RADIUS_CONTROL, t.surfaceRaised(), t.border());
            super.extractRenderState(g, mouseX, mouseY, a);
        }
    }
}
