/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 */
package ichunport.ichunutil.client.network;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClientNetworking
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");

    private ClientNetworking() {}

    @FunctionalInterface
    public interface ClientboundHandler<T extends CustomPacketPayload>
    {
        /** Runs on the render thread (Fabric guarantees this). */
        void handle(T payload, LocalPlayer player);
    }

    /** The type must also be registered in common code via {@code Networking.registerClientbound}. */
    public static <T extends CustomPacketPayload> void registerReceiver(CustomPacketPayload.Type<T> type, ClientboundHandler<T> handler)
    {
        ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            try
            {
                handler.handle(payload, context.player());
            }
            catch(RuntimeException e)
            {
                LOGGER.warn("Failed to handle {} from server: {}", type.id(), e.toString());
            }
        });
    }

    public static void sendToServer(CustomPacketPayload payload)
    {
        if(ClientPlayNetworking.canSend(payload.type()))
        {
            ClientPlayNetworking.send(payload);
        }
    }
}
