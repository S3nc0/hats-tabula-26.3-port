/*
 * Part of the unofficial 26.3 Fabric port of iChunUtil (original by iChun, LGPL-3.0).
 * Replaces PacketChannel/AbstractPacket/PacketChannelFabric from iChunUtil 1.21.5. The original chose a packet class
 * by reflection from an unchecked byte id and ran logic on the netty thread; here every payload has its own
 * Type + StreamCodec (bounded reads), and handlers run on the game thread behind a per-player rate limit.
 * PacketDataFragment is intentionally not ported: nothing in the MVP sends large data (ADR-001/ADR-003).
 */
package ichunport.ichunutil.common.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class Networking
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");
    private static final List<RateLimiter> LIMITERS = new CopyOnWriteArrayList<>();
    private static boolean initialised;

    private Networking() {}

    /** Called once from the ichunutil_port main entrypoint. */
    public static void init()
    {
        if(initialised)
        {
            return;
        }
        initialised = true;
        ConfigSyncNetworking.init();
        ServerPlayConnectionEvents.DISCONNECT.register((listener, server) -> {
            for(RateLimiter limiter : LIMITERS)
            {
                limiter.forget(listener.player.getUUID());
            }
        });
    }

    /**
     * Registers a client→server payload. Must be called during mod initialisation on both sides (common code).
     *
     * @param burst          max requests a player may send at once
     * @param perSecond      sustained requests per second per player
     */
    public static <T extends CustomPacketPayload> void registerServerbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, int burst, double perSecond, ServerboundHandler<T> handler)
    {
        RateLimiter limiter = new RateLimiter(burst, perSecond);
        LIMITERS.add(limiter);
        PayloadTypeRegistry.serverboundPlay().register(type, codec);
        ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> {
            ServerPlayer sender = context.player();
            if(!limiter.tryAcquire(sender.getUUID()))
            {
                LOGGER.debug("Dropping {} from {}: rate limit", type.id(), sender.getGameProfile().name());
                return;
            }
            try
            {
                handler.handle(payload, sender);
            }
            catch(RuntimeException e)
            {
                // A malformed request must never take the server down; log it and drop it.
                LOGGER.warn("Rejected {} from {}: {}", type.id(), sender.getGameProfile().name(), e.toString());
            }
        });
    }

    /**
     * Registers the type + codec of a server→client payload. Must be called during mod initialisation in common code
     * so the dedicated server knows how to encode it. The client handler is registered separately in the client
     * source set via {@code ichunport.ichunutil.client.network.ClientNetworking}.
     */
    public static <T extends CustomPacketPayload> void registerClientbound(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec)
    {
        PayloadTypeRegistry.clientboundPlay().register(type, codec);
    }

    public static void sendTo(ServerPlayer player, CustomPacketPayload payload)
    {
        if(ServerPlayNetworking.canSend(player, payload.type()))
        {
            ServerPlayNetworking.send(player, payload);
        }
    }

    /** Sends to every player tracking {@code entity}; if the entity is a player, they receive it too. */
    public static void sendToTrackingAndSelf(Entity entity, CustomPacketPayload payload)
    {
        for(ServerPlayer player : PlayerLookup.tracking(entity))
        {
            sendTo(player, payload);
        }
        if(entity instanceof ServerPlayer self)
        {
            sendTo(self, payload);
        }
    }
}
