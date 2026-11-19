package ichunport.tabula.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TabulaClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port");

    @Override
    public void onInitializeClient() {
        LOGGER.info("hello from tabula_port (client)");
    }
}
