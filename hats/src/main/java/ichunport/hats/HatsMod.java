/*
 * Hats
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port (was me.ichun.mods.hats.common.Hats).
 */
package ichunport.hats;

import ichunport.hats.common.config.ConfigServer;
import ichunport.hats.common.core.EventHandlerServer;
import ichunport.hats.common.data.HatAttachments;
import ichunport.hats.common.hats.HatResourceHandler;
import ichunport.hats.common.head.HeadHandler;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.api.ModInitializer;

public class HatsMod implements ModInitializer
{
    public static final String MOD_ID = "hats_port";

    public static ConfigServer configServer;

    @Override
    public void onInitialize()
    {
        configServer = ConfigHandler.registerConfig(new ConfigServer());
        HatResourceHandler.setExtraHatsEnabled(() -> configServer.bundledExtraHats);
        HatAttachments.init();
        HeadHandler.load();
        HatResourceHandler.reload();
        EventHandlerServer.init();
    }
}
