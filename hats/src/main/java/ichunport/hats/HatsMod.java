package ichunport.hats;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HatsMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");

    @Override
    public void onInitialize() {
        LOGGER.info("hello from hats_port");
    }
}
