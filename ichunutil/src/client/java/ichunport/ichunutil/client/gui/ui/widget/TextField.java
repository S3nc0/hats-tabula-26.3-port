/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The kit's only text input (ADR-010): a vanilla {@link EditBox}, so SDL3 text input and IME follow focus the vanilla
 * way ({@code Minecraft.onTextInputFocusChange} in {@code EditBox.setFocused}), restyled with the theme tokens.
 * {@link #onCommit} runs on Enter and when focus leaves with a changed value.
 *
 * <p>Restyling: {@code EditBox} draws its sprite only when {@code isBordered()} is true, but places text with its
 * private {@code bordered} field (4px padding). We keep the field true and report {@code isBordered() == false} to
 * skip the sprite, and fix {@code getInnerWidth()} to the bordered width.
 */
public class TextField extends EditBox
{
    private @Nullable Consumer<String> onCommit;
    private String committed = "";

    public TextField(int x, int y, int width, int height, Component narration)
    {
        super(UiDraw.font(), x, y, width, height, narration);
    }

    public TextField(int width, Component narration)
    {
        this(0, 0, width, UiTokens.CONTROL_HEIGHT, narration);
    }

    public TextField hint(Component hint)
    {
        setHint(hint.copy().withStyle(Style.EMPTY.withColor(UiTheme.tokens().textMuted())));
        return this;
    }

    public TextField onChange(Consumer<String> responder)
    {
        setResponder(responder);
        return this;
    }

    public TextField onCommit(Consumer<String> onCommit)
    {
        this.onCommit = onCommit;
        return this;
    }

    /** Sets the text without firing {@link #onCommit}. */
    public void setText(String value)
    {
        setValue(value);
        committed = value;
    }

    protected void commit()
    {
        String v = getValue();
        if(onCommit != null && !v.equals(committed))
        {
            committed = v;
            onCommit.accept(v);
        }
    }

    @Override
    public boolean isBordered()
    {
        return false;
    }

    @Override
    public int getInnerWidth()
    {
        return getWidth() - 8;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(isFocused() && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER))
        {
            commit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void setFocused(boolean focused)
    {
        boolean was = isFocused();
        super.setFocused(focused);
        if(was && !isFocused())
        {
            commit();
        }
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        if(!isVisible())
        {
            return;
        }
        UiTokens t = UiTheme.tokens();
        boolean on = isActive();
        int border = !on ? t.disabledFill() : isFocused() ? t.accent() : isHovered() ? t.textMuted() : t.border();
        UiDraw.box(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, on ? t.surfaceRaised() : t.disabledFill(), border);
        setTextColor(t.textPrimary());
        setTextColorUneditable(t.disabledText());
        setTextShadow(false); // ADR-010 typography: no shadow on body text (EditBox draws one by default)
        g.enableScissor(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1);
        super.extractWidgetRenderState(g, mouseX, mouseY, a);
        g.disableScissor();
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }
}
