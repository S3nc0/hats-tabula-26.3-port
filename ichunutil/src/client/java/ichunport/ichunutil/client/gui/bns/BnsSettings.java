/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * New in the port: decouples BNS from the client config class. Defaults match iChunUtil 1.21.5 ConfigClient.
 * The config system pushes values in on load; BNS only reads them (render thread).
 */
package ichunport.ichunutil.client.gui.bns;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BnsSettings
{
    public static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    /** 0 = BNS style, 1 = Minecraft style, 2 = Minecraft style without backgrounds. Range 0..2. */
    public static volatile int minecraftStyle = 0;
    /** Range 0..50. */
    public static volatile int dockPadding = 0;
    /** Range >= 1. */
    public static volatile int dockBorder = 8;
    /** Ticks. Range >= 1. */
    public static volatile int doubleClickSpeed = 10;
    /** Ticks. Range 0..6000. */
    public static volatile int tooltipCooldown = 10;

    private BnsSettings() {}
}
