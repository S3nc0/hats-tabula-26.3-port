package ichunport.ichunutil.client;

import ichunport.ichunutil.client.config.ConfigClientBootstrap;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IChunUtilClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    @Override
    public void onInitializeClient() {
        LOGGER.info("hello from ichunutil_port (client)");
        ConfigClientBootstrap.bootstrapClient();
    }
}
