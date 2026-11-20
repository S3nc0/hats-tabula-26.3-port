/*
 * iChunUtil / Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: the 1.16 HeadInfo (iChunUtil API) found the head through reflection on
 * SRG-named model fields and was keyed by entity class. 26.3 models are named ModelPart trees, so the head is a
 * child path from the model root, and entries are keyed by entity type id. Only the hat fields are ported; the
 * googly-eye fields belonged to a different mod.
 */
package ichunport.hats.common.head;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Where a hat sits on one kind of mob. Lengths are in blocks (1/16 of a model unit); angles in degrees.
 *
 * @param modelPath        child names from the entity model's root to the head part
 * @param isBoss           bosses get the boss chance and rarity bonuses
 * @param noTopInfo        true when the mob can't wear hats
 * @param headTopCenter    offset from the head pivot to the top-centre of the head, negated (as in 1.16)
 * @param headScale        hat scale compared to a player head
 * @param baby             overrides used when the entity is a baby (26.3 babies often have their own model), or null
 * @param additionalHeads  more heads on the same mob (the wither); each gets its own copy of the hat
 */
public record HeadInfo(List<String> modelPath, boolean isBoss, boolean noTopInfo, boolean affectedByInvisibility,
                       float[] headTopCenter, float headScale, float hatTiltPitch, float hatTiltYaw,
                       float[] headArmorOffset, float headArmorScale, @Nullable HeadInfo baby,
                       List<HeadInfo> additionalHeads)
{
    public static final HeadInfo DEFAULT = new HeadInfo(List.of("head"), false, false, true, new float[] { 0F, 0.5F, 0F }, 1F, 0F, 0F,
            new float[] { 0F, 1F / 16F, 0F }, 1.27F, null, List.of());

    public HeadInfo
    {
        modelPath = List.copyOf(modelPath);
        additionalHeads = List.copyOf(additionalHeads);
    }

    public boolean canWearHat()
    {
        return !noTopInfo;
    }

    /** Number of heads, each of which wears one copy of the hat (1.16 getHeadCount). */
    public int headCount()
    {
        return 1 + additionalHeads.size();
    }

    /** This info, or its baby override when {@code baby} is true and one exists. */
    public HeadInfo forAge(boolean isBaby)
    {
        return isBaby && baby != null ? baby : this;
    }

    /** The head at {@code index}: 0 is this one, then the additional heads in order. */
    public HeadInfo head(int index)
    {
        return index == 0 ? this : additionalHeads.get(index - 1);
    }
}
