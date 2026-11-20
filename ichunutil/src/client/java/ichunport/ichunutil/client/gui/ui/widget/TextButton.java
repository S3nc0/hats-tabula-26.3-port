/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiAnim;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/** A labelled button in one of four ADR-010 variants. Enter/Space press it (vanilla {@code AbstractButton}). */
public class TextButton extends AbstractButton
{
    public enum Variant { PRIMARY, SECONDARY, GHOST, DANGER }

    private final Variant variant;
    private final Consumer<TextButton> action;
    private final UiAnim hover = new UiAnim(0F);

    public TextButton(int x, int y, int width, int height, Component label, Variant variant, Consumer<TextButton> action)
    {
        super(x, y, width, height, label);
        this.variant = variant;
        this.action = action;
    }

    public TextButton(Component label, Variant variant, Consumer<TextButton> action)
    {
        this(0, 0, UiDraw.font().width(label) + 2 * UiTokens.SM + 2, UiTokens.CONTROL_HEIGHT, label, variant, action);
    }

    public Variant variant()
    {
        return variant;
    }

    @Override
    public void onPress(InputWithModifiers input)
    {
        action.accept(this);
    }

    /** True while the left button is held on this button. */
    protected boolean pressed()
    {
        return active && isHovered() && Minecraft.getInstance().mouseHandler.isLeftPressed();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        UiTokens t = UiTheme.tokens();
        hover.target(active && isHovered() ? 1F : 0F);
        float h = hover.get();
        int fill, border, text;
        if(!active)
        {
            fill = t.disabledFill();
            border = t.disabledFill();
            text = t.disabledText();
        }
        else
        {
            switch(variant)
            {
                case PRIMARY -> {
                    fill = UiDraw.mix(t.accent(), t.textPrimary(), 0.15F * h);
                    border = fill;
                    text = t.accentText();
                }
                case DANGER -> {
                    fill = UiDraw.mix(t.surfaceRaised(), t.danger(), 0.25F * h);
                    border = t.danger();
                    text = t.danger();
                }
                case GHOST -> {
                    fill = UiDraw.mix(t.surfaceHover() & 0x00FFFFFF, t.surfaceHover(), h);
                    border = fill;
                    text = t.textPrimary();
                }
                default -> {
                    fill = UiDraw.mix(t.surfaceRaised(), t.surfaceHover(), h);
                    border = t.border();
                    text = t.textPrimary();
                }
            }
            if(pressed())
            {
                fill = variant == Variant.PRIMARY ? UiDraw.mix(t.accent(), 0xFF000000, 0.15F) : t.surfacePressed();
            }
        }
        UiDraw.box(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL, fill, border);
        extractLabel(g, text, mouseX, mouseY);
        if(UiDraw.showFocus(isFocused()))
        {
            UiDraw.focusRing(g, getX(), getY(), getWidth(), getHeight(), UiTokens.RADIUS_CONTROL);
        }
    }

    protected void extractLabel(GuiGraphicsExtractor g, int color, int mouseX, int mouseY)
    {
        int room = getWidth() - 2 * UiTokens.XS;
        String full = getMessage().getString();
        String shown = UiDraw.truncate(UiDraw.font(), full, room);
        int w = UiDraw.font().width(shown);
        g.text(UiDraw.font(), shown, getX() + (getWidth() - w) / 2, getY() + (getHeight() - 8) / 2, color, false);
        if(!shown.equals(full) && isHovered())
        {
            g.setTooltipForNextFrame(UiDraw.font(), getMessage(), mouseX, mouseY);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output)
    {
        defaultButtonNarrationText(output);
    }
}
