/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 */
package ichunport.ichunutil.client.gui.ui.widget;

import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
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
        super(parent, title, true);
        this.message = message;
        this.confirmLabel = confirmLabel;
        this.danger = danger;
        this.result = result;
    }

    @Override
    protected void init()
    {
        boxW = Math.min(MAX_W, width - 2 * UiTokens.SM);
        lines = font.split(message, boxW - 2 * UiTokens.LG);
        int textH = lines.size() * (UiTokens.LINE_HEIGHT + UiTokens.LINE_GAP);
        boxH = Math.min(height - 2 * UiTokens.SM, UiTokens.LG + 12 + UiTokens.SM + textH + UiTokens.LG + UiTokens.CONTROL_HEIGHT + UiTokens.LG);
        boxX = (width - boxW) / 2;
        boxY = (height - boxH) / 2;
        int by = boxY + boxH - UiTokens.LG - UiTokens.CONTROL_HEIGHT;
        TextButton confirm = new TextButton(confirmLabel, danger ? TextButton.Variant.DANGER : TextButton.Variant.PRIMARY, b -> finish(true));
        TextButton cancel = new TextButton(CommonComponents.GUI_CANCEL, TextButton.Variant.SECONDARY, b -> finish(false));
        confirm.setPosition(boxX + boxW - UiTokens.LG - confirm.getWidth(), by);
        cancel.setPosition(confirm.getX() - UiTokens.SM - cancel.getWidth(), by);
        addRenderableWidget(cancel);
        addRenderableWidget(confirm);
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
        UiTokens t = UiTheme.tokens();
        UiDraw.box(g, boxX, boxY, boxW, boxH, UiTokens.RADIUS_PANEL, t.surfaceRaised(), t.border());
        UiDraw.label(g, getTitle().copy().withStyle(s -> s.withBold(true)), boxX + UiTokens.LG, boxY + UiTokens.LG,
                boxW - 2 * UiTokens.LG, danger ? t.danger() : t.textPrimary(), mouseX, mouseY);
        int y = boxY + UiTokens.LG + 12 + UiTokens.SM;
        int maxY = boxY + boxH - UiTokens.LG - UiTokens.CONTROL_HEIGHT - UiTokens.SM;
        for(FormattedCharSequence line : lines)
        {
            if(y + UiTokens.LINE_HEIGHT > maxY)
            {
                break;
            }
            g.text(font, line, boxX + UiTokens.LG, y, t.textSecondary(), false);
            y += UiTokens.LINE_HEIGHT + UiTokens.LINE_GAP;
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    @Override
    public Component getNarrationMessage()
    {
        return CommonComponents.joinForNarration(getTitle(), message);
    }
}
