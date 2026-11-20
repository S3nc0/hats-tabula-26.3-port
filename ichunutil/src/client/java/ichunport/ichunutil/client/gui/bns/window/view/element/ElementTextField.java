package ichunport.ichunutil.client.gui.bns.window.view.element;

import com.mojang.blaze3d.platform.InputConstants;

import ichunport.ichunutil.client.gui.bns.BnsSettings;

import net.minecraft.client.input.KeyEvent;

import net.minecraft.client.input.MouseButtonEvent;

import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Workspace;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class ElementTextField extends Element<Fragment<?>>
{
    public static final Predicate<String> INTEGERS = (s) ->
    {
        if(s.isEmpty() || s.equals("-"))
        {
            return true;
        }
        try
        {
            if(s.contains("."))
            {
                return false; //integers only
            }
            Integer.parseInt(s);
            return true;
        }
        catch(NumberFormatException e)
        {
            return false;
        }
    };
    public static final Predicate<String> NUMBERS = (s) ->
    {
        if(s.isEmpty() || s.equals("-"))
        {
            return true;
        }
        try
        {
            if(s.contains("f") || s.contains("d") || s.contains("F") || s.contains("D"))
            {
                return false;
            }
            Double.parseDouble(s);
            return true;
        }
        catch(NumberFormatException e)
        {
            return false;
        }
    };

    //The final name still needs to be checked with IOUtil.isStringFileSafe
    public static final Predicate<String> FILE_SAFE = (s) ->
    {
        if(s.isEmpty())
        {
            return true;
        }
        String[] invalidChars = new String[] { "\\", "/", ":", "*", "?", "\"", "<", ">", "|" };
        for(String c : invalidChars)
        {
            if(s.contains(c))
            {
                return false;
            }
        }
        return !s.startsWith(".");
    };

    protected FilteredEditBox widget;
    private String defaultText = "";
    private int maxStringLength = 32767;
    private Predicate<String> validator = s -> true;
    private BiFunction<String, Integer, FormattedCharSequence> textFormatter = (s, cursorPos) -> FormattedCharSequence.forward(s, Style.EMPTY);
    private @Nullable Consumer<String> responder;
    private @Nullable Consumer<String> enterResponder;

    private int lastLeft;
    private int lastTop;

    public ElementTextField(@NotNull Fragment<?> parent)
    {
        super(parent);
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setDefaultText(String s)
    {
        defaultText = s;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setValidator(Predicate<String> validator)
    {
        this.validator = validator;
        return (T)this;
    }

    public Predicate<String> getValidator()
    {
        return this.validator;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setResponder(Consumer<String> responder)
    {
        this.responder = responder;
        return (T)this;
    }

    public Consumer<String> getResponder()
    {
        return this.responder;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setEnterResponder(Consumer<String> responder)
    {
        this.enterResponder = responder;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setMaxStringLength(int i)
    {
        this.maxStringLength = i;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public <T extends ElementTextField> T setTextFormatter(BiFunction<String, Integer, FormattedCharSequence> textFormatter)
    {
        this.textFormatter = textFormatter;
        return (T)this;
    }

    @Override
    public void init()
    {
        super.init();
        // Port: init() can run again (resize, list repopulation). Release text input held by the old EditBox first,
        // or TextInputManager keeps an orphaned owner and SDL3 text input stays on.
        if(widget != null && widget.isFocused())
        {
            widget.setFocused(false);
        }
        widget = new FilteredEditBox(getFontRenderer(), getLeft(), getTop(), width, height, Component.literal("Text Field"));
        widget.setMaxLength(maxStringLength);
        widget.setValue(defaultText);
        widget.setFilter(validator);
        widget.setResponder(responder);
        widget.addFormatter(textFormatter::apply); // 26.3: setFormatter became addFormatter(TextFormatter)
        //        children.add(widget);
        adjustWidget();

        lastLeft = getLeft();
        lastTop = getTop();
    }

    @Override
    public void tick()
    {
        super.tick();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        if(isMouseOver(mouseX, mouseY))
        {
            getWorkspace().cursorState = Workspace.CURSOR_IBEAM;
        }

        if(lastLeft != getLeft() || lastTop != getTop())
        {
            adjustWidget();
            lastLeft = getLeft();
            lastTop = getTop();
        }

        drawTextBox(graphics, mouseX, mouseY, partialTick);
    }

    public void drawTextBox(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        if(renderMinecraftStyle() > 0)
        {
            widget.setBordered(true);
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        else
        {
            int[] colour;
            if(isMouseOver(mouseX, mouseY))
            {
                colour = getTheme().elementInputBackgroundHover;
            }
            else
            {
                colour = getTheme().elementInputBackgroundInactive;
            }
            fill(graphics, getTheme().elementInputBorder, 0);
            fill(graphics, colour, 1);
            widget.setBordered(false);
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void resize(Minecraft mc, int width, int height)
    {
        super.resize(mc, width, height);
        adjustWidget();
    }

    public void adjustWidget()
    {
        if(widget != null)
        {
            if(renderMinecraftStyle() > 0)
            {
                widget.setX(getLeft() + 1);
                widget.setY(getTop() + 1);
                widget.setWidth(this.width - 2);
                widget.setHeight(this.height - 2);
            }
            else
            {
                widget.setX(getLeft() + 5);
                widget.setY(getTop() + 1 + ((this.height - getFontRenderer().lineHeight) / 2));
                widget.setWidth(this.width - 6);
                widget.setHeight(this.height - 2);
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        boolean flag = super.keyPressed(event);
        if(event.isConfirmation() && enterResponder != null)
        {
            enterResponder.accept(getText());
        }
        return flag;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x(); double mouseY = event.y(); int button = event.button();
        if(isMouseOver(mouseX, mouseY))
        {
            focus();
            if(button == InputConstants.MOUSE_BUTTON_RIGHT)
            {
                widget.setValue("");
            }
            else if(button == InputConstants.MOUSE_BUTTON_MIDDLE)
            {
                widget.insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
            }
            widget.mouseClicked(event, doubleClick);
            return true;
        }
        return false;
    }

    public void focus()
    {
        setFocused(widget);
        widget.setFocused(true);
    }

    @Override
    public void unfocus(@Nullable GuiEventListener guiReplacing)
    {
        super.unfocus(guiReplacing);
        widget.setFocused(false);
        setFocused(null);
    }

    @Override
    public void onClose()
    {
        super.onClose();
        // Port: a window can be removed while this field is focused; release SDL3 text input.
        if(widget != null && widget.isFocused())
        {
            widget.setFocused(false);
        }
    }

    @Override
    public boolean isFocused()
    {
        return widget != null ? widget.isFocused() : parent.getFocused() == this;
    }

    @Override
    public void setFocused(boolean focused)
    {
        if(widget != null)
        {
            if(focused)
            {
                focus();
            }
            else
            {
                unfocus(null);
            }
        }
    }

    @Override
    public boolean capturesInput()
    {
        return widget != null && widget.capturesInput();
    }

    @Override
    public @Nullable ComponentPath getCurrentFocusPath()
    {
        return isFocused() ? ComponentPath.leaf(this) : null;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event)
    {
        return !isFocused() ? ComponentPath.leaf(this) : null;
    }

    public void setText(@NotNull String s) //ONLY do AFTER init
    {
        if(widget == null)
        {
            BnsSettings.LOGGER.error("You're trying to set a text field widget whilst it is still null. Use setDefaultText instead");
            return;
        }
        widget.setValue(s);
    }

    public String getText()
    {
        return widget.getValue();
    }

    public FilteredEditBox getTextField()
    {
        return widget;
    }

    @Override
    public int getMinHeight()
    {
        return 12;
    }
}
