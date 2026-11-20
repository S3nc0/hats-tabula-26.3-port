/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0). Takes the place of the entity checks at the top of the
 * 1.16 LayerHat.render, which ran while drawing and read the live entity.
 */
package ichunport.hats.client.render;

import ichunport.hats.client.HatsClient;
import ichunport.hats.common.data.EntityHat;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.head.HeadHandler;
import ichunport.hats.common.head.HeadInfo;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class HatRenderExtractor
{
    /** Hatted non-player entities extracted this frame; reset at the end of level extraction. Render thread only. */
    private static int extractedThisFrame;

    private HatRenderExtractor() {}

    public static void resetFrame()
    {
        extractedThisFrame = 0;
    }

    /** Called (via EntityRendererMixin) after vanilla has filled {@code state} for {@code entity}. */
    public static void extract(Entity entity, EntityRenderState state)
    {
        state.setData(HatRenderData.KEY, null);
        if(!(entity instanceof LivingEntity living) || entity.isRemoved())
        {
            return;
        }
        EntityHat entityHat = living.getAttached(HatAttachments.ENTITY_HAT);
        if(entityHat == null)
        {
            return;
        }
        HatPart hat = entityHat.hat();
        if(!hat.isAHat() || !hat.showing())
        {
            return;
        }
        HeadInfo head = HeadHandler.get(living.getType());
        if(head == null || !head.canWearHat())
        {
            return;
        }
        if(!(living instanceof Player))
        {
            if(extractedThisFrame >= HatsClient.configClient.maxHatRenders)
            {
                return;
            }
            extractedThisFrame++;
        }
        state.setData(HatRenderData.KEY, new HatRenderData(hat, head, !living.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), living.isBaby()));
    }
}
