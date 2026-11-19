package ichunport.ichunutil.client;

import ichunport.ichunutil.client.config.ConfigClientBootstrap;
import ichunport.ichunutil.client.core.ConfigClient;
import ichunport.ichunutil.client.core.ResourceHelper;
import ichunport.ichunutil.client.network.ClientNetworking;
import ichunport.ichunutil.common.network.ConfigSyncPayload;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;

public class IChunUtilClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    public static ConfigClient configClient;

    @Override
    public void onInitializeClient() {
        LOGGER.info("hello from ichunutil_port (client)");
        ConfigClientBootstrap.bootstrapClient();
        ResourceHelper.init(); // themes folder; must run before ConfigClient loads its theme
        configClient = ConfigHandler.registerConfig(new ConfigClient());
        // SERVER-config sync (was PacketConfig). receiveServerConfig ignores file names that are not registered SERVER configs.
        ClientNetworking.registerReceiver(ConfigSyncPayload.TYPE, (payload, player) ->
                ConfigHandler.receiveServerConfig(payload.fileName(), new String(payload.toml(), StandardCharsets.UTF_8)));
    }
}
