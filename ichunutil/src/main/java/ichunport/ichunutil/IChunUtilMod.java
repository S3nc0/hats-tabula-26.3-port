package ichunport.ichunutil;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class IChunUtilMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    @Override
    public void onInitialize() {
        LOGGER.info("hello from ichunutil_port");
    }
}
