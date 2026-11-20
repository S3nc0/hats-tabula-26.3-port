/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.mixin.client;

import ichunport.hats.client.render.HatRenderExtractor;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Copies the worn hat into the render state after vanilla extraction.
 * <p>Why a mixin: Fabric API 0.166.2 lets mods attach data to render states (FabricRenderState / RenderStateDataKey)
 * but has no callback during entity render-state extraction, and the layer must not read the live entity at submit
 * time (ADR-001). The final {@code createRenderState(Entity, float)} is the single place every entity passes through
 * after {@code extractRenderState}, so one injection at its return covers all renderers.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin<T extends Entity, S extends EntityRenderState>
{
    @Inject(method = "createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;", at = @At("RETURN"), require = 1)
    private void hats_port$extractHat(T entity, float partialTicks, CallbackInfoReturnable<S> cir)
    {
        HatRenderExtractor.extract(entity, cir.getReturnValue());
    }
}
