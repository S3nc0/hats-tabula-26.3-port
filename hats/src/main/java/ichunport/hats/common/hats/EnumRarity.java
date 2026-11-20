/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port: TextFormatting is ChatFormatting; maps from the tabula-format note value.
 */
package ichunport.hats.common.hats;

import ichunport.tabula.format.HatNotes;
import net.minecraft.ChatFormatting;

public enum EnumRarity
{
    COMMON(ChatFormatting.WHITE),
    UNCOMMON(ChatFormatting.GREEN),
    RARE(ChatFormatting.BLUE),
    EPIC(ChatFormatting.LIGHT_PURPLE),
    LEGENDARY(ChatFormatting.GOLD);

    private final ChatFormatting colour;

    EnumRarity(ChatFormatting colour)
    {
        this.colour = colour;
    }

    public ChatFormatting getColour()
    {
        return colour;
    }

    public static EnumRarity from(HatNotes.Rarity rarity)
    {
        return values()[rarity.ordinal()];
    }
}
