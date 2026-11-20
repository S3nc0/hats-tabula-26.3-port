/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

/** A labelled button in one of four Cobble M3 variants. Enter/Space press it (vanilla {@code AbstractButton}). */
public class TextButton extends AbstractButton
{
    public enum Variant { PRIMARY, SECONDARY, GHOST, DANGER }

    private final Variant variant;
    private final Consumer<TextButton> action;
    private boolean onBackdrop;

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

    /**
     * Text buttons sit on a Panel by default (label in {@code textPrimary}); on the screen backdrop they need the
     * white, shadowed label. Only affects {@link Variant#GHOST}.
     */
    public TextButton onBackdrop(boolean onBackdrop)
    {
        this.onBackdrop = onBackdrop;
        return this;
    }

    /**
     * Cobble M3: PRIMARY is the filled green button (one per screen), SECONDARY the vanilla stone button, DANGER the
     * red one for confirm screens, GHOST a text link. Hover and keyboard focus are one state (white border, yellow
     * label); press has no visual (vanilla plays the click sound).
     */
    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        boolean lit = active && isHoveredOrFocused();
        if(variant == Variant.GHOST)
        {
            int color = !active ? UiTheme.tokens().textMuted() : onBackdrop ? Cobble.FMT_WHITE : UiTheme.tokens().textPrimary();
            Component label = lit ? getMessage().copy().withStyle(s -> s.withUnderlined(true)) : getMessage();
            Font font = UiDraw.font();
            String shown = UiDraw.truncate(font, label.getString(), getWidth() - 2);
            Component text = shown.equals(label.getString()) ? label : Component.literal(shown).withStyle(label.getStyle());
            g.text(font, text, getX() + (getWidth() - font.width(text)) / 2, getY() + (getHeight() - 8) / 2, color, onBackdrop && active);
            extractTruncationTooltip(g, shown, mouseX, mouseY);
            return;
        }
        WidgetSprites sprites = switch(variant)
        {
            case PRIMARY -> Cobble.BUTTON_PRIMARY;
            case DANGER -> Cobble.BUTTON_DANGER;
            default -> Cobble.BUTTON;
        };
        UiDraw.stone(g, sprites, getX(), getY(), getWidth(), getHeight(), active, lit);
        extractLabel(g, UiDraw.buttonLabelColor(active, lit), mouseX, mouseY);
    }

    protected void extractLabel(GuiGraphicsExtractor g, int color, int mouseX, int mouseY)
    {
        int room = getWidth() - 2 * UiTokens.XS;
        String shown = UiDraw.truncate(UiDraw.font(), getMessage().getString(), room);
        int w = UiDraw.font().width(shown);
        // vanilla draws button labels with the drop shadow, except on inactive buttons
        g.text(UiDraw.font(), shown, getX() + (getWidth() - w) / 2, getY() + (getHeight() - 8) / 2, color, active);
        extractTruncationTooltip(g, shown, mouseX, mouseY);
    }

    private void extractTruncationTooltip(GuiGraphicsExtractor g, String shown, int mouseX, int mouseY)
    {
        if(!shown.equals(getMessage().getString()) && isHovered())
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
