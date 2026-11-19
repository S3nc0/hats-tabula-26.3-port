package ichunport.tabula;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TabulaMod implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("tabula_port");

    @Override
    public void onInitialize() {
        LOGGER.info("hello from tabula_port");
    }
}
