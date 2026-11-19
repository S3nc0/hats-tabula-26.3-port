package ichunport.ichunutil.client.gui.bns.window;

import net.minecraft.client.input.KeyEvent;

import net.minecraft.client.input.MouseButtonEvent;

import ichunport.ichunutil.client.gui.bns.Workspace;
import ichunport.ichunutil.client.gui.bns.constraint.Constraint;
import ichunport.ichunutil.client.gui.bns.window.view.View;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.function.Consumer;

@SuppressWarnings("unchecked") // Window#getWorkspace implements Rectangle's raw generic method (original BNS design)
public class WindowGreyout<M extends Workspace<M>> extends Window<M, View<?>>
{
    public Window<M,?> attachedWindow;
    public Consumer<WindowGreyout<M>> closeConsumer; //only triggered when clicked on rather than the parent closing
    public boolean disableClickOut;

    @SuppressWarnings("this-escape") // BNS builds child elements in the constructor (original design)
    public WindowGreyout(M parent, Window<M,?> attached)
    {
        super(parent);
        this.attachedWindow = attached;
        size(parent.getWidth(), parent.getHeight());
        setConstraint(Constraint.matchParent(this, parent, 0));

        borderSize = () -> 0;
        titleSize = () -> 0;

        disableBringToFront();
        disableDocking();
        disableDockStacking();
        disableUndocking();
        disableDrag();
        disableDragResize();
        disableTitle();
        isNotUnique();
    }

    public WindowGreyout<M> setCloseConsumer(Consumer<WindowGreyout<M>> closeConsumer)
    {
        this.closeConsumer = closeConsumer;
        return this;
    }

    public WindowGreyout<M> disableClickOut()
    {
        this.disableClickOut = true;
        return this;
    }

    @Override
    public void init()
    {
        constraint.apply();
    }

    @Override
    public void resize(Minecraft mc, int width, int height)
    {
        constraint.apply();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        RenderHelper.drawColour(graphics, 0, 0, 0, 150, getLeft(), getTop(), width, height, 0);
        if(!parent.children().contains(attachedWindow))
        {
            parent.removeWindow(this);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x(); double mouseY = event.y(); int button = event.button();
        if(!disableClickOut && isMouseOver(mouseX, mouseY))
        {
            parent.removeWindow(attachedWindow);
            parent.removeWindow(this);
            if(closeConsumer != null)
            {
                closeConsumer.accept(this);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int p_keyPressed_1_ = event.key(); int p_keyPressed_2_ = event.keycode(); int p_keyPressed_3_ = event.modifiers();
        return false;
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        int keyCode = event.key(); int scanCode = event.keycode(); int modifiers = event.modifiers();
        return false;
    }
}
