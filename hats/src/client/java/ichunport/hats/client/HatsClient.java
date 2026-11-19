package ichunport.hats.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HatsClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");

    @Override
    public void onInitializeClient() {
        LOGGER.info("hello from hats_port (client)");
    }
}
