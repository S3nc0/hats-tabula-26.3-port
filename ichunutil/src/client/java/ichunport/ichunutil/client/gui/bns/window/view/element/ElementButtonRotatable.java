package ichunport.ichunutil.client.gui.bns.window.view.element;

import org.joml.Matrix3x2fStack;
import ichunport.ichunutil.client.gui.bns.Fragment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.apache.commons.lang3.function.TriConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ElementButtonRotatable extends ElementButtonAbstract<ElementButtonRotatable>
{
    public int rotationCount;

    public ElementButtonRotatable(@NotNull Fragment<?> parent, @NotNull String s, int rotCount, TriConsumer<ElementButtonRotatable, Double, Double> callback, @Nullable TriConsumer<ElementButtonRotatable, Double, Double> rightMouseCallback)
    {
        super(parent, s, callback, rightMouseCallback);
        this.rotationCount = rotCount;
    }

    public ElementButtonRotatable(@NotNull Fragment<?> parent, @NotNull String s, int rotCount, TriConsumer<ElementButtonRotatable, Double, Double> callback)
    {
        this(parent, s, rotCount, callback, null);
    }

    @SuppressWarnings({"SuspiciousNameCombination", "unchecked"}) // width/height are swapped on purpose for rotated buttons; super.setSize is the self-typed <T> builder (original BNS design)
    @Override
    public ElementButtonRotatable setSize(int width, int height)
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
            drawString(graphics, s, 0, 0);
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
