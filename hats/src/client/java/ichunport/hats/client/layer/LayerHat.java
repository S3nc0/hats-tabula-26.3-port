/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: a RenderLayer that only reads the extracted HatRenderData and the posed
 * parent model, and submits ModelParts through the SubmitNodeCollector. The head is found by a ModelPart path
 * instead of reflection. Transforms follow 1.16 LayerHat.renderHat step by step.
 */
package ichunport.hats.client.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import ichunport.hats.client.model.HatModelCache;
import ichunport.hats.client.render.HatRenderData;
import ichunport.hats.common.hats.HatInfo;
import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadInfo;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LayerHat<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M>
{
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");
    private static final ModelPart[] MISSING = new ModelPart[0];

    /** Resolved head paths per model instance (a renderer has at most an adult and a baby model) and path. */
    private final Map<EntityModel<?>, Map<List<String>, ModelPart[]>> resolved = new IdentityHashMap<>();

    public LayerHat(RenderLayerParent<S, M> renderer)
    {
        super(renderer);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot)
    {
        HatRenderData data = state.getData(HatRenderData.KEY);
        if(data == null)
        {
            return;
        }
        HatInfo info = HatResourceHandler.snapshot().get(data.hat().name());
        if(info == null)
        {
            return; //the server knows a hat this client doesn't have (no model transfer yet, ADR-003)
        }
        M model = getParentModel();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0F);
        for(int headIndex = 0; headIndex < data.head().headCount(); headIndex++)
        {
            HeadInfo head = data.head().head(headIndex).forAge(data.baby());
            if(head.noTopInfo() || (state.isInvisible && head.affectedByInvisibility()))
            {
                continue;
            }
            ModelPart[] path = resolve(model, head.modelPath());
            if(path == MISSING)
            {
                continue;
            }
            poseStack.pushPose();
            model.root().translateAndRotate(poseStack);
            for(ModelPart part : path)
            {
                part.translateAndRotate(poseStack);
            }
            float[] top = head.headTopCenter();
            poseStack.translate(-top[0], -top[1] - 0.00225F, -top[2]);
            if(data.headArmor())
            {
                float[] armor = head.headArmorOffset();
                poseStack.translate(-armor[0], -armor[1], -armor[2]);
            }
            poseStack.rotateDegrees(Axis.YP, head.hatTiltYaw());
            poseStack.rotateDegrees(Axis.XP, head.hatTiltPitch());
            float scale = head.headScale() * 1.005F; //to reduce Z-fighting
            poseStack.scale(scale, scale, scale);
            if(data.headArmor() && head.headArmorScale() != 1F)
            {
                poseStack.scale(head.headArmorScale(), head.headArmorScale(), head.headArmorScale());
            }
            submitHat(info, data.hat(), poseStack, collector, lightCoords, overlay, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** 1.16 HatInfo.render: the hat with its showing accessories, each hiding the parent parts it asks for. */
    private static void submitHat(HatInfo info, HatPart part, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, int outline)
    {
        HatModelCache.Baked baked = HatModelCache.get(info);
        Identifier texture = HatModelCache.texture(baked, part.hsb());
        Set<String> hidden = Set.of();
        for(HatPart child : part.children())
        {
            HatInfo accessory = child.showing() ? findAccessory(info, child.name()) : null;
            if(accessory != null && !accessory.hideParentParts().isEmpty())
            {
                if(hidden.isEmpty())
                {
                    hidden = new HashSet<>();
                }
                hidden.addAll(accessory.hideParentParts());
            }
        }
        if(texture != null)
        {
            int colour = part.colour().toArgb();
            for(ModelPart root : baked.roots(hidden))
            {
                collector.submitModelPart(root, poseStack, RenderTypes.entityTranslucentCull(texture), light, overlay, null, colour, outline);
                if(part.enchanted())
                {
                    collector.submitModelPart(root, poseStack, RenderTypes.trimmedArmorGlint(), light, overlay, null, -1, outline);
                }
            }
        }
        for(HatPart child : part.children())
        {
            if(child.showing())
            {
                HatInfo accessory = findAccessory(info, child.name());
                if(accessory != null)
                {
                    submitHat(accessory, child, poseStack, collector, light, overlay, outline);
                }
            }
        }
    }

    private static HatInfo findAccessory(HatInfo info, String name)
    {
        for(HatInfo accessory : info.accessories())
        {
            if(accessory.name().equals(name))
            {
                return accessory;
            }
        }
        return null;
    }

    private ModelPart[] resolve(M model, List<String> path)
    {
        return resolved.computeIfAbsent(model, k -> new HashMap<>()).computeIfAbsent(path, p -> {
            ModelPart[] parts = new ModelPart[p.size()];
            ModelPart current = model.root();
            for(int i = 0; i < p.size(); i++)
            {
                if(!current.hasChild(p.get(i)))
                {
                    LOGGER.warn("Model {} has no part {} (head path {}); no hats on it", model.getClass().getSimpleName(), p.get(i), p);
                    return MISSING;
                }
                current = current.getChild(p.get(i));
                parts[i] = current;
            }
            return parts;
        });
    }
}
