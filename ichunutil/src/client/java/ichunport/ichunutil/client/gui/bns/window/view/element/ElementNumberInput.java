package ichunport.ichunutil.client.gui.bns.window.view.element;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.input.MouseButtonEvent;

import org.joml.Matrix3x2fStack;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.TextureDefinition;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;
import java.util.function.Predicate;

public class ElementNumberInput extends ElementTextField
{
    public static final int BUTTON_WIDTH = 10;

    public boolean isDouble;
    public Predicate<String> min = s -> true;
    public Predicate<String> max = s -> true;
    public Predicate<String> maxDec = s -> true;
    public int decimals;
    public Predicate<String> finalValidator = s -> true;

    public boolean clickUp;
    public boolean clickDown;

    public ElementNumberInput(@NotNull Fragment<?> parent, boolean isDouble)
    {
        super(parent);
        this.isDouble = isDouble;
    }

    @SuppressWarnings("unchecked") // self-typed builder return
    public <T extends ElementNumberInput> T setMin(double d)
    {
        min = s -> {
            if(s.isEmpty() || s.equals("-"))
            {
                return true;
            }
            try
            {
                double d1 = Double.parseDouble(s);
                return d1 >= d;
            }
            catch(NumberFormatException e)
            {
                return false;
            }
        };
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed builder return
    public <T extends ElementNumberInput> T setMax(double d)
    {
        max = s -> {
            if(s.isEmpty() || s.equals("-"))
            {
                return true;
            }
            try
            {
                double d1 = Double.parseDouble(s);
                return d1 <= d;
            }
            catch(NumberFormatException e)
            {
                return false;
            }
        };
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed builder return
    public <T extends ElementNumberInput> T setMaxDec(int i)
    {
        decimals = Math.max(0, i); //keep it above 0
        if(i >= 0)
        {
            maxDec = s -> {
                int dot = s.indexOf(".");
                return dot == -1 || (dot + 1) + i >= s.length();
            };
        }
        return (T)this;
    }

    @Override
    public void init()
    {
        super.init();

        finalValidator = (isDouble ? NUMBERS : INTEGERS).and(min).and(max).and(maxDec);
        widget.setFilter(finalValidator);
    }

    @Override
    public void drawTextBox(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        Matrix3x2fStack stack = graphics.pose();
        if(renderMinecraftStyle() > 0)
        {
            widget.setBordered(true);
            widget.extractRenderState(graphics, mouseX, mouseY, partialTick);

            renderMinecraftStyleButton(graphics, getRight() - BUTTON_WIDTH, getTop(), BUTTON_WIDTH, (int)(height / 2d), clickUp ? ButtonState.CLICK : (isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop(), getTop() + (height / 2D))) ? ButtonState.HOVER : ButtonState.IDLE); //top half
            renderMinecraftStyleButton(graphics, getRight() - BUTTON_WIDTH, getTop() + (int)(height / 2d), BUTTON_WIDTH, (int)(height / 2d), clickDown ? ButtonState.CLICK : (isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop() + (height / 2D), getBottom())) ? ButtonState.HOVER : ButtonState.IDLE); //top half

            int size = 4;
            double[] coords = TEXDEF_UP.getCoords(TextureDefinition.DrawType.FILL);
            RenderHelper.draw(graphics, resourceUp(), getRight() - size - 3, getTop() + ((height / 2d) / 2) - size / 2d, size, size, 0, coords[0], coords[1], coords[2], coords[3]); //up icon

            coords = TEXDEF_DOWN.getCoords(TextureDefinition.DrawType.FILL);
            RenderHelper.draw(graphics, resourceDown(), getRight() - size - 3, getTop() + (((height - 0.5D) / 2d) / 2 * 3) - size / 2d, size, size, 0, coords[0], coords[1], coords[2], coords[3]); //down icon
        }
        else
        {
            int[] colour;
            if(isMouseBetween(mouseX, getLeft(), getLeft() + width - BUTTON_WIDTH) && isMouseBetween(mouseY, getTop(), getTop() + height))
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

            //handle top half
            if(clickUp)
            {
                colour = getTheme().elementInputUpDownClick;
            }
            else if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop(), getTop() + (height / 2D)))
            {
                colour = getTheme().elementInputUpDownHover;
            }
            else
            {
                colour = getTheme().elementInputBorder;
            }
            RenderHelper.drawColour(graphics, colour[0], colour[1], colour[2], 255, getRight() - BUTTON_WIDTH, getTop(), BUTTON_WIDTH, (height / 2d), 0); //top half


