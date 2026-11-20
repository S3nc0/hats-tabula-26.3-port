package ichunport.ichunutil.client.gui.bns.window.view.element;

import ichunport.ichunutil.client.render.RenderHelper;
import org.joml.Matrix3x2fStack;
import ichunport.ichunutil.client.gui.bns.Fragment;
import ichunport.ichunutil.client.gui.bns.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.apache.commons.lang3.function.TriConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ElementToggleRotatable extends ElementToggleAbstract<ElementToggleRotatable>
{
    public int rotationCount;

    public ElementToggleRotatable(@NotNull Fragment<?> parent, @NotNull String s, int rotCount, TriConsumer<ElementToggleRotatable, Double, Double> callback)
    {
        super(parent, s, callback);
        this.rotationCount = rotCount;
    }

    @Override
    @SuppressWarnings("unchecked") // super.setSize is the self-typed <T> builder; T is this class (original BNS design)
    public ElementToggleRotatable setSize(int width, int height)
    {
        if(rotationCount % 2 != 0)
        {
            return super.setSize(height, width); //flip them
        }
        return super.setSize(width, height);
    }

    @Override
    public void renderText(GuiGraphicsExtractor graphics)
    {
        if(!text.isEmpty())
        {
            String s = reString(text, (rotationCount % 2 != 0 ? height : width) - 4);

            Matrix3x2fStack stack = graphics.pose();
            stack.pushMatrix();
            stack.translate(getLeft() + (width / 2F), getTop() + (height / 2F));
            stack.rotate((float)Math.toRadians(90F * rotationCount));
            stack.translate(- getFontRenderer().width(s) / 2F, - (getFontRenderer().lineHeight) / 2F + 1);

            //draw the text
            if(renderMinecraftStyle() > 0)
            {
                graphics.text(getFontRenderer(), s, 0, 0, RenderHelper.textColour(getMinecraftFontColour()), true);
            }
            else
            {
                graphics.text(getFontRenderer(), s, 0, 0, RenderHelper.textColour(Theme.getAsHex(toggleState ? getTheme().font : getTheme().fontDim)), false);
            }

            stack.popMatrix();
        }
    }

    @Nullable
    @Override
    public String tooltip(double mouseX, double mouseY)
    {
        if(!text.isEmpty())
        {
            String s = reString(text, (rotationCount % 2 != 0 ? height : width) - 4);
            if(!s.equals(text))
            {
                if(tooltip != null)
                {
                    return text + " - " + tooltip;
                }
                return text;
            }
        }
        return tooltip;
    }
}
