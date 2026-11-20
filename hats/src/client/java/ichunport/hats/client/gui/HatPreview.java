/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Replaces the entity drawing in the 1.16
 * ElementHatRender (which mutated the real player's hat capability around each draw).
 */
package ichunport.hats.client.gui;

import ichunport.hats.client.render.HatRenderData;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.head.HeadHandler;
import ichunport.hats.common.head.HeadInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws a living entity in a GUI rectangle wearing any hat, without touching the entity's real hat. Each call builds
 * its own render state (the vanilla InventoryScreen pattern), so a grid can show a different hat in every cell.
 */
public final class HatPreview
{
    private HatPreview() {}

    /**
     * @param hat       the hat to show, {@link HatPart#EMPTY} for none, or null to keep whatever the entity wears
     * @param yaw       body yaw in degrees (0 faces the viewer)
     * @param pitch     head pitch in degrees
     * @param invisible draw only the hat (1.16 "invisibleEntityInHatSelector")
     */
    public static void extract(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, float size, LivingEntity entity,
                               @Nullable HatPart hat, float yaw, float pitch, boolean invisible)
    {
        EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        EntityRenderState state = renderer.createRenderState(entity, 1F); //our extraction mixin fills in the worn hat
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if(hat != null)
        {
            HeadInfo head = HeadHandler.get(entity.getType());
            state.setData(HatRenderData.KEY, hat.isAHat() && head != null && head.canWearHat() ? new HatRenderData(hat, head, false, entity.isBaby()) : null);
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI);
        Quaternionf xRotation = new Quaternionf().rotateX(pitch * 0.5F * ((float)Math.PI / 180F));
        rotation.mul(xRotation);
        if(state instanceof LivingEntityRenderState living)
        {
            living.bodyRot = 180F + yaw;
            living.yRot = 0F;
            living.xRot = living.pose != Pose.FALL_FLYING ? pitch : 0F;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1F;
            living.isInvisible = invisible;
        }
        Vector3f translation = new Vector3f(0F, state.boundingBoxHeight / 2F + 0.22F, 0F);
        graphics.entity(state, size, translation, rotation, xRotation, x0, y0, x1, y1);
    }
}