            //handle top half
            if(clickDown)
            {
                colour = getTheme().elementInputUpDownClick;
            }
            else if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop() + (height / 2D), getBottom()))
            {
                colour = getTheme().elementInputUpDownHover;
            }
            else
            {
                colour = getTheme().elementInputBorder;
            }
            RenderHelper.drawColour(graphics, colour[0], colour[1], colour[2], 255, getRight() - BUTTON_WIDTH, getTop() + (height / 2d), BUTTON_WIDTH, (height / 2d), 0); //bottom half
            stack.pushMatrix();
            float scale = 0.5F;
            stack.scale(scale, scale);
            drawString(graphics, "\u25B2", (getRight() - BUTTON_WIDTH + 4) / scale, (getTop() + 2.5F + (float)(((height / 2d) / 2) - getFontRenderer().lineHeight / 2d)) / scale);
            drawString(graphics, "\u25BC", (getRight() - BUTTON_WIDTH + 4) / scale, (getTop() + 2.5F + (float)((((height - 0.5D) / 2d) / 2 * 3) - getFontRenderer().lineHeight / 2d)) / scale);
            stack.popMatrix();
        }
    }

    @Override
    public void adjustWidget()
    {
        if(widget != null)
        {
            if(renderMinecraftStyle() > 0) //5 px to draw the button
            {
                widget.setX(getLeft() + 1);
                widget.setY(getTop() + 1);
                widget.setWidth(this.width - 2 - BUTTON_WIDTH);
                widget.setHeight(this.height - 2);
            }
            else
            {
                widget.setX(getLeft() + 5);
                widget.setY(getTop() + 1 + ((this.height - getFontRenderer().lineHeight) / 2));
                widget.setWidth(this.width - 6 - BUTTON_WIDTH);
                widget.setHeight(this.height - 2);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x(); double mouseY = event.y(); int button = event.button();
        if(isMouseOver(mouseX, mouseY))
        {
            setFocused(widget);
            widget.setFocused(true);
            if(button == InputConstants.MOUSE_BUTTON_RIGHT)
            {
                widget.setValue("");
            }
            else if(button == InputConstants.MOUSE_BUTTON_MIDDLE)
            {
                widget.insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
            }
            widget.mouseClicked(event, doubleClick);

            if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop(), getTop() + (height / 2D)))
            {
                clickUp = true;
            }
            if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop() + (height / 2D), getBottom()))
            {
                clickDown = true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        double mouseX = event.x(); double mouseY = event.y(); int button = event.button();
        if(clickUp)
        {
            clickUp = false;
            if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop(), getTop() + (height / 2D)))
            {
                changeValue(true, Minecraft.getInstance().hasShiftDown(), Minecraft.getInstance().hasControlDown());
                if(renderMinecraftStyle() > 0)
                {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
            }
        }
        if(clickDown)
        {
            clickDown = false;
            if(isMouseBetween(mouseX, getRight() - BUTTON_WIDTH, getRight()) && isMouseBetween(mouseY, getTop() + (height / 2D), getBottom()))
            {
                changeValue(false, Minecraft.getInstance().hasShiftDown(), Minecraft.getInstance().hasControlDown());
                if(renderMinecraftStyle() > 0)
                {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(isMouseBetween(mouseX, getLeft(), getLeft() + width - BUTTON_WIDTH) && isMouseBetween(mouseY, getTop(), getTop() + height))
        {
            changeValue(scrollY > 0, Minecraft.getInstance().hasShiftDown(), Minecraft.getInstance().hasControlDown());
            return true;
        }
        return false;
    }

    public void changeValue(boolean up, boolean hasShiftDown, boolean hasControlDown)
    {
        String s = widget.getValue();
        if(s.isEmpty())
        {
            s = "0";
        }
        double amp = isDouble ? Math.pow(0.1, Math.max(0, decimals - 1)) : 1;
        if(hasShiftDown && hasControlDown)
        {
            amp *= 100D;
        }
        else if(hasShiftDown)
        {
            amp *= 10D;
        }
        else if(hasControlDown)
        {
            amp *= 0.1D;
        }

        if(isDouble)
        {
            try
            {
                double d = Double.parseDouble(s);
                d += (up ? 1 : -1) * amp;
                String newVal = String.format(Locale.ENGLISH, "%." + Integer.toString(decimals) +"f", d);
                if(finalValidator.test(newVal))
                {
                    widget.setValue(newVal);
                }
            }
            catch(NumberFormatException ignored){}
        }
        else
        {
            amp = Math.max(1, amp);
            int i = Integer.parseInt(s);
            i = (int)(i + (up ? 1 : -1) * amp); // explicit: same truncation as the original compound assignment
            String newVal = Integer.toString(i);
            if(finalValidator.test(newVal))
            {
                widget.setValue(newVal);
            }
        }
    }

    public int getInt()
    {
        String s = widget.getValue();

        if(s.contains("."))
        {
            try
            {
                return (int)Double.parseDouble(s);
            }
            catch(NumberFormatException ignored){}
        }
        else if(!(s.isEmpty() || s.equals("-")))
        {
            try
            {
                return Integer.parseInt(s);
            }
            catch(NumberFormatException ignored){}
        }
        return 0;
    }

    public double getDouble()
    {
        String s = widget.getValue();
        if(!(s.isEmpty() || s.equals("-")))
        {
            try
            {
                return Double.parseDouble(s);
            }
            catch(NumberFormatException ignored){}
        }
        return 0D;
    }

    @Override
    public int getMinWidth()
    {
        return 20;
    }
}
