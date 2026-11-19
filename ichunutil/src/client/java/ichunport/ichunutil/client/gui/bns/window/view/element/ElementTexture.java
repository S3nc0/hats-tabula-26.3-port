package ichunport.ichunutil.client.gui.bns.window.view.element;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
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
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        PoseStack stack = graphics.pose();
        if(warping)
        {
            RenderHelper.draw(textureLocation, stack, getLeft() + 2, getTop() + 2, width - 4, height - 4, 0);
        }
        else
        {
            int length = Math.min(width, height) - 4;
            int x = (int)(getLeft() + (width / 2D) - (length / 2D));
            int y = (int)(getTop() + (height / 2D) - (length / 2D));
            RenderHelper.draw(textureLocation, stack, x , y, length, length, 0);
        }
    }
}
