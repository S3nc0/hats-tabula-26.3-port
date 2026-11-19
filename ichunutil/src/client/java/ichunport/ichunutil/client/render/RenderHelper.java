/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Modified 2026 for the 26.3 Fabric port: 26.3 removed MultiBufferSource/RenderType for GUI drawing and GUI code no
 * longer emits vertices. GUI drawing now records elements on GuiGraphicsExtractor, which GuiRenderer draws later.
 * The original batch API is kept (same call shape) but each quad becomes a GUI element. Fractional positions and
 * sizes from the original float-vertex code are kept exact by drawing a unit quad under a translate+scale pose.
 */
package ichunport.ichunutil.client.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

import java.awt.Color;
import java.util.Random;

public final class RenderHelper
{
    private RenderHelper() {}

    /** A texture bound to a GUI frame. Replaces the original's VertexConsumer handle. */
    public record Batch(GuiGraphicsExtractor graphics, Identifier texture) {}

    public static Batch startDrawBatch(GuiGraphicsExtractor graphics, Identifier texture)
    {
        return new Batch(graphics, texture);
    }

    /** UVs are normalised (0..1), as in the original. {@code zLevel} is ignored: GUI layering is by draw order/stratum. */
    public static void drawBatch(Batch batch, double posX, double posY, double width, double height, double zLevel, double u1, double u2, double v1, double v2)
    {
        if(width <= 0 || height <= 0)
        {
            return;
        }
        Matrix3x2fStack pose = batch.graphics().pose();
        pose.pushMatrix();
        pose.translate((float)posX, (float)posY);
        pose.scale((float)width, (float)height);
        batch.graphics().blit(batch.texture(), 0, 0, 1, 1, (float)u1, (float)u2, (float)v1, (float)v2);
        pose.popMatrix();
    }

    /**
     * Port of ElementScrollBar's private drawBatch: the texture is sampled transposed (screen x follows v, screen y
     * follows u), so the vertical scroll-bar art can draw horizontal bars. A transpose is a mirror, and GUI pipelines
     * cull back faces, so this does a 90 degree rotation (keeps winding) and reverses v to cancel the mirror.
     */
    public static void drawBatchTransposed(Batch batch, double posX, double posY, double width, double height, double zLevel, double u1, double u2, double v1, double v2)
    {
        if(width <= 0 || height <= 0)
        {
            return;
        }
        Matrix3x2fStack pose = batch.graphics().pose();
        pose.pushMatrix();
        // screen = (x + w*(1 - q), y + h*p) for unit-quad coordinates (p, q); determinant w*h > 0
        pose.mul(new Matrix3x2f(0F, (float)height, (float)-width, 0F, (float)(posX + width), (float)posY));
        batch.graphics().blit(batch.texture(), 0, 0, 1, 1, (float)u1, (float)u2, (float)v2, (float)v1);
        pose.popMatrix();
    }

    /** Kept for call-site parity; elements are recorded immediately, so there is nothing to flush. */
    public static void endDrawBatch() {}

    public static void draw(GuiGraphicsExtractor graphics, Identifier texture, double posX, double posY, double width, double height, double zLevel)
    {
        draw(graphics, texture, posX, posY, width, height, zLevel, 0D, 1D, 0D, 1D);
    }

    public static void draw(GuiGraphicsExtractor graphics, Identifier texture, double posX, double posY, double width, double height, double zLevel, double u1, double u2, double v1, double v2)
    {
        drawBatch(startDrawBatch(graphics, texture), posX, posY, width, height, zLevel, u1, u2, v1, v2);
    }

    public static void drawColour(GuiGraphicsExtractor graphics, int colour, int alpha, double posX, double posY, double width, double height, double zLevel)
    {
        drawColour(graphics, colour >> 16 & 0xff, colour >> 8 & 0xff, colour & 0xff, alpha, posX, posY, width, height, zLevel);
    }

    public static void drawColour(GuiGraphicsExtractor graphics, int[] rgb, int alpha, double posX, double posY, double width, double height, double zLevel)
    {
        drawColour(graphics, rgb[0], rgb[1], rgb[2], alpha, posX, posY, width, height, zLevel);
    }

    public static void drawColour(GuiGraphicsExtractor graphics, int r, int g, int b, int alpha, double posX, double posY, double width, double height, double zLevel)
    {
        if(width <= 0 || height <= 0)
        {
            return;
        }
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate((float)posX, (float)posY);
        pose.scale((float)width, (float)height);
        graphics.fill(0, 0, 1, 1, ARGB.color(alpha & 0xff, r & 0xff, g & 0xff, b & 0xff));
        pose.popMatrix();
    }

    /**
     * 26.3 skips text whose colour has alpha 0 (GuiGraphicsExtractor#text). The original passed plain RGB
     * (e.g. 0xffffff), which older versions drew opaque. Keep that meaning: no alpha byte means opaque.
     */
    public static int textColour(int colour)
    {
        return (colour >>> 24) == 0 ? colour | 0xFF000000 : colour;
    }

    public static int getRandomColourFromString(String s)
    {
        Random rand = new Random();
        rand.setSeed(Math.abs(s.hashCode() * 1000L));
        int clr = Math.round(0xffffff * rand.nextFloat());
        float[] hsb = new float[3];
        Color.RGBtoHSB(clr >> 16 & 0xff, clr >> 8 & 0xff, clr & 0xff, hsb);
        hsb[2] = 0.65F + 0.25F * hsb[2];
        return Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]);
    }

    /**
     * GUI-space scissor from the top-left corner, like the original. It now goes through the graphics scissor
     * stack, which nests and handles GUI scale and window flipping itself. Must be paired with {@link #endGlScissor}.
     */
    public static void startGlScissor(GuiGraphicsExtractor graphics, int x, int y, int width, int height)
    {
        x = Math.max(0, x);
        y = Math.max(0, y);
        graphics.enableScissor(x, y, x + Math.max(0, width), y + Math.max(0, height));
    }

    public static void endGlScissor(GuiGraphicsExtractor graphics)
    {
        graphics.disableScissor();
    }
}
