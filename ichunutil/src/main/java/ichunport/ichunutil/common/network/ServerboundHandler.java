/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 */
package ichunport.ichunutil.common.network;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Handles a client→server payload on the <b>server thread</b>. The payload has already passed its codec's size
 * limits and the channel's rate limit, but its <i>contents</i> are untrusted: validate ownership and ranges here.
 */
@FunctionalInterface
public interface ServerboundHandler<T extends CustomPacketPayload>
{
    void handle(T payload, ServerPlayer sender);
}
