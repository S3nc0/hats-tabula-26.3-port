/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (LGPL-3.0).
 * SERVER-config sync over the network. Limitation: Fabric runs the test dedicated server in the same JVM, so client
 * and server share ConfigBase objects. This proves the payload is sent on join, decoded and applied (the client
 * caches its local values first), restored on disconnect, and that the single-player host is skipped. Payload content
 * and size caps are covered by ConfigSyncPayloadTest (JUnit).
 */
package ichunport.ichunutil.gametest;

import ichunport.ichunutil.common.config.ConfigBase;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Properties;

public class ConfigSyncClientGameTest implements FabricClientGameTest
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port_gametest");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        GametestServerConfig config = GametestServerConfig.instance;
        check(config != null, "gametest SERVER config registered");
        check(cache(config) == null, "no cache before joining anything");

        // 1. Single-player: the host shares config objects with the integrated server, so nothing is synced, and
        //    leaving must not log "restore from cache with no cache".
        try(TestSingleplayerContext world = context.worldBuilder().create())
        {
            world.getConnection().waitForChunksRender();
            context.waitTicks(5);
            check(cache(config) == null, "single-player host is not sent its own SERVER config");
        }
        check(cache(config) == null, "leaving single-player keeps no cache");

        // 2. Dedicated server: the config is sent on join and applied; disconnecting restores local values.
        Properties props = new Properties();
        props.setProperty("online-mode", "false");
        try(TestDedicatedServerContext server = context.worldBuilder().createServer(props))
        {
            try(TestDedicatedServerConnection connection = server.connect())
            {
                connection.waitForChunksRender();
                context.waitTicks(5);
                check(cache(config) != null, "joining a server applied the synced SERVER config (local values cached first)");
                int synced = config.syncedValue;
                context.runOnClient(mc -> config.syncedValue = synced + 1); // simulate a server value differing from ours
            }
            context.waitTicks(5);
            check(cache(config) == null, "disconnect cleared the cache");
            check(config.syncedValue == 5, "disconnect restored the local value, got " + config.syncedValue);
        }

        LOGGER.info("Config sync client gametest passed");
    }

    /** ConfigBase#fieldCache is private; test-only reflection. */
    private static Object cache(ConfigBase config)
    {
        try
        {
            Field f = ConfigBase.class.getDeclaredField("fieldCache");
            f.setAccessible(true);
            return f.get(config);
        }
        catch(ReflectiveOperationException e)
        {
            throw new AssertionError("cannot read ConfigBase.fieldCache", e);
        }
    }

    private static void check(boolean condition, String what)
    {
        if(!condition)
        {
            throw new AssertionError("Config sync check failed: " + what);
        }
        LOGGER.info("ok: {}", what);
    }
}
