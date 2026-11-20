package ichunport.hats;

import ichunport.hats.common.config.ConfigHats;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HatsMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("hats_port");
    public static ConfigHats config;

    @Override
    public void onInitialize() {
        LOGGER.info("hello from hats_port");
        config = ConfigHandler.registerConfig(new ConfigHats());
    }
}
