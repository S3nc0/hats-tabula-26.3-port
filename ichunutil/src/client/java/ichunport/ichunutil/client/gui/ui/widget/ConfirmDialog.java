/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.Cobble;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * A modal yes/no dialog (ADR-010 {@code Modal}/{@code ConfirmDialog}): scrim over the parent, title, wrapped message,
 * Cancel and a confirm button (danger style when the action destroys something). Esc = cancel, Enter (with nothing
 * focused) = confirm. The result is delivered after the parent screen is back.
 */
public class ConfirmDialog extends OverlayScreen
{
    private static final int MAX_W = 280;

    private final Component message;
    private final Component confirmLabel;
    private final boolean danger;
    private final Consumer<Boolean> result;
    private int boxX, boxY, boxW, boxH;
    private List<FormattedCharSequence> lines = List.of();

    public ConfirmDialog(@Nullable Screen parent, Component title, Component message, Component confirmLabel, boolean danger, Consumer<Boolean> result)
    {
        super(parent, title, false, false);
        this.message = message;
        this.confirmLabel = confirmLabel;
        this.danger = danger;
        this.result = result;
    }

    /**
     * Cobble M3 Dialog, the way vanilla asks: a full screen over the dimmed background with a white title, gray
     * message lines and two half-width buttons, the confirming one on the left and Cancel on the right.
     */
    @Override
    protected void init()
    {
        boxW = Math.min(MAX_W, width - 2 * UiTokens.SM);
        lines = font.split(message, boxW);
        int textH = lines.size() * (UiTokens.LINE_HEIGHT + UiTokens.LINE_GAP);
        int buttonW = Math.min(150, (boxW - UiTokens.SM) / 2);
        boxH = Math.min(height - 2 * UiTokens.SM, UiTokens.LINE_HEIGHT + UiTokens.XL + textH + UiTokens.XL + UiTokens.CONTROL_HEIGHT);
        boxX = (width - boxW) / 2;
        boxY = (height - boxH) / 2;
        int by = boxY + boxH - UiTokens.CONTROL_HEIGHT;
        int bx = (width - 2 * buttonW - UiTokens.SM) / 2;
        TextButton confirm = new TextButton(bx, by, buttonW, UiTokens.CONTROL_HEIGHT, confirmLabel,
                danger ? TextButton.Variant.DANGER : TextButton.Variant.SECONDARY, b -> finish(true));
        TextButton cancel = new TextButton(bx + buttonW + UiTokens.SM, by, buttonW, UiTokens.CONTROL_HEIGHT, CommonComponents.GUI_CANCEL,
                TextButton.Variant.SECONDARY, b -> finish(false));
        addRenderableWidget(confirm);
        addRenderableWidget(cancel);
    }

    private void finish(boolean ok)
    {
        minecraft.gui.setScreen(parent);
        result.accept(ok);
    }

    @Override
    public void onClose()
    {
        finish(false);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(event.isConfirmation() && getFocused() == null)
        {
            finish(true);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        String title = UiDraw.truncate(font, getTitle().getString(), boxW);
        g.centeredText(font, title, width / 2, boxY, Cobble.FMT_WHITE);
        int y = boxY + UiTokens.LINE_HEIGHT + UiTokens.XL;
        int maxY = boxY + boxH - UiTokens.CONTROL_HEIGHT - UiTokens.SM;
        for(FormattedCharSequence line : lines)
        {
            if(y + UiTokens.LINE_HEIGHT > maxY)
            {
                break;
            }
            g.centeredText(font, line, width / 2, y, Cobble.FMT_GRAY);
            y += UiTokens.LINE_HEIGHT + UiTokens.LINE_GAP;
        }
    }

    @Override
    public Component getNarrationMessage()
    {
        return CommonComponents.joinForNarration(getTitle(), message);
    }
}
