/*
 * Part of the unofficial 26.3 Fabric port of Hats (LGPL-3.0).
 */
package ichunport.hats.client.render;

import ichunport.hats.common.hats.HatPart;
import ichunport.hats.common.head.HeadInfo;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;

/**
 * Everything the hat layer needs, copied from the entity during render-state extraction (ADR-001: submission never
 * touches the live entity).
 *
 * @param headArmor true when something is worn in the head slot, so the hat sits higher and larger (1.16 armor offset)
 */
public record HatRenderData(HatPart hat, HeadInfo head, boolean headArmor, boolean baby)
{
    public static final RenderStateDataKey<HatRenderData> KEY = RenderStateDataKey.create(() -> "hats_port:hat");
}
