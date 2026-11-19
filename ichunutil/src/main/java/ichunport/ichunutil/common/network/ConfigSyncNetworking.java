/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Server side of SERVER-config sync (the original PacketConfig flow): on join, every SERVER config is sent to the
 * player. The client applies it over its local values and restores them on disconnect (ConfigBase cache).
 * The single-player host is skipped: it shares the same ConfigBase objects with the integrated server.
 */
package ichunport.ichunutil.common.network;

import ichunport.ichunutil.common.config.ConfigBase;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public final class ConfigSyncNetworking
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    private ConfigSyncNetworking() {}

    static void init()
    {
        Networking.registerClientbound(ConfigSyncPayload.TYPE, ConfigSyncPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendServerConfigs(server, handler.getPlayer()));
    }

    public static void sendServerConfigs(MinecraftServer server, ServerPlayer player)
    {
        if(server.isSingleplayerOwner(player.nameAndId()))
        {
            return;
        }
        List<ConfigBase> configs;
        synchronized(ConfigBase.CONFIGS)
        {
            configs = new ArrayList<>(ConfigBase.CONFIGS);
        }
        for(ConfigBase config : configs)
        {
            if(config.getConfigType() != ConfigBase.Type.SERVER)
            {
                continue;
            }
            byte[] toml = config.serializeSynced();
            if(toml.length > ConfigSyncPayload.MAX_TOML_BYTES)
            {
                LOGGER.warn("Not syncing config {}: {} bytes is over the {} byte limit", config.getFileName(), toml.length, ConfigSyncPayload.MAX_TOML_BYTES);
                continue;
            }
            Networking.sendTo(player, new ConfigSyncPayload(config.getFileName(), toml));
        }
    }
}
