/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.client.config;

import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class ConfigClientBootstrap
{
    private static boolean clientBootstrapped = false;

    private ConfigClientBootstrap() {}

    public static synchronized void bootstrapClient()
    {
        if(!clientBootstrapped)
        {
            clientBootstrapped = true;
            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ConfigHandler::onServerDisconnect));
        }
    }
}
