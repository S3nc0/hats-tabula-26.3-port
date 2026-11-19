package ichunport.ichunutil.client.gui.bns.window.view.element;

import org.joml.Matrix3x2fStack;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.render.RenderHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;

public class ElementTexture extends Element<Fragment<?>>
{
    public Identifier textureLocation;
    public boolean warping;

    public ElementTexture(@NotNull Fragment<?> parent, Identifier rl)
    {
        super(parent);
        this.textureLocation = rl;
    }

    public ElementTexture setWarping()
    {
        warping = true;
        return this;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {

        Matrix3x2fStack stack = graphics.pose();
        if(warping)
        {
            RenderHelper.draw(graphics, textureLocation, getLeft() + 2, getTop() + 2, width - 4, height - 4, 0);
        }
        else
        {
            int length = Math.min(width, height) - 4;
            int x = (int)(getLeft() + (width / 2D) - (length / 2D));
            int y = (int)(getTop() + (height / 2D) - (length / 2D));
            RenderHelper.draw(graphics, textureLocation, x , y, length, length, 0);
        }
    }
}
