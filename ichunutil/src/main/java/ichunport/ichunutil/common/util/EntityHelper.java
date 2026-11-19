/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.util;

import ichunport.ichunutil.common.core.EventHandlerServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public final class EntityHelper
{
    public static final UUID UUID_EXAMPLE = UUID.fromString("DEADBEEF-DEAD-BEEF-DEAD-DEADBEEFD00D");
    public static final String PLAYER_PERSISTED_NBT_TAG = "PlayerPersisted"; //As per Forge.

    private EntityHelper() {}

    public static boolean isFakePlayer(ServerPlayer player)
    {
        return EventHandlerServer.isFakePlayer(player);
    }

    public static int wrap(int input, int min, int max)
    {
        while(input > max)
        {
            input = min + (input - 1 - max);
        }
        while(input < min)
        {
            input = max - (input + 1 - min);
        }
        return input;
    }

    public static float sineifyProgress(float progress) //0F - 1F; Yay math
    {
        return ((float)Math.sin(Math.toRadians(-90F + (180F * progress))) / 2F) + 0.5F;
    }
}
