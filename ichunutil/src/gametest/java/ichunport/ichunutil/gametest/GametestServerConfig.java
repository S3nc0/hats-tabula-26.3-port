package ichunport.ichunutil.gametest;

import ichunport.ichunutil.common.config.ConfigBase;
import ichunport.ichunutil.common.config.annotations.Prop;
import ichunport.ichunutil.common.config.ConfigHandler;
import net.fabricmc.api.ModInitializer;
import org.jetbrains.annotations.NotNull;

/** A SERVER config that exists only in gametest runs, so config sync has something to send. */
public class GametestServerConfig extends ConfigBase implements ModInitializer
{
    public static GametestServerConfig instance;

    @Prop(min = 0, max = 100)
    public int syncedValue = 5;

    public GametestServerConfig()
    {
        super("ichunutil_port_gametest-server.toml");
    }

    @Override
    public void onInitialize()
    {
        instance = ConfigHandler.registerConfig(new GametestServerConfig());
    }

    @NotNull
    @Override
    public String getModId()
    {
        return "ichunutil_port_gametest";
    }

    @NotNull
    @Override
    public String getConfigName()
    {
        return "Gametest";
    }

    @Override
    public Type getConfigType()
    {
        return Type.SERVER;
    }
}
