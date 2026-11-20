/*
 * Part of the unofficial 26.3 Fabric port of Tabula (LGPL-3.0).
 * Draws the editor viewport into its own texture (26.3 picture-in-picture, registered through Fabric's
 * PictureInPictureRendererRegistry): the ground grid and axes, the optional ghost player for scale (TAB-12), the
 * project model, and the selection outlines. The transform matches ViewportCamera.project, so the 2D gizmo and
 * picking line up with what is drawn.
 */
package ichunport.tabula.client.viewport;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.LightCoordsUtil;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

public class ViewportRenderer extends PictureInPictureRenderer<ViewportRenderState>
{
    /** Model y of the ground: entity models stand on y = 24 pixels. */
    public static final float GROUND_Y = 1.5F;
    private static final int GRID_HALF = 2; //blocks each way from the origin
    private static final int GRID_COLOUR = 0x14FFFFFF;
    private static final int GRID_BLOCK_COLOUR = 0x80FFFFFF;

    @Nullable
    private ModelPart ghost;

    @Override
    public Class<ViewportRenderState> getRenderStateClass()
    {
        return ViewportRenderState.class;
    }

    @Override
    protected float getTranslateY(int height, int guiScale)
    {
        return height / 2F; //the camera target sits in the middle, as ViewportCamera assumes
    }

    @Override
    protected void renderToTexture(ViewportRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        //PictureInPictureRenderer already moved to the centre and scaled by guiScale * state.scale() (z flipped).
        poseStack.translate(state.panX() / state.scale(), state.panY() / state.scale(), 0F);
        poseStack.rotateDegrees(Axis.XP, state.pitch());
        poseStack.rotateDegrees(Axis.YP, state.yaw());
        poseStack.translate(-state.target().x, -state.target().y, -state.target().z);

        if(state.grid())
        {
            collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (pose, buffer) -> {
                float step = 1F / 16F;
                int cells = GRID_HALF * 16;
                for(int i = -cells; i <= cells; i++)
                {
                    int colour = i % 16 == 0 ? GRID_BLOCK_COLOUR : GRID_COLOUR;
                    line(pose, buffer, i * step, GROUND_Y, -GRID_HALF, i * step, GROUND_Y, GRID_HALF, colour);
                    line(pose, buffer, -GRID_HALF, GROUND_Y, i * step, GRID_HALF, GROUND_Y, i * step, colour);
                }
                line(pose, buffer, 0F, 0F, 0F, 0.5F, 0F, 0F, 0xFFFF4040);
                line(pose, buffer, 0F, 0F, 0F, 0F, -0.5F, 0F, 0xFF40FF40); //model y points down, so up is negative
                line(pose, buffer, 0F, 0F, 0F, 0F, 0F, 0.5F, 0xFF4080FF);
            });
        }

        if(state.ghost())
        {
            if(ghost == null)
            {
                ghost = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER);
            }
            collector.submitModelPart(ghost, poseStack, RenderTypes.entityTranslucent(DefaultPlayerSkin.getDefaultTexture()), LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, null, 0x50FFFFFF, 0);
        }

        if(state.texture() != null && !state.roots().isEmpty())
        {
            poseStack.pushPose();
            poseStack.scale(state.projectScaleX(), state.projectScaleY(), state.projectScaleZ());
            for(ModelPart root : state.roots())
            {
                collector.submitModelPart(root, poseStack, RenderTypes.entityTranslucent(state.texture()), LightCoordsUtil.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, null, -1, 0);
            }
            poseStack.popPose();
        }

        List<Vector3f> lines = state.lines();
        if(!lines.isEmpty())
        {
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, buffer) -> {
                for(int i = 0; i + 1 < lines.size(); i += 2)
                {
                    Vector3f a = lines.get(i);
                    Vector3f b = lines.get(i + 1);
                    line(pose, buffer, a.x, a.y, a.z, b.x, b.y, b.z, state.lineColours()[i / 2]);
                }
            });
        }
    }

    private static void line(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0, float x1, float y1, float z1, int colour)
    {
        float nx = x1 - x0;
        float ny = y1 - y0;
        float nz = z1 - z0;
        float length = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
        if(length < 1e-6F)
        {
            return;
        }
        nx /= length;
        ny /= length;
        nz /= length;
        buffer.addVertex(pose, x0, y0, z0).setColor(colour).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
        buffer.addVertex(pose, x1, y1, z1).setColor(colour).setNormal(pose, nx, ny, nz).setLineWidth(1.5F);
    }

    @Override
    protected String getTextureLabel()
    {
        return "tabula viewport";
    }
}
