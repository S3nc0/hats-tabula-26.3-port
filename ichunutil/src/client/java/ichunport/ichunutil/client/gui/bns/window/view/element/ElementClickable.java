package ichunport.ichunutil.client.gui.bns.window.view.element;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;

import net.minecraft.client.input.MouseButtonEvent;

import ichunport.ichunutil.client.gui.bns.Fragment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.apache.commons.lang3.function.TriConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class ElementClickable<T extends ElementClickable<T>> extends Element<Fragment<?>> //we reset our focus when we're clicked.
{
    public @NotNull TriConsumer<T, Double, Double> callback;
    public @Nullable TriConsumer<T, Double, Double> rightClickCallback;
    public boolean hover; //for rendering
    public boolean disabled;

    public ElementClickable(@NotNull Fragment<?> parent, @NotNull TriConsumer<T, Double, Double> callback, @Nullable TriConsumer<T, Double, Double> rightClickCallback)
    {
        super(parent);
        this.callback = callback;
        this.rightClickCallback = rightClickCallback;
    }

    public ElementClickable(@NotNull Fragment<?> parent, @NotNull TriConsumer<T, Double, Double> callback)
    {
        this(parent, callback, null);
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public T setDisabled(boolean flag)
    {
        disabled = flag;
        return (T)this;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public T setRightClickCallback(TriConsumer<T, Double, Double> rightClickCallback)
    {
        this.rightClickCallback = rightClickCallback;
        return (T)this;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        hover = false;
        if(!disabled)
        {
            hover = isMouseOver(mouseX, mouseY) || parent.getFocused() == this;
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        double mouseX = event.x(); double mouseY = event.y(); int button = event.button();
        boolean flag = super.mouseReleased(event); // unsets dragging;
        parent.setFocused(null); //we're a one time click, stop focusing on us
        if(!disabled && isMouseOver(mouseX, mouseY))
        {
            if(button == InputConstants.MOUSE_BUTTON_LEFT) // lmb (26.3/SDL3: buttons are 1-based, use InputConstants)
            {
                trigger(mouseX, mouseY);
            }
            else if(rightClickCallback != null && button == InputConstants.MOUSE_BUTTON_RIGHT)
            {
                triggerRMB(mouseX, mouseY);
            }
        }
        return flag;
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public void trigger(double mouseX, double mouseY)
    {
        if(renderMinecraftStyle() > 0)
        {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        onClickRelease();
        callback.accept((T)this, mouseX, mouseY);
    }

    @SuppressWarnings("unchecked") // self-typed: this is the caller's subtype (original BNS design)
    public void triggerRMB(double mouseX, double mouseY)
    {
        if(renderMinecraftStyle() > 0)
        {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        onRightClickRelease();
        rightClickCallback.accept((T)this, mouseX, mouseY);
    }

    public abstract void onClickRelease();

    public void onRightClickRelease() {}

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        // Port: was GLFW SPACE/ENTER/KP_ENTER; isSelection() is exactly those three keys under SDL3.
        if(!disabled && event.isSelection())
        {
            if(event.hasControlDown())
            {
                triggerRMB(getCenterX(), getCenterY());
            }
            else
            {
                trigger(getCenterX(), getCenterY());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean isFocused()
    {
        return parent.getFocused() == this;
    }

    @Override
    public void setFocused(boolean focused)
    {
        if(!focused && parent.getFocused() == this)
        {
            parent.setFocused(null);
        }
    }

    @Override
    public @Nullable ComponentPath getCurrentFocusPath()
    {
        return isFocused() ? ComponentPath.leaf(this) : null;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event)
    {
        return !disabled && !isFocused() ? ComponentPath.leaf(this) : null;
    }

    @Override
    public int getMinecraftFontColour()
    {
        return parent.isDragging() && parent.getFocused() == this || disabled ? 10526880 : hover ? 16777120 : 14737632;
    }
}
