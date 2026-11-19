package ichunport.ichunutil.client.gui.bns.window.view.element;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

import ichunport.ichunutil.client.gui.bns.BnsText;
import org.joml.Matrix3x2fStack;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.TextureDefinition;
import ichunport.ichunutil.client.gui.bns.contextmenu.IContextMenu;
import ichunport.ichunutil.client.gui.bns.window.WindowContextMenu;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class ElementDropdownContextMenu<I> extends ElementClickable<ElementDropdownContextMenu<I>>
        implements IContextMenu<ElementDropdownContextMenu<I>, I>
{
    public @NotNull String text;
    public final @NotNull List<I> contextMenuObjects;
    public final @NotNull BiConsumer<ElementDropdownContextMenu<I>, ElementList.Item<I>> contextMenuReceiver;
    public @NotNull Function<I, List<String>> nameProvider = BnsText::getInterpretedInfo;

    public ElementDropdownContextMenu(@NotNull Fragment<?> parent, @NotNull String text, @NotNull List<I> contextMenuObjects, @NotNull BiConsumer<ElementDropdownContextMenu<I>, ElementList.Item<I>> contextMenuReceiver)
    {
        super(parent, (e, mouseX, mouseY) -> {});
        this.text = text;
        this.contextMenuObjects = contextMenuObjects;
        this.contextMenuReceiver = contextMenuReceiver;
    }

    public ElementDropdownContextMenu<I> setNameProvider(Function<I, List<String>> nameProvider)
    {
        this.nameProvider = nameProvider;
        return this;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        Matrix3x2fStack stack = graphics.pose();
        if(renderMinecraftStyle() > 0)
        {
            RenderHelper.drawColour(graphics, -6250336, 255, getLeft(), getTop(), width - ElementNumberInput.BUTTON_WIDTH, height, 0);
            RenderHelper.drawColour(graphics, -16777216, 255, getLeft() + 1, getTop() + 1, width - 2 - ElementNumberInput.BUTTON_WIDTH, height - 2, 0);



            renderMinecraftStyleButton(graphics, getRight() - ElementNumberInput.BUTTON_WIDTH, getTop(), ElementNumberInput.BUTTON_WIDTH, height, disabled || parent.isDragging() && parent.getFocused() == this ? ButtonState.CLICK : hover ? ButtonState.HOVER : ButtonState.IDLE);

            double[] coords = TEXDEF_DOWN.getCoords(TextureDefinition.DrawType.FILL);
            int size = 4;
            RenderHelper.draw(graphics, resourceDown(), getRight() - size - 3, getTop() + (height / 2d) - size / 2d, size, size, 0, coords[0], coords[1], coords[2], coords[3]); //down icon
        }
        else
        {
            fill(graphics, getTheme().elementButtonBorder, 0);
            int[] colour = disabled ? getTheme().elementButtonBackgroundInactive : parent.isDragging() && parent.getFocused() == this ? getTheme().elementButtonClick : hover ? getTheme().elementButtonBackgroundHover : getTheme().elementButtonBackgroundActive;
            fill(graphics, colour, 1);

            if(parent.isDragging() && parent.getFocused() == this)
            {
                colour = getTheme().elementInputUpDownClick;
            }
            else if(hover)
            {
                colour = getTheme().elementInputUpDownHover;
            }
            else
            {
                colour = getTheme().elementInputBorder;
            }
            RenderHelper.drawColour(graphics, colour[0], colour[1], colour[2], 255, getRight() - ElementNumberInput.BUTTON_WIDTH, getTop(), ElementNumberInput.BUTTON_WIDTH, height, 0);
            stack.pushMatrix();
            float scale = 0.5F;
            stack.scale(scale, scale);
            drawString(graphics, "\u25BC", (getRight() - ElementNumberInput.BUTTON_WIDTH + 4) / scale, (getTop() + 2.5F + (float)((height / 2d) - getFontRenderer().lineHeight / 2d)) / scale);
            stack.popMatrix();
        }
        if(!text.isEmpty())
        {
            String s = reString(text, width - 16);
            if(s.equals(text))
            {
                setTooltip(null);
            }
            else
            {
                setTooltip(text);
            }
            drawString(graphics, s, getLeft() + 5, getTop() + (height - getFontRenderer().lineHeight) / 2F + 1);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        // Port: the original remapped GLFW right (1) to left (0) so a right-click also opens the dropdown.
        // SDL3 renumbered the buttons, so use the named constants.
        if(event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
        {
            event = new MouseButtonEvent(event.x(), event.y(), new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, event.modifiers()));
        }
        return super.mouseReleased(event);
    }

    @Override
    @SuppressWarnings("unchecked") // Rectangle#getWorkspace is raw-generic in the original BNS design
    public void onClickRelease()
    {
        WindowContextMenu.create(getWorkspace(), this, getLeft(), getBottom() - 1, width, height - 2);
    }

    @SuppressWarnings("unchecked") // see onClickRelease
    @Override
    public void onRightClickRelease()
    {
        WindowContextMenu.create(getWorkspace(), this, getLeft(), getBottom() - 1, width, height - 2);
    }

    @NotNull
    @Override
    public List<I> getObjects()
    {
        return contextMenuObjects;
    }

    @NotNull
    @Override
    public BiConsumer<ElementDropdownContextMenu<I>, ElementList.Item<I>> getReceiver()
    {
        return contextMenuReceiver;
    }

    @NotNull
    @Override
    public Function<I, List<String>> getNameProvider()
    {
        return nameProvider;
    }
}
