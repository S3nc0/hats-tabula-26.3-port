/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Filename prompt OverlayScreen for Save As and Export to Hats.
 */
package ichunport.tabula.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import ichunport.ichunutil.client.gui.ui.UiDraw;
import ichunport.ichunutil.client.gui.ui.UiTheme;
import ichunport.ichunutil.client.gui.ui.UiTokens;
import ichunport.ichunutil.client.gui.ui.widget.OverlayScreen;
import ichunport.ichunutil.client.gui.ui.widget.Panel;
import ichunport.ichunutil.client.gui.ui.widget.TextButton;
import ichunport.ichunutil.client.gui.ui.widget.TextField;
import ichunport.tabula.client.editor.TabulaPaths;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class TabulaNamePromptScreen extends OverlayScreen
{
    private final Component fieldLabel;
    private final Component confirmLabel;
    private final Consumer<String> onConfirm;
    private String currentText;
    private @Nullable Component errorMessage;

    private TextField nameField;
    private TextButton confirmButton;
    private int labelX, labelY, labelW;
    private int errorY;

    public TabulaNamePromptScreen(
            Screen parent,
            Component title,
            Component fieldLabel,
            String initialValue,
            Component confirmLabel,
            Consumer<String> onConfirm)
    {
        super(parent, title, true);
        this.fieldLabel = fieldLabel;
        this.currentText = initialValue;
        this.confirmLabel = confirmLabel;
        this.onConfirm = onConfirm;
    }

    @Override
    protected void init()
    {
        int boxW = Math.min(280, width - 2 * UiTokens.SM);
        int boxH = Math.min(126, height - 2 * UiTokens.SM);
        int boxX = (width - boxW) / 2;
        int boxY = (height - boxH) / 2;

        Panel panel = new Panel(boxX, boxY, boxW, boxH, getTitle());
        addRenderableOnly(panel);
        ScreenRectangle c = panel.content();

        labelX = c.left();
        labelY = c.top();
        labelW = c.width();

        int fieldY = c.top() + UiTokens.LINE_HEIGHT + UiTokens.XS;
        nameField = new TextField(c.left(), fieldY, c.width(), UiTokens.CONTROL_HEIGHT, fieldLabel);
        nameField.setMaxLength(128);
        nameField.hint(Component.translatable("tabula.editor.prompt.nameHint"));
        nameField.setText(currentText);
        nameField.onChange(s -> {
            currentText = s;
            errorMessage = null;
        });
        addRenderableWidget(nameField);

        errorY = fieldY + UiTokens.CONTROL_HEIGHT + UiTokens.XS;

        int btnY = c.bottom() - UiTokens.CONTROL_HEIGHT;
        TextButton cancel = new TextButton(CommonComponents.GUI_CANCEL, TextButton.Variant.SECONDARY, b -> onClose());
        confirmButton = new TextButton(confirmLabel, TextButton.Variant.PRIMARY, b -> submit());
        cancel.setPosition(c.right() - cancel.getWidth(), btnY);
        confirmButton.setPosition(cancel.getX() - UiTokens.XS - confirmButton.getWidth(), btnY);

        addRenderableWidget(confirmButton);
        addRenderableWidget(cancel);
        setInitialFocus(nameField);
    }

    public @Nullable TextField nameField()
    {
        return nameField;
    }

    public @Nullable TextButton confirmButton()
    {
        return confirmButton;
    }

    private void submit()
    {
        String raw = nameField != null ? nameField.getValue().trim() : currentText.trim();
        if(!TabulaPaths.isValidFileName(raw))
        {
            errorMessage = Component.translatable("tabula.gui.error.invalidFilename");
            return;
        }
        minecraft.gui.setScreen(parent);
        onConfirm.accept(raw);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) && nameField != null && nameField.isFocused())
        {
            submit();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(g, mouseX, mouseY, a);
        UiTokens t = UiTheme.tokens();
        UiDraw.label(g, fieldLabel, labelX, labelY, labelW, t.textSecondary(), mouseX, mouseY);
        if(errorMessage != null)
        {
            UiDraw.label(g, errorMessage, labelX, errorY, labelW, t.danger(), mouseX, mouseY);
        }
    }
}
